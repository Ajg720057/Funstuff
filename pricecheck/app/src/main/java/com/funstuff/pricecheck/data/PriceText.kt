package com.funstuff.pricecheck.data

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PriceText {
    fun money(v: Double): String = String.format(Locale.US, "$%.2f", v)

    /** Cents under a dollar read better as "79¢" on a weekly ad. */
    fun shortMoney(v: Double): String =
        if (v < 1.0 && v > 0.0) "${Math.round(v * 100)}¢" else money(v)

    private val perLb = Regex("(?i)(per\\s*lb\\.?|/\\s*lbs?\\.?|\\blbs?\\b\\.?)")
    private val each = Regex("(?i)(\\beach\\b|\\bea\\b\\.?)")
    private val multi = Regex("^(\\d+)\\s*(/|for)$", RegexOption.IGNORE_CASE)

    data class Parsed(val priceText: String, val note: String?)

    /**
     * Builds the price line for a weekly-ad item from the ad's three parts, e.g.
     * ("2/", 5.0, null) -> "2 for $5.00"; (null, 0.79, "lb With Card") -> "79¢ /lb" + note "With Card".
     */
    fun weeklyAd(pre: String?, current: Double?, post: String?): Parsed {
        val preT = pre?.trim().orEmpty()
        var postT = post?.trim().orEmpty()

        var unit = ""
        perLb.find(postT)?.let { unit = " /lb"; postT = postT.removeRange(it.range) }
        if (unit.isEmpty()) each.find(postT)?.let { unit = " ea"; postT = postT.removeRange(it.range) }
        val note = postT.trim(' ', '.', ',', '/', '-').ifBlank { null }

        if (current == null) return Parsed("See deal", note)

        val m = multi.find(preT)
        val text = when {
            m != null -> "${m.groupValues[1]} for ${money(current)}"
            else -> shortMoney(current) + unit
        }
        val preNote = if (m == null && preT.isNotBlank() && !preT.equals("sale", true) &&
            !preT.equals("sale price", true) && !preT.equals("for", true)
        ) preT else null
        return Parsed(text, listOfNotNull(preNote, note).joinToString(" · ").ifBlank { null })
    }

    /** Price of one unit when the ad says "2 for $5". */
    fun unitPrice(pre: String?, current: Double?): Double? {
        if (current == null) return null
        val m = multi.find(pre?.trim().orEmpty()) ?: return current
        val n = m.groupValues[1].toIntOrNull() ?: return current
        return if (n > 0) current / n else current
    }

    private val dayFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    /** "Thru Dec 24" for an ad that ends at 11:59 pm local time on Dec 24. */
    fun validity(validFrom: String?, validTo: String?, now: OffsetDateTime = OffsetDateTime.now()): String? {
        val zone = ZoneId.systemDefault()
        val from = validFrom?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
        val to = validTo?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
        if (from != null && from.isAfter(now)) return "Starts " + from.atZoneSameInstant(zone).format(dayFmt)
        return to?.let { "Thru " + it.atZoneSameInstant(zone).format(dayFmt) }
    }
}
