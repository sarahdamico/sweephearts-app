package com.thelaststudioonearth.sweephearts.data

import java.util.Locale

/** Dollar amounts, kept as whole cents so adding them up never rounds. US dollars only. */
object Money {
    /** The most one chore can pay, so a mistyped extra zero doesn't go unnoticed: $1,000.00. */
    const val MAX_CENTS = 100_000L

    private val amountPattern = Regex("""^(\d+)(?:\.(\d{1,2}))?$""")

    /**
     * Cents for an amount typed as dollars, such as "1.50", "$2", or "0.5", or null when it isn't
     * one or is over [maxCents]. Commas and spaces are ignored.
     */
    fun parseCents(input: String, maxCents: Long = MAX_CENTS): Long? {
        val cleaned = input.trim().removePrefix("$").replace(",", "").replace(" ", "")
        val match = amountPattern.matchEntire(cleaned) ?: return null
        val dollars = match.groupValues[1].toLongOrNull() ?: return null
        val fraction = match.groupValues[2].padEnd(2, '0').toLong()
        if (dollars > maxCents / 100) return null
        return (dollars * 100 + fraction).takeIf { it <= maxCents }
    }

    /** "$1.50", "$0.05", "$1,250.00". */
    fun format(cents: Long): String = "$" + plain(cents, grouped = true)

    /** The amount without the dollar sign or grouping, for editing in a text field: "1.50". */
    fun plain(cents: Long, grouped: Boolean = false): String {
        val dollars = cents / 100
        val dollarText = if (grouped) "%,d".format(Locale.US, dollars) else dollars.toString()
        return "$dollarText.%02d".format(cents % 100)
    }
}
