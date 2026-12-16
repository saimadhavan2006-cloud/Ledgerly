package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.TransactionType
import com.example.data.model.resolveCategoryLabel
import com.example.ui.LedgerDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.theme.BorrowedCoral
import com.example.ui.theme.LentGreen
import com.example.ui.util.FormatUtils

@Composable
fun ExpensesScreen(
    data: LedgerDashboardData,
    selectedType: TransactionType?,
    onSelectType: (TransactionType?) -> Unit,
    selectedCategoryKey: String?,
    onSelectCategoryKey: (String?) -> Unit,
    selectedAccountId: String?,
    onSelectAccount: (String?) -> Unit,
    sortByHighest: Boolean,
    onToggleSortByHighest: (Boolean) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDuplicateExpense: (Expense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onExportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val query = searchQuery.trim()
    val filteredTransactions = data.monthTransactions.filter { txn ->
        val matchesType = selectedType == null || txn.entryTypeEnum() == selectedType
        val matchesCategory = when {
            selectedCategoryKey == null -> true
            selectedType == TransactionType.TRANSFER -> true
            selectedType != null -> txn.entryTypeEnum() == selectedType && txn.category == selectedCategoryKey
            else -> txn.entryTypeEnum() != TransactionType.TRANSFER && txn.category == selectedCategoryKey
        }
        val matchesAccount = if (selectedAccountId == null) {
            true
        } else {
            txn.accountId == selectedAccountId || txn.toAccountId == selectedAccountId
        }
        val matchesQuery = if (query.isEmpty()) {
            true
        } else {
            val srcName = txn.accountId?.let { data.accountsById[it]?.name }.orEmpty()
            val dstName = txn.toAccountId?.let { data.accountsById[it]?.name }.orEmpty()
            txn.title.contains(query, ignoreCase = true) ||
                txn.note.orEmpty().contains(query, ignoreCase = true) ||
                txn.displayCategoryLabel(data.customCategoriesById).contains(query, ignoreCase = true) ||
                srcName.contains(query, ignoreCase = true) ||
                dstName.contains(query, ignoreCase = true)
        }
        matchesType && matchesCategory && matchesAccount && matchesQuery
    }.let { list ->
        if (sortByHighest) list.sortedByDescending { it.amountCents } else list
    }

    val filteredSpentCents = filteredTransactions
        .filter { it.entryTypeEnum() == TransactionType.EXPENSE }
        .sumOf { it.amountCents }
    val filteredIncomeCents = filteredTransactions
        .filter { it.entryTypeEnum() == TransactionType.INCOME }
        .sumOf { it.amountCents }
    val filteredTransferCents = filteredTransactions
        .filter { it.entryTypeEnum() == TransactionType.TRANSFER }
        .sumOf { it.amountCents }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonthSwitcherBar(
                monthKey = data.selectedMonthKey,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search title, category, account, or note...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_search_input")
            )
        }

        // Entry Type + Sort Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { onSelectType(null) },
                        label = { Text("All (${data.monthTransactions.size})") },
                        modifier = Modifier.testTag("filter_type_all")
                    )
                }
                items(TransactionType.entries) { type ->
                    val isSelected = selectedType == type
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectType(if (isSelected) null else type) },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("filter_type_${type.name.lowercase()}")
                    )
                }
                item {
                    FilterChip(
                        selected = sortByHighest,
                        onClick = { onToggleSortByHighest(!sortByHighest) },
                        label = { Text(if (sortByHighest) "Highest" else "Newest") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort order",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("activity_sort_chip")
                    )
                }
            }
        }

        // Account Filter Chips
        if (data.accountBalances.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { onSelectAccount(null) },
                            label = { Text("All Accounts") }
                        )
                    }
                    items(
                        items = data.accountBalances,
                        key = { it.account.id }
                    ) { ab ->
                        val acc = ab.account
                        val isSelected = selectedAccountId == acc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectAccount(if (isSelected) null else acc.id) },
                            label = { Text(acc.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = acc.accountTypeEnum().icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = acc.accentColor.copy(alpha = 0.18f),
                                selectedLeadingIconColor = acc.accentColor
                            )
                        )
                    }
                }
            }
        }

        // Category Filter Chips (Built-in + Custom)
        if (selectedType != TransactionType.TRANSFER) {
            item {
                val showIncomeCats = selectedType == TransactionType.INCOME
                val matchingCustom = data.customCategories.filter {
                    if (showIncomeCats) it.entryTypeEnum() == TransactionType.INCOME
                    else it.entryTypeEnum() == TransactionType.EXPENSE
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryKey == null,
                            onClick = { onSelectCategoryKey(null) },
                            label = { Text("All Categories") }
                        )
                    }
                    if (showIncomeCats) {
                        items(IncomeCategory.entries) { category ->
                            val isSelected = selectedCategoryKey == category.name
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onSelectCategoryKey(if (isSelected) null else category.name)
                                },
                                label = { Text(category.shortLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.chartColor.copy(alpha = 0.18f),
                                    selectedLeadingIconColor = category.chartColor
                                )
                            )
                        }
                    } else {
                        items(ExpenseCategory.entries) { category ->
                            val isSelected = selectedCategoryKey == category.name
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onSelectCategoryKey(if (isSelected) null else category.name)
                                },
                                label = { Text(category.shortLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.chartColor.copy(alpha = 0.18f),
                                    selectedLeadingIconColor = category.chartColor
                                )
                            )
                        }
                    }
                    items(
                        items = matchingCustom,
                        key = { it.id }
                    ) { custom ->
                        val isSelected = selectedCategoryKey == custom.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onSelectCategoryKey(if (isSelected) null else custom.id)
                            },
                            label = { Text(custom.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = custom.iconEnum().icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = custom.chartColor.copy(alpha = 0.18f),
                                selectedLeadingIconColor = custom.chartColor
                            )
                        )
                    }
                }
            }
        }

        // Summary & Export Banner
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val resolvedCatTitle = selectedCategoryKey?.let { key ->
                                resolveCategoryLabel(
                                    categoryKey = key,
                                    entryType = selectedType ?: TransactionType.EXPENSE,
                                    customCategoriesById = data.customCategoriesById
                                )
                            }
                            val titleText = when {
                                selectedType == TransactionType.INCOME -> resolvedCatTitle ?: "Income"
                                selectedType == TransactionType.TRANSFER -> "Transfers"
                                resolvedCatTitle != null -> resolvedCatTitle
                                selectedType == TransactionType.EXPENSE -> "Expenses"
                                else -> "Monthly Cash Flow"
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${filteredTransactions.size} transaction${if (filteredTransactions.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        when (selectedType) {
                            TransactionType.INCOME -> Text(
                                text = "+${FormatUtils.formatCents(filteredIncomeCents)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = LentGreen
                            )
                            TransactionType.TRANSFER -> Text(
                                text = FormatUtils.formatCents(filteredTransferCents),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            TransactionType.EXPENSE -> Text(
                                text = FormatUtils.formatCents(filteredSpentCents),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            null -> {
                                Column(horizontalAlignment = Alignment.End) {
                                    val net = filteredIncomeCents - filteredSpentCents
                                    val netPrefix = if (net >= 0L) "+" else "-"
                                    Text(
                                        text = "$netPrefix${FormatUtils.formatCents(if (net >= 0L) net else -net)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (net >= 0L) LentGreen else BorrowedCoral
                                    )
                                    Text(
                                        text = "+${FormatUtils.formatCentsCompact(filteredIncomeCents)} / -${FormatUtils.formatCentsCompact(filteredSpentCents)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (data.allExpenses.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Download or share statement",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilledTonalButton(
                                onClick = onExportClick,
                                modifier = Modifier.testTag("expenses_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export PDF / CSV")
                            }
                        }
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                val catTitle = selectedCategoryKey?.let {
                    resolveCategoryLabel(
                        it,
                        selectedType ?: TransactionType.EXPENSE,
                        data.customCategoriesById
                    )
                }
                EmptyStateCard(
                    title = if (query.isNotEmpty()) {
                        "No matches for \"$query\""
                    } else if (selectedType != null) {
                        "No ${selectedType.label.lowercase()} entries"
                    } else if (catTitle != null) {
                        "No $catTitle transactions"
                    } else {
                        "No transactions logged"
                    },
                    subtitle = if (query.isNotEmpty()) {
                        "Try a different search term or clear your active filters."
                    } else {
                        "Tap below to record an expense, income, or account transfer for ${FormatUtils.formatMonthDisplay(data.selectedMonthKey, short = true)}."
                    },
                    actionLabel = "Add Transaction",
                    onActionClick = onAddExpense
                )
            }
        } else {
            items(
                items = filteredTransactions,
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
