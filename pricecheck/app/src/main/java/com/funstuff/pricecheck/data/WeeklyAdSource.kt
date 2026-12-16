package com.funstuff.pricecheck.data

import org.json.JSONObject

/**
 * Searches this week's printed ads from stores near a ZIP code, using the same search the
 * Flipp weekly-ad app uses. It covers Jewel-Osco, Mariano's, ALDI, Meijer and most other
 * Chicago-area grocers, but only items that are in an ad: it has no everyday shelf prices.
 */
class WeeklyAdSource {
    fun search(query: String, zip: String): List<PriceResult> {
        val url = "https://backflipp.wishabi.com/flipp/items/search?locale=en-us" +
            "&postal_code=${Http.enc(zip)}&q=${Http.enc(query)}"
        return parse(Http.get(url))
    }

    companion object {
        fun parse(json: String): List<PriceResult> {
            val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
            val out = ArrayList<PriceResult>(items.length())
            for (i in 0 until items.length()) {
                val o = items.getJSONObject(i)
                val merchant = o.optStringOrNull("merchant_name") ?: continue
                val name = o.optStringOrNull("name") ?: continue
                val pre = o.optStringOrNull("pre_price_text")
                val post = o.optStringOrNull("post_price_text")
                val current = o.optDoubleOrNull("current_price")
                val original = o.optDoubleOrNull("original_price")
                val story = o.optStringOrNull("sale_story")
                val parsed = PriceText.weeklyAd(pre, current, post)
                val notes = listOfNotNull(story, parsed.note).distinct().joinToString(" · ").ifBlank { null }
                out += PriceResult(
                    store = Stores.displayName(merchant),
                    name = name.trim(),
                    price = PriceText.unitPrice(pre, current),
                    priceText = if (current == null && story != null) story else parsed.priceText,
                    regularPrice = original?.takeIf { current != null && it > current },
                    onSale = true,
                    dealText = if (current == null) parsed.note else notes,
                    validText = PriceText.validity(o.optStringOrNull("valid_from"), o.optStringOrNull("valid_to")),
                    imageUrl = o.optStringOrNull("clean_image_url") ?: o.optStringOrNull("clipping_image_url"),
                    source = PriceSource.WEEKLY_AD,
                )
            }
            return out
        }
    }
}

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key, "").trim().ifEmpty { null }

internal fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (isNull(key) || !has(key)) null else optDouble(key).takeIf { !it.isNaN() }
