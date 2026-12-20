package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Category
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.FixedCost
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String
)

@Entity(tableName = "fixed_costs")
data class FixedCostEntity(
    @PrimaryKey val id: String,
    val name: String,
    val monthlyAmount: Long
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["debtId"])]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val type: String,
    val amount: Long,
    val categoryId: String?,
    val note: String,
    val createdAt: String,
    val debtId: String? = null
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val person: String,
    val totalAmount: Long,
    val createdAt: String,
    val dueDate: String?,
    val note: String,
    val status: String
)

@Entity(
    tableName = "debt_payments",
    indices = [Index(value = ["debtId"])]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val date: String,
    val amount: Long,
    val note: String,
    val transactionId: String?
)

fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    type = TransactionType.fromWire(type) ?: TransactionType.EXPENSE
)

fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name,
    type = type.wireValue
)

fun FixedCostEntity.toDomain() = FixedCost(
    id = id,
    name = name,
    monthlyAmount = monthlyAmount
)

fun FixedCost.toEntity() = FixedCostEntity(
    id = id,
    name = name,
    monthlyAmount = monthlyAmount
)

fun TransactionEntity.toDomain() = Transaction(
    id = id,
    date = date,
    type = TransactionType.fromWire(type) ?: TransactionType.EXPENSE,
    amount = amount,
    categoryId = categoryId,
    note = note,
    createdAt = createdAt,
    debtId = debtId
)

fun Transaction.toEntity() = TransactionEntity(
    id = id,
    date = date,
    type = type.wireValue,
    amount = amount,
    categoryId = categoryId,
    note = note,
    createdAt = createdAt,
    debtId = debtId
)

fun DebtPaymentEntity.toDomain() = DebtPayment(
    id = id,
    debtId = debtId,
    date = date,
    amount = amount,
    note = note,
    transactionId = transactionId
)

fun DebtPayment.toEntity() = DebtPaymentEntity(
    id = id,
    debtId = debtId,
    date = date,
    amount = amount,
    note = note,
    transactionId = transactionId
)

fun DebtEntity.toDomain(payments: List<DebtPayment>) = DebtRecord(
    id = id,
    kind = DebtKind.fromWire(kind) ?: DebtKind.DEBT,
    person = person,
    totalAmount = totalAmount,
    createdAt = createdAt,
    dueDate = dueDate,
    note = note,
    status = DebtStatus.fromWire(status) ?: DebtStatus.OPEN,
    payments = payments
)

fun DebtRecord.toEntity() = DebtEntity(
    id = id,
    kind = kind.wireValue,
    person = person,
    totalAmount = totalAmount,
    createdAt = createdAt,
    dueDate = dueDate,
    note = note,
    status = status.wireValue
)
