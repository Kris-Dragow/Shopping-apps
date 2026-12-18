package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AlsuperRed
import com.example.ui.theme.AurreraGreen
import com.example.ui.theme.ChedrauiRedBlue
import com.example.ui.theme.CostcoBlue
import com.example.ui.theme.HebRed
import com.example.ui.theme.SorianaGreen
import com.example.ui.theme.WalmartBlue
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StoreBrand(
    val key: String,
    val displayName: String,
    val shortCode: String,
    val accentColor: Color,
    val weeklyTip: String
) {
    ALSUPER(
        key = "ALSUPER",
        displayName = "Alsuper",
        shortCode = "ALS",
        accentColor = AlsuperRed,
        weeklyTip = "Súper Martes en frutas, verduras y cortes selectos con bonificación con tarjeta Club Alsuper."
    ),
    WALMART(
        key = "WALMART",
        displayName = "Walmart",
        shortCode = "WMT",
        accentColor = WalmartBlue,
        weeklyTip = "Martes de Frescura y rebajas 'Liquidación 0.03' en etiqueta amarilla de tienda física."
    ),
    CHEDRAUI(
        key = "CHEDRAUI",
        displayName = "Chedraui",
        shortCode = "CHD",
        accentColor = ChedrauiRedBlue,
        weeklyTip = "Martes y Miércoles de Frutas y Verduras + monedero Mi Chedraui acumula saldo en abarrotes."
    ),
    SORIANA(
        key = "SORIANA",
        displayName = "Soriana",
        shortCode = "SOR",
        accentColor = SorianaGreen,
        weeklyTip = "Martes y Miércoles del Campo + puntos Dobles con Tarjeta Recompensas en días de quincena."
    ),
    HEB(
        key = "HEB",
        displayName = "HEB",
        shortCode = "HEB",
        accentColor = HebRed,
        weeklyTip = "Combo Loco semanal en HEB y cupones digitales Mi HEB con productos de regalo."
    ),
    COSTCO(
        key = "COSTCO",
        displayName = "Costco",
        shortCode = "CST",
        accentColor = CostcoBlue,
        weeklyTip = "Etiquetas terminadas en .97 o asterisco (*) indican liquidación final sin resurtido."
    ),
    AURRERA(
        key = "AURRERA",
        displayName = "Bodega Aurrera",
        shortCode = "AUR",
        accentColor = AurreraGreen,
        weeklyTip = "Morralla de $5, $10 y $20 + liquidaciones de bodega en abarrotes y limpieza."
    );

    companion object {
        fun fromKey(raw: String): StoreBrand =
            entries.firstOrNull {
                it.key.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true) ||
                    it.shortCode.equals(raw, ignoreCase = true)
            } ?: WALMART
    }
}

enum class StoreStrategy(val key: String, val label: String) {
    AUTO("AUTO", "Mejor Opción"),
    ALSUPER("ALSUPER", "Alsuper"),
    WALMART("WALMART", "Walmart"),
    CHEDRAUI("CHEDRAUI", "Chedraui"),
    SORIANA("SORIANA", "Soriana"),
    HEB("HEB", "HEB"),
    COSTCO("COSTCO", "Costco"),
    AURRERA("AURRERA", "Bodega Aurrera");

    companion object {
        fun fromKey(raw: String): StoreStrategy =
            entries.firstOrNull { it.key == raw } ?: AUTO
    }
}

@Keep
@IgnoreExtraProperties
data class ShoppingCartDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val name: String = "Despensa Semanal",
    val budgetLimit: Double = 1500.0,
    val preferredStore: String = StoreStrategy.AUTO.key,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartInviteDoc(
    @DocumentId val inviteCode: String = "",
    val cartId: String = "",
    val ownerId: String = "",
    val cartName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItemDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val cartId: String = "",
    val productId: String = "",
    val barcode: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "Abarrotes",
    val unit: String = "1 pza",
    val quantity: Long = 1L,
    val checked: Boolean = false,
    val priceAlsuper: Double = 0.0,
    val priceWalmart: Double = 0.0,
    val priceChedraui: Double = 0.0,
    val priceSoriana: Double = 0.0,
    val priceHeb: Double = 0.0,
    val priceCostco: Double = 0.0,
    val priceAurrera: Double = 0.0,
    val promoNote: String = "",
    val cheaperAltName: String = "",
    val cheaperAltPrice: Double = 0.0,
    val cheaperAltStore: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priceFor(store: StoreBrand): Double = when (store) {
        StoreBrand.ALSUPER -> priceAlsuper
        StoreBrand.WALMART -> priceWalmart
        StoreBrand.CHEDRAUI -> priceChedraui
        StoreBrand.SORIANA -> priceSoriana
        StoreBrand.HEB -> priceHeb
        StoreBrand.COSTCO -> priceCostco
        StoreBrand.AURRERA -> priceAurrera
    }

    fun cheapestStore(): StoreBrand =
        StoreBrand.entries.minBy { priceFor(it) }

    fun mostExpensiveStore(): StoreBrand =
        StoreBrand.entries.maxBy { priceFor(it) }

    fun minUnitPrice(): Double =
        StoreBrand.entries.minOf { priceFor(it) }

    fun maxUnitPrice(): Double =
        StoreBrand.entries.maxOf { priceFor(it) }

    fun avgUnitPrice(): Double =
        StoreBrand.entries.map { priceFor(it) }.average()
}

