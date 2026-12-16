package com.funstuff.pricecheck.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class PriceCheckTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun matchingUsesWholeWordsAndPlurals() {
        assertTrue(Matching.matches("Cook's or Kroger Spiral Hams", "ham"))
        assertTrue(Matching.matches("Smithfield Diced or Cubed Ham", "Ham"))
        assertFalse(Matching.matches("Hamburger Buns", "ham"))
        assertFalse(Matching.matches("Honey Maid Graham Crackers", "ham"))
        assertTrue(Matching.matches("Large Grade A Eggs", "egg"))
        assertTrue(Matching.matches("Boneless Skinless Chicken Breasts", "chicken breast"))
        assertFalse(Matching.matches("Chicken Thighs", "chicken breast"))
    }

    @Test fun storeNamesNormalize() {
        assertEquals("Food 4 Less", Stores.displayName("Food 4 Less "))
        assertEquals("Jewel-Osco", Stores.displayName("JEWEL OSCO"))
        assertEquals("Strack and Van Til", Stores.displayName("Strack and Van Til"))
    }

    @Test fun weeklyAdPriceText() {
        assertEquals("79¢ /lb", PriceText.weeklyAd(null, 0.79, "lb With Card").priceText)
        assertEquals("With Card", PriceText.weeklyAd(null, 0.79, "lb With Card").note)
        assertEquals("2 for $5.00", PriceText.weeklyAd("2/", 5.0, null).priceText)
        assertEquals(2.5, PriceText.unitPrice("2/", 5.0)!!, 0.001)
        assertEquals("$2.19 /lb", PriceText.weeklyAd(null, 2.19, "Per Lb.").priceText)
        assertEquals("$3.99 ea", PriceText.weeklyAd(null, 3.99, "ea.").priceText)
        assertEquals("$4.99", PriceText.weeklyAd("sale", 4.99, null).priceText)
        assertNull(PriceText.weeklyAd("sale", 4.99, null).note)
        assertEquals("WITH DIGITAL COUPON", PriceText.weeklyAd(null, 1.99, "lb. WITH DIGITAL COUPON").note)
    }

    @Test fun validityText() {
        val now = OffsetDateTime.parse("2026-12-16T12:00:00-06:00")
        val thru = PriceText.validity("2026-12-10T06:00:00+00:00", "2026-12-25T04:59:59+00:00", now)!!
        assertTrue(thru, thru.startsWith("Thru Dec 2"))
        val starts = PriceText.validity("2026-12-19T06:00:00+00:00", "2026-12-25T04:59:59+00:00", now)!!
        assertTrue(starts, starts.startsWith("Starts Dec"))
    }

    @Test fun parsesRealWeeklyAdResponse() {
        val results = WeeklyAdSource.parse(fixture("flipp_ham.json"))
        val stores = results.map { it.store }.toSet()
        assertTrue(stores.containsAll(listOf("Jewel-Osco", "Mariano's", "ALDI")))

        val aldi = results.first { it.store == "ALDI" }
        assertEquals("$2.19 /lb", aldi.priceText)
        assertEquals(PriceSource.WEEKLY_AD, aldi.source)

        val bogo = results.first { it.name == "Kentucky Legend Ham Steaks" }
        assertNull(bogo.price)
        assertTrue(bogo.priceText, bogo.priceText.contains("BUY 1 GET 1", ignoreCase = true))
    }

    @Test fun parsesKrogerProducts() {
        val json = """
            {"data":[
              {"description":"Kroger Honey Ham","items":[{"price":{"regular":5.49,"promo":3.99},"size":"16 oz","soldBy":"UNIT"}]},
              {"description":"Private Selection Spiral Ham","items":[{"price":{"regular":2.99,"promo":0},"soldBy":"WEIGHT"}]},
              {"description":"No price ham","items":[{"size":"1 lb"}]}
            ]}
        """.trimIndent()
        val r = KrogerSource.parseProducts(json)
        assertEquals(2, r.size)
        assertTrue(r[0].onSale)
        assertEquals(3.99, r[0].price!!, 0.001)
        assertEquals(5.49, r[0].regularPrice!!, 0.001)
        assertFalse(r[1].onSale)
        assertEquals("$2.99 /lb", r[1].priceText)
        assertNull(r[1].regularPrice)
    }

    @Test fun parsesKrogerLocationsKeepingMarianos() {
        val json = """
            {"data":[
              {"locationId":"1","chain":"KROGER","name":"Kroger Hammond"},
              {"locationId":"53100510","chain":"MARIANOS","name":"Mariano's - South Loop",
               "address":{"addressLine1":"1615 S Clark St","city":"Chicago"}}
            ]}
        """.trimIndent()
        val locs = KrogerSource.parseLocations(json)
        assertEquals(1, locs.size)
        assertEquals("53100510", locs[0].id)
        assertEquals("1615 S Clark St, Chicago", locs[0].address)
    }

    @Test fun groupsPickedStoresFirstEvenWhenEmpty() {
        val r = WeeklyAdSource.parse(fixture("flipp_ham.json")).filter { Matching.matches(it.name, "ham") }
        val groups = PriceRepository.group(r, setOf("ALDI", "Mariano's", "Target"), showOthers = true)
        assertEquals(listOf("Mariano's", "ALDI", "Target"), groups.take(3).map { it.store })
        assertTrue(groups[2].results.isEmpty())
        assertTrue(groups.drop(3).none { it.picked })
        assertEquals("Jewel-Osco", groups[3].store)

        val pickedOnly = PriceRepository.group(r, setOf("ALDI"), showOthers = false)
        assertEquals(listOf("ALDI"), pickedOnly.map { it.store })
    }

    @Test fun sortsDealsThenShelfThenSaved() {
        fun res(src: PriceSource, price: Double, sale: Boolean = false) =
            PriceResult("Mariano's", "x", price, "", onSale = sale, source = src)
        val sorted = PriceRepository.sortWithin(listOf(
            res(PriceSource.MY_PRICE, 1.0),
            res(PriceSource.STORE_PRICE, 2.0),
            res(PriceSource.STORE_PRICE, 3.0, sale = true),
            res(PriceSource.WEEKLY_AD, 9.0, sale = true),
        ))
        assertEquals(listOf(9.0, 3.0, 2.0, 1.0), sorted.map { it.price })
    }

    @Test fun priceBookRoundTrips() {
        val list = listOf(SavedPrice(1, "ALDI", "Appleton Farms ham", 3.49, "ea", 1000))
        assertEquals(list, PriceBook.decode(PriceBook.encode(list)))
        assertEquals("$3.49 ea", PriceBook.toResult(list[0], "Dec 1").priceText)
    }
}
