package com.example.data.offline

import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.pow

enum class ConflictResolutionOutcome {
    NO_CONFLICT_LOCAL_WINS,
    NO_CONFLICT_REMOTE_WINS,
    AUTO_MERGED,
    CONFLICT_PRESERVED
}

data class ConflictResolutionResult(
    val outcome: ConflictResolutionOutcome,
    val mergedFields: Map<String, Any?>,
    val conflictingFields: List<String> = emptyList(),
    val summary: String
)

/**
 * Pure deterministic conflict-resolution, bounded exponential backoff, and
 * idempotency key helpers shared by OfflineSyncEngine and unit tests.
 *
 * Documented Rules:
 * 1. If remote was not updated after baseUpdatedAtMs -> local wins cleanly.
 * 2. If only remote changed fields -> remote wins cleanly.
 * 3. If both local and remote changed DISJOINT fields -> auto-merge safely.
 * 4. If both changed the SAME field to DIFFERENT values -> mark CONFLICT_PRESERVED
 *    and keep both values in the conflict record (never silently discard user data).
 */
object ConflictResolver {

    const val MAX_RETRY_ATTEMPTS = 5
    const val BASE_BACKOFF_MS = 2_000L
    const val MAX_BACKOFF_MS = 5 * 60_000L // 5 minutes bounded cap

    fun resolveFieldMaps(
        base: Map<String, Any?>,
        local: Map<String, Any?>,
        remote: Map<String, Any?>,
        remoteUpdatedAtMs: Long,
        baseUpdatedAtMs: Long
    ): ConflictResolutionResult {
        if (remoteUpdatedAtMs <= baseUpdatedAtMs) {
            return ConflictResolutionResult(
                outcome = ConflictResolutionOutcome.NO_CONFLICT_LOCAL_WINS,
                mergedFields = local,
                summary = "Remote unchanged since base snapshot; applying local edits."
            )
        }

        val allKeys = (base.keys + local.keys + remote.keys)
            .filterNot { it == "updatedAt" || it == "createdAt" }
            .toSet()

        val merged = remote.toMutableMap()
        val conflictingKeys = mutableListOf<String>()
        var localChangedCount = 0
        var remoteChangedCount = 0

        for (key in allKeys) {
            val baseVal = base[key]
            val localVal = local[key]
            val remoteVal = remote[key]
            val localChanged = localVal != baseVal
            val remoteChanged = remoteVal != baseVal

            if (localChanged) localChangedCount++
            if (remoteChanged) remoteChangedCount++

            when {
                localChanged && !remoteChanged -> merged[key] = localVal
                !localChanged && remoteChanged -> merged[key] = remoteVal
                localChanged && remoteChanged -> {
                    if (localVal == remoteVal) {
                        merged[key] = localVal
                    } else {
                        conflictingKeys.add(key)
                        // Preserve remote in merged view while flagging conflict so caller keeps both snapshots
                        merged[key] = remoteVal
                    }
                }
            }
        }

        return when {
            conflictingKeys.isNotEmpty() -> ConflictResolutionResult(
                outcome = ConflictResolutionOutcome.CONFLICT_PRESERVED,
                mergedFields = merged,
                conflictingFields = conflictingKeys,
                summary = "Both devices edited ${conflictingKeys.joinToString(", ")}. Preserved local & remote copies for review."
            )
            localChangedCount == 0 && remoteChangedCount > 0 -> ConflictResolutionResult(
                outcome = ConflictResolutionOutcome.NO_CONFLICT_REMOTE_WINS,
                mergedFields = remote,
                summary = "Only remote device changed fields; adopted latest remote state."
            )
            else -> ConflictResolutionResult(
                outcome = ConflictResolutionOutcome.AUTO_MERGED,
                mergedFields = merged,
                summary = "Disjoint multi-device edits merged cleanly without data loss."
            )
        }
    }

    /**
     * Bounded exponential backoff (2s, 4s, 8s, 16s, 32s... capped at 5m).
     */
    fun computeBackoffMs(attemptCount: Int): Long {
        val clampedAttempt = attemptCount.coerceIn(0, MAX_RETRY_ATTEMPTS)
        val raw = BASE_BACKOFF_MS * 2.0.pow(clampedAttempt.toDouble()).toLong()
        return min(raw, MAX_BACKOFF_MS)
    }

    fun shouldRetry(attemptCount: Int): Boolean = attemptCount < MAX_RETRY_ATTEMPTS

    /**
     * Deterministic idempotency key for Quick Capture submissions so repeated
     * taps or offline retries within the same 10-minute window never duplicate records.
     */
    fun computeCaptureIdempotencyKey(
        userId: String,
        captureType: String,
        rawText: String,
        timeBucketEpochMs: Long
    ): String {
        val tenMinuteBucket = timeBucketEpochMs / (10 * 60_000L)
        val normalized = "${userId.trim()}|${captureType.trim().uppercase()}|${rawText.trim().lowercase().replace(Regex("\\s+"), " ")}|$tenMinuteBucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return "cap_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