data class CatalogProduct(
    val productId: String,
    val name: String,
    val brand: String,
    val category: String,
    val unit: String,
    val priceAlsuper: Double,
    val priceWalmart: Double,
    val priceChedraui: Double,
    val priceSoriana: Double,
    val priceHeb: Double,
    val priceCostco: Double,
    val priceAurrera: Double,
    val barcode: String = "",
    val promoNote: String = "",
    val cheaperAltName: String = "",
    val cheaperAltPrice: Double = 0.0,
    val cheaperAltStore: String = "",
    val isPriceBug: Boolean = false
) {
    fun priceFor(store: StoreBrand): Double = when (store) {
        StoreBrand.ALSUPER -> priceAlsuper
        StoreBrand.WALMART -> priceWalmart
        StoreBrand.CHEDRAUI -> priceChedraui
        StoreBrand.SORIANA -> priceSoriana
        StoreBrand.HEB -> priceHeb
        StoreBrand.COSTCO -> priceCostco
        StoreBrand.AURRERA -> priceAurrera
    }

    fun minPricePair(): Pair<StoreBrand, Double> =
        StoreBrand.entries.map { it to priceFor(it) }.minBy { it.second }

    fun maxPrice(): Double =
        StoreBrand.entries.maxOf { priceFor(it) }
}

data class ProductHistorySeries(
    val itemName: String,
    val labels: List<String>,
    val seriesByStore: Map<StoreBrand, List<Double>>,
    val lowestHistoricalPrice: Double,
    val lowestHistoricalStore: StoreBrand
)

data class ReceiptScanResult(
    val storeDetected: String,
    val products: List<CatalogProduct>,
    val totalTicketAmount: Double,
    val summaryNote: String
)

data class StoreTotalResult(
    val store: StoreBrand,
    val subtotal: Double,
    val itemCount: Int,
    val cheapestItemsCount: Int,
    val savingsVsMax: Double,
    val savingsVsAvg: Double,
    val rank: Int
)

data class SplitAssignment(
    val item: CartItemDoc,
    val bestStore: StoreBrand,
    val unitPrice: Double,
    val lineTotal: Double,
    val lineSavingsVsWorst: Double
)

data class CartComparisonSummary(
    val storeTotals: List<StoreTotalResult>,
    val bestStore: StoreBrand?,
    val worstStore: StoreBrand?,
    val bestTotal: Double,
    val worstTotal: Double,
    val avgTotal: Double,
    val maxSavings: Double,
    val savingsPercent: Int,
    val splitCartTotal: Double,
    val splitCartSavings: Double,
    val splitAssignments: List<SplitAssignment>,
    val potentialAltSwapSavings: Double
)

enum class DealType(val label: String) {
    PRICE_BUG("Bug de Precio"),
    FLASH_OFFER("Oferta"),
    CHEAPER_ALT("Similar Barato"),
    PRO_TIP("Tip de Ahorro")
}

data class SmartDealAlert(
    val id: String,
    val type: DealType,
    val store: StoreBrand,
    val title: String,
    val subtitle: String,
    val savingsAmount: Double,
    val badgeText: String,
    val affectedItemId: String? = null,
    val replacementName: String? = null,
    val replacementPrice: Double? = null,
    val replacementStore: StoreBrand? = null
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val suggestedProducts: List<CatalogProduct> = emptyList(),
    val isError: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface TtsPlaybackState {
    data object Idle : TtsPlaybackState
    data class Generating(val targetId: String) : TtsPlaybackState
    data class Playing(val targetId: String) : TtsPlaybackState
    data class Error(val message: String) : TtsPlaybackState
}
