package com.example.core

import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.FinanceBudget
import com.example.data.model.FinanceTransaction
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class MonthlyFinanceSummary(
    val monthKey: String,
    val totalIncome: Double,
    val totalExpenses: Double,
    val totalSaved: Double,
    val netBalance: Double,
    val savingsRatePercent: Int,
    val categorySpend: Map<String, Double>,
    val budgetAdherence: List<BudgetAdherenceItem>,
    val expenseChangePercentVsPrev: Int?
)

data class BudgetAdherenceItem(
    val category: String,
    val spentInr: Double,
    val limitInr: Double,
    val percentUsed: Int,
    val exceeded: Boolean
)

/**
 * Pure Kotlin finance calculation engine (Module 4).
 * Strictly separates REAL_LOG entries from SANDBOX_LAB educational simulations.
 */
object FinanceEngine {

    fun computeMonthlySummary(
        transactions: List<FinanceTransaction>,
        budgets: List<FinanceBudget>,
        monthKey: String
    ): MonthlyFinanceSummary {
        val realOnly = transactions.filter { it.source == "REAL_LOG" }
        val current = realOnly.filter { it.date.startsWith(monthKey) }
        val income = current.filter { it.txType == TransactionType.INCOME.name }.sumOf { it.amountInr }
        val expenses = current.filter { it.txType == TransactionType.EXPENSE.name }.sumOf { it.amountInr }
        val saved = current.filter { it.txType == TransactionType.SAVING.name }.sumOf { it.amountInr }
        val net = income - expenses
        val savingsRate = if (income <= 0.0) 0 else (((income - expenses).coerceAtLeast(0.0) / income) * 100.0).toInt().coerceIn(0, 100)

        val categorySpend = current
            .filter { it.txType == TransactionType.EXPENSE.name }
            .groupBy { it.category.ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { it.amountInr } }

        val monthBudgets = budgets.filter { it.monthKey == monthKey || it.monthKey.isBlank() }
        val adherence = monthBudgets.map { b ->
            val spent = categorySpend[b.category] ?: 0.0
            val pct = if (b.limitInr <= 0.0) 0 else ((spent / b.limitInr) * 100.0).toInt()
            BudgetAdherenceItem(
                category = b.category,
                spentInr = spent,
                limitInr = b.limitInr,
                percentUsed = pct,
                exceeded = b.limitInr > 0.0 && spent > b.limitInr
            )
        }.sortedByDescending { it.percentUsed }

        val prevMonthKey = runCatching { YearMonth.parse(monthKey).minusMonths(1).toString() }.getOrNull()
        val prevExpenses = if (prevMonthKey != null) {
            realOnly.filter { it.date.startsWith(prevMonthKey) && it.txType == TransactionType.EXPENSE.name }.sumOf { it.amountInr }
        } else 0.0
        val changePct = if (prevExpenses > 0.0) (((expenses - prevExpenses) / prevExpenses) * 100.0).toInt() else null

        return MonthlyFinanceSummary(
            monthKey = monthKey,
            totalIncome = income,
            totalExpenses = expenses,
            totalSaved = saved,
            netBalance = net,
            savingsRatePercent = savingsRate,
            categorySpend = categorySpend,
            budgetAdherence = adherence,
            expenseChangePercentVsPrev = changePct
        )
    }

    fun requiredMonthlySaving(goal: SavingsGoal, todayStr: String): Double {
        val remaining = (goal.targetInr - goal.savedInr).coerceAtLeast(0.0)
        if (remaining == 0.0) return 0.0
        val today = runCatching { LocalDate.parse(todayStr) }.getOrElse { LocalDate.now() }
        val deadline = runCatching { LocalDate.parse(goal.deadline) }.getOrNull() ?: return remaining
        val monthsLeft = ceil(ChronoUnit.DAYS.between(today, deadline).coerceAtLeast(1).toDouble() / 30.0).coerceAtLeast(1.0)
        return remaining / monthsLeft
    }

    fun formatInr(amount: Double): String {
        val rounded = "%.0f".format(amount)
        return "₹$rounded"
    }
}

data class AutomationTriggerEvent(
    val triggerType: String,
    val conditionKey: String,
    val eventKey: String,
    val contextSummary: String
)

/**
 * Pure Kotlin IF -> CONDITION -> THEN Automation Lab evaluator (Module 6).
 * Enforces idempotency / loop guards and approval-gated proposals.
 */
object AutomationEngine {

    const val MAX_ACTIONS_PER_EVAL = 5

    fun evaluateRules(
        rules: List<AutomationRule>,
        existingLogs: List<AutomationLog>,
        event: AutomationTriggerEvent,
        nowMs: Long
    ): List<AutomationLog> {
        val seenKeys = existingLogs.map { "${it.ruleId}:${it.eventKey}" }.toSet()
        val proposals = mutableListOf<AutomationLog>()

        rules.filter { it.enabled && !it.isDraft && it.triggerType == event.triggerType }
            .forEach { rule ->
                if (proposals.size >= MAX_ACTIONS_PER_EVAL) return@forEach
                val condMatch = rule.conditionKey.equals("ANY", ignoreCase = true) ||
                    rule.conditionKey.equals(event.conditionKey, ignoreCase = true)
                if (!condMatch) return@forEach

                val dedupeKey = "${rule.id}:${event.eventKey}"
                if (dedupeKey in seenKeys) {
                    proposals.add(
                        AutomationLog(
                            ruleId = rule.id,
                            ruleName = rule.name,
                            eventKey = event.eventKey,
                            status = "SKIPPED_GUARD",
                            summary = "Loop/duplicate guard skipped repeated trigger for ${rule.name}",
                            timestampMs = nowMs
                        )
                    )
                    return@forEach
                }
                proposals.add(
                    AutomationLog(
                        ruleId = rule.id,
                        ruleName = rule.name,
                        eventKey = event.eventKey,
                        status = if (rule.requiresApproval) "PROPOSED" else "APPLIED",
                        summary = "${rule.actionType}: ${rule.actionPayload.ifBlank { event.contextSummary }}",
                        timestampMs = nowMs
                    )
                )
            }
        return proposals
    }
}
