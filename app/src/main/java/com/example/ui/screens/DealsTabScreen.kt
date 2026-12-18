package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CatalogData
import com.example.data.ComparisonEngine
import com.example.data.PriceAlertNotifier
import com.example.model.CartComparisonSummary
import com.example.model.CatalogProduct
import com.example.model.DealType
import com.example.model.SmartDealAlert
import com.example.model.TtsPlaybackState
import com.example.ui.components.NeonHudCard
import com.example.ui.components.StoreBadge
import com.example.ui.components.TtsVoicePillButton
import com.example.ui.theme.LocalNeoColors

@Composable
fun DealsTabScreen(
    alerts: List<SmartDealAlert>,
    summary: CartComparisonSummary,
    ttsState: TtsPlaybackState,
    priceAlertsEnabled: Boolean,
    onTogglePriceAlerts: (Boolean) -> Unit,
    onSwapAlternative: (String) -> Unit,
    onAddBugProduct: (CatalogProduct) -> Unit,
    onSpeakDeals: (String) -> Unit
) {
    val context = LocalContext.current
    val neo = LocalNeoColors.current
    var selectedFilter by remember { mutableStateOf<DealType?>(null) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val topBug = remember(alerts) { alerts.firstOrNull { it.type == DealType.PRICE_BUG } }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onTogglePriceAlerts(true)
            val title = topBug?.title ?: "Alertas NeoCart activadas"
            val body = topBug?.subtitle ?: "Te avisaremos al detectar bajadas de precio o bugs en 7 tiendas."
            PriceAlertNotifier.sendPriceDropAlert(context, title, body)
        } else {
            permissionDeniedNote = true
            onTogglePriceAlerts(false)
        }
    }

    val filteredAlerts = remember(alerts, selectedFilter) {
        if (selectedFilter == null) alerts else alerts.filter { it.type == selectedFilter }
    }

    val bugCount = alerts.count { it.type == DealType.PRICE_BUG }
    val altCount = alerts.count { it.type == DealType.CHEAPER_ALT }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Radar Summary Card + Local Price Drop Alerts Toggle
        item {
            NeonHudCard(
                glowColor = if (bugCount > 0) neo.neonRed else neo.neonBlue,
                isHighlighted = true,
                pulseGlow = bugCount > 0
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RADAR DE BUGS Y OFERTAS",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = "$bugCount bugs detectados • $altCount similares más baratos",
                                style = MaterialTheme.typography.bodyMedium,
                                color = neo.hudMutedText
                            )
                        }

                        if (summary.potentialAltSwapSavings > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = neo.neonGreen.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, neo.neonGreen)
                            ) {
                                Text(
                                    text = "+${ComparisonEngine.formatMxn(summary.potentialAltSwapSavings)} extra",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = neo.neonGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Price-drop notification toggle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = neo.hudCard,
                        border = BorderStroke(1.dp, neo.hudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (priceAlertsEnabled) neo.neonGreen else neo.neonBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Alertas de bajada y bugs",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = if (permissionDeniedNote) {
                                            "Permiso de notificaciones denegado"
                                        } else if (priceAlertsEnabled) {
                                            "Notificación local activa en este dispositivo"
                                        } else {
                                            "Recibe aviso cuando detectemos un bug"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (permissionDeniedNote) neo.neonRed else neo.hudMutedText
                                    )
                                }
                            }
                            Switch(
                                checked = priceAlertsEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        onTogglePriceAlerts(false)
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !PriceAlertNotifier.hasNotificationPermission(context)
                                    ) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        permissionDeniedNote = false
                                        onTogglePriceAlerts(true)
                                        val title = topBug?.title ?: "Alertas NeoCart activadas"
                                        val body = topBug?.subtitle ?: "Te avisaremos al detectar bajadas de precio o bugs en 7 tiendas."
                                        PriceAlertNotifier.sendPriceDropAlert(context, title, body)
                                    }
                                },
                                modifier = Modifier.testTag("price_alerts_switch")
                            )
                        }
                    }

                    val spokenDigest = remember(alerts) {
                        val bugs = alerts.filter { it.type == DealType.PRICE_BUG }.take(2)
                        val alts = alerts.filter { it.type == DealType.CHEAPER_ALT }.take(2)
                        buildString {
                            append("Radar de ofertas y bugs de NeoCart en 7 supermercados. ")
                            if (bugs.isNotEmpty()) {
                                bugs.forEach { append("Alerta en ${it.store.displayName}: ${it.title}. ${it.subtitle}. ") }
                            }
                            if (alts.isNotEmpty()) {
                                alts.forEach { append("Alternativa más barata: ${it.title}, ahorras ${ComparisonEngine.formatMxn(it.savingsAmount)}. ") }
                            }
                            if (bugs.isEmpty() && alts.isEmpty()) {
                                append("Revisa nuestros tips semanales para Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera.")
                            }
                        }
                    }

                    TtsVoicePillButton(
                        targetId = "deals_radar",
                        ttsState = ttsState,
                        idleLabel = "Escuchar Bugs y Tips",
                        onClick = { onSpeakDeals(spokenDigest) },
                        testTag = "deals_tts_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Filter Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("Todos (${alerts.size})") },
                    modifier = Modifier.testTag("filter_deals_all")
                )
                DealType.entries.forEach { type ->
                    val count = alerts.count { it.type == type }
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { selectedFilter = type },
                        label = { Text("${type.label} ($count)") },
                        modifier = Modifier.testTag("filter_deals_${type.name.lowercase()}")
                    )
                }
            }
        }

        // 3. Alert Cards
        items(filteredAlerts, key = { it.id }) { alert ->
            val accent = when (alert.type) {
                DealType.PRICE_BUG -> neo.neonRed
                DealType.FLASH_OFFER -> neo.neonBlue
                DealType.CHEAPER_ALT -> neo.neonGreen
                DealType.PRO_TIP -> alert.store.accentColor
            }
            val icon = when (alert.type) {
                DealType.PRICE_BUG -> Icons.Filled.Bolt
                DealType.FLASH_OFFER -> Icons.Filled.LocalOffer
                DealType.CHEAPER_ALT -> Icons.Filled.SwapHoriz
                DealType.PRO_TIP -> Icons.Filled.Lightbulb
            }

            NeonHudCard(
                glowColor = accent,
                isHighlighted = alert.type == DealType.PRICE_BUG || alert.type == DealType.CHEAPER_ALT,
                pulseGlow = alert.type == DealType.PRICE_BUG,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deal_card_${alert.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = alert.badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            StoreBadge(store = alert.store)
                        }

                        if (alert.savingsAmount > 0.0) {
                            Text(
                                text = "-${ComparisonEngine.formatMxn(alert.savingsAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = neo.neonGreen
                            )
                        }
                    }

                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = alert.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )

                    if (alert.type == DealType.CHEAPER_ALT && alert.affectedItemId != null) {
                        Button(
                            onClick = { onSwapAlternative(alert.affectedItemId) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = neo.neonGreen,
                                contentColor = if (neo.isDark) Color(0xFF070B14) else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("deal_swap_${alert.affectedItemId}")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cambiar y ahorrar ${ComparisonEngine.formatMxn(alert.savingsAmount)}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (alert.id.startsWith("discover_bug_")) {
                        val prodId = alert.id.removePrefix("discover_bug_")
                        val prod = CatalogData.products.firstOrNull { it.productId == prodId }
                        if (prod != null) {
                            Button(
                                onClick = { onAddBugProduct(prod) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = neo.neonRed,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_bug_${prod.productId}")
                            ) {
                                Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Aprovechar bug en mi carrito", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
