package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notification.DueReminderNotifier
import com.example.data.notification.WeeklyBackupNotifier
import com.example.domain.model.DebtKind
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.DebtFormBottomSheet
import com.example.ui.components.ImportErrorDialog
import com.example.ui.components.ImportPreviewDialog
import com.example.ui.components.KasStabilDrawerSheet
import com.example.ui.components.TransactionBottomSheet
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.FixedCostsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.KasStabilTheme
import com.example.ui.util.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WeeklyBackupNotifier.ensureChannel(this)
        DueReminderNotifier.ensureChannel(this)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
            val importError by viewModel.importError.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (uiState.settings.theme) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KasStabilTheme(themeMode = uiState.settings.theme) {
                KasStabilApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    isDarkTheme = isDarkTheme,
                    pendingImport = pendingImport,
                    importError = importError
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshTodayDate()
    }
}

private data class NavTabItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

// Daily one-tap tabs kept strictly in the bottom bar / navigation rail.
// Secondary modules (Hutang & Piutang, Pos Tetap, Cadangan, Setelan) live in the sidebar drawer.
private val dailyNavTabs = listOf(
    NavTabItem(
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_home"
    ),
    NavTabItem(
        destination = AppDestination.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_history"
    ),
    NavTabItem(
        destination = AppDestination.SUMMARY,
        labelRes = R.string.nav_summary,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_summary"
    )
)

private enum class PermissionTarget { BACKUP_REMINDER, DUE_REMINDER }

