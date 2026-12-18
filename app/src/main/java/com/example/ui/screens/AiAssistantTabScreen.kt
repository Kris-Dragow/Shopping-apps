package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ComparisonEngine
import com.example.model.AiChatMessage
import com.example.model.CatalogProduct
import com.example.model.StoreBrand
import com.example.model.TtsPlaybackState
import com.example.ui.components.NeonHudCard
import com.example.ui.components.StoreBadge
import com.example.ui.components.TtsVoicePillButton
import com.example.ui.theme.LocalNeoColors

@Composable
fun AiAssistantTabScreen(
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    ttsState: TtsPlaybackState,
    onSendPrompt: (String) -> Unit,
    onAddSuggestedProduct: (CatalogProduct) -> Unit,
    onSpeakMessage: (String, String) -> Unit
) {
    val neo = LocalNeoColors.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember {
        listOf(
            "Ordena y optimiza mi carrito",
            "Busca productos baratos para desayuno",
            "¿Qué bugs o promos me convienen?",
            "Arma despensa económica bajo $800"
        )
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEachIndexed { idx, prompt ->
                AssistChip(
                    onClick = { onSendPrompt(prompt) },
                    enabled = !isThinking,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = neo.neonBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(prompt, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("ai_quick_prompt_$idx")
                )
            }
        }

        // Chat List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                AiChatBubble(
                    message = msg,
                    ttsState = ttsState,
                    onAddSuggestedProduct = onAddSuggestedProduct,
                    onSpeakMessage = { onSpeakMessage(msg.id, msg.text) }
                )
            }

            if (isThinking) {
                item {
                    NeonHudCard(
                        glowColor = neo.neonBlue,
                        pulseGlow = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = neo.neonBlue
                            )
                            Text(
                                text = "NeoBot analizando tiendas y precios con Gemini...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = neo.neonBlue
                            )
                        }
                    }
                }
            }
        }

        // Input Bar
        Surface(
            color = neo.hudPanel,
            border = BorderStroke(1.dp, neo.hudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Pide buscar productos u ordenar tu carrito...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isThinking) {
                                onSendPrompt(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isThinking) {
                            onSendPrompt(inputText)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isThinking,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = neo.neonBlue,
                        contentColor = if (neo.isDark) Color(0xFF070B14) else Color.White,
                        disabledContainerColor = neo.hudCard
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensaje a Gemini IA",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    message: AiChatMessage,
    ttsState: TtsPlaybackState,
    onAddSuggestedProduct: (CatalogProduct) -> Unit,
    onSpeakMessage: () -> Unit
) {
    val neo = LocalNeoColors.current
    val glowColor = when {
        message.isError -> neo.neonRed
        message.isUser -> neo.neonBlue
        else -> neo.neonGreen
    }

    NeonHudCard(
        glowColor = glowColor,
        isHighlighted = !message.isUser,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (message.isUser) 32.dp else 0.dp,
                end = if (message.isUser) 0.dp else 12.dp
            )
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
                Text(
                    text = if (message.isUser) "TÚ" else "NEOBOT • GEMINI IA",
                    style = MaterialTheme.typography.labelSmall,
                    color = glowColor,
                    fontWeight = FontWeight.Bold
                )
                if (!message.isUser && !message.isError) {
                    TtsVoicePillButton(
                        targetId = message.id,
                        ttsState = ttsState,
                        idleLabel = "Escuchar",
                        onClick = onSpeakMessage,
                        testTag = "ai_msg_tts_${message.id}"
                    )
                }
            }

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (message.isError) neo.neonRed else MaterialTheme.colorScheme.onSurface
            )

            if (message.suggestedProducts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "PRODUCTOS ENCONTRADOS (LISTOS PARA TU CARRITO):",
                    style = MaterialTheme.typography.labelSmall,
                    color = neo.neonBlue
                )
                message.suggestedProducts.forEach { prod ->
                    val bestPair = listOf(
                        StoreBrand.ALSUPER to prod.priceAlsuper,
                        StoreBrand.WALMART to prod.priceWalmart,
                        StoreBrand.CHEDRAUI to prod.priceChedraui,
                        StoreBrand.SORIANA to prod.priceSoriana
                    ).minBy { it.second }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = neo.hudCard,
                        border = BorderStroke(1.dp, neo.hudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${prod.category} • ${prod.unit}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = neo.hudMutedText
                                    )
                                }
                                StoreBadge(store = bestPair.first, isWinner = true)
                            }

                            Text(
                                text = "Alsuper ${ComparisonEngine.formatMxn(prod.priceAlsuper)} | Walmart ${ComparisonEngine.formatMxn(prod.priceWalmart)} | Chedraui ${ComparisonEngine.formatMxn(prod.priceChedraui)} | Soriana ${ComparisonEngine.formatMxn(prod.priceSoriana)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = neo.hudMutedText
                            )

                            if (prod.cheaperAltName.isNotBlank() && prod.cheaperAltPrice > 0.0) {
                                Text(
                                    text = "Similar barato: ${prod.cheaperAltName} (${ComparisonEngine.formatMxn(prod.cheaperAltPrice)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = neo.neonGreen
                                )
                            }

                            Button(
                                onClick = { onAddSuggestedProduct(prod) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = neo.neonGreen,
                                    contentColor = if (neo.isDark) Color(0xFF070B14) else Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_add_${prod.productId}")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Agregar al carrito", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
