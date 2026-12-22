package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FinanceEngine
import com.example.data.model.FinanceBudget
import com.example.data.model.FinanceTransaction
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.ui.Phase4UiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SignatureTangerine

@Composable
fun FinanceScreen(
    state: Phase4UiState,
    selectedDate: String,
    onSaveTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onSaveBudget: (FinanceBudget) -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (String) -> Unit
) {
    val monthKey = selectedDate.take(7)
    var tab by remember { mutableStateOf("Ledger") }

    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var txAmount by remember { mutableStateOf("") }
    var txCategory by remember { mutableStateOf("Food") }
    var txNote by remember { mutableStateOf("") }
    var receiptRef by remember { mutableStateOf("") }

    var budgetCategory by remember { mutableStateOf("Food") }
    var budgetLimit by remember { mutableStateOf("") }

    var goalTitle by remember { mutableStateOf("") }
    var goalTarget by remember { mutableStateOf("") }
    var goalSaved by remember { mutableStateOf("0") }
    var goalDeadline by remember { mutableStateOf("") }

    var formError by remember { mutableStateOf<String?>(null) }

    fun sanitizeDecimal(raw: String): String {
        val sb = StringBuilder()
        var dotSeen = false
        for (ch in raw) {
            if (ch.isDigit()) sb.append(ch)
            else if (ch == '.' && !dotSeen) {
                sb.append(ch)
                dotSeen = true
            }
        }
        return sb.toString()
    }

    var sandboxPrincipal by remember { mutableStateOf("1000") }
    var sandboxMonths by remember { mutableStateOf("12") }
    var sandboxRate by remember { mutableStateOf("6") }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) receiptRef = uri.toString()
    }

    val summary = remember(state.transactions, state.budgets, monthKey) {
        FinanceEngine.computeMonthlySummary(state.transactions, state.budgets, monthKey)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("finance_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Privacy & Zero PIN/OTP Safety Banner
        Surface(
            color = MintSuccess.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MintSuccess.copy(alpha = 0.45f)),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(18.dp))
                Text(
                    "Private & encrypted locally. Never shared with friends or public feeds. Razaberry never asks for UPI PIN, OTP, CVV, or banking passwords.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // KPI Overview
        SectionCard(
            title = "Personal Finance • $monthKey",
            subtitle = "Real logged entries strictly separated from Educational Sandbox Lab",
            icon = Icons.Default.AccountBalanceWallet
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile("Income", FinanceEngine.formatInr(summary.totalIncome), "Logged", MintSuccess, Modifier.weight(1f))
                KpiTile("Expenses", FinanceEngine.formatInr(summary.totalExpenses), summary.expenseChangePercentVsPrev?.let { "${if (it >= 0) "+" else ""}$it% MoM" } ?: "First month", SignatureTangerine, Modifier.weight(1f))
                KpiTile("Savings", "${summary.savingsRatePercent}%", FinanceEngine.formatInr(summary.netBalance.coerceAtLeast(0.0)), BrightAmber, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Ledger", "Budgets", "Goals", "Analytics", "Education Lab").forEach { label ->
                    FilterChip(
                        selected = tab == label,
                        onClick = { tab = label },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("finance_tab_${label.lowercase().replace(' ', '_')}")
                    )
                }
            }
        }

        when (tab) {
            "Ledger" -> {
                SectionCard(title = "Add Real Transaction", subtitle = "Receipts attached via zero-permission SAF picker") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransactionType.entries.forEach { t ->
                            FilterChip(
                                selected = txType == t,
                                onClick = { txType = t },
                                label = { Text(t.label) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = txAmount,
                            onValueChange = { txAmount = sanitizeDecimal(it); formError = null },
                            label = { Text("Amount (₹)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("finance_amount_input")
                        )
                        OutlinedTextField(
                            value = txCategory,
                            onValueChange = { txCategory = it; formError = null },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = txNote,
                        onValueChange = { txNote = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    formError?.let { err ->
                        Text(err, color = RedStatus, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("finance_form_error"))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { receiptPicker.launch(arrayOf("image/*", "application/pdf")) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (receiptRef.isBlank()) "Attach Receipt" else "Receipt Attached", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val amt = txAmount.toDoubleOrNull()
                                if (amt == null || amt <= 0.0) {
                                    formError = "Enter a valid amount greater than ₹0."
                                    return@Button
                                }
                                formError = null
                                onSaveTransaction(
                                    FinanceTransaction(
                                        txType = txType.name,
                                        amountInr = amt,
                                        category = txCategory.trim().ifBlank { "General" },
                                        note = txNote.trim(),
                                        date = selectedDate,
                                        receiptUriRef = receiptRef,
                                        source = "REAL_LOG"
                                    )
                                )
                                txAmount = ""
                                txNote = ""
                                receiptRef = ""
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("finance_save_tx_button")
                        ) { Text("Save Entry") }
                    }
                }

                SectionCard(title = "Recent Entries", subtitle = "REAL_LOG records only") {
                    val real = state.transactions.filter { it.source == "REAL_LOG" }
                    if (real.isEmpty()) {
                        Text("No transactions logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        real.take(20).forEach { tx ->
                            val color = when (tx.txType) {
                                TransactionType.INCOME.name -> MintSuccess
                                TransactionType.SAVING.name -> BrightAmber
                                else -> RedStatus
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.category} • ${tx.date}", style = MaterialTheme.typography.bodyMedium)
                                    if (tx.note.isNotBlank()) Text(tx.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${if (tx.txType == "EXPENSE") "-" else "+"}${FinanceEngine.formatInr(tx.amountInr)}", color = color, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete transaction", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            "Budgets" -> {
                SectionCard(title = "Set Monthly Category Budget", subtitle = "Month: $monthKey") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = budgetCategory, onValueChange = { budgetCategory = it; formError = null }, label = { Text("Category") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = budgetLimit,
                            onValueChange = { budgetLimit = sanitizeDecimal(it); formError = null },
                            label = { Text("Limit (₹)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    formError?.let { err ->
                        Text(err, color = RedStatus, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val cat = budgetCategory.trim()
                            val lim = budgetLimit.toDoubleOrNull()
                            if (cat.isBlank() || lim == null || lim <= 0.0) {
                                formError = "Enter a category and a limit greater than ₹0."
                                return@Button
                            }
                            formError = null
                            onSaveBudget(FinanceBudget(monthKey = monthKey, category = cat, limitInr = lim))
                            budgetLimit = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Budget") }
                }

                SectionCard(title = "Budget Adherence", subtitle = "Automatic spend vs limit") {
                    if (summary.budgetAdherence.isEmpty()) {
                        Text("No monthly budgets defined yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        summary.budgetAdherence.forEach { b ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(b.category, style = MaterialTheme.typography.bodyMedium)
                                    Text("${FinanceEngine.formatInr(b.spentInr)} / ${FinanceEngine.formatInr(b.limitInr)} (${b.percentUsed}%)", color = if (b.exceeded) RedStatus else MintSuccess, style = MaterialTheme.typography.labelSmall)
                                }
                                LinearProgressIndicator(
                                    progress = { (b.percentUsed / 100f).coerceIn(0f, 1f) },
                                    color = if (b.exceeded) RedStatus else if (b.percentUsed >= 80) AmberStatus else MintSuccess,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            "Goals" -> {
                SectionCard(title = "New Savings Goal", subtitle = "Calculates required monthly saving toward deadline") {
                    OutlinedTextField(value = goalTitle, onValueChange = { goalTitle = it; formError = null }, label = { Text("Goal Title") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = goalTarget, onValueChange = { goalTarget = it.filter(Char::isDigit); formError = null }, label = { Text("Target (₹)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = goalSaved, onValueChange = { goalSaved = it.filter(Char::isDigit) }, label = { Text("Saved (₹)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = goalDeadline, onValueChange = { goalDeadline = it }, label = { Text("Deadline YYYY-MM-DD") }, modifier = Modifier.fillMaxWidth())
                    formError?.let { err ->
                        Text(err, color = RedStatus, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val title = goalTitle.trim()
                            val target = goalTarget.toDoubleOrNull()
                            if (title.isBlank() || target == null || target < 1.0) {
                                formError = "Enter a goal title and a target of at least ₹1."
                                return@Button
                            }
                            formError = null
                            onSaveGoal(
                                SavingsGoal(
                                    title = title,
                                    targetInr = target,
                                    savedInr = goalSaved.toDoubleOrNull() ?: 0.0,
                                    deadline = goalDeadline.trim()
                                )
                            )
                            goalTitle = ""
                            goalTarget = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Goal") }
                }

                SectionCard(title = "Active Savings Goals") {
                    if (state.savingsGoals.isEmpty()) {
                        Text("No savings goals added yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.savingsGoals.forEach { g ->
                            val monthlyReq = FinanceEngine.requiredMonthlySaving(g, selectedDate)
                            val pct = ((g.savedInr / g.targetInr.coerceAtLeast(1.0)) * 100.0).toInt().coerceIn(0, 100)
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text("${FinanceEngine.formatInr(g.savedInr)} / ${FinanceEngine.formatInr(g.targetInr)} • Need ${FinanceEngine.formatInr(monthlyReq)}/mo", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onDeleteGoal(g.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            "Analytics" -> {
                SectionCard(title = "Spending Breakdown ($monthKey)", subtitle = "Real logged expenses only") {
                    if (summary.categorySpend.isEmpty()) {
                        Text("Log real expenses to see category distribution.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        summary.categorySpend.entries.sortedByDescending { it.value }.forEach { (cat, amt) ->
                            val share = if (summary.totalExpenses <= 0.0) 0 else ((amt / summary.totalExpenses) * 100.0).toInt()
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat, style = MaterialTheme.typography.bodySmall)
                                    Text("${FinanceEngine.formatInr(amt)} ($share%)", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                                }
                                LinearProgressIndicator(progress = { (share / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            "Education Lab" -> {
                SectionCard(
                    title = "Fintech Educational Sandbox (NOT Real Money)",
                    subtitle = "Compound-savings simulator strictly isolated from your REAL_LOG balance",
                    accentColor = BrightAmber
                ) {
                    val p = sandboxPrincipal.toDoubleOrNull() ?: 0.0
                    val m = (sandboxMonths.toIntOrNull() ?: 12).coerceIn(1, 240)
                    val rMonthly = ((sandboxRate.toDoubleOrNull() ?: 0.0) / 100.0) / 12.0
                    val futureValue = if (rMonthly == 0.0) p * m else p * ((Math.pow(1.0 + rMonthly, m.toDouble()) - 1.0) / rMonthly)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = sandboxPrincipal, onValueChange = { sandboxPrincipal = it.filter(Char::isDigit) }, label = { Text("Monthly ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sandboxMonths, onValueChange = { sandboxMonths = it.filter(Char::isDigit) }, label = { Text("Months") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sandboxRate, onValueChange = { sandboxRate = sanitizeDecimal(it) }, label = { Text("Est. %/yr") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Projected Corpus (Hypothetical): ${FinanceEngine.formatInr(futureValue)}", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                    Text("Total Contributed: ${FinanceEngine.formatInr(p * m)} • Educational only — not financial advice.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
