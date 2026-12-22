package com.example.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.repository.LifeOsRepository
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class SyncStatusKind {
    OFFLINE,
    SYNCING,
    SYNCED,
    FAILED,
    CONFLICT
}

data class SyncStatusSnapshot(
    val kind: SyncStatusKind = SyncStatusKind.SYNCED,
    val isOnline: Boolean = true,
    val pendingCount: Int = 0,
    val conflictCount: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val lastError: String? = null
)

/**
 * Coordinates offline-first encrypted local caching, ConnectivityManager observation,
 * idempotent outbox queueing, bounded exponential retries, and conflict-preserving sync.
 */
class OfflineSyncEngine(
    private val context: Context,
    private val dao: LifeOsOfflineDao,
    private val cipher: PayloadCipher = AndroidKeystoreCipher()
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _status = MutableStateFlow(
        SyncStatusSnapshot(
            isOnline = checkCurrentlyOnline(),
            kind = if (checkCurrentlyOnline()) SyncStatusKind.SYNCED else SyncStatusKind.OFFLINE
        )
    )
    val status: StateFlow<SyncStatusSnapshot> = _status.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun startNetworkMonitoring(onBackOnline: () -> Unit = {}) {
        if (networkCallback != null || connectivityManager == null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val current = _status.value
                _status.value = current.copy(
                    isOnline = true,
                    kind = if (current.conflictCount > 0) SyncStatusKind.CONFLICT
                    else if (current.pendingCount > 0) SyncStatusKind.SYNCING
                    else SyncStatusKind.SYNCED
                )
                onBackOnline()
            }

            override fun onLost(network: Network) {
                _status.value = _status.value.copy(
                    isOnline = false,
                    kind = SyncStatusKind.OFFLINE
                )
            }
        }
        networkCallback = callback
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, callback)
        }
    }

    fun stopNetworkMonitoring() {
        val cb = networkCallback ?: return
        runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    fun checkCurrentlyOnline(): Boolean {
        val cm = connectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun encodePayload(collectionName: String, rawJson: String): Pair<String, Boolean> {
        return if (SensitiveCollectionPolicy.isSensitive(collectionName)) {
            cipher.encrypt(rawJson) to true
        } else {
            rawJson to false
        }
    }

    fun decodePayload(storedJson: String, isEncrypted: Boolean): String {
        return if (isEncrypted) cipher.decrypt(storedJson) else storedJson
    }

    suspend fun cacheRecord(
        userId: String,
        collectionName: String,
        docId: String,
        payloadJson: String,
        syncState: String = "SYNCED"
    ) {
        val (encoded, isEncrypted) = encodePayload(collectionName, payloadJson)
        dao.upsertCachedRecord(
            CachedRecordEntity(
                cacheKey = "$userId:$collectionName:$docId",
                userId = userId,
                collectionName = collectionName,
                docId = docId,
                payloadJson = encoded,
                isSensitiveEncrypted = isEncrypted,
                updatedAtMs = System.currentTimeMillis(),
                syncState = syncState
            )
        )
    }

    suspend fun enqueueOutboxOp(
        userId: String,
        opId: String,
        collectionName: String,
        docId: String,
        operation: String,
        payloadJson: String,
        basePayloadJson: String = "{}",
        baseUpdatedAtMs: Long = 0L
    ) {
        val (encoded, isEncrypted) = encodePayload(collectionName, payloadJson)
        dao.upsertPendingOp(
            PendingSyncOpEntity(
                opId = opId,
                userId = userId,
                collectionName = collectionName,
                docId = docId,
                operation = operation,
                payloadJson = encoded,
                basePayloadJson = basePayloadJson,
                isSensitiveEncrypted = isEncrypted,
                baseUpdatedAtMs = baseUpdatedAtMs,
                createdAtMs = System.currentTimeMillis(),
                attemptCount = 0,
                nextRetryAtMs = 0L,
                status = "PENDING"
            )
        )
        cacheRecord(userId, collectionName, docId, payloadJson, syncState = "PENDING_LOCAL")
        refreshCounts(userId)
        scheduleBackgroundSync()
    }

    fun scheduleBackgroundSync() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val work = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                SYNC_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                work
            )
        }
    }

    suspend fun refreshCounts(userId: String) {
        val pending = dao.observePendingCount(userId).firstOrNull() ?: 0
        val conflicts = dao.observeConflictCount(userId).firstOrNull() ?: 0
        val online = checkCurrentlyOnline()
        val current = _status.value
        val nextKind = when {
            !online -> SyncStatusKind.OFFLINE
            conflicts > 0 -> SyncStatusKind.CONFLICT
            pending > 0 && current.kind == SyncStatusKind.FAILED -> SyncStatusKind.FAILED
            pending > 0 -> SyncStatusKind.SYNCING
            else -> SyncStatusKind.SYNCED
        }
        _status.value = current.copy(
            isOnline = online,
            pendingCount = pending,
            conflictCount = conflicts,
            kind = nextKind
        )
    }

    suspend fun flushPendingOps(
        userId: String,
        repo: LifeOsRepository,
        forceManualRetry: Boolean = false
    ): Result<Int> {
        val online = checkCurrentlyOnline()
        if (!online) {
            refreshCounts(userId)
            return Result.success(0)
        }

        val now = System.currentTimeMillis()
        val ops = if (forceManualRetry) {
            dao.getAllPendingOrFailedOps(userId).filter { it.status != "CONFLICT" }
        } else {
            dao.getReadyPendingOps(userId, now)
        }

        if (ops.isEmpty()) {
            refreshCounts(userId)
            return Result.success(0)
        }

        _status.value = _status.value.copy(
            isOnline = true,
            kind = SyncStatusKind.SYNCING,
            lastError = null
        )

        var syncedCount = 0
        var anyFailed = false
        var lastErrMsg: String? = null

        for (op in ops) {
            try {
                val decodedJson = decodePayload(op.payloadJson, op.isSensitiveEncrypted)
                val map = jsonToFirestoreMap(decodedJson)
                if (op.operation == "UPSERT") {
                    val outcome = repo.applySyncedOutboxUpsert(
                        collectionName = op.collectionName,
                        docId = op.docId,
                        fields = map,
                        baseUpdatedAtMs = op.baseUpdatedAtMs
                    )
                    if (outcome.isSuccess) {
                        dao.deletePendingOp(op.opId)
                        if (op.collectionName == "quick_captures") {
                            dao.updateLocalCaptureSyncState(op.docId, "SYNCED")
                        }
                        cacheRecord(userId, op.collectionName, op.docId, decodedJson, syncState = "SYNCED")
                        syncedCount++
                    } else {
                        val err = outcome.exceptionOrNull()
                        val msg = err?.message ?: "Sync failed"
                        if (msg.startsWith("CONFLICT:")) {
                            dao.upsertPendingOp(op.copy(status = "CONFLICT", lastError = msg))
                        } else {
                            handleOpFailure(op, msg)
                            anyFailed = true
                            lastErrMsg = msg
                        }
                    }
                } else if (op.operation == "DELETE") {
                    val outcome = repo.applySyncedOutboxDelete(op.collectionName, op.docId)
                    if (outcome.isSuccess) {
                        dao.deletePendingOp(op.opId)
                        dao.deleteCachedRecord(userId, op.collectionName, op.docId)
                        syncedCount++
                    } else {
                        val msg = outcome.exceptionOrNull()?.message ?: "Delete sync failed"
                        handleOpFailure(op, msg)
                        anyFailed = true
                        lastErrMsg = msg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "Unexpected offline sync error"
                handleOpFailure(op, msg)
                anyFailed = true
                lastErrMsg = msg
            }
        }

        val pending = dao.observePendingCount(userId).firstOrNull() ?: 0
        val conflicts = dao.observeConflictCount(userId).firstOrNull() ?: 0
        _status.value = SyncStatusSnapshot(
            kind = when {
                conflicts > 0 -> SyncStatusKind.CONFLICT
                anyFailed -> SyncStatusKind.FAILED
                pending > 0 -> SyncStatusKind.SYNCING
                else -> SyncStatusKind.SYNCED
            },
            isOnline = true,
            pendingCount = pending,
            conflictCount = conflicts,
            lastSyncedAtMs = if (syncedCount > 0 || pending == 0) System.currentTimeMillis() else _status.value.lastSyncedAtMs,
            lastError = lastErrMsg
        )
        return Result.success(syncedCount)
    }

    private suspend fun handleOpFailure(op: PendingSyncOpEntity, errorMsg: String) {
        val nextAttempt = op.attemptCount + 1
        val delayMs = ConflictResolver.computeBackoffMs(nextAttempt)
        val newStatus = if (ConflictResolver.shouldRetry(nextAttempt)) "PENDING" else "FAILED"
        dao.upsertPendingOp(
            op.copy(
                attemptCount = nextAttempt,
                nextRetryAtMs = System.currentTimeMillis() + delayMs,
                lastError = errorMsg.take(240),
                status = newStatus
            )
        )
        if (op.collectionName == "quick_captures" && newStatus == "FAILED") {
            dao.updateLocalCaptureSyncState(op.docId, "FAILED")
        }
    }

    suspend fun clearAllUserLocalData(userId: String) {
        dao.clearUserCache(userId)
        dao.clearUserPendingOps(userId)
        dao.clearUserCaptures(userId)
        _status.value = SyncStatusSnapshot(isOnline = checkCurrentlyOnline())
    }

    private fun jsonToFirestoreMap(json: String): Map<String, Any> {
        val obj = JSONObject(json)
        val result = mutableMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            if (v != null && v != JSONObject.NULL && k != "createdAt" && k != "updatedAt") {
                result[k] = v
            }
        }
        result["updatedAt"] = FieldValue.serverTimestamp()
        return result
    }

    companion object {
        const val SYNC_WORK_NAME = "razaberry_offline_sync_outbox"
    }
}
