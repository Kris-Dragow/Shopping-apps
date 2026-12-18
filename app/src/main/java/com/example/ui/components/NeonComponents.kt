package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.StoreBrand
import com.example.model.TtsPlaybackState
import com.example.ui.theme.LocalNeoColors

@Composable
fun CyberGridBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val neo = LocalNeoColors.current
    val bgColor = MaterialTheme.colorScheme.background
    val gridColor = neo.gridLine
    val topGlow = neo.neonBlue.copy(alpha = if (neo.isDark) 0.10f else 0.06f)
    val bottomGlow = neo.neonGreen.copy(alpha = if (neo.isDark) 0.08f else 0.05f)

    Box(
        modifier = modifier
            .background(bgColor)
            .drawBehind {
                // Futuristic ambient neon radial corners
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.maxDimension * 0.45f
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.85f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomGlow, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.88f),
                        radius = size.maxDimension * 0.42f
                    ),
                    radius = size.maxDimension * 0.42f,
                    center = Offset(size.width * 0.12f, size.height * 0.88f)
                )

                // Subtle HUD grid lines
                val step = 42.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            },
        content = content
    )
}

@Composable
fun NeonHudCard(
    modifier: Modifier = Modifier,
    glowColor: Color = LocalNeoColors.current.neonBlue,
    isHighlighted: Boolean = false,
    pulseGlow: Boolean = false,
    cornerRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val neo = LocalNeoColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "neon_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val borderAlpha = when {
        pulseGlow -> pulseAlpha
        isHighlighted -> 0.85f
        neo.isDark -> 0.42f
        else -> 0.35f
    }

    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor by animateColorAsState(
        targetValue = if (isHighlighted && neo.isDark) {
            neo.hudCard
        } else {
            neo.hudPanel
        },
        label = "card_surface"
    )

    Surface(
        modifier = modifier
            .border(
                width = if (isHighlighted || pulseGlow) 1.5.dp else 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        glowColor.copy(alpha = borderAlpha),
                        neo.hudBorder.copy(alpha = if (neo.isDark) 0.7f else 0.9f),
                        glowColor.copy(alpha = borderAlpha * 0.75f)
                    )
                ),
                shape = shape
            ),
        shape = shape,
        color = surfaceColor,
        tonalElevation = if (neo.isDark) 4.dp else 2.dp,
        shadowElevation = if (isHighlighted) 6.dp else 1.dp
    ) {
        Box(content = content)
    }
}

@Composable
fun StoreBadge(
    store: StoreBrand,
    modifier: Modifier = Modifier,
    isWinner: Boolean = false
) {
    val neo = LocalNeoColors.current
    val bgAlpha = if (neo.isDark) 0.18f else 0.13f
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = store.accentColor.copy(alpha = bgAlpha),
        border = BorderStroke(1.dp, store.accentColor.copy(alpha = if (isWinner) 0.9f else 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(store.accentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = store.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = if (neo.isDark) Color.White else store.accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TtsVoicePillButton(
    targetId: String,
    ttsState: TtsPlaybackState,
    idleLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "tts_voice_button"
) {
    val neo = LocalNeoColors.current
    val isGenerating = ttsState is TtsPlaybackState.Generating && ttsState.targetId == targetId
    val isPlaying = ttsState is TtsPlaybackState.Playing && ttsState.targetId == targetId
    val accent = when {
        isPlaying -> neo.neonRed
        isGenerating -> neo.neonBlue
        else -> neo.neonGreen
    }

    Surface(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (neo.isDark) 0.16f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                isGenerating -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Generando voz...",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                isPlaying -> {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = "Detener narración",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Detener audio",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = idleLabel,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = idleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }
        }
    }
}
