package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CatalogData
import com.example.data.ComparisonEngine
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
import com.example.model.ReceiptScanResult
import com.example.model.ShoppingCartDoc
import com.example.model.StoreStrategy
import com.example.model.TtsPlaybackState
import com.example.model.UiState
import com.example.ui.components.NeonHudCard
import com.example.ui.components.PriceHistorySheetContent
import com.example.ui.components.ScannerSheetContent
import com.example.ui.components.StoreBadge
import com.example.ui.components.TtsVoicePillButton
import com.example.ui.theme.LocalNeoColors

enum class CartSortOption(val label: String) {
    CATEGORY("Por pasillo"),
    SAVINGS("Mayor ahorro"),
    UNCHECKED("Pendientes")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartTabScreen(
    cartsState: UiState<List<ShoppingCartDoc>>,
    activeCart: ShoppingCartDoc?,
    currentUserId: String,
    itemsState: UiState<List<CartItemDoc>>,
    summary: CartComparisonSummary,
    ttsState: TtsPlaybackState,
    hasMoreCarts: Boolean,
    hasMoreItems: Boolean,
    isScanningReceipt: Boolean,
    lastReceiptScan: ReceiptScanResult?,
    onSelectCart: (String) -> Unit,
    onCreateCart: (String, Double) -> Unit,
    onJoinCartByCode: (String) -> Unit,
    onUpdateCartSettings: (String, Double, StoreStrategy) -> Unit,
    onLeaveOrDeleteCart: () -> Unit,
    onLoadMoreCarts: () -> Unit,
    onLoadMoreItems: () -> Unit,
    onAddProduct: (CatalogProduct) -> Unit,
    onBarcodeScannedAdd: (String) -> CatalogProduct,
    onAnalyzeReceiptBitmap: (Bitmap) -> Unit,
    onAddAllReceiptProducts: (List<CatalogProduct>) -> Unit,
    onClearReceiptResult: () -> Unit,
    onBuildAisleExportText: () -> String,
    onUpdateQuantity: (CartItemDoc, Long) -> Unit,
    onToggleChecked: (CartItemDoc) -> Unit,
    onSwapAlternative: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSpeakSummary: () -> Unit,
    onGoToAiTab: () -> Unit
) {
    val context = LocalContext.current
    val neo = LocalNeoColors.current
    var sortOption by remember { mutableStateOf(CartSortOption.CATEGORY) }
    var showCatalogSheet by remember { mutableStateOf(false) }
    var showScannerSheet by remember { mutableStateOf(false) }
    var showFamilyDialog by remember { mutableStateOf(false) }
    var showNewCartDialog by remember { mutableStateOf(false) }
    var showEditCartDialog by remember { mutableStateOf(false) }
    var historyItem by remember { mutableStateOf<CartItemDoc?>(null) }

    val carts = (cartsState as? UiState.Success)?.data.orEmpty()
    val rawItems = (itemsState as? UiState.Success)?.data.orEmpty()

    val sortedItems = remember(rawItems, sortOption) {
        when (sortOption) {
            CartSortOption.CATEGORY -> rawItems.sortedWith(compareBy<CartItemDoc> { it.checked }.thenBy { it.category }.thenBy { it.name })
            CartSortOption.SAVINGS -> rawItems.sortedByDescending { (it.maxUnitPrice() - it.minUnitPrice()) * it.quantity }
            CartSortOption.UNCHECKED -> rawItems.sortedWith(compareBy<CartItemDoc> { it.checked }.thenBy { it.name })
        }
    }

    val budgetLimit = activeCart?.budgetLimit ?: 1500.0
    val bestTotal = summary.bestTotal
    val budgetRatio = if (budgetLimit > 0.0) (bestTotal / budgetLimit).toFloat().coerceIn(0f, 1.25f) else 0f
    val animatedBudgetProgress by animateFloatAsState(
        targetValue = budgetRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "budget_progress"
    )
    val isOverBudget = budgetLimit > 0.0 && bestTotal > budgetLimit
    val budgetColor = if (isOverBudget) neo.neonRed else neo.neonGreen

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cart Selector + Family Join Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    carts.forEach { cart ->
                        val selected = cart.id == activeCart?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCart(cart.id) },
                            label = {
                                val suffix = if (cart.memberUids.size > 1) " (${cart.memberUids.size})" else ""
                                Text(
                                    text = "${cart.name}$suffix",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = neo.neonBlue.copy(alpha = 0.2f),
                                selectedLabelColor = if (neo.isDark) Color.White else neo.neonBlue,
                                selectedLeadingIconColor = neo.neonBlue
                            ),
                            modifier = Modifier.testTag("cart_chip_${cart.id}")
                        )
                    }

