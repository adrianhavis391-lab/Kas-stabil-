package com.example.domain.model

enum class TransactionType(val wireValue: String) {
    INCOME("income"),
    EXPENSE("expense");

    companion object {
        fun fromWire(value: String?): TransactionType? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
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
    val createdAt: String // ISO-8601 UTC
)

data class AppSettings(
    val language: String = "id",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val historyView: HistoryViewMode = HistoryViewMode.LIST,
    val bufferPercent: Int = 10,
    val bufferTargetDays: Int = 14,
    val initialBalance: Long = 0L,
    val backupReminderEnabled: Boolean = true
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
