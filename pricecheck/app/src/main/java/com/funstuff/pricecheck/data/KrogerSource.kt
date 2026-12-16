package com.funstuff.pricecheck.data

import android.util.Base64
import org.json.JSONObject

/**
 * Mariano's is a Kroger store, so its shelf and sale prices come from Kroger's public
 * developer API (https://developer.kroger.com). It needs a free client ID and secret.
 */
class KrogerSource(private val clientId: String, private val clientSecret: String) {

    data class Location(val id: String, val name: String, val address: String)

    private var token: String? = null
    private var tokenExpires = 0L

    private fun token(): String {
        val now = System.currentTimeMillis()
        token?.let { if (now < tokenExpires) return it }
        val basic = Base64.encodeToString("$clientId:$clientSecret".toByteArray(), Base64.NO_WRAP)
        val body = Http.post(
            "https://api.kroger.com/v1/connect/oauth2/token",
            mapOf("Authorization" to "Basic $basic", "Content-Type" to "application/x-www-form-urlencoded"),
            "grant_type=client_credentials&scope=product.compact",
        )
        val o = JSONObject(body)
        val t = o.getString("access_token")
        token = t
        tokenExpires = now + (o.optLong("expires_in", 1800) - 60) * 1000
        return t
    }

    private fun auth() = mapOf("Authorization" to "Bearer ${token()}")

    /** The nearest Mariano's to a ZIP code. */
    fun nearestMarianos(zip: String): Location? {
        val body = Http.get(
            "https://api.kroger.com/v1/locations?filter.zipCode.near=${Http.enc(zip)}" +
                "&filter.radiusInMiles=25&filter.limit=200",
            auth(),
        )
        return parseLocations(body).firstOrNull()
    }

    fun search(query: String, locationId: String): List<PriceResult> {
        val body = Http.get(
            "https://api.kroger.com/v1/products?filter.term=${Http.enc(query)}" +
                "&filter.locationId=${Http.enc(locationId)}&filter.limit=50",
            auth(),
        )
        return parseProducts(body)
    }

    companion object {
        /** Locations come back nearest first; keep the Mariano's ones. */
        fun parseLocations(json: String): List<Location> {
            val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
            val out = ArrayList<Location>()
            for (i in 0 until data.length()) {
                val o = data.getJSONObject(i)
                val chain = o.optString("chain")
                val name = o.optString("name")
                if (!Stores.key(chain).startsWith("mariano") && !Stores.key(name).startsWith("mariano")) continue
                val a = o.optJSONObject("address")
                val address = listOfNotNull(a?.optStringOrNull("addressLine1"), a?.optStringOrNull("city"))
                    .joinToString(", ")
                out += Location(o.getString("locationId"), name.ifBlank { Stores.MARIANOS }, address)
            }
            return out
        }

        fun parseProducts(json: String): List<PriceResult> {
            val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
            val out = ArrayList<PriceResult>()
            for (i in 0 until data.length()) {
                val p = data.getJSONObject(i)
                val name = p.optStringOrNull("description") ?: continue
                val item = p.optJSONArray("items")?.optJSONObject(0) ?: continue
                val price = item.optJSONObject("price") ?: continue
                val regular = price.optDoubleOrNull("regular")?.takeIf { it > 0 } ?: continue
                val promo = price.optDoubleOrNull("promo")?.takeIf { it > 0 && it < regular }
                val byWeight = item.optString("soldBy").equals("WEIGHT", true)
                val unit = if (byWeight) " /lb" else ""
                val now = promo ?: regular
                out += PriceResult(
                    store = Stores.MARIANOS,
                    name = name,
                    price = now,
                    priceText = PriceText.money(now) + unit,
                    regularPrice = if (promo != null) regular else null,
                    onSale = promo != null,
                    dealText = if (promo != null) "Save ${PriceText.money(regular - promo)}" else null,
                    size = item.optStringOrNull("size"),
                    imageUrl = imageUrl(p),
                    source = PriceSource.STORE_PRICE,
                )
            }
            return out
        }

        private fun imageUrl(p: JSONObject): String? {
            val images = p.optJSONArray("images") ?: return null
            var fallback: String? = null
            for (i in 0 until images.length()) {
                val img = images.getJSONObject(i)
                val sizes = img.optJSONArray("sizes") ?: continue
                for (j in 0 until sizes.length()) {
                    val s = sizes.getJSONObject(j)
                    val url = s.optStringOrNull("url") ?: continue
                    if (s.optString("size") == "medium") {
                        if (img.optBoolean("featured") || img.optString("perspective") == "front") return url
                        if (fallback == null) fallback = url
                    }
                }
            }
            return fallback
        }
    }
}
