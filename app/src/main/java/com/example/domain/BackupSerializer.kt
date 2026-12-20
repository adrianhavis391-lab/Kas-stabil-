package com.example.domain

import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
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
const val BACKUP_SCHEMA_VERSION = 2
const val BACKUP_LEGACY_SCHEMA_VERSION = 1

data class BackupPayload(
    val app: String = BACKUP_APP_ID,
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAt: String,
    val settings: AppSettings,
    val categories: List<Category>,
    val fixedCosts: List<FixedCost>,
    val transactions: List<Transaction>,
    val debts: List<DebtRecord> = emptyList(),
    val sourceVersion: Int = BACKUP_SCHEMA_VERSION,
    val warnings: List<String> = emptyList()
)

data class BackupPreview(
    val transactionCount: Int,
    val categoryCount: Int,
    val fixedCostCount: Int,
    val debtCount: Int = 0,
    val receivableCount: Int = 0,
    val paymentCount: Int = 0,
    val earliestDate: String?,
    val latestDate: String?,
    val exportedAt: String,
    val initialBalance: Long,
    val sourceVersion: Int = BACKUP_SCHEMA_VERSION,
    val migratedFromV1: Boolean = false,
    val warnings: List<String> = emptyList()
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
    val debts: List<DebtRecord>,
    val addedTransactions: Int,
    val skippedTransactions: Int,
    val addedCategories: Int,
    val addedFixedCosts: Int,
    val addedDebts: Int,
    val skippedDebts: Int,
    val addedPayments: Int,
    val skippedPayments: Int
)

private data class BackupJsonDto(
    val app: String?,
    val version: Int?,
    val exportedAt: String?,
    val settings: SettingsJsonDto?,
    val categories: List<CategoryJsonDto>?,
    val fixedCosts: List<FixedCostJsonDto>?,
    val transactions: List<TransactionJsonDto>?,
    val debts: List<DebtJsonDto>?
)

private data class SettingsJsonDto(
    val language: String?,
    val theme: String?,
    val historyView: String?,
    val bufferPercent: Int?,
    val bufferTargetDays: Int?,
    val initialBalance: Long?,
    val backupReminderEnabled: Boolean?,
    val dueReminderEnabled: Boolean?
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
    val createdAt: String?,
    val debtId: String?
)

private data class DebtJsonDto(
    val id: String?,
    val kind: String?,
    val person: String?,
    val totalAmount: Long?,
    val createdAt: String?,
    val dueDate: String?,
    val note: String?,
    val status: String?,
    val payments: List<DebtPaymentJsonDto>?
)

