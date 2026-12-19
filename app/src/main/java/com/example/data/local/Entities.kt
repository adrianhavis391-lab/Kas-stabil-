package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.Category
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

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val type: String,
    val amount: Long,
    val categoryId: String?,
    val note: String,
    val createdAt: String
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
    createdAt = createdAt
)

fun Transaction.toEntity() = TransactionEntity(
    id = id,
    date = date,
    type = type.wireValue,
    amount = amount,
    categoryId = categoryId,
    note = note,
    createdAt = createdAt
)
