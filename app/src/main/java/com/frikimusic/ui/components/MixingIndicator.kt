/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalCrossfadeActive = compositionLocalOf { false }

@Composable
fun MixingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.85f),
    fontSize: TextUnit = 12.sp,
    label: String = "Mezclando canción…",
) {
    val active = LocalCrossfadeActive.current
    AnimatedVisibility(
        visible = active,
        enter = fadeIn(tween(300)),
        exit = fadeOut(tween(400)),
        modifier = modifier,
    ) {
        val transition = rememberInfiniteTransition(label = "mixingIndicator")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "mixingPhase",
        )
        val glyphHeight = with(LocalDensity.current) { fontSize.toDp() * 1.5f }
        Row(
            modifier = Modifier.semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Canvas(modifier = Modifier.size(width = glyphHeight * 1.5f, height = glyphHeight)) {
                val radius = size.height * 0.36f
                val centerY = size.height / 2f
                val stroke = Stroke(width = 1.4.dp.toPx())
                val shift = size.width * 0.12f * phase
                drawCircle(
                    color = color.copy(alpha = color.alpha * (1f - 0.55f * phase)),
                    radius = radius,
                    center = Offset(size.width * 0.34f + shift, centerY),
                    style = stroke,
                )
                drawCircle(
                    color = color.copy(alpha = color.alpha * (0.45f + 0.55f * phase)),
                    radius = radius,
                    center = Offset(size.width * 0.66f - shift, centerY),
                    style = stroke,
                )
            }
            Text(
                text = label,
                color = color,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}
