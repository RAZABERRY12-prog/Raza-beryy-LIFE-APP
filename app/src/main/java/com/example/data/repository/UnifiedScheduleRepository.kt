package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ExamPrepPlan
import com.example.data.model.IntegrationState
import com.example.data.model.ProductivityPattern
import com.example.data.model.SmartNotification
import com.example.data.model.UnifiedTask
import com.example.data.offline.OfflineSyncEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class UnifiedScheduleRepository(
    private val db: FirebaseFirestore,
    private val syncEngine: OfflineSyncEngine,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeList(uid: String, sub: String, clazz: Class<T>): Flow<List<T>> = flow {
        val path = "users/$uid/$sub"
        emitAll(
            userDoc(uid).collection(sub)
                .snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeTasks(uid: String): Flow<List<UnifiedTask>> =
        observeList(uid, "unified_tasks", UnifiedTask::class.java)

    fun observeIntegrations(uid: String): Flow<List<IntegrationState>> =
        observeList(uid, "integration_states", IntegrationState::class.java)

    fun observeNotifications(uid: String): Flow<List<SmartNotification>> =
        observeList(uid, "smart_notifications", SmartNotification::class.java)

    fun observeExamPlans(uid: String): Flow<List<ExamPrepPlan>> =
        observeList(uid, "exam_prep_plans", ExamPrepPlan::class.java)

    fun observeProductivityPattern(uid: String): Flow<ProductivityPattern> =
        observeList(uid, "productivity_patterns", ProductivityPattern::class.java)
            .map { list -> list.firstOrNull { it.id == "default" } ?: list.firstOrNull() ?: ProductivityPattern(userId = uid) }

    suspend fun saveTask(task: UnifiedTask): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = task.id.ifBlank { "ut_${System.currentTimeMillis()}_${(100..999).random()}" }
        val cacheJson = JSONObject().apply {
            put("userId", uid)
            put("title", task.title.take(160))
            put("category", task.category)
            put("deadlineDate", task.deadlineDate)
            put("priorityLevel", task.priorityLevel)
            put("status", task.status)
        }.toString()
        runCatching { syncEngine.cacheRecord(uid, "unified_tasks", docId, cacheJson, "PENDING") }
        val result = upsert("unified_tasks", docId) { isCreate ->
            task.copy(id = docId, userId = uid).toFirestoreMap(isCreate)
        }
        val finalSyncState = if (result.isSuccess) "SYNCED" else "FAILED"
        runCatching { syncEngine.cacheRecord(uid, "unified_tasks", docId, cacheJson, finalSyncState) }
        return result.map { docId }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> = delete("unified_tasks", taskId)

    suspend fun saveIntegration(state: IntegrationState): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = state.providerKey.ifBlank { state.id.ifBlank { "int_${System.currentTimeMillis()}" } }
        return upsert("integration_states", docId) { isCreate ->
            state.copy(id = docId, userId = uid).toFirestoreMap(isCreate)
        }
    }

    suspend fun saveNotification(item: SmartNotification): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = item.id.ifBlank { "ntf_${System.currentTimeMillis()}_${(10..99).random()}" }
        return upsert("smart_notifications", docId) { isCreate ->
            item.copy(id = docId, userId = uid).toFirestoreMap(isCreate)
        }
    }

    suspend fun saveExamPlan(plan: ExamPrepPlan): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = plan.id.ifBlank { "exp_${System.currentTimeMillis()}" }
        return upsert("exam_prep_plans", docId) { isCreate ->
            plan.copy(id = docId, userId = uid).toFirestoreMap(isCreate)
        }
    }

    suspend fun deleteExamPlan(planId: String): Result<Unit> = delete("exam_prep_plans", planId)

    suspend fun saveProductivityPattern(pattern: ProductivityPattern): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return upsert("productivity_patterns", "default") { isCreate ->
            pattern.copy(id = "default", userId = uid).toFirestoreMap(isCreate)
        }
    }

    private suspend fun upsert(
        sub: String,
        docId: String,
        builder: (Boolean) -> Map<String, Any>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection(sub).document(docId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) ref.set(builder(true)).await()
            else ref.update(builder(false)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    private suspend fun delete(sub: String, docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection(sub).document(docId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }
}
