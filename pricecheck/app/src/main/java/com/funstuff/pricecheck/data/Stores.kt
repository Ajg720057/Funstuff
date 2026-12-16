package com.funstuff.pricecheck.data

/** Store names and the matching rules shared by every source. */
object Stores {
    const val MARIANOS = "Mariano's"
    const val JEWEL = "Jewel-Osco"
    const val ALDI = "ALDI"

    /** Stores offered as chips, in display order. Names match the weekly-ad merchant names. */
    val KNOWN = listOf(
        MARIANOS, JEWEL, ALDI, "Meijer", "Tony's Fresh Market", "Pete's Fresh Market",
        "Fresh Thyme Market", "Target", "Walmart", "Costco", "Food 4 Less", "Whole Foods Market",
    )

    val DEFAULT_PICKED = setOf(MARIANOS, JEWEL, ALDI)

    /** "Jewel-Osco", "jewel osco" and "JEWEL-OSCO " all give "jewelosco". */
    fun key(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

    /** The tidy display name for a merchant, using the known spelling when there is one. */
    fun displayName(merchant: String): String {
        val k = key(merchant)
        return KNOWN.firstOrNull { key(it) == k } ?: merchant.trim()
    }
}

object Matching {
    /**
     * True when every word of [query] appears as a whole word in [name], allowing a plural
     * ending: "ham" matches "Spiral Hams" but not "Hamburger Buns" or "Graham Crackers".
     */
    fun matches(name: String, query: String): Boolean {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.length >= 2 }
        if (words.isEmpty()) return true
        val lower = name.lowercase()
        return words.all { w ->
            Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w) + "(s|es)?(?![\\p{L}\\p{N}])").containsMatchIn(lower)
        }
    }
}
