package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AutomationEngine
import com.example.core.AutomationTriggerEvent
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.FinanceBudget
import com.example.data.model.FinanceTransaction
import com.example.data.model.SavingsGoal
import com.example.data.repository.Phase4Repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Phase4UiState(
    val transactions: List<FinanceTransaction> = emptyList(),
    val budgets: List<FinanceBudget> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val automationRules: List<AutomationRule> = emptyList(),
    val automationLogs: List<AutomationLog> = emptyList(),
    val message: String? = null,
    val error: String? = null
)

class Phase4ViewModel(
    private val uid: String,
    private val repo: Phase4Repository
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val dataFlow = combine(
        repo.observeTransactions(uid),
        repo.observeBudgets(uid),
        repo.observeSavingsGoals(uid),
        repo.observeAutomationRules(uid),
        repo.observeAutomationLogs(uid)
    ) { txs, budgets, goals, rules, logs ->
        Phase4UiState(
            transactions = txs.sortedByDescending { it.date },
            budgets = budgets.sortedBy { it.category },
            savingsGoals = goals.sortedBy { it.deadline },
            automationRules = rules.sortedBy { it.name },
            automationLogs = logs.sortedByDescending { it.timestampMs }
        )
    }

    val uiState: StateFlow<Phase4UiState> = combine(
        dataFlow,
        messageFlow,
        errorFlow
    ) { base, msg, err ->
        base.copy(message = msg, error = err)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Phase4UiState())

    fun saveTransaction(tx: FinanceTransaction) {
        if (tx.amountInr <= 0.0) {
            errorFlow.value = "Enter an amount greater than 0."
            return
        }
        viewModelScope.launch {
            repo.saveTransaction(tx.copy(userId = uid))
                .onSuccess { messageFlow.value = "Transaction saved privately." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repo.deleteTransaction(id)
                .onSuccess { messageFlow.value = "Transaction deleted." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveBudget(budget: FinanceBudget) {
        if (budget.category.isBlank() || budget.limitInr <= 0.0) {
            errorFlow.value = "Category and positive monthly limit required."
            return
        }
        viewModelScope.launch {
            repo.saveBudget(budget.copy(userId = uid))
                .onSuccess { messageFlow.value = "Budget updated for ${budget.category}." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveSavingsGoal(goal: SavingsGoal) {
        if (goal.title.isBlank() || goal.targetInr <= 0.0) {
            errorFlow.value = "Goal title and target amount required."
            return
        }
        viewModelScope.launch {
            repo.saveSavingsGoal(goal.copy(userId = uid))
                .onSuccess { messageFlow.value = "Savings goal saved." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun deleteSavingsGoal(id: String) {
        viewModelScope.launch { repo.deleteSavingsGoal(id) }
    }

    fun saveRule(rule: AutomationRule) {
        if (rule.name.isBlank()) {
            errorFlow.value = "Rule name is required."
            return
        }
        viewModelScope.launch {
            repo.saveAutomationRule(rule.copy(userId = uid))
                .onSuccess { messageFlow.value = "Automation rule saved." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun duplicateRule(rule: AutomationRule) {
        saveRule(rule.copy(id = "", name = "${rule.name} (Copy)", isDraft = true, enabled = false))
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            repo.deleteAutomationRule(id)
                .onSuccess { messageFlow.value = "Rule deleted." }
        }
    }

    fun runManualEvaluation(triggerType: String, conditionKey: String, summary: String, dateKey: String) {
        val current = uiState.value
        val event = AutomationTriggerEvent(
            triggerType = triggerType,
            conditionKey = conditionKey,
            eventKey = "${triggerType}_${conditionKey}_$dateKey",
            contextSummary = summary
        )
        val outputs = AutomationEngine.evaluateRules(current.automationRules, current.automationLogs, event, System.currentTimeMillis())
        if (outputs.isEmpty()) {
            messageFlow.value = "No active rules matched $triggerType ($conditionKey)."
            return
        }
        viewModelScope.launch {
            outputs.forEach { repo.saveAutomationLog(it.copy(userId = uid)) }
            messageFlow.value = "Evaluated ${outputs.size} rule outcome(s) — check Automation History."
        }
    }

    fun updateLogStatus(log: AutomationLog, newStatus: String) {
        viewModelScope.launch {
            repo.saveAutomationLog(log.copy(status = newStatus))
                .onSuccess { messageFlow.value = "Marked ${log.ruleName} as $newStatus." }
        }
    }

    fun clearMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(uid: String, repo: Phase4Repository): ViewModelProvider.Factory = viewModelFactory {
            initializer { Phase4ViewModel(uid, repo) }
        }
    }
}
