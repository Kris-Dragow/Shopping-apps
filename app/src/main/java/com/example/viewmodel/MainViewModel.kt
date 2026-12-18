package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiShoppingAssistant
import com.example.ai.GeminiTtsPlayer
import com.example.data.CartRepository
import com.example.data.CatalogData
import com.example.data.ComparisonEngine
import com.example.model.AiChatMessage
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
import com.example.model.DealType
import com.example.model.ReceiptScanResult
import com.example.model.ShoppingCartDoc
import com.example.model.SmartDealAlert
import com.example.model.StoreStrategy
import com.example.model.TtsPlaybackState
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: CartRepository,
    private val assistant: GeminiShoppingAssistant,
    private val ttsPlayer: GeminiTtsPlayer,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedCartId = MutableStateFlow<String?>(null)
    private val _cartsLimit = MutableStateFlow(CartRepository.CARTS_PAGE_SIZE)
    private val _itemsLimit = MutableStateFlow(CartRepository.ITEMS_PAGE_SIZE)
    private var starterCartBootstrapped = false

    val cartsLimit: StateFlow<Long> = _cartsLimit.asStateFlow()
    val itemsLimit: StateFlow<Long> = _itemsLimit.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    val ttsState: StateFlow<TtsPlaybackState> = ttsPlayer.playbackState

    val cartsState: StateFlow<UiState<List<ShoppingCartDoc>>> =
        _cartsLimit
            .flatMapLatest { limit ->
                repository.observeCarts(currentUserId, limit)
                    .map<List<ShoppingCartDoc>, UiState<List<ShoppingCartDoc>>> { carts ->
                        if (carts.isEmpty() && !starterCartBootstrapped) {
                            starterCartBootstrapped = true
                            viewModelScope.launch {
                                repository.ensureStarterCartIfEmpty(currentUserId)
                                    .onSuccess { starterId ->
                                        if (!starterId.isNullOrBlank() && _selectedCartId.value == null) {
                                            _selectedCartId.value = starterId
                                        }
                                    }
                                    .onFailure { err ->
                                        _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo inicializar tu carrito.")
                                    }
                            }
                        } else if (carts.isNotEmpty() && (_selectedCartId.value == null || carts.none { it.id == _selectedCartId.value })) {
                            _selectedCartId.value = carts.first().id
                        }
                        UiState.Success(carts)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing carts", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Error al cargar tus carritos."))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val activeCart: StateFlow<ShoppingCartDoc?> = combine(cartsState, _selectedCartId) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = null
    )

    val itemsState: StateFlow<UiState<List<CartItemDoc>>> =
        combine(activeCart, _itemsLimit) { cart, limit -> cart to limit }
            .flatMapLatest { (cart, limit) ->
                if (cart == null || cart.id.isBlank()) {
                    flowOf<UiState<List<CartItemDoc>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeCartItems(currentUserId, cart.id, limit)
                        .map<List<CartItemDoc>, UiState<List<CartItemDoc>>> { items ->
                            if (items.any { it.memberUids != cart.memberUids }) {
                                viewModelScope.launch {
                                    repository.syncMemberUidsToItems(cart, items)
                                }
                            }
                            UiState.Success(items)
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing items for cart ${cart.id}", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Error al cargar artículos."))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val hasMoreCarts: StateFlow<Boolean> = combine(cartsState, _cartsLimit) { state, limit ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.size >= limit
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = false
    )

    val hasMoreItems: StateFlow<Boolean> = combine(itemsState, _itemsLimit) { state, limit ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.size >= limit
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = false
    )

    val comparisonSummary: StateFlow<CartComparisonSummary> = itemsState
        .map { state ->
            val items = (state as? UiState.Success)?.data.orEmpty()
            ComparisonEngine.compareCart(items)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ComparisonEngine.compareCart(emptyList())
        )

    val smartAlerts: StateFlow<List<SmartDealAlert>> = itemsState
        .map { state ->
            val items = (state as? UiState.Success)?.data.orEmpty()
            ComparisonEngine.buildSmartAlerts(items)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ComparisonEngine.buildSmartAlerts(emptyList())
        )

    private val _chatMessages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome_neobot",
                isUser = false,
                text = "¡Hola! Soy NeoBot, tu copiloto IA de ahorro en 7 supermercados (Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera). Puedo buscar productos económicos, ordenar tu lista por pasillos o detectar bugs de precio. ¿Qué buscamos hoy?"
            )
        )
    )
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _isScanningReceipt = MutableStateFlow(false)
    val isScanningReceipt: StateFlow<Boolean> = _isScanningReceipt.asStateFlow()

    private val _lastReceiptScan = MutableStateFlow<ReceiptScanResult?>(null)
    val lastReceiptScan: StateFlow<ReceiptScanResult?> = _lastReceiptScan.asStateFlow()

    private val _priceAlertsEnabled = MutableStateFlow(false)
    val priceAlertsEnabled: StateFlow<Boolean> = _priceAlertsEnabled.asStateFlow()

    fun getCurrentUserId(): String = currentUserId

    fun selectCart(cartId: String) {
        _itemsLimit.value = CartRepository.ITEMS_PAGE_SIZE
        _selectedCartId.value = cartId
    }

    fun loadMoreCarts() {
        _cartsLimit.value = (_cartsLimit.value + CartRepository.CARTS_PAGE_SIZE).coerceAtMost(200L)
    }

    fun loadMoreItems() {
        _itemsLimit.value = (_itemsLimit.value + CartRepository.ITEMS_PAGE_SIZE).coerceAtMost(300L)
    }

    fun createCart(name: String, budgetLimit: Double) {
        viewModelScope.launch {
            val result = repository.createCart(currentUserId, name, budgetLimit)
            result.onSuccess { newId ->
                _itemsLimit.value = CartRepository.ITEMS_PAGE_SIZE
                _selectedCartId.value = newId
                _feedbackMessages.tryEmit("Carrito '$name' creado y listo para compartir.")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo crear el carrito.")
            }
        }
    }

    fun joinCartByInviteCode(code: String) {
        viewModelScope.launch {
            repository.joinCartByInviteCode(currentUserId, code)
                .onSuccess { joinedCartId ->
                    _itemsLimit.value = CartRepository.ITEMS_PAGE_SIZE
                    _selectedCartId.value = joinedCartId
                    _feedbackMessages.tryEmit("Te uniste al carrito familiar.")
                }
                .onFailure { err ->
                    _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo unir con ese código.")
                }
        }
    }

    fun leaveOrDeleteActiveCart() {
        val cart = activeCart.value ?: return
        viewModelScope.launch {
            if (cart.ownerId == currentUserId) {
                repository.deleteCart(currentUserId, cart)
                    .onSuccess {
                        _selectedCartId.value = null
                        _feedbackMessages.tryEmit("Carrito '${cart.name}' eliminado.")
                    }
                    .onFailure { err ->
                        _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo eliminar el carrito.")
                    }
            } else {
                repository.leaveSharedCart(currentUserId, cart)
                    .onSuccess {
                        _selectedCartId.value = null
                        _feedbackMessages.tryEmit("Saliste del carrito '${cart.name}'.")
                    }
                    .onFailure { err ->
                        _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo salir del carrito.")
                    }
            }
        }
    }

    fun updateCartBudgetAndName(name: String, budgetLimit: Double, preferredStore: StoreStrategy) {
        val cart = activeCart.value ?: return
        viewModelScope.launch {
            repository.updateCartSettings(currentUserId, cart.id, name, budgetLimit, preferredStore)
                .onSuccess { _feedbackMessages.tryEmit("Configuración actualizada.") }
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "Error al actualizar carrito.") }
        }
    }

    fun addCatalogProduct(product: CatalogProduct) {
        val cart = activeCart.value ?: run {
            _feedbackMessages.tryEmit("Creando carrito primero, intenta en un segundo.")
            return
        }
        val currentItems = (itemsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.addProductToCart(currentUserId, cart, product, currentItems)
                .onSuccess { _feedbackMessages.tryEmit("Agregado: ${product.name}") }
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo agregar.") }
        }
    }

    fun addScannedBarcode(rawBarcode: String): CatalogProduct {
        val matched = CatalogData.findByBarcode(rawBarcode)
            ?: CatalogData.buildScannedFallbackProduct(rawBarcode)
        addCatalogProduct(matched)
        return matched
    }

    fun analyzeReceiptBitmap(bitmap: Bitmap) {
        if (_isScanningReceipt.value) return
        _isScanningReceipt.value = true
        _lastReceiptScan.value = null
        viewModelScope.launch {
            try {
                val result = assistant.analyzeReceiptImage(bitmap)
                _lastReceiptScan.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receipt scan failed", e)
                _feedbackMessages.tryEmit("No se pudo analizar el ticket: ${e.localizedMessage ?: "intenta otra foto."}")
            } finally {
                _isScanningReceipt.value = false
            }
        }
    }

    fun clearReceiptScan() {
        _lastReceiptScan.value = null
    }

    fun addAllScannedProducts(products: List<CatalogProduct>) {
        val cart = activeCart.value ?: return
        val currentItems = (itemsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.addProductsBatch(currentUserId, cart, products, currentItems)
                .onSuccess { added ->
                    _lastReceiptScan.value = null
                    _feedbackMessages.tryEmit("$added productos del ticket agregados en lote al carrito.")
                }
                .onFailure { err ->
                    _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudieron agregar los productos.")
                }
        }
    }

    fun setPriceAlertsEnabled(enabled: Boolean) {
        _priceAlertsEnabled.value = enabled
    }

    fun buildAisleExportText(): String {
        val cartName = activeCart.value?.name ?: "Despensa NeoCart"
        val items = (itemsState.value as? UiState.Success)?.data.orEmpty()
        return ComparisonEngine.formatAisleExportText(cartName, items, comparisonSummary.value)
    }

    fun updateItemQuantity(item: CartItemDoc, delta: Long) {
        val cart = activeCart.value ?: return
        viewModelScope.launch {
            repository.updateItemQuantity(currentUserId, cart.id, item.id, item.quantity + delta)
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "Error al actualizar cantidad.") }
        }
    }

    fun toggleItemChecked(item: CartItemDoc) {
        val cart = activeCart.value ?: return
        viewModelScope.launch {
            repository.toggleItemChecked(currentUserId, cart.id, item.id, !item.checked)
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "Error al marcar artículo.") }
        }
    }

    fun swapToCheaperAlternative(itemId: String) {
        val cart = activeCart.value ?: return
        val items = (itemsState.value as? UiState.Success)?.data.orEmpty()
        val target = items.firstOrNull { it.id == itemId } ?: return
        viewModelScope.launch {
            repository.swapToCheaperAlternative(currentUserId, cart.id, target)
                .onSuccess { _feedbackMessages.tryEmit("¡Cambiado a ${target.cheaperAltName}!") }
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo cambiar producto.") }
        }
    }

    fun deleteItem(itemId: String) {
        val cart = activeCart.value ?: return
        viewModelScope.launch {
            repository.deleteCartItem(currentUserId, cart.id, itemId)
                .onSuccess { _feedbackMessages.tryEmit("Producto eliminado del carrito.") }
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo eliminar.") }
        }
    }

    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _isAiThinking.value) return

        val userMsg = AiChatMessage(
            id = "user_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        _chatMessages.value = _chatMessages.value + userMsg
        _isAiThinking.value = true

        val currentItems = (itemsState.value as? UiState.Success)?.data.orEmpty()
        val summary = comparisonSummary.value
        val budget = activeCart.value?.budgetLimit ?: 1500.0

        viewModelScope.launch {
            try {
                val result = assistant.askAssistant(clean, currentItems, summary, budget)
                val botMsg = AiChatMessage(
                    id = "bot_${System.currentTimeMillis()}",
                    isUser = false,
                    text = result.assistantReply,
                    suggestedProducts = result.suggestedProducts
                )
                _chatMessages.value = _chatMessages.value + botMsg
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant timed out", e)
                _chatMessages.value = _chatMessages.value + AiChatMessage(
                    id = "err_${System.currentTimeMillis()}",
                    isUser = false,
                    text = "La solicitud tardó demasiado. Intenta de nuevo con una consulta más corta.",
                    isError = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant error", e)
                _chatMessages.value = _chatMessages.value + AiChatMessage(
                    id = "err_${System.currentTimeMillis()}",
                    isUser = false,
                    text = "Error de conexión con Gemini AI: ${e.localizedMessage ?: "intenta de nuevo."}",
                    isError = true
                )
            } finally {
                _isAiThinking.value = false
            }
        }
    }

    fun speakText(targetId: String, text: String) {
        ttsPlayer.speakOrStop(targetId, text, viewModelScope)
    }

    fun speakCartVerdict() {
        val summary = comparisonSummary.value
        val items = (itemsState.value as? UiState.Success)?.data.orEmpty()
        if (items.isEmpty() || summary.bestStore == null) {
            speakText("cart_verdict", "Tu carrito está vacío por ahora. Agrega productos para comparar precios entre Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera.")
            return
        }
        val alerts = smartAlerts.value
        val bugAlert = alerts.firstOrNull { it.type == DealType.PRICE_BUG }
        val altAlert = alerts.firstOrNull { it.type == DealType.CHEAPER_ALT }

        val script = buildString {
            append("Resumen NeoCart para tu carrito de ${items.size} productos en 7 supermercados. ")
            append("La mejor opción de compra es ${summary.bestStore.displayName} con un total de ${ComparisonEngine.formatMxn(summary.bestTotal)}. ")
            if (summary.maxSavings > 1.0 && summary.worstStore != null) {
                append("Con esto ahorras ${ComparisonEngine.formatMxn(summary.maxSavings)} frente a ${summary.worstStore.displayName}. ")
            }
            if (summary.splitCartSavings > summary.maxSavings + 5.0) {
                append("Si divides tu compra por tienda, el total baja a ${ComparisonEngine.formatMxn(summary.splitCartTotal)}. ")
            }
            if (bugAlert != null) {
                append("Atención: detectamos un bug de precio en ${bugAlert.store.displayName} para ${bugAlert.title}. ")
            }
            if (altAlert != null) {
                append("Además, puedes ahorrar ${ComparisonEngine.formatMxn(altAlert.savingsAmount)} extra cambiando a ${altAlert.replacementName ?: "una marca similar"}.")
            }
        }
        speakText("cart_verdict", script)
    }

    fun stopTts() {
        ttsPlayer.stop()
    }

    override fun onCleared() {
        super.onCleared()
        ttsPlayer.release()
    }
}
