package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ComparisonEngine
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
import com.example.model.ReceiptScanResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "GeminiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiAssistantStructuredResult(
    val assistantReply: String,
    val suggestedProducts: List<CatalogProduct>
)

class GeminiShoppingAssistant {

    private val productItemSchema = Schema.obj(
        properties = mapOf(
            "productId" to Schema.string(description = "Slug identifier like 'atun_tunny_140'"),
            "name" to Schema.string(description = "Product display name with size"),
            "brand" to Schema.string(description = "Brand name"),
            "category" to Schema.string(description = "One of: Lácteos, Abarrotes, Carnes y Pollo, Frutas y Verduras, Bebidas, Higiene y Limpieza"),
            "unit" to Schema.string(description = "Unit e.g. '1 L', '500 g', '1 kg'"),
            "priceAlsuper" to Schema.double(description = "Estimated MXN price at Alsuper"),
            "priceWalmart" to Schema.double(description = "Estimated MXN price at Walmart"),
            "priceChedraui" to Schema.double(description = "Estimated MXN price at Chedraui"),
            "priceSoriana" to Schema.double(description = "Estimated MXN price at Soriana"),
            "priceHeb" to Schema.double(description = "Estimated MXN price at HEB"),
            "priceCostco" to Schema.double(description = "Estimated comparable unit/pack MXN price at Costco"),
            "priceAurrera" to Schema.double(description = "Estimated MXN price at Bodega Aurrera"),
            "promoNote" to Schema.string(description = "Short offer, price bug alert, or tip"),
            "cheaperAltName" to Schema.string(description = "Similar cheaper alternative name or empty string"),
            "cheaperAltPrice" to Schema.double(description = "Price of cheaper alternative in MXN, or 0"),
            "cheaperAltStore" to Schema.string(description = "ALSUPER, WALMART, CHEDRAUI, SORIANA, HEB, COSTCO, AURRERA, or empty string")
        ),
        optionalProperties = listOf("promoNote", "cheaperAltName", "cheaperAltPrice", "cheaperAltStore")
    )

    private val assistantResponseSchema = Schema.obj(
        properties = mapOf(
            "assistantReply" to Schema.string(
                description = "Helpful, clear answer in Spanish addressing the user's request, cart ordering, savings tips, or price bug analysis."
            ),
            "products" to Schema.array(
                description = "0 to 5 recommended or searched supermarket products in Mexico with estimated prices in MXN across Alsuper, Walmart, Chedraui, Soriana, HEB, Costco, and Bodega Aurrera.",
                items = productItemSchema
            )
        )
    )

    private val receiptResponseSchema = Schema.obj(
        properties = mapOf(
            "storeDetected" to Schema.string(description = "Detected supermarket name from receipt (e.g. Walmart, HEB, Costco, Soriana, Chedraui, Alsuper, Bodega Aurrera, o Desconocido)"),
            "totalTicketAmount" to Schema.double(description = "Total amount paid shown on the receipt in MXN, or 0 if unreadable"),
            "summaryNote" to Schema.string(description = "Short Spanish analysis of whether they overpaid or could save in another store"),
            "products" to Schema.array(
                description = "Up to 12 products parsed from the receipt with the receipt price and estimated competitor prices across all 7 Mexican stores.",
                items = productItemSchema
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            """
            Eres NeoBot, el asistente futurista experto en ahorro de supermercados en México (Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera) dentro de la app NeoCart.
            Reglas:
            1. Responde siempre en español claro, amigable, directo y con datos prácticos de ahorro en pesos mexicanos (MXN).
            2. Ayuda al usuario a elegir la mejor tienda entre las 7 cadenas, ordenar su lista por pasillos o presupuesto, detectar posibles ofertas o bugs de precio (errores de etiqueta, Combo Loco, liquidaciones .03/.97, 3x2) y sugerir productos similares más baratos.
            3. Si el usuario pide buscar productos, armar una receta o encontrar opciones económicas, incluye de 2 a 5 productos concretos en el arreglo `products` con precios estimados realistas para las 7 tiendas (Alsuper, Walmart, Chedraui, Soriana, HEB, Costco, Bodega Aurrera), además de alternativas similares más baratas.
            4. Si el usuario solo pide ordenar o analizar su carrito actual sin buscar nuevos artículos, devuelve `products` vacío `[]` y entrega el análisis ordenado en `assistantReply`.
            """.trimIndent()
        )
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        sysInstruction: com.google.firebase.ai.type.Content? = sharedSystemInstruction
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sysInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, assistantResponseSchema)
    }

