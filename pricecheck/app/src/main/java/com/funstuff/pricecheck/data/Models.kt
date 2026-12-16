package com.funstuff.pricecheck.data

/** Where a price came from. */
enum class PriceSource(val label: String) {
    WEEKLY_AD("Weekly ad"),
    STORE_PRICE("Store price"),
    MY_PRICE("Your saved price"),
}

/** One product at one store. */
data class PriceResult(
    val store: String,
    val name: String,
    /** The price you would pay now, or null when the ad gives only a deal (e.g. "$3 off"). */
    val price: Double?,
    /** How the price reads, e.g. "$0.88 /lb" or "2 for $5.00". */
    val priceText: String,
    /** The usual price, when the source says what it is. */
    val regularPrice: Double? = null,
    val onSale: Boolean = false,
    /** Deal wording such as "With Card", "Buy 1 Get 1 Free" or "$3.00 off". */
    val dealText: String? = null,
    /** e.g. "Thru Dec 24". */
    val validText: String? = null,
    val size: String? = null,
    val imageUrl: String? = null,
    val source: PriceSource,
)

/** Every result for one store. */
data class StoreGroup(
    val store: String,
    val results: List<PriceResult>,
    /** True when this is one of the stores picked in the store chips. */
    val picked: Boolean,
) {
    val saleCount: Int get() = results.count { it.onSale || it.source == PriceSource.WEEKLY_AD }
    val lowest: Double? get() = results.mapNotNull { it.price }.minOrNull()
}

data class SearchOutcome(
    val query: String,
    /** Every matching result, before grouping, so the store chips can regroup without a new search. */
    val results: List<PriceResult>,
    val groups: List<StoreGroup>,
    /** Short messages about sources that could not answer, shown above the results. */
    val notices: List<String>,
)
