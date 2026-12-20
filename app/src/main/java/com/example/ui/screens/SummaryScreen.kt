package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.BudgetCalculator
import com.example.domain.model.DayTrendPoint
import com.example.domain.model.PeriodFilter
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.KasStabilUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.PeriodSelectorBar
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle

private enum class ChartMode { BAR, LINE }

@Composable
fun SummaryScreen(
    uiState: KasStabilUiState,
    onOpenMenu: () -> Unit,
    onPeriodSelected: (PeriodFilter) -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uncategorized = stringResource(R.string.history_uncategorized)
    val periodRange = remember(uiState.summaryPeriod, uiState.summaryAnchorDate) {
        BudgetCalculator.periodRange(uiState.summaryPeriod, uiState.summaryAnchorDate)
    }
    val periodLabel = remember(uiState.summaryPeriod, uiState.summaryAnchorDate, uiState.todayIso, periodRange) {
        when (uiState.summaryPeriod) {
            PeriodFilter.DAILY -> DateUtils.formatDayHeader(uiState.summaryAnchorDate, uiState.todayIso)
            PeriodFilter.WEEKLY -> DateUtils.formatDateRange(periodRange.first, periodRange.second)
            PeriodFilter.MONTHLY -> DateUtils.formatMonthYear(uiState.summaryAnchorDate)
        }
    }

    val stats = remember(
        uiState.transactions,
        uiState.categories,
        uiState.settings.initialBalance,
        uiState.summaryPeriod,
        uiState.summaryAnchorDate,
        uiState.todayIso,
        uncategorized
    ) {
        BudgetCalculator.computeSummaryStats(
            allTransactions = uiState.transactions,
            categories = uiState.categories,
            initialBalance = uiState.settings.initialBalance,
            period = uiState.summaryPeriod,
            anchorDateIso = uiState.summaryAnchorDate,
            todayIso = uiState.todayIso,
            uncategorizedLabel = uncategorized
        )
    }

    var chartMode by remember { mutableStateOf(ChartMode.BAR) }
    val chartProgress = remember { Animatable(0f) }
    LaunchedEffect(uiState.summaryPeriod, uiState.summaryAnchorDate, chartMode, uiState.transactions.size) {
        chartProgress.snapTo(0f)
        chartProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    val ledger = KasStabilThemeTokens.ledger

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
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
                        text = stringResource(R.string.summary_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                PeriodSelectorBar(
                    selectedPeriod = uiState.summaryPeriod,
                    periodLabel = periodLabel,
                    onPeriodSelected = onPeriodSelected,
                    onPrevPeriod = onPrevPeriod,
                    onNextPeriod = onNextPeriod
                )
            }

            // Period Totals Card
            item {
                LedgerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_income_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatRupiah(stats.totalIncome),
                                    style = MoneyMediumStyle,
                                    color = ledger.income,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_expense_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatRupiah(stats.totalExpense),
                                    style = MoneyMediumStyle,
                                    color = ledger.expense,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.summary_net_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatSignedRupiah(stats.net),
                                    style = MoneyBodyStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (stats.net >= 0L) ledger.income else ledger.expense
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.summary_period_balance),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatRupiah(stats.periodEndBalance),
                                    style = MoneyBodyStyle.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Rolling 7d & 30d Income Averages
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LedgerCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.summary_avg_7d),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = CurrencyFormatter.formatRupiah(stats.avgIncome7Days),
                                style = MoneyMediumStyle.copy(fontSize = 16.sp),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("summary_avg_7d_value")
                            )
                        }
                    }
                    LedgerCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.summary_avg_30d),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = CurrencyFormatter.formatRupiah(stats.avgIncome30Days),
                                style = MoneyMediumStyle.copy(fontSize = 16.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("summary_avg_30d_value")
                            )
                        }
                    }
                }
            }

            // Trend Chart Card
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.summary_trend_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        when (uiState.summaryPeriod) {
                                            PeriodFilter.DAILY -> R.string.summary_trend_subtitle_daily
                                            PeriodFilter.WEEKLY -> R.string.summary_trend_subtitle_weekly
                                            PeriodFilter.MONTHLY -> R.string.summary_trend_subtitle_monthly
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Bar / Line toggle
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(modifier = Modifier.padding(2.dp)) {
                                    Surface(
                                        onClick = { chartMode = ChartMode.BAR },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (chartMode == ChartMode.BAR) MaterialTheme.colorScheme.surface else Color.Transparent,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("chart_mode_bar")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.BarChart,
                                                contentDescription = stringResource(R.string.summary_chart_mode_bar),
                                                tint = if (chartMode == ChartMode.BAR) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { chartMode = ChartMode.LINE },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (chartMode == ChartMode.LINE) MaterialTheme.colorScheme.surface else Color.Transparent,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("chart_mode_line")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                                contentDescription = stringResource(R.string.summary_chart_mode_line),
                                                tint = if (chartMode == ChartMode.LINE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Legend
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LegendDot(label = stringResource(R.string.home_income_label), color = ledger.income)
                            LegendDot(label = stringResource(R.string.home_expense_label), color = ledger.expense)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val hasData = stats.trendPoints.any { it.income > 0L || it.expense > 0L }
                        if (!hasData) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.summary_chart_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val maxVal = remember(stats.trendPoints) {
                                stats.trendPoints.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1L)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier
                                        .height(160.dp)
                                        .padding(end = 6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = CurrencyFormatter.formatCompactRupiah(maxVal),
                                        style = MoneySmallStyle.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatCompactRupiah(maxVal / 2),
                                        style = MoneySmallStyle.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "0",
                                        style = MoneySmallStyle.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                TrendCanvasChart(
                                    points = stats.trendPoints,
                                    maxVal = maxVal,
                                    progress = chartProgress.value,
                                    isBarMode = chartMode == ChartMode.BAR,
                                    incomeColor = ledger.income,
                                    expenseColor = ledger.expense,
                                    gridColor = ledger.hairline,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(160.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 38.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DateUtils.formatTinyDay(stats.trendPoints.first().date),
                                    style = MoneySmallStyle.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (stats.trendPoints.size > 2) {
                                    Text(
                                        text = DateUtils.formatTinyDay(stats.trendPoints[stats.trendPoints.size / 2].date),
                                        style = MoneySmallStyle.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = DateUtils.formatTinyDay(stats.trendPoints.last().date),
                                    style = MoneySmallStyle.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Peak vs Quiet day highlights
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HighlightBox(
                                label = stringResource(R.string.summary_peak_day),
                                value = stats.peakIncomeDay?.let { CurrencyFormatter.formatRupiah(it.income) } ?: "-",
                                sub = stats.peakIncomeDay?.let { DateUtils.formatShortDate(it.date) } ?: "",
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                color = ledger.income,
                                modifier = Modifier.weight(1f)
                            )
                            HighlightBox(
                                label = stringResource(R.string.summary_quiet_day),
                                value = stats.quietIncomeDay?.let { CurrencyFormatter.formatRupiah(it.income) } ?: "-",
                                sub = stats.quietIncomeDay?.let { DateUtils.formatShortDate(it.date) } ?: "",
                                icon = Icons.AutoMirrored.Rounded.TrendingDown,
                                color = ledger.warning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${stringResource(R.string.summary_no_income_days)}: ${stringResource(R.string.summary_days_count, stats.zeroIncomeDays)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expense Breakdown by Category
            item {
                LedgerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.summary_category_breakdown),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (stats.expenseBreakdown.isEmpty()) {
                            Text(
                                text = stringResource(R.string.summary_category_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            stats.expenseBreakdown.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = item.categoryName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = CurrencyFormatter.formatRupiah(item.amount),
                                            style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { item.fraction.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = ledger.expense,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round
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
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HighlightBox(
    label: String,
    value: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, KasStabilThemeTokens.ledger.hairline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MoneyBodyStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TrendCanvasChart(
    points: List<DayTrendPoint>,
    maxVal: Long,
    progress: Float,
    isBarMode: Boolean,
    incomeColor: Color,
    expenseColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padBottom = 4.dp.toPx()
        val usableH = (h - padBottom).coerceAtLeast(1f)

        // Subtle horizontal grid lines
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = usableH * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val count = points.size.coerceAtLeast(1)
        if (isBarMode) {
            val slotW = w / count.toFloat()
            val pairGap = (slotW * 0.08f).coerceAtMost(4.dp.toPx())
            val barW = ((slotW * 0.68f) / 2f).coerceAtLeast(2.dp.toPx()).coerceAtMost(14.dp.toPx())

            points.forEachIndexed { i, pt ->
                val centerX = slotW * i + slotW / 2f
                val inH = (pt.income.toFloat() / maxVal.toFloat()) * usableH * progress
                val exH = (pt.expense.toFloat() / maxVal.toFloat()) * usableH * progress
                val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

                if (inH > 0f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barW - pairGap / 2f, usableH - inH),
                        size = Size(barW, inH),
                        cornerRadius = radius
                    )
                }
                if (exH > 0f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + pairGap / 2f, usableH - exH),
                        size = Size(barW, exH),
                        cornerRadius = radius
                    )
                }
            }
        } else {
            val incomePath = Path()
            val expensePath = Path()
            val visibleCount = (points.size * progress).toInt().coerceAtLeast(if (points.isNotEmpty()) 1 else 0)
            val stepX = if (points.size <= 1) 0f else w / (points.size - 1).toFloat()

            for (i in 0 until visibleCount.coerceAtMost(points.size)) {
                val x = if (points.size == 1) w / 2f else stepX * i
                val inY = usableH - (points[i].income.toFloat() / maxVal.toFloat()) * usableH
                val exY = usableH - (points[i].expense.toFloat() / maxVal.toFloat()) * usableH
                if (i == 0) {
                    incomePath.moveTo(x, inY)
                    expensePath.moveTo(x, exY)
                } else {
                    incomePath.lineTo(x, inY)
                    expensePath.lineTo(x, exY)
                }
            }

            drawPath(
                path = incomePath,
                color = incomeColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = expensePath,
                color = expenseColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Render visible points so single-day data and sparse trends remain clear
            val dotRadius = if (points.size <= 10) 3.5.dp.toPx() else 2.dp.toPx()
            for (i in 0 until visibleCount.coerceAtMost(points.size)) {
                val x = if (points.size == 1) w / 2f else stepX * i
                val inY = usableH - (points[i].income.toFloat() / maxVal.toFloat()) * usableH
                val exY = usableH - (points[i].expense.toFloat() / maxVal.toFloat()) * usableH
                if (points[i].income > 0L || points.size == 1) {
                    drawCircle(color = incomeColor, radius = dotRadius, center = Offset(x, inY))
                }
                if (points[i].expense > 0L || points.size == 1) {
                    drawCircle(color = expenseColor, radius = dotRadius, center = Offset(x, exY))
                }
            }
        }
    }
}
