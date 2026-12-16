package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.firebase.LedgerRepository
import com.example.data.model.CATEGORY_OVERALL
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.LedgerAccount
import com.example.data.model.LoanRecord
import com.example.data.model.RecurringTransaction
import com.example.data.model.TransactionType
import com.example.data.model.resolveCategoryLabel
import com.example.data.preferences.CurrencyPreferencesRepository
import com.example.ui.components.AccountEditorDialog
import com.example.ui.components.BudgetEditorDialog
import com.example.ui.components.CategoryManagerDialog
import com.example.ui.components.CustomCategoryEditorDialog
import com.example.ui.components.ExpenseEditorSheet
import com.example.ui.components.ExportTransactionsDialog
import com.example.ui.components.LoanEditorSheet
import com.example.ui.components.LoanPaymentDialog
import com.example.ui.components.PinLockOverlay
import com.example.ui.components.RecurringEditorSheet
import com.example.ui.components.SavingsDepositDialog
import com.example.ui.components.SavingsGoalEditorDialog
import com.example.ui.components.SetPinDialog
import com.example.ui.components.rememberTransactionExportActions
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.LoansScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.util.FormatUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_EXPENSES = "expenses"
const val ROUTE_ACCOUNTS = "accounts"
const val ROUTE_BUDGETS = "budgets"
const val ROUTE_LOANS = "loans"
const val ROUTE_SETTINGS = "settings"

