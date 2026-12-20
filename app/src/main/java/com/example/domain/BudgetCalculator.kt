package com.example.domain

import com.example.domain.model.AppSettings
import com.example.domain.model.BudgetSnapshot
import com.example.domain.model.Category
import com.example.domain.model.CategoryBreakdownItem
import com.example.domain.model.DailyGroup
import com.example.domain.model.DayTrendPoint
import com.example.domain.model.DebtRecord
import com.example.domain.model.FixedCost
import com.example.domain.model.PeriodFilter
import com.example.domain.model.SummaryStats
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Pure calculation engine for Kas Stabil.
 * All monetary outputs are rounded whole Rupiah (Long) with zero Android dependencies
 * so formulas are easy to inspect, change, and unit test.
 */
object BudgetCalculator {

    const val INCOME_WINDOW_DAYS = 30
    const val SHORT_WINDOW_DAYS = 7
    const val MIN_DAYS_FOR_STABLE_ESTIMATE = 7

    /**
     * iuranHarian = totalPosTetapBulanan / jumlahHariBulanIni
     */
    fun calculateDailyFixedCost(totalMonthlyFixedCost: Long, daysInMonth: Int): Long {
        if (totalMonthlyFixedCost <= 0L || daysInMonth <= 0) return 0L
        return (totalMonthlyFixedCost.toDouble() / daysInMonth.toDouble()).roundToLong()
    }

    /**
     * estimasiIncome = total income 30 hari terakhir / 30 (hari tanpa income dihitung 0)
     */
    fun calculateEstimatedDailyIncome(totalIncomeLast30Days: Long): Long {
        if (totalIncomeLast30Days <= 0L) return 0L
        return (totalIncomeLast30Days.toDouble() / INCOME_WINDOW_DAYS.toDouble()).roundToLong()
    }

    /**
     * setoranBuffer = estimasiIncome * persenBuffer (default 10%)
     */
    fun calculateBufferContribution(estimatedDailyIncome: Long, bufferPercent: Int): Long {
        if (estimatedDailyIncome <= 0L || bufferPercent <= 0) return 0L
        val clampedPercent = bufferPercent.coerceIn(0, 100)
        return (estimatedDailyIncome.toDouble() * clampedPercent / 100.0).roundToLong()
    }

    /**
     * jatahAman = max(0, estimasiIncome - iuranHarian - setoranBuffer - iuranHutang),
     * lalu dibatasi tidak melebihi saldo saat ini (dan tidak negatif).
     */
    fun calculateRawSafeBudget(
        estimatedDailyIncome: Long,
        dailyFixedCost: Long,
        bufferContribution: Long,
        dailyDebtContribution: Long = 0L
    ): Long = max(0L, estimatedDailyIncome - dailyFixedCost - bufferContribution - max(0L, dailyDebtContribution))

    fun calculateSafeBudgetToday(
        estimatedDailyIncome: Long,
        dailyFixedCost: Long,
        bufferContribution: Long,
        currentBalance: Long,
        dailyDebtContribution: Long = 0L
    ): Long {
        val raw = calculateRawSafeBudget(
            estimatedDailyIncome = estimatedDailyIncome,
            dailyFixedCost = dailyFixedCost,
            bufferContribution = bufferContribution,
            dailyDebtContribution = dailyDebtContribution
        )
        return raw.coerceAtMost(max(0L, currentBalance))
    }

    /**
     * bertahanHari = saldo / (rataPengeluaran30Hari + iuranHarian)
     * Tanpa desimal; jika pembagi 0 (atau <= 0) kembalikan null agar UI menampilkan "-".
     */
    fun calculateRunwayDays(
        currentBalance: Long,
        avgDailyExpense30Days: Long,
        dailyFixedCost: Long
    ): Long? {
        val dailyBurn = avgDailyExpense30Days + dailyFixedCost
        if (dailyBurn <= 0L) return null
        if (currentBalance <= 0L) return 0L
        return currentBalance / dailyBurn
    }

    fun calculateBalance(transactions: List<Transaction>, initialBalance: Long = 0L): Long {
        var balance = initialBalance
        for (tx in transactions) {
            balance += if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount
        }
        return balance
    }

    fun calculateBalanceUpToDate(
        transactions: List<Transaction>,
        initialBalance: Long,
        endDateIso: String
    ): Long {
        var balance = initialBalance
        for (tx in transactions) {
            if (tx.date <= endDateIso) {
                balance += if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount
            }
        }
        return balance
    }

