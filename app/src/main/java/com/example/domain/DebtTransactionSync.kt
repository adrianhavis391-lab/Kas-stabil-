package com.example.domain

import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.DefaultCategoryIds
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType

sealed class PaymentValidationResult {
    data object Valid : PaymentValidationResult()
    data class Invalid(val reason: PaymentValidationError) : PaymentValidationResult()
}

enum class PaymentValidationError {
    NON_POSITIVE_AMOUNT,
    EXCEEDS_REMAINING
}

data class DebtSyncResult(
    val updatedDebt: DebtRecord,
    val updatedTransactions: List<Transaction>,
    val changedTransaction: Transaction? = null,
    val removedTransactionId: String? = null
)

/**
 * Pure domain coordinator that keeps DebtRecord/DebtPayment and linked Transaction entries
 * strictly consistent as a single source of truth.
 */
object DebtTransactionSync {

    fun initialTransactionType(kind: DebtKind): TransactionType = when (kind) {
        DebtKind.DEBT -> TransactionType.INCOME
        DebtKind.RECEIVABLE -> TransactionType.EXPENSE
    }

    fun initialCategoryId(kind: DebtKind): String = when (kind) {
        DebtKind.DEBT -> DefaultCategoryIds.INCOME_DEBT
        DebtKind.RECEIVABLE -> DefaultCategoryIds.EXPENSE_RECEIVABLE
    }

    fun paymentTransactionType(kind: DebtKind): TransactionType = when (kind) {
        DebtKind.DEBT -> TransactionType.EXPENSE
        DebtKind.RECEIVABLE -> TransactionType.INCOME
    }

    fun paymentCategoryId(kind: DebtKind): String = when (kind) {
        DebtKind.DEBT -> DefaultCategoryIds.EXPENSE_PAY_DEBT
        DebtKind.RECEIVABLE -> DefaultCategoryIds.INCOME_RECEIVE_RECEIVABLE
    }

    fun validatePaymentAmount(
        amount: Long,
        debt: DebtRecord,
        editingPaymentId: String? = null
    ): PaymentValidationResult {
        if (amount <= 0L) {
            return PaymentValidationResult.Invalid(PaymentValidationError.NON_POSITIVE_AMOUNT)
        }
        val otherPaid = debt.payments
            .filter { it.id != editingPaymentId }
            .sumOf { it.amount }
        val maxAllowed = (debt.totalAmount - otherPaid).coerceAtLeast(0L)
        if (amount > maxAllowed) {
            return PaymentValidationResult.Invalid(PaymentValidationError.EXCEEDS_REMAINING)
        }
        return PaymentValidationResult.Valid
    }

    fun recomputeStatus(
        currentStatus: DebtStatus,
        kind: DebtKind,
        totalAmount: Long,
        payments: List<DebtPayment>
    ): DebtStatus {
        val paid = payments.sumOf { it.amount }
        return when {
            paid >= totalAmount -> DebtStatus.PAID
            currentStatus == DebtStatus.PAID -> DebtStatus.OPEN
            kind == DebtKind.RECEIVABLE && currentStatus == DebtStatus.BAD -> DebtStatus.BAD
            else -> DebtStatus.OPEN
        }
    }

    fun buildInitialTransaction(
        debt: DebtRecord,
        transactionId: String,
        createdAtUtcIso: String
    ): Transaction {
        val defaultNote = when (debt.kind) {
            DebtKind.DEBT -> "Hutang dari ${debt.person}"
            DebtKind.RECEIVABLE -> "Piutang ke ${debt.person}"
        }
        return Transaction(
            id = transactionId,
            date = debt.createdAt,
            type = initialTransactionType(debt.kind),
            amount = debt.totalAmount,
            categoryId = initialCategoryId(debt.kind),
            note = if (debt.note.isNotBlank()) "$defaultNote — ${debt.note}" else defaultNote,
            createdAt = createdAtUtcIso,
            debtId = debt.id
        )
    }

    fun buildPaymentTransaction(
        debt: DebtRecord,
        payment: DebtPayment,
        transactionId: String,
        createdAtUtcIso: String
    ): Transaction {
        val defaultNote = when (debt.kind) {
            DebtKind.DEBT -> "Bayar hutang ke ${debt.person}"
            DebtKind.RECEIVABLE -> "Terima piutang dari ${debt.person}"
        }
        return Transaction(
            id = transactionId,
            date = payment.date,
            type = paymentTransactionType(debt.kind),
            amount = payment.amount,
            categoryId = paymentCategoryId(debt.kind),
            note = if (payment.note.isNotBlank()) "$defaultNote — ${payment.note}" else defaultNote,
            createdAt = createdAtUtcIso,
            debtId = debt.id
        )
    }

