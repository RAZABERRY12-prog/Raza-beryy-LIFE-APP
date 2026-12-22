package com.example.data.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.repository.LifeOsRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Battery-conscious WorkManager worker that drains pending offline outbox ops
 * only when the device is connected and authenticated.
 */
class OfflineSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val db = LifeOsLocalDatabase.getInstance(applicationContext)
        val engine = OfflineSyncEngine(applicationContext, db.offlineDao())
        val repo = LifeOsRepository(applicationContext)
        return try {
            engine.flushPendingOps(userId = uid, repo = repo, forceManualRetry = false)
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < ConflictResolver.MAX_RETRY_ATTEMPTS) Result.retry()
            else Result.failure()
        }
    }
}
