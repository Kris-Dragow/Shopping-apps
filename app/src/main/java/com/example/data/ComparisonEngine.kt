package com.example.data

import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.DealType
import com.example.model.SmartDealAlert
import com.example.model.SplitAssignment
import com.example.model.StoreBrand
import com.example.model.StoreTotalResult
import kotlin.math.roundToInt

object ComparisonEngine {

    fun compareCart(items: List<CartItemDoc>): CartComparisonSummary {
        if (items.isEmpty()) {
            return CartComparisonSummary(
                storeTotals = StoreBrand.entries.mapIndexed { idx, store ->
                    StoreTotalResult(
                        store = store,
                        subtotal = 0.0,
                        itemCount = 0,
                        cheapestItemsCount = 0,
                        savingsVsMax = 0.0,
                        savingsVsAvg = 0.0,
                        rank = idx + 1
                    )
                },
                bestStore = null,
                worstStore = null,
                bestTotal = 0.0,
                worstTotal = 0.0,
                avgTotal = 0.0,
                maxSavings = 0.0,
                savingsPercent = 0,
                splitCartTotal = 0.0,
                splitCartSavings = 0.0,
                splitAssignments = emptyList(),
                potentialAltSwapSavings = 0.0
            )
        }

        val rawTotals = StoreBrand.entries.associateWith { store ->
            items.sumOf { it.priceFor(store) * it.quantity }
        }
        val worstTotal = rawTotals.values.maxOrNull() ?: 0.0
        val avgTotal = rawTotals.values.average()

        val sortedStores = StoreBrand.entries.sortedBy { rawTotals[it] ?: 0.0 }

        val storeTotals = sortedStores.mapIndexed { index, store ->
            val subtotal = rawTotals[store] ?: 0.0
            val cheapestCount = items.count { it.cheapestStore() == store }
            StoreTotalResult(
                store = store,
                subtotal = subtotal,
                itemCount = items.sumOf { it.quantity.toInt() },
                cheapestItemsCount = cheapestCount,
                savingsVsMax = (worstTotal - subtotal).coerceAtLeast(0.0),
                savingsVsAvg = (avgTotal - subtotal).coerceAtLeast(0.0),
                rank = index + 1
            )
        }

        val bestResult = storeTotals.first()
        val worstResult = storeTotals.last()
        val maxSavings = (worstResult.subtotal - bestResult.subtotal).coerceAtLeast(0.0)
        val savingsPercent = if (worstResult.subtotal > 0.0) {
            ((maxSavings / worstResult.subtotal) * 100.0).roundToInt()
        } else 0

        val splitAssignments = items.map { item ->
            val bestItemStore = item.cheapestStore()
            val minUnit = item.priceFor(bestItemStore)
            val maxUnit = item.maxUnitPrice()
            SplitAssignment(
                item = item,
                bestStore = bestItemStore,
                unitPrice = minUnit,
                lineTotal = minUnit * item.quantity,
                lineSavingsVsWorst = ((maxUnit - minUnit) * item.quantity).coerceAtLeast(0.0)
            )
        }

        val splitTotal = splitAssignments.sumOf { it.lineTotal }
        val splitSavings = (worstResult.subtotal - splitTotal).coerceAtLeast(0.0)

        val altSavings = items.sumOf { item ->
            if (item.cheaperAltName.isNotBlank() && item.cheaperAltPrice > 0.0) {
                val currentBest = item.minUnitPrice()
                ((currentBest - item.cheaperAltPrice) * item.quantity).coerceAtLeast(0.0)
            } else 0.0
        }

        return CartComparisonSummary(
            storeTotals = storeTotals,
            bestStore = bestResult.store,
            worstStore = worstResult.store,
            bestTotal = bestResult.subtotal,
            worstTotal = worstResult.subtotal,
            avgTotal = avgTotal,
            maxSavings = maxSavings,
            savingsPercent = savingsPercent,
            splitCartTotal = splitTotal,
            splitCartSavings = splitSavings,
            splitAssignments = splitAssignments,
            potentialAltSwapSavings = altSavings
        )
    }

