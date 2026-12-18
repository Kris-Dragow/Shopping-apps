package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ComparisonEngine
import com.example.model.CartComparisonSummary
import com.example.model.CartItemDoc
import com.example.model.StoreBrand
import com.example.model.StoreTotalResult
import com.example.model.TtsPlaybackState
import com.example.ui.components.NeonHudCard
import com.example.ui.components.PriceHistorySheetContent
import com.example.ui.components.StoreBadge
import com.example.ui.components.TtsVoicePillButton
import com.example.ui.theme.LocalNeoColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareTabScreen(
    items: List<CartItemDoc>,
    summary: CartComparisonSummary,
    ttsState: TtsPlaybackState,
    onSpeakVerdict: () -> Unit
) {
    val neo = LocalNeoColors.current
    var showSplitMode by remember { mutableStateOf(false) }
    var historyItem by remember { mutableStateOf<CartItemDoc?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (items.isEmpty() || summary.bestStore == null) {
            item {
                NeonHudCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sin productos para comparar",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Agrega productos en la pestaña Carrito o desde Asistente IA para ver el duelo entre Alsuper, Walmart, Chedraui, Soriana, HEB, Costco y Bodega Aurrera.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = neo.hudMutedText
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // 1. Winner Hero Card
        item {
            NeonHudCard(
                glowColor = neo.neonGreen,
                isHighlighted = true,
                pulseGlow = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Mejor opción",
                                tint = neo.neonGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MEJOR OPCIÓN DE COMPRA",
                                style = MaterialTheme.typography.labelMedium,
                                color = neo.neonGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StoreBadge(store = summary.bestStore, isWinner = true)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = summary.bestStore.displayName,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Total carrito: ${ComparisonEngine.formatMxn(summary.bestTotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = neo.neonGreen
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "AHORRO TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = neo.hudMutedText
                            )
                            Text(
                                text = ComparisonEngine.formatMxn(summary.maxSavings),
                                style = MaterialTheme.typography.headlineMedium,
                                color = neo.neonGreen
                            )
                            Text(
                                text = "vs ${summary.worstStore?.displayName ?: "más cara"} (${summary.savingsPercent}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = neo.hudMutedText
                            )
                        }
                    }

                    TtsVoicePillButton(
                        targetId = "cart_verdict",
                        ttsState = ttsState,
                        idleLabel = "Narrar Veredicto (Gemini Voz)",
                        onClick = onSpeakVerdict,
                        testTag = "compare_tts_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Store Leaderboard Bars (7 stores)
        item {
            Text(
                text = "RANKING DE 7 TIENDAS",
                style = MaterialTheme.typography.labelMedium,
                color = neo.neonBlue,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(summary.storeTotals, key = { it.store.key }) { result ->
            StoreLeaderboardRow(
                result = result,
                worstTotal = summary.worstTotal,
                bestTotal = summary.bestTotal
            )
        }

        // 3. Smart Split Cart Option
        item {
            NeonHudCard(
                glowColor = neo.neonBlue,
                isHighlighted = showSplitMode,
                modifier = Modifier.fillMaxWidth()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Splitscreen,
                                contentDescription = null,
                                tint = neo.neonBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Modo Compra Dividida",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Total mixto: ${ComparisonEngine.formatMxn(summary.splitCartTotal)} (ahorras ${ComparisonEngine.formatMxn(summary.splitCartSavings)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = neo.neonGreen
                                )
                            }
                        }

                        Switch(
                            checked = showSplitMode,
                            onCheckedChange = { showSplitMode = it },
                            modifier = Modifier.testTag("split_mode_switch")
                        )
                    }

                    AnimatedVisibility(visible = showSplitMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summary.splitAssignments.forEach { assign ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(neo.hudCard)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${assign.item.quantity}x ${assign.item.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StoreBadge(store = assign.bestStore, isWinner = true)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = ComparisonEngine.formatMxn(assign.lineTotal),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = neo.neonGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Per-item 7-store breakdown + Price History chart tap
        item {
            Text(
                text = "DESGLOSE POR ARTÍCULO (TOCA PARA VER GRÁFICA)",
                style = MaterialTheme.typography.labelMedium,
                color = neo.neonBlue,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(items, key = { "cmp_${it.id}" }) { item ->
            ItemComparisonMatrixCard(
                item = item,
                onOpenHistory = { historyItem = item }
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
}

@Composable
private fun StoreLeaderboardRow(
    result: StoreTotalResult,
    worstTotal: Double,
    bestTotal: Double
) {
    val neo = LocalNeoColors.current
    val isWinner = result.rank == 1
    val ratio = if (worstTotal > 0.0) (result.subtotal / worstTotal).toFloat().coerceIn(0f, 1f) else 0f
    val animatedBar by animateFloatAsState(
        targetValue = ratio,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "store_bar_${result.store.key}"
    )
    val diffVsBest = (result.subtotal - bestTotal).coerceAtLeast(0.0)

    NeonHudCard(
        glowColor = if (isWinner) neo.neonGreen else result.store.accentColor,
        isHighlighted = isWinner,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_rank_${result.store.key.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isWinner) neo.neonGreen.copy(alpha = 0.2f) else neo.hudCard
                    ) {
                        Text(
                            text = "#${result.rank}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isWinner) neo.neonGreen else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    StoreBadge(store = result.store, isWinner = isWinner)
                    Text(
                        text = "${result.cheapestItemsCount} gan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = ComparisonEngine.formatMxn(result.subtotal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isWinner) neo.neonGreen else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isWinner) "Ganadora (-${ComparisonEngine.formatMxn(result.savingsVsMax)})"
                        else "+${ComparisonEngine.formatMxn(diffVsBest)} vs #1",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isWinner) neo.neonGreen else neo.neonRed
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedBar },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isWinner) neo.neonGreen else result.store.accentColor,
                trackColor = neo.hudBorder.copy(alpha = 0.35f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemComparisonMatrixCard(
    item: CartItemDoc,
    onOpenHistory: () -> Unit
) {
    val neo = LocalNeoColors.current
    val bestStore = item.cheapestStore()
    val worstStore = item.mostExpensiveStore()

    NeonHudCard(
        glowColor = neo.hudBorder,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenHistory)
            .testTag("compare_item_${item.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.quantity}x ${item.name}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.unit} • Mejor en ${bestStore.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val itemSaving = ((item.priceFor(worstStore) - item.priceFor(bestStore)) * item.quantity).coerceAtLeast(0.0)
                    Text(
                        text = "-${ComparisonEngine.formatMxn(itemSaving)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = neo.neonGreen
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Timeline,
                            contentDescription = "Ver gráfica histórica",
                            tint = neo.neonBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Gráfica 7d",
                            style = MaterialTheme.typography.labelSmall,
                            color = neo.neonBlue
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                maxItemsInEachRow = 4
            ) {
                StoreBrand.entries.forEach { store ->
                    val unitPrice = item.priceFor(store)
                    val isMin = store == bestStore
                    val isMax = store == worstStore && item.priceFor(worstStore) > item.priceFor(bestStore)
                    val highlightColor = when {
                        isMin -> neo.neonGreen
                        isMax -> neo.neonRed
                        else -> neo.hudBorder
                    }

                    Surface(
                        modifier = Modifier.weight(1f, fill = true),
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isMin -> neo.neonGreen.copy(alpha = 0.14f)
                            isMax -> neo.neonRed.copy(alpha = 0.10f)
                            else -> neo.hudCard
                        },
                        border = BorderStroke(1.dp, highlightColor.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = store.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = store.accentColor,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = ComparisonEngine.formatMxn(unitPrice),
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isMin -> neo.neonGreen
                                    isMax -> neo.neonRed
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