    private val fallbackModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, assistantResponseSchema)
    }

    private val receiptInstruction = content {
        text(
            """
            Eres un analizador óptico de tickets de supermercado en México para NeoCart.
            Extrae los artículos visibles del ticket (nombre, marca estimada, categoría/pasillo, unidad y precio unitario pagado) y compara cada producto estimando su precio actual en Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera en pesos mexicanos (MXN).
            Responde únicamente con JSON válido siguiendo el esquema.
            """.trimIndent()
        )
    }

    private val primaryReceiptModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, receiptResponseSchema, receiptInstruction)
    }

    private val fallbackReceiptModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, receiptResponseSchema, receiptInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askAssistant(
        userQuery: String,
        cartItems: List<CartItemDoc>,
        summary: CartComparisonSummary,
        budgetLimit: Double
    ): AiAssistantStructuredResult {
        val cartContext = buildString {
            appendLine("Presupuesto meta: ${ComparisonEngine.formatMxn(budgetLimit)}")
            if (cartItems.isEmpty()) {
                appendLine("El carrito actual está vacío.")
            } else {
                appendLine("Mejor tienda actual: ${summary.bestStore?.displayName ?: "N/A"} (${ComparisonEngine.formatMxn(summary.bestTotal)}), ahorro máximo vs tienda más cara: ${ComparisonEngine.formatMxn(summary.maxSavings)}.")
                appendLine("Total en modo carrito dividido: ${ComparisonEngine.formatMxn(summary.splitCartTotal)}.")
                appendLine("Artículos en el carrito:")
                cartItems.take(25).forEach { item ->
                    appendLine(
                        "- ${item.quantity}x ${item.name} (${item.category}, ${item.unit}): " +
                            "Alsuper=${item.priceAlsuper}, Walmart=${item.priceWalmart}, " +
                            "Chedraui=${item.priceChedraui}, Soriana=${item.priceSoriana}, " +
                            "HEB=${item.priceHeb}, Costco=${item.priceCostco}, Aurrera=${item.priceAurrera}" +
                            (if (item.promoNote.isNotBlank()) " [Nota: ${item.promoNote}]" else "") +
                            (if (item.cheaperAltName.isNotBlank()) " [Alt: ${item.cheaperAltName} a ${item.cheaperAltPrice}]" else "")
                    )
                }
            }
        }

        val fullPrompt = """
            Contexto del carrito del usuario:
            $cartContext

            Solicitud del usuario:
            $userQuery
        """.trimIndent()

        val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("El modelo devolvió una respuesta vacía.")
        }

        val json = JSONObject(rawJson)
        val reply = json.optString("assistantReply", "").ifBlank {
            "Listo, analicé tu carrito y encontré opciones de ahorro."
        }
        val parsedProducts = parseProductsArray(json.optJSONArray("products"), prefix = "ai_prod")

        return AiAssistantStructuredResult(
            assistantReply = reply,
            suggestedProducts = parsedProducts
        )
    }

    suspend fun analyzeReceiptImage(bitmap: Bitmap): ReceiptScanResult {
        val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1600)
        val promptContent = content {
            image(scaled)
            text("Analiza este ticket de compra en español. Extrae los artículos principales, detecta la tienda y compara sus precios estimados en Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera.")
        }

        val rawJson = runWithFallback(primaryReceiptModel, fallbackReceiptModel) { model ->
            val response = model.generateContent(promptContent)
            response.text.orEmpty()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("No se pudo leer contenido del ticket. Intenta con una foto más clara.")
        }

        val json = JSONObject(rawJson)
        val storeDetected = json.optString("storeDetected", "Supermercado").ifBlank { "Supermercado" }
        val totalTicket = json.optDouble("totalTicketAmount", 0.0).coerceAtLeast(0.0)
        val summaryNote = json.optString("summaryNote", "").ifBlank {
            "Ticket analizado correctamente."
        }
        val products = parseProductsArray(json.optJSONArray("products"), prefix = "ticket_prod")

        return ReceiptScanResult(
            storeDetected = storeDetected,
            products = products,
            totalTicketAmount = totalTicket,
            summaryNote = summaryNote
        )
    }

    private fun parseProductsArray(productsArray: JSONArray?, prefix: String): List<CatalogProduct> {
        val parsedProducts = mutableListOf<CatalogProduct>()
        if (productsArray == null) return parsedProducts
        for (i in 0 until productsArray.length()) {
            val obj = productsArray.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            if (name.isEmpty()) continue
            val rawId = obj.optString("productId", "").trim()
            val safeId = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank {
                "${prefix}_${System.currentTimeMillis()}_$i"
            }
            val pAls = obj.optDouble("priceAlsuper", 0.0).coerceAtLeast(1.0)
            val pWmt = obj.optDouble("priceWalmart", 0.0).coerceAtLeast(1.0)
            val pChd = obj.optDouble("priceChedraui", 0.0).coerceAtLeast(1.0)
            val pSor = obj.optDouble("priceSoriana", 0.0).coerceAtLeast(1.0)
            val pHeb = obj.optDouble("priceHeb", pAls).coerceAtLeast(1.0)
            val pCst = obj.optDouble("priceCostco", max(1.0, pWmt * 0.92)).coerceAtLeast(1.0)
            val pAur = obj.optDouble("priceAurrera", max(1.0, pChd * 0.96)).coerceAtLeast(1.0)
            val promo = obj.optString("promoNote", "").trim()
            parsedProducts.add(
                CatalogProduct(
                    productId = safeId.take(120),
                    name = name.take(100),
                    brand = obj.optString("brand", "Sugerido IA").take(60),
                    category = obj.optString("category", "Abarrotes").take(40).ifBlank { "Abarrotes" },
                    unit = obj.optString("unit", "1 pza").take(30).ifBlank { "1 pza" },
                    priceAlsuper = pAls,
                    priceWalmart = pWmt,
                    priceChedraui = pChd,
                    priceSoriana = pSor,
                    priceHeb = pHeb,
                    priceCostco = pCst,
                    priceAurrera = pAur,
                    promoNote = promo.take(160),
                    cheaperAltName = obj.optString("cheaperAltName", "").trim().take(100),
                    cheaperAltPrice = obj.optDouble("cheaperAltPrice", 0.0).coerceAtLeast(0.0),
                    cheaperAltStore = obj.optString("cheaperAltStore", "").trim().take(20),
                    isPriceBug = promo.contains("bug", ignoreCase = true)
                )
            )
        }
        return parsedProducts
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
