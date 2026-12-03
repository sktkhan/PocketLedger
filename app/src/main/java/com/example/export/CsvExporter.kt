package com.example.export

import com.example.DateFormatters
import com.example.data.local.TransactionEntity
import java.util.Locale

object CsvExporter {
    fun buildTransactionsCsv(
        transactions: List<TransactionEntity>,
        currencyCode: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("ID,Date,Type,Category,Amount,Currency,Note")
        for (tx in transactions) {
            val id = tx.id
            val date = escapeCsv(DateFormatters.formatDateTime(tx.timestamp))
            val type = tx.type.name
            val category = escapeCsv(tx.category)
            val amount = String.format(Locale.US, "%.2f", tx.amount)
            val currency = escapeCsv(currencyCode)
            val note = escapeCsv(tx.note)
            sb.appendLine("$id,$date,$type,$category,$amount,$currency,$note")
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}
