package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.DashboardLayoutConfig
import com.example.data.model.FocusSession
import com.example.data.model.VaultFolder
import com.example.data.model.VaultItem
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

class Phase3Repository(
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

    fun observeFocusSessions(uid: String): Flow<List<FocusSession>> =
        observeList(uid, "focus_sessions", FocusSession::class.java)

    fun observeVaultFolders(uid: String): Flow<List<VaultFolder>> =
        observeList(uid, "vault_folders", VaultFolder::class.java)

    fun observeVaultItems(uid: String): Flow<List<VaultItem>> =
        observeList(uid, "vault_items", VaultItem::class.java)

    fun observeDashboardLayouts(uid: String): Flow<List<DashboardLayoutConfig>> =
        observeList(uid, "dashboard_layouts", DashboardLayoutConfig::class.java)

    suspend fun saveFocusSession(session: FocusSession): Result<Unit> {
        val docId = session.id.ifBlank { "fs_${System.currentTimeMillis()}" }
        return upsert("focus_sessions", docId) { isCreate ->
            session.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun saveVaultFolder(folder: VaultFolder): Result<Unit> {
        val docId = folder.id.ifBlank { "vf_${System.currentTimeMillis()}" }
        return upsert("vault_folders", docId) { isCreate ->
            folder.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun saveVaultItem(item: VaultItem): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = item.id.ifBlank { "vi_${System.currentTimeMillis()}" }
        val json = JSONObject().apply {
            put("userId", uid)
            put("title", item.title.take(160))
            put("itemType", item.itemType)
            put("content", item.content.take(4000))
            put("tags", item.tags.take(240))
            put("date", item.date)
        }.toString()
        runCatching { syncEngine.cacheRecord(uid, "vault_items", docId, json, "SYNCED") }
        return upsert("vault_items", docId) { isCreate ->
            item.copy(userId = uid).toFirestoreMap(isCreate)
        }
    }

    suspend fun deleteVaultItem(itemId: String): Result<Unit> = delete("vault_items", itemId)

    suspend fun saveDashboardLayout(layout: DashboardLayoutConfig): Result<Unit> {
        val docId = layout.id.ifBlank { "lay_${System.currentTimeMillis()}" }
        return upsert("dashboard_layouts", docId) { isCreate ->
            layout.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private suspend fun upsert(
        sub: String,
        docId: String,
        payloadBuilder: (Boolean) -> Map<String, Any>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection(sub).document(docId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) ref.set(payloadBuilder(true)).await()
            else ref.update(payloadBuilder(false)).await()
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
