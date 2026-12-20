package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DebtCalculator
import com.example.domain.model.DebtDisplayStatus
import com.example.domain.model.DebtFilter
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.HistoryViewMode
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.KasStabilUiState
import com.example.ui.components.DebtFormBottomSheet
import com.example.ui.components.DebtPaymentDialog
import com.example.ui.components.DeleteDebtDialog
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.util.rememberReduceMotion

@Composable
fun DebtsScreen(
    uiState: KasStabilUiState,
    onOpenMenu: () -> Unit,
    onViewModeChange: (HistoryViewMode) -> Unit,
    onSaveDebt: (
        existing: DebtRecord?,
        kind: DebtKind,
        person: String,
        totalAmount: Long,
        createdAtIso: String,
        dueDateIso: String?,
        note: String,
        recordAsTransaction: Boolean
    ) -> Unit,
    onDeleteDebt: (debtId: String, deleteLinkedTransactions: Boolean) -> Unit,
    onSetDebtStatus: (debtId: String, status: DebtStatus) -> Unit,
    onAddPayment: (debtId: String, amount: Long, dateIso: String, note: String) -> Unit,
    onUpdatePayment: (debtId: String, paymentId: String, amount: Long, dateIso: String, note: String) -> Unit,
    onDeletePayment: (debtId: String, paymentId: String) -> Unit,
    modifier: Modifier = Modifier,
    selectedKind: DebtKind = DebtKind.DEBT,
    onSelectedKindChange: (DebtKind) -> Unit = {},
    isDrawerOpen: Boolean = false,
    onDetailVisibilityChange: (Boolean) -> Unit = {}
) {
    val reduceMotion = rememberReduceMotion()
    var selectedFilter by remember { mutableStateOf(DebtFilter.OPEN) }
    var selectedDebtId by remember { mutableStateOf<String?>(null) }

    var showDebtSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtRecord?>(null) }
    var showPaymentDialogFor by remember { mutableStateOf<DebtRecord?>(null) }
    var editingPayment by remember { mutableStateOf<DebtPayment?>(null) }
    var deletingDebt by remember { mutableStateOf<DebtRecord?>(null) }

    val selectedDebt = remember(uiState.debts, selectedDebtId) {
        selectedDebtId?.let { id -> uiState.debts.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedDebt != null) {
        onDetailVisibilityChange(selectedDebt != null)
    }

    DisposableEffect(Unit) {
        onDispose { onDetailVisibilityChange(false) }
    }

    // Sub-screen back handling: return from detail to list before leaving module
    BackHandler(enabled = !isDrawerOpen && selectedDebt != null) {
        selectedDebtId = null
    }

    val filteredDebts = remember(uiState.debts, selectedKind, selectedFilter, uiState.todayIso) {
        DebtCalculator.filterAndSort(uiState.debts, selectedKind, selectedFilter, uiState.todayIso)
    }
    val totalRemaining = remember(uiState.debts, selectedKind) {
        DebtCalculator.totalOpenByKind(uiState.debts, selectedKind)
    }
    val openCount = remember(uiState.debts, selectedKind) {
        uiState.debts.count { it.kind == selectedKind && it.status == DebtStatus.OPEN && it.remainingAmount > 0L }
    }
    val overdueCount = remember(uiState.debts, selectedKind, uiState.todayIso) {
        uiState.debts.count {
            it.kind == selectedKind && DebtCalculator.displayStatus(it, uiState.todayIso) == DebtDisplayStatus.OVERDUE
        }
    }

    AnimatedContent(
        targetState = selectedDebt,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
            }
        },
        label = "debt_list_detail_switch",
        modifier = modifier.fillMaxSize()
    ) { detailRecord ->
        if (detailRecord != null) {
            DebtDetailContent(
                debt = detailRecord,
                todayIso = uiState.todayIso,
                reduceMotion = reduceMotion,
                onBack = { selectedDebtId = null },
                onEdit = {
                    editingDebt = detailRecord
                    showDebtSheet = true
                },
                onDelete = { deletingDebt = detailRecord },
                onRecordPayment = {
                    editingPayment = null
                    showPaymentDialogFor = detailRecord
                },
                onEditPayment = { payment ->
                    editingPayment = payment
                    showPaymentDialogFor = detailRecord
                },
                onDeletePayment = { payment ->
                    onDeletePayment(detailRecord.id, payment.id)
                },
                onToggleBadStatus = {
                    val next = if (detailRecord.status == DebtStatus.BAD) DebtStatus.OPEN else DebtStatus.BAD
                    onSetDebtStatus(detailRecord.id, next)
                }
            )
        } else {
            DebtListContent(
                selectedKind = selectedKind,
                selectedFilter = selectedFilter,
                viewMode = uiState.settings.historyView,
                debts = filteredDebts,
                hasAnyOfKind = uiState.debts.any { it.kind == selectedKind },
                totalRemaining = totalRemaining,
                openCount = openCount,
                overdueCount = overdueCount,
                dueBadgeCount = uiState.dueDebtBadgeCount,
                todayIso = uiState.todayIso,
                reduceMotion = reduceMotion,
                onOpenMenu = onOpenMenu,
                onSelectKind = onSelectedKindChange,
                onSelectFilter = { selectedFilter = it },
                onViewModeChange = onViewModeChange,
                onOpenDetail = { selectedDebtId = it.id },
                onAddClick = {
                    editingDebt = null
                    showDebtSheet = true
                }
            )
        }
    }

    if (showDebtSheet) {
        DebtFormBottomSheet(
            editingDebt = editingDebt,
            initialKind = selectedKind,
            todayIso = uiState.todayIso,
            onDismiss = {
                showDebtSheet = false
                editingDebt = null
            },
            onSave = { existing, kind, person, total, createdAt, dueDate, note, recordAsTx ->
                onSaveDebt(existing, kind, person, total, createdAt, dueDate, note, recordAsTx)
                showDebtSheet = false
                editingDebt = null
            }
        )
    }

    showPaymentDialogFor?.let { targetDebt ->
        DebtPaymentDialog(
            debt = targetDebt,
            editingPayment = editingPayment,
            todayIso = uiState.todayIso,
            onDismiss = {
                showPaymentDialogFor = null
                editingPayment = null
            },
            onSave = { amount, dateIso, note ->
                val editing = editingPayment
                if (editing == null) {
                    onAddPayment(targetDebt.id, amount, dateIso, note)
                } else {
                    onUpdatePayment(targetDebt.id, editing.id, amount, dateIso, note)
                }
                showPaymentDialogFor = null
                editingPayment = null
            }
        )
    }

    deletingDebt?.let { target ->
        DeleteDebtDialog(
            debt = target,
            onDismiss = { deletingDebt = null },
            onConfirm = { deleteLinked ->
                onDeleteDebt(target.id, deleteLinked)
                if (selectedDebtId == target.id) {
                    selectedDebtId = null
                }
                deletingDebt = null
            }
        )
    }
}

