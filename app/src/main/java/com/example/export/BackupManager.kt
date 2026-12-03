package com.example.export

import com.example.data.local.BudgetEntity
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.repository.BackupPayloadSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PocketLedgerBackupFile(
    val appId: String = BACKUP_APP_ID,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val currencyCode: String = "PKR",
    val themeMode: String = "SYSTEM",
    val transactions: List<TransactionEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val customCategories: List<CustomCategoryEntity> = emptyList()
) {
    companion object {
        const val BACKUP_APP_ID = "com.smarttools.pocketledger"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

sealed class BackupValidationResult {
    data class Valid(val backup: PocketLedgerBackupFile) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

object BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeBackup(
        snapshot: BackupPayloadSnapshot,
        currencyCode: String,
        themeMode: String
    ): String {
        val payload = PocketLedgerBackupFile(
            currencyCode = currencyCode,
            themeMode = themeMode,
            transactions = snapshot.transactions,
            parties = snapshot.parties,
            ledgerEntries = snapshot.ledgerEntries,
            budgets = snapshot.budgets,
            customCategories = snapshot.customCategories
        )
        return json.encodeToString(payload)
    }

    fun decodeAndValidateBackup(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("Backup file is empty.")
        }
        val parsed = runCatching {
            json.decodeFromString<PocketLedgerBackupFile>(rawJson)
        }.getOrElse { error ->
            return BackupValidationResult.Invalid(
                "Invalid JSON backup format: ${error.localizedMessage ?: "corrupted file"}"
            )
        }

        if (parsed.appId != PocketLedgerBackupFile.BACKUP_APP_ID) {
            return BackupValidationResult.Invalid("This file is not a PocketLedger backup.")
        }
        if (parsed.schemaVersion <= 0 || parsed.schemaVersion > PocketLedgerBackupFile.CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid("Unsupported backup schema version (${parsed.schemaVersion}).")
        }
        if (parsed.transactions.any { it.amount <= 0.0 || it.category.isBlank() }) {
            return BackupValidationResult.Invalid("Backup contains invalid transaction amounts or categories.")
        }
        if (parsed.parties.any { it.name.isBlank() }) {
            return BackupValidationResult.Invalid("Backup contains a party with an empty name.")
        }
        val partyIds = parsed.parties.map { it.id }.toSet()
        if (parsed.ledgerEntries.any { it.amount <= 0.0 || it.partyId !in partyIds }) {
            return BackupValidationResult.Invalid("Backup contains ledger entries with missing party links or invalid amounts.")
        }
        if (parsed.budgets.any { it.limitAmount < 0.0 || it.category.isBlank() }) {
            return BackupValidationResult.Invalid("Backup contains invalid budget definitions.")
        }

        return BackupValidationResult.Valid(parsed)
    }
}
