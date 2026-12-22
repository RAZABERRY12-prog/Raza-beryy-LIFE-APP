package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.FinanceBudget
import com.example.data.model.FinanceTransaction
import com.example.data.model.SavingsGoal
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

class Phase4Repository(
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

    fun observeTransactions(uid: String): Flow<List<FinanceTransaction>> =
        observeList(uid, "finance_transactions", FinanceTransaction::class.java)

    fun observeBudgets(uid: String): Flow<List<FinanceBudget>> =
        observeList(uid, "finance_budgets", FinanceBudget::class.java)

    fun observeSavingsGoals(uid: String): Flow<List<SavingsGoal>> =
        observeList(uid, "finance_goals", SavingsGoal::class.java)

    fun observeAutomationRules(uid: String): Flow<List<AutomationRule>> =
        observeList(uid, "automation_rules", AutomationRule::class.java)

    fun observeAutomationLogs(uid: String): Flow<List<AutomationLog>> =
        observeList(uid, "automation_logs", AutomationLog::class.java)

    suspend fun saveTransaction(tx: FinanceTransaction): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = tx.id.ifBlank { "tx_${System.currentTimeMillis()}" }
        val json = JSONObject().apply {
            put("userId", uid)
            put("txType", tx.txType)
            put("amountInr", tx.amountInr)
            put("category", tx.category)
            put("date", tx.date)
        }.toString()
        runCatching { syncEngine.cacheRecord(uid, "finance_transactions", docId, json, "SYNCED") }
        return upsert("finance_transactions", docId) { isCreate ->
            tx.copy(userId = uid).toFirestoreMap(isCreate)
        }
    }

    suspend fun deleteTransaction(id: String): Result<Unit> = delete("finance_transactions", id)

    suspend fun saveBudget(budget: FinanceBudget): Result<Unit> {
        val docId = budget.id.ifBlank { "bd_${budget.monthKey}_${budget.category.lowercase().replace(Regex("[^a-z0-9]"), "_")}" }
        return upsert("finance_budgets", docId) { isCreate ->
            budget.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun saveSavingsGoal(goal: SavingsGoal): Result<Unit> {
        val docId = goal.id.ifBlank { "sg_${System.currentTimeMillis()}" }
        return upsert("finance_goals", docId) { isCreate ->
            goal.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun deleteSavingsGoal(id: String): Result<Unit> = delete("finance_goals", id)

    suspend fun saveAutomationRule(rule: AutomationRule): Result<Unit> {
        val docId = rule.id.ifBlank { "ar_${System.currentTimeMillis()}" }
        return upsert("automation_rules", docId) { isCreate ->
            rule.copy(userId = requireUid()).toFirestoreMap(isCreate)
        }
    }

    suspend fun deleteAutomationRule(id: String): Result<Unit> = delete("automation_rules", id)

    suspend fun saveAutomationLog(log: AutomationLog): Result<Unit> {
        val docId = log.id.ifBlank { "al_${System.currentTimeMillis()}_${log.ruleId.take(12)}" }
        return upsert("automation_logs", docId) { isCreate ->
            log.copy(userId = requireUid()).toFirestoreMap(isCreate)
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
