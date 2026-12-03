package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ads.AdBannerContainer
import com.example.ads.AdManager
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.components.QuickCreditDebtSheet
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.navigation.BudgetsRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.LedgerRoute
import com.example.ui.navigation.PartyDetailRoute
import com.example.ui.navigation.PrivacyPolicyRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.PartyDetailScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PocketLedgerTheme
import com.example.ui.viewmodel.PocketLedgerViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var adManager: AdManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        adManager = AdManager(applicationContext)
        adManager.gatherConsentAndInitialize(this)

        setContent {
            val viewModel: PocketLedgerViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            PocketLedgerTheme(themeMode = preferences.themeMode) {
                PocketLedgerApp(
                    viewModel = viewModel,
                    adManager = adManager,
                    activity = this
                )
            }
        }
    }
}

private data class TopLevelTab(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(
        label = "Home",
        route = HomeRoute,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_home"
    ),
    TopLevelTab(
        label = "Ledger",
        route = LedgerRoute,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_ledger"
    ),
    TopLevelTab(
        label = "Budgets",
        route = BudgetsRoute,
        selectedIcon = Icons.Rounded.PieChart,
        unselectedIcon = Icons.Outlined.PieChart,
        testTag = "nav_budgets"
    ),
    TopLevelTab(
        label = "Settings",
        route = SettingsRoute,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun PocketLedgerApp(
    viewModel: PocketLedgerViewModel,
    adManager: AdManager,
    activity: Activity? = LocalContext.current as? Activity
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.ledgerUiState.collectAsStateWithLifecycle()
    val budgetsState by viewModel.budgetsUiState.collectAsStateWithLifecycle()
    val canRequestAds by adManager.canRequestAds.collectAsStateWithLifecycle()
    val isPrivacyOptionsRequired by adManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var txEditorConfig by remember { mutableStateOf<Pair<TransactionType, TransactionEntity?>?>(null) }
    var showQuickCreditDebtSheet by remember { mutableStateOf(false) }

    val showBottomBar = currentDestination?.let { dest ->
        dest.hasRoute(HomeRoute::class) ||
            dest.hasRoute(LedgerRoute::class) ||
            dest.hasRoute(BudgetsRoute::class) ||
            dest.hasRoute(SettingsRoute::class)
    } ?: true

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                // Dedicated Adaptive Banner container anchored cleanly above NavigationBar
                AdBannerContainer(canRequestAds = canRequestAds)

                if (showBottomBar) {
                    NavigationBar {
                        topLevelTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is HomeRoute -> currentDestination?.hasRoute(HomeRoute::class) == true
                                is LedgerRoute -> currentDestination?.hasRoute(LedgerRoute::class) == true
                                is BudgetsRoute -> currentDestination?.hasRoute(BudgetsRoute::class) == true
                                is SettingsRoute -> currentDestination?.hasRoute(SettingsRoute::class) == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    uiState = homeState,
                    currencyCode = preferences.currencyCode,
                    onSearchChange = viewModel::updateHomeSearch,
                    onSelectChip = viewModel::selectHomeFilterChip,
                    onSelectCategory = viewModel::selectHomeCategoryFilter,
                    onQuickAddIncome = { txEditorConfig = TransactionType.INCOME to null },
                    onQuickAddExpense = { txEditorConfig = TransactionType.EXPENSE to null },
                    onQuickAddCreditDebt = { showQuickCreditDebtSheet = true },
                    onOpenLedgerTab = {
                        navController.navigate(LedgerRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onEditTransaction = { tx -> txEditorConfig = tx.type to tx },
                    onDeleteTransaction = { tx ->
                        viewModel.deleteTransaction(tx)
                        showMessage("Transaction deleted.")
                    }
                )
            }

            composable<LedgerRoute> {
                LedgerScreen(
                    uiState = ledgerState,
                    currencyCode = preferences.currencyCode,
                    onSearchChange = viewModel::updateLedgerSearch,
                    onSelectFilter = viewModel::selectLedgerFilter,
                    onAddParty = { name, phone, note ->
                        viewModel.saveParty(null, name, phone, note) {
                            showMessage("Added $name to Party Ledger.")
                        }
                    },
                    onOpenPartyDetail = { partyId ->
                        navController.navigate(PartyDetailRoute(partyId))
                    }
                )
            }

            composable<PartyDetailRoute> { entry ->
                val route = entry.toRoute<PartyDetailRoute>()
                val ctx = LocalContext.current
                val summary by viewModel.observePartySummary(route.partyId)
                    .collectAsStateWithLifecycle(initialValue = null)
                val entries by viewModel.observePartyEntries(route.partyId)
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                PartyDetailScreen(
                    partySummary = summary,
                    entries = entries,
                    currencyCode = preferences.currencyCode,
                    onNavigateBack = { navController.popBackStack() },
                    onUpdateParty = { party, name, phone, note ->
                        viewModel.saveParty(party, name, phone, note)
                        showMessage("Updated party details.")
                    },
                    onDeleteParty = { party ->
                        viewModel.deleteParty(party) {
                            navController.popBackStack()
                            showMessage("Deleted ${party.name}.")
                        }
                    },
                    onSaveEntry = { existing, partyId, direction, amount, note, timestamp ->
                        viewModel.saveLedgerEntry(existing, partyId, direction, amount, note, timestamp) {
                            showMessage("Ledger entry saved.")
                            adManager.onCompletedNaturalAction(activity)
                        }
                    },
                    onDeleteEntry = { ledgerEntry ->
                        viewModel.deleteLedgerEntry(ledgerEntry)
                        showMessage("Entry deleted.")
                    },
                    onSettleBalance = { partySum ->
                        viewModel.settlePartyBalance(partySum) {
                            showMessage("Balance marked settled.")
                            adManager.onCompletedNaturalAction(activity)
                        }
                    },
                    onExportPartyPdf = { uri, partySum, list ->
                        viewModel.exportPartyPdfToUri(ctx, uri, partySum, list)
                    },
                    onShowMessage = showMessage,
                    onCompletedExport = { adManager.onCompletedNaturalAction(activity) }
                )
            }

            composable<BudgetsRoute> {
                BudgetsScreen(
                    uiState = budgetsState,
                    currencyCode = preferences.currencyCode,
                    onPreviousMonth = viewModel::previousBudgetMonth,
                    onNextMonth = viewModel::nextBudgetMonth,
                    onSetCategoryBudget = { cat, limit ->
                        viewModel.setCategoryBudget(cat, limit)
                        showMessage(if (limit > 0) "Budget updated for $cat." else "Budget cleared for $cat.")
                    },
                    onAddCustomExpenseCategory = { name ->
                        viewModel.addCustomCategory(name, TransactionType.EXPENSE)
                        showMessage("Added category \"$name\".")
                    }
                )
            }

            composable<SettingsRoute> {
                val ctx = LocalContext.current
                SettingsScreen(
                    preferences = preferences,
                    isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                    onSelectCurrency = { code ->
                        viewModel.setCurrencyCode(code)
                        showMessage("Currency set to $code.")
                    },
                    onSelectTheme = { mode ->
                        viewModel.setThemeMode(mode)
                    },
                    onExportCsv = { uri -> viewModel.exportCsvToUri(ctx, uri) },
                    onExportMonthlyPdf = { uri, y, m -> viewModel.exportMonthlyPdfToUri(ctx, uri, y, m) },
                    onExportBackupJson = { uri -> viewModel.exportBackupJsonToUri(ctx, uri) },
                    onRestoreBackupJson = { uri -> viewModel.restoreBackupJsonFromUri(ctx, uri) },
                    onOpenPrivacyPolicy = { navController.navigate(PrivacyPolicyRoute) },
                    onOpenAdPrivacyOptions = {
                        if (activity != null) adManager.showPrivacyOptionsForm(activity)
                    },
                    onShowMessage = showMessage,
                    onCompletedExport = { adManager.onCompletedNaturalAction(activity) }
                )
            }

            composable<PrivacyPolicyRoute> {
                PrivacyPolicyScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }
        }
    }

    txEditorConfig?.let { (initialType, editingTx) ->
        TransactionEditorSheet(
            initialType = initialType,
            editingTransaction = editingTx,
            currencyCode = preferences.currencyCode,
            expenseCategories = homeState.expenseCategories,
            incomeCategories = homeState.incomeCategories,
            onAddCustomCategory = viewModel::addCustomCategory,
            onSave = { existingId, type, amount, category, note, timestamp ->
                viewModel.saveTransaction(existingId, type, amount, category, note, timestamp) {
                    txEditorConfig = null
                    showMessage(if (existingId == null) "Transaction saved." else "Transaction updated.")
                    adManager.onCompletedNaturalAction(activity)
                }
            },
            onDismiss = { txEditorConfig = null }
        )
    }

    if (showQuickCreditDebtSheet) {
        QuickCreditDebtSheet(
            parties = ledgerState.parties,
            currencyCode = preferences.currencyCode,
            onSave = { partyId, newName, newPhone, direction, amount, note, timestamp ->
                viewModel.quickSavePartyAndEntry(
                    existingPartyId = partyId,
                    newPartyName = newName,
                    newPartyPhoneNote = newPhone,
                    direction = direction,
                    amount = amount,
                    note = note,
                    timestamp = timestamp
                ) {
                    showQuickCreditDebtSheet = false
                    showMessage("Credit/Debt entry saved.")
                    adManager.onCompletedNaturalAction(activity)
                }
            },
            onDismiss = { showQuickCreditDebtSheet = false }
        )
    }
}
