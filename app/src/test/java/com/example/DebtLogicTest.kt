package com.example

import com.example.domain.DebtCalculator
import com.example.domain.DebtTransactionSync
import com.example.domain.PaymentValidationError
import com.example.domain.PaymentValidationResult
import com.example.domain.model.DebtFilter
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.DefaultCategoryIds
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtLogicTest {

    @Test
    fun `payment cannot exceed remaining balance when adding or editing`() {
        val debt = DebtRecord(
            id = "d1",
            kind = DebtKind.DEBT,
            person = "Budi",
            totalAmount = 500_000L,
            createdAt = "2026-12-10",
            payments = listOf(DebtPayment("p1", "d1", "2026-12-12", 200_000L, "Cicilan 1", "t1"))
        )

        val tooBig = DebtTransactionSync.validatePaymentAmount(350_000L, debt)
        assertTrue(tooBig is PaymentValidationResult.Invalid)
        assertEquals(PaymentValidationError.EXCEEDS_REMAINING, (tooBig as PaymentValidationResult.Invalid).reason)

        val zero = DebtTransactionSync.validatePaymentAmount(0L, debt)
        assertTrue(zero is PaymentValidationResult.Invalid)
        assertEquals(PaymentValidationError.NON_POSITIVE_AMOUNT, (zero as PaymentValidationResult.Invalid).reason)

        val exactRemaining = DebtTransactionSync.validatePaymentAmount(300_000L, debt)
        assertEquals(PaymentValidationResult.Valid, exactRemaining)

        // Editing p1 allows up to 500_000 total
        val editValid = DebtTransactionSync.validatePaymentAmount(500_000L, debt, editingPaymentId = "p1")
        assertEquals(PaymentValidationResult.Valid, editValid)

        val editTooBig = DebtTransactionSync.validatePaymentAmount(500_001L, debt, editingPaymentId = "p1")
        assertEquals(PaymentValidationError.EXCEEDS_REMAINING, (editTooBig as PaymentValidationResult.Invalid).reason)
    }

    @Test
    fun `adding updating and deleting payment keeps linked transaction and status in sync`() {
        val initialDebt = DebtRecord(
            id = "d1",
            kind = DebtKind.DEBT,
            person = "Budi",
            totalAmount = 300_000L,
            createdAt = "2026-12-10"
        )
        val initialTx = DebtTransactionSync.buildInitialTransaction(initialDebt, "t0", "2026-12-10T08:00:00Z")
        assertEquals(TransactionType.INCOME, initialTx.type)
        assertEquals(DefaultCategoryIds.INCOME_DEBT, initialTx.categoryId)
        assertEquals("d1", initialTx.debtId)

        // Add payment of 300k => auto PAID + EXPENSE transaction linked by debtId
        val addRes = DebtTransactionSync.applyAddPayment(
            debt = initialDebt,
            payment = DebtPayment("p1", "d1", "2026-12-19", 300_000L, "Lunas"),
            existingTransactions = listOf(initialTx),
            createLinkedTransaction = true,
            newTransactionId = "t1",
            createdAtUtcIso = "2026-12-19T10:00:00Z"
        ).getOrThrow()

        assertEquals(DebtStatus.PAID, addRes.updatedDebt.status)
        assertEquals(0L, addRes.updatedDebt.remainingAmount)
        assertEquals(2, addRes.updatedTransactions.size)
        val payTx = addRes.updatedTransactions.first { it.id == "t1" }
        assertEquals(TransactionType.EXPENSE, payTx.type)
        assertEquals(DefaultCategoryIds.EXPENSE_PAY_DEBT, payTx.categoryId)
        assertEquals("d1", payTx.debtId)
        assertEquals(300_000L, payTx.amount)

        // Update payment to 120k => re-opens debt + updates linked transaction amount & note
        val updateRes = DebtTransactionSync.applyUpdatePayment(
            debt = addRes.updatedDebt,
            updatedPayment = DebtPayment("p1", "d1", "2026-12-20", 120_000L, "Sebagian"),
            existingTransactions = addRes.updatedTransactions,
            fallbackCreatedAtUtcIso = "2026-12-20T09:00:00Z"
        ).getOrThrow()

        assertEquals(DebtStatus.OPEN, updateRes.updatedDebt.status)
        assertEquals(180_000L, updateRes.updatedDebt.remainingAmount)
        val updatedPayTx = updateRes.updatedTransactions.first { it.id == "t1" }
        assertEquals(120_000L, updatedPayTx.amount)
        assertEquals("2026-12-20", updatedPayTx.date)
        assertTrue(updatedPayTx.note.contains("Sebagian"))

        // Delete payment => removes linked transaction, debt remains OPEN with full total
        val delRes = DebtTransactionSync.applyDeletePayment(
            debt = updateRes.updatedDebt,
            paymentId = "p1",
            existingTransactions = updateRes.updatedTransactions
        )
        assertEquals(DebtStatus.OPEN, delRes.updatedDebt.status)
        assertEquals(300_000L, delRes.updatedDebt.remainingAmount)
        assertEquals(1, delRes.updatedTransactions.size)
        assertEquals("t0", delRes.updatedTransactions[0].id)
    }

    @Test
    fun `deleting debt can either delete linked transactions or unlink them`() {
        val txs = listOf(
            Transaction("t0", "2026-12-10", TransactionType.EXPENSE, 100_000, DefaultCategoryIds.EXPENSE_RECEIVABLE, "", "2026-12-10T08:00:00Z", debtId = "r1"),
            Transaction("t1", "2026-12-12", TransactionType.INCOME, 50_000, DefaultCategoryIds.INCOME_RECEIVE_RECEIVABLE, "", "2026-12-12T08:00:00Z", debtId = "r1"),
            Transaction("t2", "2026-12-12", TransactionType.EXPENSE, 20_000, null, "Makan", "2026-12-12T09:00:00Z", debtId = null)
        )

        val deleted = DebtTransactionSync.applyDeleteDebtTransactions("r1", txs, deleteLinkedTransactions = true)
        assertEquals(1, deleted.size)
        assertEquals("t2", deleted[0].id)

        val unlinked = DebtTransactionSync.applyDeleteDebtTransactions("r1", txs, deleteLinkedTransactions = false)
        assertEquals(3, unlinked.size)
        assertTrue(unlinked.all { it.debtId == null })
    }

    @Test
    fun `filterAndSort hides paid by default sorts nearest due date first and counts badge`() {
        val today = "2026-12-19"
        val list = listOf(
            DebtRecord("d_none", DebtKind.DEBT, "TanpaTempo", 100_000, "2026-12-10", dueDate = null),
            DebtRecord("d_paid", DebtKind.DEBT, "Lunas", 100_000, "2026-12-10", dueDate = "2026-12-18", status = DebtStatus.PAID),
            DebtRecord("d_far", DebtKind.DEBT, "Jauh", 100_000, "2026-12-10", dueDate = "2026-12-30"),
            DebtRecord("d_over", DebtKind.DEBT, "Lewat", 100_000, "2026-12-10", dueDate = "2026-12-17"),
            DebtRecord("r_today", DebtKind.RECEIVABLE, "HariIni", 100_000, "2026-12-10", dueDate = "2026-12-19")
        )

        val openDebts = DebtCalculator.filterAndSort(list, DebtKind.DEBT, DebtFilter.OPEN, today)
        assertEquals(listOf("d_over", "d_far", "d_none"), openDebts.map { it.id })

        val paidDebts = DebtCalculator.filterAndSort(list, DebtKind.DEBT, DebtFilter.PAID, today)
        assertEquals(listOf("d_paid"), paidDebts.map { it.id })

        // Badge counts open overdue + due today across both debts & receivables
        assertEquals(2, DebtCalculator.dueOrOverdueCount(list, today))
    }

    @Test
    fun `upcomingReminderTargets emits H-3 H-1 and H-0 for open debts only`() {
        val today = "2026-12-19"
        val debts = listOf(
            DebtRecord("d1", DebtKind.DEBT, "Budi", 100_000, "2026-12-10", dueDate = "2026-12-25"),
            DebtRecord("d2", DebtKind.DEBT, "Lunas", 100_000, "2026-12-10", dueDate = "2026-12-25", status = DebtStatus.PAID)
        )
        val targets = DebtCalculator.upcomingReminderTargets(debts, today)
        assertEquals(3, targets.size)
        assertEquals(listOf("2026-12-22", "2026-12-24", "2026-12-25"), targets.map { it.triggerDate })
        assertEquals(listOf(3, 1, 0), targets.map { it.daysBefore })
        assertNull(targets.firstOrNull { it.debtId == "d2" })
    }
}