    fun buildSmartAlerts(items: List<CartItemDoc>): List<SmartDealAlert> {
        val alerts = mutableListOf<SmartDealAlert>()

        items.forEach { item ->
            val cheapest = item.cheapestStore()
            val minPrice = item.priceFor(cheapest)
            val avgPrice = item.avgUnitPrice()
            val dropRatio = if (avgPrice > 0.0) (avgPrice - minPrice) / avgPrice else 0.0
            val isBug = item.promoNote.contains("BUG", ignoreCase = true) || dropRatio >= 0.25

            if (isBug) {
                val savings = ((avgPrice - minPrice) * item.quantity).coerceAtLeast(0.0)
                alerts.add(
                    SmartDealAlert(
                        id = "bug_${item.id}",
                        type = DealType.PRICE_BUG,
                        store = cheapest,
                        title = "Posible Bug de Precio: ${item.name}",
                        subtitle = if (item.promoNote.isNotBlank()) item.promoNote
                        else "Precio anómalo en ${cheapest.displayName}: ${formatMxn(minPrice)} vs promedio ${formatMxn(avgPrice)}.",
                        savingsAmount = savings,
                        badgeText = "-${(dropRatio * 100).roundToInt()}% BUG",
                        affectedItemId = item.id
                    )
                )
            } else if (item.promoNote.isNotBlank()) {
                val savings = ((item.maxUnitPrice() - minPrice) * item.quantity).coerceAtLeast(0.0)
                alerts.add(
                    SmartDealAlert(
                        id = "offer_${item.id}",
                        type = DealType.FLASH_OFFER,
                        store = cheapest,
                        title = "Oferta en ${cheapest.displayName}: ${item.name}",
                        subtitle = item.promoNote,
                        savingsAmount = savings,
                        badgeText = "OFERTA",
                        affectedItemId = item.id
                    )
                )
            }

            if (item.cheaperAltName.isNotBlank() && item.cheaperAltPrice > 0.0) {
                val currentBest = item.minUnitPrice()
                val diffPerUnit = currentBest - item.cheaperAltPrice
                if (diffPerUnit >= 2.0) {
                    val altStore = StoreBrand.fromKey(item.cheaperAltStore)
                    alerts.add(
                        SmartDealAlert(
                            id = "alt_${item.id}",
                            type = DealType.CHEAPER_ALT,
                            store = altStore,
                            title = "Similar más barato: ${item.cheaperAltName}",
                            subtitle = "Reemplaza '${item.name}' (${formatMxn(currentBest)}) por ${formatMxn(item.cheaperAltPrice)} en ${altStore.displayName}.",
                            savingsAmount = diffPerUnit * item.quantity,
                            badgeText = "AHORRO EXTRA",
                            affectedItemId = item.id,
                            replacementName = item.cheaperAltName,
                            replacementPrice = item.cheaperAltPrice,
                            replacementStore = altStore
                        )
                    )
                }
            }
        }

        val cartProductIds = items.map { it.productId }.toSet()
        CatalogData.products.filter { it.isPriceBug && it.productId !in cartProductIds }.forEach { prod ->
            val minPair = prod.minPricePair()
            val maxP = prod.maxPrice()
            alerts.add(
                SmartDealAlert(
                    id = "discover_bug_${prod.productId}",
                    type = DealType.PRICE_BUG,
                    store = minPair.first,
                    title = "Radar Global: ${prod.name}",
                    subtitle = prod.promoNote,
                    savingsAmount = (maxP - minPair.second).coerceAtLeast(0.0),
                    badgeText = "RADAR BUG"
                )
            )
        }

        StoreBrand.entries.forEach { store ->
            alerts.add(
                SmartDealAlert(
                    id = "tip_${store.key}",
                    type = DealType.PRO_TIP,
                    store = store,
                    title = "Tip Estratégico ${store.displayName}",
                    subtitle = store.weeklyTip,
                    savingsAmount = 0.0,
                    badgeText = "PRO TIP"
                )
            )
        }

        return alerts.sortedBy { it.type.ordinal }
    }

    fun formatAisleExportText(
        cartName: String,
        items: List<CartItemDoc>,
        summary: CartComparisonSummary
    ): String {
        if (items.isEmpty()) {
            return "Lista NeoCart ($cartName): aún no hay artículos en el carrito."
        }
        val aisleOrder = listOf(
            "Frutas y Verduras",
            "Carnes y Pollo",
            "Lácteos",
            "Abarrotes",
            "Bebidas",
            "Higiene y Limpieza"
        )
        val grouped = items.groupBy { it.category.ifBlank { "Abarrotes" } }
        val orderedKeys = grouped.keys.sortedBy { cat ->
            val idx = aisleOrder.indexOfFirst { it.equals(cat, ignoreCase = true) }
            if (idx >= 0) idx else Int.MAX_VALUE
        }

        return buildString {
            appendLine("🛒 *NeoCart - $cartName* (Lista por pasillos)")
            summary.bestStore?.let { best ->
                appendLine(
                    "🏆 Mejor tienda hoy: ${best.displayName} • Total ${formatMxn(summary.bestTotal)} (Ahorras ${formatMxn(summary.maxSavings)} / ${summary.savingsPercent}%)"
                )
            }
            if (summary.splitCartSavings > summary.maxSavings + 5.0) {
                appendLine("⚡ Compra dividida recomendada: ${formatMxn(summary.splitCartTotal)}")
            }
            appendLine()

            orderedKeys.forEach { aisle ->
                appendLine("📍 *Pasillo: $aisle*")
                val aisleItems = grouped[aisle].orEmpty().sortedWith(compareBy<CartItemDoc> { it.checked }.thenBy { it.name })
                aisleItems.forEach { item ->
                    val mark = if (item.checked) "[x]" else "[ ]"
                    val bestItemStore = item.cheapestStore()
                    val unitPrice = item.priceFor(bestItemStore)
                    val lineTotal = unitPrice * item.quantity
                    appendLine(
                        "$mark ${item.quantity}x ${item.name} (${item.unit}) — ${bestItemStore.displayName} ${formatMxn(lineTotal)}"
                    )
                }
                appendLine()
            }
            appendLine("Generado con NeoCart • Comparador 7 Supermercados")
        }.trim()
    }

    fun formatMxn(amount: Double): String {
        val rounded = (amount * 100.0).roundToInt() / 100.0
        return String.format(java.util.Locale.US, "$%,.2f", rounded)
    }
}
