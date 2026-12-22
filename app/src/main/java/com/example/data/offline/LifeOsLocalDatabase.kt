package com.example.data.offline

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_records")
data class CachedRecordEntity(
    @PrimaryKey val cacheKey: String, // "${userId}:${collectionName}:${docId}"
    val userId: String,
    val collectionName: String,
    val docId: String,
    val payloadJson: String,
    val isSensitiveEncrypted: Boolean,
    val updatedAtMs: Long,
    val syncState: String // SYNCED | PENDING_LOCAL | CONFLICT
)

@Entity(tableName = "pending_sync_ops")
data class PendingSyncOpEntity(
    @PrimaryKey val opId: String, // deterministic idempotency key
    val userId: String,
    val collectionName: String,
    val docId: String,
    val operation: String, // UPSERT | DELETE
    val payloadJson: String,
    val basePayloadJson: String = "{}",
    val isSensitiveEncrypted: Boolean = false,
    val baseUpdatedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val attemptCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val lastError: String? = null,
    val status: String = "PENDING" // PENDING | SYNCING | CONFLICT | FAILED
)

@Entity(tableName = "local_captures")
data class LocalCaptureEntity(
    @PrimaryKey val captureId: String, // deterministic hash preventing duplicate submits
    val userId: String,
    val captureType: String,
    val rawText: String,
    val targetModule: String,
    val category: String,
    val suggestedDate: String,
    val amountInr: Double?,
    val attachmentUri: String,
    val syncState: String, // SYNCED | PENDING_LOCAL | FAILED
    val createdAtMs: Long
)

@Dao
interface LifeOsOfflineDao {

    @Query("SELECT * FROM cached_records WHERE userId = :userId AND collectionName = :collectionName ORDER BY updatedAtMs DESC")
    fun observeCachedCollection(userId: String, collectionName: String): Flow<List<CachedRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedRecord(record: CachedRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedRecords(records: List<CachedRecordEntity>)

    @Query("DELETE FROM cached_records WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId")
    suspend fun deleteCachedRecord(userId: String, collectionName: String, docId: String)

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId ORDER BY createdAtMs ASC")
    fun observePendingOps(userId: String): Flow<List<PendingSyncOpEntity>>

    @Query("SELECT COUNT(*) FROM pending_sync_ops WHERE userId = :userId AND status IN ('PENDING', 'SYNCING', 'FAILED')")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_sync_ops WHERE userId = :userId AND status = 'CONFLICT'")
    fun observeConflictCount(userId: String): Flow<Int>

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId AND status IN ('PENDING', 'FAILED') AND nextRetryAtMs <= :nowMs ORDER BY createdAtMs ASC")
    suspend fun getReadyPendingOps(userId: String, nowMs: Long): List<PendingSyncOpEntity>

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId AND status IN ('PENDING', 'FAILED', 'CONFLICT') ORDER BY createdAtMs ASC")
    suspend fun getAllPendingOrFailedOps(userId: String): List<PendingSyncOpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingOp(op: PendingSyncOpEntity)

    @Query("DELETE FROM pending_sync_ops WHERE opId = :opId")
    suspend fun deletePendingOp(opId: String)

    @Query("SELECT * FROM local_captures WHERE userId = :userId ORDER BY createdAtMs DESC LIMIT 50")
    fun observeLocalCaptures(userId: String): Flow<List<LocalCaptureEntity>>

    @Query("SELECT * FROM local_captures WHERE captureId = :captureId LIMIT 1")
    suspend fun getLocalCaptureById(captureId: String): LocalCaptureEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocalCaptureIfNew(capture: LocalCaptureEntity): Long

    @Query("UPDATE local_captures SET syncState = :syncState WHERE captureId = :captureId")
    suspend fun updateLocalCaptureSyncState(captureId: String, syncState: String)

    @Query("DELETE FROM cached_records WHERE userId = :userId")
    suspend fun clearUserCache(userId: String)

    @Query("DELETE FROM pending_sync_ops WHERE userId = :userId")
    suspend fun clearUserPendingOps(userId: String)

    @Query("DELETE FROM local_captures WHERE userId = :userId")
    suspend fun clearUserCaptures(userId: String)
}

@Database(
    entities = [
        CachedRecordEntity::class,
        PendingSyncOpEntity::class,
        LocalCaptureEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifeOsLocalDatabase : RoomDatabase() {
    abstract fun offlineDao(): LifeOsOfflineDao

    companion object {
        @Volatile
        private var INSTANCE: LifeOsLocalDatabase? = null

        fun getInstance(context: Context): LifeOsLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeOsLocalDatabase::class.java,
                    "razaberry_lifeos_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
