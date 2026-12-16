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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CATEGORY_OVERALL
import com.example.ui.CategoryBreakdown
import com.example.ui.LedgerDashboardData
import com.example.ui.components.BudgetVsActualChart
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.MonthlySavingsTrendChart
import com.example.ui.components.OverallBudgetGauge
import com.example.ui.components.SavingsGoalProgressRing
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.BudgetWarn
import com.example.ui.theme.LentGreen
import com.example.ui.util.FormatUtils

@Composable
fun BudgetsScreen(
    data: LedgerDashboardData,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditBudget: (categoryKey: String, currentLimitCents: Long?) -> Unit,
    onEditSavingsGoal: () -> Unit,
    onAddSavingsDeposit: () -> Unit,
    onManageCustomCategories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasCategoryBudgets = data.categoryBreakdowns.any { (it.budgetLimitCents ?: 0L) > 0L }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MonthSwitcherBar(
                monthKey = data.selectedMonthKey,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        // Overall Monthly Cap Card
        item {
            val explicitOverall = data.monthBudgets[CATEGORY_OVERALL]?.limitCents
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Monthly Budget Cap",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (data.overallBudgetCents > 0L) {
                                val source = if (data.hasExplicitOverallBudget) "Custom cap" else "Sum of category budgets"
                                "${FormatUtils.formatCents(data.overallBudgetCents)} • $source"
                            } else {
                                "Set an overall monthly limit or per-category caps below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onEditBudget(CATEGORY_OVERALL, explicitOverall) },
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("edit_overall_budget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (explicitOverall != null) "Edit Overall Cap" else "Set Overall Cap")
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    OverallBudgetGauge(
                        spentCents = data.totalMonthSpentCents,
                        budgetCents = data.overallBudgetCents,
                        size = 88.dp
                    )
                }
            }
        }

        // Monthly Savings Goal Card
        item {
            val goal = data.currentSavingsGoal
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budgets_savings_goal_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = goal?.note?.takeIf { it.isNotBlank() } ?: "Monthly Savings Goal",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (goal == null) {
                            Text(
                                text = "Set a monthly savings target and track deposits toward your goal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onEditSavingsGoal,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("set_savings_goal_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Set Savings Goal")
                            }
                        } else {
                            Text(
                                text = "${FormatUtils.formatCents(goal.savedCents)} of ${FormatUtils.formatCents(goal.targetCents)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (goal.savedCents >= goal.targetCents) {
                                    LentGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = if (goal.remainingToGoalCents == 0L) {
                                    "Goal reached for ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)}!"
                                } else {
                                    "${FormatUtils.formatCents(goal.remainingToGoalCents)} left to reach target"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onAddSavingsDeposit,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("budgets_add_savings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Savings", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onEditSavingsGoal,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("edit_savings_goal_button")
                                ) {
                                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    SavingsGoalProgressRing(
                        savedCents = goal?.savedCents ?: 0L,
                        targetCents = goal?.targetCents ?: 0L,
                        size = 88.dp
                    )
                }
            }
        }

        // 6-Month Savings History Chart
        if (data.sixMonthSavingsTrend.any { it.targetCents > 0L || it.savedCents > 0L }) {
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
                                text = "6-Month Savings Progress",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                                    )
                                    Text(
                                        text = "Target",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        MonthlySavingsTrendChart(points = data.sixMonthSavingsTrend)
                    }
                }
            }
        }

        // Budget vs Actual Comparison Chart
        if (hasCategoryBudgets) {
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
                        Text(
                            text = "Budget vs Actual Spend",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        BudgetVsActualChart(breakdowns = data.categoryBreakdowns)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category Budgets",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onManageCustomCategories) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Custom")
                }
            }
        }

        items(
            items = data.categoryBreakdowns,
            key = { it.key }
        ) { breakdown ->
            CategoryBudgetCard(
                breakdown = breakdown,
                onClick = {
                    onEditBudget(breakdown.key, breakdown.budgetLimitCents)
                }
            )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun CategoryBudgetCard(
    breakdown: CategoryBreakdown,
    onClick: () -> Unit
) {
    val limit = breakdown.budgetLimitCents
    val ratio = if (limit != null && limit > 0L) {
        breakdown.spentCents.toFloat() / limit.toFloat()
    } else {
        0f
    }
    val statusColor = when {
        limit == null -> MaterialTheme.colorScheme.outline
        ratio >= 1f -> BudgetDanger
        ratio >= 0.78f -> BudgetWarn
        else -> BudgetSafe
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("budget_card_${breakdown.key.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(breakdown.color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = breakdown.icon,
                        contentDescription = breakdown.label,
                        tint = breakdown.color,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = breakdown.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (breakdown.isCustom) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (limit != null) {
                            "${FormatUtils.formatCents(breakdown.spentCents)} of ${FormatUtils.formatCents(limit)}"
                        } else {
                            "Spent ${FormatUtils.formatCents(breakdown.spentCents)} • No cap set"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = if (limit != null) {
                        statusColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (limit != null) {
                            val left = limit - breakdown.spentCents
                            if (left >= 0L) "${FormatUtils.formatCents(left)} left"
                            else "Over ${FormatUtils.formatCents(-left)}"
                        } else {
                            "Set cap"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (limit != null) statusColor else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (limit != null && limit > 0L) {
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
