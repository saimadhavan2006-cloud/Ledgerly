package com.example.ui

import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LedgerRepository
import com.example.data.model.AccountType
import com.example.data.model.AppThemeMode
import com.example.data.model.Budget
import com.example.data.model.CATEGORY_OVERALL
import com.example.data.model.CustomCategory
import com.example.data.model.CustomCategoryIcon
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.LedgerAccount
import com.example.data.model.LoanDirection
import com.example.data.model.LoanRecord
import com.example.data.model.LoanStatus
import com.example.data.model.RecurringFrequency
import com.example.data.model.RecurringTransaction
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.preferences.CurrencyPreferencesRepository
import com.example.data.preferences.LedgerCurrency
import com.example.ui.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CategoryBreakdown(
    val key: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val color: Color,
    val isCustom: Boolean,
    val spentCents: Long,
    val budgetLimitCents: Long?,
    val shareFraction: Float
)

data class DailySpendPoint(
    val dayOfMonth: Int,
    val spentCents: Long
)

data class MonthlyTrendPoint(
    val monthKey: String,
    val shortLabel: String,
    val spentCents: Long,
    val budgetCents: Long
)

data class MonthlyCashFlowPoint(
    val monthKey: String,
    val shortLabel: String,
    val incomeCents: Long,
    val spentCents: Long
)

data class MonthlySavingsPoint(
    val monthKey: String,
    val shortLabel: String,
    val targetCents: Long,
    val savedCents: Long
)

data class AccountBalance(
    val account: LedgerAccount,
    val currentBalanceCents: Long,
    val monthInflowCents: Long,
    val monthOutflowCents: Long
)

data class LedgerDashboardData(
    val selectedMonthKey: String,
    val monthTransactions: List<Expense>,
    val monthExpenses: List<Expense>,
    val allExpenses: List<Expense>,
    val totalMonthSpentCents: Long,
    val totalMonthIncomeCents: Long,
    val overallBudgetCents: Long,
    val hasExplicitOverallBudget: Boolean,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val incomeBreakdowns: List<CategoryBreakdown>,
    val dailyPoints: List<DailySpendPoint>,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val yearlyCashFlow: List<MonthlyCashFlowPoint>,
    val monthBudgets: Map<String, Budget>,
    val allBudgets: List<Budget>,
    val currentSavingsGoal: SavingsGoal?,
    val allSavingsGoals: List<SavingsGoal>,
    val sixMonthSavingsTrend: List<MonthlySavingsPoint>,
    val loans: List<LoanRecord>,
    val totalLentOutstandingCents: Long,
    val totalBorrowedOutstandingCents: Long,
    val accountBalances: List<AccountBalance>,
    val accountsById: Map<String, LedgerAccount>,
    val totalAccountsBalanceCents: Long,
    val recurringRules: List<RecurringTransaction>,
    val dueRecurringRules: List<RecurringTransaction>,
    val customCategories: List<CustomCategory> = emptyList(),
    val customCategoriesById: Map<String, CustomCategory> = emptyMap(),
    val currency: LedgerCurrency = LedgerCurrency.USD,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val pinEnabled: Boolean = false
) {
    val netCashFlowCents: Long
        get() = totalMonthIncomeCents - totalMonthSpentCents

    val netLoanBalanceCents: Long
        get() = totalLentOutstandingCents - totalBorrowedOutstandingCents

    val remainingBudgetCents: Long
        get() = overallBudgetCents - totalMonthSpentCents

    val budgetProgress: Float
        get() = if (overallBudgetCents > 0L) {
            (totalMonthSpentCents.toFloat() / overallBudgetCents.toFloat()).coerceAtLeast(0f)
        } else {
            0f
        }
}

private data class RawLedgerPrimary(
    val expenses: List<Expense>,
    val budgets: List<Budget>,
    val loans: List<LoanRecord>,
    val savingsGoals: List<SavingsGoal>
)

private data class RawLedgerSecondary(
    val accounts: List<LedgerAccount>,
    val recurring: List<RecurringTransaction>,
    val categories: List<CustomCategory>
)

