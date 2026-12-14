/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class TurntableGeometry(size: Size) {
    val radius = size.width * 0.36f
    val center = Offset(size.width * 0.40f, size.height * 0.55f)
    val pivot = Offset(size.width * 0.90f, size.height * 0.10f)
    private val target = Offset(center.x + radius * 0.20f, center.y - radius * 0.50f)
    val armLength = hypot(target.x - pivot.x, target.y - pivot.y)
    val playDeg = Math.toDegrees(atan2(target.y - pivot.y, target.x - pivot.x).toDouble()).toFloat()
    val restDeg = playDeg - 58f
}

@Composable
fun VinylRecord(
    diameter: Dp,
    rotation: () -> Float,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.primary,
    labelAccent: Color = MaterialTheme.colorScheme.tertiary,
    showSheen: Boolean = true,
) {
    val glyphSize = with(LocalDensity.current) { (diameter * 0.095f).toSp() }
    Box(modifier = modifier.size(diameter), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation() },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension / 2f
                val c = this.center
                drawCircle(color = Color(0xFF07080B), radius = r, center = c)
                for (i in 0 until 16) {
                    val grooveAlpha = if (i % 5 == 0) 0.02f else 0.06f
                    drawCircle(
                        color = Color.White.copy(alpha = grooveAlpha),
                        radius = r * (0.42f + i * 0.036f),
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = r - 0.75.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                val labelRadius = r * 0.34f
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(labelColor, labelAccent, labelColor, labelAccent, labelColor),
                        center = c,
                    ),
                    radius = labelRadius,
                    center = c,
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.22f),
                    radius = labelRadius,
                    center = c,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(color = Color(0xFF05070B), radius = r * 0.05f, center = c)
            }
            Text(
                text = "フ",
                fontSize = glyphSize,
                fontWeight = FontWeight.Black,
                color = Color.White,
                modifier = Modifier.offset(y = diameter * 0.065f),
            )
        }
        if (showSheen) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.07f to Color.White.copy(alpha = 0.15f),
                        0.15f to Color.Transparent,
                        0.5f to Color.Transparent,
                        0.57f to Color.White.copy(alpha = 0.10f),
                        0.65f to Color.Transparent,
                        1f to Color.Transparent,
                        center = this.center,
                    ),
                    radius = this.size.minDimension / 2f,
                )
            }
        }
    }
}

@Composable
fun VinylTurntableIntro(
    modifier: Modifier = Modifier,
    sceneSize: Dp = 320.dp,
    onLanded: () -> Unit = {},
) {
    val primary = MaterialTheme.colorScheme.primary
    val enter = remember { Animatable(0f) }
    val armProgress = remember { Animatable(0f) }
    val settle = remember { Animatable(0f) }
    val speed = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    var angle by remember { mutableFloatStateOf(0f) }
    val currentOnLanded by rememberUpdatedState(onLanded)

    LaunchedEffect(Unit) {
        launch {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        angle = (angle + (now - last) / 1_000_000_000f * 200f * speed.value) % 360f
                    }
                    last = now
                }
            }
        }
        delay(200)
        launch { enter.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)) }
        delay(750)
        armProgress.animateTo(1f, tween(durationMillis = 1300, easing = FastOutSlowInEasing))
        settle.snapTo(2.5f)
        launch { settle.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 380f)) }
        launch { glow.animateTo(1f, tween(durationMillis = 900)) }
        launch { speed.animateTo(1f, tween(durationMillis = 1500, easing = FastOutSlowInEasing)) }
        currentOnLanded()
    }

    Box(modifier = modifier.size(sceneSize)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val g = TurntableGeometry(size)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.34f * glow.value), Color.Transparent),
                    center = g.center,
                    radius = g.radius * 1.9f,
                ),
                radius = g.radius * 1.9f,
                center = g.center,
            )
            drawCircle(
                color = Color(0xFF11151D),
                radius = g.radius * 1.08f * enter.value,
                center = g.center,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = g.radius * 1.08f * enter.value,
                center = g.center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(color = Color(0xFF151A24), radius = size.width * 0.075f, center = g.pivot)
        }

        VinylRecord(
            diameter = sceneSize * 0.72f,
            rotation = { angle },
            modifier = Modifier
                .offset(x = sceneSize * 0.04f, y = sceneSize * 0.19f)
                .graphicsLayer {
                    val e = enter.value
                    scaleX = 0.6f + 0.4f * e
                    scaleY = 0.6f + 0.4f * e
                    alpha = e.coerceIn(0f, 1f)
                },
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val g = TurntableGeometry(size)
            val progress = armProgress.value
            val deg = lerp(g.restDeg, g.playDeg, progress) + settle.value
            val rad = Math.toRadians(deg.toDouble())
            val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
            val tip = g.pivot + dir * g.armLength
            val back = g.pivot - dir * (size.width * 0.13f)
            val weight = g.pivot - dir * (size.width * 0.09f)
            val lift = 1f - progress.coerceIn(0f, 1f)
            val shadowShift = Offset(3.dp.toPx() + 10.dp.toPx() * lift, 5.dp.toPx() + 14.dp.toPx() * lift)

            drawLine(
                color = Color.Black.copy(alpha = 0.35f),
                start = back + shadowShift,
                end = tip + shadowShift,
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFF8E96A8),
                start = back,
                end = tip,
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFE6EBF5),
                start = back,
                end = tip,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFF2B3140),
                start = weight,
                end = back,
                strokeWidth = 16.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(color = Color(0xFF1B2130), radius = 15.dp.toPx(), center = g.pivot)
            drawCircle(color = Color(0xFFC9D1E2), radius = 6.dp.toPx(), center = g.pivot)
            drawCircle(color = Color(0xFF1B2130), radius = 2.dp.toPx(), center = g.pivot)

            rotate(degrees = deg, pivot = tip) {
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(tip.x - 16.dp.toPx(), tip.y - 7.dp.toPx()),
                    size = Size(20.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = tip)
        }
    }
}
