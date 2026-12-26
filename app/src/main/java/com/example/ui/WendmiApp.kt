package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.ThemePreference
import com.example.data.security.BiometricAvailability
import com.example.data.security.BiometricHelper
import com.example.domain.Formatters
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.sheets.AccountFormSheet
import com.example.ui.sheets.AlertsSheet
import com.example.ui.sheets.BudgetFormSheet
import com.example.ui.sheets.ChangePinDialog
import com.example.ui.sheets.InternalTransferSheet
import com.example.ui.sheets.SmsImportSheet
import com.example.ui.sheets.TransactionFormSheet
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WendmiTheme

@Composable
fun WendmiApp(
    viewModel: MainViewModel,
    activity: FragmentActivity,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val systemDark = isSystemInDarkTheme()
    val useDark = when (state.prefs.themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val biometricAvailability = remember(context) {
        BiometricHelper.checkAvailability(context)
    }

    // SAF zero-permission export launchers
    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdf(context, uri)
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsv(context, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    WendmiTheme(darkTheme = useDark) {
        if (!state.isReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NavyDeep),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = GoldPrimary)
            }
            return@WendmiTheme
        }

        if (!state.isUnlocked) {
            LockScreen(
                hasPinConfigured = state.prefs.hasPinConfigured,
                biometricAvailable = biometricAvailability == BiometricAvailability.AVAILABLE,
                biometricEnabled = state.prefs.biometricEnabled,
                pinError = state.pinError,
                isChecking = state.isCheckingPin,
                onCreatePin = viewModel::createInitialPin,
                onVerifyPin = viewModel::verifyAndUnlock,
                onRequestBiometric = {
                    BiometricHelper.authenticate(
                        activity = activity,
                        onSuccess = viewModel::unlockFromBiometric,
                        onError = { /* Keep PIN pad accessible */ },
                    )
                },
                onClearError = viewModel::clearPinError,
            )
            return@WendmiTheme
        }

        // Modal sheets state
        var showTxSheet by remember { mutableStateOf(false) }
        var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
        var showAccountSheet by remember { mutableStateOf(false) }
        var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
        var showTransferSheet by remember { mutableStateOf(false) }
        var showSmsSheet by remember { mutableStateOf(false) }
        var showBudgetSheet by remember { mutableStateOf(false) }
        var showAlertsSheet by remember { mutableStateOf(false) }
        var showChangePinDialog by remember { mutableStateOf(false) }

        val triggerPdfExport = {
            val stamp = Formatters.currentMonthKey()
            pdfExportLauncher.launch("wendmi_money_rapport_$stamp.pdf")
        }
        val triggerCsvExport = {
            val stamp = Formatters.currentMonthKey()
            csvExportLauncher.launch("wendmi_money_operations_$stamp.csv")
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isExpanded && state.currentDestination != AppDestination.HISTORY) {
                        WendmiBottomBar(
                            current = state.currentDestination,
                            onSelect = viewModel::navigateTo,
                            onAddClick = {
                                editingTx = null
                                showTxSheet = true
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                ) {
                    if (isExpanded) {
                        NavigationRail(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding(),
                            header = {
                                FloatingActionButton(
                                    onClick = {
                                        editingTx = null
                                        showTxSheet = true
                                    },
                                    containerColor = GoldPrimary,
                                    contentColor = NavyDeep,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Ajouter une opération")
                                }
                            },
                        ) {
                            NavItemSpec.entries.forEach { spec ->
                                val selected = state.currentDestination == spec.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(spec.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                            contentDescription = spec.label,
                                        )
                                    },
                                    label = { Text(spec.label) },
                                )
                            }
                        }
                    }

                    // Main Content Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .let {
                                if (state.currentDestination == AppDestination.HOME) {
                                    it.background(
                                        if (useDark) MaterialTheme.colorScheme.background
                                        else MaterialTheme.colorScheme.background,
                                    )
                                } else {
                                    it
                                }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        // Subtle status bar scrim for home header vs padding for other screens
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (isExpanded) 860.dp else 640.dp)

                        AnimatedContent(
                            targetState = state.currentDestination,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "screen_transition",
                        ) { dest ->
                            when (dest) {
                                AppDestination.HOME -> DashboardScreen(
                                    summary = state.summary,
                                    accounts = state.accounts,
                                    transactions = state.transactions,
                                    spaceFilter = state.spaceFilter,
                                    hideBalance = state.prefs.hideBalance,
                                    onSpaceFilterChange = viewModel::setSpaceFilter,
                                    onToggleHideBalance = viewModel::toggleHideBalance,
                                    onOpenAlerts = { showAlertsSheet = true },
                                    onOpenAddTransaction = {
                                        editingTx = null
                                        showTxSheet = true
                                    },
                                    onOpenSmsImport = { showSmsSheet = true },
                                    onSeeAllTransactions = { viewModel.navigateTo(AppDestination.HISTORY) },
                                    onSelectTransaction = { tx ->
                                        editingTx = tx
                                        showTxSheet = true
                                    },
                                    modifier = contentModifier.statusBarsPadding(),
                                )
                                AppDestination.ACCOUNTS -> AccountsScreen(
                                    accounts = state.accounts,
                                    summary = state.summary,
                                    hideBalance = state.prefs.hideBalance,
                                    onAddAccount = {
                                        editingAccount = null
                                        showAccountSheet = true
                                    },
                                    onEditAccount = { acc ->
                                        editingAccount = acc
                                        showAccountSheet = true
                                    },
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onOpenInternalTransfer = { showTransferSheet = true },
                                    onOpenSmsImport = { showSmsSheet = true },
                                    modifier = contentModifier.statusBarsPadding(),
                                )
                                AppDestination.STATS -> StatsScreen(
                                    summary = state.summary,
                                    spaceFilter = state.spaceFilter,
                                    periodFilter = state.periodFilter,
                                    hideBalance = state.prefs.hideBalance,
                                    onSpaceFilterChange = viewModel::setSpaceFilter,
                                    onPeriodFilterChange = viewModel::setPeriodFilter,
                                    onAddBudget = { showBudgetSheet = true },
                                    onDeleteBudget = viewModel::deleteBudget,
                                    onExportPdf = triggerPdfExport,
                                    onExportCsv = triggerCsvExport,
                                    modifier = contentModifier.statusBarsPadding(),
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    prefs = state.prefs,
                                    biometricAvailability = biometricAvailability,
                                    onBiometricToggle = viewModel::setBiometricEnabled,
                                    onChangePin = { showChangePinDialog = true },
                                    onLockNow = viewModel::lockApp,
                                    onThemeChange = viewModel::setThemePreference,
                                    onDefaultSpaceChange = viewModel::setDefaultSpace,
                                    onOpenSmsImport = { showSmsSheet = true },
                                    onExportPdf = triggerPdfExport,
                                    onExportCsv = triggerCsvExport,
                                    onClearAllTransactions = viewModel::clearAllTransactions,
                                    modifier = contentModifier.statusBarsPadding(),
                                )
                                AppDestination.HISTORY -> HistoryScreen(
                                    accounts = state.accounts,
                                    transactions = state.transactions,
                                    hideBalance = state.prefs.hideBalance,
                                    onBack = { viewModel.navigateTo(AppDestination.HOME) },
                                    onSelectTransaction = { tx ->
                                        editingTx = tx
                                        showTxSheet = true
                                    },
                                    modifier = contentModifier
                                        .statusBarsPadding()
                                        .navigationBarsPadding(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Modals
        if (showTxSheet) {
            TransactionFormSheet(
                accounts = state.accounts,
                defaultSpace = state.prefs.defaultSpace,
                existing = editingTx,
                onDismiss = { showTxSheet = false },
                onSave = { accId, type, amt, fee, catId, space, desc, counter, proj ->
                    viewModel.saveTransaction(
                        existing = editingTx,
                        accountId = accId,
                        type = type,
                        amountFcfa = amt,
                        feeFcfa = fee,
                        categoryId = catId,
                        space = space,
                        description = desc,
                        counterparty = counter,
                        projectId = proj,
                    )
                },
                onDelete = { id -> viewModel.deleteTransaction(id) },
            )
        }

        if (showAccountSheet) {
            AccountFormSheet(
                existing = editingAccount,
                onDismiss = { showAccountSheet = false },
                onSave = viewModel::saveAccount,
            )
        }

        if (showTransferSheet && state.accounts.size >= 2) {
            InternalTransferSheet(
                accounts = state.accounts,
                defaultSpace = state.prefs.defaultSpace,
                onDismiss = { showTransferSheet = false },
                onConfirm = viewModel::recordInternalTransfer,
            )
        }

        if (showSmsSheet) {
            SmsImportSheet(
                accounts = state.accounts,
                defaultSpace = state.prefs.defaultSpace,
                onDismiss = { showSmsSheet = false },
                onImport = viewModel::importParsedSms,
            )
        }

        if (showBudgetSheet) {
            BudgetFormSheet(
                defaultSpace = state.prefs.defaultSpace,
                onDismiss = { showBudgetSheet = false },
                onSave = { name, catId, space, limit, threshold ->
                    viewModel.saveBudget(null, name, catId, space, limit, threshold)
                },
            )
        }

        if (showAlertsSheet) {
            AlertsSheet(
                summary = state.summary,
                pendingTransactions = state.transactions,
                onDismiss = { showAlertsSheet = false },
                onValidatePending = viewModel::validatePendingTransaction,
            )
        }

        if (showChangePinDialog) {
            ChangePinDialog(
                onDismiss = { showChangePinDialog = false },
                onSubmit = viewModel::changePin,
            )
        }
    }
}

private enum class NavItemSpec(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(AppDestination.HOME, "Accueil", Icons.Rounded.Home, Icons.Outlined.Home),
    ACCOUNTS(AppDestination.ACCOUNTS, "Comptes", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    STATS(AppDestination.STATS, "Statistiques", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    SETTINGS(AppDestination.SETTINGS, "Paramètres", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@Composable
private fun WendmiBottomBar(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit,
    onAddClick: () -> Unit,
) {
    Surface(
        color = NavyPrimary,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            BottomNavSlot(
                spec = NavItemSpec.HOME,
                selected = current == AppDestination.HOME,
                onClick = { onSelect(AppDestination.HOME) },
                modifier = Modifier.weight(1f),
            )
            BottomNavSlot(
                spec = NavItemSpec.ACCOUNTS,
                selected = current == AppDestination.ACCOUNTS,
                onClick = { onSelect(AppDestination.ACCOUNTS) },
                modifier = Modifier.weight(1f),
            )

            // Central Elevated Gold '+' Button matching the brand promo mockup
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = GoldPrimary,
                contentColor = NavyDeep,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .size(54.dp)
                    .testTag("fab_add_transaction"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Ajouter une opération",
                    modifier = Modifier.size(30.dp),
                )
            }

            BottomNavSlot(
                spec = NavItemSpec.STATS,
                selected = current == AppDestination.STATS,
                onClick = { onSelect(AppDestination.STATS) },
                modifier = Modifier.weight(1f),
            )
            BottomNavSlot(
                spec = NavItemSpec.SETTINGS,
                selected = current == AppDestination.SETTINGS,
                onClick = { onSelect(AppDestination.SETTINGS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomNavSlot(
    spec: NavItemSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) GoldBright else Color.White.copy(alpha = 0.65f)
    Column(
        modifier = modifier
            .testTag("nav_${spec.destination.name.lowercase()}")
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
            contentDescription = spec.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}
