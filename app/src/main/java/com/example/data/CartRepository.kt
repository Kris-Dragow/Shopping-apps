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
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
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

    companion object {
        const val CARTS_PAGE_SIZE = 15L
        const val ITEMS_PAGE_SIZE = 30L
        private const val MAX_BATCH_OPS = 450
    }

    private val inviteRandom = SecureRandom()
    private val inviteAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun generateInviteCode(): String = buildString(8) {
        repeat(8) {
            append(inviteAlphabet[inviteRandom.nextInt(inviteAlphabet.length)])
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para acceder a tus carritos.")
    }

    fun observeCarts(userId: String, pageSize: Long = CARTS_PAGE_SIZE): Flow<List<ShoppingCartDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada; rechazando lectura de otro usuario." }
        val safeLimit = pageSize.coerceIn(1L, 200L)
        val path = "carts"
        emitAll(
            db.collection("carts")
                .whereArrayContains("memberUids", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShoppingCartDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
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

    fun observeCartItems(
        userId: String,
        cartId: String,
        pageSize: Long = ITEMS_PAGE_SIZE
    ): Flow<List<CartItemDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada; rechazando lectura de otro usuario." }
        require(cartId.isNotBlank()) { "El ID del carrito no puede estar vacío." }
        val safeLimit = pageSize.coerceIn(1L, 300L)
        val path = "carts/$cartId/items"
        emitAll(
            db.collection("carts")
                .document(cartId)
                .collection("items")
                .whereArrayContains("memberUids", uid)
                .orderBy("checked", Query.Direction.ASCENDING)
                .orderBy("category", Query.Direction.ASCENDING)
                .orderBy("name", Query.Direction.ASCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartItemDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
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
        val cartsColPath = "carts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val existing = db.collection("carts")
                .whereArrayContains("memberUids", uid)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) {
                return Result.success(existing.documents.first().id)
            }

            val newCartRef = db.collection("carts").document()
            val cartId = newCartRef.id
            val inviteCode = generateInviteCode()
            val inviteRef = db.collection("cart_invites").document(inviteCode)
            val members = listOf(uid)

            val batch = db.batch()
            batch.set(
                newCartRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to members,
                    "inviteCode" to inviteCode,
                    "name" to "Despensa Semanal",
                    "budgetLimit" to 1200.0,
                    "preferredStore" to StoreStrategy.AUTO.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "cartId" to cartId,
                    "ownerId" to uid,
                    "cartName" to "Despensa Semanal",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val starterProducts = CatalogData.products.filter { it.productId in CatalogData.starterProductIds }
            starterProducts.forEach { prod ->
                val itemRef = newCartRef.collection("items").document()
                batch.set(itemRef, buildItemCreatePayload(uid, members, cartId, prod, quantity = 1L))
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
        var docPath = "carts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanName.isNotEmpty()) { "Ingresa un nombre para el carrito." }
            val cartRef = db.collection("carts").document()
            val inviteCode = generateInviteCode()
            val inviteRef = db.collection("cart_invites").document(inviteCode)
            docPath = cartRef.path

            val batch = db.batch()
            batch.set(
                cartRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "inviteCode" to inviteCode,
                    "name" to cleanName,
                    "budgetLimit" to safeBudget,
                    "preferredStore" to StoreStrategy.AUTO.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "cartId" to cartRef.id,
                    "ownerId" to uid,
                    "cartName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(cartRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinCartByInviteCode(userId: String, rawInviteCode: String): Result<String> {
        val code = rawInviteCode.trim().uppercase().filter { it.isLetterOrDigit() }
        var docPath = "cart_invites/$code"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(code.length in 6..16) { "El código familiar debe tener entre 6 y 16 caracteres." }

            val inviteSnap = db.collection("cart_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Código de invitación no encontrado."))
            }
            val cartId = inviteSnap.getString("cartId").orEmpty()
            if (cartId.isBlank()) {
                return Result.failure(IllegalStateException("Invitación inválida."))
            }

            docPath = "carts/$cartId"
            db.collection("carts").document(cartId)
                .update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(cartId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveSharedCart(userId: String, cart: ShoppingCartDoc): Result<Unit> {
        val docPath = "carts/${cart.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cart.id.isNotBlank())
            require(uid != cart.ownerId) { "El creador no puede abandonar su carrito; puedes eliminarlo." }
            db.collection("carts").document(cart.id)
                .update(
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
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

    suspend fun deleteCart(userId: String, cart: ShoppingCartDoc): Result<Unit> {
        val docPath = "carts/${cart.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cart.id.isNotBlank())
            require(uid == cart.ownerId) { "Solo el creador del carrito puede eliminarlo." }

            val cartRef = db.collection("carts").document(cart.id)
            val itemsCol = cartRef.collection("items")

            // Bounded chunked deletion keeps reads and WriteBatch sizes within Firestore limits
            while (true) {
                val snap = itemsCol
                    .whereArrayContains("memberUids", uid)
                    .limit(MAX_BATCH_OPS.toLong())
                    .get()
                    .await()
                if (snap.isEmpty) break
                val batch = db.batch()
                snap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
                if (snap.size() < MAX_BATCH_OPS) break
            }

            val finalBatch = db.batch()
            if (cart.inviteCode.isNotBlank()) {
                finalBatch.delete(db.collection("cart_invites").document(cart.inviteCode))
            }
            finalBatch.delete(cartRef)
            finalBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsToItems(cart: ShoppingCartDoc, items: List<CartItemDoc>) {
        if (cart.id.isBlank() || cart.memberUids.isEmpty()) return
        val uid = auth.currentUser?.uid ?: return
        if (uid !in cart.memberUids) return

        val outdated = items.filter { it.memberUids != cart.memberUids }
        if (outdated.isEmpty()) return

        try {
            val itemsCol = db.collection("carts").document(cart.id).collection("items")
            outdated.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    batch.update(
                        itemsCol.document(item.id),
                        mapOf(
                            "memberUids" to cart.memberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "carts/${cart.id}/items")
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
        val docPath = "carts/$cartId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && cleanName.isNotEmpty())
            db.collection("carts").document(cartId)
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
        cart: ShoppingCartDoc,
        product: CatalogProduct,
        existingItems: List<CartItemDoc>
    ): Result<Unit> = addProductsBatch(userId, cart, listOf(product), existingItems).map { }

    suspend fun addProductsBatch(
        userId: String,
        cart: ShoppingCartDoc,
        products: List<CatalogProduct>,
        existingItems: List<CartItemDoc>
    ): Result<Int> {
        if (products.isEmpty()) return Result.success(0)
        val cartPath = "carts/${cart.id}/items"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cart.id.isNotBlank())
            val ownerId = cart.ownerId.ifBlank { uid }
            val members = cart.memberUids.ifEmpty { listOf(ownerId) }
            val cartRef = db.collection("carts").document(cart.id)
            val itemsCol = cartRef.collection("items")

            val incrementTargets = linkedMapOf<String, Long>()
            val newPayloads = linkedMapOf<String, Pair<CatalogProduct, Long>>()

            products.forEach { prod ->
                val existing = existingItems.firstOrNull {
                    it.productId == prod.productId ||
                        (prod.barcode.isNotBlank() && it.barcode == prod.barcode) ||
                        it.name.equals(prod.name, ignoreCase = true)
                }
                if (existing != null) {
                    val base = incrementTargets[existing.id] ?: existing.quantity
                    incrementTargets[existing.id] = (base + 1L).coerceAtMost(99L)
                } else {
                    val key = prod.productId.ifBlank { prod.name.lowercase() }
                    val prev = newPayloads[key]
                    val nextQty = ((prev?.second ?: 0L) + 1L).coerceAtMost(99L)
                    newPayloads[key] = prod to nextQty
                }
            }

            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            incrementTargets.forEach { (itemId, qty) ->
                ops.add { batch ->
                    batch.update(
                        itemsCol.document(itemId),
                        mapOf(
                            "quantity" to qty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            newPayloads.values.forEach { (prod, qty) ->
                val ref = itemsCol.document()
                val payload = buildItemCreatePayload(ownerId, members, cart.id, prod, qty)
                ops.add { batch -> batch.set(ref, payload) }
            }

            if (ops.isEmpty()) return Result.success(0)

            val chunks = ops.chunked(MAX_BATCH_OPS - 1)
            chunks.forEachIndexed { idx, chunk ->
                val batch = db.batch()
                chunk.forEach { applyOp -> applyOp(batch) }
                if (idx == chunks.lastIndex) {
                    batch.update(cartRef, mapOf("updatedAt" to FieldValue.serverTimestamp()))
                }
                batch.commit().await()
            }
            Result.success(products.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, cartPath)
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
        val docPath = "carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            db.collection("carts").document(cartId).collection("items").document(itemId)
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
        val docPath = "carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            db.collection("carts").document(cartId).collection("items").document(itemId)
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
        val round2 = { v: Double -> max(1.0, (v * 100).toInt() / 100.0) }
        val pAlsuper = if (altStore == StoreBrand.ALSUPER) altBase else round2(altBase * 1.07)
        val pWalmart = if (altStore == StoreBrand.WALMART) altBase else round2(altBase * 1.09)
        val pChedraui = if (altStore == StoreBrand.CHEDRAUI) altBase else round2(altBase * 1.05)
        val pSoriana = if (altStore == StoreBrand.SORIANA) altBase else round2(altBase * 1.08)
        val pHeb = if (altStore == StoreBrand.HEB) altBase else round2(altBase * 1.06)
        val pCostco = if (altStore == StoreBrand.COSTCO) altBase else round2(altBase * 1.03)
        val pAurrera = if (altStore == StoreBrand.AURRERA) altBase else round2(altBase * 1.04)

        val docPath = "carts/$cartId/items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("carts").document(cartId).collection("items").document(item.id)
                .update(
                    mapOf(
                        "productId" to "alt_${item.productId}".take(128),
                        "barcode" to "",
                        "name" to item.cheaperAltName.take(100),
                        "brand" to "Marca Ahorro",
                        "promoNote" to "Optimizado por NeoCart en ${altStore.displayName}",
                        "priceAlsuper" to pAlsuper,
                        "priceWalmart" to pWalmart,
                        "priceChedraui" to pChedraui,
                        "priceSoriana" to pSoriana,
                        "priceHeb" to pHeb,
                        "priceCostco" to pCostco,
                        "priceAurrera" to pAurrera,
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
        val docPath = "carts/$cartId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cartId.isNotBlank() && itemId.isNotBlank())
            val cartRef = db.collection("carts").document(cartId)
            val batch = db.batch()
            batch.delete(cartRef.collection("items").document(itemId))
            batch.update(cartRef, mapOf("updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildItemCreatePayload(
        ownerId: String,
        memberUids: List<String>,
        cartId: String,
        product: CatalogProduct,
        quantity: Long
    ): Map<String, Any> {
        return mapOf(
            "ownerId" to ownerId,
            "memberUids" to memberUids,
            "cartId" to cartId,
            "productId" to product.productId.take(128).ifBlank { "prod_${System.currentTimeMillis()}" },
            "barcode" to product.barcode.trim().take(32),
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
            "priceHeb" to product.priceHeb.coerceIn(0.0, 100_000.0),
            "priceCostco" to product.priceCostco.coerceIn(0.0, 100_000.0),
            "priceAurrera" to product.priceAurrera.coerceIn(0.0, 100_000.0),
            "promoNote" to product.promoNote.trim().take(160),
            "cheaperAltName" to product.cheaperAltName.trim().take(100),
            "cheaperAltPrice" to product.cheaperAltPrice.coerceIn(0.0, 100_000.0),
            "cheaperAltStore" to product.cheaperAltStore.trim().take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
