package com.example.domain.model

object DefaultCategoryIds {
    const val INCOME_DEBT = "cat-inc-hutang"
    const val EXPENSE_RECEIVABLE = "cat-exp-piutang"
    const val EXPENSE_PAY_DEBT = "cat-exp-bayar-hutang"
    const val INCOME_RECEIVE_RECEIVABLE = "cat-inc-terima-piutang"
}

enum class TransactionType(val wireValue: String) {
    INCOME("income"),
    EXPENSE("expense");

    companion object {
        fun fromWire(value: String?): TransactionType? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
}

enum class DebtKind(val wireValue: String) {
    DEBT("debt"),
    RECEIVABLE("receivable");

    companion object {
        fun fromWire(value: String?): DebtKind? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
}

enum class DebtStatus(val wireValue: String) {
    OPEN("open"),
    PAID("paid"),
    BAD("bad");

    companion object {
        fun fromWire(value: String?): DebtStatus? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
}

enum class DebtDisplayStatus {
    OPEN,
    OVERDUE,
    PAID,
    BAD
}

enum class DebtFilter {
    ALL,
    OPEN,
    PAID
}

enum class ThemeMode(val wireValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class HistoryViewMode(val wireValue: String) {
    LIST("list"),
    CARD("card");

    companion object {
        fun fromWire(value: String?): HistoryViewMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: LIST
    }
}

enum class PeriodFilter {
    DAILY,
    WEEKLY,
    MONTHLY
}

data class Category(
    val id: String,
    val name: String,
    val type: TransactionType
)

data class FixedCost(
    val id: String,
    val name: String,
    val monthlyAmount: Long
)

data class Transaction(
    val id: String,
    val date: String, // YYYY-MM-DD
    val type: TransactionType,
    val amount: Long, // Always positive integer
    val categoryId: String?,
    val note: String,
    val createdAt: String, // ISO-8601 UTC
    val debtId: String? = null
)

data class DebtPayment(
    val id: String,
    val debtId: String,
    val date: String, // YYYY-MM-DD
    val amount: Long, // Always positive integer
    val note: String,
    val transactionId: String? = null
)

data class DebtRecord(
    val id: String,
    val kind: DebtKind,
    val person: String,
    val totalAmount: Long, // Always positive integer
    val createdAt: String, // YYYY-MM-DD
    val dueDate: String? = null, // YYYY-MM-DD optional
    val note: String = "",
    val status: DebtStatus = DebtStatus.OPEN,
    val payments: List<DebtPayment> = emptyList()
) {
    val paidAmount: Long
        get() = payments.sumOf { it.amount }

    val remainingAmount: Long
        get() = (totalAmount - paidAmount).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (totalAmount <= 0L) 0f else (paidAmount.toFloat() / totalAmount.toFloat()).coerceIn(0f, 1f)
}

data class AppSettings(
    val language: String = "id",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val historyView: HistoryViewMode = HistoryViewMode.LIST,
    val bufferPercent: Int = 10,
    val bufferTargetDays: Int = 14,
    val initialBalance: Long = 0L,
    val backupReminderEnabled: Boolean = true,
    val dueReminderEnabled: Boolean = true
)

data class BudgetSnapshot(
    val todayIso: String,
    val daysInCurrentMonth: Int,
    val totalMonthlyFixedCost: Long,
    val dailyFixedCost: Long,
    val totalIncomeLast30Days: Long,
    val totalExpenseLast30Days: Long,
    val estimatedDailyIncome: Long,
    val avgDailyExpense30Days: Long,
    val bufferPercent: Int,
    val bufferContribution: Long,
    val bufferTargetDays: Int,
    val bufferTargetAmount: Long,
    val bufferProgressFraction: Float,
    val bufferShortfall: Long,
    val debtDueNext7Days: Long = 0L,
    val dailyDebtContribution: Long = 0L,
    val totalOpenReceivables: Long = 0L,
    val rawSafeBudget: Long,
    val safeBudgetToday: Long,
    val isCappedByBalance: Boolean,
    val currentBalance: Long,
    val runwayDays: Long?, // null => display "-"
    val todayIncome: Long,
    val todayExpense: Long,
    val todayNet: Long,
    val recordedDaysCount: Int,
    val isLimitedData: Boolean
)

data class DailyGroup(
    val date: String,
    val transactions: List<Transaction>,
    val totalIncome: Long,
    val totalExpense: Long,
    val net: Long
)

data class DayTrendPoint(
    val date: String,
    val income: Long,
    val expense: Long
)

data class CategoryBreakdownItem(
    val categoryId: String?,
    val categoryName: String,
    val amount: Long,
    val fraction: Float
)

data class SummaryStats(
    val totalIncome: Long,
    val totalExpense: Long,
    val net: Long,
    val periodEndBalance: Long,
    val avgIncome7Days: Long,
    val avgIncome30Days: Long,
    val trendPoints: List<DayTrendPoint>,
    val peakIncomeDay: DayTrendPoint?,
    val quietIncomeDay: DayTrendPoint?,
    val zeroIncomeDays: Int,
    val expenseBreakdown: List<CategoryBreakdownItem>
)