    fun applyAddPayment(
        debt: DebtRecord,
        payment: DebtPayment,
        existingTransactions: List<Transaction>,
        createLinkedTransaction: Boolean,
        newTransactionId: String,
        createdAtUtcIso: String
    ): Result<DebtSyncResult> {
        val validation = validatePaymentAmount(payment.amount, debt)
        if (validation is PaymentValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason.name))
        }
        val createdTx = if (createLinkedTransaction) {
            buildPaymentTransaction(debt, payment, newTransactionId, createdAtUtcIso)
        } else {
            null
        }
        val linkedPayment = payment.copy(debtId = debt.id, transactionId = createdTx?.id)
        val updatedPayments = debt.payments + linkedPayment
        val updatedStatus = recomputeStatus(debt.status, debt.kind, debt.totalAmount, updatedPayments)
        val updatedDebt = debt.copy(status = updatedStatus, payments = updatedPayments)
        val updatedTxs = if (createdTx != null) existingTransactions + createdTx else existingTransactions
        return Result.success(
            DebtSyncResult(
                updatedDebt = updatedDebt,
                updatedTransactions = updatedTxs,
                changedTransaction = createdTx
            )
        )
    }

    fun applyUpdatePayment(
        debt: DebtRecord,
        updatedPayment: DebtPayment,
        existingTransactions: List<Transaction>,
        fallbackCreatedAtUtcIso: String
    ): Result<DebtSyncResult> {
        val existingPayment = debt.payments.firstOrNull { it.id == updatedPayment.id }
            ?: return Result.failure(IllegalArgumentException("PAYMENT_NOT_FOUND"))
        val validation = validatePaymentAmount(updatedPayment.amount, debt, editingPaymentId = updatedPayment.id)
        if (validation is PaymentValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason.name))
        }
        val txId = existingPayment.transactionId
        val syncedTx = if (txId != null) {
            val prevTx = existingTransactions.firstOrNull { it.id == txId }
            buildPaymentTransaction(
                debt = debt,
                payment = updatedPayment.copy(debtId = debt.id, transactionId = txId),
                transactionId = txId,
                createdAtUtcIso = prevTx?.createdAt ?: fallbackCreatedAtUtcIso
            )
        } else {
            null
        }
        val normalizedPayment = updatedPayment.copy(debtId = debt.id, transactionId = txId)
        val updatedPayments = debt.payments.map { if (it.id == normalizedPayment.id) normalizedPayment else it }
        val updatedStatus = recomputeStatus(debt.status, debt.kind, debt.totalAmount, updatedPayments)
        val updatedDebt = debt.copy(status = updatedStatus, payments = updatedPayments)
        val updatedTxs = if (syncedTx != null) {
            val found = existingTransactions.any { it.id == syncedTx.id }
            if (found) {
                existingTransactions.map { if (it.id == syncedTx.id) syncedTx else it }
            } else {
                existingTransactions + syncedTx
            }
        } else {
            existingTransactions
        }
        return Result.success(
            DebtSyncResult(
                updatedDebt = updatedDebt,
                updatedTransactions = updatedTxs,
                changedTransaction = syncedTx
            )
        )
    }

    fun applyDeletePayment(
        debt: DebtRecord,
        paymentId: String,
        existingTransactions: List<Transaction>
    ): DebtSyncResult {
        val target = debt.payments.firstOrNull { it.id == paymentId }
            ?: return DebtSyncResult(debt, existingTransactions)
        val remainingPayments = debt.payments.filterNot { it.id == paymentId }
        val updatedStatus = recomputeStatus(debt.status, debt.kind, debt.totalAmount, remainingPayments)
        val updatedDebt = debt.copy(status = updatedStatus, payments = remainingPayments)
        val removedTxId = target.transactionId
        val updatedTxs = if (removedTxId != null) {
            existingTransactions.filterNot { it.id == removedTxId }
        } else {
            existingTransactions
        }
        return DebtSyncResult(
            updatedDebt = updatedDebt,
            updatedTransactions = updatedTxs,
            removedTransactionId = removedTxId
        )
    }

    fun applyDeleteDebtTransactions(
        debtId: String,
        existingTransactions: List<Transaction>,
        deleteLinkedTransactions: Boolean
    ): List<Transaction> {
        return if (deleteLinkedTransactions) {
            existingTransactions.filterNot { it.debtId == debtId }
        } else {
            existingTransactions.map { tx ->
                if (tx.debtId == debtId) tx.copy(debtId = null) else tx
            }
        }
    }
}
