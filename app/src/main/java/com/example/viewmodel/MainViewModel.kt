package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiShoppingAssistant
import com.example.ai.GeminiTtsPlayer
import com.example.data.CartRepository
import com.example.data.ComparisonEngine
import com.example.model.AiChatMessage
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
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

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    val ttsState: StateFlow<TtsPlaybackState> = ttsPlayer.playbackState

    val cartsState: StateFlow<UiState<List<ShoppingCartDoc>>> =
        repository.observeCarts(currentUserId)
            .map<List<ShoppingCartDoc>, UiState<List<ShoppingCartDoc>>> { carts ->
                if (carts.isNotEmpty() && (_selectedCartId.value == null || carts.none { it.id == _selectedCartId.value })) {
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
        activeCart
            .flatMapLatest { cart ->
                if (cart == null || cart.id.isBlank()) {
                    flowOf<UiState<List<CartItemDoc>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeCartItems(currentUserId, cart.id)
                        .map<List<CartItemDoc>, UiState<List<CartItemDoc>>> { UiState.Success(it) }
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
                text = "¡Hola! Soy NeoBot, tu copiloto IA de ahorro. Puedo comparar Alsuper, Walmart, Chedraui y Soriana, buscar productos económicos para tu carrito, ordenar tu lista por pasillos o detectar bugs de precio. ¿Qué buscamos hoy?"
            )
        )
    )
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    init {
        viewModelScope.launch {
            val res = repository.ensureStarterCartIfEmpty(currentUserId)
            res.onSuccess { starterId ->
                if (!starterId.isNullOrBlank() && _selectedCartId.value == null) {
                    _selectedCartId.value = starterId
                }
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo inicializar tu carrito.")
            }
        }
    }

    fun selectCart(cartId: String) {
        _selectedCartId.value = cartId
    }

    fun createCart(name: String, budgetLimit: Double) {
        viewModelScope.launch {
            val result = repository.createCart(currentUserId, name, budgetLimit)
            result.onSuccess { newId ->
                _selectedCartId.value = newId
                _feedbackMessages.tryEmit("Carrito '$name' creado.")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo crear el carrito.")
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
            repository.addProductToCart(currentUserId, cart.id, product, currentItems)
                .onSuccess { _feedbackMessages.tryEmit("Agregado: ${product.name}") }
                .onFailure { err -> _feedbackMessages.tryEmit(err.localizedMessage ?: "No se pudo agregar.") }
        }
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
            speakText("cart_verdict", "Tu carrito está vacío por ahora. Agrega productos para comparar precios entre Alsuper, Walmart, Chedraui y Soriana.")
            return
        }
        val alerts = smartAlerts.value
        val bugAlert = alerts.firstOrNull { it.type == com.example.model.DealType.PRICE_BUG }
        val altAlert = alerts.firstOrNull { it.type == com.example.model.DealType.CHEAPER_ALT }

        val script = buildString {
            append("Resumen NeoCart para tu carrito de ${items.size} productos. ")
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
