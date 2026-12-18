package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CatalogData
import com.example.data.ComparisonEngine
import com.example.model.CartItemDoc
import com.example.model.StoreBrand
import com.example.ui.theme.LocalNeoColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import kotlin.math.roundToInt

@Composable
fun PriceHistorySheetContent(
    item: CartItemDoc
) {
    val neo = LocalNeoColors.current
    val history = remember(item.id, item.priceAlsuper, item.priceWalmart, item.priceCostco) {
        CatalogData.buildPriceHistory(item)
    }
    val bestStore = item.cheapestStore()
    var selectedStore by remember(item.id) { mutableStateOf(bestStore) }

    val modelProducer = remember { CartesianChartModelProducer() }
    val selectedSeries = history.seriesByStore[selectedStore].orEmpty()
    val bestSeries = history.seriesByStore[bestStore].orEmpty()

    LaunchedEffect(selectedStore, history) {
        modelProducer.runTransaction {
            lineSeries {
                series(selectedSeries)
                if (selectedStore != bestStore && bestSeries.isNotEmpty()) {
                    series(bestSeries)
                }
            }
        }
    }

    val dayFormatter = remember(history) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt().coerceIn(0, history.labels.lastIndex)
            history.labels[idx]
        }
    }
    val currencyFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            "$${value.roundToInt()}"
        }
    }

    val labelComponent = rememberAxisLabelComponent(
        color = neo.hudMutedText
    )

    val lineProviders = if (selectedStore != bestStore) {
        LineCartesianLayer.LineProvider.series(
            LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(fill(selectedStore.accentColor)),
                areaFill = LineCartesianLayer.AreaFill.single(fill(selectedStore.accentColor.copy(alpha = 0.16f)))
            ),
            LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(fill(neo.neonGreen)),
                areaFill = LineCartesianLayer.AreaFill.single(fill(neo.neonGreen.copy(alpha = 0.10f)))
            )
        )
    } else {
        LineCartesianLayer.LineProvider.series(
            LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(fill(selectedStore.accentColor)),
                areaFill = LineCartesianLayer.AreaFill.single(fill(selectedStore.accentColor.copy(alpha = 0.22f)))
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Filled.Timeline,
                    contentDescription = null,
                    tint = neo.neonBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "HISTORIAL DE PRECIOS (7 DÍAS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = neo.neonBlue,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = neo.neonGreen.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, neo.neonGreen.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = neo.neonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Mínimo histórico 7d: ${ComparisonEngine.formatMxn(history.lowestHistoricalPrice)} en ${history.lowestHistoricalStore.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StoreBrand.entries.forEach { store ->
                FilterChip(
                    selected = selectedStore == store,
                    onClick = { selectedStore = store },
                    label = { Text(store.shortCode) },
                    modifier = Modifier.testTag("history_store_${store.key.lowercase()}")
                )
            }
        }

        NeonHudCard(
            glowColor = selectedStore.accentColor,
            isHighlighted = true,
            modifier = Modifier.fillMaxWidth()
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
                    Text(
                        text = selectedStore.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = selectedStore.accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    if (selectedStore != bestStore) {
                        Text(
                            text = "Línea verde = ${bestStore.displayName} (mejor)",
                            style = MaterialTheme.typography.labelSmall,
                            color = neo.neonGreen
                        )
                    } else {
                        Text(
                            text = "Hoy: ${ComparisonEngine.formatMxn(item.priceFor(selectedStore))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = neo.neonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(lineProvider = lineProviders),
                        startAxis = VerticalAxis.rememberStart(
                            label = labelComponent,
                            valueFormatter = currencyFormatter
                        ),
                        bottomAxis = HorizontalAxis.rememberBottom(
                            label = labelComponent,
                            valueFormatter = dayFormatter
                        )
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("price_history_chart")
                )
            }
        }

        // Exact daily prices summary row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            history.labels.forEachIndexed { idx, label ->
                val price = selectedSeries.getOrNull(idx) ?: 0.0
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = neo.hudCard,
                    border = BorderStroke(1.dp, neo.hudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = neo.hudMutedText)
                        Text(
                            text = ComparisonEngine.formatMxn(price),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == history.labels.lastIndex) neo.neonBlue else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
