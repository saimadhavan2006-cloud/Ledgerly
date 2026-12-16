package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CATEGORY_OVERALL
import com.example.data.model.CATEGORY_TRANSFER
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.LedgerAccount
import com.example.data.model.LoanDirection
import com.example.data.model.LoanRecord
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.resolveCategoryLabel
import com.example.ui.util.CalculatorEngine
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorSheet(
    initialExpense: Expense?,
    accounts: List<LedgerAccount> = emptyList(),
    customCategories: List<CustomCategory> = emptyList(),
    initialEntryType: TransactionType = TransactionType.EXPENSE,
    initialAccountId: String? = null,
    onCreateCustomCategory: ((TransactionType) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        spentAtMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var entryType by remember(initialExpense, initialEntryType) {
        mutableStateOf(initialExpense?.entryTypeEnum() ?: initialEntryType)
    }
    var title by remember(initialExpense) { mutableStateOf(initialExpense?.title.orEmpty()) }
    var amountText by remember(initialExpense) {
        mutableStateOf(
            initialExpense?.let { FormatUtils.centsToInputString(it.amountCents) }.orEmpty()
        )
    }
    var selectedExpenseKey by remember(initialExpense) {
        mutableStateOf(
            if (initialExpense?.entryTypeEnum() == TransactionType.EXPENSE) {
                initialExpense.category
            } else {
                ExpenseCategory.FOOD.name
            }
        )
    }
    var selectedIncomeKey by remember(initialExpense) {
        mutableStateOf(
            if (initialExpense?.entryTypeEnum() == TransactionType.INCOME) {
                initialExpense.category
            } else {
                IncomeCategory.SALARY.name
            }
        )
    }
    var selectedAccountId by remember(initialExpense, initialAccountId, accounts) {
        mutableStateOf(
            initialExpense?.accountId ?: initialAccountId ?: accounts.firstOrNull()?.id
        )
    }
    var selectedToAccountId by remember(initialExpense, accounts) {
        mutableStateOf(
            initialExpense?.toAccountId
                ?: accounts.firstOrNull { it.id != (initialAccountId ?: accounts.firstOrNull()?.id) }?.id
        )
    }
    var spentAtMillis by remember(initialExpense) {
        mutableLongStateOf(initialExpense?.spentAtMillis ?: System.currentTimeMillis())
    }
    var note by remember(initialExpense) { mutableStateOf(initialExpense?.note.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val headerTitle = if (initialExpense == null) {
                when (entryType) {
                    TransactionType.EXPENSE -> "Log Expense"
                    TransactionType.INCOME -> "Log Income"
                    TransactionType.TRANSFER -> "Record Transfer"
                }
            } else {
                when (entryType) {
                    TransactionType.EXPENSE -> "Edit Expense"
                    TransactionType.INCOME -> "Edit Income"
                    TransactionType.TRANSFER -> "Edit Transfer"
                }
            }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = entryType == type,
                        onClick = {
                            entryType = type
                            validationError = null
                            if (type == TransactionType.TRANSFER && selectedToAccountId == null && accounts.size >= 2) {
                                selectedToAccountId = accounts.firstOrNull { it.id != selectedAccountId }?.id
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TransactionType.entries.size
                        ),
                        modifier = Modifier.testTag("txn_type_${type.name.lowercase()}")
                    ) {
                        Text(type.label)
                    }
                }
            }

            val currency = FormatUtils.activeCurrency
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    validationError = null
                },
                label = { Text("Amount (${currency.symbol})") },
                prefix = { Text("${currency.symbol} ") },
                placeholder = { Text("0.00") },
                trailingIcon = {
                    IconButton(
                        onClick = { showCalculator = !showCalculator },
                        modifier = Modifier.testTag("toggle_calculator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = "Toggle calculator",
                            tint = if (showCalculator) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            if (showCalculator) {
                InlineCalculatorPad(
                    initialAmountText = amountText,
                    currencySymbol = currency.symbol,
                    onApplyAmount = { resolved ->
                        amountText = resolved
                        validationError = null
                    },
                    onClose = { showCalculator = false }
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 80) title = it
                    validationError = null
                },
                label = { Text("Title") },
                placeholder = {
                    Text(
                        when (entryType) {
                            TransactionType.EXPENSE -> "e.g., Trader Joe's, Dinner, Metro pass"
                            TransactionType.INCOME -> "e.g., Monthly Salary, Freelance Invoice"
                            TransactionType.TRANSFER -> "e.g., Savings Top-up, ATM Cash"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            if (entryType != TransactionType.TRANSFER) {
                val customForType = remember(customCategories, entryType) {
                    customCategories.filter { it.entryTypeEnum() == entryType }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (entryType == TransactionType.EXPENSE) {
                            ExpenseCategory.entries.forEach { category ->
                                val selected = selectedExpenseKey == category.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedExpenseKey = category.name },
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
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedLeadingIconColor = category.chartColor
                                    )
                                )
                            }
                            customForType.forEach { custom ->
                                val selected = selectedExpenseKey == custom.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedExpenseKey = custom.id },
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
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedLeadingIconColor = custom.chartColor
                                    )
                                )
                            }
                        } else {
                            IncomeCategory.entries.forEach { category ->
                                val selected = selectedIncomeKey == category.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedIncomeKey = category.name },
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
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedLeadingIconColor = category.chartColor
                                    )
                                )
                            }
                            customForType.forEach { custom ->
                                val selected = selectedIncomeKey == custom.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedIncomeKey = custom.id },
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
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedLeadingIconColor = custom.chartColor
                                    )
                                )
                            }
                        }
                        if (onCreateCustomCategory != null) {
                            FilterChip(
                                selected = false,
                                onClick = { onCreateCustomCategory(entryType) },
                                label = { Text("Custom") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "New custom category",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (accounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (entryType == TransactionType.TRANSFER) "From Account" else "Account (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (entryType != TransactionType.TRANSFER) {
                            FilterChip(
                                selected = selectedAccountId == null,
                                onClick = { selectedAccountId = null },
                                label = { Text("None") }
                            )
                        }
                        accounts.forEach { acct ->
                            FilterChip(
                                selected = selectedAccountId == acct.id,
                                onClick = {
                                    selectedAccountId = acct.id
                                    validationError = null
                                },
                                label = { Text(acct.name) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = acct.accountTypeEnum().icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                if (entryType == TransactionType.TRANSFER) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "To Account",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (accounts.size < 2) {
                            Text(
                                text = "Add a second account on the Accounts tab to transfer funds between wallets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                accounts.forEach { acct ->
                                    FilterChip(
                                        selected = selectedToAccountId == acct.id,
                                        onClick = {
                                            selectedToAccountId = acct.id
                                            validationError = null
                                        },
                                        label = { Text(acct.name) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = acct.accountTypeEnum().icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (entryType == TransactionType.TRANSFER) {
                Text(
                    text = "Tip: Add accounts on the Accounts tab to track balances across wallets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Date: ${FormatUtils.formatDateShort(spentAtMillis)}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    val resolvedAmountText = CalculatorEngine.evaluateToFormattedAmount(amountText) ?: amountText
                    val cents = FormatUtils.parseAmountToCents(resolvedAmountText)
                    val categoryKey = when (entryType) {
                        TransactionType.EXPENSE -> selectedExpenseKey
                        TransactionType.INCOME -> selectedIncomeKey
                        TransactionType.TRANSFER -> CATEGORY_TRANSFER
                    }
                    when {
                        cents == null -> validationError = "Enter a valid positive amount."
                        trimmedTitle.isEmpty() -> validationError = "Enter a short title."
                        entryType == TransactionType.TRANSFER &&
                            accounts.size >= 2 &&
                            (selectedAccountId == null || selectedToAccountId == null) ->
                            validationError = "Select both source and destination accounts."
                        entryType == TransactionType.TRANSFER &&
                            selectedAccountId != null &&
                            selectedAccountId == selectedToAccountId ->
                            validationError = "Choose two different accounts for a transfer."
                        else -> {
                            onSave(
                                trimmedTitle,
                                cents,
                                entryType,
                                categoryKey,
                                spentAtMillis,
                                selectedAccountId,
                                if (entryType == TransactionType.TRANSFER) selectedToAccountId else null,
                                note.trim().takeIf { it.isNotEmpty() }
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_expense_button")
            ) {
                Text(
                    if (initialExpense == null) {
                        when (entryType) {
                            TransactionType.EXPENSE -> "Save Expense"
                            TransactionType.INCOME -> "Save Income"
                            TransactionType.TRANSFER -> "Record Transfer"
                        }
                    } else {
                        "Update Transaction"
                    }
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = spentAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { spentAtMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorDialog(
    monthKey: String,
    categoryKey: String,
    currentLimitCents: Long?,
    customCategoriesById: Map<String, CustomCategory> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: (limitCents: Long) -> Unit,
    onDelete: (() -> Unit)?
) {
    var amountText by remember(categoryKey, currentLimitCents) {
        mutableStateOf(
            currentLimitCents?.let { FormatUtils.centsToInputString(it) }.orEmpty()
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val displayTitle = if (categoryKey == CATEGORY_OVERALL) {
        "Overall Monthly Budget"
    } else {
        resolveCategoryLabel(categoryKey, TransactionType.EXPENSE, customCategoriesById)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = FormatUtils.formatMonthDisplay(monthKey),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            val currency = FormatUtils.activeCurrency
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text("Monthly Limit (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    placeholder = { Text(currency.categoryBudgetPresets.firstOrNull() ?: "500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )

                val presets = if (categoryKey == CATEGORY_OVERALL) {
                    currency.overallBudgetPresets
                } else {
                    currency.categoryBudgetPresets
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = amountText == preset,
                            onClick = {
                                amountText = preset
                                validationError = null
                            },
                            label = { Text("${currency.symbol}$preset") }
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = FormatUtils.parseAmountToCents(amountText)
                    if (cents == null) {
                        validationError = "Enter a valid budget amount above ${FormatUtils.formatCents(0L)}."
                    } else {
                        onSave(cents)
                    }
                },
                modifier = Modifier.testTag("save_budget_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null && currentLimitCents != null) {
                    TextButton(onClick = onDelete) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanEditorSheet(
    initialLoan: LoanRecord?,
    onDismiss: () -> Unit,
    onSave: (
        personName: String,
        direction: LoanDirection,
        principalCents: Long,
        dueDateMillis: Long?,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var direction by remember(initialLoan) {
        mutableStateOf(initialLoan?.directionEnum() ?: LoanDirection.LENT)
    }
    var personName by remember(initialLoan) {
        mutableStateOf(initialLoan?.personName.orEmpty())
    }
    var amountText by remember(initialLoan) {
        mutableStateOf(
            initialLoan?.let { FormatUtils.centsToInputString(it.principalCents) }.orEmpty()
        )
    }
    var dueDateMillis by remember(initialLoan) {
        mutableStateOf(initialLoan?.dueDateMillis)
    }
    var note by remember(initialLoan) { mutableStateOf(initialLoan?.note.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialLoan == null) "Track Lent or Borrowed" else "Edit Record",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                LoanDirection.entries.forEachIndexed { index, dir ->
                    SegmentedButton(
                        selected = direction == dir,
                        onClick = { direction = dir },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = LoanDirection.entries.size
                        )
                    ) {
                        Text(if (dir == LoanDirection.LENT) "I Lent Money" else "I Borrowed")
                    }
                }
            }

            OutlinedTextField(
                value = personName,
                onValueChange = {
                    if (it.length <= 60) personName = it
                    validationError = null
                },
                label = {
                    Text(
                        if (direction == LoanDirection.LENT) "Borrower's Name" else "Lender's Name"
                    )
                },
                placeholder = { Text("e.g., Jordan Lee") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_person_input")
            )

            val currency = FormatUtils.activeCurrency
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    validationError = null
                },
                label = { Text("Principal Amount (${currency.symbol})") },
                prefix = { Text("${currency.symbol} ") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_amount_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dueDateMillis?.let {
                            "Due: ${FormatUtils.formatDateShort(it)}"
                        } ?: "Add Due Date (Optional)"
                    )
                }
                if (dueDateMillis != null) {
                    IconButton(onClick = { dueDateMillis = null }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "Clear due date"
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g., Split dinner bill, trip deposit") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val trimmedName = personName.trim()
                    val cents = FormatUtils.parseDollarsToCents(amountText)
                    when {
                        trimmedName.isEmpty() -> validationError = "Enter the person's name."
                        cents == null -> validationError = "Enter a valid positive amount."
                        else -> {
                            onSave(
                                trimmedName,
                                direction,
                                cents,
                                dueDateMillis,
                                note.trim().takeIf { it.isNotEmpty() }
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_loan_button")
            ) {
                Text(if (initialLoan == null) "Save Record" else "Update Record")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            if (it > 0L) dueDateMillis = it
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanPaymentDialog(
    loan: LoanRecord,
    onDismiss: () -> Unit,
    onRecordPayment: (paymentCents: Long) -> Unit
) {
    val remaining = loan.remainingCents
    var amountText by remember(loan) {
        mutableStateOf(FormatUtils.centsToInputString(remaining))
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Record Repayment",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${loan.personName} • Remaining: ${FormatUtils.formatCents(remaining)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            val currency = FormatUtils.activeCurrency
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text("Payment Amount (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val halfCents = (remaining / 2L).coerceAtLeast(1L)
                    if (remaining >= 200L) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                amountText = FormatUtils.centsToInputString(halfCents)
                                validationError = null
                            },
                            label = { Text("50% (${FormatUtils.formatCents(halfCents)})") }
                        )
                    }
                    FilterChip(
                        selected = amountText == FormatUtils.centsToInputString(remaining),
                        onClick = {
                            amountText = FormatUtils.centsToInputString(remaining)
                            validationError = null
                        },
                        label = { Text("Full (${FormatUtils.formatCents(remaining)})") }
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = FormatUtils.parseDollarsToCents(amountText)
                    when {
                        cents == null -> validationError = "Enter a valid positive amount."
                        cents > remaining -> validationError = "Cannot exceed remaining balance."
                        else -> onRecordPayment(cents)
                    }
                },
                modifier = Modifier.testTag("save_payment_button")
            ) {
                Text("Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsGoalEditorDialog(
    monthKey: String,
    currentGoal: SavingsGoal?,
    onDismiss: () -> Unit,
    onSave: (targetCents: Long, savedCents: Long, note: String?) -> Unit,
    onDelete: (() -> Unit)?
) {
    var targetText by remember(monthKey, currentGoal) {
        mutableStateOf(
            currentGoal?.let { FormatUtils.centsToInputString(it.targetCents) }.orEmpty()
        )
    }
    var savedText by remember(monthKey, currentGoal) {
        mutableStateOf(
            currentGoal?.let {
                if (it.savedCents > 0L) FormatUtils.centsToInputString(it.savedCents) else "0"
            } ?: "0"
        )
    }
    var noteText by remember(monthKey, currentGoal) {
        mutableStateOf(currentGoal?.note.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (currentGoal == null) "Set Savings Goal" else "Edit Savings Goal",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = FormatUtils.formatMonthDisplay(monthKey),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            val currency = FormatUtils.activeCurrency
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        targetText = it
                        validationError = null
                    },
                    label = { Text("Monthly Target (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    placeholder = { Text(currency.savingsTargetPresets.firstOrNull() ?: "500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_target_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currency.savingsTargetPresets.forEach { preset ->
                        FilterChip(
                            selected = targetText == preset,
                            onClick = {
                                targetText = preset
                                validationError = null
                            },
                            label = { Text("${currency.symbol}$preset") }
                        )
                    }
                }

                OutlinedTextField(
                    value = savedText,
                    onValueChange = {
                        savedText = it
                        validationError = null
                    },
                    label = { Text("Saved So Far (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_saved_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 100) noteText = it },
                    label = { Text("Goal Label (optional)") },
                    placeholder = { Text("e.g., Emergency fund, Vacation") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetCents = FormatUtils.parseAmountToCents(targetText)
                    val trimmedSaved = FormatUtils.stripCurrencySymbols(savedText)
                    val savedCents = if (trimmedSaved.isEmpty() || trimmedSaved == "0" || trimmedSaved == "0.0" || trimmedSaved == "0.00") {
                        0L
                    } else {
                        FormatUtils.parseAmountToCents(trimmedSaved)
                    }
                    when {
                        targetCents == null -> validationError = "Enter a valid positive savings target."
                        savedCents == null -> validationError = "Enter a valid saved amount (0 or more)."
                        else -> onSave(
                            targetCents,
                            savedCents,
                            noteText.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                modifier = Modifier.testTag("save_savings_goal_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null && currentGoal != null) {
                    TextButton(onClick = onDelete) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsDepositDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onAddDeposit: (depositCents: Long) -> Unit
) {
    val remaining = goal.remainingToGoalCents
    val defaultPreset = FormatUtils.activeCurrency.depositPresets.firstOrNull() ?: "100"
    var amountText by remember(goal) {
        mutableStateOf(
            if (remaining in 1L..50000L) FormatUtils.centsToInputString(remaining) else defaultPreset
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Add to Savings",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (remaining > 0L) {
                        "${FormatUtils.formatCents(remaining)} left to reach ${FormatUtils.formatCents(goal.targetCents)}"
                    } else {
                        "Goal reached! Saved ${FormatUtils.formatCents(goal.savedCents)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            val currency = FormatUtils.activeCurrency
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text("Amount to Add (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_deposit_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currency.depositPresets.forEach { preset ->
                        FilterChip(
                            selected = amountText == preset,
                            onClick = {
                                amountText = preset
                                validationError = null
                            },
                            label = { Text("+${currency.symbol}$preset") }
                        )
                    }
                    if (remaining > 0L) {
                        val remStr = FormatUtils.centsToInputString(remaining)
                        FilterChip(
                            selected = amountText == remStr,
                            onClick = {
                                amountText = remStr
                                validationError = null
                            },
                            label = { Text("Finish (${FormatUtils.formatCents(remaining)})") }
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = FormatUtils.parseDollarsToCents(amountText)
                    if (cents == null) {
                        validationError = "Enter a valid positive amount."
                    } else {
                        onAddDeposit(cents)
                    }
                },
                modifier = Modifier.testTag("confirm_savings_deposit_button")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

