package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BudgetEntity
import com.example.data.local.LedgerDirection
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.BackupPayloadSnapshot
import com.example.data.repository.PocketLedgerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PocketLedgerDatabaseTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PocketLedgerRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PocketLedgerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `party running balance and transactional restore work offline`() = runTest {
        val partyId = repository.insertParty(PartyEntity(name = "Usman Traders", phoneNote = "0301-1234567"))
        repository.insertLedgerEntry(
            LedgerEntryEntity(partyId = partyId, direction = LedgerDirection.GAVE_CREDIT, amount = 2000.0, timestamp = 100L)
        )
        repository.insertLedgerEntry(
            LedgerEntryEntity(partyId = partyId, direction = LedgerDirection.RECEIVED_PAYMENT, amount = 750.0, timestamp = 200L)
        )

        val summaries = repository.partySummaries.first()
        assertEquals(1, summaries.size)
        assertEquals(1250.0, summaries.first().netBalance, 0.001)

        val entries = repository.observePartyEntriesWithBalance(partyId).first()
        assertEquals(2, entries.size)
        // Reversed (newest first): latest running balance = 1250.0, earlier = 2000.0
        assertEquals(1250.0, entries[0].runningBalanceAfter, 0.001)
        assertEquals(2000.0, entries[1].runningBalanceAfter, 0.001)

        // Test atomic backup restore replacing existing records
        val restoredTx = TransactionEntity(
            id = 5L,
            type = TransactionType.EXPENSE,
            amount = 400.0,
            category = "Food",
            note = "Dinner"
        )
        repository.restoreBackupSnapshot(
            BackupPayloadSnapshot(
                transactions = listOf(restoredTx),
                parties = emptyList(),
                ledgerEntries = emptyList(),
                budgets = listOf(BudgetEntity(category = "Food", limitAmount = 5000.0)),
                customCategories = emptyList()
            )
        )

        assertEquals(1, repository.transactions.first().size)
        assertEquals(0, repository.partySummaries.first().size)
        assertEquals(5000.0, repository.budgets.first().first().limitAmount, 0.001)
    }
}
