package com.example.domain

import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.FixedCost
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

const val BACKUP_APP_ID = "kas-stabil"
const val BACKUP_SCHEMA_VERSION = 1

data class BackupPayload(
    val app: String = BACKUP_APP_ID,
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAt: String,
    val settings: AppSettings,
    val categories: List<Category>,
    val fixedCosts: List<FixedCost>,
    val transactions: List<Transaction>
)

data class BackupPreview(
    val transactionCount: Int,
    val categoryCount: Int,
    val fixedCostCount: Int,
    val earliestDate: String?,
    val latestDate: String?,
    val exportedAt: String,
    val initialBalance: Long
)

enum class BackupErrorReason {
    EMPTY_FILE,
    INVALID_JSON,
    WRONG_APP,
    UNSUPPORTED_VERSION,
    INVALID_FIELD
}

sealed class BackupParseResult {
    data class Success(val payload: BackupPayload, val preview: BackupPreview) : BackupParseResult()
    data class Error(val reason: BackupErrorReason, val message: String) : BackupParseResult()
}

data class MergeResult(
    val categories: List<Category>,
    val fixedCosts: List<FixedCost>,
    val transactions: List<Transaction>,
    val addedTransactions: Int,
    val skippedTransactions: Int,
    val addedCategories: Int,
    val addedFixedCosts: Int
)

private data class BackupJsonDto(
    val app: String?,
    val version: Int?,
    val exportedAt: String?,
    val settings: SettingsJsonDto?,
    val categories: List<CategoryJsonDto>?,
    val fixedCosts: List<FixedCostJsonDto>?,
    val transactions: List<TransactionJsonDto>?
)

private data class SettingsJsonDto(
    val language: String?,
    val theme: String?,
    val historyView: String?,
    val bufferPercent: Int?,
    val bufferTargetDays: Int?,
    val initialBalance: Long?,
    val backupReminderEnabled: Boolean?
)

private data class CategoryJsonDto(
    val id: String?,
    val name: String?,
    val type: String?
)

private data class FixedCostJsonDto(
    val id: String?,
    val name: String?,
    val monthlyAmount: Long?
)

private data class TransactionJsonDto(
    val id: String?,
    val date: String?,
    val type: String?,
    val amount: Long?,
    val categoryId: String?,
    val note: String?,
    val createdAt: String?
)

object BackupSerializer {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter: JsonAdapter<BackupJsonDto> =
        moshi.adapter(BackupJsonDto::class.java).indent("  ")

    fun exportFileName(todayIso: String): String = "kas-stabil-$todayIso.json"

    fun encode(
        settings: AppSettings,
        categories: List<Category>,
        fixedCosts: List<FixedCost>,
        transactions: List<Transaction>,
        exportedAtIso: String = DateUtils.nowUtcIso()
    ): String {
        val dto = BackupJsonDto(
            app = BACKUP_APP_ID,
            version = BACKUP_SCHEMA_VERSION,
            exportedAt = exportedAtIso,
            settings = SettingsJsonDto(
                language = settings.language,
                theme = settings.theme.wireValue,
                historyView = settings.historyView.wireValue,
                bufferPercent = settings.bufferPercent,
                bufferTargetDays = settings.bufferTargetDays,
                initialBalance = settings.initialBalance,
                backupReminderEnabled = settings.backupReminderEnabled
            ),
            categories = categories.map {
                CategoryJsonDto(
                    id = it.id,
                    name = it.name,
                    type = it.type.wireValue
                )
            },
            fixedCosts = fixedCosts.map {
                FixedCostJsonDto(
                    id = it.id,
                    name = it.name,
                    monthlyAmount = it.monthlyAmount
                )
            },
            transactions = transactions.map {
                TransactionJsonDto(
                    id = it.id,
                    date = it.date,
                    type = it.type.wireValue,
                    amount = it.amount,
                    categoryId = it.categoryId,
                    note = it.note,
                    createdAt = it.createdAt
                )
            }
        )
        return adapter.toJson(dto)
    }

