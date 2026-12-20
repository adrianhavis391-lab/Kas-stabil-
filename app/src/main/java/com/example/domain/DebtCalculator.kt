package com.example.domain

import com.example.domain.model.DebtDisplayStatus
import com.example.domain.model.DebtFilter
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.util.DateUtils
import kotlin.math.roundToLong

data class DebtReminderTarget(
    val debtId: String,
    val person: String,
    val kind: DebtKind,
    val remainingAmount: Long,
    val dueDate: String,
    val daysBefore: Int, // 3, 1, or 0
    val triggerDate: String
)

/**
 * Pure domain calculations for debts and receivables (zero Android dependencies).
 */
object DebtCalculator {

    const val DEBT_SAFE_BUDGET_WINDOW_DAYS = 7
    val REMINDER_OFFSETS_DAYS = listOf(3, 1, 0)

    fun paidAmount(debt: DebtRecord): Long = debt.payments.sumOf { it.amount }

    fun remainingAmount(debt: DebtRecord): Long = (debt.totalAmount - paidAmount(debt)).coerceAtLeast(0L)

    fun progressFraction(debt: DebtRecord): Float {
        if (debt.totalAmount <= 0L) return 0f
        return (paidAmount(debt).toFloat() / debt.totalAmount.toFloat()).coerceIn(0f, 1f)
    }

    fun isPaid(debt: DebtRecord): Boolean =
        debt.status == DebtStatus.PAID || remainingAmount(debt) == 0L

    fun displayStatus(debt: DebtRecord, todayIso: String): DebtDisplayStatus = when {
        isPaid(debt) -> DebtDisplayStatus.PAID
        debt.kind == DebtKind.RECEIVABLE && debt.status == DebtStatus.BAD -> DebtDisplayStatus.BAD
        debt.dueDate != null && DateUtils.isValidIsoDate(debt.dueDate) && debt.dueDate <= todayIso ->
            DebtDisplayStatus.OVERDUE
        else -> DebtDisplayStatus.OPEN
    }

    /**
     * Checks whether an open debt is due between [todayIso] and [todayIso] + 7 days inclusive.
     * Overdue debts (< todayIso), paid debts, and receivables are intentionally excluded.
     */
    fun isDebtDueWithinNext7Days(debt: DebtRecord, todayIso: String): Boolean {
        if (debt.kind != DebtKind.DEBT) return false
        if (debt.status != DebtStatus.OPEN) return false
        val remaining = remainingAmount(debt)
        if (remaining <= 0L) return false
        val due = debt.dueDate ?: return false
        if (!DateUtils.isValidIsoDate(due)) return false
        val windowEnd = DateUtils.addDays(todayIso, DEBT_SAFE_BUDGET_WINDOW_DAYS.toLong())
        return due in todayIso..windowEnd
    }

    fun totalDebtDueNext7Days(debts: List<DebtRecord>, todayIso: String): Long =
        debts.filter { isDebtDueWithinNext7Days(it, todayIso) }
            .sumOf { remainingAmount(it) }

    fun calculateDailyDebtContribution(totalDebtDueNext7Days: Long): Long {
        if (totalDebtDueNext7Days <= 0L) return 0L
        return (totalDebtDueNext7Days.toDouble() / DEBT_SAFE_BUDGET_WINDOW_DAYS.toDouble()).roundToLong()
    }

    /**
     * Total remaining open balance for a given kind.
     * Bad (macet) and paid (lunas) records are excluded.
     */
    fun totalOpenByKind(debts: List<DebtRecord>, kind: DebtKind): Long =
        debts.filter { it.kind == kind && it.status == DebtStatus.OPEN }
            .sumOf { remainingAmount(it) }

    fun totalOpenReceivables(debts: List<DebtRecord>): Long =
        totalOpenByKind(debts, DebtKind.RECEIVABLE)

    /**
     * Count of unpaid debts and receivables that are due today or overdue.
     */
    fun dueOrOverdueCount(debts: List<DebtRecord>, todayIso: String): Int =
        debts.count { debt ->
            debt.status == DebtStatus.OPEN &&
                remainingAmount(debt) > 0L &&
                debt.dueDate != null &&
                DateUtils.isValidIsoDate(debt.dueDate) &&
                debt.dueDate <= todayIso
        }

    /**
     * Filters by kind and status filter (default OPEN hides paid records) and sorts
     * with nearest due dates first (records without due date go last).
     */
    fun filterAndSort(
        debts: List<DebtRecord>,
        kind: DebtKind,
        filter: DebtFilter,
        todayIso: String
    ): List<DebtRecord> {
        return debts
            .asSequence()
            .filter { it.kind == kind }
            .filter { debt ->
                val paid = isPaid(debt)
                when (filter) {
                    DebtFilter.ALL -> true
                    DebtFilter.OPEN -> !paid
                    DebtFilter.PAID -> paid
                }
            }
            .sortedWith(
                compareBy<DebtRecord>(
                    { if (isPaid(it)) 2 else if (it.status == DebtStatus.BAD) 1 else 0 },
                    { if (it.dueDate != null && DateUtils.isValidIsoDate(it.dueDate)) 0 else 1 },
                    { it.dueDate ?: "9999-12-31" },
                    { displayStatus(it, todayIso).ordinal }
                ).thenByDescending { it.createdAt }
                    .thenBy { it.person.lowercase() }
            )
            .toList()
    }

    /**
     * Computes local reminder trigger dates for H-3, H-1, and H-0 on open records.
     */
    fun upcomingReminderTargets(
        debts: List<DebtRecord>,
        todayIso: String
    ): List<DebtReminderTarget> {
        val targets = ArrayList<DebtReminderTarget>()
        for (debt in debts) {
            if (debt.status != DebtStatus.OPEN) continue
            val remaining = remainingAmount(debt)
            if (remaining <= 0L) continue
            val due = debt.dueDate ?: continue
            if (!DateUtils.isValidIsoDate(due)) continue
            for (offset in REMINDER_OFFSETS_DAYS) {
                val trigger = DateUtils.addDays(due, -offset.toLong())
                if (trigger >= todayIso) {
                    targets.add(
                        DebtReminderTarget(
                            debtId = debt.id,
                            person = debt.person,
                            kind = debt.kind,
                            remainingAmount = remaining,
                            dueDate = due,
                            daysBefore = offset,
                            triggerDate = trigger
                        )
                    )
                }
            }
        }
        return targets.sortedWith(compareBy({ it.triggerDate }, { it.dueDate }, { it.daysBefore }))
    }
}
