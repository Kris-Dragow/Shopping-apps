package com.example.ai

import android.util.Log
import com.example.data.ComparisonEngine
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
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
import org.json.JSONObject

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

    private val assistantResponseSchema = Schema.obj(
        properties = mapOf(
            "assistantReply" to Schema.string(
                description = "Helpful, clear answer in Spanish addressing the user's request, cart ordering, savings tips, or price bug analysis."
            ),
            "products" to Schema.array(
                description = "0 to 5 recommended or searched supermarket products in Mexico with estimated prices in MXN across Alsuper, Walmart, Chedraui, and Soriana.",
                items = Schema.obj(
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
                        "promoNote" to Schema.string(description = "Short offer, price bug alert, or tip"),
                        "cheaperAltName" to Schema.string(description = "Similar cheaper alternative name or empty string"),
                        "cheaperAltPrice" to Schema.double(description = "Price of cheaper alternative in MXN, or 0"),
                        "cheaperAltStore" to Schema.string(description = "ALSUPER, WALMART, CHEDRAUI, SORIANA, or empty string")
                    ),
                    optionalProperties = listOf("promoNote", "cheaperAltName", "cheaperAltPrice", "cheaperAltStore")
                )
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            """
            Eres NeoBot, el asistente futurista experto en ahorro de supermercados en México (Alsuper, Walmart, Chedraui y Soriana) dentro de la app NeoCart.
            Reglas:
            1. Responde siempre en español claro, amigable, directo y con datos prácticos de ahorro en pesos mexicanos (MXN).
            2. Ayuda al usuario a elegir la mejor tienda, ordenar su lista por pasillos o presupuesto, detectar posibles ofertas o bugs de precio (errores de etiqueta, liquidaciones 0.03, 3x2) y sugerir productos similares más baratos.
            3. Si el usuario pide buscar productos, armar una receta o encontrar opciones económicas, incluye de 2 a 5 productos concretos en el arreglo `products` con precios estimados realistas para Alsuper, Walmart, Chedraui y Soriana, además de alternativas similares más baratas.
            4. Si el usuario solo pide ordenar o analizar su carrito actual sin buscar nuevos artículos, devuelve `products` vacío `[]` y entrega el análisis ordenado en `assistantReply`.
            """.trimIndent()
        )
    }

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = assistantResponseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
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
                            "Chedraui=${item.priceChedraui}, Soriana=${item.priceSoriana}" +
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

        val rawJson = runWithFallback { model ->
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
        val productsArray = json.optJSONArray("products")
        val parsedProducts = mutableListOf<CatalogProduct>()
        if (productsArray != null) {
            for (i in 0 until productsArray.length()) {
                val obj = productsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val rawId = obj.optString("productId", "").trim()
                val safeId = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank {
                    "ai_prod_${System.currentTimeMillis()}_$i"
                }
                val pAls = obj.optDouble("priceAlsuper", 0.0).coerceAtLeast(1.0)
                val pWmt = obj.optDouble("priceWalmart", 0.0).coerceAtLeast(1.0)
                val pChd = obj.optDouble("priceChedraui", 0.0).coerceAtLeast(1.0)
                val pSor = obj.optDouble("priceSoriana", 0.0).coerceAtLeast(1.0)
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
                        promoNote = promo.take(160),
                        cheaperAltName = obj.optString("cheaperAltName", "").trim().take(100),
                        cheaperAltPrice = obj.optDouble("cheaperAltPrice", 0.0).coerceAtLeast(0.0),
                        cheaperAltStore = obj.optString("cheaperAltStore", "").trim().take(20),
                        isPriceBug = promo.contains("bug", ignoreCase = true)
                    )
                )
            }
        }

        return AiAssistantStructuredResult(
            assistantReply = reply,
            suggestedProducts = parsedProducts
        )
    }
}
