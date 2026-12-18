package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
import com.example.model.ShoppingCartDoc
import com.example.model.StoreBrand
import com.example.model.StoreStrategy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class CartRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para acceder a tus carritos.")
    }

    fun observeCarts(userId: String): Flow<List<ShoppingCartDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada; rechazando lectura de otro usuario." }
        val path = "users/$userId/carts"
        emitAll(
            db.collection("users").document(userId).collection("carts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShoppingCartDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCartItems(userId: String, cartId: String): Flow<List<CartItemDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada; rechazando lectura de otro usuario." }
        require(cartId.isNotBlank()) { "El ID del carrito no puede estar vacío." }
        val path = "users/$userId/carts/$cartId/items"
        emitAll(
            db.collection("users").document(userId)
                .collection("carts").document(cartId)
                .collection("items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartItemDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<CartItemDoc> { it.checked }.thenBy { it.category }.thenBy { it.name })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureStarterCartIfEmpty(userId: String): Result<String?> {
        val cartsColPath = "users/$userId/carts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cartsRef = db.collection("users").document(uid).collection("carts")
            val existing = cartsRef.limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(existing.documents.first().id)
            }

            val newCartRef = cartsRef.document()
            val cartId = newCartRef.id
            val batch = db.batch()
            batch.set(
                newCartRef,
                mapOf(
                    "userId" to uid,
                    "name" to "Despensa Semanal",
                    "budgetLimit" to 1200.0,
                    "preferredStore" to StoreStrategy.AUTO.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val starterProducts = CatalogData.products.filter { it.productId in CatalogData.starterProductIds }
            starterProducts.forEach { prod ->
                val itemRef = newCartRef.collection("items").document()
                batch.set(itemRef, buildItemCreatePayload(uid, cartId, prod, quantity = 1L))
            }

            batch.commit().await()
            Result.success(cartId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, cartsColPath)
            Result.failure(e)
        }
    }

    suspend fun createCart(userId: String, name: String, budgetLimit: Double): Result<String> {
        val cleanName = name.trim().take(60)
        val safeBudget = budgetLimit.coerceIn(0.0, 1_000_000.0)
        var docPath = "users/$userId/carts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanName.isNotEmpty()) { "Ingresa un nombre para el carrito." }
            val cartRef = db.collection("users").document(uid).collection("carts").document()
            docPath = cartRef.path
            cartRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "budgetLimit" to safeBudget,
                    "preferredStore" to StoreStrategy.AUTO.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(cartRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCartSettings(
        userId: String,
        cartId: String,
        name: String,
        budgetLimit: Double,
        preferredStore: StoreStrategy
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        val safeBudget = budgetLimit.coerceIn(0.0, 1_000_000.0)
        val docPath = "users/$userId/carts/$cartId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && cleanName.isNotEmpty())
            db.collection("users").document(uid).collection("carts").document(cartId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "budgetLimit" to safeBudget,
                        "preferredStore" to preferredStore.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addProductToCart(
        userId: String,
        cartId: String,
        product: CatalogProduct,
        existingItems: List<CartItemDoc>
    ): Result<Unit> {
        val existingMatch = existingItems.firstOrNull {
            it.productId == product.productId || it.name.equals(product.name, ignoreCase = true)
        }
        if (existingMatch != null) {
            val nextQty = (existingMatch.quantity + 1L).coerceAtMost(99L)
            return updateItemQuantity(userId, cartId, existingMatch.id, nextQty)
        }

        var docPath = "users/$userId/carts/$cartId/items"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank())
            val itemRef = db.collection("users").document(uid)
                .collection("carts").document(cartId)
                .collection("items").document()
            docPath = itemRef.path
            itemRef.set(buildItemCreatePayload(uid, cartId, product, quantity = 1L)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItemQuantity(
        userId: String,
        cartId: String,
        itemId: String,
        newQuantity: Long
    ): Result<Unit> {
        if (newQuantity <= 0L) {
            return deleteCartItem(userId, cartId, itemId)
        }
        val clamped = newQuantity.coerceIn(1L, 99L)
        val docPath = "users/$userId/carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            db.collection("users").document(uid)
                .collection("carts").document(cartId)
                .collection("items").document(itemId)
                .update(
                    mapOf(
                        "quantity" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleItemChecked(
        userId: String,
        cartId: String,
        itemId: String,
        checked: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            db.collection("users").document(uid)
                .collection("carts").document(cartId)
                .collection("items").document(itemId)
                .update(
                    mapOf(
                        "checked" to checked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun swapToCheaperAlternative(
        userId: String,
        cartId: String,
        item: CartItemDoc
    ): Result<Unit> {
        if (item.cheaperAltName.isBlank() || item.cheaperAltPrice <= 0.0) {
            return Result.failure(IllegalArgumentException("Este artículo no tiene alternativa registrada."))
        }
        val altStore = StoreBrand.fromKey(item.cheaperAltStore)
        val altBase = item.cheaperAltPrice.coerceIn(1.0, 100_000.0)
        // Generate realistic 4-store pricing centered on the cheaper alternative
        val pAlsuper = if (altStore == StoreBrand.ALSUPER) altBase else (altBase * 1.07)
        val pWalmart = if (altStore == StoreBrand.WALMART) altBase else (altBase * 1.09)
        val pChedraui = if (altStore == StoreBrand.CHEDRAUI) altBase else (altBase * 1.05)
        val pSoriana = if (altStore == StoreBrand.SORIANA) altBase else (altBase * 1.08)

        val docPath = "users/$userId/carts/$cartId/items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid)
                .collection("carts").document(cartId)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "productId" to "alt_${item.productId}".take(128),
                        "name" to item.cheaperAltName.take(100),
                        "brand" to "Marca Ahorro",
                        "promoNote" to "Optimizado por NeoCart en ${altStore.displayName}",
                        "priceAlsuper" to max(1.0, (pAlsuper * 100).toInt() / 100.0),
                        "priceWalmart" to max(1.0, (pWalmart * 100).toInt() / 100.0),
                        "priceChedraui" to max(1.0, (pChedraui * 100).toInt() / 100.0),
                        "priceSoriana" to max(1.0, (pSoriana * 100).toInt() / 100.0),
                        "cheaperAltName" to "",
                        "cheaperAltPrice" to 0.0,
                        "cheaperAltStore" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCartItem(userId: String, cartId: String, itemId: String): Result<Unit> {
        val docPath = "users/$userId/carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            db.collection("users").document(uid)
                .collection("carts").document(cartId)
                .collection("items").document(itemId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildItemCreatePayload(
        uid: String,
        cartId: String,
        product: CatalogProduct,
        quantity: Long
    ): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "cartId" to cartId,
            "productId" to product.productId.take(128).ifBlank { "prod_${System.currentTimeMillis()}" },
            "name" to product.name.trim().take(100).ifBlank { "Producto" },
            "brand" to product.brand.trim().take(60),
            "category" to product.category.trim().take(40).ifBlank { "Abarrotes" },
            "unit" to product.unit.trim().take(30).ifBlank { "1 pza" },
            "quantity" to quantity.coerceIn(1L, 99L),
            "checked" to false,
            "priceAlsuper" to product.priceAlsuper.coerceIn(0.0, 100_000.0),
            "priceWalmart" to product.priceWalmart.coerceIn(0.0, 100_000.0),
            "priceChedraui" to product.priceChedraui.coerceIn(0.0, 100_000.0),
            "priceSoriana" to product.priceSoriana.coerceIn(0.0, 100_000.0),
            "promoNote" to product.promoNote.trim().take(160),
            "cheaperAltName" to product.cheaperAltName.trim().take(100),
            "cheaperAltPrice" to product.cheaperAltPrice.coerceIn(0.0, 100_000.0),
            "cheaperAltStore" to product.cheaperAltStore.trim().take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
