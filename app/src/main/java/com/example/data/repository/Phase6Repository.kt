package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AiMemorySettings
import com.example.data.model.BlockedUser
import com.example.data.model.ConnectGroup
import com.example.data.model.DeviceSession
import com.example.data.model.ModerationReport
import com.example.data.model.SecurityEvent
import com.example.data.model.WellbeingSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
import java.time.Instant

class Phase6Repository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeOwnerList(uid: String, sub: String, clazz: Class<T>): Flow<List<T>> = flow {
        val path = "users/$uid/$sub"
        emitAll(
            userDoc(uid).collection(sub)
                .snapshots()
                .map { it.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDeviceSessions(uid: String): Flow<List<DeviceSession>> =
        observeOwnerList(uid, "device_sessions", DeviceSession::class.java)

    fun observeSecurityEvents(uid: String): Flow<List<SecurityEvent>> =
        observeOwnerList(uid, "security_events", SecurityEvent::class.java)

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> =
        observeOwnerList(uid, "blocked_users", BlockedUser::class.java)

    fun observeAiMemorySettings(uid: String): Flow<AiMemorySettings> =
        observeOwnerList(uid, "ai_memory_settings", AiMemorySettings::class.java)
            .map { list -> list.firstOrNull { it.id == "default" } ?: list.firstOrNull() ?: AiMemorySettings(userId = uid) }

    fun observeWellbeingSettings(uid: String): Flow<WellbeingSettings> =
        observeOwnerList(uid, "wellbeing_settings", WellbeingSettings::class.java)
            .map { list -> list.firstOrNull { it.id == "default" } ?: list.firstOrNull() ?: WellbeingSettings(userId = uid) }

    fun observeMyConnectGroups(uid: String): Flow<List<ConnectGroup>> = flow {
        emitAll(
            db.collection("connect_groups")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(ConnectGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "connect_groups")
                    throw error
                }
        )
    }

    suspend fun saveDeviceSession(session: DeviceSession): Result<Unit> {
        val docId = session.id.ifBlank { "dev_${System.currentTimeMillis()}" }
        return upsertOwner("device_sessions", docId) { isCreate ->
            session.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun logSecurityEvent(eventType: String, summary: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "sec_${System.currentTimeMillis()}"
        val ev = SecurityEvent(
            id = docId,
            userId = uid,
            eventType = eventType,
            summary = summary,
            dateIso = Instant.now().toString()
        )
        return upsertOwner("security_events", docId) { isCreate -> ev.toFirestoreMap(isCreate) }
    }

    suspend fun saveAiMemorySettings(settings: AiMemorySettings): Result<Unit> =
        upsertOwner("ai_memory_settings", "default") { isCreate ->
            settings.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }

    suspend fun saveWellbeingSettings(settings: WellbeingSettings): Result<Unit> =
        upsertOwner("wellbeing_settings", "default") { isCreate ->
            settings.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }

    suspend fun blockUser(blockedUid: String, blockedName: String, reason: String): Result<Unit> {
        val docId = blockedUid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "blk_${System.currentTimeMillis()}" }
        return upsertOwner("blocked_users", docId) { isCreate ->
            BlockedUser(
                userId = requireUid(),
                blockedUid = blockedUid,
                blockedName = blockedName,
                reason = reason
            ).toFirestoreMap(isCreate)
        }
    }

    suspend fun unblockUser(blockedDocId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("blocked_users").document(blockedDocId)
        return try {
            ref.delete().await()
            logSecurityEvent("USER_UNBLOCKED", "Removed user block entry")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun fileModerationReport(targetUid: String, targetType: String, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "rep_${System.currentTimeMillis()}"
        return try {
            val report = ModerationReport(
                reporterUid = uid,
                targetUid = targetUid,
                targetType = targetType,
                reason = reason,
                status = "OPEN"
            )
            db.collection("moderation_reports").document(docId).set(report.toFirestoreMap(true)).await()
            logSecurityEvent("REPORT_FILED", "Submitted moderation report for $targetType")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "moderation_reports/$docId")
            Result.failure(e)
        }
    }

    suspend fun createConnectGroup(name: String, groupType: String, description: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "grp_${System.currentTimeMillis()}"
        val code = "GRP-${uid.take(3).uppercase()}${(100..999).random()}"
        return try {
            val grp = ConnectGroup(
                id = docId,
                name = name,
                groupType = groupType,
                description = description,
                adminUid = uid,
                memberUids = listOf(uid),
                inviteCode = code
            )
            db.collection("connect_groups").document(docId).set(grp.toFirestoreMap(true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "connect_groups/$docId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupDiscussion(group: ConnectGroup, note: String): Result<Unit> {
        return try {
            db.collection("connect_groups").document(group.id).update(
                mapOf(
                    "discussionNote" to note.take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "connect_groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun leaveConnectGroup(group: ConnectGroup): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val remaining = group.memberUids.filterNot { it == uid }
            if (remaining.isEmpty()) {
                db.collection("connect_groups").document(group.id).delete().await()
            } else {
                db.collection("connect_groups").document(group.id).update(
                    mapOf(
                        "memberUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "connect_groups/${group.id}")
            Result.failure(e)
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private suspend fun upsertOwner(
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
}
