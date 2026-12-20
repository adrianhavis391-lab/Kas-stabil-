package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Category
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionType
import com.example.domain.util.CurrencyFormatter
import com.example.ui.KasStabilUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.util.rememberReduceMotion
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: KasStabilUiState,
    suggestedBackupFileName: String,
    hasNotificationPermission: Boolean,
    onOpenMenu: () -> Unit,
    onSetInitialBalance: (Long) -> Unit,
    onSetBufferPercent: (Int) -> Unit,
    onSetBufferTargetDays: (Int) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetHistoryView: (HistoryViewMode) -> Unit,
    onAddCategory: (name: String, type: TransactionType) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onExportJsonClick: () -> Unit,
    onShareJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    onToggleBackupReminder: (Boolean) -> Unit,
    onToggleDueReminder: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    scrollToBackupTick: Int = 0
) {
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(scrollToBackupTick, reduceMotion) {
        if (scrollToBackupTick > 0) {
            if (reduceMotion) {
                listState.scrollToItem(index = 3)
            } else {
                listState.animateScrollToItem(index = 3)
            }
        }
    }
    var showBalanceDialog by remember { mutableStateOf(false) }
    var showBufferDialog by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }

    val settings = uiState.settings
    val ledger = KasStabilThemeTokens.ledger
    val incomeCatCount = remember(uiState.categories) {
        uiState.categories.count { it.type == TransactionType.INCOME }
    }
    val expenseCatCount = remember(uiState.categories) {
        uiState.categories.count { it.type == TransactionType.EXPENSE }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SidebarMenuButton(
                        dueDebtBadgeCount = uiState.dueDebtBadgeCount,
                        onClick = onOpenMenu
                    )
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Section: Buku Kas & Saldo
            item {
                SectionLabel(stringResource(R.string.settings_section_ledger))
                Spacer(modifier = Modifier.height(6.dp))
                LedgerCard {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.settings_initial_balance_title),
                            subtitle = stringResource(R.string.settings_initial_balance_desc),
                            trailingText = CurrencyFormatter.formatRupiah(settings.initialBalance),
                            onClick = { showBalanceDialog = true },
                            testTag = "settings_initial_balance_row"
                        )
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.Savings,
                            title = stringResource(R.string.settings_buffer_percent_title),
                            subtitle = stringResource(R.string.settings_buffer_percent_desc, settings.bufferPercent),
                            trailingText = "${settings.bufferPercent}%",
                            onClick = { showBufferDialog = true },
                            testTag = "settings_buffer_percent_row"
                        )
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.settings_categories_title),
                            subtitle = stringResource(R.string.settings_categories_desc, incomeCatCount, expenseCatCount),
                            onClick = { showCategoriesDialog = true },
                            testTag = "settings_categories_row"
                        )
                    }
                }
            }

            // Section: Tampilan & Preferensi
            item {
                SectionLabel(stringResource(R.string.settings_section_appearance))
                Spacer(modifier = Modifier.height(6.dp))
                LedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Theme Picker
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_theme_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                                    ThemeMode.LIGHT to stringResource(R.string.theme_light),
                                    ThemeMode.DARK to stringResource(R.string.theme_dark)
                                ).forEach { (mode, label) ->
                                    val selected = settings.theme == mode
                                    Surface(
                                        onClick = { onSetTheme(mode) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                        border = if (selected) BorderStroke(1.dp, ledger.hairline) else null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("theme_option_${mode.wireValue}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

                        // Default History View Mode
                        Text(
                            text = stringResource(R.string.settings_history_view_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = settings.historyView == HistoryViewMode.LIST,
                                onClick = { onSetHistoryView(HistoryViewMode.LIST) },
                                label = { Text(stringResource(R.string.view_mode_list)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("settings_view_list")
                            )
                            FilterChip(
                                selected = settings.historyView == HistoryViewMode.CARD,
                                onClick = { onSetHistoryView(HistoryViewMode.CARD) },
                                label = { Text(stringResource(R.string.view_mode_card)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ViewAgenda,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("settings_view_card")
                            )
                        }

                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

                        // Language (Indonesian active, multi-language ready)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_language_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.settings_language_future),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_language_id),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Section: Cadangan & Pemulihan Data (WAJIB)
            item {
                SectionLabel(stringResource(R.string.settings_section_backup))
                Spacer(modifier = Modifier.height(6.dp))
                LedgerCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)) {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Rounded.CloudUpload,
                            title = stringResource(R.string.backup_export_title),
                            subtitle = stringResource(R.string.backup_export_desc, suggestedBackupFileName),
                            onClick = onExportJsonClick,
                            testTag = "backup_export_button"
                        )
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.Share,
                            title = stringResource(R.string.backup_share_title),
                            subtitle = stringResource(R.string.backup_share_desc),
                            onClick = onShareJsonClick,
                            testTag = "backup_share_button"
                        )
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.CloudDownload,
                            title = stringResource(R.string.backup_import_title),
                            subtitle = stringResource(R.string.backup_import_desc),
                            onClick = onImportJsonClick,
                            testTag = "backup_import_button"
                        )
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.backup_reminder_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.backup_reminder_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.backupReminderEnabled && hasNotificationPermission,
                                onCheckedChange = onToggleBackupReminder,
                                modifier = Modifier.testTag("backup_reminder_switch")
                            )
                        }
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.due_reminder_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.due_reminder_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.dueReminderEnabled && hasNotificationPermission,
                                onCheckedChange = onToggleDueReminder,
                                modifier = Modifier.testTag("due_reminder_switch")
                            )
                        }
                    }
                }
            }

            // About footer
            item {
                LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.settings_about_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_about_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.settings_data_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBalanceDialog) {
        InitialBalanceDialog(
            currentBalance = settings.initialBalance,
            onDismiss = { showBalanceDialog = false },
            onSave = {
                onSetInitialBalance(it)
                showBalanceDialog = false
            }
        )
    }

    if (showBufferDialog) {
        BufferSettingsDialog(
            currentPercent = settings.bufferPercent,
            currentTargetDays = settings.bufferTargetDays,
            onDismiss = { showBufferDialog = false },
            onSave = { pct, days ->
                onSetBufferPercent(pct)
                onSetBufferTargetDays(days)
                showBufferDialog = false
            }
        )
    }

    if (showCategoriesDialog) {
        CategoriesManagerDialog(
            categories = uiState.categories,
            onAddCategory = onAddCategory,
            onDeleteCategory = onDeleteCategory,
            onDismiss = { showCategoriesDialog = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailingText: String? = null,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingText,
                style = MoneyBodyStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InitialBalanceDialog(
    currentBalance: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var raw by remember(currentBalance) {
        mutableStateOf(if (currentBalance > 0L) currentBalance.toString() else "")
    }
    val parsed = CurrencyFormatter.parseDigitsToAmount(raw)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_initial_balance_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_initial_balance_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it.filter { ch -> ch.isDigit() }.take(12) },
                    label = { Text(stringResource(R.string.settings_initial_balance_title)) },
                    prefix = { Text("Rp ") },
                    supportingText = { Text(CurrencyFormatter.formatRupiah(parsed)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("initial_balance_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed) },
                modifier = Modifier.testTag("initial_balance_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun BufferSettingsDialog(
    currentPercent: Int,
    currentTargetDays: Int,
    onDismiss: () -> Unit,
    onSave: (percent: Int, targetDays: Int) -> Unit
) {
    var pct by remember(currentPercent) { mutableFloatStateOf(currentPercent.toFloat()) }
    var daysRaw by remember(currentTargetDays) { mutableStateOf(currentTargetDays.toString()) }
    val parsedDays = (daysRaw.toIntOrNull() ?: currentTargetDays).coerceIn(1, 365)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_buffer_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_buffer_percent_desc, pct.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = pct,
                    onValueChange = { pct = it },
                    valueRange = 0f..50f,
                    steps = 49
                )
                OutlinedTextField(
                    value = daysRaw,
                    onValueChange = { daysRaw = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.settings_buffer_days_title)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(pct.roundToInt(), parsedDays) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun CategoriesManagerDialog(
    categories: List<Category>,
    onAddCategory: (name: String, type: TransactionType) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var newName by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }

    val filtered = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_categories_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == TransactionType.EXPENSE,
                        onClick = { selectedType = TransactionType.EXPENSE },
                        label = { Text(stringResource(R.string.type_expense)) }
                    )
                    FilterChip(
                        selected = selectedType == TransactionType.INCOME,
                        onClick = { selectedType = TransactionType.INCOME },
                        label = { Text(stringResource(R.string.type_income)) }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = {
                            newName = it.take(30)
                            nameError = false
                        },
                        label = { Text(stringResource(R.string.category_field_name)) },
                        isError = nameError,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_category_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (newName.trim().isEmpty()) {
                                nameError = true
                            } else {
                                onAddCategory(newName.trim(), selectedType)
                                newName = ""
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_category_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = KasStabilThemeTokens.ledger.hairline, thickness = 1.dp)

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filtered.forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.category_delete_hint, cat.name),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
