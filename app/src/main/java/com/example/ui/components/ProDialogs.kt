package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.data.model.CATEGORY_TRANSFER
import com.example.data.model.CustomCategory
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.LedgerAccount
import com.example.data.model.RecurringFrequency
import com.example.data.model.RecurringTransaction
import com.example.data.model.TransactionType
import com.example.ui.theme.CategoryColors
import com.example.ui.util.CalculatorEngine
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountEditorDialog(
    initialAccount: LedgerAccount?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, initialBalanceCents: Long, colorIndex: Int) -> Unit,
    onDelete: (() -> Unit)?
) {
    val currency = FormatUtils.activeCurrency
    var name by remember(initialAccount) { mutableStateOf(initialAccount?.name.orEmpty()) }
    var selectedType by remember(initialAccount) {
        mutableStateOf(initialAccount?.accountTypeEnum() ?: AccountType.BANK)
    }
    var balanceText by remember(initialAccount) {
        mutableStateOf(
            initialAccount?.let {
                val cents = it.initialBalanceCents
                when {
                    cents == 0L -> "0"
                    cents < 0L -> "-${FormatUtils.centsToInputString(-cents)}"
                    else -> FormatUtils.centsToInputString(cents)
                }
            } ?: "0"
        )
    }
    var colorIndex by remember(initialAccount) {
        mutableIntStateOf(initialAccount?.colorIndex ?: 0)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialAccount == null) "Add Account / Wallet" else "Edit Account",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 50) name = it
                        validationError = null
                    },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g., Main Bank, Cash, UPI Wallet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_name_input")
                )

                Text(
                    text = "Account Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = type.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = {
                        balanceText = it
                        validationError = null
                    },
                    label = { Text("Opening Balance (${currency.symbol})") },
                    prefix = { Text("${currency.symbol} ") },
                    placeholder = { Text("0") },
                    supportingText = { Text("Use negative for credit card starting debt") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_balance_input")
                )

                Text(
                    text = "Badge Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CategoryColors.forEachIndexed { idx, color ->
                        val selected = colorIndex == idx
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorIndex = idx }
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
                    val trimmedName = name.trim()
                    val cleaned = FormatUtils.stripCurrencySymbols(balanceText)
                    val isNegative = cleaned.startsWith("-")
                    val absPart = cleaned.removePrefix("-")
                    val parsedCents: Long? = when {
                        absPart.isEmpty() || absPart == "0" || absPart == "0.0" || absPart == "0.00" -> 0L
                        else -> FormatUtils.parseAmountToCents(absPart)?.let { if (isNegative) -it else it }
                    }
                    when {
                        trimmedName.isEmpty() -> validationError = "Enter an account name."
                        parsedCents == null -> validationError = "Enter a valid opening balance."
                        else -> onSave(trimmedName, selectedType, parsedCents, colorIndex)
                    }
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null && initialAccount != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringEditorSheet(
    initialRecurring: RecurringTransaction?,
    accounts: List<LedgerAccount>,
    customCategories: List<CustomCategory> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        frequency: RecurringFrequency,
        nextDueMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?,
        active: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = FormatUtils.activeCurrency

    var entryType by remember(initialRecurring) {
        mutableStateOf(initialRecurring?.entryTypeEnum() ?: TransactionType.EXPENSE)
    }
    var title by remember(initialRecurring) { mutableStateOf(initialRecurring?.title.orEmpty()) }
    var amountText by remember(initialRecurring) {
        mutableStateOf(
            initialRecurring?.let { FormatUtils.centsToInputString(it.amountCents) }.orEmpty()
        )
    }
    var selectedExpenseKey by remember(initialRecurring) {
        mutableStateOf(
            if (initialRecurring?.entryTypeEnum() == TransactionType.EXPENSE) {
                initialRecurring.category
            } else {
                ExpenseCategory.HOUSING.name
            }
        )
    }
    var selectedIncomeKey by remember(initialRecurring) {
        mutableStateOf(
            if (initialRecurring?.entryTypeEnum() == TransactionType.INCOME) {
                initialRecurring.category
            } else {
                IncomeCategory.SALARY.name
            }
        )
    }
    var frequency by remember(initialRecurring) {
        mutableStateOf(initialRecurring?.frequencyEnum() ?: RecurringFrequency.MONTHLY)
    }
    var nextDueMillis by remember(initialRecurring) {
        mutableLongStateOf(initialRecurring?.nextDueMillis ?: System.currentTimeMillis())
    }
    var selectedAccountId by remember(initialRecurring) {
        mutableStateOf(initialRecurring?.accountId)
    }
    var selectedToAccountId by remember(initialRecurring) {
        mutableStateOf(initialRecurring?.toAccountId)
    }
    var note by remember(initialRecurring) { mutableStateOf(initialRecurring?.note.orEmpty()) }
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
            Text(
                text = if (initialRecurring == null) "New Recurring Rule" else "Edit Recurring Rule",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = entryType == type,
                        onClick = { entryType = type },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = TransactionType.entries.size
                        )
                    ) {
                        Text(type.label)
                    }
                }
            }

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
                    IconButton(onClick = { showCalculator = !showCalculator }) {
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
                    .testTag("recurring_amount_input")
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
                            TransactionType.INCOME -> "e.g., Monthly Salary, Retainer"
                            TransactionType.TRANSFER -> "e.g., Monthly Savings Transfer"
                            TransactionType.EXPENSE -> "e.g., Rent, Internet, Streaming"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recurring_title_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Frequency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    RecurringFrequency.entries.forEachIndexed { idx, freq ->
                        SegmentedButton(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = RecurringFrequency.entries.size
                            )
                        ) {
                            Text(freq.shortLabel)
                        }
                    }
                }
            }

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
                            ExpenseCategory.entries.forEach { cat ->
                                val selected = selectedExpenseKey == cat.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedExpenseKey = cat.name },
                                    label = { Text(cat.shortLabel) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = cat.chartColor.copy(alpha = 0.18f),
                                        selectedLeadingIconColor = cat.chartColor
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
                                        selectedLeadingIconColor = custom.chartColor
                                    )
                                )
                            }
                        } else {
                            IncomeCategory.entries.forEach { cat ->
                                val selected = selectedIncomeKey == cat.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedIncomeKey = cat.name },
                                    label = { Text(cat.shortLabel) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = cat.chartColor.copy(alpha = 0.18f),
                                        selectedLeadingIconColor = cat.chartColor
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
                                        selectedLeadingIconColor = custom.chartColor
                                    )
                                )
                            }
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
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("None") }
                        )
                        accounts.forEach { acct ->
                            FilterChip(
                                selected = selectedAccountId == acct.id,
                                onClick = { selectedAccountId = acct.id },
                                label = { Text(acct.name) }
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
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            accounts.forEach { acct ->
                                FilterChip(
                                    selected = selectedToAccountId == acct.id,
                                    onClick = { selectedToAccountId = acct.id },
                                    label = { Text(acct.name) }
                                )
                            }
                        }
                    }
                }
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
                Text("Next Due: ${FormatUtils.formatDateShort(nextDueMillis)}")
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
                            selectedAccountId != null &&
                            selectedAccountId == selectedToAccountId ->
                            validationError = "Choose two different accounts for a transfer."
                        else -> onSave(
                            trimmedTitle,
                            cents,
                            entryType,
                            categoryKey,
                            frequency,
                            nextDueMillis,
                            selectedAccountId,
                            if (entryType == TransactionType.TRANSFER) selectedToAccountId else null,
                            note.trim().takeIf { it.isNotEmpty() },
                            initialRecurring?.active ?: true
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_recurring_button")
            ) {
                Text(if (initialRecurring == null) "Save Schedule" else "Update Schedule")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = nextDueMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { nextDueMillis = it }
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
