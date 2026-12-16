package com.funstuff.pricecheck.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Asks every source at once and sorts the answers into one list per store. */
class PriceRepository(private val settings: Settings, private val book: PriceBook) {

    private val weeklyAds = WeeklyAdSource()
    private var kroger: KrogerSource? = null
    private var krogerKey = ""

    private fun krogerSource(): KrogerSource? {
        if (!settings.hasKroger) return null
        val key = settings.krogerClientId + ":" + settings.krogerClientSecret
        if (kroger == null || key != krogerKey) {
            kroger = KrogerSource(settings.krogerClientId, settings.krogerClientSecret)
            krogerKey = key
        }
        return kroger
    }

    /** Finds the nearest Mariano's and remembers it. Returns its name, or throws with the reason. */
    suspend fun findMarianos(): String = withContext(Dispatchers.IO) {
        val src = krogerSource() ?: error("Add your Kroger client ID and secret first.")
        val zip = settings.zip
        require(zip.isNotBlank()) { "Add your ZIP code first." }
        val loc = src.nearestMarianos(zip) ?: error("No Mariano's within 25 miles of $zip.")
        settings.krogerLocationId = loc.id
        settings.krogerLocationName = listOf(loc.name, loc.address).filter { it.isNotBlank() }.joinToString(" – ")
        settings.krogerLocationZip = zip
        settings.krogerLocationName
    }

    suspend fun search(query: String): SearchOutcome = coroutineScope {
        val zip = settings.zip
        val notices = mutableListOf<String>()

        val adsJob = async(Dispatchers.IO) {
            runCatching { weeklyAds.search(query, zip) }
        }
        val krogerJob = async(Dispatchers.IO) {
            val src = krogerSource() ?: return@async null
            runCatching {
                if (settings.krogerLocationId.isBlank() || settings.krogerLocationZip != zip) findMarianos()
                src.search(query, settings.krogerLocationId)
            }
        }

        val ads = adsJob.await().getOrElse {
            notices += "Couldn't load weekly ads: ${reason(it)}"
            emptyList()
        }
        val marianos = when (val r = krogerJob.await()) {
            null -> {
                if (Stores.MARIANOS in settings.pickedStores) {
                    notices += "Mariano's regular prices need a free Kroger key. Add one in Settings."
                }
                emptyList()
            }
            else -> r.getOrElse {
                notices += "Couldn't load Mariano's prices: ${reason(it)}"
                emptyList()
            }
        }

        val dateFmt = SimpleDateFormat("MMM d", Locale.US)
        val saved = book.all().filter { Matching.matches(it.item, query) }
            .map { PriceBook.toResult(it, dateFmt.format(Date(it.savedAt))) }

        val all = (ads + marianos).filter { Matching.matches(it.name, query) } + saved
        SearchOutcome(query, all, group(all, settings.pickedStores, settings.showOtherStores), notices)
    }

    private fun reason(t: Throwable): String = when (t) {
        is UnknownHostException -> "no internet connection"
        is HttpException -> when (t.code) {
            401, 403 -> "the key was refused (check the client ID and secret)"
            429 -> "too many searches, try again in a minute"
            else -> "the server answered ${t.code}"
        }
        else -> t.message ?: t.javaClass.simpleName
    }

    companion object {
        /**
         * Picked stores come first, in chip order, each listed even when nothing matched so
         * you can see it was checked. Other stores follow, busiest first.
         */
        fun group(results: List<PriceResult>, picked: Set<String>, showOthers: Boolean): List<StoreGroup> {
            val byStore = results.groupBy { Stores.key(it.store) }
            val pickedKeys = picked.map { Stores.key(it) }.toSet()
            val pickedOrder = Stores.KNOWN.filter { Stores.key(it) in pickedKeys } +
                picked.filter { p -> Stores.KNOWN.none { Stores.key(it) == Stores.key(p) } }

            val groups = pickedOrder.map { store ->
                StoreGroup(store, sortWithin(byStore[Stores.key(store)].orEmpty()), picked = true)
            }.toMutableList()

            if (showOthers) {
                byStore.filterKeys { it !in pickedKeys }.values
                    .sortedByDescending { it.size }
                    .forEach { list -> groups += StoreGroup(list.first().store, sortWithin(list), picked = false) }
            }
            return groups
        }

        /** Deals first (cheapest first), then everyday shelf prices, then your saved prices. */
        fun sortWithin(list: List<PriceResult>): List<PriceResult> = list.sortedWith(
            compareBy<PriceResult>(
                {
                    when {
                        it.source == PriceSource.WEEKLY_AD -> 0
                        it.onSale -> 1
                        it.source == PriceSource.STORE_PRICE -> 2
                        else -> 3
                    }
                },
                { it.price ?: Double.MAX_VALUE },
            ),
        )
    }
}
