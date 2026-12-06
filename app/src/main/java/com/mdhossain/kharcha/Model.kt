package com.mdhossain.kharcha

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class Tx(
    val id: Long = 0L,
    val date: String,
    val amountPaisa: Long,
    val category: String,
    val note: String? = null,
    val paymentMethod: String? = null,
    val type: String = TYPE_EXPENSE,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_EXPENSE = "expense"
        const val TYPE_INCOME = "income"
    }
}

object Bdt {
    val EXPENSE_CATEGORIES = listOf(
        "Food", "Transport", "Rent", "Bills", "Shopping", "Health", "Education", "Other"
    )
    val INCOME_CATEGORIES = listOf(
        "Salary", "Business", "Gift", "Investment", "Refund", "Other"
    )

    private val groupedFormat = DecimalFormat("#,##0")
    private val plainFormat = DecimalFormat("0")

    fun fmt(paisa: Long, grouping: Boolean = true): String {
        val sign = if (paisa < 0) "-" else ""
        val abs = kotlin.math.abs(paisa)
        val taka = abs / 100
        val ps = abs % 100
        val df = if (grouping) groupedFormat else plainFormat
        val body = if (ps == 0L) df.format(taka) else "${df.format(taka)}.%02d".format(ps)
        return "$sign৳ $body"
    }

    fun parsePaisa(input: String): Long? {
        val s = input.replace(",", "").replace("৳", "").trim()
        if (s.isEmpty()) return null
        return try {
            BigDecimal(s).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal(100)).longValueExact()
        } catch (e: ArithmeticException) {
            BigDecimal(s).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal(100)).toLong()
        } catch (e: NumberFormatException) {
            null
        }
    }

    /**
     * Brand colour for a category, as a raw ARGB int.
     *
     * This is a colour VALUE, not a resource ID. Use it directly in
     * `ColorStateList.valueOf(...)` / `setTextColor(...)`. Passing it to
     * `ContextCompat.getColor()` throws Resources$NotFoundException.
     */
    @androidx.annotation.ColorInt
    fun color(category: String): Int = when (category) {
        "Food" -> 0xFFE87970.toInt()
        "Transport" -> 0xFF5B8DEF.toInt()
        "Rent" -> 0xFFE6A23C.toInt()
        "Bills" -> 0xFF9B7BE8.toInt()
        "Shopping" -> 0xFFD96BA8.toInt()
        "Health" -> 0xFF4FBF9F.toInt()
        "Education" -> 0xFF4FA8C5.toInt()
        "Salary", "Business", "Investment" -> 0xFF168568.toInt()
        "Gift", "Refund" -> 0xFF7BBF6A.toInt()
        else -> 0xFF87918B.toInt()
    }

    fun initial(category: String): String = category.take(1).uppercase()
}

object Dates {
    private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val pretty = DateTimeFormatter.ofPattern("EEE, d MMM")
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun today(): String = LocalDate.now().format(iso)
    fun format(date: LocalDate): String = date.format(iso)
    fun isoToLocal(s: String): LocalDate = LocalDate.parse(s, iso)
    fun monthPrefix(s: String): String = s.take(7)
    fun monthLabel(prefix: String): String =
        LocalDate.parse("$prefix-01", iso).format(monthFmt)

    fun label(s: String): String {
        val d = LocalDate.parse(s, iso)
        val today = LocalDate.now()
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d.format(pretty)
        }
    }

    fun monthStart(): String = format(LocalDate.now().withDayOfMonth(1))
    fun previousMonthPrefix(): String = format(LocalDate.now().minusMonths(1)).take(7)
    fun lastNDays(n: Int): List<String> =
        (0 until n).map { format(LocalDate.now().minusDays((n - 1 - it).toLong())) }
}