    fun computeSnapshot(
        transactions: List<Transaction>,
        fixedCosts: List<FixedCost>,
        settings: AppSettings,
        todayIso: String,
        debts: List<DebtRecord> = emptyList()
    ): BudgetSnapshot {
        val daysInMonth = DateUtils.daysInMonthForIso(todayIso)
        val totalMonthlyFixed = fixedCosts.sumOf { max(0L, it.monthlyAmount) }
        val dailyFixed = calculateDailyFixedCost(totalMonthlyFixed, daysInMonth)

        val windowStart = DateUtils.addDays(todayIso, -(INCOME_WINDOW_DAYS - 1).toLong())
        var income30 = 0L
        var expense30 = 0L
        var todayIncome = 0L
        var todayExpense = 0L
        val distinctDates = HashSet<String>()

        for (tx in transactions) {
            if (DateUtils.isValidIsoDate(tx.date)) {
                distinctDates.add(tx.date)
            }
            if (tx.date in windowStart..todayIso) {
                if (tx.type == TransactionType.INCOME) {
                    income30 += tx.amount
                } else {
                    expense30 += tx.amount
                }
            }
            if (tx.date == todayIso) {
                if (tx.type == TransactionType.INCOME) {
                    todayIncome += tx.amount
                } else {
                    todayExpense += tx.amount
                }
            }
        }

        val estimatedIncome = calculateEstimatedDailyIncome(income30)
        val avgExpense30 = if (expense30 <= 0L) 0L else {
            (expense30.toDouble() / INCOME_WINDOW_DAYS.toDouble()).roundToLong()
        }
        val bufferContribution = calculateBufferContribution(estimatedIncome, settings.bufferPercent)

        // Debt obligation: only open debts due today..today+7, divided by 7.
        // Receivables are strictly informational and never added to income or safe budget.
        val debtDue7Days = DebtCalculator.totalDebtDueNext7Days(debts, todayIso)
        val dailyDebt = DebtCalculator.calculateDailyDebtContribution(debtDue7Days)
        val totalOpenReceivables = DebtCalculator.totalOpenReceivables(debts)

        val currentBalance = calculateBalance(transactions, settings.initialBalance)
        val rawSafeBudget = calculateRawSafeBudget(
            estimatedDailyIncome = estimatedIncome,
            dailyFixedCost = dailyFixed,
            bufferContribution = bufferContribution,
            dailyDebtContribution = dailyDebt
        )
        val safeBudgetToday = calculateSafeBudgetToday(
            estimatedDailyIncome = estimatedIncome,
            dailyFixedCost = dailyFixed,
            bufferContribution = bufferContribution,
            currentBalance = currentBalance,
            dailyDebtContribution = dailyDebt
        )
        val isCappedByBalance = rawSafeBudget > safeBudgetToday
        val runwayDays = calculateRunwayDays(currentBalance, avgExpense30, dailyFixed)

        val dailyBurn = avgExpense30 + dailyFixed
        val targetDays = settings.bufferTargetDays.coerceAtLeast(1)
        val bufferTargetAmount = if (dailyBurn > 0L) dailyBurn * targetDays else 0L
        val bufferProgress = when {
            bufferTargetAmount <= 0L -> 0f
            currentBalance <= 0L -> 0f
            else -> (currentBalance.toFloat() / bufferTargetAmount.toFloat()).coerceIn(0f, 1f)
        }
        val bufferShortfall = if (bufferTargetAmount > 0L) {
            max(0L, bufferTargetAmount - max(0L, currentBalance))
        } else {
            0L
        }

        val recordedDays = distinctDates.size
        return BudgetSnapshot(
            todayIso = todayIso,
            daysInCurrentMonth = daysInMonth,
            totalMonthlyFixedCost = totalMonthlyFixed,
            dailyFixedCost = dailyFixed,
            totalIncomeLast30Days = income30,
            totalExpenseLast30Days = expense30,
            estimatedDailyIncome = estimatedIncome,
            avgDailyExpense30Days = avgExpense30,
            bufferPercent = settings.bufferPercent,
            bufferContribution = bufferContribution,
            bufferTargetDays = targetDays,
            bufferTargetAmount = bufferTargetAmount,
            bufferProgressFraction = bufferProgress,
            bufferShortfall = bufferShortfall,
            debtDueNext7Days = debtDue7Days,
            dailyDebtContribution = dailyDebt,
            totalOpenReceivables = totalOpenReceivables,
            rawSafeBudget = rawSafeBudget,
            safeBudgetToday = safeBudgetToday,
            isCappedByBalance = isCappedByBalance,
            currentBalance = currentBalance,
            runwayDays = runwayDays,
            todayIncome = todayIncome,
            todayExpense = todayExpense,
            todayNet = todayIncome - todayExpense,
            recordedDaysCount = recordedDays,
            isLimitedData = recordedDays < MIN_DAYS_FOR_STABLE_ESTIMATE
        )
    }

    fun periodRange(period: PeriodFilter, anchorDateIso: String): Pair<String, String> =
        when (period) {
            PeriodFilter.DAILY -> anchorDateIso to anchorDateIso
            PeriodFilter.WEEKLY -> DateUtils.weekStartIso(anchorDateIso) to DateUtils.weekEndIso(anchorDateIso)
            PeriodFilter.MONTHLY -> DateUtils.monthStartIso(anchorDateIso) to DateUtils.monthEndIso(anchorDateIso)
        }

