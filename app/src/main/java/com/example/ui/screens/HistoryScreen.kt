package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.BudgetCalculator
import com.example.domain.model.DailyGroup
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.PeriodFilter
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.KasStabilUiState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.PeriodSelectorBar
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle

@Composable
fun HistoryScreen(
    uiState: KasStabilUiState,
    onOpenMenu: () -> Unit,
    onPeriodSelected: (PeriodFilter) -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onViewModeChange: (HistoryViewMode) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val uncategorized = stringResource(R.string.history_uncategorized)
    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy({ it.id }, { it.name })
    }

    val periodRange = remember(uiState.historyPeriod, uiState.historyAnchorDate) {
        BudgetCalculator.periodRange(uiState.historyPeriod, uiState.historyAnchorDate)
    }

    val periodLabel = remember(uiState.historyPeriod, uiState.historyAnchorDate, uiState.todayIso, periodRange) {
        when (uiState.historyPeriod) {
            PeriodFilter.DAILY -> DateUtils.formatDayHeader(uiState.historyAnchorDate, uiState.todayIso)
            PeriodFilter.WEEKLY -> DateUtils.formatDateRange(periodRange.first, periodRange.second)
            PeriodFilter.MONTHLY -> DateUtils.formatMonthYear(uiState.historyAnchorDate)
        }
    }

    val filteredTransactions = remember(
        uiState.transactions,
        periodRange,
        uiState.historySearchQuery,
        categoryMap,
        uncategorized
    ) {
        val q = uiState.historySearchQuery.trim().lowercase()
        uiState.transactions.filter { tx ->
            if (tx.date !in periodRange.first..periodRange.second) return@filter false
            if (q.isEmpty()) return@filter true
            val catName = tx.categoryId?.let { categoryMap[it] } ?: uncategorized
            tx.note.lowercase().contains(q) || catName.lowercase().contains(q)
        }
    }

    val dailyGroups = remember(filteredTransactions) {
        BudgetCalculator.groupTransactionsByDay(filteredTransactions)
    }

    val periodIn = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val periodOut = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    val ledger = KasStabilThemeTokens.ledger

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Header + View Mode Toggle (List vs Card)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SidebarMenuButton(
                    dueDebtBadgeCount = uiState.dueDebtBadgeCount,
                    onClick = onOpenMenu
                )
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                HistoryViewToggle(
                    currentMode = uiState.settings.historyView,
                    onModeChange = onViewModeChange
                )
            }

            PeriodSelectorBar(
                selectedPeriod = uiState.historyPeriod,
                periodLabel = periodLabel,
                onPeriodSelected = onPeriodSelected,
                onPrevPeriod = onPrevPeriod,
                onNextPeriod = onNextPeriod
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Search bar
            OutlinedTextField(
                value = uiState.historySearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.history_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = if (uiState.historySearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ledger.hairline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            // Period summary strip
            if (dailyGroups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniTotalColumn(
                            label = stringResource(R.string.history_day_in),
                            amount = periodIn,
                            color = ledger.income
                        )
                        MiniTotalColumn(
                            label = stringResource(R.string.history_day_out),
                            amount = periodOut,
                            color = ledger.expense
                        )
                        MiniTotalColumn(
                            label = stringResource(R.string.history_day_net),
                            amount = periodIn - periodOut,
                            signed = true,
                            color = if (periodIn - periodOut >= 0L) ledger.income else ledger.expense
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Animated List / Card content switch
            AnimatedContent(
                targetState = uiState.settings.historyView,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                },
                label = "history_view_mode_anim",
                modifier = Modifier.weight(1f)
            ) { mode ->
                if (dailyGroups.isEmpty()) {
                    val isSearching = uiState.historySearchQuery.isNotBlank()
                    EmptyLedgerState(
                        icon = if (isSearching) Icons.Rounded.Search else Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(
                            if (isSearching) R.string.history_search_empty_title else R.string.history_empty_title
                        ),
                        subtitle = stringResource(
                            if (isSearching) R.string.history_search_empty_subtitle else R.string.history_empty_subtitle
                        )
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(dailyGroups, key = { it.date }) { group ->
                            when (mode) {
                                HistoryViewMode.LIST -> DailyLedgerListBlock(
                                    group = group,
                                    todayIso = uiState.todayIso,
                                    categoryMap = categoryMap,
                                    uncategorized = uncategorized,
                                    onEdit = onEditTransaction,
                                    onDelete = onDeleteTransaction
                                )
                                HistoryViewMode.CARD -> DailyLedgerCardBlock(
                                    group = group,
                                    todayIso = uiState.todayIso,
                                    categoryMap = categoryMap,
                                    uncategorized = uncategorized,
                                    onEdit = onEditTransaction,
                                    onDelete = onDeleteTransaction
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
private fun HistoryViewToggle(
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
            Surface(
                onClick = { onModeChange(HistoryViewMode.LIST) },
                shape = RoundedCornerShape(8.dp),
                color = if (isList) MaterialTheme.colorScheme.surface else Color.Transparent,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("history_mode_list")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = stringResource(R.string.view_mode_list),
                        tint = if (isList) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.view_mode_list),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isList) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val isCard = currentMode == HistoryViewMode.CARD
            Surface(
                onClick = { onModeChange(HistoryViewMode.CARD) },
                shape = RoundedCornerShape(8.dp),
                color = if (isCard) MaterialTheme.colorScheme.surface else Color.Transparent,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("history_mode_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewAgenda,
                        contentDescription = stringResource(R.string.view_mode_card),
                        tint = if (isCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.view_mode_card),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyLedgerListBlock(
    group: DailyGroup,
    todayIso: String,
    categoryMap: Map<String, String>,
    uncategorized: String,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    val ledger = KasStabilThemeTokens.ledger
    LedgerCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Day Header Row
            DayHeaderSummary(
                dateIso = group.date,
                todayIso = todayIso,
                totalIn = group.totalIncome,
                totalOut = group.totalExpense,
                net = group.net,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
            HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

            // Compact ledger table column labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.history_col_category),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.history_col_amount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = ledger.hairline, thickness = 0.5.dp)

            group.transactions.forEachIndexed { idx, tx ->
                val isIncome = tx.type == TransactionType.INCOME
                val catName = tx.categoryId?.let { categoryMap[it] } ?: uncategorized
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(tx) }
                        .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isIncome) ledger.income else ledger.expense)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = catName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (tx.note.isNotBlank()) {
                            Text(
                                text = tx.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (tx.debtId != null) {
                            Text(
                                text = stringResource(R.string.history_linked_debt_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = CurrencyFormatter.formatSignedRupiah(if (isIncome) tx.amount else -tx.amount),
                        style = MoneyBodyStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isIncome) ledger.income else ledger.expense,
                        maxLines = 1
                    )
                    IconButton(
                        onClick = { onDelete(tx) },
                        modifier = Modifier.testTag("delete_tx_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < group.transactions.lastIndex) {
                    HorizontalDivider(
                        color = ledger.hairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 25.dp, end = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyLedgerCardBlock(
    group: DailyGroup,
    todayIso: String,
    categoryMap: Map<String, String>,
    uncategorized: String,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    val ledger = KasStabilThemeTokens.ledger
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DayHeaderSummary(
            dateIso = group.date,
            todayIso = todayIso,
            totalIn = group.totalIncome,
            totalOut = group.totalExpense,
            net = group.net,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        group.transactions.forEach { tx ->
            val isIncome = tx.type == TransactionType.INCOME
            val catName = tx.categoryId?.let { categoryMap[it] } ?: uncategorized
            LedgerCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isIncome) ledger.incomeContainer else ledger.expenseContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = stringResource(
                                    if (isIncome) R.string.icon_desc_income else R.string.icon_desc_expense
                                ),
                                tint = if (isIncome) ledger.income else ledger.expense,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (tx.note.isNotBlank()) tx.note else catName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (tx.debtId != null) {
                                    "$catName · ${stringResource(R.string.history_linked_debt_badge)}"
                                } else {
                                    catName
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (tx.debtId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = CurrencyFormatter.formatSignedRupiah(if (isIncome) tx.amount else -tx.amount),
                            style = MoneyMediumStyle,
                            color = if (isIncome) ledger.income else ledger.expense,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onEdit(tx) },
                            modifier = Modifier.testTag("edit_tx_${tx.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDelete(tx) },
                            modifier = Modifier.testTag("delete_card_tx_${tx.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = ledger.expense,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeaderSummary(
    dateIso: String,
    todayIso: String,
    totalIn: Long,
    totalOut: Long,
    net: Long,
    modifier: Modifier = Modifier
) {
    val ledger = KasStabilThemeTokens.ledger
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DateUtils.formatDayHeader(dateIso, todayIso),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = CurrencyFormatter.formatSignedRupiah(net),
                style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                color = if (net >= 0L) ledger.income else ledger.expense
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "${stringResource(R.string.history_day_in)}: ${CurrencyFormatter.formatRupiah(totalIn)}",
                style = MaterialTheme.typography.bodySmall,
                color = ledger.income
            )
            Text(
                text = "${stringResource(R.string.history_day_out)}: ${CurrencyFormatter.formatRupiah(totalOut)}",
                style = MaterialTheme.typography.bodySmall,
                color = ledger.expense
            )
        }
    }
}

@Composable
private fun MiniTotalColumn(
    label: String,
    amount: Long,
    color: Color,
    signed: Boolean = false
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (signed) CurrencyFormatter.formatSignedRupiah(amount) else CurrencyFormatter.formatRupiah(amount),
            style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1
        )
    }
}
