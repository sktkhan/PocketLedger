package com.example

import com.example.ads.InterstitialCooldownTracker
import com.example.data.local.BudgetEntity
import com.example.data.local.LedgerDirection
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.BackupPayloadSnapshot
import com.example.export.BackupManager
import com.example.export.BackupValidationResult
import com.example.export.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketLedgerUnitTest {

    @Test
    fun `currency formatting formats PKR and USD cleanly`() {
        assertEquals("Rs 12,500", CurrencyCatalog.format(12500.0, "PKR"))
        assertEquals("$1,234.50", CurrencyCatalog.format(1234.5, "USD"))
        assertEquals("-$50.00", CurrencyCatalog.format(-50.0, "USD"))
        assertEquals("+$50.00", CurrencyCatalog.format(50.0, "USD", includeSign = true))
    }

    @Test
    fun `csv exporter escapes commas and quotes properly`() {
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                amount = 250.5,
                category = "Food",
                note = "Lunch, \"Special\" platter",
                timestamp = 1700000000000L
            )
        )
        val csv = CsvExporter.buildTransactionsCsv(txs, "PKR")
        assertTrue(csv.startsWith("ID,Date,Type,Category,Amount,Currency,Note"))
        assertTrue(csv.contains("\"Lunch, \"\"Special\"\" platter\""))
        assertTrue(csv.contains(",EXPENSE,Food,250.50,PKR,"))
    }

    @Test
    fun `backup manager roundtrip succeeds and rejects corrupted files`() {
        val snapshot = BackupPayloadSnapshot(
            transactions = listOf(
                TransactionEntity(id = 1L, type = TransactionType.INCOME, amount = 5000.0, category = "Salary", note = "Monthly")
            ),
            parties = listOf(
                PartyEntity(id = 10L, name = "Ali Khan", phoneNote = "0300-0000000", note = "Supplier")
            ),
            ledgerEntries = listOf(
                LedgerEntryEntity(id = 100L, partyId = 10L, direction = LedgerDirection.GAVE_CREDIT, amount = 1500.0, note = "Advance")
            ),
            budgets = listOf(BudgetEntity(category = "Food", limitAmount = 10000.0)),
            customCategories = emptyList()
        )

        val json = BackupManager.encodeBackup(snapshot, "PKR", "DARK")
        val validResult = BackupManager.decodeAndValidateBackup(json)
        assertTrue(validResult is BackupValidationResult.Valid)
        val parsed = (validResult as BackupValidationResult.Valid).backup
        assertEquals(1, parsed.transactions.size)
        assertEquals(1, parsed.parties.size)
        assertEquals(1, parsed.ledgerEntries.size)

        val invalidApp = json.replace("com.smarttools.pocketledger", "com.other.app")
        assertTrue(BackupManager.decodeAndValidateBackup(invalidApp) is BackupValidationResult.Invalid)
        assertTrue(BackupManager.decodeAndValidateBackup("{bad json") is BackupValidationResult.Invalid)
    }

    @Test
    fun `interstitial cooldown requires both 90 seconds and 3 actions`() {
        var now = 1_000_000L
        val tracker = InterstitialCooldownTracker(
            minIntervalMs = 90_000L,
            minActions = 3,
            clock = { now }
        )

        // 3 actions too quickly (only 10s elapsed) -> false
        tracker.recordCompletedAction()
        tracker.recordCompletedAction()
        tracker.recordCompletedAction()
        now += 10_000L
        assertFalse(tracker.isCooldownSatisfied())

        // Wait until >= 90s elapsed -> true
        now += 80_000L
        assertTrue(tracker.isCooldownSatisfied())

        // Mark shown resets action count and timestamp
        tracker.markInterstitialShown()
        assertFalse(tracker.isCooldownSatisfied())

        // Wait 120s with only 2 actions -> false
        now += 120_000L
        tracker.recordCompletedAction()
        tracker.recordCompletedAction()
        assertFalse(tracker.isCooldownSatisfied())

        // 3rd action -> true
        tracker.recordCompletedAction()
        assertTrue(tracker.isCooldownSatisfied())
    }
}
