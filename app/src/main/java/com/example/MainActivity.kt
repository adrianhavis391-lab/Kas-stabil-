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
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notification.WeeklyBackupNotifier
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.ImportErrorDialog
import com.example.ui.components.ImportPreviewDialog
import com.example.ui.components.TransactionBottomSheet
import com.example.ui.screens.FixedCostsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.KasStabilTheme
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

private val navTabs = listOf(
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
    ),
    NavTabItem(
        destination = AppDestination.FIXED_COSTS,
        labelRes = R.string.nav_fixed,
        selectedIcon = Icons.Filled.Savings,
        unselectedIcon = Icons.Outlined.Savings,
        testTag = "nav_fixed"
    ),
    NavTabItem(
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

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

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }

    val undoLabel = stringResource(R.string.action_undo)
    val exportSuccessMsg = stringResource(R.string.backup_export_success)
    val shareTitle = stringResource(R.string.backup_share_title)
    val exportErrorTemplate = stringResource(R.string.backup_export_error)
    val permissionDeniedMsg = stringResource(R.string.backup_permission_denied)

    // Back handler for secondary tabs
    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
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

    // Schedule weekly reminder automatically after preferences finish loading
    LaunchedEffect(uiState.isLoading, uiState.settings.backupReminderEnabled) {
        if (!uiState.isLoading && uiState.settings.backupReminderEnabled &&
            WeeklyBackupNotifier.hasNotificationPermission(context)
        ) {
            WeeklyBackupNotifier.schedule(context)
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
        if (granted) {
            viewModel.setBackupReminderEnabled(true)
        } else {
            viewModel.setBackupReminderEnabled(false)
            viewModel.notifyMessage(permissionDeniedMsg)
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

    val showRecordFab = currentDestination == AppDestination.HOME ||
        currentDestination == AppDestination.HISTORY ||
        currentDestination == AppDestination.SUMMARY

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (showRecordFab) {
                    ExtendedFloatingActionButton(
                        onClick = openAddSheet,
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
                        modifier = Modifier.testTag("fab_record_transaction")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination == tab.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = tab.destination },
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
                        navTabs.forEach { tab ->
                            val selected = currentDestination == tab.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = tab.destination },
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
                            androidx.compose.foundation.layout.Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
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
                                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                            },
                            label = "screen_transition"
                        ) { dest ->
                            when (dest) {
                                AppDestination.HOME -> HomeScreen(
                                    uiState = uiState,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = { viewModel.toggleQuickTheme(isDarkTheme) },
                                    onOpenAddTransaction = openAddSheet,
                                    onEditTransaction = openEditSheet,
                                    onGoToHistory = { currentDestination = AppDestination.HISTORY },
                                    onGoToFixedCosts = { currentDestination = AppDestination.FIXED_COSTS },
                                    onGoToSettings = { currentDestination = AppDestination.SETTINGS }
                                )
                                AppDestination.HISTORY -> HistoryScreen(
                                    uiState = uiState,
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
                                    onPeriodSelected = viewModel::setSummaryPeriod,
                                    onPrevPeriod = { viewModel.shiftSummaryPeriod(-1) },
                                    onNextPeriod = { viewModel.shiftSummaryPeriod(1) }
                                )
                                AppDestination.FIXED_COSTS -> FixedCostsScreen(
                                    uiState = uiState,
                                    onSaveFixedCost = viewModel::saveFixedCost,
                                    onDeleteFixedCost = viewModel::deleteFixedCost,
                                    onUpdateBufferTargetDays = viewModel::setBufferTargetDays,
                                    onUpdateBufferPercent = viewModel::setBufferPercent
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    uiState = uiState,
                                    suggestedBackupFileName = viewModel.suggestedBackupFileName(),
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
                                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !WeeklyBackupNotifier.hasNotificationPermission(context)
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.setBackupReminderEnabled(enable)
                                        }
                                    }
                                )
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
                    dateIso = dateIso
                )
                showTransactionSheet = false
                editingTransaction = null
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
