package com.funstuff.pricecheck.data

/** Store names and the matching rules shared by every source. */
object Stores {
    const val MARIANOS = "Mariano's"
    const val JEWEL = "Jewel-Osco"
    const val ALDI = "ALDI"

    /** Stores offered as chips, in display order. Names match the weekly-ad merchant names. */
    val KNOWN = listOf(
        MARIANOS, JEWEL, ALDI, TARGET, "Meijer", "Tony's Fresh Market", "Pete's Fresh Market",
        "Fresh Thyme Market", "Walmart", "Costco", "Food 4 Less", "Whole Foods Market",
    )

    const val TARGET = "Target"

    val DEFAULT_PICKED = setOf(MARIANOS, JEWEL, ALDI, TARGET)

    /** "Jewel-Osco", "jewel osco" and "JEWEL-OSCO " all give "jewelosco". */
    fun key(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

    /** The tidy display name for a merchant, using the known spelling when there is one. */
    fun displayName(merchant: String): String {
        val k = key(merchant)
        return KNOWN.firstOrNull { key(it) == k } ?: merchant.trim()
    }
}

object Matching {
    /** Names stores print for the same thing: an ad says "Coca-Cola" when you search "coke". */
    private val synonyms = mapOf(
        "coke" to listOf("coca-cola", "coca cola"),
        "soda" to listOf("pop", "soft drink"),
        "pop" to listOf("soda", "soft drink"),
        "oj" to listOf("orange juice"),
        "tp" to listOf("toilet paper", "bath tissue"),
        "toilet paper" to listOf("bath tissue"),
        "hamburger" to listOf("ground beef"),
        "ground beef" to listOf("hamburger"),
        "soda pop" to listOf("soda", "pop"),
    )

    /** The query and the other ways stores write it. */
    fun alternatives(query: String): List<String> {
        val q = query.trim().lowercase()
        return listOf(q) + synonyms[q].orEmpty()
    }

    /**
     * True when every word of [query] appears as a whole word in [name], allowing a plural
     * ending: "ham" matches "Spiral Hams" but not "Hamburger Buns" or "Graham Crackers".
     */
    fun matches(name: String, query: String): Boolean =
        alternatives(query).any { matchesWords(name, it) }

    private fun matchesWords(name: String, query: String): Boolean {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.length >= 2 }
        if (words.isEmpty()) return true
        val lower = name.lowercase()
        return words.all { w ->
            Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w) + "(s|es)?(?![\\p{L}\\p{N}])").containsMatchIn(lower)
        }
    }
}
