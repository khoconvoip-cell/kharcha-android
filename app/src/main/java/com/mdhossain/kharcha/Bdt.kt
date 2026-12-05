package com.mdhossain.kharcha

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

/**
 * BDT (Bangladeshi Taka) helpers.
 *
 * All money is stored as Long "paisa" (1 BDT = 100 paisa) so there are no
 * floating point drift issues, and formatted with the ৳ symbol.
 */
object Bdt {

    val CATEGORIES = listOf(
        "Food", "Transport", "Rent", "Bills", "Shopping", "Health", "Education", "Other"
    )

    private val intFormat = DecimalFormat("#,##0")

    /** ৳ 1,234 or ৳ 1,234.56 — no trailing ".00". */
    fun fmt(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val abs = kotlin.math.abs(paisa)
        val taka = abs / 100
        val ps = abs % 100
        val body = if (ps == 0L) intFormat.format(taka) else "${intFormat.format(taka)}.%02d".format(ps)
        return "$sign৳ $body"
    }

    /** Parses user input like "1,234.5" into paisa (123450). Null when invalid. */
    fun parsePaisa(input: String): Long? {
        val s = input.replace(",", "").replace("৳", "").trim()
        if (s.isEmpty()) return null
        return try {
            BigDecimal(s).setScale(2, RoundingMode.HALF_UP).multiply(BigDecimal(100)).longValueExact()
        } catch (e: ArithmeticException) {
            BigDecimal(s).setScale(2, RoundingMode.HALF_UP).multiply(BigDecimal(100)).toLong()
        }
    }

    /** Stable accent color per category, for the row dot. */
    fun catColor(category: String): Int = when (category) {
        "Food" -> 0xFF2DD4BF.toInt()
        "Transport" -> 0xFF60A5FA.toInt()
        "Rent" -> 0xFFF59E0B.toInt()
        "Bills" -> 0xFFA78BFA.toInt()
        "Shopping" -> 0xFFF472B6.toInt()
        "Health" -> 0xFFF87171.toInt()
        "Education" -> 0xFF34D399.toInt()
        else -> 0xFF8A94A6.toInt()
    }
}
