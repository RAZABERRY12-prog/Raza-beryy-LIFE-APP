package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.HandbookCatalog
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AcademicSubject
import com.example.data.model.AnnualResolution
import com.example.data.model.CommunityPost
import com.example.data.model.DayLog
import com.example.data.model.FriendRequest
import com.example.data.model.Friendship
import com.example.data.model.HaradaCell
import com.example.data.model.HerRecord
import com.example.data.model.JournalEntry
import com.example.data.model.PostVisibility
import com.example.data.model.PublicProfile
import com.example.data.model.QuickCaptureItem
import com.example.data.model.RevisionItem
import com.example.data.model.ScheduleBlock
import com.example.data.model.SharedActivity
import com.example.data.model.SharedSchedule
import com.example.data.model.SkillEvidence
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutLog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class LifeOsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSubcollectionFlow(
        uid: String,
        subcollection: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeScheduleBlocks(uid: String): Flow<List<ScheduleBlock>> =
        safeSubcollectionFlow(uid, "schedule_blocks", ScheduleBlock::class.java)

    fun observeDayLogs(uid: String): Flow<List<DayLog>> =
        safeSubcollectionFlow(uid, "day_logs", DayLog::class.java)

    fun observeSubjects(uid: String): Flow<List<AcademicSubject>> =
        safeSubcollectionFlow(uid, "subjects", AcademicSubject::class.java)

    fun observeRevisions(uid: String): Flow<List<RevisionItem>> =
        safeSubcollectionFlow(uid, "revisions", RevisionItem::class.java)

    fun observeWorkouts(uid: String): Flow<List<WorkoutLog>> =
        safeSubcollectionFlow(uid, "workouts", WorkoutLog::class.java)

    fun observeHaradaCells(uid: String): Flow<List<HaradaCell>> =
        safeSubcollectionFlow(uid, "harada_goals", HaradaCell::class.java)

    fun observeResolutions(uid: String): Flow<List<AnnualResolution>> =
        safeSubcollectionFlow(uid, "resolutions", AnnualResolution::class.java)

    fun observeSkillEvidence(uid: String): Flow<List<SkillEvidence>> =
        safeSubcollectionFlow(uid, "skill_evidence", SkillEvidence::class.java)

    fun observeJournalEntries(uid: String): Flow<List<JournalEntry>> =
        safeSubcollectionFlow(uid, "journal_entries", JournalEntry::class.java)

    fun observeHerRecords(uid: String): Flow<List<HerRecord>> =
        safeSubcollectionFlow(uid, "her_data", HerRecord::class.java)

    fun observeQuickCaptures(uid: String): Flow<List<QuickCaptureItem>> =
        safeSubcollectionFlow(uid, "quick_captures", QuickCaptureItem::class.java)

    // --- Profile & Public Profile Sync (Never leaks HER data) ---
    suspend fun saveProfile(profile: UserProfile, doingNow: String = "Active on LifeOS"): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(uid == profile.userId || profile.userId.isBlank()) { "User mismatch" }
            val normalized = profile.copy(
                userId = uid,
                razaberryId = profile.razaberryId.ifBlank { "USER-${uid.take(6).uppercase()}" },
                username = profile.username.ifBlank { "user_${uid.take(5).lowercase()}" }
            )
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                userDoc(uid).set(normalized.toFirestoreMap(isCreate = true)).await()
            } else {
                userDoc(uid).update(normalized.toFirestoreMap(isCreate = false)).await()
            }
            val pubRef = db.collection("public_profiles").document(uid)
            val pubSnap = pubRef.get().await()
            val existingPub = if (pubSnap.exists()) pubSnap.toObject(PublicProfile::class.java) else null
            val pubProfile = (existingPub ?: PublicProfile(userId = uid)).copy(
                userId = uid,
                razaberryId = normalized.razaberryId,
                username = normalized.username,
                displayName = normalized.displayName,
                college = normalized.collegeCourse,
                xpTotal = normalized.xpTotal,
                streakDays = normalized.streakDays,
                doingNow = doingNow
            )
            if (!pubSnap.exists()) {
                pubRef.set(pubProfile.toFirestoreMap(isCreate = true)).await()
            } else {
                pubRef.update(pubProfile.toFirestoreMap(isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileStats(xpDelta: Int, streakDays: Int, doingNow: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val userSnap = userDoc(uid).get().await()
            val currentXp = (userSnap.getLong("xpTotal") ?: 0L).toInt()
            val newXp = (currentXp + xpDelta).coerceAtLeast(0)
            userDoc(uid).update(
                mapOf(
                    "xpTotal" to newXp,
                    "streakDays" to streakDays.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val pubUpdates = mutableMapOf<String, Any>(
                "xpTotal" to newXp,
                "streakDays" to streakDays.coerceAtLeast(0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!doingNow.isNullOrBlank()) {
                pubUpdates["doingNow"] = doingNow.take(120)
            }
            db.collection("public_profiles").document(uid).update(pubUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- Schedule Blocks ---
    suspend fun saveScheduleBlocks(blocks: List<ScheduleBlock>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            for (blk in blocks) {
                val id = blk.id.ifBlank { "blk_${System.currentTimeMillis()}_${blk.startMinutes}" }
                val ref = userDoc(uid).collection("schedule_blocks").document(id)
                batch.set(ref, blk.copy(userId = uid).toFirestoreMap(isCreate = true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/schedule_blocks")
            Result.failure(e)
        }
    }

    suspend fun upsertScheduleBlock(block: ScheduleBlock): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = block.id.ifBlank { "blk_${System.currentTimeMillis()}" }
        val ref = userDoc(uid).collection("schedule_blocks").document(docId)
        return try {
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(block.copy(userId = uid).toFirestoreMap(isCreate = true)).await()
            } else {
                ref.update(block.copy(userId = uid).toFirestoreMap(isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteScheduleBlock(blockId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            userDoc(uid).collection("schedule_blocks").document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/schedule_blocks/$blockId")
            Result.failure(e)
        }
    }

    // --- Day Logs ---
    suspend fun saveDayLog(dayLog: DayLog): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = dayLog.date.ifBlank { dayLog.id }
        val ref = userDoc(uid).collection("day_logs").document(docId)
        return try {
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(dayLog.copy(userId = uid).toFirestoreMap(isCreate = true)).await()
            } else {
                ref.update(dayLog.copy(userId = uid).toFirestoreMap(isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- Subjects & Revisions ---
    suspend fun saveSubject(subject: AcademicSubject): Result<Unit> =
        upsertSubcollection("subjects", subject.id.ifBlank { "sub_${System.currentTimeMillis()}" }) { isCreate ->
            subject.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    suspend fun deleteSubject(subjectId: String): Result<Unit> = deleteSubcollectionDoc("subjects", subjectId)

    suspend fun saveRevision(item: RevisionItem): Result<Unit> =
        upsertSubcollection("revisions", item.id.ifBlank { "rev_${System.currentTimeMillis()}" }) { isCreate ->
            item.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    suspend fun deleteRevision(revId: String): Result<Unit> = deleteSubcollectionDoc("revisions", revId)

    // --- Workouts ---
    suspend fun saveWorkoutLog(log: WorkoutLog): Result<Unit> =
        upsertSubcollection("workouts", log.id.ifBlank { "wo_${System.currentTimeMillis()}" }) { isCreate ->
            log.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    // --- Harada Open Window 64 ---
    suspend fun saveHaradaCell(cell: HaradaCell): Result<Unit> {
        val docId = cell.id.ifBlank { "h_${cell.pillarIndex}_${cell.cellIndex}" }
        return upsertSubcollection("harada_goals", docId) { isCreate ->
            cell.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }
    }

    suspend fun seedStarterHaradaChart(mainGoalTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            val centerRef = userDoc(uid).collection("harada_goals").document("h_0_0")
            batch.set(
                centerRef,
                HaradaCell(
                    userId = uid,
                    pillarIndex = 0,
                    cellIndex = 0,
                    title = mainGoalTitle.ifBlank { "Verified CSE Builder & Balanced Human" },
                    fallback2Min = "Review North Star for 60s",
                    dimension = "Discipline & EQ"
                ).toFirestoreMap(isCreate = true)
            )
            HandbookCatalog.haradaStarterPillars.forEach { pillar ->
                val headerRef = userDoc(uid).collection("harada_goals").document("h_${pillar.pillarIndex}_0")
                batch.set(
                    headerRef,
                    HaradaCell(
                        userId = uid,
                        pillarIndex = pillar.pillarIndex,
                        cellIndex = 0,
                        title = pillar.title,
                        fallback2Min = "2-min pillar check",
                        dimension = pillar.dimension
                    ).toFirestoreMap(isCreate = true)
                )
                pillar.starterHabits.forEachIndexed { idx, (habit, fallback) ->
                    val cellIdx = idx + 1
                    val cellRef = userDoc(uid).collection("harada_goals").document("h_${pillar.pillarIndex}_$cellIdx")
                    batch.set(
                        cellRef,
                        HaradaCell(
                            userId = uid,
                            pillarIndex = pillar.pillarIndex,
                            cellIndex = cellIdx,
                            title = habit,
                            fallback2Min = fallback,
                            dimension = pillar.dimension
                        ).toFirestoreMap(isCreate = true)
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/harada_goals")
            Result.failure(e)
        }
    }

    // --- Annual Resolutions ---
    suspend fun saveResolution(resolution: AnnualResolution): Result<Unit> =
        upsertSubcollection("resolutions", resolution.id.ifBlank { "res_${System.currentTimeMillis()}" }) { isCreate ->
            resolution.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    suspend fun deleteResolution(resId: String): Result<Unit> = deleteSubcollectionDoc("resolutions", resId)

    // --- Skill Evidence ---
    suspend fun saveSkillEvidence(evidence: SkillEvidence): Result<Unit> =
        upsertSubcollection("skill_evidence", evidence.id.ifBlank { "ev_${System.currentTimeMillis()}" }) { isCreate ->
            evidence.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    // --- Private Journal, Ethics, Reading, Speaking, Fintech, Worksheets ---
    suspend fun saveJournalEntry(entry: JournalEntry): Result<Unit> =
        upsertSubcollection("journal_entries", entry.id.ifBlank { "j_${System.currentTimeMillis()}" }) { isCreate ->
            entry.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    suspend fun deleteJournalEntry(entryId: String): Result<Unit> = deleteSubcollectionDoc("journal_entries", entryId)

    // --- Quick Capture (Owner-only intake log) ---
    suspend fun saveQuickCapture(item: QuickCaptureItem): Result<Unit> {
        val docId = item.id.ifBlank { item.idempotencyKey.ifBlank { "cap_${System.currentTimeMillis()}" } }
        return upsertSubcollection("quick_captures", docId) { isCreate ->
            item.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }
    }

    // --- Offline-First Outbox Reconciliation Hooks (with basic conflict check) ---
    suspend fun applySyncedOutboxUpsert(
        collectionName: String,
        docId: String,
        fields: Map<String, Any>,
        baseUpdatedAtMs: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val allowedCollections = setOf(
            "schedule_blocks", "day_logs", "subjects", "revisions",
            "workouts", "harada_goals", "resolutions", "skill_evidence",
            "journal_entries", "her_data", "quick_captures",
            "focus_sessions", "vault_folders", "vault_items", "dashboard_layouts",
            "finance_transactions", "finance_budgets", "finance_goals",
            "automation_rules", "automation_logs",
            "blocked_users", "device_sessions", "security_events",
            "ai_memory_settings", "wellbeing_settings",
            "unified_tasks", "integration_states", "smart_notifications",
            "exam_prep_plans", "productivity_patterns"
        )
        if (collectionName !in allowedCollections) {
            return Result.failure(IllegalArgumentException("Unsupported outbox collection: $collectionName"))
        }
        val ref = userDoc(uid).collection(collectionName).document(docId)
        return try {
            val snap = ref.get().await()
            val payload = fields.toMutableMap().apply {
                put("userId", uid)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (!snap.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val remoteUpdatedMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                if (baseUpdatedAtMs > 0L && remoteUpdatedMs > baseUpdatedAtMs) {
                    return Result.failure(
                        IllegalStateException("CONFLICT: Remote $collectionName/$docId was edited on another device.")
                    )
                }
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun applySyncedOutboxDelete(collectionName: String, docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            userDoc(uid).collection(collectionName).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/$collectionName/$docId")
            Result.failure(e)
        }
    }

    // --- STRICTLY ISOLATED RAZABERRY HER ---
    suspend fun saveHerRecord(record: HerRecord): Result<Unit> =
        upsertSubcollection("her_data", record.id.ifBlank { "her_${System.currentTimeMillis()}" }) { isCreate ->
            record.copy(userId = requireUserId()).toFirestoreMap(isCreate)
        }

    suspend fun deleteHerRecord(recordId: String): Result<Unit> = deleteSubcollectionDoc("her_data", recordId)

    suspend fun wipeAllHerData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val docs = userDoc(uid).collection("her_data").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/her_data")
            Result.failure(e)
        }
    }

    // --- RAZABERRY CONNECT (Friends, Shared Schedules, Shared Activities) ---
    fun observePublicProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("public_profiles")
                .snapshots()
                .map { it.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "public_profiles")
                    throw error
                }
        )
    }

    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "friend_requests")
                    throw error
                }
        )
    }

    fun observeFriendships(uid: String): Flow<List<Friendship>> = flow {
        emitAll(
            db.collection("friendships")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "friendships")
                    throw error
                }
        )
    }

    fun observeSharedSchedulesForFriend(uid: String): Flow<List<SharedSchedule>> = flow {
        emitAll(
            db.collection("shared_schedules")
                .whereArrayContains("friendUids", uid)
                .snapshots()
                .map { it.toObjects(SharedSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "shared_schedules")
                    throw error
                }
        )
    }

    fun observeSharedActivities(uid: String): Flow<List<SharedActivity>> = flow {
        emitAll(
            db.collection("shared_activities")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(SharedActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "shared_activities")
                    throw error
                }
        )
    }

    fun observeVisibleCommunityPosts(uid: String): Flow<List<CommunityPost>> = flow {
        emitAll(
            db.collection("community_posts")
                .whereEqualTo("visibility", PostVisibility.PUBLIC.name)
                .snapshots()
                .map { it.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "community_posts")
                    throw error
                }
        )
    }

    fun observeOwnCommunityPosts(uid: String): Flow<List<CommunityPost>> = flow {
        emitAll(
            db.collection("community_posts")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { it.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "community_posts")
                    throw error
                }
        )
    }

    suspend fun updateSharingPrivacy(
        shareAcademic: Boolean,
        shareWorkout: Boolean,
        shareStudy: Boolean,
        shareExams: Boolean,
        shareFreeTime: Boolean,
        shareBusyOnly: Boolean,
        shareMeals: Boolean,
        sharingEnabled: Boolean = true,
        sharedDays: String = "Mon,Tue,Wed,Thu,Fri,Sat,Sun",
        connectNotificationsEnabled: Boolean = true
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "shareAcademic" to shareAcademic,
                    "shareWorkout" to shareWorkout,
                    "shareStudy" to shareStudy,
                    "shareExams" to shareExams,
                    "shareFreeTime" to shareFreeTime,
                    "shareBusyOnly" to shareBusyOnly,
                    "shareMeals" to shareMeals,
                    "sharingEnabled" to sharingEnabled,
                    "sharedDays" to sharedDays.take(60),
                    "connectNotificationsEnabled" to connectNotificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun publishSharedSchedule(
        dateStr: String,
        blocks: List<ScheduleBlock>,
        friendUids: List<String>,
        privacy: PublicProfile,
        doingNow: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val dayCode = runCatching {
                java.time.LocalDate.parse(dateStr).dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
            }.getOrDefault("")
            val dayAllowed = privacy.sharedDays.isBlank() || dayCode.isBlank() ||
                privacy.sharedDays.split(",").any { it.trim().equals(dayCode, ignoreCase = true) }

            // NEVER include HER records, private journal/reflection blocks, or user-hidden blocks
            val filtered = if (!privacy.sharingEnabled || !dayAllowed) {
                emptyList()
            } else {
                blocks.filter { b ->
                    if (b.hiddenFromFriends) return@filter false
                    when (b.category) {
                        "College" -> privacy.shareAcademic
                        "Study", "Tech" -> privacy.shareStudy
                        "Workout" -> privacy.shareWorkout
                        "Meals" -> privacy.shareMeals
                        "Break" -> privacy.shareFreeTime
                        "Reflection", "Her" -> false
                        else -> true
                    }
                }.take(30).map { b ->
                    mapOf(
                        "title" to if (privacy.shareBusyOnly) "BUSY" else b.title.take(120),
                        "category" to if (privacy.shareBusyOnly) "Busy" else b.category,
                        "startMinutes" to b.startMinutes,
                        "endMinutes" to b.endMinutes
                    )
                }
            }
            val effectiveDoingNow = when {
                !privacy.sharingEnabled || !dayAllowed -> "Sharing Paused"
                privacy.shareBusyOnly -> "Busy"
                else -> doingNow.take(120)
            }
            val ref = db.collection("shared_schedules").document(uid)
            val snap = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "date" to dateStr,
                "friendUids" to friendUids.distinct().take(50),
                "doingNow" to effectiveDoingNow,
                "blocks" to filtered,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shared_schedules/$uid")
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(fromProfile: UserProfile, toProfile: PublicProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == toProfile.userId) return Result.failure(IllegalArgumentException("Cannot add yourself"))
        val reqId = "${uid}_${toProfile.userId}"
        return try {
            val pairId = if (uid < toProfile.userId) "${uid}_${toProfile.userId}" else "${toProfile.userId}_$uid"
            val existingFriendship = db.collection("friendships").document(pairId).get().await()
            if (existingFriendship.exists()) {
                return Result.failure(IllegalStateException("Already connected with ${toProfile.displayName}"))
            }
            val ref = db.collection("friend_requests").document(reqId)
            val existingReq = ref.get().await()
            if (existingReq.exists() && existingReq.getString("status") == "PENDING") {
                return Result.failure(IllegalStateException("Request already pending"))
            }
            ref.set(
                mapOf(
                    "fromUid" to uid,
                    "fromName" to fromProfile.displayName,
                    "fromRazaberryId" to fromProfile.razaberryId,
                    "toUid" to toProfile.userId,
                    "toName" to toProfile.displayName,
                    "toRazaberryId" to toProfile.razaberryId,
                    "status" to "PENDING",
                    "participantUids" to listOf(uid, toProfile.userId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "friend_requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val reqRef = db.collection("friend_requests").document(request.id)
            val newStatus = if (accept) "ACCEPTED" else if (request.fromUid == uid) "CANCELLED" else "REJECTED"
            reqRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (accept) {
                val fromFirst = request.fromUid < request.toUid
                val aUid = if (fromFirst) request.fromUid else request.toUid
                val bUid = if (fromFirst) request.toUid else request.fromUid
                val aName = if (fromFirst) request.fromName else request.toName
                val bName = if (fromFirst) request.toName else request.fromName
                val aId = if (fromFirst) request.fromRazaberryId else request.toRazaberryId
                val bId = if (fromFirst) request.toRazaberryId else request.fromRazaberryId
                val pairId = "${aUid}_$bUid"
                db.collection("friendships").document(pairId).set(
                    mapOf(
                        "uidA" to aUid,
                        "uidB" to bUid,
                        "userAName" to aName,
                        "userBName" to bName,
                        "userARazaberryId" to aId,
                        "userBRazaberryId" to bId,
                        "participantUids" to listOf(aUid, bUid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "friend_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendship: Friendship, currentFriendUidsAfterRemoval: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("friendships").document(friendship.id).delete().await()
            val sharedRef = db.collection("shared_schedules").document(uid)
            val snap = sharedRef.get().await()
            if (snap.exists()) {
                sharedRef.update(
                    mapOf(
                        "friendUids" to currentFriendUidsAfterRemoval,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "friendships/${friendship.id}")
            Result.failure(e)
        }
    }

    suspend fun proposeSharedActivity(
        title: String,
        activityType: String,
        dateStr: String,
        startMinutes: Int,
        endMinutes: Int,
        description: String,
        location: String,
        partnerUid: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "sa_${System.currentTimeMillis()}"
        return try {
            db.collection("shared_activities").document(docId).set(
                mapOf(
                    "title" to title.take(120),
                    "activityType" to activityType.take(40),
                    "date" to dateStr,
                    "startMinutes" to startMinutes.coerceIn(0, 1439),
                    "endMinutes" to endMinutes.coerceIn(0, 1440),
                    "description" to description.take(400),
                    "location" to location.take(120),
                    "creatorUid" to uid,
                    "partnerUid" to partnerUid,
                    "participantUids" to listOf(uid, partnerUid),
                    "creatorApproved" to true,
                    "partnerApproved" to false,
                    "status" to "PROPOSED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shared_activities/$docId")
            Result.failure(e)
        }
    }

    suspend fun respondSharedActivity(activity: SharedActivity, approve: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val isCreator = uid == activity.creatorUid
            val creatorApproved = if (isCreator) approve else activity.creatorApproved
            val partnerApproved = if (!isCreator) approve else activity.partnerApproved
            val nextStatus = when {
                !approve -> if (isCreator) "CANCELLED" else "DECLINED"
                creatorApproved && partnerApproved -> "CONFIRMED"
                else -> "PROPOSED"
            }
            db.collection("shared_activities").document(activity.id).update(
                mapOf(
                    "creatorApproved" to creatorApproved,
                    "partnerApproved" to partnerApproved,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Mutual approval required before adding to personal timetable
            if (nextStatus == "CONFIRMED") {
                upsertScheduleBlock(
                    ScheduleBlock(
                        id = "shared_${activity.id}",
                        userId = uid,
                        date = activity.date,
                        title = "${activity.title} (${activity.activityType})",
                        category = "Study",
                        tier = "SHOULD",
                        startMinutes = activity.startMinutes,
                        endMinutes = activity.endMinutes,
                        doneMeans = activity.location.ifBlank { activity.description.ifBlank { "Shared friend session" } },
                        status = "PENDING"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shared_activities/${activity.id}")
            Result.failure(e)
        }
    }

    // --- Community Posts ---
    suspend fun publishCommunityPost(
        profile: UserProfile,
        visibility: PostVisibility,
        friendUids: List<String>,
        activityTitle: String,
        doingNow: String,
        milestoneNote: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "post_${System.currentTimeMillis()}"
        return try {
            db.collection("community_posts").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "authorName" to profile.displayName.take(80),
                    "authorRazaberryId" to profile.razaberryId.take(32),
                    "visibility" to visibility.name,
                    "visibleToUids" to friendUids.distinct().take(50),
                    "activityTitle" to activityTitle.take(160),
                    "doingNow" to doingNow.take(120),
                    "milestoneNote" to milestoneNote.take(300),
                    "xpTotal" to profile.xpTotal,
                    "streakDays" to profile.streakDays,
                    "fireCount" to 0,
                    "clapCount" to 0,
                    "muscleCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "community_posts/$docId")
            Result.failure(e)
        }
    }

    suspend fun reactToPost(post: CommunityPost, reactionField: String): Result<Unit> {
        return try {
            require(reactionField in listOf("fireCount", "clapCount", "muscleCount"))
            db.collection("community_posts").document(post.id).update(
                mapOf(
                    reactionField to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "community_posts/${post.id}")
            Result.failure(e)
        }
    }

    // --- Export & Clean Account Deletion (Acceptance Test 16) ---
    suspend fun exportAllUserDataJson(): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val root = JSONObject()
            val userSnap = userDoc(uid).get().await()
            root.put("profile", JSONObject(userSnap.data ?: emptyMap<String, Any>()))
            val subcollections = listOf(
                "schedule_blocks", "day_logs", "subjects", "revisions",
                "workouts", "harada_goals", "resolutions", "skill_evidence",
                "journal_entries", "her_data", "quick_captures",
                "focus_sessions", "vault_folders", "vault_items", "dashboard_layouts",
                "finance_transactions", "finance_budgets", "finance_goals",
                "automation_rules", "automation_logs",
                "blocked_users", "device_sessions", "security_events",
                "ai_memory_settings", "wellbeing_settings",
                "unified_tasks", "integration_states", "smart_notifications",
                "exam_prep_plans", "productivity_patterns"
            )
            for (sub in subcollections) {
                val arr = JSONArray()
                val snap = userDoc(uid).collection(sub).get().await()
                snap.documents.forEach { d -> arr.put(JSONObject(d.data ?: emptyMap<String, Any>())) }
                root.put(sub, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val subcollections = listOf(
                "schedule_blocks", "day_logs", "subjects", "revisions",
                "workouts", "harada_goals", "resolutions", "skill_evidence",
                "journal_entries", "her_data", "quick_captures",
                "focus_sessions", "vault_folders", "vault_items", "dashboard_layouts",
                "finance_transactions", "finance_budgets", "finance_goals",
                "automation_rules", "automation_logs",
                "blocked_users", "device_sessions", "security_events",
                "ai_memory_settings", "wellbeing_settings",
                "unified_tasks", "integration_states", "smart_notifications",
                "exam_prep_plans", "productivity_patterns"
            )
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            db.collection("public_profiles").document(uid).delete().await()
            db.collection("shared_schedules").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun upsertSubcollection(
        subcollection: String,
        docId: String,
        payloadBuilder: (Boolean) -> Map<String, Any>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection(subcollection).document(docId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(payloadBuilder(true)).await()
            } else {
                ref.update(payloadBuilder(false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubcollectionDoc(subcollection: String, docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection(subcollection).document(docId)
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