                    OutlinedButton(
                        onClick = { showNewCartDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, neo.neonGreen.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("create_cart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Crear carrito",
                            tint = neo.neonGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Nuevo",
                            style = MaterialTheme.typography.labelLarge,
                            color = neo.neonGreen
                        )
                    }

                    OutlinedButton(
                        onClick = { showFamilyDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, neo.neonBlue.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("family_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = "Compartir carrito en familia",
                            tint = neo.neonBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Familia",
                            style = MaterialTheme.typography.labelLarge,
                            color = neo.neonBlue
                        )
                    }

                    if (hasMoreCarts) {
                        OutlinedButton(
                            onClick = onLoadMoreCarts,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, neo.hudBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("load_more_carts_button")
                        ) {
                            Text(
                                text = "Más carritos",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2. Futuristic Telemetry & Budget Card
            item {
                NeonHudCard(
                    glowColor = if (isOverBudget) neo.neonRed else neo.neonBlue,
                    isHighlighted = true
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCart?.name ?: "MI CARRITO",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val checkedCount = rawItems.count { it.checked }
                                val memberLabel = activeCart?.let {
                                    if (it.memberUids.size > 1) " • ${it.memberUids.size} familiares" else ""
                                }.orEmpty()
                                Text(
                                    text = "${rawItems.size} productos • $checkedCount marcados$memberLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = neo.hudMutedText
                                )
                            }

                            IconButton(
                                onClick = {
                                    val exportText = onBuildAisleExportText()
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Lista NeoCart por pasillos")
                                        putExtra(Intent.EXTRA_TEXT, exportText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Exportar lista por pasillos"))
                                },
                                modifier = Modifier.testTag("export_aisle_list_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Exportar lista ordenada por pasillos",
                                    tint = neo.neonGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { showEditCartDialog = true },
                                modifier = Modifier.testTag("edit_cart_budget_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar presupuesto y nombre",
                                    tint = neo.neonBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (summary.bestStore != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "MEJOR TOTAL (${summary.bestStore.displayName.uppercase()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = neo.neonGreen
                                    )
                                    Text(
                                        text = ComparisonEngine.formatMxn(summary.bestTotal),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = neo.neonGreen.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, neo.neonGreen.copy(alpha = 0.6f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "AHORRAS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = neo.neonGreen
                                        )
                                        Text(
                                            text = "${ComparisonEngine.formatMxn(summary.maxSavings)} (${summary.savingsPercent}%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = neo.neonGreen
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isOverBudget) "Presupuesto excedido" else "Presupuesto meta",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = budgetColor
                                )
                                Text(
                                    text = "${ComparisonEngine.formatMxn(bestTotal)} / ${ComparisonEngine.formatMxn(budgetLimit)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedBudgetProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = budgetColor,
                                trackColor = neo.hudBorder.copy(alpha = 0.4f)
                            )
                        }

                        // Action row: Add product + Scan barcode/ticket + Gemini TTS narration
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { showCatalogSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = neo.neonBlue,
                                    contentColor = if (neo.isDark) Color(0xFF070B14) else Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_catalog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Agregar",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { showScannerSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, neo.neonBlue.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_scanner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = "Escanear código o ticket",
                                    tint = neo.neonBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Escanear",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = neo.neonBlue
                                )
                            }

                            TtsVoicePillButton(
                                targetId = "cart_verdict",
                                ttsState = ttsState,
                                idleLabel = "Voz",
                                onClick = onSpeakSummary,
                                testTag = "cart_tts_button"
                            )
                        }
                    }
                }
            }

            // 3. Sort Chips
            if (rawItems.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ordenar:",
                            style = MaterialTheme.typography.labelLarge,
                            color = neo.hudMutedText
                        )
                        CartSortOption.entries.forEach { opt ->
                            FilterChip(
                                selected = sortOption == opt,
                                onClick = { sortOption = opt },
                                label = { Text(opt.label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("sort_chip_${opt.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 4. Error / Empty / Items list
            when (itemsState) {
                is UiState.Loading -> {
                    item {
                        NeonHudCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Sincronizando carrito en la nube...",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        NeonHudCard(glowColor = neo.neonRed, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = itemsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = neo.neonRed,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (sortedItems.isEmpty()) {
                        item {
                            NeonHudCard(
                                glowColor = neo.neonBlue,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_empty_cart_1797573715055),
                                        contentDescription = "Carrito vacío",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(160.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                    )
                                    Text(
                                        text = "Tu carrito está listo para escanear",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Explora el catálogo de 7 tiendas, escanea un código/ticket o pídele a Gemini IA.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = neo.hudMutedText
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { showCatalogSheet = true },
                                            modifier = Modifier.testTag("empty_add_product_button")
                                        ) {
                                            Text("Catálogo")
                                        }
                                        OutlinedButton(
                                            onClick = { showScannerSheet = true },
                                            modifier = Modifier.testTag("empty_scan_button")
                                        ) {
                                            Text("Escanear")
                                        }
                                        OutlinedButton(
                                            onClick = onGoToAiTab,
                                            modifier = Modifier.testTag("empty_ask_ai_button")
                                        ) {
                                            Text("IA")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(sortedItems, key = { it.id }) { item ->
                            CartItemCard(
                                item = item,
                                onToggleChecked = { onToggleChecked(item) },
                                onIncrement = { onUpdateQuantity(item, 1L) },
                                onDecrement = { onUpdateQuantity(item, -1L) },
                                onSwapAlternative = { onSwapAlternative(item.id) },
                                onOpenHistory = { historyItem = item },
                                onDelete = { onDeleteItem(item.id) }
                            )
                        }
                        if (hasMoreItems) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadMoreItems,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, neo.neonBlue.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("load_more_items_button")
                                ) {
                                    Text(
                                        text = "Cargar más artículos",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = neo.neonBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCatalogSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCatalogSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CatalogPickerSheetContent(
                onAddProduct = onAddProduct,
                onAskAiInstead = {
                    showCatalogSheet = false
                    onGoToAiTab()
                }
            )
        }
    }

    if (showScannerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showScannerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ScannerSheetContent(
                isScanningReceipt = isScanningReceipt,
                lastReceiptScan = lastReceiptScan,
                onBarcodeScannedAdd = onBarcodeScannedAdd,
                onAnalyzeReceiptBitmap = onAnalyzeReceiptBitmap,
                onAddProduct = onAddProduct,
                onAddAllReceiptProducts = onAddAllReceiptProducts,
                onClearReceiptResult = onClearReceiptResult
            )
        }
    }

    historyItem?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { historyItem = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            PriceHistorySheetContent(item = target)
        }
    }

    if (showFamilyDialog) {
        FamilyShareDialog(
            activeCart = activeCart,
            onDismiss = { showFamilyDialog = false },
            onJoinByCode = { code ->
                onJoinCartByCode(code)
                showFamilyDialog = false
            }
        )
    }

    if (showNewCartDialog) {
        CartSettingsDialog(
            title = "Nuevo carrito de compras",
            initialName = "Carrito Exprés",
            initialBudget = "1000",
            initialStrategy = StoreStrategy.AUTO,
            showStrategy = false,
            onDismiss = { showNewCartDialog = false },
            onConfirm = { name, budget, _ ->
                onCreateCart(name, budget)
                showNewCartDialog = false
            }
        )
    }

    if (showEditCartDialog && activeCart != null) {
        val isOwner = activeCart.ownerId == currentUserId
        CartSettingsDialog(
            title = "Ajustes del carrito",
            initialName = activeCart.name,
            initialBudget = activeCart.budgetLimit.toInt().toString(),
            initialStrategy = StoreStrategy.fromKey(activeCart.preferredStore),
            showStrategy = true,
            destructiveLabel = if (isOwner) "Eliminar carrito" else "Salir del carrito",
            isOwnerAction = isOwner,
            onDestructiveAction = {
                showEditCartDialog = false
                onLeaveOrDeleteCart()
            },
            onDismiss = { showEditCartDialog = false },
            onConfirm = { name, budget, strategy ->
                onUpdateCartSettings(name, budget, strategy)
                showEditCartDialog = false
            }
        )
    }
}

@Composable
private fun CartItemCard(
    item: CartItemDoc,
    onToggleChecked: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onSwapAlternative: () -> Unit,
    onOpenHistory: () -> Unit,
    onDelete: () -> Unit
) {
    val neo = LocalNeoColors.current
    val bestStore = item.cheapestStore()
    val minPrice = item.priceFor(bestStore)
    val maxPrice = item.maxUnitPrice()
    val lineSavings = ((maxPrice - minPrice) * item.quantity).coerceAtLeast(0.0)
    val hasBug = item.promoNote.contains("BUG", ignoreCase = true)
    val hasCheaperAlt = item.cheaperAltName.isNotBlank() && item.cheaperAltPrice > 0.0 && item.cheaperAltPrice < minPrice

    NeonHudCard(
        glowColor = when {
            item.checked -> neo.hudBorder
            hasBug -> neo.neonRed
            else -> bestStore.accentColor
        },
        pulseGlow = hasBug && !item.checked,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cart_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleChecked,
                    modifier = Modifier.testTag("check_item_${item.id}")
                ) {
                    Icon(
                        imageVector = if (item.checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = if (item.checked) "Desmarcar producto" else "Marcar como en carrito",
                        tint = if (item.checked) neo.neonGreen else neo.hudMutedText,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.checked) neo.hudMutedText else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.category} • ${item.unit}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                }

                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("history_item_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = "Ver gráfica de precios de ${item.name}",
                        tint = neo.neonBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_item_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Eliminar ${item.name}",
                        tint = neo.neonRed.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoreBadge(store = bestStore, isWinner = true)
                        Text(
                            text = "${ComparisonEngine.formatMxn(minPrice)} c/u",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = neo.neonGreen
                        )
                    }
                    Text(
                        text = "Subtotal: ${ComparisonEngine.formatMxn(minPrice * item.quantity)} • Ahorras ${ComparisonEngine.formatMxn(lineSavings)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(neo.hudCard)
                ) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier.testTag("dec_qty_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Disminuir cantidad",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${item.quantity}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = onIncrement,
                        modifier = Modifier.testTag("inc_qty_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Aumentar cantidad",
                            tint = neo.neonBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = item.promoNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (hasBug) neo.neonRed else neo.neonBlue).copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, (if (hasBug) neo.neonRed else neo.neonBlue).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = if (hasBug) neo.neonRed else neo.neonBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.promoNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AnimatedVisibility(visible = hasCheaperAlt) {
                val extraSave = ((minPrice - item.cheaperAltPrice) * item.quantity).coerceAtLeast(0.0)
                Surface(
                    onClick = onSwapAlternative,
                    shape = RoundedCornerShape(10.dp),
                    color = neo.neonGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, neo.neonGreen.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("swap_alt_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = neo.neonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Similar más barato: ${item.cheaperAltName} (${ComparisonEngine.formatMxn(item.cheaperAltPrice)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "-${ComparisonEngine.formatMxn(extraSave)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = neo.neonGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogPickerSheetContent(
    onAddProduct: (CatalogProduct) -> Unit,
    onAskAiInstead: () -> Unit
) {
    val neo = LocalNeoColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }

    val filtered = remember(query, selectedCategory) {
        CatalogData.products.filter { prod ->
            val matchesCat = selectedCategory == "Todos" || prod.category == selectedCategory
            val matchesQuery = query.isBlank() ||
                prod.name.contains(query, ignoreCase = true) ||
                prod.brand.contains(query, ignoreCase = true) ||
                prod.category.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Catálogo 7 Tiendas",
                style = MaterialTheme.typography.headlineSmall
            )
            TextButton(
                onClick = onAskAiInstead,
                modifier = Modifier.testTag("catalog_ask_ai_button")
            ) {
                Text("¿No está? Buscar con IA", color = neo.neonBlue)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Buscar leche, huevo, aceite...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("catalog_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CatalogData.categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.height(380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.productId }) { prod ->
                val minPair = prod.minPricePair()

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = neo.hudCard,
                    border = BorderStroke(
                        1.dp,
                        if (prod.isPriceBug) neo.neonRed.copy(alpha = 0.7f) else neo.hudBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StoreBadge(store = minPair.first)
                                Text(
                                    text = "Desde ${ComparisonEngine.formatMxn(minPair.second)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = neo.neonGreen
                                )
                                if (prod.isPriceBug) {
                                    Text(
                                        text = "BUG",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = neo.neonRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { onAddProduct(prod) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("add_catalog_${prod.productId}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Agregar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyShareDialog(
    activeCart: ShoppingCartDoc?,
    onDismiss: () -> Unit,
    onJoinByCode: (String) -> Unit
) {
    val neo = LocalNeoColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var inviteInput by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Carrito Familiar en Tiempo Real", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (activeCart != null && activeCart.inviteCode.isNotBlank()) {
                    Text(
                        text = "Comparte este código para editar '${activeCart.name}' en vivo con tu familia:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = neo.hudCard,
                        border = BorderStroke(1.dp, neo.neonBlue.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = activeCart.inviteCode,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = neo.neonBlue,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeCart.memberUids.size} miembro(s) conectado(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = neo.neonGreen
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(activeCart.inviteCode))
                                        copied = true
                                    },
                                    modifier = Modifier.testTag("copy_invite_code_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar código", tint = neo.neonBlue)
                                }
                                IconButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Únete a mi carrito '${activeCart.name}' en NeoCart con el código: ${activeCart.inviteCode}"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Invitar familia"))
                                    },
                                    modifier = Modifier.testTag("share_invite_code_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Compartir código", tint = neo.neonGreen)
                                }
                            }
                        }
                    }
                    if (copied) {
                        Text(
                            text = "Código copiado al portapapeles.",
                            style = MaterialTheme.typography.labelSmall,
                            color = neo.neonGreen
                        )
                    }
                }

                Text(
                    text = "¿Te invitaron a otro carrito?",
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedTextField(
                    value = inviteInput,
                    onValueChange = { ch ->
                        inviteInput = ch.uppercase().filter { it.isLetterOrDigit() }.take(16)
                    },
                    label = { Text("Código familiar") },
                    placeholder = { Text("Ej. FAM92K8P") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_invite_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoinByCode(inviteInput) },
                enabled = inviteInput.length >= 6,
                modifier = Modifier.testTag("join_invite_confirm_button")
            ) {
                Text("Unirse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun CartSettingsDialog(
    title: String,
    initialName: String,
    initialBudget: String,
    initialStrategy: StoreStrategy,
    showStrategy: Boolean,
    destructiveLabel: String? = null,
    isOwnerAction: Boolean = false,
    onDestructiveAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, StoreStrategy) -> Unit
) {
    val neo = LocalNeoColors.current
    var name by remember { mutableStateOf(initialName) }
    var budgetText by remember { mutableStateOf(initialBudget) }
    var strategy by remember { mutableStateOf(initialStrategy) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nombre del carrito") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { input ->
                        budgetText = input.filter { it.isDigit() || it == '.' }.take(8)
                    },
                    label = { Text("Presupuesto meta (MXN)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showStrategy) {
                    Text("Tienda objetivo", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StoreStrategy.entries.forEach { st ->
                            FilterChip(
                                selected = strategy == st,
                                onClick = { strategy = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
                if (destructiveLabel != null && onDestructiveAction != null) {
                    OutlinedButton(
                        onClick = onDestructiveAction,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, neo.neonRed.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("leave_or_delete_cart_button")
                    ) {
                        Icon(
                            imageVector = if (isOwnerAction) Icons.Filled.DeleteOutline else Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            tint = neo.neonRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = destructiveLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = neo.neonRed
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { "Mi Carrito" }
                    val parsedBudget = budgetText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1500.0
                    onConfirm(cleanName, parsedBudget, strategy)
                },
                modifier = Modifier.testTag("confirm_cart_dialog_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
