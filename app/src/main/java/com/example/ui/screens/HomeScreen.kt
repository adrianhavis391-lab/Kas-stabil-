package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.KasStabilUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.util.rememberReduceMotion
import com.example.ui.util.rememberReduceMotion

@Composable
fun HomeScreen(
    uiState: KasStabilUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onGoToHistory: () -> Unit,
    onGoToDebts: () -> Unit,
    onGoToFixedCosts: () -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.snapshot
    val ledger = KasStabilThemeTokens.ledger
    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy({ it.id }, { it.name })
    }
    val recentTransactions = remember(uiState.transactions) {
        uiState.transactions
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
            .take(5)
    }
    val reduceMotion = rememberReduceMotion()
    val animatedBufferProgress by animateFloatAsState(
        targetValue = snapshot.bufferProgressFraction,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 260f, dampingRatio = 0.85f),
        label = "home_buffer_progress"
    )
    val showStarterGuide = uiState.transactions.isEmpty() &&
        uiState.fixedCosts.isEmpty() &&
        uiState.settings.initialBalance == 0L

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SidebarMenuButton(
                        dueDebtBadgeCount = uiState.dueDebtBadgeCount,
                        onClick = onOpenMenu
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = DateUtils.formatDayHeader(uiState.todayIso, uiState.todayIso),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.settings_theme_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Hero Card: Jatah Aman Hari Ini
            item {
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = stringResource(R.string.home_safe_budget_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val safeBudgetText = CurrencyFormatter.formatRupiah(snapshot.safeBudgetToday)
                        Text(
                            text = safeBudgetText,
                            style = MoneyHeroStyle.copy(
                                fontSize = if (safeBudgetText.length > 12) 28.sp else 36.sp,
                                lineHeight = if (safeBudgetText.length > 12) 34.sp else 42.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_safe_budget_value")
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = stringResource(R.string.home_safe_budget_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (snapshot.isLimitedData) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ledger.warningContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = ledger.warning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.home_limited_data_badge),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ledger.warning
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.home_limited_data_detail,
                                                snapshot.recordedDaysCount
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ledger.warning.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        if (snapshot.isCappedByBalance && snapshot.rawSafeBudget > 0L) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.home_capped_by_balance_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = ledger.warning
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_balance_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = CurrencyFormatter.formatRupiah(snapshot.currentBalance),
                                    style = MoneyMediumStyle,
                                    color = if (snapshot.currentBalance < 0L) ledger.expense else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("home_current_balance_value")
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.home_runway_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val runwayText = if (snapshot.runwayDays == null) {
                                    stringResource(R.string.home_runway_empty)
                                } else {
                                    stringResource(R.string.home_runway_value, snapshot.runwayDays.toString())
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = runwayText,
                                        style = MoneyMediumStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("home_runway_value")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Today's Income & Expense Summary
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_today_summary_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TodayStatTile(
                            label = stringResource(R.string.home_income_label),
                            amount = snapshot.todayIncome,
                            icon = Icons.Rounded.ArrowDownward,
                            accent = ledger.income,
                            accentContainer = ledger.incomeContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TodayStatTile(
                            label = stringResource(R.string.home_expense_label),
                            amount = snapshot.todayExpense,
                            icon = Icons.Rounded.ArrowUpward,
                            accent = ledger.expense,
                            accentContainer = ledger.expenseContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Debt & Receivable compact summary linked to Debts screen
            if (snapshot.debtDueNext7Days > 0L || snapshot.totalOpenReceivables > 0L || uiState.dueDebtBadgeCount > 0) {
                item {
                    LedgerCard(
                        borderColor = if (snapshot.debtDueNext7Days > 0L || uiState.dueDebtBadgeCount > 0) {
                            ledger.expense.copy(alpha = 0.25f)
                        } else {
                            ledger.hairline
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onGoToDebts)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("home_debt_summary_card"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.home_debt_due_7d_label,
                                        CurrencyFormatter.formatRupiah(snapshot.debtDueNext7Days)
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (snapshot.debtDueNext7Days > 0L) ledger.expense else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = stringResource(R.string.nav_debts),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (snapshot.totalOpenReceivables > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.home_receivable_info_label,
                                        CurrencyFormatter.formatRupiah(snapshot.totalOpenReceivables)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Starter Guide (shown only when app is brand new & empty)
            if (showStarterGuide) {
                item {
                    LedgerCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_guide_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = stringResource(R.string.home_guide_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            GuideStepRow(
                                number = "1",
                                text = stringResource(R.string.home_guide_step_balance),
                                onClick = onGoToSettings
                            )
                            GuideStepRow(
                                number = "2",
                                text = stringResource(R.string.home_guide_step_fixed),
                                onClick = onGoToFixedCosts
                            )
                            GuideStepRow(
                                number = "3",
                                text = stringResource(R.string.home_guide_step_tx),
                                onClick = onOpenAddTransaction
                            )
                        }
                    }
                }
            }

            // Transparent Daily Formula Breakdown
            item {
                LedgerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_daily_formula_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FormulaRow(
                            label = stringResource(R.string.home_est_income_label),
                            value = CurrencyFormatter.formatRupiah(snapshot.estimatedDailyIncome),
                            valueColor = ledger.income
                        )
                        FormulaRow(
                            label = stringResource(R.string.home_daily_fixed_label),
                            value = "−" + CurrencyFormatter.formatRupiah(snapshot.dailyFixedCost),
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FormulaRow(
                            label = stringResource(R.string.home_daily_buffer_label, snapshot.bufferPercent),
                            value = "−" + CurrencyFormatter.formatRupiah(snapshot.bufferContribution),
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (snapshot.dailyDebtContribution > 0L) {
                            FormulaRow(
                                label = stringResource(R.string.home_daily_debt_label),
                                value = "−" + CurrencyFormatter.formatRupiah(snapshot.dailyDebtContribution),
                                valueColor = ledger.expense
                            )
                        }
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)
                        FormulaRow(
                            label = stringResource(R.string.home_safe_budget_label),
                            value = CurrencyFormatter.formatRupiah(snapshot.safeBudgetToday),
                            valueColor = MaterialTheme.colorScheme.primary,
                            emphasize = true
                        )
                    }
                }
            }

            // Buffer Progress Snapshot Card
            item {
                LedgerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.home_buffer_card_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = onGoToFixedCosts,
                                modifier = Modifier.testTag("home_manage_buffer_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.home_buffer_manage),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.home_buffer_progress_label,
                                snapshot.bufferTargetDays
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { animatedBufferProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val statusText = when {
                            snapshot.bufferTargetAmount <= 0L -> stringResource(R.string.buffer_status_no_burn)
                            snapshot.bufferShortfall == 0L -> stringResource(R.string.buffer_status_reached)
                            else -> stringResource(
                                R.string.buffer_status_need_more,
                                CurrencyFormatter.formatRupiah(snapshot.bufferShortfall)
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (snapshot.bufferTargetAmount > 0L && snapshot.bufferShortfall == 0L) {
                                ledger.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Recent Transactions
            if (recentTransactions.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = stringResource(R.string.home_recent_title),
                        trailing = {
                            TextButton(onClick = onGoToHistory) {
                                Text(
                                    text = stringResource(R.string.home_see_all),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    )
                }

                item {
                    LedgerCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            recentTransactions.forEachIndexed { index, tx ->
                                val isIncome = tx.type == TransactionType.INCOME
                                val catName = tx.categoryId?.let { categoryMap[it] }
                                    ?: stringResource(R.string.history_uncategorized)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditTransaction(tx) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (isIncome) ledger.incomeContainer else ledger.expenseContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            tint = if (isIncome) ledger.income else ledger.expense,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (tx.note.isNotBlank()) tx.note else catName,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$catName · ${DateUtils.formatShortDate(tx.date)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = CurrencyFormatter.formatSignedRupiah(
                                            if (isIncome) tx.amount else -tx.amount
                                        ),
                                        style = MoneyBodyStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isIncome) ledger.income else ledger.expense,
                                        maxLines = 1
                                    )
                                }
                                if (index < recentTransactions.lastIndex) {
                                    HorizontalDivider(
                                        color = ledger.hairline,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 14.dp)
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

@Composable
private fun TodayStatTile(
    label: String,
    amount: Long,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    accentContainer: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = CurrencyFormatter.formatRupiah(amount),
                style = MoneyMediumStyle.copy(fontSize = 16.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuideStepRow(
    number: String,
    text: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, KasStabilThemeTokens.ledger.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun FormulaRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    emphasize: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (emphasize) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MoneyBodyStyle.copy(
                fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}