@Composable
private fun DebtListContent(
    selectedKind: DebtKind,
    selectedFilter: DebtFilter,
    viewMode: HistoryViewMode,
    debts: List<DebtRecord>,
    hasAnyOfKind: Boolean,
    totalRemaining: Long,
    openCount: Int,
    overdueCount: Int,
    dueBadgeCount: Int,
    todayIso: String,
    reduceMotion: Boolean,
    onOpenMenu: () -> Unit,
    onSelectKind: (DebtKind) -> Unit,
    onSelectFilter: (DebtFilter) -> Unit,
    onViewModeChange: (HistoryViewMode) -> Unit,
    onOpenDetail: (DebtRecord) -> Unit,
    onAddClick: () -> Unit
) {
    val ledger = KasStabilThemeTokens.ledger

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            // App Bar Row with Sidebar Menu Button + List/Card Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SidebarMenuButton(
                    dueDebtBadgeCount = dueBadgeCount,
                    onClick = onOpenMenu
                )
                Text(
                    text = stringResource(R.string.debt_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                DebtViewToggle(currentMode = viewMode, onModeChange = onViewModeChange)
            }

            // Two Tabs: Hutang / Piutang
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
                        DebtKind.DEBT to stringResource(R.string.debt_tab_debt),
                        DebtKind.RECEIVABLE to stringResource(R.string.debt_tab_receivable)
                    ).forEach { (kind, label) ->
                        val selected = selectedKind == kind
                        Surface(
                            onClick = { onSelectKind(kind) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, ledger.hairline) else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("debt_tab_${kind.wireValue}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Total Remaining Card
            LedgerCard(
                borderColor = if (selectedKind == DebtKind.DEBT) {
                    ledger.expense.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (selectedKind == DebtKind.DEBT) R.string.debt_total_remaining_debt
                            else R.string.debt_total_remaining_receivable
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val totalText = CurrencyFormatter.formatRupiah(totalRemaining)
                    Text(
                        text = totalText,
                        style = MoneyHeroStyle.copy(
                            fontSize = if (totalText.length > 12) 26.sp else 32.sp,
                            lineHeight = if (totalText.length > 12) 32.sp else 38.sp
                        ),
                        color = if (selectedKind == DebtKind.DEBT) ledger.expense else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("debt_total_remaining_value")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.debt_summary_open_count, openCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (overdueCount > 0) {
                            Text(
                                text = stringResource(R.string.debt_summary_overdue_count, overdueCount),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ledger.expense
                            )
                        }
                    }
                    if (selectedKind == DebtKind.RECEIVABLE) {
                        Text(
                            text = stringResource(R.string.debt_receivable_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Filter chips: Semua / Belum lunas (default) / Lunas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    DebtFilter.OPEN to R.string.debt_filter_open,
                    DebtFilter.ALL to R.string.debt_filter_all,
                    DebtFilter.PAID to R.string.debt_filter_paid
                ).forEach { (filter, labelRes) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("debt_filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // List / Card animated switch
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    }
                },
                label = "debt_view_mode_anim",
                modifier = Modifier.weight(1f)
            ) { mode ->
                if (debts.isEmpty()) {
                    val emptyTitle = when {
                        hasAnyOfKind -> R.string.debt_empty_filter_title
                        selectedKind == DebtKind.DEBT -> R.string.debt_empty_debt_title
                        else -> R.string.debt_empty_receivable_title
                    }
                    val emptySub = when {
                        hasAnyOfKind -> R.string.debt_empty_filter_subtitle
                        selectedKind == DebtKind.DEBT -> R.string.debt_empty_debt_subtitle
                        else -> R.string.debt_empty_receivable_subtitle
                    }
                    EmptyLedgerState(
                        icon = Icons.Rounded.Handshake,
                        title = stringResource(emptyTitle),
                        subtitle = stringResource(emptySub),
                        action = {
                            Button(
                                onClick = onAddClick,
                                modifier = Modifier.testTag("debt_empty_add_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.debt_add_button))
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(if (mode == HistoryViewMode.LIST) 6.dp else 10.dp)
                    ) {
                        items(debts, key = { it.id }) { item ->
                            DebtItemBlock(
                                debt = item,
                                todayIso = todayIso,
                                compact = mode == HistoryViewMode.LIST,
                                reduceMotion = reduceMotion,
                                onClick = { onOpenDetail(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtViewToggle(
    currentMode: HistoryViewMode,
    onModeChange: (HistoryViewMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, KasStabilThemeTokens.ledger.hairline)
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            val isList = currentMode == HistoryViewMode.LIST
            IconButton(
                onClick = { onModeChange(HistoryViewMode.LIST) },
                modifier = Modifier.testTag("debt_mode_list")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    contentDescription = stringResource(R.string.view_mode_list),
                    tint = if (isList) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            val isCard = currentMode == HistoryViewMode.CARD
            IconButton(
                onClick = { onModeChange(HistoryViewMode.CARD) },
                modifier = Modifier.testTag("debt_mode_card")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewAgenda,
                    contentDescription = stringResource(R.string.view_mode_card),
                    tint = if (isCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DebtItemBlock(
    debt: DebtRecord,
    todayIso: String,
    compact: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val ledger = KasStabilThemeTokens.ledger
    val status = DebtCalculator.displayStatus(debt, todayIso)
    val animatedProgress by animateFloatAsState(
        targetValue = debt.progressFraction,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "debt_item_progress"
    )
    val progressColor = when (status) {
        DebtDisplayStatus.PAID -> ledger.income
        DebtDisplayStatus.OVERDUE -> ledger.expense
        DebtDisplayStatus.BAD -> ledger.warning
        DebtDisplayStatus.OPEN -> MaterialTheme.colorScheme.primary
    }

    LedgerCard(
        borderColor = if (status == DebtDisplayStatus.OVERDUE) {
            ledger.expense.copy(alpha = 0.55f)
        } else {
            ledger.hairline
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp)
                .testTag("debt_item_${debt.id}"),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = debt.person,
                        style = if (compact) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dueText = debt.dueDate?.let {
                        stringResource(R.string.debt_due_date_label, DateUtils.formatShortDate(it))
                    } ?: stringResource(R.string.debt_no_due_date)
                    Text(
                        text = dueText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == DebtDisplayStatus.OVERDUE) ledger.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatRupiah(debt.remainingAmount),
                        style = if (compact) {
                            MoneyBodyStyle.copy(fontWeight = FontWeight.Bold)
                        } else {
                            MoneyMediumStyle
                        },
                        color = progressColor,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    DebtStatusBadge(status = status)
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 5.dp else 7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun DebtStatusBadge(status: DebtDisplayStatus) {
    val ledger = KasStabilThemeTokens.ledger
    val (labelRes, bgColor, fgColor) = when (status) {
        DebtDisplayStatus.OPEN -> Triple(R.string.debt_status_open, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
        DebtDisplayStatus.OVERDUE -> Triple(R.string.debt_status_overdue, ledger.expenseContainer, ledger.expense)
        DebtDisplayStatus.PAID -> Triple(R.string.debt_status_paid, ledger.incomeContainer, ledger.income)
        DebtDisplayStatus.BAD -> Triple(R.string.debt_status_bad, ledger.warningContainer, ledger.warning)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DebtDetailContent(
    debt: DebtRecord,
    todayIso: String,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRecordPayment: () -> Unit,
    onEditPayment: (DebtPayment) -> Unit,
    onDeletePayment: (DebtPayment) -> Unit,
    onToggleBadStatus: () -> Unit
) {
    val ledger = KasStabilThemeTokens.ledger
    val status = DebtCalculator.displayStatus(debt, todayIso)
    val isPaid = status == DebtDisplayStatus.PAID
    val badgeScale by animateFloatAsState(
        targetValue = if (isPaid) 1.05f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 300f, dampingRatio = 0.6f),
        label = "debt_paid_scale"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = debt.progressFraction,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 260f, dampingRatio = 0.85f),
        label = "debt_detail_progress"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("debt_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.debt_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("debt_detail_edit")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("debt_detail_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = ledger.expense,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Summary Card
            item {
                LedgerCard(
                    borderColor = if (isPaid) ledger.income.copy(alpha = 0.45f)
                    else if (status == DebtDisplayStatus.OVERDUE) ledger.expense.copy(alpha = 0.55f)
                    else ledger.hairline
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        if (debt.kind == DebtKind.DEBT) R.string.debt_tab_debt
                                        else R.string.debt_tab_receivable
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = debt.person,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(modifier = Modifier.scale(badgeScale)) {
                                DebtStatusBadge(status = status)
                            }
                        }

                        if (isPaid) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ledger.incomeContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ledger.income,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.debt_paid_banner),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ledger.income
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DetailAmountCol(
                                label = stringResource(R.string.debt_summary_total),
                                amount = debt.totalAmount,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            DetailAmountCol(
                                label = stringResource(R.string.debt_summary_paid),
                                amount = debt.paidAmount,
                                color = ledger.income
                            )
                            DetailAmountCol(
                                label = stringResource(R.string.debt_summary_remaining),
                                amount = debt.remainingAmount,
                                color = if (status == DebtDisplayStatus.OVERDUE) ledger.expense else MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (isPaid) ledger.income else if (status == DebtDisplayStatus.OVERDUE) ledger.expense else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )

                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

                        Text(
                            text = stringResource(R.string.debt_created_label, DateUtils.formatShortDate(debt.createdAt)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = debt.dueDate?.let {
                                stringResource(R.string.debt_due_date_label, DateUtils.formatShortDate(it))
                            } ?: stringResource(R.string.debt_no_due_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (status == DebtDisplayStatus.OVERDUE) ledger.expense else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (debt.note.isNotBlank()) {
                            Text(
                                text = debt.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Primary Action Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (debt.remainingAmount > 0L) {
                        Button(
                            onClick = onRecordPayment,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("debt_record_payment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.debt_record_payment))
                        }
                    }

                    if (debt.kind == DebtKind.RECEIVABLE && !isPaid) {
                        OutlinedButton(
                            onClick = onToggleBadStatus,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("debt_toggle_bad_button")
                        ) {
                            Icon(
                                imageVector = if (debt.status == DebtStatus.BAD) Icons.Rounded.Restore else Icons.Rounded.ReportProblem,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (debt.status == DebtStatus.BAD) MaterialTheme.colorScheme.primary else ledger.warning
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (debt.status == DebtStatus.BAD) R.string.debt_reopen_status
                                    else R.string.debt_mark_bad
                                ),
                                color = if (debt.status == DebtStatus.BAD) MaterialTheme.colorScheme.primary else ledger.warning
                            )
                        }
                    }
                }
            }

            // Payment History
            item {
                Text(
                    text = stringResource(R.string.debt_detail_payments_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (debt.payments.isEmpty()) {
                item {
                    LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Text(
                            text = stringResource(R.string.debt_detail_no_payments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            } else {
                items(debt.payments.sortedByDescending { it.date }, key = { it.id }) { payment ->
                    LedgerCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = CurrencyFormatter.formatRupiah(payment.amount),
                                    style = MoneyMediumStyle,
                                    color = ledger.income
                                )
                                Text(
                                    text = DateUtils.formatShortDate(payment.date),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (payment.note.isNotBlank()) {
                                    Text(
                                        text = payment.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (payment.transactionId == null) {
                                    Text(
                                        text = stringResource(R.string.debt_linked_tx_missing_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ledger.warning
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onEditPayment(payment) },
                                modifier = Modifier.testTag("edit_payment_${payment.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.action_edit),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeletePayment(payment) },
                                modifier = Modifier.testTag("delete_payment_${payment.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    modifier = Modifier.size(18.dp),
                                    tint = ledger.expense
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailAmountCol(
    label: String,
    amount: Long,
    color: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = CurrencyFormatter.formatRupiah(amount),
            style = MoneyBodyStyle.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
