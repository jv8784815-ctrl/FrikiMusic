/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AuroraTeal = Color(0xFF39D6C6)
private val AuroraBlue = Color(0xFF4F8BFF)
private val AuroraViolet = Color(0xFF8E6BFF)

@Composable
fun AiDjBanner(
    accentColor: Color,
    isEnabled: Boolean,
    isWorking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "aiBannerPress",
    )
    val transition = rememberInfiniteTransition(label = "aiBannerAurora")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isWorking) 2200 else 7000, easing = LinearEasing)),
        label = "aiBannerSweep",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aiBannerBreathe",
    )
    val colors = remember(accentColor) { listOf(AuroraTeal, accentColor, AuroraBlue, AuroraViolet, AuroraTeal) }
    val shape = RoundedCornerShape(28.dp)
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .drawBehind {
                val glowAlpha = if (isEnabled) 0.10f + 0.12f * breathe else 0.05f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(AuroraTeal.copy(alpha = glowAlpha), AuroraBlue.copy(alpha = glowAlpha)),
                    ),
                    cornerRadius = CornerRadius(28.dp.toPx()),
                )
            }
            .background(surface.copy(alpha = 0.82f), shape)
            .drawBehind {
                val stroke = 1.6.dp.toPx()
                rotate(degrees = sweep, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            colors = if (isEnabled) colors else colors.map { it.copy(alpha = 0.35f) },
                            center = Offset(size.width / 2f, size.height / 2f),
                        ),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(28.dp.toPx() - stroke / 2f),
                        style = Stroke(width = stroke),
                    )
                }
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AiOrb(sweep = { sweep }, breathe = { breathe }, isWorking = isWorking, colors = colors)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isWorking) "ARMANDO TU SESIÓN" else "DJ CON IA",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!isEnabled) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AuroraBlue.copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "SIN ACTIVAR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AuroraBlue,
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = when {
                        isWorking -> "Escuchando tus gustos y eligiendo qué sigue…"
                        isEnabled -> "Una sesión hecha a tu medida, con voz propia"
                        else -> "Conecta tu API key de Gemini y despiértalo"
                    },
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "aiBannerSubtitle",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun AiOrb(sweep: () -> Float, breathe: () -> Float, isWorking: Boolean, colors: List<Color>) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer {
                val pulse = if (isWorking) 0.94f + 0.1f * breathe() else 1f
                scaleX = pulse
                scaleY = pulse
            }
            .clip(CircleShape)
            .drawBehind {
                rotate(degrees = -sweep() * 1.4f, pivot = center) {
                    drawCircle(brush = Brush.sweepGradient(colors, center))
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.32f, size.height * 0.26f),
                        radius = size.minDimension * 0.55f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isWorking) {
            VoiceBars()
        } else {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "DJ con IA",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun VoiceBars() {
    val transition = rememberInfiniteTransition(label = "aiVoiceBars")
    val heights = listOf(0, 1, 2, 3).map { index ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(420 + index * 110, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "aiVoiceBar$index",
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(24.dp),
    ) {
        heights.forEach { height ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(24.dp)
                    .graphicsLayer { scaleY = height.value }
                    .clip(RoundedCornerShape(50))
                    .background(Color.White),
            )
        }
    }
}
