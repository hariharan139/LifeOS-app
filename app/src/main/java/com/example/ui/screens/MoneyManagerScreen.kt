package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.model.BillItem
import com.example.data.model.BudgetItem
import com.example.data.model.LifeOSConstants
import com.example.data.model.TransactionItem
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HorizontalBarChart
import com.example.ui.components.LifeOSHeroGradientBox
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TealGlow
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel

@Composable
fun MoneyManagerScreen(
    viewModel: LifeOSViewModel,
    openCreateDialogImmediately: Boolean = false,
    onConsumedCreateTrigger: () -> Unit = {}
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()

    val currency = profile?.currency ?: "INR"
    val now = System.currentTimeMillis()
    val monthKey = LifeOSFormatters.currentMonthKey(now)

    var tabIndex by remember { mutableIntStateOf(0) } // 0=Transactions, 1=Budgets, 2=Bills, 3=Reports
    val tabs = listOf("History", "Budgets", "Bills", "Reports")

    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }
    var showTxDialog by remember { mutableStateOf(openCreateDialogImmediately) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showBillDialog by remember { mutableStateOf(false) }

    if (openCreateDialogImmediately) {
        showTxDialog = true
        onConsumedCreateTrigger()
    }

    val monthTxs = remember(transactions, monthKey) {
        transactions.filter { LifeOSFormatters.currentMonthKey(it.dateMillis) == monthKey }
    }
    val monthlyIncome = remember(monthTxs) { monthTxs.filter { it.type == "INCOME" }.sumOf { it.amount } }
    val monthlyExpense = remember(monthTxs) { monthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount } }
    val todayExpense = remember(transactions, now) {
        transactions.filter { it.type == "EXPENSE" && LifeOSFormatters.isSameDay(it.dateMillis, now) }.sumOf { it.amount }
    }
    val netSavings = monthlyIncome - monthlyExpense
    val categoryTotals = remember(monthTxs) {
        monthTxs.filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("money_manager_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LifeOSHeroGradientBox {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Money Manager ($monthKey)", style = MaterialTheme.typography.labelMedium, color = Color(0xFF99F6E4))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = LifeOSFormatters.formatCurrency(netSavings, currency),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                            Text("Net Monthly Savings", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.exportCsv { file ->
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Export LifeOS Transactions CSV"))
                                }
                            },
                            modifier = Modifier.testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Export CSV", tint = TealGlow, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV", color = Color.White)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = Color(0xFF86EFAC))
                            Text(
                                LifeOSFormatters.formatCurrency(monthlyIncome, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                        Column {
                            Text("Spent (Month)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFCA5A5))
                            Text(
                                LifeOSFormatters.formatCurrency(monthlyExpense, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                        Column {
                            Text("Today", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDE68A))
                            Text(
                                LifeOSFormatters.formatCurrency(todayExpense, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        when (tabIndex) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Transactions (${transactions.size})", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = {
                                editingTx = null
                                showTxDialog = true
                            },
                            modifier = Modifier.testTag("add_transaction_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
                if (transactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalanceWallet,
                            title = "No transactions logged yet",
                            subtitle = "Track daily expenses and income accurately in $currency. No bank linking required.",
                            actionLabel = "Add First Transaction",
                            onAction = {
                                editingTx = null
                                showTxDialog = true
                            }
                        )
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        val isIncome = tx.type == "INCOME"
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isIncome) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                    contentDescription = tx.type,
                                    tint = if (isIncome) EmeraldPositive else CoralAlert
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${tx.category} • ${LifeOSFormatters.formatDate(tx.dateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${if (isIncome) "+" else "-"}${LifeOSFormatters.formatCurrency(tx.amount, currency)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (isIncome) EmeraldPositive else CoralAlert
                                )
                                IconButton(onClick = {
                                    editingTx = tx
                                    showTxDialog = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit transaction", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteTransaction(tx.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete transaction", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Monthly Budgets ($monthKey)", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = { showBudgetDialog = true },
                            modifier = Modifier.testTag("add_budget_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Budget")
                        }
                    }
                }
                if (budgets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.PieChart,
                            title = "Set monthly category limits",
                            subtitle = "Create a Food, Transport, or Shopping budget to monitor spending in real time.",
                            actionLabel = "Create Budget",
                            onAction = { showBudgetDialog = true }
                        )
                    }
                } else {
                    items(budgets, key = { it.id }) { budget ->
                        val spent = monthTxs
                            .filter { it.type == "EXPENSE" && it.category.equals(budget.category, ignoreCase = true) }
                            .sumOf { it.amount }
                        val ratio = if (budget.limitAmount > 0) (spent / budget.limitAmount).toFloat().coerceIn(0f, 1f) else 0f
                        val over = spent > budget.limitAmount

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(budget.category, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${LifeOSFormatters.formatCurrency(spent, currency)} of ${LifeOSFormatters.formatCurrency(budget.limitAmount, currency)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            color = if (over) CoralAlert else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteBudget(budget.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete budget", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (over) CoralAlert else TealVibrant
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bills & Subscriptions (${bills.size})", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = { showBillDialog = true },
                            modifier = Modifier.testTag("add_bill_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Bill")
                        }
                    }
                }
                if (bills.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ReceiptLong,
                            title = "Track recurring bills & subscriptions",
                            subtitle = "Never miss rent, electricity, mobile plans, or OTT subscriptions.",
                            actionLabel = "Add Bill or Subscription",
                            onAction = { showBillDialog = true }
                        )
                    }
                } else {
                    items(bills, key = { it.id }) { bill ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = bill.paidThisMonth,
                                    onCheckedChange = { viewModel.toggleBillPaid(bill) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Day ${bill.dueDayOfMonth} • ${bill.billingCycle}${if (bill.subscription) " • Subscription" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    LifeOSFormatters.formatCurrency(bill.amount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (bill.paidThisMonth) EmeraldPositive else GoldAccent
                                )
                                IconButton(onClick = { viewModel.deleteBill(bill.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete bill", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Spending Breakdown ($monthKey)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            if (categoryTotals.isEmpty()) {
                                Text(
                                    "Log expenses this month to see your category spending chart.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                HorizontalBarChart(
                                    entries = categoryTotals,
                                    valueFormatter = { LifeOSFormatters.formatCurrency(it, currency) }
                                )
                            }
                        }
                    }
                }
                item {
                    val savingsRate = if (monthlyIncome > 0) ((netSavings / monthlyIncome) * 100).toInt() else 0
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Monthly Financial Summary", style = MaterialTheme.typography.titleMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Income", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(LifeOSFormatters.formatCurrency(monthlyIncome, currency), fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = EmeraldPositive)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Expenses", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(LifeOSFormatters.formatCurrency(monthlyExpense, currency), fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = CoralAlert)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Savings Rate", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$savingsRate%", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = TealVibrant)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Monthly Recurring Bills", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    LifeOSFormatters.formatCurrency(bills.sumOf { it.amount }, currency),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTxDialog) {
        TransactionEditorDialog(
            existing = editingTx,
            currency = currency,
            onDismiss = { showTxDialog = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showTxDialog = false
            }
        )
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            monthKey = monthKey,
            currency = currency,
            onDismiss = { showBudgetDialog = false },
            onSave = { budget ->
                viewModel.saveBudget(budget)
                showBudgetDialog = false
            }
        )
    }

    if (showBillDialog) {
        BillEditorDialog(
            currency = currency,
            onDismiss = { showBillDialog = false },
            onSave = { bill ->
                viewModel.saveBill(bill)
                showBillDialog = false
            }
        )
    }
}

@Composable
fun TransactionEditorDialog(
    existing: TransactionItem?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (TransactionItem) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: "EXPENSE") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.takeIf { it > 0 }?.toString() ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Food") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var recurring by remember { mutableStateOf(existing?.recurring ?: false) }

    val categories = if (type == "INCOME") LifeOSConstants.INCOME_CATEGORIES else LifeOSConstants.EXPENSE_CATEGORIES
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Transaction" else "Edit Transaction") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "EXPENSE",
                        onClick = {
                            type = "EXPENSE"
                            if (category !in LifeOSConstants.EXPENSE_CATEGORIES) category = "Food"
                        },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = type == "INCOME",
                        onClick = {
                            type = "INCOME"
                            if (category !in LifeOSConstants.INCOME_CATEGORIES) category = "Salary"
                        },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Description*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currency)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_amount_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(categories, category, { category = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recurring entry", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (existing ?: TransactionItem()).copy(
                            title = title.trim(),
                            amount = parsedAmount,
                            type = type,
                            category = category,
                            notes = notes.trim(),
                            recurring = recurring
                        )
                    )
                },
                enabled = title.trim().isNotEmpty() && parsedAmount > 0.0,
                modifier = Modifier.testTag("save_tx_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun BudgetEditorDialog(
    monthKey: String,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (BudgetItem) -> Unit
) {
    var category by remember { mutableStateOf("Food") }
    var limitText by remember { mutableStateOf("") }
    val limit = limitText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Monthly Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.EXPENSE_CATEGORIES, category, { category = it })
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monthly Limit ($currency)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(BudgetItem(category = category, monthKey = monthKey, limitAmount = limit))
                },
                enabled = limit > 0.0,
                modifier = Modifier.testTag("save_budget_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun BillEditorDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (BillItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDayText by remember { mutableStateOf("15") }
    var cycle by remember { mutableStateOf("MONTHLY") }
    var isSubscription by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val dueDay = dueDayText.toIntOrNull()?.coerceIn(1, 31) ?: 15

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Bill / Subscription") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bill Name (e.g. Electricity, Netflix)*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currency)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { dueDayText = it },
                    label = { Text("Due Day of Month (1-31)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(listOf("MONTHLY", "QUARTERLY", "YEARLY"), cycle, { cycle = it })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Subscription", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isSubscription, onCheckedChange = { isSubscription = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BillItem(
                            title = title.trim(),
                            amount = amount,
                            dueDayOfMonth = dueDay,
                            billingCycle = cycle,
                            subscription = isSubscription
                        )
                    )
                },
                enabled = title.trim().isNotEmpty() && amount > 0.0
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
