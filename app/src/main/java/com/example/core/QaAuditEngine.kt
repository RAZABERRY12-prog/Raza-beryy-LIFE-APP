package com.example.core

import com.example.data.model.GenderOption
import com.example.ui.LifeOsUiState
import com.example.ui.Phase3UiState
import com.example.ui.Phase4UiState
import com.example.ui.Phase6UiState

enum class QaCheckStatus { PASS, WARN, FAIL }

data class QaAuditCheck(
    val id: String,
    val category: String,
    val title: String,
    val status: QaCheckStatus,
    val detail: String
)

data class QaAuditReport(
    val checks: List<QaAuditCheck>,
    val passed: Int,
    val warnings: Int,
    val failures: Int
)

/**
 * Phase 7 deterministic self-diagnostics engine.
 * Runs pure in-memory checks against live app state and device posture without any network call or mock data.
 */
object QaAuditEngine {

    fun runAudit(
        lifeState: LifeOsUiState,
        p3State: Phase3UiState,
        p4State: Phase4UiState,
        p6State: Phase6UiState,
        deviceLockSecure: Boolean,
        localSnapshotCount: Int
    ): QaAuditReport {
        val checks = mutableListOf<QaAuditCheck>()

        // 1. Schedule integrity: invalid durations & overlaps on selected date
        val todayBlocks = lifeState.todayBlocks
        val invalidBlocks = todayBlocks.filter { it.endMinutes <= it.startMinutes }
        val sortedBlocks = todayBlocks.sortedBy { it.startMinutes }
        val overlapCount = sortedBlocks.zipWithNext().count { (a, b) -> b.startMinutes < a.endMinutes }
        checks += when {
            invalidBlocks.isNotEmpty() -> QaAuditCheck(
                id = "schedule_bounds",
                category = "Schedule",
                title = "Time block bounds",
                status = QaCheckStatus.FAIL,
                detail = "${invalidBlocks.size} block(s) have end time <= start time on ${lifeState.selectedDate}."
            )
            overlapCount > 0 -> QaAuditCheck(
                id = "schedule_bounds",
                category = "Schedule",
                title = "Overlap protection",
                status = QaCheckStatus.WARN,
                detail = "$overlapCount overlapping interval(s) detected on ${lifeState.selectedDate}. Open Calendar to shift."
            )
            else -> QaAuditCheck(
                id = "schedule_bounds",
                category = "Schedule",
                title = "Schedule integrity",
                status = QaCheckStatus.PASS,
                detail = "${todayBlocks.size} conflict-free block(s) verified for ${lifeState.selectedDate}."
            )
        }

        // 2. HER strict gender-gate & privacy isolation
        val isFemale = lifeState.profile.gender.equals(GenderOption.FEMALE.name, ignoreCase = true)
        val herIsolationOk = isFemale || lifeState.herRecords.isEmpty()
        checks += if (herIsolationOk) {
            QaAuditCheck(
                id = "her_isolation",
                category = "Privacy",
                title = "HER module isolation",
                status = QaCheckStatus.PASS,
                detail = if (isFemale) "Active only inside owner-only her_data (never shared)." else "Hidden and isolated for current profile."
            )
        } else {
            QaAuditCheck(
                id = "her_isolation",
                category = "Privacy",
                title = "HER module isolation",
                status = QaCheckStatus.FAIL,
                detail = "Unexpected HER records loaded while gender != FEMALE."
            )
        }

        // 3. AI Memory least-privilege defaults
        val mem = p6State.aiMemorySettings
        val sensitiveAiEnabled = mem.allowFinanceContext || mem.allowHerContext
        checks += if (!sensitiveAiEnabled && mem.allowVaultOnSelectionOnly) {
            QaAuditCheck(
                id = "ai_memory_guard",
                category = "Privacy",
                title = "AI context least-privilege",
                status = QaCheckStatus.PASS,
                detail = "Finance & HER AI context OFF; Vault restricted to selected notes only."
            )
        } else {
            QaAuditCheck(
                id = "ai_memory_guard",
                category = "Privacy",
                title = "AI context least-privilege",
                status = QaCheckStatus.WARN,
                detail = "Optional sensitive AI context is enabled. Review switches in Security Centre."
            )
        }

        // 4. Focus Studio zero timer-only XP invariant
        val badFocusXp = p3State.focusSessions.filter { it.xpAwarded > 0 && !it.evidenceVerified }
        checks += if (badFocusXp.isEmpty()) {
            QaAuditCheck(
                id = "focus_xp_integrity",
                category = "Focus",
                title = "Evidence-verified Focus XP",
                status = QaCheckStatus.PASS,
                detail = "${p3State.focusSessions.size} focus session(s) checked; zero unverified XP awards."
            )
        } else {
            QaAuditCheck(
                id = "focus_xp_integrity",
                category = "Focus",
                title = "Evidence-verified Focus XP",
                status = QaCheckStatus.FAIL,
                detail = "${badFocusXp.size} session(s) awarded XP without evidence verification."
            )
        }

        // 5. Academic SM-2 interval bounds
        val badSm2 = lifeState.revisions.filter { it.intervalDays !in 1..90 }
        checks += if (badSm2.isEmpty()) {
            QaAuditCheck(
                id = "sm2_bounds",
                category = "Academic",
                title = "SM-2 review intervals",
                status = QaCheckStatus.PASS,
                detail = "${lifeState.revisions.size} revision item(s) within 1–90 day bounds."
            )
        } else {
            QaAuditCheck(
                id = "sm2_bounds",
                category = "Academic",
                title = "SM-2 review intervals",
                status = QaCheckStatus.FAIL,
                detail = "${badSm2.size} revision item(s) have out-of-range intervalDays."
            )
        }

        // 6. Finance hygiene (no negative amounts, sandbox separated from REAL_LOG)
        val negativeTx = p4State.transactions.filter { it.amountInr < 0.0 }
        val invalidGoals = p4State.savingsGoals.filter { it.targetInr < 1.0 || it.savedInr < 0.0 }
        val invalidBudgets = p4State.budgets.filter { it.limitInr < 0.0 }
        checks += if (negativeTx.isEmpty() && invalidGoals.isEmpty() && invalidBudgets.isEmpty()) {
            val realCount = p4State.transactions.count { it.source == "REAL_LOG" }
            val sandboxCount = p4State.transactions.count { it.source == "SANDBOX_LAB" }
            QaAuditCheck(
                id = "finance_hygiene",
                category = "Finance",
                title = "Finance ledger hygiene",
                status = QaCheckStatus.PASS,
                detail = "$realCount real entry(ies), $sandboxCount sandbox item(s) kept separate."
            )
        } else {
            QaAuditCheck(
                id = "finance_hygiene",
                category = "Finance",
                title = "Finance ledger hygiene",
                status = QaCheckStatus.FAIL,
                detail = "Detected invalid negative or sub-₹1 entries (tx=${negativeTx.size}, goals=${invalidGoals.size}, budgets=${invalidBudgets.size})."
            )
        }

        // 7. Harada 64 bounds & Resolutions status
        val badHarada = lifeState.haradaCells.filter { it.pillarIndex !in 0..8 || it.cellIndex !in 0..8 }
        val draftRes = lifeState.resolutions.count { it.status == "DRAFT_AI" }
        checks += when {
            badHarada.isNotEmpty() -> QaAuditCheck(
                id = "harada_bounds",
                category = "Goals",
                title = "Harada & Resolutions",
                status = QaCheckStatus.FAIL,
                detail = "${badHarada.size} Harada cell(s) outside 0..8 grid."
            )
            draftRes > 0 -> QaAuditCheck(
                id = "harada_bounds",
                category = "Goals",
                title = "Harada & Resolutions",
                status = QaCheckStatus.WARN,
                detail = "$draftRes unreviewed AI resolution draft(s) awaiting Accept/Reject in My Year."
            )
            else -> QaAuditCheck(
                id = "harada_bounds",
                category = "Goals",
                title = "Harada & Resolutions",
                status = QaCheckStatus.PASS,
                detail = "${lifeState.haradaCells.size} Harada cell(s) and ${lifeState.resolutions.size} resolution(s) valid."
            )
        }

        // 8. Device lock & local backup readiness
        checks += if (deviceLockSecure) {
            QaAuditCheck(
                id = "device_lock",
                category = "Security",
                title = "Hardware screen lock",
                status = QaCheckStatus.PASS,
                detail = "Device PIN/Biometric lock is enabled."
            )
        } else {
            QaAuditCheck(
                id = "device_lock",
                category = "Security",
                title = "Hardware screen lock",
                status = QaCheckStatus.WARN,
                detail = "No OS screen lock detected. Enable PIN or biometric lock in Android Settings."
            )
        }

        checks += if (localSnapshotCount > 0) {
            QaAuditCheck(
                id = "backup_readiness",
                category = "Backup",
                title = "Encrypted local snapshots",
                status = QaCheckStatus.PASS,
                detail = "$localSnapshotCount encrypted snapshot(s) ready for verification."
            )
        } else {
            QaAuditCheck(
                id = "backup_readiness",
                category = "Backup",
                title = "Encrypted local snapshots",
                status = QaCheckStatus.WARN,
                detail = "No local snapshot created yet. Open Settings → Backup & Recovery to save one."
            )
        }

        return QaAuditReport(
            checks = checks,
            passed = checks.count { it.status == QaCheckStatus.PASS },
            warnings = checks.count { it.status == QaCheckStatus.WARN },
            failures = checks.count { it.status == QaCheckStatus.FAIL }
        )
    }
}