    fun parseAndValidate(rawJson: String): BackupParseResult {
        if (rawJson.isBlank()) {
            return BackupParseResult.Error(
                BackupErrorReason.EMPTY_FILE,
                "File cadangan kosong."
            )
        }

        val dto = try {
            adapter.fromJson(rawJson)
        } catch (e: Exception) {
            return BackupParseResult.Error(
                BackupErrorReason.INVALID_JSON,
                "Format file JSON rusak atau tidak dapat dibaca."
            )
        } ?: return BackupParseResult.Error(
            BackupErrorReason.INVALID_JSON,
            "Isi file JSON tidak valid."
        )

        if (dto.app != BACKUP_APP_ID) {
            return BackupParseResult.Error(
                BackupErrorReason.WRONG_APP,
                "File ini bukan cadangan Kas Stabil (atribut app: \"${dto.app ?: "kosong"}\")."
            )
        }

        if (dto.version != BACKUP_SCHEMA_VERSION) {
            return BackupParseResult.Error(
                BackupErrorReason.UNSUPPORTED_VERSION,
                "Versi cadangan (${dto.version ?: "tidak diketahui"}) belum didukung. Hanya versi $BACKUP_SCHEMA_VERSION yang didukung."
            )
        }

        val settingsDto = dto.settings
        val bufferPercent = (settingsDto?.bufferPercent ?: 10).coerceIn(0, 100)
        val bufferTargetDays = (settingsDto?.bufferTargetDays ?: 14).coerceAtLeast(1)
        val initialBalance = settingsDto?.initialBalance ?: 0L

        val settings = AppSettings(
            language = settingsDto?.language?.takeIf { it.isNotBlank() } ?: "id",
            theme = ThemeMode.fromWire(settingsDto?.theme),
            historyView = HistoryViewMode.fromWire(settingsDto?.historyView),
            bufferPercent = bufferPercent,
            bufferTargetDays = bufferTargetDays,
            initialBalance = initialBalance,
            backupReminderEnabled = settingsDto?.backupReminderEnabled ?: true
        )

        val seenCatIds = HashSet<String>()
        val categories = ArrayList<Category>()
        for ((index, cat) in (dto.categories ?: emptyList()).withIndex()) {
            val id = cat.id?.trim()
            val name = cat.name?.trim()
            val type = TransactionType.fromWire(cat.type)
            if (id.isNullOrEmpty() || name.isNullOrEmpty() || type == null) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Data kategori ke-${index + 1} tidak lengkap atau tipe tidak dikenal."
                )
            }
            if (!seenCatIds.add(id)) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Ditemukan ID kategori duplikat: $id."
                )
            }
            categories.add(Category(id = id, name = name, type = type))
        }

        val seenFixedIds = HashSet<String>()
        val fixedCosts = ArrayList<FixedCost>()
        for ((index, fc) in (dto.fixedCosts ?: emptyList()).withIndex()) {
            val id = fc.id?.trim()
            val name = fc.name?.trim()
            val monthlyAmount = fc.monthlyAmount
            if (id.isNullOrEmpty() || name.isNullOrEmpty() || monthlyAmount == null || monthlyAmount <= 0L) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Data pos tetap ke-${index + 1} tidak valid (nominal harus lebih dari 0)."
                )
            }
            if (!seenFixedIds.add(id)) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Ditemukan ID pos tetap duplikat: $id."
                )
            }
            fixedCosts.add(FixedCost(id = id, name = name, monthlyAmount = monthlyAmount))
        }

        val seenTxIds = HashSet<String>()
        val transactions = ArrayList<Transaction>()
        for ((index, tx) in (dto.transactions ?: emptyList()).withIndex()) {
            val id = tx.id?.trim()
            val date = tx.date?.trim()
            val type = TransactionType.fromWire(tx.type)
            val amount = tx.amount
            if (id.isNullOrEmpty()) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Transaksi ke-${index + 1} tidak memiliki ID unik."
                )
            }
            if (date.isNullOrEmpty() || !DateUtils.isValidIsoDate(date)) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Tanggal transaksi ke-${index + 1} tidak valid (gunakan YYYY-MM-DD)."
                )
            }
            if (type == null) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Tipe transaksi ke-${index + 1} tidak dikenal."
                )
            }
            if (amount == null || amount <= 0L) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Nominal transaksi ke-${index + 1} harus bilangan bulat positif."
                )
            }
            if (!seenTxIds.add(id)) {
                return BackupParseResult.Error(
                    BackupErrorReason.INVALID_FIELD,
                    "Ditemukan ID transaksi duplikat: $id."
                )
            }
            transactions.add(
                Transaction(
                    id = id,
                    date = date,
                    type = type,
                    amount = amount,
                    categoryId = tx.categoryId?.takeIf { it.isNotBlank() },
                    note = tx.note ?: "",
                    createdAt = tx.createdAt?.takeIf { it.isNotBlank() } ?: "${date}T00:00:00Z"
                )
            )
        }

        val dates = transactions.map { it.date }.sorted()
        val exportedAt = dto.exportedAt?.takeIf { it.isNotBlank() } ?: DateUtils.nowUtcIso()

        val payload = BackupPayload(
            app = BACKUP_APP_ID,
            version = BACKUP_SCHEMA_VERSION,
            exportedAt = exportedAt,
            settings = settings,
            categories = categories,
            fixedCosts = fixedCosts,
            transactions = transactions
        )

        val preview = BackupPreview(
            transactionCount = transactions.size,
            categoryCount = categories.size,
            fixedCostCount = fixedCosts.size,
            earliestDate = dates.firstOrNull(),
            latestDate = dates.lastOrNull(),
            exportedAt = exportedAt,
            initialBalance = settings.initialBalance
        )

        return BackupParseResult.Success(payload = payload, preview = preview)
    }

    /**
     * Pure merge helper: skips any entity whose UUID already exists in existing data.
     */
    fun mergeData(
        existingCategories: List<Category>,
        existingFixedCosts: List<FixedCost>,
        existingTransactions: List<Transaction>,
        incoming: BackupPayload
    ): MergeResult {
        val catIds = existingCategories.mapTo(HashSet()) { it.id }
        val newCats = incoming.categories.filter { catIds.add(it.id) }

        val fixedIds = existingFixedCosts.mapTo(HashSet()) { it.id }
        val newFixed = incoming.fixedCosts.filter { fixedIds.add(it.id) }

        val txIds = existingTransactions.mapTo(HashSet()) { it.id }
        val newTx = incoming.transactions.filter { txIds.add(it.id) }
        val skippedTx = incoming.transactions.size - newTx.size

        return MergeResult(
            categories = existingCategories + newCats,
            fixedCosts = existingFixedCosts + newFixed,
            transactions = existingTransactions + newTx,
            addedTransactions = newTx.size,
            skippedTransactions = skippedTx,
            addedCategories = newCats.size,
            addedFixedCosts = newFixed.size
        )
    }
}