private data class AppPrefsSnapshot(
    val currency: LedgerCurrency,
    val themeMode: AppThemeMode,
    val pinEnabled: Boolean
)

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val currencyPreferences: CurrencyPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(FormatUtils.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _selectedCategoryKeyFilter = MutableStateFlow<String?>(null)
    val selectedCategoryKeyFilter: StateFlow<String?> = _selectedCategoryKeyFilter.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<TransactionType?>(null)
    val selectedTypeFilter: StateFlow<TransactionType?> = _selectedTypeFilter.asStateFlow()

    private val _selectedAccountFilter = MutableStateFlow<String?>(null)
    val selectedAccountFilter: StateFlow<String?> = _selectedAccountFilter.asStateFlow()

    private val _sortByHighest = MutableStateFlow(false)
    val sortByHighest: StateFlow<Boolean> = _sortByHighest.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    val selectedCurrency: StateFlow<LedgerCurrency> = currencyPreferences.currencyFlow
        .onEach { FormatUtils.setCurrency(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = FormatUtils.activeCurrency
        )

    val themeMode: StateFlow<AppThemeMode> = currencyPreferences.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppThemeMode.SYSTEM
        )

    val pinEnabled: StateFlow<Boolean> = currencyPreferences.pinEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    private val prefsFlow = combine(
        selectedCurrency,
        themeMode,
        pinEnabled
    ) { currency, mode, hasPin ->
        AppPrefsSnapshot(currency = currency, themeMode = mode, pinEnabled = hasPin)
    }

    private val rawPrimaryFlow = combine(
        repository.observeExpenses(currentUserId),
        repository.observeBudgets(currentUserId),
        repository.observeLoans(currentUserId),
        repository.observeSavingsGoals(currentUserId)
    ) { expenses, budgets, loans, savingsGoals ->
        RawLedgerPrimary(
            expenses = expenses,
            budgets = budgets,
            loans = loans,
            savingsGoals = savingsGoals
        )
    }

    private val rawSecondaryFlow = combine(
        repository.observeAccounts(currentUserId),
        repository.observeRecurring(currentUserId),
        repository.observeCategories(currentUserId)
    ) { accounts, recurring, categories ->
        RawLedgerSecondary(accounts = accounts, recurring = recurring, categories = categories)
    }

    val uiState: StateFlow<UiState<LedgerDashboardData>> = combine(
        rawPrimaryFlow,
        rawSecondaryFlow,
        _selectedMonthKey,
        prefsFlow
    ) { primary, secondary, monthKey, prefs ->
        FormatUtils.setCurrency(prefs.currency)
        val dashboard = buildDashboard(
            allTransactions = primary.expenses,
            allBudgets = primary.budgets,
            loans = primary.loans,
            savingsGoals = primary.savingsGoals,
            accounts = secondary.accounts,
            recurringRules = secondary.recurring,
            customCategories = secondary.categories,
            monthKey = monthKey,
            prefs = prefs
        )
        UiState.Success(dashboard) as UiState<LedgerDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing ledger data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load ledger data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setCurrency(currency: LedgerCurrency) {
        FormatUtils.setCurrency(currency)
        viewModelScope.launch {
            currencyPreferences.setCurrency(currency)
            _feedbackMessages.tryEmit("Currency set to ${currency.displayName} (${currency.symbol})")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            currencyPreferences.setThemeMode(mode)
            _feedbackMessages.tryEmit("Theme set to ${mode.label}")
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            currencyPreferences.setPin(pin)
            _feedbackMessages.tryEmit("4-digit app PIN enabled")
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        return currencyPreferences.verifyPin(pin)
    }

    fun clearPin() {
        viewModelScope.launch {
            currencyPreferences.clearPin()
            _feedbackMessages.tryEmit("App PIN lock removed")
        }
    }

    fun showFeedback(message: String) {
        _feedbackMessages.tryEmit(message)
    }

    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = FormatUtils.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    fun selectMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun selectCategoryKeyFilter(categoryKey: String?) {
        _selectedCategoryKeyFilter.value = categoryKey
    }

    fun selectTypeFilter(type: TransactionType?) {
        _selectedTypeFilter.value = type
        if (type == TransactionType.TRANSFER) {
            _selectedCategoryKeyFilter.value = null
        }
    }

    fun selectAccountFilter(accountId: String?) {
        _selectedAccountFilter.value = accountId
    }

    fun toggleSortByHighest(highest: Boolean) {
        _sortByHighest.value = highest
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- TRANSACTIONS ---

    fun addTransaction(
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        spentAtMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ) {
        val monthKey = FormatUtils.monthKeyFromMillis(spentAtMillis)
        val label = when (entryType) {
            TransactionType.EXPENSE -> "Expense added"
            TransactionType.INCOME -> "Income added"
            TransactionType.TRANSFER -> "Transfer recorded"
        }
        runMutation(label) {
            repository.addTransaction(
                userId = currentUserId,
                title = title,
                amountCents = amountCents,
                entryType = entryType,
                categoryKey = categoryKey,
                monthKey = monthKey,
                spentAtMillis = spentAtMillis,
                accountId = accountId,
                toAccountId = toAccountId,
                note = note
            )
        }
    }

    fun updateTransaction(
        expenseId: String,
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        spentAtMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ) {
        val monthKey = FormatUtils.monthKeyFromMillis(spentAtMillis)
        runMutation("Transaction updated") {
            repository.updateTransaction(
                userId = currentUserId,
                expenseId = expenseId,
                title = title,
                amountCents = amountCents,
                entryType = entryType,
                categoryKey = categoryKey,
                monthKey = monthKey,
                spentAtMillis = spentAtMillis,
                accountId = accountId,
                toAccountId = toAccountId,
                note = note
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        runMutation("Transaction deleted") {
            repository.deleteExpense(currentUserId, expenseId)
        }
    }

    fun duplicateTransaction(expense: Expense) {
        val now = System.currentTimeMillis()
        val monthKey = FormatUtils.monthKeyFromMillis(now)
        runMutation("Duplicated \"${expense.title}\"") {
            repository.addTransaction(
                userId = currentUserId,
                title = expense.title,
                amountCents = expense.amountCents,
                entryType = expense.entryTypeEnum(),
                categoryKey = expense.category,
                monthKey = monthKey,
                spentAtMillis = now,
                accountId = expense.accountId,
                toAccountId = expense.toAccountId,
                note = expense.note
            )
        }
    }

    // --- CUSTOM CATEGORIES ---

    fun addCustomCategory(
        name: String,
        entryType: TransactionType,
        icon: CustomCategoryIcon,
        colorIndex: Int
    ) {
        runMutation("Category \"$name\" created") {
            repository.addCustomCategory(
                userId = currentUserId,
                name = name,
                entryType = entryType,
                icon = icon,
                colorIndex = colorIndex
            )
        }
    }

    fun updateCustomCategory(
        categoryId: String,
        name: String,
        icon: CustomCategoryIcon,
        colorIndex: Int
    ) {
        runMutation("Category updated") {
            repository.updateCustomCategory(
                userId = currentUserId,
                categoryId = categoryId,
                name = name,
                icon = icon,
                colorIndex = colorIndex
            )
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        runMutation("Custom category deleted") {
            repository.deleteCustomCategory(currentUserId, categoryId)
        }
    }

    // --- BUDGETS ---

    fun upsertBudget(monthKey: String, categoryKey: String, limitCents: Long) {
        runMutation("Monthly budget saved") {
            repository.upsertBudget(
                userId = currentUserId,
                monthKey = monthKey,
                categoryKey = categoryKey,
                limitCents = limitCents
            )
        }
    }

    fun deleteBudget(budgetId: String) {
        runMutation("Budget removed") {
            repository.deleteBudget(currentUserId, budgetId)
        }
    }

    // --- LOANS ---

    fun addLoan(
        personName: String,
        direction: LoanDirection,
        principalCents: Long,
        dueDateMillis: Long?,
        note: String?
    ) {
        runMutation("Record added") {
            repository.addLoan(
                userId = currentUserId,
                personName = personName,
                direction = direction,
                principalCents = principalCents,
                dueDateMillis = dueDateMillis,
                note = note
            )
        }
    }

    fun updateLoanDetails(
        loan: LoanRecord,
        personName: String,
        direction: LoanDirection,
        principalCents: Long,
        dueDateMillis: Long?,
        note: String?
    ) {
        runMutation("Record updated") {
            repository.updateLoanDetails(
                userId = currentUserId,
                loan = loan,
                personName = personName,
                direction = direction,
                principalCents = principalCents,
                dueDateMillis = dueDateMillis,
                note = note
            )
        }
    }

    fun recordLoanPayment(loan: LoanRecord, paymentCents: Long) {
        runMutation("Payment recorded") {
            repository.recordLoanPayment(
                userId = currentUserId,
                loan = loan,
                paymentCents = paymentCents
            )
        }
    }

    fun markLoanSettled(loan: LoanRecord) {
        runMutation("Marked as settled") {
            repository.markLoanSettled(currentUserId, loan)
        }
    }

    fun deleteLoan(loanId: String) {
        runMutation("Record deleted") {
            repository.deleteLoan(currentUserId, loanId)
        }
    }

    // --- SAVINGS GOALS ---

    fun upsertSavingsGoal(
        monthKey: String,
        targetCents: Long,
        savedCents: Long,
        note: String?
    ) {
        runMutation("Savings goal saved") {
            repository.upsertSavingsGoal(
                userId = currentUserId,
                monthKey = monthKey,
                targetCents = targetCents,
                savedCents = savedCents,
                note = note
            )
        }
    }

    fun addSavingsDeposit(goal: SavingsGoal, depositCents: Long) {
        runMutation("Savings updated") {
            repository.addSavingsDeposit(
                userId = currentUserId,
                goal = goal,
                depositCents = depositCents
            )
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        runMutation("Savings goal removed") {
            repository.deleteSavingsGoal(currentUserId, goalId)
        }
    }

    // --- ACCOUNTS ---

    fun addAccount(
        name: String,
        accountType: AccountType,
        initialBalanceCents: Long,
        colorIndex: Int
    ) {
        runMutation("Account added") {
            repository.addAccount(
                userId = currentUserId,
                name = name,
                accountType = accountType,
                initialBalanceCents = initialBalanceCents,
                colorIndex = colorIndex
            )
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        accountType: AccountType,
        initialBalanceCents: Long,
        colorIndex: Int
    ) {
        runMutation("Account updated") {
            repository.updateAccount(
                userId = currentUserId,
                accountId = accountId,
                name = name,
                accountType = accountType,
                initialBalanceCents = initialBalanceCents,
                colorIndex = colorIndex
            )
        }
    }

    fun deleteAccount(accountId: String) {
        runMutation("Account deleted") {
            repository.deleteAccount(currentUserId, accountId)
        }
    }

    // --- RECURRING TRANSACTIONS ---

    fun addRecurring(
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        frequency: RecurringFrequency,
        nextDueMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ) {
        runMutation("Recurring rule saved") {
            repository.addRecurring(
                userId = currentUserId,
                title = title,
                amountCents = amountCents,
                entryType = entryType,
                categoryKey = categoryKey,
                frequency = frequency,
                nextDueMillis = nextDueMillis,
                accountId = accountId,
                toAccountId = toAccountId,
                note = note
            )
        }
    }

    fun updateRecurring(
        recurringId: String,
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
    ) {
        runMutation("Recurring rule updated") {
            repository.updateRecurring(
                userId = currentUserId,
                recurringId = recurringId,
                title = title,
                amountCents = amountCents,
                entryType = entryType,
                categoryKey = categoryKey,
                frequency = frequency,
                nextDueMillis = nextDueMillis,
                accountId = accountId,
                toAccountId = toAccountId,
                note = note,
                active = active
            )
        }
    }

    fun toggleRecurringActive(recurringId: String, active: Boolean) {
        runMutation(if (active) "Schedule resumed" else "Schedule paused") {
            repository.toggleRecurringActive(currentUserId, recurringId, active)
        }
    }

    fun postRecurringNow(recurring: RecurringTransaction) {
        val monthKey = FormatUtils.monthKeyFromMillis(recurring.nextDueMillis)
        runMutation("Posted \"${recurring.title}\"") {
            repository.postAndAdvanceRecurring(currentUserId, recurring, monthKey)
        }
    }

    fun skipRecurringOccurrence(recurring: RecurringTransaction) {
        runMutation("Skipped occurrence") {
            repository.skipRecurringOccurrence(currentUserId, recurring)
        }
    }

    fun deleteRecurring(recurringId: String) {
        runMutation("Recurring rule deleted") {
            repository.deleteRecurring(currentUserId, recurringId)
        }
    }

    // --- BACKUP RESTORE ---

    fun restoreFromBackupJson(jsonText: String) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = repository.restoreFromBackupJson(currentUserId, jsonText)
                result.onSuccess { count ->
                    _feedbackMessages.tryEmit(
                        if (count == 0) "Backup checked — all items already up to date"
                        else "Restored $count item${if (count == 1) "" else "s"} from backup"
                    )
                }.onFailure { error ->
                    _feedbackMessages.tryEmit(
                        error.localizedMessage ?: "Backup restore failed"
                    )
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    private fun runMutation(
        successMessage: String,
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = block()
                result.onSuccess {
                    _feedbackMessages.tryEmit(successMessage)
                }.onFailure { error ->
                    _feedbackMessages.tryEmit(
                        error.localizedMessage ?: "Action could not be completed"
                    )
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    private fun buildDashboard(
        allTransactions: List<Expense>,
        allBudgets: List<Budget>,
        loans: List<LoanRecord>,
        savingsGoals: List<SavingsGoal>,
        accounts: List<LedgerAccount>,
        recurringRules: List<RecurringTransaction>,
        customCategories: List<CustomCategory>,
        monthKey: String,
        prefs: AppPrefsSnapshot
    ): LedgerDashboardData {
        val customById = customCategories.associateBy { it.id }
        val customExpenseCats = customCategories.filter { it.entryTypeEnum() == TransactionType.EXPENSE }
        val customIncomeCats = customCategories.filter { it.entryTypeEnum() == TransactionType.INCOME }

        val monthTransactions = allTransactions.filter { it.monthKey == monthKey }
        val monthExpenses = monthTransactions.filter { it.entryTypeEnum() == TransactionType.EXPENSE }
        val monthIncome = monthTransactions.filter { it.entryTypeEnum() == TransactionType.INCOME }

        val totalSpent = monthExpenses.sumOf { it.amountCents }
        val totalIncome = monthIncome.sumOf { it.amountCents }

        val monthBudgets = allBudgets
            .filter { it.monthKey == monthKey }
            .associateBy { it.category }

        val allExpenseKeys = ExpenseCategory.entries.map { it.name } + customExpenseCats.map { it.id }
        val explicitOverall = monthBudgets[CATEGORY_OVERALL]?.limitCents
        val categoryBudgetSum = allExpenseKeys.sumOf { key ->
            monthBudgets[key]?.limitCents ?: 0L
        }
        val effectiveOverallBudget = explicitOverall ?: categoryBudgetSum

        // Map unknown/deleted custom category IDs to OTHER for safe aggregation
        val spentByCategoryKey = monthExpenses.groupBy { txn ->
            if (ExpenseCategory.entries.any { it.name == txn.category } || customById.containsKey(txn.category)) {
                txn.category
            } else {
                ExpenseCategory.OTHER.name
            }
        }.mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val builtInExpenseBreakdowns = ExpenseCategory.entries.map { cat ->
            val spent = spentByCategoryKey[cat.name] ?: 0L
            val limit = monthBudgets[cat.name]?.limitCents
            val share = if (totalSpent > 0L) spent.toFloat() / totalSpent.toFloat() else 0f
            CategoryBreakdown(
                key = cat.name,
                label = cat.label,
                shortLabel = cat.shortLabel,
                icon = cat.icon,
                color = cat.chartColor,
                isCustom = false,
                spentCents = spent,
                budgetLimitCents = limit,
                shareFraction = share
            )
        }
        val customExpenseBreakdowns = customExpenseCats.map { cat ->
            val spent = spentByCategoryKey[cat.id] ?: 0L
            val limit = monthBudgets[cat.id]?.limitCents
            val share = if (totalSpent > 0L) spent.toFloat() / totalSpent.toFloat() else 0f
            CategoryBreakdown(
                key = cat.id,
                label = cat.name,
                shortLabel = cat.name,
                icon = cat.iconEnum().icon,
                color = cat.chartColor,
                isCustom = true,
                spentCents = spent,
                budgetLimitCents = limit,
                shareFraction = share
            )
        }
        val breakdowns = (builtInExpenseBreakdowns + customExpenseBreakdowns)
            .sortedByDescending { it.spentCents }

        val incomeByCategoryKey = monthIncome.groupBy { txn ->
            if (IncomeCategory.entries.any { it.name == txn.category } || customById.containsKey(txn.category)) {
                txn.category
            } else {
                IncomeCategory.OTHER_INCOME.name
            }
        }.mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val builtInIncomeBreakdowns = IncomeCategory.entries.map { cat ->
            val earned = incomeByCategoryKey[cat.name] ?: 0L
            val share = if (totalIncome > 0L) earned.toFloat() / totalIncome.toFloat() else 0f
            CategoryBreakdown(
                key = cat.name,
                label = cat.label,
                shortLabel = cat.shortLabel,
                icon = cat.icon,
                color = cat.chartColor,
                isCustom = false,
                spentCents = earned,
                budgetLimitCents = null,
                shareFraction = share
            )
        }
        val customIncomeBreakdowns = customIncomeCats.map { cat ->
            val earned = incomeByCategoryKey[cat.id] ?: 0L
            val share = if (totalIncome > 0L) earned.toFloat() / totalIncome.toFloat() else 0f
            CategoryBreakdown(
                key = cat.id,
                label = cat.name,
                shortLabel = cat.name,
                icon = cat.iconEnum().icon,
                color = cat.chartColor,
                isCustom = true,
                spentCents = earned,
                budgetLimitCents = null,
                shareFraction = share
            )
        }
        val incomeBreakdowns = (builtInIncomeBreakdowns + customIncomeBreakdowns)
            .sortedByDescending { it.spentCents }

        val daysCount = FormatUtils.daysInMonth(monthKey)
        val spentByDay = monthExpenses
            .groupBy { FormatUtils.dayOfMonth(it.spentAtMillis) }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val dailyPoints = (1..daysCount).map { day ->
            DailySpendPoint(dayOfMonth = day, spentCents = spentByDay[day] ?: 0L)
        }

        val expensesOnlyByMonth = allTransactions
            .filter { it.entryTypeEnum() == TransactionType.EXPENSE }
            .groupBy { it.monthKey }
        val incomeOnlyByMonth = allTransactions
            .filter { it.entryTypeEnum() == TransactionType.INCOME }
            .groupBy { it.monthKey }
        val budgetsByMonth = allBudgets.groupBy { it.monthKey }
        val goalsByMonth = savingsGoals.associateBy { it.monthKey }

        val sixMonthTrend = (-5..0).map { offset ->
            val key = FormatUtils.shiftMonthKey(monthKey, offset)
            val mSpent = expensesOnlyByMonth[key]?.sumOf { it.amountCents } ?: 0L
            val mBudgets = budgetsByMonth[key].orEmpty().associateBy { it.category }
            val mCap = mBudgets[CATEGORY_OVERALL]?.limitCents
                ?: allExpenseKeys.sumOf { mBudgets[it]?.limitCents ?: 0L }
            MonthlyTrendPoint(
                monthKey = key,
                shortLabel = FormatUtils.formatShortMonthOnly(key),
                spentCents = mSpent,
                budgetCents = mCap
            )
        }

        val yearlyCashFlow = (-11..0).map { offset ->
            val key = FormatUtils.shiftMonthKey(monthKey, offset)
            val mIncome = incomeOnlyByMonth[key]?.sumOf { it.amountCents } ?: 0L
            val mSpent = expensesOnlyByMonth[key]?.sumOf { it.amountCents } ?: 0L
            MonthlyCashFlowPoint(
                monthKey = key,
                shortLabel = FormatUtils.formatShortMonthOnly(key),
                incomeCents = mIncome,
                spentCents = mSpent
            )
        }

        val sixMonthSavingsTrend = (-5..0).map { offset ->
            val key = FormatUtils.shiftMonthKey(monthKey, offset)
            val goal = goalsByMonth[key]
            MonthlySavingsPoint(
                monthKey = key,
                shortLabel = FormatUtils.formatShortMonthOnly(key),
                targetCents = goal?.targetCents ?: 0L,
                savedCents = goal?.savedCents ?: 0L
            )
        }

        val activeLoans = loans.filter { it.statusEnum() == LoanStatus.ACTIVE }
        val totalLent = activeLoans
            .filter { it.directionEnum() == LoanDirection.LENT }
            .sumOf { it.remainingCents }
        val totalBorrowed = activeLoans
            .filter { it.directionEnum() == LoanDirection.BORROWED }
            .sumOf { it.remainingCents }

        // Compute live account balances across all transactions
        val balanceDeltas = mutableMapOf<String, Long>()
        val monthInflowMap = mutableMapOf<String, Long>()
        val monthOutflowMap = mutableMapOf<String, Long>()

        allTransactions.forEach { txn ->
            val amt = txn.amountCents
            val src = txn.accountId
            val dst = txn.toAccountId
            val isThisMonth = txn.monthKey == monthKey

            when (txn.entryTypeEnum()) {
                TransactionType.EXPENSE -> {
                    if (!src.isNullOrBlank()) {
                        balanceDeltas[src] = (balanceDeltas[src] ?: 0L) - amt
                        if (isThisMonth) monthOutflowMap[src] = (monthOutflowMap[src] ?: 0L) + amt
                    }
                }
                TransactionType.INCOME -> {
                    if (!src.isNullOrBlank()) {
                        balanceDeltas[src] = (balanceDeltas[src] ?: 0L) + amt
                        if (isThisMonth) monthInflowMap[src] = (monthInflowMap[src] ?: 0L) + amt
                    }
                }
                TransactionType.TRANSFER -> {
                    if (!src.isNullOrBlank()) {
                        balanceDeltas[src] = (balanceDeltas[src] ?: 0L) - amt
                        if (isThisMonth) monthOutflowMap[src] = (monthOutflowMap[src] ?: 0L) + amt
                    }
                    if (!dst.isNullOrBlank()) {
                        balanceDeltas[dst] = (balanceDeltas[dst] ?: 0L) + amt
                        if (isThisMonth) monthInflowMap[dst] = (monthInflowMap[dst] ?: 0L) + amt
                    }
                }
            }
        }

        val accountBalances = accounts.map { acc ->
            AccountBalance(
                account = acc,
                currentBalanceCents = acc.initialBalanceCents + (balanceDeltas[acc.id] ?: 0L),
                monthInflowCents = monthInflowMap[acc.id] ?: 0L,
                monthOutflowCents = monthOutflowMap[acc.id] ?: 0L
            )
        }
        val accountsById = accounts.associateBy { it.id }
        val totalAccountsBalance = accountBalances.sumOf { it.currentBalanceCents }

        val now = System.currentTimeMillis()
        val dueRecurring = recurringRules.filter { it.active && it.nextDueMillis <= now }

        return LedgerDashboardData(
            selectedMonthKey = monthKey,
            monthTransactions = monthTransactions,
            monthExpenses = monthExpenses,
            allExpenses = allTransactions,
            totalMonthSpentCents = totalSpent,
            totalMonthIncomeCents = totalIncome,
            overallBudgetCents = effectiveOverallBudget,
            hasExplicitOverallBudget = explicitOverall != null,
            categoryBreakdowns = breakdowns,
            incomeBreakdowns = incomeBreakdowns,
            dailyPoints = dailyPoints,
            sixMonthTrend = sixMonthTrend,
            yearlyCashFlow = yearlyCashFlow,
            monthBudgets = monthBudgets,
            allBudgets = allBudgets,
            currentSavingsGoal = goalsByMonth[monthKey],
            allSavingsGoals = savingsGoals,
            sixMonthSavingsTrend = sixMonthSavingsTrend,
            loans = loans,
            totalLentOutstandingCents = totalLent,
            totalBorrowedOutstandingCents = totalBorrowed,
            accountBalances = accountBalances,
            accountsById = accountsById,
            totalAccountsBalanceCents = totalAccountsBalance,
            recurringRules = recurringRules,
            dueRecurringRules = dueRecurring,
            customCategories = customCategories,
            customCategoriesById = customById,
            currency = prefs.currency,
            themeMode = prefs.themeMode,
            pinEnabled = prefs.pinEnabled
        )
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
