package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppConstants
import com.example.DateFormatters
import com.example.data.local.AppDatabase
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.LedgerDirection
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.BackupPayloadSnapshot
import com.example.data.repository.LedgerEntryWithRunningBalance
import com.example.data.repository.PartySummary
import com.example.data.repository.PocketLedgerRepository
import com.example.export.BackupManager
import com.example.export.BackupValidationResult
import com.example.export.CsvExporter
import com.example.export.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class HomeFilterChip(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSE("Expense"),
    TODAY("Today"),
    THIS_MONTH("This Month")
}

enum class LedgerFilter(val label: String) {
    ALL("All"),
    RECEIVABLE("You Will Get"),
    PAYABLE("You Will Give"),
    SETTLED("Settled")
}

enum class BudgetStatus {
    NO_LIMIT,
    ON_TRACK,
    APPROACHING,
    EXCEEDED
}

data class CategoryBudgetItem(
    val category: String,
    val spentAmount: Double,
    val limitAmount: Double?,
    val percentageUsed: Float,
    val remainingAmount: Double?,
    val status: BudgetStatus
)

data class HomeUiState(
    val totalIncomeAllTime: Double = 0.0,
    val totalExpenseAllTime: Double = 0.0,
    val netBalance: Double = 0.0,
    val thisMonthIncome: Double = 0.0,
    val thisMonthExpense: Double = 0.0,
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val allTransactionsCount: Int = 0,
    val searchQuery: String = "",
    val selectedChip: HomeFilterChip = HomeFilterChip.ALL,
    val selectedCategory: String? = null,
    val expenseCategories: List<String> = AppConstants.DEFAULT_EXPENSE_CATEGORIES,
    val incomeCategories: List<String> = AppConstants.DEFAULT_INCOME_CATEGORIES
)

data class LedgerUiState(
    val parties: List<PartySummary> = emptyList(),
    val filteredParties: List<PartySummary> = emptyList(),
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val searchQuery: String = "",
    val selectedFilter: LedgerFilter = LedgerFilter.ALL
)

data class BudgetsUiState(
    val selectedYear: Int = DateFormatters.currentYearMonth().first,
    val selectedMonth: Int = DateFormatters.currentYearMonth().second,
    val monthLabel: String = DateFormatters.formatMonthYear(
        DateFormatters.currentYearMonth().first,
        DateFormatters.currentYearMonth().second
    ),
    val totalMonthExpense: Double = 0.0,
    val totalMonthBudget: Double = 0.0,
    val categoryItems: List<CategoryBudgetItem> = emptyList(),
    val expenseCategories: List<String> = AppConstants.DEFAULT_EXPENSE_CATEGORIES
)

class PocketLedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = PocketLedgerRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val homeSearchQuery = MutableStateFlow("")
    private val homeFilterChip = MutableStateFlow(HomeFilterChip.ALL)
    private val homeCategoryFilter = MutableStateFlow<String?>(null)

    private val ledgerSearchQuery = MutableStateFlow("")
    private val ledgerFilter = MutableStateFlow(LedgerFilter.ALL)

    private val selectedBudgetYearMonth = MutableStateFlow(DateFormatters.currentYearMonth())

    private data class HomeFilterState(
        val query: String,
        val chip: HomeFilterChip,
        val category: String?
    )

    private val homeFilterState: Flow<HomeFilterState> = combine(
        homeSearchQuery,
        homeFilterChip,
        homeCategoryFilter
    ) { query, chip, category -> HomeFilterState(query, chip, category) }

    val homeUiState: StateFlow<HomeUiState> = combine(
        repository.transactions,
        repository.partySummaries,
        repository.customCategories,
        homeFilterState
    ) { transactions, parties, customCats, filter ->
        val (curYear, curMonth) = DateFormatters.currentYearMonth()
        val (monthStart, monthEnd) = DateFormatters.monthBounds(curYear, curMonth)
        val (todayStart, todayEnd) = DateFormatters.todayBounds()

        var totalInc = 0.0
        var totalExp = 0.0
        var monthInc = 0.0
        var monthExp = 0.0

        for (tx in transactions) {
            if (tx.type == TransactionType.INCOME) {
                totalInc += tx.amount
                if (tx.timestamp in monthStart..monthEnd) monthInc += tx.amount
            } else {
                totalExp += tx.amount
                if (tx.timestamp in monthStart..monthEnd) monthExp += tx.amount
            }
        }

        val receivable = parties.filter { it.netBalance > 0.005 }.sumOf { it.netBalance }
        val payable = parties.filter { it.netBalance < -0.005 }.sumOf { kotlin.math.abs(it.netBalance) }

        val queryLower = filter.query.trim().lowercase()
        val filtered = transactions.filter { tx ->
            val chipMatch = when (filter.chip) {
                HomeFilterChip.ALL -> true
                HomeFilterChip.INCOME -> tx.type == TransactionType.INCOME
                HomeFilterChip.EXPENSE -> tx.type == TransactionType.EXPENSE
                HomeFilterChip.TODAY -> tx.timestamp in todayStart..todayEnd
                HomeFilterChip.THIS_MONTH -> tx.timestamp in monthStart..monthEnd
            }
            val categoryMatch = filter.category == null || tx.category.equals(filter.category, ignoreCase = true)
            val queryMatch = queryLower.isEmpty() ||
                tx.category.lowercase().contains(queryLower) ||
                tx.note.lowercase().contains(queryLower) ||
                tx.amount.toString().contains(queryLower)
            chipMatch && categoryMatch && queryMatch
        }

        val expenseCats = (AppConstants.DEFAULT_EXPENSE_CATEGORIES +
            customCats.filter { it.type == TransactionType.EXPENSE }.map { it.name }).distinct()
        val incomeCats = (AppConstants.DEFAULT_INCOME_CATEGORIES +
            customCats.filter { it.type == TransactionType.INCOME }.map { it.name }).distinct()

        HomeUiState(
            totalIncomeAllTime = totalInc,
            totalExpenseAllTime = totalExp,
            netBalance = totalInc - totalExp,
            thisMonthIncome = monthInc,
            thisMonthExpense = monthExp,
            totalReceivable = receivable,
            totalPayable = payable,
            filteredTransactions = filtered,
            allTransactionsCount = transactions.size,
            searchQuery = filter.query,
            selectedChip = filter.chip,
            selectedCategory = filter.category,
            expenseCategories = expenseCats,
            incomeCategories = incomeCats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    val ledgerUiState: StateFlow<LedgerUiState> = combine(
        repository.partySummaries,
        ledgerSearchQuery,
        ledgerFilter
    ) { summaries, query, filter ->
        val receivable = summaries.filter { it.netBalance > 0.005 }.sumOf { it.netBalance }
        val payable = summaries.filter { it.netBalance < -0.005 }.sumOf { kotlin.math.abs(it.netBalance) }
        val q = query.trim().lowercase()
        val filtered = summaries.filter { summary ->
            val filterMatch = when (filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.RECEIVABLE -> summary.netBalance > 0.005
                LedgerFilter.PAYABLE -> summary.netBalance < -0.005
                LedgerFilter.SETTLED -> kotlin.math.abs(summary.netBalance) <= 0.005
            }
            val queryMatch = q.isEmpty() ||
                summary.party.name.lowercase().contains(q) ||
                summary.party.phoneNote.lowercase().contains(q) ||
                summary.party.note.lowercase().contains(q)
            filterMatch && queryMatch
        }.sortedByDescending { it.lastActivityTimestamp }

        LedgerUiState(
            parties = summaries,
            filteredParties = filtered,
            totalReceivable = receivable,
            totalPayable = payable,
            searchQuery = query,
            selectedFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LedgerUiState()
    )

    val budgetsUiState: StateFlow<BudgetsUiState> = combine(
        repository.transactions,
        repository.budgets,
        repository.customCategories,
        selectedBudgetYearMonth
    ) { transactions, budgets, customCats, (year, month) ->
        val (monthStart, monthEnd) = DateFormatters.monthBounds(year, month)
        val monthExpenses = transactions.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in monthStart..monthEnd
        }
        val spentByCategory = monthExpenses.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val budgetByCategory = budgets.associateBy { it.category }

        val allExpenseCategories = (AppConstants.DEFAULT_EXPENSE_CATEGORIES +
            customCats.filter { it.type == TransactionType.EXPENSE }.map { it.name } +
            spentByCategory.keys +
            budgetByCategory.keys).distinct()

        val items = allExpenseCategories.map { category ->
            val spent = spentByCategory[category] ?: 0.0
            val limit = budgetByCategory[category]?.limitAmount?.takeIf { it > 0.0 }
            val pct = if (limit != null && limit > 0.0) (spent / limit).toFloat() else 0f
            val remaining = limit?.let { it - spent }
            val status = when {
                limit == null -> BudgetStatus.NO_LIMIT
                pct >= 1.0f -> BudgetStatus.EXCEEDED
                pct >= 0.75f -> BudgetStatus.APPROACHING
                else -> BudgetStatus.ON_TRACK
            }
            CategoryBudgetItem(
                category = category,
                spentAmount = spent,
                limitAmount = limit,
                percentageUsed = pct,
                remainingAmount = remaining,
                status = status
            )
        }.sortedWith(
            compareByDescending<CategoryBudgetItem> { it.limitAmount != null && it.spentAmount >= it.limitAmount }
                .thenByDescending { it.spentAmount }
                .thenByDescending { it.limitAmount ?: 0.0 }
                .thenBy { it.category }
        )

        BudgetsUiState(
            selectedYear = year,
            selectedMonth = month,
            monthLabel = DateFormatters.formatMonthYear(year, month),
            totalMonthExpense = monthExpenses.sumOf { it.amount },
            totalMonthBudget = budgets.sumOf { it.limitAmount },
            categoryItems = items,
            expenseCategories = allExpenseCategories
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BudgetsUiState()
    )

    fun observePartySummary(partyId: Long): Flow<PartySummary?> {
        return ledgerUiState.combine(repository.observeParty(partyId)) { state, party ->
            state.parties.firstOrNull { it.party.id == partyId }
                ?: party?.let {
                    PartySummary(
                        party = it,
                        totalGave = 0.0,
                        totalReceived = 0.0,
                        netBalance = 0.0,
                        entryCount = 0,
                        lastActivityTimestamp = it.createdAt
                    )
                }
        }
    }

    fun observePartyEntries(partyId: Long): Flow<List<LedgerEntryWithRunningBalance>> =
        repository.observePartyEntriesWithBalance(partyId)

    fun updateHomeSearch(query: String) {
        homeSearchQuery.value = query
    }

    fun selectHomeFilterChip(chip: HomeFilterChip) {
        homeFilterChip.value = chip
    }

    fun selectHomeCategoryFilter(category: String?) {
        homeCategoryFilter.value = category
    }

    fun updateLedgerSearch(query: String) {
        ledgerSearchQuery.value = query
    }

    fun selectLedgerFilter(filter: LedgerFilter) {
        ledgerFilter.value = filter
    }

    fun previousBudgetMonth() {
        selectedBudgetYearMonth.update { (year, month) ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                add(Calendar.MONTH, -1)
            }
            cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
        }
    }

    fun nextBudgetMonth() {
        selectedBudgetYearMonth.update { (year, month) ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                add(Calendar.MONTH, 1)
            }
            cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
        }
    }

    fun setCurrencyCode(code: String) {
        viewModelScope.launch {
            prefsRepo.setCurrencyCode(code)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
        }
    }

    fun saveTransaction(
        existingId: Long? = null,
        type: TransactionType,
        amount: Double,
        category: String,
        note: String,
        timestamp: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val entity = TransactionEntity(
                id = existingId ?: 0L,
                type = type,
                amount = amount,
                category = category.trim(),
                note = note.trim(),
                timestamp = timestamp
            )
            if (existingId != null && existingId > 0L) {
                repository.updateTransaction(entity)
            } else {
                repository.insertTransaction(entity)
            }
            onComplete()
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
        }
    }

    fun addCustomCategory(name: String, type: TransactionType) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addCustomCategory(CustomCategoryEntity(name = clean, type = type))
        }
    }

    fun saveParty(
        existingParty: PartyEntity? = null,
        name: String,
        phoneNote: String,
        note: String,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@launch
            if (existingParty != null) {
                repository.updateParty(
                    existingParty.copy(
                        name = cleanName,
                        phoneNote = phoneNote.trim(),
                        note = note.trim()
                    )
                )
                onSaved(existingParty.id)
            } else {
                val id = repository.insertParty(
                    PartyEntity(
                        name = cleanName,
                        phoneNote = phoneNote.trim(),
                        note = note.trim()
                    )
                )
                onSaved(id)
            }
        }
    }

    fun deleteParty(party: PartyEntity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteParty(party)
            onDeleted()
        }
    }

    fun saveLedgerEntry(
        existingEntry: LedgerEntryEntity? = null,
        partyId: Long,
        direction: LedgerDirection,
        amount: Double,
        note: String,
        timestamp: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val entry = LedgerEntryEntity(
                id = existingEntry?.id ?: 0L,
                partyId = partyId,
                direction = direction,
                amount = amount,
                note = note.trim(),
                timestamp = timestamp,
                createdAt = existingEntry?.createdAt ?: System.currentTimeMillis()
            )
            if (existingEntry != null) {
                repository.updateLedgerEntry(entry)
            } else {
                repository.insertLedgerEntry(entry)
            }
            onComplete()
        }
    }

    fun quickSavePartyAndEntry(
        existingPartyId: Long?,
        newPartyName: String,
        newPartyPhoneNote: String,
        direction: LedgerDirection,
        amount: Double,
        note: String,
        timestamp: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val targetPartyId = existingPartyId ?: repository.insertParty(
                PartyEntity(
                    name = newPartyName.trim(),
                    phoneNote = newPartyPhoneNote.trim()
                )
            )
            repository.insertLedgerEntry(
                LedgerEntryEntity(
                    partyId = targetPartyId,
                    direction = direction,
                    amount = amount,
                    note = note.trim(),
                    timestamp = timestamp
                )
            )
            onComplete()
        }
    }

    fun deleteLedgerEntry(entry: LedgerEntryEntity) {
        viewModelScope.launch {
            repository.deleteLedgerEntry(entry)
        }
    }

    fun settlePartyBalance(summary: PartySummary, onComplete: () -> Unit) {
        val balance = summary.netBalance
        if (kotlin.math.abs(balance) <= 0.005) return
        val direction = if (balance > 0) LedgerDirection.RECEIVED_PAYMENT else LedgerDirection.GAVE_CREDIT
        saveLedgerEntry(
            partyId = summary.party.id,
            direction = direction,
            amount = kotlin.math.abs(balance),
            note = "Balance settled",
            timestamp = System.currentTimeMillis(),
            onComplete = onComplete
        )
    }

    fun setCategoryBudget(category: String, limitAmount: Double) {
        viewModelScope.launch {
            repository.upsertBudget(category, limitAmount)
        }
    }

    suspend fun exportCsvToUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.createBackupSnapshot()
            val currency = preferences.value.currencyCode
            val csv = CsvExporter.buildTransactionsCsv(snapshot.transactions, currency)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file.")
            "Exported ${snapshot.transactions.size} transactions to CSV."
        }
    }

    suspend fun exportMonthlyPdfToUri(
        context: Context,
        uri: Uri,
        year: Int,
        monthZeroBased: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.createBackupSnapshot()
            val (start, end) = DateFormatters.monthBounds(year, monthZeroBased)
            val monthTxs = snapshot.transactions
                .filter { it.timestamp in start..end }
                .sortedBy { it.timestamp }
            val monthLabel = DateFormatters.formatMonthYear(year, monthZeroBased)
            val currency = preferences.value.currencyCode
            context.contentResolver.openOutputStream(uri)?.use { out ->
                PdfExporter.writeMonthlyStatementPdf(out, monthLabel, monthTxs, currency)
            } ?: error("Unable to open destination file.")
            "Saved $monthLabel statement PDF."
        }
    }

    suspend fun exportPartyPdfToUri(
        context: Context,
        uri: Uri,
        summary: PartySummary,
        entries: List<LedgerEntryWithRunningBalance>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currency = preferences.value.currencyCode
            context.contentResolver.openOutputStream(uri)?.use { out ->
                PdfExporter.writePartyStatementPdf(out, summary, entries, currency)
            } ?: error("Unable to open destination file.")
            "Exported ${summary.party.name} ledger PDF."
        }
    }

    suspend fun exportBackupJsonToUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.createBackupSnapshot()
            val prefs = preferences.value
            val encoded = BackupManager.encodeBackup(snapshot, prefs.currencyCode, prefs.themeMode.name)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file.")
            "Backup saved (${snapshot.transactions.size} transactions, ${snapshot.parties.size} parties)."
        }
    }

    suspend fun restoreBackupJsonFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected backup file.")

            when (val validation = BackupManager.decodeAndValidateBackup(rawJson)) {
                is BackupValidationResult.Invalid -> error(validation.reason)
                is BackupValidationResult.Valid -> {
                    val backup = validation.backup
                    repository.restoreBackupSnapshot(
                        BackupPayloadSnapshot(
                            transactions = backup.transactions,
                            parties = backup.parties,
                            ledgerEntries = backup.ledgerEntries,
                            budgets = backup.budgets,
                            customCategories = backup.customCategories
                        )
                    )
                    prefsRepo.setCurrencyCode(backup.currencyCode)
                    runCatching { AppThemeMode.valueOf(backup.themeMode) }
                        .getOrNull()
                        ?.let { prefsRepo.setThemeMode(it) }
                    "Restored ${backup.transactions.size} transactions and ${backup.parties.size} parties."
                }
            }
        }
    }
}
