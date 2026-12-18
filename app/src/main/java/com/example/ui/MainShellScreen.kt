package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.model.DealType
import com.example.model.TtsPlaybackState
import com.example.model.UiState
import com.example.ui.components.CyberGridBackground
import com.example.ui.screens.AiAssistantTabScreen
import com.example.ui.screens.CartTabScreen
import com.example.ui.screens.CompareTabScreen
import com.example.ui.screens.DealsTabScreen
import com.example.ui.theme.LocalNeoColors
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class NeoTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CART("Carrito", Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_tab_cart"),
    COMPARE("Comparar", Icons.AutoMirrored.Filled.CompareArrows, Icons.AutoMirrored.Filled.CompareArrows, "nav_tab_compare"),
    DEALS("Ofertas", Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_tab_deals"),
    AI("Asistente IA", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tab_ai")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShellScreen(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val neo = LocalNeoColors.current

    var currentTab by rememberSaveable { mutableStateOf(NeoTab.CART) }
    var showAccountMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val cartsState by viewModel.cartsState.collectAsStateWithLifecycle()
    val activeCart by viewModel.activeCart.collectAsStateWithLifecycle()
    val itemsState by viewModel.itemsState.collectAsStateWithLifecycle()
    val summary by viewModel.comparisonSummary.collectAsStateWithLifecycle()
    val smartAlerts by viewModel.smartAlerts.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val isScanningReceipt by viewModel.isScanningReceipt.collectAsStateWithLifecycle()
    val lastReceiptScan by viewModel.lastReceiptScan.collectAsStateWithLifecycle()
    val priceAlertsEnabled by viewModel.priceAlertsEnabled.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val hasMoreCarts by viewModel.hasMoreCarts.collectAsStateWithLifecycle()
    val hasMoreItems by viewModel.hasMoreItems.collectAsStateWithLifecycle()

    val cartItems = (itemsState as? UiState.Success)?.data.orEmpty()
    val bugCount = smartAlerts.count { it.type == DealType.PRICE_BUG }

    LaunchedEffect(Unit) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(ttsState) {
        val err = ttsState as? TtsPlaybackState.Error
        if (err != null) {
            snackbarHostState.showSnackbar(err.message)
        }
    }

    BackHandler(enabled = currentTab != NeoTab.CART) {
        currentTab = NeoTab.CART
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        CyberGridBackground(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = neo.hudPanel,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        NeoTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        cartCount = cartItems.size,
                                        bugCount = bugCount
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        )
                    },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = neo.hudPanel.copy(alpha = 0.92f)
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "NEOCART",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = neo.neonBlue
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = neo.neonGreen.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, neo.neonGreen.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "7 TIENDAS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = neo.neonGreen,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier.testTag("theme_mode_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                        contentDescription = if (isDarkTheme) "Activar modo claro" else "Activar modo oscuro",
                                        tint = if (isDarkTheme) neo.neonBlue else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Box {
                                    val userInitial = Firebase.auth.currentUser?.displayName?.firstOrNull()?.uppercase() ?: "U"
                                    Surface(
                                        onClick = { showAccountMenu = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = neo.hudCard,
                                        border = BorderStroke(1.dp, neo.neonBlue.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(48.dp)
                                            .testTag("account_menu_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = userInitial,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = neo.neonBlue,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showAccountMenu,
                                        onDismissRequest = { showAccountMenu = false }
                                    ) {
                                        val email = Firebase.auth.currentUser?.email.orEmpty()
                                        if (email.isNotBlank()) {
                                            DropdownMenuItem(
                                                text = { Text(email, style = MaterialTheme.typography.bodyMedium) },
                                                onClick = { showAccountMenu = false },
                                                enabled = false
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Cerrar sesión") },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                            },
                                            onClick = {
                                                showAccountMenu = false
                                                viewModel.stopTts()
                                                signOut(credentialManager, scope)
                                            },
                                            modifier = Modifier.testTag("sign_out_menu_item")
                                        )
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = neo.hudPanel.copy(alpha = 0.96f),
                                windowInsets = NavigationBarDefaults.windowInsets
                            ) {
                                NeoTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            TabIconWithBadge(
                                                tab = tab,
                                                selected = selected,
                                                cartCount = cartItems.size,
                                                bugCount = bugCount
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = neo.neonBlue,
                                            selectedTextColor = neo.neonBlue,
                                            indicatorColor = neo.neonBlue.copy(alpha = 0.16f),
                                            unselectedIconColor = neo.hudMutedText,
                                            unselectedTextColor = neo.hudMutedText
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxSize()
                        ) {
                            Crossfade(
                                targetState = currentTab,
                                animationSpec = tween(220),
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    NeoTab.CART -> CartTabScreen(
                                        cartsState = cartsState,
                                        activeCart = activeCart,
                                        currentUserId = viewModel.getCurrentUserId(),
                                        itemsState = itemsState,
                                        summary = summary,
                                        ttsState = ttsState,
                                        hasMoreCarts = hasMoreCarts,
                                        hasMoreItems = hasMoreItems,
                                        isScanningReceipt = isScanningReceipt,
                                        lastReceiptScan = lastReceiptScan,
                                        onSelectCart = viewModel::selectCart,
                                        onCreateCart = viewModel::createCart,
                                        onJoinCartByCode = viewModel::joinCartByInviteCode,
                                        onUpdateCartSettings = viewModel::updateCartBudgetAndName,
                                        onLeaveOrDeleteCart = viewModel::leaveOrDeleteActiveCart,
                                        onLoadMoreCarts = viewModel::loadMoreCarts,
                                        onLoadMoreItems = viewModel::loadMoreItems,
                                        onAddProduct = viewModel::addCatalogProduct,
                                        onBarcodeScannedAdd = viewModel::addScannedBarcode,
                                        onAnalyzeReceiptBitmap = viewModel::analyzeReceiptBitmap,
                                        onAddAllReceiptProducts = viewModel::addAllScannedProducts,
                                        onClearReceiptResult = viewModel::clearReceiptScan,
                                        onBuildAisleExportText = viewModel::buildAisleExportText,
                                        onUpdateQuantity = viewModel::updateItemQuantity,
                                        onToggleChecked = viewModel::toggleItemChecked,
                                        onSwapAlternative = viewModel::swapToCheaperAlternative,
                                        onDeleteItem = viewModel::deleteItem,
                                        onSpeakSummary = viewModel::speakCartVerdict,
                                        onGoToAiTab = { currentTab = NeoTab.AI }
                                    )
                                    NeoTab.COMPARE -> CompareTabScreen(
                                        items = cartItems,
                                        summary = summary,
                                        ttsState = ttsState,
                                        onSpeakVerdict = viewModel::speakCartVerdict
                                    )
                                    NeoTab.DEALS -> DealsTabScreen(
                                        alerts = smartAlerts,
                                        summary = summary,
                                        ttsState = ttsState,
                                        priceAlertsEnabled = priceAlertsEnabled,
                                        onTogglePriceAlerts = viewModel::setPriceAlertsEnabled,
                                        onSwapAlternative = viewModel::swapToCheaperAlternative,
                                        onAddBugProduct = viewModel::addCatalogProduct,
                                        onSpeakDeals = { text -> viewModel.speakText("deals_radar", text) }
                                    )
                                    NeoTab.AI -> AiAssistantTabScreen(
                                        messages = chatMessages,
                                        isThinking = isAiThinking,
                                        ttsState = ttsState,
                                        onSendPrompt = viewModel::sendAiPrompt,
                                        onAddSuggestedProduct = viewModel::addCatalogProduct,
                                        onSpeakMessage = viewModel::speakText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NeoTab,
    selected: Boolean,
    cartCount: Int,
    bugCount: Int
) {
    val neo = LocalNeoColors.current
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val badgeCount = when (tab) {
        NeoTab.CART -> cartCount
        NeoTab.DEALS -> bugCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = if (tab == NeoTab.DEALS) neo.neonRed else neo.neonGreen,
                    contentColor = if (tab == NeoTab.DEALS) Color.White else Color(0xFF070B14)
                ) {
                    Text(text = badgeCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
