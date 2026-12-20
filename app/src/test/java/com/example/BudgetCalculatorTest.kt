package com.example

import com.example.domain.BudgetCalculator
import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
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
    fun `safe budget subtracts daily debt contribution never goes negative and caps at balance`() {
        // 100k - 20k - 10k - 15k = 55k, balance 200k => 55k
        assertEquals(
            55_000L,
            BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, 200_000L, 15_000L)
        )

        // Capped by balance: raw 55k, balance 40k => 40k
        assertEquals(
            40_000L,
            BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, 40_000L, 15_000L)
        )

        // Debt pushes raw below 0 => 0
        assertEquals(
            0L,
            BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, 500_000L, 80_000L)
        )

        // Negative balance => 0
        assertEquals(
            0L,
            BudgetCalculator.calculateSafeBudgetToday(100_000L, 20_000L, 10_000L, -50_000L, 0L)
        )
    }

    @Test
    fun `computeSnapshot counts only open debts due today to H+7 and excludes receivables`() {
        val today = "2026-12-19"
        val txs = listOf(
            Transaction("t1", today, TransactionType.INCOME, 3_000_000L, null, "Upah", "${today}T08:00:00Z")
        )
        val fixed = listOf(FixedCost("f1", "Sewa", 620_000L)) // 20k/day in Dec (31d)
        val debts = listOf(
            // Included: open debt due in 5 days, remaining = 210k - 70k = 140k
            DebtRecord(
                id = "d_in",
                kind = DebtKind.DEBT,
                person = "Budi",
                totalAmount = 210_000L,
                createdAt = "2026-12-10",
                dueDate = DateUtils.addDays(today, 5),
                status = DebtStatus.OPEN,
                payments = listOf(DebtPayment("p1", "d_in", "2026-12-15", 70_000L, "", null))
            ),
            // Excluded: overdue (< today)
            DebtRecord(
                id = "d_overdue",
                kind = DebtKind.DEBT,
                person = "Andi",
                totalAmount = 350_000L,
                createdAt = "2026-12-01",
                dueDate = DateUtils.addDays(today, -1),
                status = DebtStatus.OPEN
            ),
            // Excluded: beyond H+7
            DebtRecord(
                id = "d_later",
                kind = DebtKind.DEBT,
                person = "Candra",
                totalAmount = 700_000L,
                createdAt = "2026-12-10",
                dueDate = DateUtils.addDays(today, 8),
                status = DebtStatus.OPEN
            ),
            // Excluded: paid debt
            DebtRecord(
                id = "d_paid",
                kind = DebtKind.DEBT,
                person = "Dina",
                totalAmount = 140_000L,
                createdAt = "2026-12-10",
                dueDate = DateUtils.addDays(today, 2),
                status = DebtStatus.PAID
            ),
            // Excluded from safe budget, shown separately in totalOpenReceivables
            DebtRecord(
                id = "r_open",
                kind = DebtKind.RECEIVABLE,
                person = "Eko",
                totalAmount = 400_000L,
                createdAt = "2026-12-10",
                dueDate = DateUtils.addDays(today, 1),
                status = DebtStatus.OPEN
            ),
            // Bad receivable excluded from totalOpenReceivables
            DebtRecord(
                id = "r_bad",
                kind = DebtKind.RECEIVABLE,
                person = "Fajar",
                totalAmount = 250_000L,
                createdAt = "2026-11-01",
                status = DebtStatus.BAD
            )
        )

        val snapshot = BudgetCalculator.computeSnapshot(
            transactions = txs,
            fixedCosts = fixed,
            settings = AppSettings(bufferPercent = 10, initialBalance = 0L),
            todayIso = today,
            debts = debts
        )

        assertEquals(140_000L, snapshot.debtDueNext7Days)
        assertEquals(20_000L, snapshot.dailyDebtContribution) // 140k / 7
        assertEquals(400_000L, snapshot.totalOpenReceivables)
        // estimasiIncome=100k, fixed=20k, buffer=10k, debt=20k => 50k
        assertEquals(50_000L, snapshot.safeBudgetToday)
    }

    @Test
    fun `runway days returns null when denominator is zero and integer floor otherwise`() {
        assertNull(BudgetCalculator.calculateRunwayDays(500_000L, 0L, 0L))
        assertEquals(0L, BudgetCalculator.calculateRunwayDays(0L, 50_000L, 10_000L))
        assertEquals(0L, BudgetCalculator.calculateRunwayDays(-10_000L, 50_000L, 10_000L))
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
        val fixed = listOf(FixedCost("f1", "Sewa", 620_000L))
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
        assertEquals(155L, snapshot.runwayDays)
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
        assertEquals("3", groups[0].transactions[0].id)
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

        assertEquals(40_000L, stats.avgIncome7Days)
        assertEquals(20_000L, stats.avgIncome30Days)
        assertEquals(210_000L, stats.peakIncomeDay?.income)
        assertEquals(70_000L, stats.quietIncomeDay?.income)
        assertEquals(1, stats.expenseBreakdown.size)
        assertEquals("Makan", stats.expenseBreakdown[0].categoryName)
    }
}
