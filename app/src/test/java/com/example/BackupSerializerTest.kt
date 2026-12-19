package com.example

import com.example.domain.BackupErrorReason
import com.example.domain.BackupParseResult
import com.example.domain.BackupSerializer
import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.FixedCost
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun `export file name follows kas-stabil-YYYY-MM-DD pattern`() {
        assertEquals("kas-stabil-2026-12-19.json", BackupSerializer.exportFileName("2026-12-19"))
    }

    @Test
    fun `round trip encode and parse preserves all data`() {
        val settings = AppSettings(
            language = "id",
            theme = ThemeMode.DARK,
            historyView = HistoryViewMode.CARD,
            bufferPercent = 15,
            bufferTargetDays = 21,
            initialBalance = 250_000L,
            backupReminderEnabled = false
        )
        val categories = listOf(
            Category("c1", "Makan", TransactionType.EXPENSE),
            Category("c2", "Upah", TransactionType.INCOME)
        )
        val fixedCosts = listOf(FixedCost("f1", "Sewa", 600_000L))
        val transactions = listOf(
            Transaction("t1", "2026-12-18", TransactionType.INCOME, 150_000L, "c2", "Orderan", "2026-12-18T09:30:00Z"),
            Transaction("t2", "2026-12-19", TransactionType.EXPENSE, 25_000L, "c1", "Makan siang", "2026-12-19T12:00:00Z")
        )

        val json = BackupSerializer.encode(settings, categories, fixedCosts, transactions, "2026-12-19T10:00:00Z")
        val result = BackupSerializer.parseAndValidate(json)

        assertTrue(result is BackupParseResult.Success)
        val success = result as BackupParseResult.Success
        assertEquals(settings, success.payload.settings)
        assertEquals(categories, success.payload.categories)
        assertEquals(fixedCosts, success.payload.fixedCosts)
        assertEquals(transactions, success.payload.transactions)
        assertEquals(2, success.preview.transactionCount)
        assertEquals("2026-12-18", success.preview.earliestDate)
        assertEquals("2026-12-19", success.preview.latestDate)
    }

    @Test
    fun `parses strict v1 sample schema without optional initialBalance field`() {
        val sample = """
            {
              "app": "kas-stabil",
              "version": 1,
              "exportedAt": "2026-12-19T10:00:00Z",
              "settings": { "language": "id", "theme": "system", "historyView": "list", "bufferPercent": 10, "bufferTargetDays": 14 },
              "categories": [ { "id": "c1", "name": "Makan", "type": "expense" } ],
              "fixedCosts": [ { "id": "f1", "name": "Sewa", "monthlyAmount": 600000 } ],
              "transactions": [
                { "id": "t1", "date": "2026-12-19", "type": "income", "amount": 150000, "categoryId": null, "note": "", "createdAt": "2026-12-19T09:30:00Z" }
              ]
            }
        """.trimIndent()

        val result = BackupSerializer.parseAndValidate(sample)
        assertTrue(result is BackupParseResult.Success)
        val ok = result as BackupParseResult.Success
        assertEquals(0L, ok.payload.settings.initialBalance)
        assertEquals(1, ok.payload.transactions.size)
        assertEquals(150_000L, ok.payload.transactions[0].amount)
    }

    @Test
    fun `rejects empty corrupted wrong app and unsupported version files`() {
        val empty = BackupSerializer.parseAndValidate("   ")
        assertEquals(BackupErrorReason.EMPTY_FILE, (empty as BackupParseResult.Error).reason)

        val broken = BackupSerializer.parseAndValidate("{not valid json")
        assertEquals(BackupErrorReason.INVALID_JSON, (broken as BackupParseResult.Error).reason)

        val wrongApp = BackupSerializer.parseAndValidate("""{"app":"other-app","version":1}""")
        assertEquals(BackupErrorReason.WRONG_APP, (wrongApp as BackupParseResult.Error).reason)

        val wrongVersion = BackupSerializer.parseAndValidate("""{"app":"kas-stabil","version":99}""")
        assertEquals(BackupErrorReason.UNSUPPORTED_VERSION, (wrongVersion as BackupParseResult.Error).reason)
    }

    @Test
    fun `rejects non positive amount invalid date and duplicate transaction ids`() {
        val negativeAmount = """
            {
              "app": "kas-stabil", "version": 1, "exportedAt": "2026-12-19T10:00:00Z",
              "transactions": [
                { "id": "t1", "date": "2026-12-19", "type": "expense", "amount": -1000, "categoryId": null, "note": "", "createdAt": "2026-12-19T09:30:00Z" }
              ]
            }
        """.trimIndent()
        assertEquals(BackupErrorReason.INVALID_FIELD, (BackupSerializer.parseAndValidate(negativeAmount) as BackupParseResult.Error).reason)

        val badDate = """
            {
              "app": "kas-stabil", "version": 1, "exportedAt": "2026-12-19T10:00:00Z",
              "transactions": [
                { "id": "t1", "date": "2026-02-30", "type": "income", "amount": 50000, "categoryId": null, "note": "", "createdAt": "2026-12-19T09:30:00Z" }
              ]
            }
        """.trimIndent()
        assertEquals(BackupErrorReason.INVALID_FIELD, (BackupSerializer.parseAndValidate(badDate) as BackupParseResult.Error).reason)

        val dupIds = """
            {
              "app": "kas-stabil", "version": 1, "exportedAt": "2026-12-19T10:00:00Z",
              "transactions": [
                { "id": "t1", "date": "2026-12-19", "type": "income", "amount": 50000, "categoryId": null, "note": "", "createdAt": "2026-12-19T09:30:00Z" },
                { "id": "t1", "date": "2026-12-19", "type": "expense", "amount": 10000, "categoryId": null, "note": "", "createdAt": "2026-12-19T10:30:00Z" }
              ]
            }
        """.trimIndent()
        assertEquals(BackupErrorReason.INVALID_FIELD, (BackupSerializer.parseAndValidate(dupIds) as BackupParseResult.Error).reason)
    }

    @Test
    fun `mergeData skips duplicate UUIDs and appends new records`() {
        val existingTx = listOf(
            Transaction("t1", "2026-12-18", TransactionType.INCOME, 100_000L, null, "Lama", "2026-12-18T08:00:00Z")
        )
        val json = BackupSerializer.encode(
            settings = AppSettings(),
            categories = listOf(Category("c1", "Makan", TransactionType.EXPENSE)),
            fixedCosts = listOf(FixedCost("f1", "Listrik", 200_000L)),
            transactions = listOf(
                Transaction("t1", "2026-12-18", TransactionType.INCOME, 999_999L, null, "Duplikat", "2026-12-18T08:00:00Z"),
                Transaction("t2", "2026-12-19", TransactionType.EXPENSE, 20_000L, "c1", "Baru", "2026-12-19T08:00:00Z")
            )
        )
        val parsed = (BackupSerializer.parseAndValidate(json) as BackupParseResult.Success).payload
        val merged = BackupSerializer.mergeData(emptyList(), emptyList(), existingTx, parsed)

        assertEquals(1, merged.addedTransactions)
        assertEquals(1, merged.skippedTransactions)
        assertEquals(2, merged.transactions.size)
        assertEquals(100_000L, merged.transactions.first { it.id == "t1" }.amount) // kept existing
        assertEquals(1, merged.addedCategories)
        assertEquals(1, merged.addedFixedCosts)
    }
}
