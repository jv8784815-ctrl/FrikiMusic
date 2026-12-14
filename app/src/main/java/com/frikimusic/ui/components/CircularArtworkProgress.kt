/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frikimusic.ui.theme.PlayerSliderStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

@Composable
fun CircularArtworkProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
    onSeekFinished: (() -> Unit)? = null,
    isPlaying: Boolean = false,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    strokeWidth: Dp = 5.dp,
    gap: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = safeProgress,
        animationSpec = tween(durationMillis = 220, easing = LinearEasing),
        label = "circularArtworkProgress",
    )

    val pulseTransition = rememberInfiniteTransition(label = "circularArtworkPulse")
     
     
    val pulseState: State<Float>? = if (isPlaying) {
        pulseTransition.animateFloat(
            initialValue = 0.8f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "circularArtworkPulseValue",
        )
    } else {
        null
    }

    Box(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onSeek != null) {
                        Modifier.pointerInput(onSeek, onSeekFinished) {
                            fun progressAt(position: Offset): Float {
                                val dx = position.x - size.width / 2f
                                val dy = position.y - size.height / 2f

                                var degrees = atan2(dy, dx) * 180f / PI.toFloat() + 90f
                                if (degrees < 0f) degrees += 360f
                                return (degrees / 360f).coerceIn(0f, 1f)
                            }
                            detectDragGestures(
                                onDragStart = { onSeek(progressAt(it)) },
                                onDragEnd = { onSeekFinished?.invoke() },
                                onDragCancel = { onSeekFinished?.invoke() },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onSeek(progressAt(change.position))
                                },
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                 
                .semantics {
                    contentDescription = "Progreso de la canción"
                    progressBarRangeInfo = ProgressBarRangeInfo(current = safeProgress, range = 0f..1f, steps = 19)
                    if (onSeek != null) {
                        setProgress { target ->
                            onSeek(target.coerceIn(0f, 1f))
                            onSeekFinished?.invoke()
                            true
                        }
                    }
                }
        ) {
            val headAlpha = pulseState?.value ?: 1f
            val strokePx = strokeWidth.toPx()
            val diameter = (size.minDimension - gap.toPx() - strokePx).coerceAtLeast(0f)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = inactiveColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val sweep = animatedProgress * 360f
            if (sweep > 0f) {
                drawArc(
                    color = activeColor.copy(alpha = activeColor.alpha * headAlpha),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Box(modifier = Modifier.padding((strokeWidth + gap) / 2)) {
            content()
        }
    }
}

@Composable
fun ArtworkProgressRing(
    style: PlayerSliderStyle,
    progress: Float,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
    onSeekFinished: (() -> Unit)? = null,
    isPlaying: Boolean = false,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    strokeWidth: Dp = 5.dp,
    gap: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    when (style) {
        PlayerSliderStyle.WAVY, PlayerSliderStyle.CIRCULAR -> CircularWavyArtworkProgress(
            progress = progress,
            modifier = modifier,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            strokeWidth = strokeWidth,
            gap = gap,
            content = content,
        )

        else -> CircularArtworkProgress(
            progress = progress,
            modifier = modifier,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            strokeWidth = strokeWidth,
            gap = gap,
            content = content,
        )
    }
}

private const val RingSegmentsPerWavelength = 10
private val RingTwoPi = (2 * Math.PI).toFloat()

@Composable
fun CircularWavyArtworkProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
    onSeekFinished: (() -> Unit)? = null,
    isPlaying: Boolean = false,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    strokeWidth: Dp = 5.dp,
    gap: Dp = 14.dp,
    wavePeriodMillis: Int = 4000,
    wavyTrack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = safeProgress,
        animationSpec = tween(durationMillis = 220, easing = LinearEasing),
        label = "circularWavyArtworkProgress",
    )

    val transition = rememberInfiniteTransition(label = "circularWavyArtworkPhase")
     
    val frozenPhase = remember { FloatArray(1) }
     
     
    val rawPhaseState: State<Float>? = if (isPlaying) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = wavePeriodMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "circularWavyArtworkPhaseValue",
        )
    } else {
        null
    }

    Box(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onSeek != null) {
                        Modifier.pointerInput(onSeek, onSeekFinished) {
                            fun progressAt(position: Offset): Float {
                                val dx = position.x - size.width / 2f
                                val dy = position.y - size.height / 2f
                                var degrees = atan2(dy, dx) * 180f / PI.toFloat() + 90f
                                if (degrees < 0f) degrees += 360f
                                return (degrees / 360f).coerceIn(0f, 1f)
                            }
                            detectDragGestures(
                                onDragStart = { onSeek(progressAt(it)) },
                                onDragEnd = { onSeekFinished?.invoke() },
                                onDragCancel = { onSeekFinished?.invoke() },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onSeek(progressAt(change.position))
                                },
                            )
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            val phase = rawPhaseState?.value?.also { frozenPhase[0] = it } ?: frozenPhase[0]
            val strokePx = strokeWidth.toPx()
            val diameter = (size.minDimension - gap.toPx() - strokePx).coerceAtLeast(0f)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            val ampPx = strokePx / 2f
            val wavelengthPx = strokePx * 6f
            val circumference = RingTwoPi * radius
            val wavesAroundRing = round(circumference / wavelengthPx).coerceAtLeast(1f)

            fun wavePath(endFraction: Float): Path {
                val sweepRad = endFraction * RingTwoPi
                val segments = ceil(RingSegmentsPerWavelength * wavesAroundRing * endFraction)
                    .toInt()
                    .coerceAtLeast(1)
                val path = Path()
                for (i in 0..segments) {
                    val t = i.toFloat() / segments
                    val angle = -PI.toFloat() / 2f + t * sweepRad
                    val angleFraction = t * endFraction
                    val r = radius + ampPx * sin(angleFraction * wavesAroundRing * RingTwoPi + phase * RingTwoPi)
                    val x = center.x + r * cos(angle)
                    val y = center.y + r * sin(angle)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                return path
            }

            val waveStroke = Stroke(
                width = strokePx,
                join = StrokeJoin.Round,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.cornerPathEffect(radius = wavelengthPx),
            )

            if (wavyTrack && radius > 0f) {
                drawPath(path = wavePath(1f), color = inactiveColor, style = waveStroke)
            } else {
                drawArc(
                    color = inactiveColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            if (animatedProgress > 0f && radius > 0f) {
                drawPath(path = wavePath(animatedProgress), color = activeColor, style = waveStroke)
            }
        }

        Box(modifier = Modifier.padding((strokeWidth + gap) / 2)) {
            content()
        }
    }
}
