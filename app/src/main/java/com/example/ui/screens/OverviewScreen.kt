package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.RecurringTransaction
import com.example.data.model.TransactionType
import com.example.ui.AccountBalance
import com.example.ui.LedgerDashboardData
import com.example.ui.components.DonutCategoryChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.MonthlyVelocityChart
import com.example.ui.components.OverallBudgetGauge
import com.example.ui.components.SavingsGoalProgressRing
import com.example.ui.components.YearlyCashFlowChart
import com.example.ui.theme.BorrowedCoral
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetWarn
import com.example.ui.theme.LentGreen
import com.example.ui.util.FormatUtils

private enum class VelocityChartMode {
    DAILY,
    SIX_MONTH,
    YEARLY
}

@Composable
fun OverviewScreen(
    data: LedgerDashboardData,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDuplicateExpense: (Expense) -> Unit = {},
    onDeleteExpense: (String) -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenAccounts: () -> Unit,
    onEditSavingsGoal: () -> Unit,
    onAddSavingsDeposit: () -> Unit,
    onPostRecurring: (RecurringTransaction) -> Unit,
    onSkipRecurring: (RecurringTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var breakdownType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var selectedChartCategoryKey by remember(data.selectedMonthKey, breakdownType) {
        mutableStateOf<String?>(null)
    }
    var velocityMode by remember { mutableStateOf(VelocityChartMode.DAILY) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MonthSwitcherBar(
                monthKey = data.selectedMonthKey,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        // Hero Monthly Summary & Cash Flow Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.06f)
                                )
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Spent in ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatCents(data.totalMonthSpentCents),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (data.overallBudgetCents > 0L) {
                                val remaining = data.remainingBudgetCents
                                val isOver = remaining < 0L
                                Surface(
                                    color = if (isOver) {
                                        BudgetDanger.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable(onClick = onOpenBudgets)
                                ) {
                                    Text(
                                        text = if (isOver) {
                                            "Over budget by ${FormatUtils.formatCents(-remaining)}"
                                        } else {
                                            "${FormatUtils.formatCents(remaining)} left of ${FormatUtils.formatCents(data.overallBudgetCents)}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOver) {
                                            BudgetDanger
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable(onClick = onOpenBudgets)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Set monthly budget",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        OverallBudgetGauge(
                            spentCents = data.totalMonthSpentCents,
                            budgetCents = data.overallBudgetCents,
                            size = 92.dp
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Income",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${FormatUtils.formatCents(data.totalMonthIncomeCents)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LentGreen
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Net Cash Flow",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val net = data.netCashFlowCents
                            val netText = if (net >= 0L) {
                                "+${FormatUtils.formatCents(net)}"
                            } else {
                                "-${FormatUtils.formatCents(-net)}"
                            }
                            Text(
                                text = netText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (net >= 0L) LentGreen else BorrowedCoral
                            )
                        }
                    }
                }
            }
        }

        // Due Recurring Rules Banner
        if (data.dueRecurringRules.isNotEmpty()) {
            item {
                val firstDue = data.dueRecurringRules.first()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_due_recurring_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = BudgetWarn.copy(alpha = 0.12f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EventRepeat,
                                    contentDescription = null,
                                    tint = BudgetWarn
                                )
                                Text(
                                    text = "${data.dueRecurringRules.size} Recurring Due",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = onOpenAccounts) {
                                Text("Manage")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = firstDue.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sign = when (firstDue.entryTypeEnum()) {
                                    TransactionType.INCOME -> "+"
                                    TransactionType.EXPENSE -> "-"
                                    TransactionType.TRANSFER -> "⇄ "
                                }
                                Text(
                                    text = "$sign${FormatUtils.formatCents(firstDue.amountCents)} • Due ${FormatUtils.formatDateShort(firstDue.nextDueMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { onSkipRecurring(firstDue) }) {
                                    Text("Skip")
                                }
                                FilledTonalButton(onClick = { onPostRecurring(firstDue) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Post")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Accounts & Wallets Quick Strip
        item {
            if (data.accountBalances.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Accounts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onOpenAccounts) {
                            Text("All (${data.accountBalances.size})")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(
                            items = data.accountBalances,
                            key = { it.account.id }
                        ) { ab ->
                            OverviewAccountPill(
                                accountBalance = ab,
                                onClick = onOpenAccounts
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenAccounts)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Track Bank, Cash & Card Balances",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Add accounts & recurring schedules in Accounts tab",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onOpenAccounts) {
                            Text("Set up")
                        }
                    }
                }
            }
        }

        // Lent & Borrowed Snapshot Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LoanSnapshotTile(
                    label = "Owed to You",
                    amountCents = data.totalLentOutstandingCents,
                    accentColor = LentGreen,
                    icon = Icons.Rounded.ArrowUpward,
                    onClick = onOpenLoans,
                    modifier = Modifier.weight(1f)
                )
                LoanSnapshotTile(
                    label = "You Owe",
                    amountCents = data.totalBorrowedOutstandingCents,
                    accentColor = BorrowedCoral,
                    icon = Icons.Rounded.ArrowDownward,
                    onClick = onOpenLoans,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Monthly Savings Goal Snapshot Card
        item {
            val goal = data.currentSavingsGoal
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onEditSavingsGoal)
                    .testTag("overview_savings_goal_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                if (goal == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = "Savings goal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Monthly Savings Goal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Set a target to save in ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = onEditSavingsGoal) {
                            Text("Set Goal")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = goal.note?.takeIf { it.isNotBlank() } ?: "Monthly Savings Goal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${FormatUtils.formatCents(goal.savedCents)} saved",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (goal.savedCents >= goal.targetCents) {
                                    LentGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = if (goal.remainingToGoalCents == 0L) {
                                    "Target of ${FormatUtils.formatCents(goal.targetCents)} reached!"
                                } else {
                                    "${FormatUtils.formatCents(goal.remainingToGoalCents)} left of ${FormatUtils.formatCents(goal.targetCents)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onAddSavingsDeposit,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("overview_add_savings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onEditSavingsGoal,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        SavingsGoalProgressRing(
                            savedCents = goal.savedCents,
                            targetCents = goal.targetCents,
                            size = 84.dp
                        )
                    }
                }
            }
        }

        // Category Spending / Income Donut Chart Card
        item {
            val isExpenseDonut = breakdownType == TransactionType.EXPENSE
            val activeBreakdowns = if (isExpenseDonut) data.categoryBreakdowns else data.incomeBreakdowns
            val activeTotal = if (isExpenseDonut) data.totalMonthSpentCents else data.totalMonthIncomeCents

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Category Breakdown",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isExpenseDonut) "Tap a slice to inspect spending" else "Tap a slice to inspect income",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = isExpenseDonut,
                                onClick = { breakdownType = TransactionType.EXPENSE },
                                label = { Text("Expenses") },
                                modifier = Modifier.testTag("overview_donut_expense_chip")
                            )
                            FilterChip(
                                selected = !isExpenseDonut,
                                onClick = { breakdownType = TransactionType.INCOME },
                                label = { Text("Income") },
                                modifier = Modifier.testTag("overview_donut_income_chip")
                            )
                        }
                    }

                    if (activeTotal == 0L) {
                        EmptyStateCard(
                            title = if (isExpenseDonut) "No expenses yet" else "No income yet",
                            subtitle = if (isExpenseDonut) {
                                "Log your first expense in ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)} to unlock category charts."
                            } else {
                                "Record income in ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)} to see income distribution."
                            },
                            actionLabel = if (isExpenseDonut) "Log Expense" else "Add Income",
                            onActionClick = onAddExpense
                        )
                    } else {
                        DonutCategoryChart(
                            breakdowns = activeBreakdowns,
                            totalSpentCents = activeTotal,
                            selectedCategoryKey = selectedChartCategoryKey,
                            onSelectCategoryKey = { selectedChartCategoryKey = it },
                            centerDefaultLabel = if (isExpenseDonut) "Total Spent" else "Total Income"
                        )
                    }
                }
            }
        }

        // Daily / 6-Month / 12-Month Velocity & Cash Flow Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (velocityMode) {
                                VelocityChartMode.DAILY -> "Daily Pace"
                                VelocityChartMode.SIX_MONTH -> "6-Month vs Budget"
                                VelocityChartMode.YEARLY -> "12-Month Cash Flow"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = velocityMode == VelocityChartMode.DAILY,
                                onClick = { velocityMode = VelocityChartMode.DAILY },
                                label = { Text("Daily") }
                            )
                            FilterChip(
                                selected = velocityMode == VelocityChartMode.SIX_MONTH,
                                onClick = { velocityMode = VelocityChartMode.SIX_MONTH },
                                label = { Text("6M") }
                            )
                            FilterChip(
                                selected = velocityMode == VelocityChartMode.YEARLY,
                                onClick = { velocityMode = VelocityChartMode.YEARLY },
                                label = { Text("12M") },
                                modifier = Modifier.testTag("overview_chart_12m_chip")
                            )
                        }
                    }

                    when (velocityMode) {
                        VelocityChartMode.YEARLY -> {
                            YearlyCashFlowChart(points = data.yearlyCashFlow)
                        }
                        VelocityChartMode.DAILY, VelocityChartMode.SIX_MONTH -> {
                            MonthlyVelocityChart(
                                dailyPoints = data.dailyPoints,
                                sixMonthTrend = data.sixMonthTrend,
                                showSixMonthView = velocityMode == VelocityChartMode.SIX_MONTH
                            )
                        }
                    }
                }
            }
        }

        // Recent Activity Section
        if (data.monthTransactions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenExpenses) {
                        Text("See all (${data.monthTransactions.size})")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            items(
                items = data.monthTransactions.take(4),
                key = { it.id }
            ) { txn ->
                ExpenseItemCard(
                    expense = txn,
                    accountsById = data.accountsById,
                    customCategoriesById = data.customCategoriesById,
                    onEdit = { onEditExpense(txn) },
                    onDuplicate = { onDuplicateExpense(txn) },
                    onDelete = { onDeleteExpense(txn.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun OverviewAccountPill(
    accountBalance: AccountBalance,
    onClick: () -> Unit
) {
    val account = accountBalance.account
    val accent = account.accentColor
    val bal = accountBalance.currentBalanceCents
    val balText = if (bal < 0L) "-${FormatUtils.formatCents(-bal)}" else FormatUtils.formatCents(bal)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .widthIn(min = 144.dp, max = 190.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = account.accountTypeEnum().icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = balText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (bal < 0L) BorrowedCoral else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LoanSnapshotTile(
    label: String,
    amountCents: Long,
    accentColor: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("overview_loan_tile_${label.lowercase().replace(" ", "_")}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = FormatUtils.formatCents(amountCents),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}
