package com.example

import com.example.data.ComparisonEngine
import com.example.model.CartItemDoc
import com.example.model.DealType
import com.example.model.StoreBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComparisonEngineTest {

    @Test
    fun compareCart_findsBestStoreAndSavings() {
        val items = listOf(
            CartItemDoc(
                id = "1",
                name = "Leche 1L",
                quantity = 2L,
                priceAlsuper = 26.0,
                priceWalmart = 29.0,
                priceChedraui = 24.0,
                priceSoriana = 27.0,
                promoNote = "Oferta 2x$47",
                cheaperAltName = "Leche Selecto 1L",
                cheaperAltPrice = 20.0,
                cheaperAltStore = "CHEDRAUI"
            ),
            CartItemDoc(
                id = "2",
                name = "Aceite Nutrioli",
                quantity = 1L,
                priceAlsuper = 45.0,
                priceWalmart = 47.0,
                priceChedraui = 43.0,
                priceSoriana = 29.0,
                promoNote = "BUG DE PRECIO Soriana",
                cheaperAltName = "",
                cheaperAltPrice = 0.0,
                cheaperAltStore = ""
            )
        )

        val summary = ComparisonEngine.compareCart(items)
        assertEquals(StoreBrand.SORIANA, summary.bestStore)
        assertEquals(83.0, summary.bestTotal, 0.01) // 2*27 + 29 = 83
        assertEquals(StoreBrand.WALMART, summary.worstStore)
        assertEquals(105.0, summary.worstTotal, 0.01) // 2*29 + 47 = 105
        assertEquals(22.0, summary.maxSavings, 0.01)
        assertEquals(77.0, summary.splitCartTotal, 0.01) // 2*24 + 29 = 77
        assertEquals(8.0, summary.potentialAltSwapSavings, 0.01) // (24 - 20) * 2 = 8

        val alerts = ComparisonEngine.buildSmartAlerts(items)
        assertTrue(alerts.any { it.type == DealType.PRICE_BUG && it.store == StoreBrand.SORIANA })
        assertTrue(alerts.any { it.type == DealType.CHEAPER_ALT && it.replacementName == "Leche Selecto 1L" })
    }
}
