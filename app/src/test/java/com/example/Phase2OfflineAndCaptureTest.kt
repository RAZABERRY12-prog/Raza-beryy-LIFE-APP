package com.example

import com.example.data.model.QuickCaptureRouter
import com.example.data.model.QuickCaptureType
import com.example.data.offline.ConflictResolutionOutcome
import com.example.data.offline.ConflictResolver
import com.example.data.offline.SensitiveCollectionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2OfflineAndCaptureTest {

    @Test
    fun conflictResolver_autoMergesDisjointEdits() {
        val base = mapOf<String, Any?>("title" to "DSA Study", "status" to "PENDING", "doneMeans" to "2 problems")
        val local = mapOf<String, Any?>("title" to "DSA Study", "status" to "DONE", "doneMeans" to "2 problems")
        val remote = mapOf<String, Any?>("title" to "DSA Study", "status" to "PENDING", "doneMeans" to "3 problems")

        val res = ConflictResolver.resolveFieldMaps(
            base = base,
            local = local,
            remote = remote,
            remoteUpdatedAtMs = 2_000L,
            baseUpdatedAtMs = 1_000L
        )
        assertEquals(ConflictResolutionOutcome.AUTO_MERGED, res.outcome)
        assertEquals("DONE", res.mergedFields["status"])
        assertEquals("3 problems", res.mergedFields["doneMeans"])
        assertTrue(res.conflictingFields.isEmpty())
    }

    @Test
    fun conflictResolver_preservesBothVersionsOnSameFieldConflict() {
        val base = mapOf<String, Any?>("title" to "OS Notes", "status" to "PENDING")
        val local = mapOf<String, Any?>("title" to "OS Paging", "status" to "PENDING")
        val remote = mapOf<String, Any?>("title" to "OS Deadlocks", "status" to "PENDING")

        val res = ConflictResolver.resolveFieldMaps(
            base = base,
            local = local,
            remote = remote,
            remoteUpdatedAtMs = 5_000L,
            baseUpdatedAtMs = 1_000L
        )
        assertEquals(ConflictResolutionOutcome.CONFLICT_PRESERVED, res.outcome)
        assertEquals(listOf("title"), res.conflictingFields)
    }

    @Test
    fun boundedExponentialBackoff_capsAndStopsRetrying() {
        assertEquals(2_000L, ConflictResolver.computeBackoffMs(0))
        assertEquals(4_000L, ConflictResolver.computeBackoffMs(1))
        assertEquals(8_000L, ConflictResolver.computeBackoffMs(2))
        assertTrue(ConflictResolver.computeBackoffMs(99) <= ConflictResolver.MAX_BACKOFF_MS)
        assertTrue(ConflictResolver.shouldRetry(0))
        assertTrue(ConflictResolver.shouldRetry(ConflictResolver.MAX_RETRY_ATTEMPTS - 1))
        assertFalse(ConflictResolver.shouldRetry(ConflictResolver.MAX_RETRY_ATTEMPTS))
    }

    @Test
    fun quickCaptureIdempotencyKey_deduplicatesWithinSameWindow() {
        val k1 = ConflictResolver.computeCaptureIdempotencyKey("uid1", "EXPENSE", "Paid ₹180 lunch", 1_000_000L)
        val k2 = ConflictResolver.computeCaptureIdempotencyKey("uid1", "expense", "  paid   ₹180   lunch ", 1_050_000L)
        val k3 = ConflictResolver.computeCaptureIdempotencyKey("uid1", "EXPENSE", "Paid ₹220 lunch", 1_000_000L)
        val k4 = ConflictResolver.computeCaptureIdempotencyKey("uid2", "EXPENSE", "Paid ₹180 lunch", 1_000_000L)

        assertEquals(k1, k2)
        assertNotEquals(k1, k3)
        assertNotEquals(k1, k4)
    }

    @Test
    fun quickCaptureRouter_classifiesAllEightTypesOffline() {
        val expense = QuickCaptureRouter.suggestOffline("Paid ₹240 lunch at canteen", "2026-12-21")
        assertEquals(QuickCaptureType.EXPENSE, expense.captureType)
        assertEquals("Finance", expense.targetModule)
        assertEquals("Food", expense.category)
        assertEquals(240.0, expense.amountInr ?: 0.0, 0.01)

        assertEquals(
            QuickCaptureType.REMINDER,
            QuickCaptureRouter.suggestOffline("Remind me lab record submission due tomorrow", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.MILESTONE,
            QuickCaptureRouter.suggestOffline("Shipped v1 prototype milestone", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.GOAL,
            QuickCaptureRouter.suggestOffline("Goal: solve 150 DSA problems this year", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.IDEA,
            QuickCaptureRouter.suggestOffline("Startup idea: automated lab attendance summary", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.LEARNING,
            QuickCaptureRouter.suggestOffline("Learned why LRU thrashing happens under low frames", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.TASK,
            QuickCaptureRouter.suggestOffline("Finish C pointer practice task", "2026-12-21").captureType
        )
        assertEquals(
            QuickCaptureType.NOTE,
            QuickCaptureRouter.suggestOffline("Library quiet corner on 3rd floor", "2026-12-21").captureType
        )
    }

    @Test
    fun sensitiveCollectionPolicy_marksPrivateCollectionsForEncryption() {
        assertTrue(SensitiveCollectionPolicy.isSensitive("her_data"))
        assertTrue(SensitiveCollectionPolicy.isSensitive("journal_entries"))
        assertTrue(SensitiveCollectionPolicy.isSensitive("vault_items"))
        assertTrue(SensitiveCollectionPolicy.isSensitive("finance_transactions"))
        assertTrue(SensitiveCollectionPolicy.isSensitive("security_events"))
        assertFalse(SensitiveCollectionPolicy.isSensitive("schedule_blocks"))
    }
}
