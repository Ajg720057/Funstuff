package com.funstuff.pricecheck.data

/**
 * "Narrow it down" options. After a broad search such as "ham", offers the words that set
 * products apart ("Spiral", "Half", "Boneless", "Kentucky Legend") and pack sizes ("12 pack",
 * "2 liter"), so you can keep just the item you want.
 */
object Refine {
    data class Option(val key: String, val label: String, val count: Int)

    private val stopWords = setOf(
        "or", "and", "with", "as", "is", "it", "up", "no", "oz.", "the", "of", "a", "an", "for", "in", "on", "by", "from", "to", "at",
        "select", "selected", "assorted", "variety", "varieties", "product", "products", "more",
        "fresh", "new", "only", "item", "items", "all", "any", "each", "ea", "lb", "lbs", "oz",
        "fl", "pk", "pack", "ct", "count", "pkg", "size", "sizes", "type", "types", "style", "styles",
        "kroger", "brand", "premium", "deli", "also", "other",
    )

    private val packRe = Regex("(?i)(\\d+)\\s*-?\\s*(pk|pack|packs|ct|count)\\b")
    private val literRe = Regex("(?i)(\\d+(?:\\.\\d+)?)\\s*-?\\s*(l|liter|liters|litre|ltr)\\b")

    /** "Hams" and "ham" are the same option; "Cook's" stays "cook's". */
    fun stem(word: String): String {
        val w = word.lowercase().trim('\'')
        return when {
            w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("'s") -> w.dropLast(1)
            else -> w
        }
    }

    private fun words(text: String): List<String> =
        text.split(Regex("[^\\p{L}\\p{N}']+")).map { it.trim('\'') }.filter { it.isNotEmpty() }

    private fun isUsefulWord(w: String) =
        w.length >= 2 && w.lowercase() !in stopWords && w.any { it.isLetter() } && !w.first().isDigit()

    /** The option keys one result offers: its descriptive words, word pairs and pack sizes. */
    fun features(r: PriceResult): Set<String> {
        val text = listOfNotNull(r.name, r.size).joinToString(" ")
        val out = HashSet<String>()
        packRe.findAll(text).forEach { out += "#pack:" + it.groupValues[1].toInt() }
        literRe.findAll(text).forEach { out += "#liter:" + it.groupValues[1].removeSuffix(".0") }
        val ws = words(text)
        ws.forEachIndexed { i, w ->
            if (!isUsefulWord(w)) return@forEachIndexed
            out += stem(w)
            val next = ws.getOrNull(i + 1)
            if (next != null && isUsefulWord(next)) out += stem(w) + " " + stem(next)
        }
        return out
    }

    private fun labelFor(key: String, results: List<PriceResult>): String {
        if (key.startsWith("#pack:")) return key.removePrefix("#pack:") + " pack"
        if (key.startsWith("#liter:")) return key.removePrefix("#liter:") + " liter"
        // Use the spelling of the first name that has it, in title case.
        val parts = key.split(' ')
        for (r in results) {
            val ws = words(r.name)
            for (i in ws.indices) {
                if (i + parts.size > ws.size) break
                if (parts.indices.all { stem(ws[i + it]) == parts[it] }) {
                    return ws.subList(i, i + parts.size).joinToString(" ") { titleCase(it) }
                }
            }
        }
        return parts.joinToString(" ") { titleCase(it) }
    }

    private fun titleCase(w: String): String =
        if (w.length <= 3 && w.all { it.isUpperCase() }) w
        else w.lowercase().replaceFirstChar { it.uppercase() }

    /** Keep the results that have every chosen option. */
    fun filter(results: List<PriceResult>, chosen: Set<String>): List<PriceResult> =
        if (chosen.isEmpty()) results else results.filter { features(it).containsAll(chosen) }

    /**
     * Options worth offering for [results] (already narrowed by [chosen]): ones that split the
     * list, shared by at least two products, most widespread across stores first. Chosen
     * options are always included so they can be turned off.
     */
    fun options(results: List<PriceResult>, query: String, chosen: Set<String>, max: Int = 14): List<Option> {
        val queryStems = Matching.alternatives(query).flatMap { words(it) }.map { stem(it) }.toSet()
        val narrowed = filter(results, chosen)
        val feats = narrowed.map { features(it) }
        val count = HashMap<String, Int>()
        val stores = HashMap<String, MutableSet<String>>()
        feats.forEachIndexed { i, fs ->
            fs.forEach { f ->
                count[f] = (count[f] ?: 0) + 1
                stores.getOrPut(f) { HashSet() } += Stores.key(narrowed[i].store)
            }
        }
        val minCount = if (narrowed.size <= 6) 1 else 2
        val candidates = count.filter { (k, n) ->
            k !in chosen && n >= minCount && n < narrowed.size &&
                k.split(' ').none { it in queryStems }
        }.keys
        // A pair like "kentucky legend" replaces "kentucky" and "legend" when they always go together.
        val dropped = HashSet<String>()
        for (k in candidates) {
            if (' ' !in k || count[k]!! < 2) continue
            val (a, b) = k.split(' ')
            if (count[a] == count[k]) dropped += a
            if (count[b] == count[k]) dropped += b
        }
        val pairsKept = candidates.filter { ' ' in it && count[it]!! >= 2 && it.split(' ').all { p -> p in dropped } }
        val best = (candidates - dropped).filter { ' ' !in it || it in pairsKept }
            .sortedWith(
                compareByDescending<String> { it.startsWith("#") }
                    .thenByDescending { stores[it]!!.size }
                    .thenByDescending { count[it] }
                    .thenBy { it },
            )
            .take(max)
        val chosenOpts = chosen.map { Option(it, labelFor(it, results), narrowed.size) }
        return chosenOpts + best.map { Option(it, labelFor(it, narrowed), count[it]!!) }
    }
}
