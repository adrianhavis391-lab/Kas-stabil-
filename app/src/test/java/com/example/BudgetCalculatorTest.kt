package com.example

import com.example.domain.BudgetCalculator
import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.FixedCost
import com.example.domain.model.PeriodFilter
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetCalculatorTest {

    @Test
    fun `daily fixed cost respects month length including leap year`() {
        assertEquals(20_000L, BudgetCalculator.calculateDailyFixedCost(600_000L, 30))
        assertEquals(19_355L, BudgetCalculator.calculateDailyFixedCost(600_000L, 31))
        assertEquals(21_429L, BudgetCalculator.calculateDailyFixedCost(600_000L, 28))
        assertEquals(20_690L, BudgetCalculator.calculateDailyFixedCost(600_000L, 29))
        assertEquals(0L, BudgetCalculator.calculateDailyFixedCost(0L, 30))
    }

    @Test
    fun `estimated income divides 30 day total by 30 counting zero days`() {
        assertEquals(100_000L, BudgetCalculator.calculateEstimatedDailyIncome(3_000_000L))
        assertEquals(50_000L, BudgetCalculator.calculateEstimatedDailyIncome(1_500_000L))
        assertEquals(0L, BudgetCalculator.calculateEstimatedDailyIncome(0L))
    }

    @Test
    fun `buffer contribution defaults to 10 percent and clamps bounds`() {
        assertEquals(10_000L, BudgetCalculator.calculateBufferContribution(100_000L, 10))
        assertEquals(15_000L, BudgetCalculator.calculateBufferContribution(100_000L, 15))
        assertEquals(0L, BudgetCalculator.calculateBufferContribution(100_000L, 0))
    }

    @Test
    fun `safe budget never goes negative and is capped by current balance`() {
        // Normal case: 100k - 20k - 10k = 70k, balance 200k => 70k
        assertEquals(70_000L, BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, 200_000L))

        // Capped by balance: raw 70k, balance 40k => 40k
        assertEquals(40_000L, BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, 40_000L))

        // Negative balance caps to 0
        assertEquals(0L, BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, -50_000L))

        // Fixed + buffer exceed income => 0
        assertEquals(0L, BudgetCalculator.calculateSafeBudgetToday(30_000L, 25_000L, 10_000L, 500_000L))
    }

    @Test
    fun `runway days returns null when denominator is zero and integer floor otherwise`() {
        assertNull(BudgetCalculator.calculateRunwayDays(500_000L, 0L, 0L))
        assertEquals(0L, BudgetCalculator.calculateRunwayDays(0L, 50_000L, 10_000L))
        assertEquals(0L, BudgetCalculator.calculateRunwayDays(-10_000L, 50_000L, 10_000L))
        // 250k / (40k + 20k) = 4.16 => 4
        assertEquals(4L, BudgetCalculator.calculateRunwayDays(250_000L, 40_000L, 20_000L))
    }

    @Test
    fun `computeSnapshot flags limited data below 7 distinct days and uses initial balance`() {
        val today = "2026-12-19"
        val txs = (0 until 5).map { offset ->
            Transaction(
                id = "t$offset",
                date = DateUtils.addDays(today, -offset.toLong()),
                type = TransactionType.INCOME,
                amount = 600_000L,
                categoryId = null,
                note = "",
                createdAt = "${today}T08:00:00Z"
            )
        }
        val fixed = listOf(FixedCost("f1", "Sewa", 620_000L)) // Dec has 31 days => 20k/day
        val settings = AppSettings(bufferPercent = 10, bufferTargetDays = 14, initialBalance = 100_000L)

        val snapshot = BudgetCalculator.computeSnapshot(txs, fixed, settings, today)

        assertTrue(snapshot.isLimitedData)
        assertEquals(5, snapshot.recordedDaysCount)
        assertEquals(31, snapshot.daysInCurrentMonth)
        assertEquals(20_000L, snapshot.dailyFixedCost)
        assertEquals(3_000_000L, snapshot.totalIncomeLast30Days)
        assertEquals(100_000L, snapshot.estimatedDailyIncome)
        assertEquals(10_000L, snapshot.bufferContribution)
        assertEquals(3_100_000L, snapshot.currentBalance)
        assertEquals(70_000L, snapshot.safeBudgetToday)
        assertFalse(snapshot.isCappedByBalance)
        assertEquals(155L, snapshot.runwayDays) // 3,100,000 / 20,000 = 155
    }

    @Test
    fun `computeSnapshot clears limited data badge at 7 distinct recorded days`() {
        val today = "2026-12-19"
        val txs = (0 until 7).map { offset ->
            Transaction(
                id = "t$offset",
                date = DateUtils.addDays(today, -offset.toLong()),
                type = TransactionType.INCOME,
                amount = 100_000L,
                categoryId = null,
                note = "",
                createdAt = "${today}T08:00:00Z"
            )
        }
        val snapshot = BudgetCalculator.computeSnapshot(txs, emptyList(), AppSettings(), today)
        assertFalse(snapshot.isLimitedData)
        assertEquals(7, snapshot.recordedDaysCount)
    }

    @Test
    fun `groupTransactionsByDay sorts descending and computes daily totals`() {
        val txs = listOf(
            Transaction("1", "2026-12-18", TransactionType.INCOME, 100_000, null, "A", "2026-12-18T08:00:00Z"),
            Transaction("2", "2026-12-19", TransactionType.INCOME, 200_000, null, "B", "2026-12-19T09:00:00Z"),
            Transaction("3", "2026-12-19", TransactionType.EXPENSE, 50_000, null, "C", "2026-12-19T10:00:00Z")
        )
        val groups = BudgetCalculator.groupTransactionsByDay(txs)
        assertEquals(2, groups.size)
        assertEquals("2026-12-19", groups[0].date)
        assertEquals(200_000L, groups[0].totalIncome)
        assertEquals(50_000L, groups[0].totalExpense)
        assertEquals(150_000L, groups[0].net)
        assertEquals("3", groups[0].transactions[0].id) // newest createdAt first
    }

    @Test
    fun `computeSummaryStats calculates 7d and 30d averages peak and quiet days`() {
        val today = "2026-12-19"
        val categories = listOf(Category("c1", "Makan", TransactionType.EXPENSE))
        val txs = listOf(
            Transaction("1", today, TransactionType.INCOME, 210_000, null, "", "${today}T09:00:00Z"),
            Transaction("2", DateUtils.addDays(today, -2), TransactionType.INCOME, 70_000, null, "", "${today}T09:00:00Z"),
            Transaction("3", DateUtils.addDays(today, -15), TransactionType.INCOME, 320_000, null, "", "${today}T09:00:00Z"),
            Transaction("4", today, TransactionType.EXPENSE, 40_000, "c1", "Nasi", "${today}T12:00:00Z")
        )

        val stats = BudgetCalculator.computeSummaryStats(
            allTransactions = txs,
            categories = categories,
            initialBalance = 50_000L,
            period = PeriodFilter.WEEKLY,
            anchorDateIso = today,
            todayIso = today
        )

        // 7d income = 210k + 70k = 280k => avg 40k
        assertEquals(40_000L, stats.avgIncome7Days)
        // 30d income = 280k + 320k = 600k => avg 20k
        assertEquals(20_000L, stats.avgIncome30Days)
        assertEquals(210_000L, stats.peakIncomeDay?.income)
        assertEquals(70_000L, stats.quietIncomeDay?.income)
        assertEquals(1, stats.expenseBreakdown.size)
        assertEquals("Makan", stats.expenseBreakdown[0].categoryName)
    }

    @Test
    fun `computeQuickAmounts orders by frequency then recency`() {
        val txs = listOf(
            Transaction("1", "2026-12-19", TransactionType.EXPENSE, 15_000, null, "", "2026-12-19T08:00:00Z"),
            Transaction("2", "2026-12-19", TransactionType.EXPENSE, 20_000, null, "", "2026-12-19T09:00:00Z"),
            Transaction("3", "2026-12-19", TransactionType.EXPENSE, 15_000, null, "", "2026-12-19T10:00:00Z"),
            Transaction("4", "2026-12-19", TransactionType.EXPENSE, 50_000, null, "", "2026-12-19T11:00:00Z"),
            Transaction("5", "2026-12-19", TransactionType.INCOME, 150_000, null, "", "2026-12-19T12:00:00Z")
        )
        val expenseQuick = BudgetCalculator.computeQuickAmounts(txs, TransactionType.EXPENSE)
        assertEquals(listOf(15_000L, 50_000L, 20_000L), expenseQuick)
        val incomeQuick = BudgetCalculator.computeQuickAmounts(txs, TransactionType.INCOME)
        assertEquals(listOf(150_000L), incomeQuick)
    }
}
