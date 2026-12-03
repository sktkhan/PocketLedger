package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BudgetEntity
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.LedgerDirection
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class PartySummary(
    val party: PartyEntity,
    val totalGave: Double,
    val totalReceived: Double,
    /** Positive = You Will Get (Receivable), Negative = You Will Give (Payable) */
    val netBalance: Double,
    val entryCount: Int,
    val lastActivityTimestamp: Long
)

data class LedgerEntryWithRunningBalance(
    val entry: LedgerEntryEntity,
    val runningBalanceAfter: Double
)

data class BackupPayloadSnapshot(
    val transactions: List<TransactionEntity>,
    val parties: List<PartyEntity>,
    val ledgerEntries: List<LedgerEntryEntity>,
    val budgets: List<BudgetEntity>,
    val customCategories: List<CustomCategoryEntity>
)

class PocketLedgerRepository(private val db: AppDatabase) {
    private val transactionDao = db.transactionDao()
    private val partyDao = db.partyDao()
    private val ledgerEntryDao = db.ledgerEntryDao()
    private val budgetDao = db.budgetDao()
    private val customCategoryDao = db.customCategoryDao()

    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAllBudgets()
    val customCategories: Flow<List<CustomCategoryEntity>> = customCategoryDao.observeAll()

    val partySummaries: Flow<List<PartySummary>> = combine(
        partyDao.observeAllParties(),
        ledgerEntryDao.observeAllEntries()
    ) { parties, entries ->
        val entriesByParty = entries.groupBy { it.partyId }
        parties.map { party ->
            val list = entriesByParty[party.id].orEmpty()
            var gave = 0.0
            var received = 0.0
            var lastTs = party.createdAt
            for (e in list) {
                if (e.direction == LedgerDirection.GAVE_CREDIT) {
                    gave += e.amount
                } else {
                    received += e.amount
                }
                if (e.timestamp > lastTs) lastTs = e.timestamp
            }
            PartySummary(
                party = party,
                totalGave = gave,
                totalReceived = received,
                netBalance = gave - received,
                entryCount = list.size,
                lastActivityTimestamp = lastTs
            )
        }
    }

    fun observeParty(partyId: Long): Flow<PartyEntity?> = partyDao.observePartyById(partyId)

    fun observePartyEntriesWithBalance(partyId: Long): Flow<List<LedgerEntryWithRunningBalance>> {
        return ledgerEntryDao.observeEntriesForParty(partyId).combine(
            partyDao.observePartyById(partyId)
        ) { chronologicalEntries, _ ->
            var running = 0.0
            chronologicalEntries.map { entry ->
                running += if (entry.direction == LedgerDirection.GAVE_CREDIT) entry.amount else -entry.amount
                LedgerEntryWithRunningBalance(entry = entry, runningBalanceAfter = running)
            }.reversed()
        }
    }

    suspend fun insertTransaction(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun updateTransaction(transaction: TransactionEntity) =
        transactionDao.update(transaction)

    suspend fun deleteTransaction(transaction: TransactionEntity) =
        transactionDao.delete(transaction)

    suspend fun insertParty(party: PartyEntity): Long =
        partyDao.insert(party)

    suspend fun updateParty(party: PartyEntity) =
        partyDao.update(party)

    suspend fun deleteParty(party: PartyEntity) =
        partyDao.delete(party)

    suspend fun insertLedgerEntry(entry: LedgerEntryEntity): Long =
        ledgerEntryDao.insert(entry)

    suspend fun updateLedgerEntry(entry: LedgerEntryEntity) =
        ledgerEntryDao.update(entry)

    suspend fun deleteLedgerEntry(entry: LedgerEntryEntity) =
        ledgerEntryDao.delete(entry)

    suspend fun upsertBudget(category: String, limitAmount: Double) {
        if (limitAmount <= 0.0) {
            budgetDao.deleteByCategory(category)
        } else {
            budgetDao.upsert(BudgetEntity(category = category, limitAmount = limitAmount))
        }
    }

    suspend fun deleteBudget(category: String) =
        budgetDao.deleteByCategory(category)

    suspend fun addCustomCategory(category: CustomCategoryEntity) =
        customCategoryDao.insert(category)

    suspend fun createBackupSnapshot(): BackupPayloadSnapshot {
        return BackupPayloadSnapshot(
            transactions = transactionDao.getAllSnapshot(),
            parties = partyDao.getAllSnapshot(),
            ledgerEntries = ledgerEntryDao.getAllSnapshot(),
            budgets = budgetDao.getAllSnapshot(),
            customCategories = customCategoryDao.getAllSnapshot()
        )
    }

    suspend fun restoreBackupSnapshot(snapshot: BackupPayloadSnapshot) {
        db.withTransaction {
            ledgerEntryDao.deleteAll()
            partyDao.deleteAll()
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            customCategoryDao.deleteAll()

            if (snapshot.customCategories.isNotEmpty()) {
                customCategoryDao.insertAll(snapshot.customCategories)
            }
            if (snapshot.budgets.isNotEmpty()) {
                budgetDao.insertAll(snapshot.budgets)
            }
            if (snapshot.transactions.isNotEmpty()) {
                transactionDao.insertAll(snapshot.transactions)
            }
            if (snapshot.parties.isNotEmpty()) {
                partyDao.insertAll(snapshot.parties)
            }
            if (snapshot.ledgerEntries.isNotEmpty()) {
                ledgerEntryDao.insertAll(snapshot.ledgerEntries)
            }
        }
    }
}