    fun groupTransactionsByDay(transactions: List<Transaction>): List<DailyGroup> {
        return transactions
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                val sorted = list.sortedByDescending { it.createdAt }
                val totalIn = sorted.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                val totalOut = sorted.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                DailyGroup(
                    date = date,
                    transactions = sorted,
                    totalIncome = totalIn,
                    totalExpense = totalOut,
                    net = totalIn - totalOut
                )
            }
    }

    fun computeSummaryStats(
        allTransactions: List<Transaction>,
        categories: List<Category>,
        initialBalance: Long,
        period: PeriodFilter,
        anchorDateIso: String,
        todayIso: String,
        uncategorizedLabel: String = "Umum"
    ): SummaryStats {
        val (periodStart, periodEnd) = periodRange(period, anchorDateIso)
        val periodTransactions = allTransactions.filter { it.date in periodStart..periodEnd }
        val totalIncome = periodTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = periodTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val periodEndBalance = calculateBalanceUpToDate(allTransactions, initialBalance, periodEnd)

        val start7 = DateUtils.addDays(todayIso, -(SHORT_WINDOW_DAYS - 1).toLong())
        val start30 = DateUtils.addDays(todayIso, -(INCOME_WINDOW_DAYS - 1).toLong())
        val income7 = allTransactions
            .filter { it.type == TransactionType.INCOME && it.date in start7..todayIso }
            .sumOf { it.amount }
        val income30 = allTransactions
            .filter { it.type == TransactionType.INCOME && it.date in start30..todayIso }
            .sumOf { it.amount }
        val avgIncome7 = (income7.toDouble() / SHORT_WINDOW_DAYS.toDouble()).roundToLong()
        val avgIncome30 = calculateEstimatedDailyIncome(income30)

        val (trendStart, trendEnd) = when (period) {
            PeriodFilter.DAILY -> DateUtils.addDays(anchorDateIso, -6) to anchorDateIso
            PeriodFilter.WEEKLY -> periodStart to periodEnd
            PeriodFilter.MONTHLY -> periodStart to periodEnd
        }

        val dayIncomeMap = HashMap<String, Long>()
        val dayExpenseMap = HashMap<String, Long>()
        for (tx in allTransactions) {
            if (tx.date in trendStart..trendEnd) {
                if (tx.type == TransactionType.INCOME) {
                    dayIncomeMap[tx.date] = (dayIncomeMap[tx.date] ?: 0L) + tx.amount
                } else {
                    dayExpenseMap[tx.date] = (dayExpenseMap[tx.date] ?: 0L) + tx.amount
                }
            }
        }

        val spanDays = DateUtils.daysBetween(trendStart, trendEnd).toInt().coerceAtLeast(0)
        val trendPoints = (0..spanDays).map { offset ->
            val date = DateUtils.addDays(trendStart, offset.toLong())
            DayTrendPoint(
                date = date,
                income = dayIncomeMap[date] ?: 0L,
                expense = dayExpenseMap[date] ?: 0L
            )
        }

        val elapsedTrendPoints = trendPoints.filter { it.date <= todayIso }.ifEmpty { trendPoints }
        val positiveIncomePoints = elapsedTrendPoints.filter { it.income > 0L }
        val peakIncomeDay = positiveIncomePoints.maxByOrNull { it.income }
        val quietIncomeDay = positiveIncomePoints.minByOrNull { it.income }
        val zeroIncomeDays = elapsedTrendPoints.count { it.income == 0L }

        val categoryNames = categories.associateBy({ it.id }, { it.name })
        val expenseByCat = periodTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .map { (catId, txs) ->
                val amt = txs.sumOf { it.amount }
                CategoryBreakdownItem(
                    categoryId = catId,
                    categoryName = catId?.let { categoryNames[it] } ?: uncategorizedLabel,
                    amount = amt,
                    fraction = if (totalExpense > 0L) (amt.toFloat() / totalExpense.toFloat()) else 0f
                )
            }
            .sortedByDescending { it.amount }

        return SummaryStats(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            net = totalIncome - totalExpense,
            periodEndBalance = periodEndBalance,
            avgIncome7Days = avgIncome7,
            avgIncome30Days = avgIncome30,
            trendPoints = trendPoints,
            peakIncomeDay = peakIncomeDay,
            quietIncomeDay = quietIncomeDay,
            zeroIncomeDays = zeroIncomeDays,
            expenseBreakdown = expenseByCat
        )
    }

    /**
     * Picks up to [limit] quick amounts for the transaction type ordered by frequency then recency.
     */
    fun computeQuickAmounts(
        transactions: List<Transaction>,
        type: TransactionType,
        limit: Int = 4
    ): List<Long> {
        val filtered = transactions.filter { it.type == type && it.amount > 0L }
        if (filtered.isEmpty()) return emptyList()
        data class Stat(val count: Int, val latestCreatedAt: String)
        val stats = HashMap<Long, Stat>()
        for (tx in filtered) {
            val prev = stats[tx.amount]
            if (prev == null) {
                stats[tx.amount] = Stat(1, tx.createdAt)
            } else {
                stats[tx.amount] = Stat(
                    count = prev.count + 1,
                    latestCreatedAt = maxOf(prev.latestCreatedAt, tx.createdAt)
                )
            }
        }
        return stats.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Stat>> { it.value.count }
                    .thenByDescending { it.value.latestCreatedAt }
            )
            .take(limit)
            .map { it.key }
    }
}
