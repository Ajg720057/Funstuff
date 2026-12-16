package com.funstuff.pricecheck.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Regular prices you note down yourself, for stores that publish no price list
 * (Jewel-Osco and ALDI only publish their weekly ads).
 */
data class SavedPrice(
    val id: Long,
    val store: String,
    val item: String,
    val price: Double,
    /** "ea", "lb" or "" */
    val unit: String,
    val savedAt: Long,
)

class PriceBook(context: Context) {
    private val prefs = context.getSharedPreferences("pricebook", Context.MODE_PRIVATE)

    fun all(): List<SavedPrice> = decode(prefs.getString("prices", "[]").orEmpty())

    fun add(store: String, item: String, price: Double, unit: String) {
        val list = all().filterNot { Stores.key(it.store) == Stores.key(store) && it.item.equals(item.trim(), true) }
        val now = System.currentTimeMillis()
        save(list + SavedPrice(now, store, item.trim(), price, unit, now))
    }

    fun remove(id: Long) = save(all().filterNot { it.id == id })

    private fun save(list: List<SavedPrice>) = prefs.edit().putString("prices", encode(list)).apply()

    companion object {
        fun encode(list: List<SavedPrice>): String = JSONArray().apply {
            list.forEach {
                put(JSONObject().put("id", it.id).put("store", it.store).put("item", it.item)
                    .put("price", it.price).put("unit", it.unit).put("at", it.savedAt))
            }
        }.toString()

        fun decode(json: String): List<SavedPrice> = runCatching {
            val a = JSONArray(json)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                SavedPrice(o.getLong("id"), o.getString("store"), o.getString("item"),
                    o.getDouble("price"), o.optString("unit"), o.optLong("at"))
            }
        }.getOrDefault(emptyList())

        fun toResult(p: SavedPrice, dateText: String): PriceResult = PriceResult(
            store = p.store,
            name = p.item,
            price = p.price,
            priceText = PriceText.money(p.price) + when (p.unit) { "lb" -> " /lb"; "ea" -> " ea"; else -> "" },
            regularPrice = null,
            onSale = false,
            validText = "Saved $dateText",
            source = PriceSource.MY_PRICE,
        )
    }
}
