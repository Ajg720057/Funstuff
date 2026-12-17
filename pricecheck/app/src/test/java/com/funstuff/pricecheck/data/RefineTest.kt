package com.funstuff.pricecheck.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefineTest {
    private fun ads(name: String, q: String) =
        WeeklyAdSource.parse(javaClass.classLoader!!.getResource(name)!!.readText())
            .filter { Matching.matches(it.name, q) }

    private fun labels(r: List<PriceResult>, q: String, chosen: Set<String> = emptySet()) =
        Refine.options(r, q, chosen).map { it.label }

    @Test fun cokeFindsCocaColaAds() {
        assertTrue(Matching.matches("Coca-Cola, Pepsi or Dr Pepper", "coke"))
        assertTrue(Matching.matches("Coca Cola Zero Sugar 12 pk", "Coke"))
        assertFalse(Matching.matches("Pepsi 12 pk", "coke"))
    }

    @Test fun hamOffersKindsOfHam() {
        val r = ads("flipp_ham_full.json", "ham")
        val l = labels(r, "ham")
        println("ham: $l")
        assertTrue(l.containsAll(listOf("Spiral", "Half", "Boneless")))
        assertFalse(l.any { it.equals("Ham", true) })
    }

    @Test fun choosingSpiralKeepsOnlySpiralHams() {
        val r = ads("flipp_ham_full.json", "ham")
        val spiral = Refine.filter(r, setOf("spiral"))
        assertTrue(spiral.size in 5 until r.size)
        assertTrue(spiral.all { it.name.contains("spiral", ignoreCase = true) })
        // The chosen option stays first so it can be turned off, and further options narrow within it.
        val opts = Refine.options(r, "ham", setOf("spiral"))
        assertEquals("Spiral", opts.first().label)
        assertTrue(opts.drop(1).all { it.count < spiral.size })
    }

    @Test fun cokeOffersPackSizesFirst() {
        val r = ads("flipp_coke_full.json", "coke")
        val l = labels(r, "coke")
        println("coke: $l")
        assertEquals("12 pack", l.first())
        assertTrue("Dr Pepper" in l)
        val twelve = Refine.filter(r, setOf("#pack:12"))
        assertTrue(twelve.isNotEmpty())
        assertTrue(twelve.all { Regex("(?i)12\\s*-?\\s*(pk|pack|ct)").containsMatchIn(it.name) })
    }

    @Test fun packSizesComeFromKrogerSizeToo() {
        val r = PriceResult("Mariano's", "Coca-Cola Classic Soda", 7.99, "", size = "12 ct / 12 fl oz", source = PriceSource.STORE_PRICE)
        assertTrue("#pack:12" in Refine.features(r))
        assertEquals("hot dog", Refine.stem("Hot") + " " + Refine.stem("Dogs"))
    }

    @Test fun noOddPairsFromOneAd() {
        val r = ads("flipp_coke_full.json", "coke")
        val l = labels(r, "coke", setOf("#pack:12"))
        println("coke 12 pack: $l")
        assertFalse(l.any { it.contains(' ') && it != "12 pack" && it != "Dr Pepper" && it != "San Pellegrino" })
    }
}
