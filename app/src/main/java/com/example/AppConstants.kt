package com.example

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AppConstants {
    const val PRIVACY_POLICY_URL = "https://sktkhan.github.io/pocket-ledger/privacy-policy.html"
    const val DEVELOPER_NAME = "Akhtar Ali"
    const val CONTACT_EMAIL = "wafersale@gmail.com"

    val DEFAULT_EXPENSE_CATEGORIES = listOf(
        "Food",
        "Transport",
        "Bills",
        "Shopping",
        "Health",
        "Business",
        "Education",
        "Other"
    )

    val DEFAULT_INCOME_CATEGORIES = listOf(
        "Salary",
        "Business",
        "Freelance",
        "Investment",
        "Gift",
        "Other"
    )
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String,
    val fractionDigits: Int = 2
)

object CurrencyCatalog {
    val supportedCurrencies = listOf(
        CurrencyOption("PKR", "Rs", "Pakistani Rupee", 0),
        CurrencyOption("USD", "$", "US Dollar", 2),
        CurrencyOption("INR", "₹", "Indian Rupee", 2),
        CurrencyOption("EUR", "€", "Euro", 2),
        CurrencyOption("GBP", "£", "British Pound", 2),
        CurrencyOption("AED", "AED", "UAE Dirham", 2),
        CurrencyOption("SAR", "SAR", "Saudi Riyal", 2),
        CurrencyOption("BDT", "৳", "Bangladeshi Taka", 0),
        CurrencyOption("CAD", "C$", "Canadian Dollar", 2),
        CurrencyOption("AUD", "A$", "Australian Dollar", 2),
        CurrencyOption("MYR", "RM", "Malaysian Ringgit", 2),
        CurrencyOption("JPY", "¥", "Japanese Yen", 0)
    )

    fun findByCode(code: String): CurrencyOption {
        return supportedCurrencies.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedCurrencies[1] // USD fallback
    }

    fun format(amount: Double, currencyCode: String, includeSign: Boolean = false): String {
        val option = findByCode(currencyCode)
        val absValue = kotlin.math.abs(amount)
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = option.fractionDigits
            maximumFractionDigits = option.fractionDigits
            isGroupingUsed = true
        }
        val formattedNumber = formatter.format(absValue)
        val prefix = when {
            amount < 0 -> "-"
            includeSign && amount > 0 -> "+"
            else -> ""
        }
        val space = if (option.symbol.length > 1) " " else ""
        return "$prefix${option.symbol}$space$formattedNumber"
    }
}

object DateFormatters {
    fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDateShort(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun monthBounds(year: Int, monthZeroBased: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun todayBounds(): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }
}
