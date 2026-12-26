package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.AccountType
import com.example.ui.navigation.KasiRoute
import com.example.ui.screens.AccountEditorScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CreditCardDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoanDetailScreen
import com.example.ui.screens.LoansHubScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.QuickTransactionSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.KasiTheme
import com.example.ui.viewmodel.AccountsViewModel
import com.example.ui.viewmodel.CategoriesViewModel
import com.example.ui.viewmodel.CreditCardsViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DebtsViewModel
import com.example.ui.viewmodel.LoansViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.TransactionEvent
import com.example.ui.viewmodel.TransactionsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
            KasiTheme(themeMode = prefs.themeMode) {
                KasiAppShell(mainViewModel = mainViewModel)
            }
        }
    }
}

private data class TopLevelTab(
    val label: String,
    val route: KasiRoute,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab("Home", KasiRoute.Dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    TopLevelTab("Ledger", KasiRoute.Transactions, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_transactions"),
    TopLevelTab("Accounts", KasiRoute.Accounts, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_accounts"),
    TopLevelTab("Loans", KasiRoute.LoansHub, Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "nav_loans"),
    TopLevelTab("More", KasiRoute.More, Icons.Rounded.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
)

@Composable
private fun KasiAppShell(mainViewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val dashboardViewModel: DashboardViewModel = hiltViewModel()
    val accountsViewModel: AccountsViewModel = hiltViewModel()
    val categoriesViewModel: CategoriesViewModel = hiltViewModel()
    val transactionsViewModel: TransactionsViewModel = hiltViewModel()
    val loansViewModel: LoansViewModel = hiltViewModel()
    val debtsViewModel: DebtsViewModel = hiltViewModel()
    val creditCardsViewModel: CreditCardsViewModel = hiltViewModel()

    val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val accountsState by accountsViewModel.uiState.collectAsStateWithLifecycle()
    val categoriesState by categoriesViewModel.uiState.collectAsStateWithLifecycle()
    val transactionsState by transactionsViewModel.uiState.collectAsStateWithLifecycle()
    val loansState by loansViewModel.uiState.collectAsStateWithLifecycle()
    val debtsState by debtsViewModel.uiState.collectAsStateWithLifecycle()
    val creditCardsState by creditCardsViewModel.uiState.collectAsStateWithLifecycle()

    var showQuickTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val showChrome = currentDest == null || topLevelTabs.any { currentDest.hasRoute(it.route::class) }
    val showQuickAddFab = currentDest != null && (
        currentDest.hasRoute(KasiRoute.Dashboard::class) ||
            currentDest.hasRoute(KasiRoute.Transactions::class)
        )

    LaunchedEffect(Unit) {
        transactionsViewModel.events.collect { event ->
            when (event) {
                is TransactionEvent.DeletedWithUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.label,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        transactionsViewModel.undoLastDelete()
                    }
                }
                is TransactionEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        accountsViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        loansViewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(Unit) {
        debtsViewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(Unit) {
        creditCardsViewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val openQuickEntry: (TransactionEntity?) -> Unit = { tx ->
        if (transactionsState.activeAccounts.isEmpty()) {
            navController.navigate(KasiRoute.AccountEditor(0L))
        } else {
            editingTx = tx
            showQuickTxSheet = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (showQuickAddFab) {
                    FloatingActionButton(
                        onClick = { openQuickEntry(null) },
                        modifier = Modifier.testTag("quick_add_tx_fab"),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Quick add transaction"
                        )
                    }
                }
            },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo<KasiRoute.Dashboard> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo<KasiRoute.Dashboard> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = KasiRoute.Dashboard,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<KasiRoute.Dashboard> {
                        DashboardScreen(
                            uiState = dashboardState,
                            onToggleHideBalances = dashboardViewModel::toggleHideBalances,
                            onToggleDisplayCurrency = dashboardViewModel::toggleDisplayCurrency,
                            onAddAccount = { navController.navigate(KasiRoute.AccountEditor(0L)) },
                            onEditAccount = { id -> navController.navigate(KasiRoute.AccountEditor(id)) },
                            onOpenCreditCard = { id -> navController.navigate(KasiRoute.CreditCardDetail(id)) },
                            onOpenLoanDetail = { id -> navController.navigate(KasiRoute.LoanDetail(id)) },
                            onOpenLoansHub = {
                                navController.navigate(KasiRoute.LoansHub) {
                                    popUpTo<KasiRoute.Dashboard> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onEditTransaction = openQuickEntry,
                            onViewAllTransactions = {
                                navController.navigate(KasiRoute.Transactions) {
                                    popUpTo<KasiRoute.Dashboard> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable<KasiRoute.Transactions> {
                        TransactionsScreen(
                            uiState = transactionsState,
                            onEditTransaction = openQuickEntry,
                            onDeleteTransaction = transactionsViewModel::deleteTransaction,
                            onAddTransaction = { openQuickEntry(null) },
                            onAddAccountFirst = { navController.navigate(KasiRoute.AccountEditor(0L)) }
                        )
                    }

                    composable<KasiRoute.Accounts> {
                        AccountsScreen(
                            uiState = accountsState,
                            onAddAccount = { navController.navigate(KasiRoute.AccountEditor(0L)) },
                            onEditAccount = { id ->
                                val isCard = accountsState.activeAccounts.any { it.account.id == id && it.account.type == AccountType.CREDIT_CARD }
                                if (isCard) {
                                    navController.navigate(KasiRoute.CreditCardDetail(id))
                                } else {
                                    navController.navigate(KasiRoute.AccountEditor(id))
                                }
                            },
                            onToggleIncludeInTotal = { accountsViewModel.toggleIncludeInTotal(it.account) }
                        )
                    }

                    composable<KasiRoute.LoansHub> {
                        LoansHubScreen(
                            loansState = loansState,
                            cardsState = creditCardsState,
                            debtsState = debtsState,
                            onOpenLoanDetail = { id -> navController.navigate(KasiRoute.LoanDetail(id)) },
                            onOpenCardDetail = { id -> navController.navigate(KasiRoute.CreditCardDetail(id)) },
                            onAddCreditCardAccount = {
                                navController.navigate(
                                    KasiRoute.AccountEditor(0L, AccountType.CREDIT_CARD.name)
                                )
                            },
                            onCreateLoan = loansViewModel::createLoan,
                            onPayCard = { from, card, amt, fee, note ->
                                creditCardsViewModel.payCard(from, card, amt, fee, note) {}
                            },
                            onCreateDebt = { person, dir, cur, amt, accId, dateDay, dueDay, isExisting, note ->
                                debtsViewModel.createDebt(person, dir, cur, amt, accId, dateDay, dueDay, isExisting, note) {}
                            },
                            onRecordDebtRepayment = { ds, acc, amt, note ->
                                debtsViewModel.recordRepayment(ds.debt, acc.id, amt, note) {}
                            },
                            onWriteOffDebt = debtsViewModel::writeOff
                        )
                    }

                    composable<KasiRoute.LoanDetail> { entry ->
                        val args = entry.toRoute<KasiRoute.LoanDetail>()
                        val loan = (loansState.activeLoans + loansState.closedLoans).firstOrNull { it.loan.id == args.loanId }?.loan
                        LoanDetailScreen(
                            loanId = args.loanId,
                            uiState = loansState,
                            onRecordPayment = { accId, cap, intr, fee, inst, isExtra, mode, note ->
                                loan?.let {
                                    loansViewModel.recordPayment(it, accId, cap, intr, fee, inst, isExtra, mode, note) {}
                                }
                            },
                            onEditInstallment = loansViewModel::updateInstallment,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<KasiRoute.CreditCardDetail> { entry ->
                        val args = entry.toRoute<KasiRoute.CreditCardDetail>()
                        CreditCardDetailScreen(
                            accountId = args.accountId,
                            cardsState = creditCardsState,
                            onSaveDetail = { limit, stDay, dueDay, minBps, defPayId, issuer, last4 ->
                                creditCardsViewModel.saveCardDetail(args.accountId, limit, stDay, dueDay, minBps, defPayId, issuer, last4) {}
                            },
                            onPayCard = { from, card, amt, fee, note ->
                                creditCardsViewModel.payCard(from, card, amt, fee, note) {}
                            },
                            onCreateEppLoan = { lender, cur, principal, rateBps, method, term, startDay, inst, dueDay, cardId, note ->
                                loansViewModel.createLoan(
                                    lender, cur, principal, rateBps, method, term, startDay, inst, dueDay,
                                    null, cardId, false, 0L, note
                                ) { newId -> navController.navigate(KasiRoute.LoanDetail(newId)) }
                            },
                            onOpenLoanDetail = { id -> navController.navigate(KasiRoute.LoanDetail(id)) },
                            onEditAccount = { navController.navigate(KasiRoute.AccountEditor(args.accountId)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<KasiRoute.More> {
                        MoreScreen(
                            preferences = prefs,
                            onOpenCategories = { navController.navigate(KasiRoute.Categories) },
                            onSetThemeMode = mainViewModel::setThemeMode
                        )
                    }

                    composable<KasiRoute.Categories> {
                        CategoriesScreen(
                            uiState = categoriesState,
                            onSaveCategory = categoriesViewModel::saveCategory,
                            onToggleArchive = categoriesViewModel::toggleArchive,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<KasiRoute.AccountEditor> { entry ->
                        val args = entry.toRoute<KasiRoute.AccountEditor>()
                        val initialType = args.initialTypeName?.let {
                            runCatching { AccountType.valueOf(it) }.getOrNull()
                        } ?: AccountType.CASH
                        AccountEditorScreen(
                            accountId = args.accountId,
                            viewModel = accountsViewModel,
                            onBack = { navController.popBackStack() },
                            initialType = initialType
                        )
                    }
                }
            }
        }
    }

    if (showQuickTxSheet) {
        QuickTransactionSheet(
            editing = editingTx,
            activeAccounts = transactionsState.activeAccounts,
            activeCategories = transactionsState.activeCategories,
            lastUsedAccountId = prefs.lastUsedAccountId,
            onDismiss = {
                showQuickTxSheet = false
                editingTx = null
            },
            onSave = { existingId, type, amountCents, accountId, categoryId, timestamp, note ->
                transactionsViewModel.saveTransaction(
                    existingId = existingId,
                    type = type,
                    amountCents = amountCents,
                    accountId = accountId,
                    categoryId = categoryId,
                    timestamp = timestamp,
                    note = note,
                    onSaved = {
                        showQuickTxSheet = false
                        editingTx = null
                    }
                )
            },
            onDelete = transactionsViewModel::deleteTransaction
        )
    }
}