@Composable
private fun KasStabilApp(
    viewModel: MainViewModel,
    uiState: com.example.ui.KasStabilUiState,
    isDarkTheme: Boolean,
    pendingImport: com.example.ui.PendingImportState?,
    importError: String?
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val reduceMotion = rememberReduceMotion()

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var backupShortcutActive by remember { mutableStateOf(false) }
    var scrollToBackupTick by remember { mutableIntStateOf(0) }

    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var showQuickAddDebtSheet by remember { mutableStateOf(false) }
    var activeDebtKind by remember { mutableStateOf(DebtKind.DEBT) }
    var isDebtDetailOpen by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(WeeklyBackupNotifier.hasNotificationPermission(context))
    }
    var pendingPermissionTarget by remember { mutableStateOf<PermissionTarget?>(null) }
    var showPermissionRationale by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = WeeklyBackupNotifier.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val undoLabel = stringResource(R.string.action_undo)
    val exportSuccessMsg = stringResource(R.string.backup_export_success)
    val shareTitle = stringResource(R.string.backup_share_title)
    val exportErrorTemplate = stringResource(R.string.backup_export_error)
    val permissionDeniedMsg = stringResource(R.string.backup_permission_denied)

    val openDrawer: () -> Unit = {
        scope.launch {
            if (reduceMotion) {
                drawerState.snapTo(DrawerValue.Open)
            } else {
                drawerState.open()
            }
        }
    }

    val closeDrawer: () -> Unit = {
        scope.launch {
            if (reduceMotion) {
                drawerState.snapTo(DrawerValue.Closed)
            } else {
                drawerState.close()
            }
        }
    }

    // Back button closes sidebar first before leaving secondary screens
    BackHandler(enabled = drawerState.isOpen) {
        closeDrawer()
    }
    BackHandler(enabled = !drawerState.isOpen && currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
        backupShortcutActive = false
    }

    // Listen for ViewModel UI events (snackbar + undo)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.showUndoDelete) undoLabel else null,
                        duration = if (event.showUndoDelete) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.showUndoDelete) {
                        viewModel.undoDeleteTransaction()
                    }
                }
                is UiEvent.ShowMessageRes -> {
                    val text = if (event.formatArgs.isEmpty()) {
                        resources.getString(event.resId)
                    } else {
                        resources.getString(event.resId, *event.formatArgs.toTypedArray())
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = text,
                        actionLabel = if (event.showUndoDelete) undoLabel else null,
                        duration = if (event.showUndoDelete) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.showUndoDelete) {
                        viewModel.undoDeleteTransaction()
                    }
                }
                is UiEvent.ImportError -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    // Schedule weekly backup reminder automatically after preferences finish loading
    LaunchedEffect(uiState.isLoading, uiState.settings.backupReminderEnabled) {
        if (!uiState.isLoading && uiState.settings.backupReminderEnabled &&
            WeeklyBackupNotifier.hasNotificationPermission(context)
        ) {
            WeeklyBackupNotifier.schedule(context)
        }
    }

    // Keep due-date local reminders (H-3, H-1, H-0) synced with active debts & receivables
    LaunchedEffect(uiState.isLoading, uiState.debts, uiState.todayIso, uiState.settings.dueReminderEnabled, hasNotificationPermission) {
        if (!uiState.isLoading) {
            DueReminderNotifier.rescheduleAll(
                context = context,
                debts = uiState.debts,
                todayIso = uiState.todayIso,
                enabled = uiState.settings.dueReminderEnabled && hasNotificationPermission
            )
        }
    }

    // Storage Access Framework: Export JSON
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.buildBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Tidak dapat membuka lokasi penyimpanan")
                    }
                    viewModel.notifyMessage(exportSuccessMsg)
                } catch (e: Exception) {
                    viewModel.notifyMessage(
                        String.format(exportErrorTemplate, e.localizedMessage ?: "error")
                    )
                }
            }
        }
    }

    // Storage Access Framework: Import JSON
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: ""
                    }
                    viewModel.inspectImportJson(raw)
                } catch (e: Exception) {
                    viewModel.notifyMessage(
                        String.format(exportErrorTemplate, e.localizedMessage ?: "error")
                    )
                }
            }
        }
    }

    // Runtime notification permission launcher for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        val target = pendingPermissionTarget
        pendingPermissionTarget = null
        if (granted) {
            when (target) {
                PermissionTarget.BACKUP_REMINDER -> viewModel.setBackupReminderEnabled(true)
                PermissionTarget.DUE_REMINDER -> viewModel.setDueReminderEnabled(true)
                null -> Unit
            }
        } else {
            when (target) {
                PermissionTarget.BACKUP_REMINDER -> viewModel.setBackupReminderEnabled(false)
                PermissionTarget.DUE_REMINDER -> viewModel.setDueReminderEnabled(false)
                null -> Unit
            }
            viewModel.notifyMessage(permissionDeniedMsg)
        }
    }

    val requestReminderToggle: (PermissionTarget, Boolean) -> Unit = { target, enable ->
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !WeeklyBackupNotifier.hasNotificationPermission(context)
        ) {
            pendingPermissionTarget = target
            showPermissionRationale = true
        } else {
            when (target) {
                PermissionTarget.BACKUP_REMINDER -> viewModel.setBackupReminderEnabled(enable)
                PermissionTarget.DUE_REMINDER -> viewModel.setDueReminderEnabled(enable)
            }
        }
    }

    val shareBackup: () -> Unit = {
        scope.launch {
            try {
                val fileName = viewModel.suggestedBackupFileName()
                val json = viewModel.buildBackupJson()
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    File(dir, fileName).apply { writeText(json, Charsets.UTF_8) }
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(sendIntent, shareTitle)
                )
            } catch (e: Exception) {
                viewModel.notifyMessage(
                    String.format(exportErrorTemplate, e.localizedMessage ?: "error")
                )
            }
        }
    }

    val openAddSheet: () -> Unit = {
        editingTransaction = null
        showTransactionSheet = true
    }

    val openEditSheet: (Transaction) -> Unit = { tx ->
        editingTransaction = tx
        showTransactionSheet = true
    }

    val showFab = currentDestination == AppDestination.HOME ||
        currentDestination == AppDestination.HISTORY ||
        currentDestination == AppDestination.SUMMARY ||
        (currentDestination == AppDestination.DEBTS && !isDebtDetailOpen)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            KasStabilDrawerSheet(
                currentDestination = currentDestination,
                backupShortcutActive = backupShortcutActive,
                safeBudgetToday = uiState.snapshot.safeBudgetToday,
                dueDebtBadgeCount = uiState.dueDebtBadgeCount,
                onSelectItem = { item ->
                    currentDestination = item.destination
                    backupShortcutActive = item.openBackupSection
                    if (item.openBackupSection) {
                        scrollToBackupTick++
                    }
                    closeDrawer()
                }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (showFab) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (currentDestination == AppDestination.DEBTS) {
                                    showQuickAddDebtSheet = true
                                } else {
                                    openAddSheet()
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_record)
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.action_record),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag(
                                if (currentDestination == AppDestination.DEBTS) {
                                    "fab_record_debt"
                                } else {
                                    "fab_record_transaction"
                                }
                            )
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            dailyNavTabs.forEach { tab ->
                                val selected = currentDestination == tab.destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentDestination = tab.destination
                                        backupShortcutActive = false
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets(0))
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            dailyNavTabs.forEach { tab ->
                                val selected = currentDestination == tab.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        currentDestination = tab.destination
                                        backupShortcutActive = false
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("rail_${tab.testTag}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (uiState.isLoading) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.loading_text),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            AnimatedContent(
                                targetState = currentDestination,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                    }
                                },
                                label = "screen_transition"
                            ) { dest ->
                                when (dest) {
                                    AppDestination.HOME -> HomeScreen(
                                        uiState = uiState,
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = { viewModel.toggleQuickTheme(isDarkTheme) },
                                        onOpenMenu = openDrawer,
                                        onOpenAddTransaction = openAddSheet,
                                        onEditTransaction = openEditSheet,
                                        onGoToHistory = { currentDestination = AppDestination.HISTORY },
                                        onGoToDebts = { currentDestination = AppDestination.DEBTS },
                                        onGoToFixedCosts = { currentDestination = AppDestination.FIXED_COSTS },
                                        onGoToSettings = {
                                            backupShortcutActive = false
                                            currentDestination = AppDestination.SETTINGS
                                        }
                                    )
                                    AppDestination.HISTORY -> HistoryScreen(
                                        uiState = uiState,
                                        onOpenMenu = openDrawer,
                                        onPeriodSelected = viewModel::setHistoryPeriod,
                                        onPrevPeriod = { viewModel.shiftHistoryPeriod(-1) },
                                        onNextPeriod = { viewModel.shiftHistoryPeriod(1) },
                                        onSearchQueryChange = viewModel::setHistorySearchQuery,
                                        onViewModeChange = viewModel::setHistoryViewMode,
                                        onEditTransaction = openEditSheet,
                                        onDeleteTransaction = viewModel::deleteTransaction
                                    )
                                    AppDestination.SUMMARY -> SummaryScreen(
                                        uiState = uiState,
                                        onOpenMenu = openDrawer,
                                        onPeriodSelected = viewModel::setSummaryPeriod,
                                        onPrevPeriod = { viewModel.shiftSummaryPeriod(-1) },
                                        onNextPeriod = { viewModel.shiftSummaryPeriod(1) }
                                    )
                                    AppDestination.DEBTS -> DebtsScreen(
                                        uiState = uiState,
                                        selectedKind = activeDebtKind,
                                        onSelectedKindChange = { activeDebtKind = it },
                                        isDrawerOpen = drawerState.isOpen,
                                        onDetailVisibilityChange = { isDebtDetailOpen = it },
                                        onOpenMenu = openDrawer,
                                        onViewModeChange = viewModel::setHistoryViewMode,
                                        onSaveDebt = viewModel::saveDebt,
                                        onDeleteDebt = viewModel::deleteDebt,
                                        onSetDebtStatus = viewModel::setDebtStatus,
                                        onAddPayment = viewModel::addDebtPayment,
                                        onUpdatePayment = viewModel::updateDebtPayment,
                                        onDeletePayment = viewModel::deleteDebtPayment
                                    )
                                    AppDestination.FIXED_COSTS -> FixedCostsScreen(
                                        uiState = uiState,
                                        onOpenMenu = openDrawer,
                                        onSaveFixedCost = viewModel::saveFixedCost,
                                        onDeleteFixedCost = viewModel::deleteFixedCost,
                                        onUpdateBufferTargetDays = viewModel::setBufferTargetDays,
                                        onUpdateBufferPercent = viewModel::setBufferPercent
                                    )
                                    AppDestination.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        suggestedBackupFileName = viewModel.suggestedBackupFileName(),
                                        hasNotificationPermission = hasNotificationPermission,
                                        scrollToBackupTick = scrollToBackupTick,
                                        onOpenMenu = openDrawer,
                                        onSetInitialBalance = viewModel::setInitialBalance,
                                        onSetBufferPercent = viewModel::setBufferPercent,
                                        onSetBufferTargetDays = viewModel::setBufferTargetDays,
                                        onSetTheme = viewModel::setTheme,
                                        onSetHistoryView = viewModel::setHistoryViewMode,
                                        onAddCategory = viewModel::addCategory,
                                        onDeleteCategory = viewModel::deleteCategory,
                                        onExportJsonClick = {
                                            exportLauncher.launch(viewModel.suggestedBackupFileName())
                                        },
                                        onShareJsonClick = shareBackup,
                                        onImportJsonClick = {
                                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        onToggleBackupReminder = { enable ->
                                            requestReminderToggle(PermissionTarget.BACKUP_REMINDER, enable)
                                        },
                                        onToggleDueReminder = { enable ->
                                            requestReminderToggle(PermissionTarget.DUE_REMINDER, enable)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTransactionSheet) {
        TransactionBottomSheet(
            editingTransaction = editingTransaction,
            allTransactions = uiState.transactions,
            categories = uiState.categories,
            todayIso = uiState.todayIso,
            onDismiss = {
                showTransactionSheet = false
                editingTransaction = null
            },
            onSave = { existingId, existingCreatedAt, type, amount, categoryId, note, dateIso ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    existingCreatedAt = existingCreatedAt,
                    type = type,
                    amount = amount,
                    categoryId = categoryId,
                    note = note,
                    dateIso = dateIso,
                    debtId = editingTransaction?.debtId
                )
                showTransactionSheet = false
                editingTransaction = null
            }
        )
    }

    if (showQuickAddDebtSheet) {
        DebtFormBottomSheet(
            editingDebt = null,
            initialKind = activeDebtKind,
            todayIso = uiState.todayIso,
            onDismiss = { showQuickAddDebtSheet = false },
            onSave = { existing, kind, person, total, createdAt, dueDate, note, recordAsTx ->
                viewModel.saveDebt(existing, kind, person, total, createdAt, dueDate, note, recordAsTx)
                showQuickAddDebtSheet = false
            }
        )
    }

    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = {
                showPermissionRationale = false
                pendingPermissionTarget = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.due_permission_rationale_title)) },
            text = { Text(stringResource(R.string.due_permission_rationale_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionRationale = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier.testTag("notification_rationale_allow")
                ) {
                    Text(stringResource(R.string.due_permission_rationale_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPermissionRationale = false
                        pendingPermissionTarget = null
                    }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (pendingImport != null) {
        ImportPreviewDialog(
            preview = pendingImport.preview,
            onMerge = viewModel::confirmImportMerge,
            onReplaceAll = viewModel::confirmImportReplace,
            onDismiss = viewModel::dismissImportPreview
        )
    }

    if (importError != null) {
        ImportErrorDialog(
            message = importError,
            onDismiss = viewModel::dismissImportError
        )
    }
}
