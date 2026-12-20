package com.example

import com.example.domain.BACKUP_SCHEMA_VERSION
import com.example.domain.BackupErrorReason
import com.example.domain.BackupParseResult
import com.example.domain.BackupSerializer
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun `export file name follows kas-stabil-YYYY-MM-DD pattern`() {
        assertEquals("kas-stabil-2026-12-19.json", BackupSerializer.exportFileName("2026-12-19"))
    }

    @Test
    fun `round trip v2 encode and parse preserves all data including debts and payments`() {
        val settings = AppSettings(
            language = "id",
            theme = ThemeMode.DARK,
            historyView = HistoryViewMode.CARD,
            bufferPercent = 15,
            bufferTargetDays = 21,
            initialBalance = 250_000L,
            backupReminderEnabled = false,
            dueReminderEnabled = true
        )
        val categories = listOf(
            Category("c1", "Makan", TransactionType.EXPENSE),
            Category("c2", "Upah", TransactionType.INCOME)
        )
        val fixedCosts = listOf(FixedCost("f1", "Sewa", 600_000L))
        val transactions = listOf(
            Transaction("t1", "2026-12-18", TransactionType.INCOME, 150_000L, "c2", "Orderan", "2026-12-18T09:30:00Z"),
            Transaction("t2", "2026-12-19", TransactionType.EXPENSE, 100_000L, "c1", "Cicil", "2026-12-19T12:00:00Z", debtId = "d1")
        )
        val debts = listOf(
            DebtRecord(
                id = "d1",
                kind = DebtKind.DEBT,
                person = "Budi",
                totalAmount = 500_000L,
                createdAt = "2026-12-19",
                dueDate = "2027-01-10",
                note = "Pinjaman modal",
                status = DebtStatus.OPEN,
                payments = listOf(
                    DebtPayment("p1", "d1", "2026-12-19", 100_000L, "Cicilan 1", transactionId = "t2")
                )
            )
        )

        val json = BackupSerializer.encode(
            settings = settings,
            categories = categories,
            fixedCosts = fixedCosts,
            transactions = transactions,
            debts = debts,
            exportedAtIso = "2026-12-19T10:00:00Z"
        )
        assertTrue(json.contains("\"version\": 2"))

        val result = BackupSerializer.parseAndValidate(json)
        assertTrue(result is BackupParseResult.Success)
        val success = result as BackupParseResult.Success
        assertEquals(BACKUP_SCHEMA_VERSION, success.payload.version)
        assertEquals(2, success.payload.sourceVersion)
        assertFalse(success.preview.migratedFromV1)
        assertTrue(success.preview.warnings.isEmpty())
        assertEquals(settings, success.payload.settings)
        assertEquals(categories, success.payload.categories)
        assertEquals(fixedCosts, success.payload.fixedCosts)
        assertEquals(transactions, success.payload.transactions)
        assertEquals(debts, success.payload.debts)
        assertEquals(1, success.preview.debtCount)
        assertEquals(0, success.preview.receivableCount)
        assertEquals(1, success.preview.paymentCount)
    }

    @Test
    fun `migrates legacy v1 backup to v2 with empty debts and intact old data`() {
        val sampleV1 = """
            {
              "app": "kas-stabil",
              "version": 1,
              "exportedAt": "2026-12-19T10:00:00Z",
              "settings": { "language": "id", "theme": "system", "historyView": "list", "bufferPercent": 10, "bufferTargetDays": 14 },
              "categories": [ { "id": "c1", "name": "Makan", "type": "expense" } ],
              "fixedCosts": [ { "id": "f1", "name": "Sewa", "monthlyAmount": 600000 } ],
              "transactions": [
                { "id": "t1", "date": "2026-12-19", "type": "income", "amount": 150000, "categoryId": null, "note": "Kerja", "createdAt": "2026-12-19T09:30:00Z" }
              ]
            }
        """.trimIndent()

        val result = BackupSerializer.parseAndValidate(sampleV1)
        assertTrue(result is BackupParseResult.Success)
        val ok = result as BackupParseResult.Success
        assertEquals(BACKUP_SCHEMA_VERSION, ok.payload.version)
        assertEquals(1, ok.payload.sourceVersion)
        assertTrue(ok.preview.migratedFromV1)
        assertTrue(ok.payload.debts.isEmpty())
        assertEquals(0L, ok.payload.settings.initialBalance)
        assertTrue(ok.payload.settings.dueReminderEnabled)
        assertEquals(1, ok.payload.transactions.size)
        assertEquals(150_000L, ok.payload.transactions[0].amount)
        assertNull(ok.payload.transactions[0].debtId)
    }

    @Test
    fun `rejects empty corrupted wrong app and unsupported version files`() {
        val empty = BackupSerializer.parseAndValidate("   ")
        assertEquals(BackupErrorReason.EMPTY_FILE, (empty as BackupParseResult.Error).reason)

        val broken = BackupSerializer.parseAndValidate("{not valid json")
        assertEquals(BackupErrorReason.INVALID_JSON, (broken as BackupParseResult.Error).reason)

        val wrongApp = BackupSerializer.parseAndValidate("""{"app":"other-app","version":2}""")
        assertEquals(BackupErrorReason.WRONG_APP, (wrongApp as BackupParseResult.Error).reason)

        val wrongVersion = BackupSerializer.parseAndValidate("""{"app":"kas-stabil","version":99}""")
        assertEquals(BackupErrorReason.UNSUPPORTED_VERSION, (wrongVersion as BackupParseResult.Error).reason)
    }

    @Test
    fun `rejects overpayment and non positive debt payment amounts`() {
        val overpaid = """
            {
              "app": "kas-stabil", "version": 2, "exportedAt": "2026-12-19T10:00:00Z",
              "debts": [
                {
                  "id": "d1", "kind": "debt", "person": "Budi", "totalAmount": 200000,
                  "createdAt": "2026-12-19", "dueDate": "2027-01-10", "note": "", "status": "open",
                  "payments": [
                    { "id": "p1", "date": "2026-12-20", "amount": 150000, "note": "", "transactionId": null },
                    { "id": "p2", "date": "2026-12-21", "amount": 100000, "note": "", "transactionId": null }
                  ]
                }
              ]
            }
        """.trimIndent()
        assertEquals(BackupErrorReason.INVALID_FIELD, (BackupSerializer.parseAndValidate(overpaid) as BackupParseResult.Error).reason)

        val zeroPayment = """
            {
              "app": "kas-stabil", "version": 2, "exportedAt": "2026-12-19T10:00:00Z",
              "debts": [
                {
                  "id": "d1", "kind": "receivable", "person": "Siti", "totalAmount": 100000,
                  "createdAt": "2026-12-19", "status": "open",
                  "payments": [
                    { "id": "p1", "date": "2026-12-20", "amount": 0, "note": "", "transactionId": null }
                  ]
                }
              ]
            }
        """.trimIndent()
        assertEquals(BackupErrorReason.INVALID_FIELD, (BackupSerializer.parseAndValidate(zeroPayment) as BackupParseResult.Error).reason)
    }

    @Test
    fun `missing transactionId on payment is cleared with warning without crashing`() {
        val json = """
            {
              "app": "kas-stabil", "version": 2, "exportedAt": "2026-12-19T10:00:00Z",
              "transactions": [],
              "debts": [
                {
                  "id": "d1", "kind": "debt", "person": "Budi", "totalAmount": 500000,
                  "createdAt": "2026-12-19", "dueDate": "2027-01-10", "note": "", "status": "open",
                  "payments": [
                    { "id": "p1", "date": "2026-12-25", "amount": 100000, "note": "", "transactionId": "missing-tx-99" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = BackupSerializer.parseAndValidate(json)
        assertTrue(result is BackupParseResult.Success)
        val ok = result as BackupParseResult.Success
        assertEquals(1, ok.preview.warnings.size)
        assertTrue(ok.preview.warnings[0].contains("missing-tx-99"))
        assertNull(ok.payload.debts[0].payments[0].transactionId)
    }

    @Test
    fun `mergeData skips duplicate debt and payment ids while merging new payments`() {
        val existingDebt = DebtRecord(
            id = "d1",
            kind = DebtKind.DEBT,
            person = "Budi",
            totalAmount = 500_000L,
            createdAt = "2026-12-10",
            payments = listOf(DebtPayment("p1", "d1", "2026-12-12", 100_000L, "Awal", null))
        )
        val incomingJson = BackupSerializer.encode(
            settings = AppSettings(),
            categories = emptyList(),
            fixedCosts = emptyList(),
            transactions = emptyList(),
            debts = listOf(
                existingDebt.copy(
                    payments = listOf(
                        DebtPayment("p1", "d1", "2026-12-12", 100_000L, "Dup", null),
                        DebtPayment("p2", "d1", "2026-12-15", 150_000L, "Baru", null)
                    )
                ),
                DebtRecord(
                    id = "d2",
                    kind = DebtKind.RECEIVABLE,
                    person = "Siti",
                    totalAmount = 200_000L,
                    createdAt = "2026-12-18"
                )
            )
        )
        val incoming = (BackupSerializer.parseAndValidate(incomingJson) as BackupParseResult.Success).payload
        val merged = BackupSerializer.mergeData(
            existingCategories = emptyList(),
            existingFixedCosts = emptyList(),
            existingTransactions = emptyList(),
            existingDebts = listOf(existingDebt),
            incoming = incoming
        )

        assertEquals(2, merged.debts.size)
        assertEquals(1, merged.addedDebts)
        assertEquals(1, merged.skippedDebts)
        assertEquals(1, merged.addedPayments)
        assertEquals(1, merged.skippedPayments)
        val d1 = merged.debts.first { it.id == "d1" }
        assertEquals(250_000L, d1.paidAmount)
        assertEquals(250_000L, d1.remainingAmount)
    }
}