private data class DebtPaymentJsonDto(
    val id: String?,
    val date: String?,
    val amount: Long?,
    val note: String?,
    val transactionId: String?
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
        debts: List<DebtRecord> = emptyList(),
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
                backupReminderEnabled = settings.backupReminderEnabled,
                dueReminderEnabled = settings.dueReminderEnabled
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
                    createdAt = it.createdAt,
                    debtId = it.debtId
                )
            },
            debts = debts.map { debt ->
                DebtJsonDto(
                    id = debt.id,
                    kind = debt.kind.wireValue,
                    person = debt.person,
                    totalAmount = debt.totalAmount,
                    createdAt = debt.createdAt,
                    dueDate = debt.dueDate,
                    note = debt.note,
                    status = debt.status.wireValue,
                    payments = debt.payments.map { p ->
                        DebtPaymentJsonDto(
                            id = p.id,
                            date = p.date,
                            amount = p.amount,
                            note = p.note,
                            transactionId = p.transactionId
                        )
                    }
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
        } catch (_: Exception) {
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

        val sourceVersion = dto.version
        if (sourceVersion != BACKUP_LEGACY_SCHEMA_VERSION && sourceVersion != BACKUP_SCHEMA_VERSION) {
            return BackupParseResult.Error(
                BackupErrorReason.UNSUPPORTED_VERSION,
                "Versi cadangan (${sourceVersion ?: "tidak diketahui"}) belum didukung. Hanya versi $BACKUP_LEGACY_SCHEMA_VERSION atau $BACKUP_SCHEMA_VERSION yang didukung."
            )
        }

        val migratedFromV1 = sourceVersion == BACKUP_LEGACY_SCHEMA_VERSION
        val warnings = ArrayList<String>()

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
            backupReminderEnabled = settingsDto?.backupReminderEnabled ?: true,
            dueReminderEnabled = settingsDto?.dueReminderEnabled ?: true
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
                    createdAt = tx.createdAt?.takeIf { it.isNotBlank() } ?: "${date}T00:00:00Z",
                    debtId = if (migratedFromV1) null else tx.debtId?.takeIf { it.isNotBlank() }
                )
            )
        }

        val seenDebtIds = HashSet<String>()
        val seenPaymentIds = HashSet<String>()
        val debts = ArrayList<DebtRecord>()
        if (!migratedFromV1) {
            for ((dIndex, d) in (dto.debts ?: emptyList()).withIndex()) {
                val id = d.id?.trim()
                val kind = DebtKind.fromWire(d.kind)
                val person = d.person?.trim()
                val totalAmount = d.totalAmount
                val createdAt = d.createdAt?.trim()
                val dueDate = d.dueDate?.trim()?.takeIf { it.isNotEmpty() }
                val rawStatus = d.status?.let { DebtStatus.fromWire(it) } ?: DebtStatus.OPEN

                if (id.isNullOrEmpty()) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Catatan hutang/piutang ke-${dIndex + 1} tidak memiliki ID unik."
                    )
                }
                if (!seenDebtIds.add(id)) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Ditemukan ID hutang/piutang duplikat: $id."
                    )
                }
                if (kind == null) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Jenis hutang/piutang ke-${dIndex + 1} tidak dikenal."
                    )
                }
                if (person.isNullOrEmpty()) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Nama orang pada catatan hutang/piutang ke-${dIndex + 1} tidak boleh kosong."
                    )
                }
                if (totalAmount == null || totalAmount <= 0L) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Total nominal hutang/piutang ke-${dIndex + 1} harus bilangan bulat positif."
                    )
                }
                if (createdAt.isNullOrEmpty() || !DateUtils.isValidIsoDate(createdAt)) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Tanggal dibuat catatan hutang/piutang ke-${dIndex + 1} tidak valid (gunakan YYYY-MM-DD)."
                    )
                }
                if (dueDate != null && !DateUtils.isValidIsoDate(dueDate)) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Tanggal jatuh tempo catatan hutang/piutang ke-${dIndex + 1} tidak valid (gunakan YYYY-MM-DD)."
                    )
                }
                if (d.status != null && DebtStatus.fromWire(d.status) == null) {
                    return BackupParseResult.Error(
                        BackupErrorReason.INVALID_FIELD,
                        "Status catatan hutang/piutang ke-${dIndex + 1} tidak dikenal."
                    )
                }

                val payments = ArrayList<DebtPayment>()
                var paidSum = 0L
                for ((pIndex, p) in (d.payments ?: emptyList()).withIndex()) {
                    val pid = p.id?.trim()
                    val pDate = p.date?.trim()
                    val pAmount = p.amount
                    if (pid.isNullOrEmpty()) {
                        return BackupParseResult.Error(
                            BackupErrorReason.INVALID_FIELD,
                            "Pembayaran ke-${pIndex + 1} pada \"$person\" tidak memiliki ID unik."
                        )
                    }
                    if (!seenPaymentIds.add(pid)) {
                        return BackupParseResult.Error(
                            BackupErrorReason.INVALID_FIELD,
                            "Ditemukan ID pembayaran duplikat: $pid."
                        )
                    }
                    if (pDate.isNullOrEmpty() || !DateUtils.isValidIsoDate(pDate)) {
                        return BackupParseResult.Error(
                            BackupErrorReason.INVALID_FIELD,
                            "Tanggal pembayaran ke-${pIndex + 1} pada \"$person\" tidak valid."
                        )
                    }
                    if (pAmount == null || pAmount <= 0L) {
                        return BackupParseResult.Error(
                            BackupErrorReason.INVALID_FIELD,
                            "Nominal pembayaran ke-${pIndex + 1} pada \"$person\" harus bilangan bulat positif."
                        )
                    }
                    paidSum += pAmount
                    if (paidSum > totalAmount) {
                        return BackupParseResult.Error(
                            BackupErrorReason.INVALID_FIELD,
                            "Total pembayaran pada \"$person\" melebihi jumlah catatan."
                        )
                    }

                    val rawTxId = p.transactionId?.trim()?.takeIf { it.isNotEmpty() }
                    val resolvedTxId = if (rawTxId != null && rawTxId !in seenTxIds) {
                        warnings.add("Tautan transaksi \"$rawTxId\" pada pembayaran \"$person\" tidak ditemukan dan diabaikan.")
                        null
                    } else {
                        rawTxId
                    }

                    payments.add(
                        DebtPayment(
                            id = pid,
                            debtId = id,
                            date = pDate,
                            amount = pAmount,
                            note = p.note ?: "",
                            transactionId = resolvedTxId
                        )
                    )
                }

                // Normalize bad status on debt (only receivables may be marked bad)
                val safeStatus = when {
                    paidSum >= totalAmount -> DebtStatus.PAID
                    kind == DebtKind.DEBT && rawStatus == DebtStatus.BAD -> DebtStatus.OPEN
                    else -> rawStatus
                }

                debts.add(
                    DebtRecord(
                        id = id,
                        kind = kind,
                        person = person,
                        totalAmount = totalAmount,
                        createdAt = createdAt,
                        dueDate = dueDate,
                        note = d.note ?: "",
                        status = safeStatus,
                        payments = payments
                    )
                )
            }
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
            transactions = transactions,
            debts = debts,
            sourceVersion = sourceVersion,
            warnings = warnings
        )

        val preview = BackupPreview(
            transactionCount = transactions.size,
            categoryCount = categories.size,
            fixedCostCount = fixedCosts.size,
            debtCount = debts.count { it.kind == DebtKind.DEBT },
            receivableCount = debts.count { it.kind == DebtKind.RECEIVABLE },
            paymentCount = debts.sumOf { it.payments.size },
            earliestDate = dates.firstOrNull(),
            latestDate = dates.lastOrNull(),
            exportedAt = exportedAt,
            initialBalance = settings.initialBalance,
            sourceVersion = sourceVersion,
            migratedFromV1 = migratedFromV1,
            warnings = warnings
        )

        return BackupParseResult.Success(payload = payload, preview = preview)
    }

    /**
     * Pure merge helper: skips any entity whose ID already exists in existing data.
     * For existing debts, any non-duplicate incoming payments that still fit within totalAmount are merged.
     */
    fun mergeData(
        existingCategories: List<Category>,
        existingFixedCosts: List<FixedCost>,
        existingTransactions: List<Transaction>,
        existingDebts: List<DebtRecord> = emptyList(),
        incoming: BackupPayload
    ): MergeResult {
        val catIds = existingCategories.mapTo(HashSet()) { it.id }
        val newCats = incoming.categories.filter { catIds.add(it.id) }

        val fixedIds = existingFixedCosts.mapTo(HashSet()) { it.id }
        val newFixed = incoming.fixedCosts.filter { fixedIds.add(it.id) }

        val txIds = existingTransactions.mapTo(HashSet()) { it.id }
        val newTx = incoming.transactions.filter { txIds.add(it.id) }
        val skippedTx = incoming.transactions.size - newTx.size

        val existingDebtMap = existingDebts.associateBy { it.id }.toMutableMap()
        val existingPaymentIds = existingDebts.flatMap { it.payments }.mapTo(HashSet()) { it.id }
        var addedDebts = 0
        var skippedDebts = 0
        var addedPayments = 0
        var skippedPayments = 0

        for (incomingDebt in incoming.debts) {
            val current = existingDebtMap[incomingDebt.id]
            if (current == null) {
                val uniquePayments = incomingDebt.payments.filter { existingPaymentIds.add(it.id) }
                addedPayments += uniquePayments.size
                skippedPayments += incomingDebt.payments.size - uniquePayments.size
                val status = DebtTransactionSync.recomputeStatus(
                    currentStatus = incomingDebt.status,
                    kind = incomingDebt.kind,
                    totalAmount = incomingDebt.totalAmount,
                    payments = uniquePayments
                )
                existingDebtMap[incomingDebt.id] = incomingDebt.copy(status = status, payments = uniquePayments)
                addedDebts++
            } else {
                skippedDebts++
                var runningPaid = current.paidAmount
                val mergedNewPayments = ArrayList<DebtPayment>()
                for (p in incomingDebt.payments) {
                    if (existingPaymentIds.contains(p.id) || runningPaid + p.amount > current.totalAmount) {
                        skippedPayments++
                    } else {
                        existingPaymentIds.add(p.id)
                        mergedNewPayments.add(p.copy(debtId = current.id))
                        runningPaid += p.amount
                        addedPayments++
                    }
                }
                if (mergedNewPayments.isNotEmpty()) {
                    val allPayments = current.payments + mergedNewPayments
                    val newStatus = DebtTransactionSync.recomputeStatus(
                        currentStatus = current.status,
                        kind = current.kind,
                        totalAmount = current.totalAmount,
                        payments = allPayments
                    )
                    existingDebtMap[current.id] = current.copy(status = newStatus, payments = allPayments)
                }
            }
        }

        return MergeResult(
            categories = existingCategories + newCats,
            fixedCosts = existingFixedCosts + newFixed,
            transactions = existingTransactions + newTx,
            debts = existingDebtMap.values.toList(),
            addedTransactions = newTx.size,
            skippedTransactions = skippedTx,
            addedCategories = newCats.size,
            addedFixedCosts = newFixed.size,
            addedDebts = addedDebts,
            skippedDebts = skippedDebts,
            addedPayments = addedPayments,
            skippedPayments = skippedPayments
        )
    }
}
