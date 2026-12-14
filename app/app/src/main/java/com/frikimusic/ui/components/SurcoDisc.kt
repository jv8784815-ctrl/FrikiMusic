/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val DiscRevDegPerSecond = 36f
private const val DiscLabelFraction = 0.40f
private val DiscGaps = floatArrayOf(0.60f, 0.735f, 0.87f)

@Composable
internal fun Modifier.tapGestures(onClick: (() -> Unit)?, onDoubleClick: (() -> Unit)?): Modifier {
    val tap = rememberUpdatedState(onClick)
    val double = rememberUpdatedState(onDoubleClick)
    return pointerInput(Unit) {
        detectTapGestures(
            onTap = { tap.value?.invoke() },
            onDoubleTap = { double.value?.invoke() },
        )
    }
}

@Composable
internal fun rememberDiscAngle(spinning: Boolean, degPerSecond: Float): androidx.compose.runtime.FloatState {
    val angle = remember { mutableFloatStateOf(0f) }
    val velocity = remember { FloatArray(1) }
    LaunchedEffect(spinning) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            val target = if (spinning) degPerSecond else 0f
            velocity[0] += (target - velocity[0]) * (1f - exp(-dt / 0.7f))
            if (!spinning && abs(velocity[0]) < 0.05f) {
                velocity[0] = 0f
                break
            }
            angle.floatValue = (angle.floatValue + velocity[0] * dt) % 360f
        }
    }
    return angle
}

@Composable
fun SurcoDisc(
    diameter: Dp,
    coverUrl: String?,
    accent: Color,
    spinning: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
) {
    val angle = rememberDiscAngle(spinning, DiscRevDegPerSecond)
    val labelSize = diameter * DiscLabelFraction
    val glyphSize = with(LocalDensity.current) { (diameter * 0.075f).toSp() }
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .size(diameter)
            .clip(CircleShape)
            .tapGestures(onClick, onDoubleClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angle.floatValue },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = center
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFF17181E),
                        1f to Color(0xFF07080B),
                        center = c,
                        radius = r,
                    ),
                    radius = r,
                    center = c,
                )
                val hair = 0.6.dp.toPx()
                var i = 0
                var ring = 0.46f
                while (ring < 0.975f) {
                    val inGap = DiscGaps.any { abs(ring - it) < 0.012f }
                    if (!inGap) {
                        val shade = ((i * 37) % 7) / 7f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.035f + shade * 0.05f),
                            radius = r * ring,
                            center = c,
                            style = Stroke(width = hair),
                        )
                    }
                    ring += 0.0095f
                    i++
                }
                for (g in DiscGaps) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = r * g,
                        center = c,
                        style = Stroke(width = hair),
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = r - 0.75.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                val inner = r * (DiscLabelFraction + 0.045f)
                for (t in 0 until 120) {
                    val major = t % 10 == 0
                    val length = r * if (major) 0.05f else 0.026f
                    val a = Math.toRadians(t * 3.0 - 90.0)
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    val first = t == 0
                    drawLine(
                        color = when {
                            first -> accent
                            major -> Color.White.copy(alpha = 0.40f)
                            else -> Color.White.copy(alpha = 0.16f)
                        },
                        start = Offset(c.x + dx * inner, c.y + dy * inner),
                        end = Offset(c.x + dx * (inner + if (first) length * 1.5f else length), c.y + dy * (inner + if (first) length * 1.5f else length)),
                        strokeWidth = if (first) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(labelSize)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                if (!coverUrl.isNullOrBlank()) {
                    DotSwapArtwork(
                        url = coverUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        cell = 3.5.dp,
                    )
                } else {
                    Text(
                        text = "フ",
                        fontSize = glyphSize,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                )
            }
            Box(
                modifier = Modifier
                    .size(diameter * 0.042f)
                    .clip(CircleShape)
                    .background(background)
                    .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.sweepGradient(
                    0f to Color.Transparent,
                    0.06f to Color.White.copy(alpha = 0.13f),
                    0.14f to Color.Transparent,
                    0.5f to Color.Transparent,
                    0.56f to Color.White.copy(alpha = 0.09f),
                    0.64f to Color.Transparent,
                    1f to Color.Transparent,
                    center = center,
                ),
                radius = size.minDimension / 2f,
                center = center,
            )
        }
    }
}
