package com.example

import com.example.data.CatalogData
import com.example.data.ComparisonEngine
import com.example.model.CartItemDoc
import com.example.model.DealType
import com.example.model.StoreBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComparisonEngineTest {

    @Test
    fun compareCart_findsBestStoreAcrossAllSevenStoresAndExportsByAisle() {
        val items = listOf(
            CartItemDoc(
                id = "1",
                name = "Leche 1L",
                category = "Lácteos",
                unit = "1 L",
                quantity = 2L,
                priceAlsuper = 26.0,
                priceWalmart = 29.0,
                priceChedraui = 24.0,
                priceSoriana = 27.0,
                priceHeb = 26.5,
                priceCostco = 22.5,
                priceAurrera = 25.0,
                promoNote = "Caja Costco",
                cheaperAltName = "Leche Selecto 1L",
                cheaperAltPrice = 20.0,
                cheaperAltStore = "CHEDRAUI"
            ),
            CartItemDoc(
                id = "2",
                name = "Aceite Nutrioli",
                category = "Abarrotes",
                unit = "946 ml",
                quantity = 1L,
                priceAlsuper = 45.0,
                priceWalmart = 47.0,
                priceChedraui = 43.0,
                priceSoriana = 29.0,
                priceHeb = 44.0,
                priceCostco = 39.0,
                priceAurrera = 41.0,
                promoNote = "BUG DE PRECIO Soriana",
                cheaperAltName = "",
                cheaperAltPrice = 0.0,
                cheaperAltStore = ""
            )
        )

        val summary = ComparisonEngine.compareCart(items)
        assertEquals(7, summary.storeTotals.size)
        assertEquals(StoreBrand.SORIANA, summary.bestStore)
        assertEquals(83.0, summary.bestTotal, 0.01) // 2*27 + 29 = 83
        assertEquals(StoreBrand.WALMART, summary.worstStore)
        assertEquals(105.0, summary.worstTotal, 0.01) // 2*29 + 47 = 105
        assertEquals(22.0, summary.maxSavings, 0.01)
        assertEquals(74.0, summary.splitCartTotal, 0.01) // 2*22.5 + 29 = 74
        assertEquals(5.0, summary.potentialAltSwapSavings, 0.01) // (22.5 - 20) * 2 = 5

        val alerts = ComparisonEngine.buildSmartAlerts(items)
        assertTrue(alerts.any { it.type == DealType.PRICE_BUG && it.store == StoreBrand.SORIANA })
        assertTrue(alerts.any { it.type == DealType.CHEAPER_ALT && it.replacementName == "Leche Selecto 1L" })

        val export = ComparisonEngine.formatAisleExportText("Despensa", items, summary)
        assertTrue(export.contains("Pasillo: Lácteos"))
        assertTrue(export.contains("Pasillo: Abarrotes"))
        assertTrue(export.contains("Costco"))
        assertTrue(export.contains("Leche 1L"))

        val barcodeMatch = CatalogData.findByBarcode("7501055300075")
        assertEquals("coca_cola_3l", barcodeMatch?.productId)
    }
}