private data class LedgerNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    LedgerNavItem(
        route = ROUTE_OVERVIEW,
        label = "Overview",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_overview"
    ),
    LedgerNavItem(
        route = ROUTE_EXPENSES,
        label = "Activity",
        selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_expenses"
    ),
    LedgerNavItem(
        route = ROUTE_ACCOUNTS,
        label = "Accounts",
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_accounts"
    ),
    LedgerNavItem(
        route = ROUTE_BUDGETS,
        label = "Budgets",
        selectedIcon = Icons.Rounded.PieChart,
        unselectedIcon = Icons.Outlined.PieChartOutline,
        testTag = "nav_budgets"
    ),
    LedgerNavItem(
        route = ROUTE_LOANS,
        label = "Loans",
        selectedIcon = Icons.Rounded.SwapHoriz,
        unselectedIcon = Icons.Outlined.SwapHoriz,
        testTag = "nav_loans"
    )
)

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedLedgerApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedLedgerApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?
) {
    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LedgerViewModel(
                    repository = LedgerRepository(db),
                    currencyPreferences = CurrencyPreferencesRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedCategoryKeyFilter by viewModel.selectedCategoryKeyFilter.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedAccountFilter by viewModel.selectedAccountFilter.collectAsStateWithLifecycle()
    val sortByHighest by viewModel.sortByHighest.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCurrency by viewModel.selectedCurrency.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val pinEnabled by viewModel.pinEnabled.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    val isSettingsRoute = currentRoute == ROUTE_SETTINGS

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val exportActions = rememberTransactionExportActions(
        onFeedback = { message -> viewModel.showFeedback(message) }
    )

    var showAccountMenu by remember { mutableStateOf(false) }
    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var initialTxnTypeForSheet by remember { mutableStateOf(TransactionType.EXPENSE) }
    var initialAccountIdForSheet by remember { mutableStateOf<String?>(null) }

    var editingBudgetTarget by remember { mutableStateOf<Pair<String, Long?>?>(null) }

    var showSavingsGoalEditor by remember { mutableStateOf(false) }
    var showSavingsDepositDialog by remember { mutableStateOf(false) }
    var showExpensesExportDialog by remember { mutableStateOf(false) }

    var showAccountDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<LedgerAccount?>(null) }

    var showRecurringSheet by remember { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<RecurringTransaction?>(null) }

    var showLoanSheet by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var payingLoan by remember { mutableStateOf<LoanRecord?>(null) }

    var showCategoryManager by remember { mutableStateOf(false) }
    var showCustomCategoryEditor by remember { mutableStateOf(false) }
    var editingCustomCategory by remember { mutableStateOf<CustomCategory?>(null) }
    var initialCustomCategoryType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showSetPinDialog by remember { mutableStateOf(false) }
    var isAppLocked by remember(currentUserId) { mutableStateOf(false) }
    var suppressNextPinLock by remember(currentUserId) { mutableStateOf(false) }
    var previousPinEnabled by remember(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(pinEnabled) {
        if (!pinEnabled) {
            isAppLocked = false
        } else if (!previousPinEnabled) {
            if (suppressNextPinLock) {
                suppressNextPinLock = false
            } else {
                isAppLocked = true
            }
        }
        previousPinEnabled = pinEnabled
    }

    DisposableEffect(lifecycleOwner, pinEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && pinEnabled) {
                isAppLocked = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(selectedCurrency) {
        FormatUtils.setCurrency(selectedCurrency)
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun openSettings() {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openTransactionSheet(
        expense: Expense? = null,
        defaultType: TransactionType = TransactionType.EXPENSE,
        defaultAccountId: String? = null
    ) {
        editingExpense = expense
        initialTxnTypeForSheet = defaultType
        initialAccountIdForSheet = defaultAccountId
        showExpenseSheet = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isSettingsRoute) "Settings" else stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    navigationIcon = {
                        if (isSettingsRoute) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    actions = {
                        if (!isSettingsRoute) {
                            IconButton(
                                onClick = { openSettings() },
                                modifier = Modifier.testTag("settings_nav_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings and export"
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showAccountMenu = true },
                                    modifier = Modifier.testTag("account_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountCircle,
                                        contentDescription = "Account menu"
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false }
                                ) {
                                    if (!userDisplayName.isNullOrBlank() || !userEmail.isNullOrBlank()) {
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    if (!userDisplayName.isNullOrBlank()) {
                                                        Text(
                                                            text = userDisplayName,
                                                            style = MaterialTheme.typography.titleSmall
                                                        )
                                                    }
                                                    if (!userEmail.isNullOrBlank()) {
                                                        Text(
                                                            text = userEmail,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {},
                                            enabled = false
                                        )
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Currency (${selectedCurrency.code}) & Backup") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Settings,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            openSettings()
                                        },
                                        modifier = Modifier.testTag("menu_settings_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sign out") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            signOut(credentialManager, scope)
                                        },
                                        modifier = Modifier.testTag("sign_out_menu_item")
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail && !isSettingsRoute) {
                    NavigationBar {
                        navItems.forEach { item ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == item.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isSettingsRoute) {
                    FloatingActionButton(
                        onClick = {
                            when (currentRoute) {
                                ROUTE_LOANS -> {
                                    editingLoan = null
                                    showLoanSheet = true
                                }
                                ROUTE_BUDGETS -> {
                                    val data = (uiState as? UiState.Success)?.data
                                    val existingOverall = data?.monthBudgets?.get(CATEGORY_OVERALL)?.limitCents
                                    editingBudgetTarget = CATEGORY_OVERALL to existingOverall
                                }
                                ROUTE_ACCOUNTS -> {
                                    editingAccount = null
                                    showAccountDialog = true
                                }
                                else -> openTransactionSheet()
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_entry")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = when (currentRoute) {
                                ROUTE_LOANS -> "Add lent or borrowed record"
                                ROUTE_BUDGETS -> "Set monthly budget"
                                ROUTE_ACCOUNTS -> "Add account"
                                else -> "Add transaction"
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isSettingsRoute) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { item ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == item.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                                }
                            }
                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Could not load your ledger",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_OVERVIEW,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(ROUTE_OVERVIEW) {
                                        OverviewScreen(
                                            data = data,
                                            onPreviousMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onAddExpense = { openTransactionSheet() },
                                            onEditExpense = { expense -> openTransactionSheet(expense = expense) },
                                            onDuplicateExpense = { expense -> viewModel.duplicateTransaction(expense) },
                                            onDeleteExpense = { id -> viewModel.deleteExpense(id) },
                                            onOpenBudgets = { navigateToTab(ROUTE_BUDGETS) },
                                            onOpenExpenses = { navigateToTab(ROUTE_EXPENSES) },
                                            onOpenLoans = { navigateToTab(ROUTE_LOANS) },
                                            onOpenAccounts = { navigateToTab(ROUTE_ACCOUNTS) },
                                            onEditSavingsGoal = { showSavingsGoalEditor = true },
                                            onAddSavingsDeposit = { showSavingsDepositDialog = true },
                                            onPostRecurring = { rule -> viewModel.postRecurringNow(rule) },
                                            onSkipRecurring = { rule -> viewModel.skipRecurringOccurrence(rule) }
                                        )
                                    }
                                    composable(ROUTE_EXPENSES) {
                                        ExpensesScreen(
                                            data = data,
                                            selectedType = selectedTypeFilter,
                                            onSelectType = { viewModel.selectTypeFilter(it) },
                                            selectedCategoryKey = selectedCategoryKeyFilter,
                                            onSelectCategoryKey = { viewModel.selectCategoryKeyFilter(it) },
                                            selectedAccountId = selectedAccountFilter,
                                            onSelectAccount = { viewModel.selectAccountFilter(it) },
                                            sortByHighest = sortByHighest,
                                            onToggleSortByHighest = { viewModel.toggleSortByHighest(it) },
                                            searchQuery = searchQuery,
                                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                            onPreviousMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onAddExpense = { openTransactionSheet() },
                                            onEditExpense = { expense -> openTransactionSheet(expense = expense) },
                                            onDuplicateExpense = { expense -> viewModel.duplicateTransaction(expense) },
                                            onDeleteExpense = { id -> viewModel.deleteExpense(id) },
                                            onExportClick = { showExpensesExportDialog = true }
                                        )
                                    }
                                    composable(ROUTE_ACCOUNTS) {
                                        AccountsScreen(
                                            data = data,
                                            onAddAccount = {
                                                editingAccount = null
                                                showAccountDialog = true
                                            },
                                            onQuickCreateAccount = { name, type, colorIdx ->
                                                viewModel.addAccount(name, type, 0L, colorIdx)
                                            },
                                            onEditAccount = { account ->
                                                editingAccount = account
                                                showAccountDialog = true
                                            },
                                            onDeleteAccount = { id -> viewModel.deleteAccount(id) },
                                            onTransferFromAccount = { account ->
                                                openTransactionSheet(
                                                    defaultType = TransactionType.TRANSFER,
                                                    defaultAccountId = account.id
                                                )
                                            },
                                            onAddRecurring = {
                                                editingRecurring = null
                                                showRecurringSheet = true
                                            },
                                            onEditRecurring = { rule ->
                                                editingRecurring = rule
                                                showRecurringSheet = true
                                            },
                                            onPostRecurring = { rule -> viewModel.postRecurringNow(rule) },
                                            onSkipRecurring = { rule -> viewModel.skipRecurringOccurrence(rule) },
                                            onToggleRecurringActive = { id, active ->
                                                viewModel.toggleRecurringActive(id, active)
                                            },
                                            onDeleteRecurring = { id -> viewModel.deleteRecurring(id) }
                                        )
                                    }
                                    composable(ROUTE_BUDGETS) {
                                        BudgetsScreen(
                                            data = data,
                                            onPreviousMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onEditBudget = { categoryKey, currentLimit ->
                                                editingBudgetTarget = categoryKey to currentLimit
                                            },
                                            onEditSavingsGoal = { showSavingsGoalEditor = true },
                                            onAddSavingsDeposit = { showSavingsDepositDialog = true },
                                            onManageCustomCategories = { showCategoryManager = true }
                                        )
                                    }
                                    composable(ROUTE_LOANS) {
                                        LoansScreen(
                                            data = data,
                                            onAddLoan = {
                                                editingLoan = null
                                                showLoanSheet = true
                                            },
                                            onEditLoan = { loan ->
                                                editingLoan = loan
                                                showLoanSheet = true
                                            },
                                            onRecordPayment = { loan ->
                                                payingLoan = loan
                                            },
                                            onMarkSettled = { loan ->
                                                viewModel.markLoanSettled(loan)
                                            },
                                            onDeleteLoan = { id ->
                                                viewModel.deleteLoan(id)
                                            }
                                        )
                                    }
                                    composable(ROUTE_SETTINGS) {
                                        SettingsScreen(
                                            data = data,
                                            selectedCurrency = selectedCurrency,
                                            themeMode = themeMode,
                                            pinEnabled = pinEnabled,
                                            userDisplayName = userDisplayName,
                                            userEmail = userEmail,
                                            onSelectCurrency = { viewModel.setCurrency(it) },
                                            onSelectThemeMode = { viewModel.setThemeMode(it) },
                                            onConfigurePin = { showSetPinDialog = true },
                                            onDisablePin = { viewModel.clearPin() },
                                            onOpenCategoryManager = { showCategoryManager = true },
                                            onExportFeedback = { viewModel.showFeedback(it) },
                                            onRestoreJson = { jsonText -> viewModel.restoreFromBackupJson(jsonText) },
                                            onSignOut = { signOut(credentialManager, scope) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val successSnapshot = (uiState as? UiState.Success)?.data
    val currentAccounts = successSnapshot?.accountBalances?.map { it.account }.orEmpty()
    val currentCustomCategories = successSnapshot?.customCategories.orEmpty()
    val currentCustomCategoriesById = successSnapshot?.customCategoriesById.orEmpty()

    if (showExpenseSheet) {
        val current = editingExpense
        ExpenseEditorSheet(
            initialExpense = current,
            accounts = currentAccounts,
            customCategories = currentCustomCategories,
            initialEntryType = initialTxnTypeForSheet,
            initialAccountId = initialAccountIdForSheet,
            onCreateCustomCategory = { type ->
                editingCustomCategory = null
                initialCustomCategoryType = type
                showCustomCategoryEditor = true
            },
            onDismiss = {
                showExpenseSheet = false
                editingExpense = null
            },
            onSave = { title, amountCents, entryType, categoryKey, spentAtMillis, accountId, toAccountId, note ->
                if (current == null) {
                    viewModel.addTransaction(
                        title = title,
                        amountCents = amountCents,
                        entryType = entryType,
                        categoryKey = categoryKey,
                        spentAtMillis = spentAtMillis,
                        accountId = accountId,
                        toAccountId = toAccountId,
                        note = note
                    )
                } else {
                    viewModel.updateTransaction(
                        expenseId = current.id,
                        title = title,
                        amountCents = amountCents,
                        entryType = entryType,
                        categoryKey = categoryKey,
                        spentAtMillis = spentAtMillis,
                        accountId = accountId,
                        toAccountId = toAccountId,
                        note = note
                    )
                }
                showExpenseSheet = false
                editingExpense = null
            }
        )
    }

    if (showAccountDialog) {
        val current = editingAccount
        AccountEditorDialog(
            initialAccount = current,
            onDismiss = {
                showAccountDialog = false
                editingAccount = null
            },
            onSave = { name, type, initialBalanceCents, colorIndex ->
                if (current == null) {
                    viewModel.addAccount(name, type, initialBalanceCents, colorIndex)
                } else {
                    viewModel.updateAccount(current.id, name, type, initialBalanceCents, colorIndex)
                }
                showAccountDialog = false
                editingAccount = null
            },
            onDelete = if (current != null) {
                {
                    viewModel.deleteAccount(current.id)
                    showAccountDialog = false
                    editingAccount = null
                }
            } else {
                null
            }
        )
    }

    if (showRecurringSheet) {
        val current = editingRecurring
        RecurringEditorSheet(
            initialRecurring = current,
            accounts = currentAccounts,
            customCategories = currentCustomCategories,
            onDismiss = {
                showRecurringSheet = false
                editingRecurring = null
            },
            onSave = { title, amountCents, entryType, categoryKey, frequency, nextDueMillis, accountId, toAccountId, note, active ->
                if (current == null) {
                    viewModel.addRecurring(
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
                } else {
                    viewModel.updateRecurring(
                        recurringId = current.id,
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
                showRecurringSheet = false
                editingRecurring = null
            }
        )
    }

    val budgetTarget = editingBudgetTarget
    if (budgetTarget != null) {
        val (categoryKey, currentLimit) = budgetTarget
        val activeMonth = successSnapshot?.selectedMonthKey
            ?: viewModel.selectedMonthKey.collectAsStateWithLifecycle().value
        val existingBudgetId = successSnapshot?.monthBudgets?.get(categoryKey)?.id
        BudgetEditorDialog(
            monthKey = activeMonth,
            categoryKey = categoryKey,
            currentLimitCents = currentLimit,
            customCategoriesById = currentCustomCategoriesById,
            onDismiss = { editingBudgetTarget = null },
            onSave = { limitCents ->
                viewModel.upsertBudget(activeMonth, categoryKey, limitCents)
                editingBudgetTarget = null
            },
            onDelete = if (existingBudgetId != null) {
                {
                    viewModel.deleteBudget(existingBudgetId)
                    editingBudgetTarget = null
                }
            } else {
                null
            }
        )
    }

    if (showLoanSheet) {
        val current = editingLoan
        LoanEditorSheet(
            initialLoan = current,
            onDismiss = {
                showLoanSheet = false
                editingLoan = null
            },
            onSave = { personName, direction, principalCents, dueDateMillis, note ->
                if (current == null) {
                    viewModel.addLoan(personName, direction, principalCents, dueDateMillis, note)
                } else {
                    viewModel.updateLoanDetails(
                        loan = current,
                        personName = personName,
                        direction = direction,
                        principalCents = principalCents,
                        dueDateMillis = dueDateMillis,
                        note = note
                    )
                }
                showLoanSheet = false
                editingLoan = null
            }
        )
    }

    val targetLoan = payingLoan
    if (targetLoan != null) {
        LoanPaymentDialog(
            loan = targetLoan,
            onDismiss = { payingLoan = null },
            onRecordPayment = { paymentCents ->
                viewModel.recordLoanPayment(targetLoan, paymentCents)
                payingLoan = null
            }
        )
    }

    if (showSavingsGoalEditor) {
        val successData = (uiState as? UiState.Success)?.data
        val activeMonth = successData?.selectedMonthKey
            ?: viewModel.selectedMonthKey.collectAsStateWithLifecycle().value
        val currentGoal = successData?.currentSavingsGoal
        SavingsGoalEditorDialog(
            monthKey = activeMonth,
            currentGoal = currentGoal,
            onDismiss = { showSavingsGoalEditor = false },
            onSave = { targetCents, savedCents, note ->
                viewModel.upsertSavingsGoal(activeMonth, targetCents, savedCents, note)
                showSavingsGoalEditor = false
            },
            onDelete = if (currentGoal != null) {
                {
                    viewModel.deleteSavingsGoal(currentGoal.id.ifBlank { activeMonth })
                    showSavingsGoalEditor = false
                }
            } else {
                null
            }
        )
    }

    if (showSavingsDepositDialog) {
        val currentGoal = (uiState as? UiState.Success)?.data?.currentSavingsGoal
        if (currentGoal != null) {
            SavingsDepositDialog(
                goal = currentGoal,
                onDismiss = { showSavingsDepositDialog = false },
                onAddDeposit = { depositCents ->
                    viewModel.addSavingsDeposit(currentGoal, depositCents)
                    showSavingsDepositDialog = false
                }
            )
        } else {
            showSavingsDepositDialog = false
        }
    }

    if (showExpensesExportDialog) {
        val successData = successSnapshot
        if (successData != null) {
            val trimmedQ = searchQuery.trim()
            val viewExpenses = successData.monthTransactions.filter { txn ->
                val matchesType = selectedTypeFilter == null || txn.entryTypeEnum() == selectedTypeFilter
                val matchesCat = when {
                    selectedCategoryKeyFilter == null -> true
                    selectedTypeFilter == TransactionType.TRANSFER -> true
                    selectedTypeFilter != null -> txn.entryTypeEnum() == selectedTypeFilter && txn.category == selectedCategoryKeyFilter
                    else -> txn.entryTypeEnum() != TransactionType.TRANSFER && txn.category == selectedCategoryKeyFilter
                }
                val matchesAccount = if (selectedAccountFilter == null) {
                    true
                } else {
                    txn.accountId == selectedAccountFilter || txn.toAccountId == selectedAccountFilter
                }
                val matchesQ = if (trimmedQ.isEmpty()) {
                    true
                } else {
                    val srcName = txn.accountId?.let { successData.accountsById[it]?.name }.orEmpty()
                    val dstName = txn.toAccountId?.let { successData.accountsById[it]?.name }.orEmpty()
                    txn.title.contains(trimmedQ, ignoreCase = true) ||
                        txn.note.orEmpty().contains(trimmedQ, ignoreCase = true) ||
                        txn.displayCategoryLabel(successData.customCategoriesById).contains(trimmedQ, ignoreCase = true) ||
                        srcName.contains(trimmedQ, ignoreCase = true) ||
                        dstName.contains(trimmedQ, ignoreCase = true)
                }
                matchesType && matchesCat && matchesAccount && matchesQ
            }.let { list ->
                if (sortByHighest) list.sortedByDescending { it.amountCents } else list
            }
            val monthText = FormatUtils.formatMonthDisplay(successData.selectedMonthKey, short = false)
            val catLabel = selectedCategoryKeyFilter?.let {
                resolveCategoryLabel(
                    categoryKey = it,
                    entryType = selectedTypeFilter ?: TransactionType.EXPENSE,
                    customCategoriesById = successData.customCategoriesById
                )
            }
            val accLabel = selectedAccountFilter?.let { successData.accountsById[it]?.name }
            val typeFilter = selectedTypeFilter
            val viewLabel = listOfNotNull(
                typeFilter?.label,
                catLabel,
                accLabel,
                monthText
            ).joinToString(" • ")
            val viewScopeTag = listOfNotNull(
                successData.selectedMonthKey,
                typeFilter?.name?.lowercase(),
                selectedCategoryKeyFilter?.lowercase()
            ).joinToString("_")
            val accountLabel = userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail

            ExportTransactionsDialog(
                viewExpenses = viewExpenses,
                viewLabel = viewLabel,
                viewScopeTag = viewScopeTag,
                allExpenses = successData.allExpenses,
                currency = selectedCurrency,
                isExporting = exportActions.isExporting,
                onSave = { format, list, label, tag ->
                    exportActions.saveToDevice(
                        format,
                        list,
                        successData.accountsById,
                        successData.customCategoriesById,
                        label,
                        tag,
                        selectedCurrency,
                        accountLabel
                    )
                },
                onShare = { format, list, label, tag ->
                    exportActions.shareReport(
                        format,
                        list,
                        successData.accountsById,
                        successData.customCategoriesById,
                        label,
                        tag,
                        selectedCurrency,
                        accountLabel
                    )
                },
                onDismiss = { showExpensesExportDialog = false }
            )
        } else {
            showExpensesExportDialog = false
        }
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            customCategories = currentCustomCategories,
            onAddCategory = { type ->
                editingCustomCategory = null
                initialCustomCategoryType = type
                showCustomCategoryEditor = true
            },
            onEditCategory = { cat ->
                editingCustomCategory = cat
                initialCustomCategoryType = cat.entryTypeEnum()
                showCustomCategoryEditor = true
            },
            onDeleteCategory = { cat ->
                viewModel.deleteCustomCategory(cat.id)
            },
            onDismiss = { showCategoryManager = false }
        )
    }

    if (showCustomCategoryEditor) {
        val currentCat = editingCustomCategory
        CustomCategoryEditorDialog(
            initialCategory = currentCat,
            initialEntryType = initialCustomCategoryType,
            onSave = { name, entryType, icon, colorIndex ->
                if (currentCat == null) {
                    viewModel.addCustomCategory(name, entryType, icon, colorIndex)
                } else {
                    viewModel.updateCustomCategory(currentCat.id, name, icon, colorIndex)
                }
                showCustomCategoryEditor = false
                editingCustomCategory = null
            },
            onDelete = if (currentCat != null) {
                {
                    viewModel.deleteCustomCategory(currentCat.id)
                    showCustomCategoryEditor = false
                    editingCustomCategory = null
                }
            } else {
                null
            },
            onDismiss = {
                showCustomCategoryEditor = false
                editingCustomCategory = null
            }
        )
    }

    if (showSetPinDialog) {
        SetPinDialog(
            isUpdating = pinEnabled,
            onSavePin = { newPin ->
                suppressNextPinLock = true
                viewModel.setPin(newPin)
                showSetPinDialog = false
            },
            onDismiss = { showSetPinDialog = false }
        )
    }

    if (isAppLocked && pinEnabled) {
        PinLockOverlay(
            onVerifyPin = { pin -> viewModel.verifyPin(pin) },
            onUnlocked = { isAppLocked = false }
        )
    }
}
