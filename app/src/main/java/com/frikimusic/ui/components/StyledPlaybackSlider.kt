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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frikimusic.ui.theme.PlayerSliderStyle
import kotlin.math.ceil
import kotlin.math.sin

@Composable
fun StyledPlaybackSlider(
    style: PlayerSliderStyle,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.26f),
    isPlaying: Boolean = false,
) {
    val safeValue = value.coerceIn(0f, 1f)

     
     
     
    val seekModifier = modifier.semantics {
        contentDescription = "Progreso de la canción"
        if (style != PlayerSliderStyle.STANDARD) {
            progressBarRangeInfo = ProgressBarRangeInfo(current = safeValue, range = 0f..1f, steps = 19)
            setProgress { target ->
                onValueChange(target.coerceIn(0f, 1f))
                onValueChangeFinished?.invoke()
                true
            }
        }
    }

    when (style) {
        PlayerSliderStyle.STANDARD -> {
            Slider(
                value = safeValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                modifier = seekModifier,
                colors = SliderDefaults.colors(
                    thumbColor = activeColor,
                    activeTrackColor = activeColor,
                    inactiveTrackColor = inactiveColor,
                ),
            )
        }

        PlayerSliderStyle.WAVY -> WaveTrackSlider(
            value = safeValue,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            isPlaying = isPlaying,
            thumbStyle = WaveThumbStyle.None,

            strokeWidth = 7.dp,
            amplitude = 3.5.dp,
            wavelength = 42.dp,
            modifier = seekModifier,
        )

        PlayerSliderStyle.CIRCULAR -> {

            WaveTrackSlider(
                value = safeValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                isPlaying = isPlaying,
                thumbStyle = WaveThumbStyle.Bar,

                strokeWidth = 7.dp,
                amplitude = 3.5.dp,
                wavelength = 42.dp,
                modifier = seekModifier,
            )
        }

        PlayerSliderStyle.THICK -> FlatTrackSlider(
            value = safeValue,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            trackHeight = 12.dp,
            modifier = seekModifier,
        )

        PlayerSliderStyle.SIMPLE -> FlatTrackSlider(
            value = safeValue,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            trackHeight = 3.dp,
            modifier = seekModifier,
        )
    }
}

@Composable
private fun FlatTrackSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    activeColor: Color,
    inactiveColor: Color,
    trackHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .seekable(onValueChange, onValueChangeFinished)
    ) {
        val strokePx = trackHeight.toPx()
        val midY = size.height / 2f
        val activeWidth = size.width * value

        drawLine(
            color = inactiveColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        if (activeWidth > 0f) {
            drawLine(
                color = activeColor,
                start = Offset(0f, midY),
                end = Offset(activeWidth, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

private const val SegmentsPerWavelength = 10
private val TwoPi = (2 * Math.PI).toFloat()

private enum class WaveThumbStyle { None, Bar }

@Composable
private fun WaveTrackSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    activeColor: Color,
    inactiveColor: Color,
    isPlaying: Boolean,
    thumbStyle: WaveThumbStyle,
    strokeWidth: Dp,
    amplitude: Dp,
    wavelength: Dp,
    modifier: Modifier = Modifier,
    wavePeriodMillis: Int = 4000,
) {
    var isDragging by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "playerSliderWaveProgress")
     
     
    val frozenProgress = remember { FloatArray(1) }
     
     
     
     
    val rawProgressState: State<Float>? = if (isPlaying) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = wavePeriodMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "playerSliderWaveProgressValue",
        )
    } else {
        null
    }

    val animatedAmplitude by animateDpAsState(
        targetValue = if (isDragging) 0.dp else amplitude,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "playerSliderWaveAmplitude",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .seekable(
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                onDraggingChange = { isDragging = it },
            )
    ) {
        val progress = rawProgressState?.value?.also { frozenProgress[0] = it } ?: frozenProgress[0]
        val strokePx = strokeWidth.toPx()
        val inactiveStrokePx = strokePx * 0.5f
        val ampPx = animatedAmplitude.toPx()
        val wavelengthPx = wavelength.toPx()
        val midY = size.height / 2f
        val activeWidth = size.width * value

        drawLine(
            color = inactiveColor,
            start = Offset(activeWidth, midY),
            end = Offset(size.width, midY),
            strokeWidth = inactiveStrokePx,
            cap = StrokeCap.Round,
        )

        if (activeWidth > 0f) {
            val waveStart = strokePx / 2f
            val waveEnd = (activeWidth - strokePx / 2f).coerceAtLeast(waveStart)
            val segmentWidth = wavelengthPx / SegmentsPerWavelength
            val numOfPoints = ceil((waveEnd - waveStart) / segmentWidth).toInt() + 1

            val path = Path()
            var pointX = waveStart
            for (point in 0 until numOfPoints) {
                val proportionOfWavelength = (pointX - waveStart) / wavelengthPx
                val radiansX = proportionOfWavelength * TwoPi + TwoPi * progress
                val y = midY + ampPx * sin(radiansX)
                if (point == 0) path.moveTo(pointX, y) else path.lineTo(pointX, y)
                pointX = (pointX + segmentWidth).coerceAtMost(waveEnd)
            }

            clipRect(right = activeWidth) {
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(
                        width = strokePx,
                        join = StrokeJoin.Round,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.cornerPathEffect(radius = wavelengthPx),
                    ),
                )
            }
        }

        when (thumbStyle) {
            WaveThumbStyle.None -> Unit

            WaveThumbStyle.Bar -> {
                val barWidth = strokePx.coerceAtLeast(4.dp.toPx())
                val barHeight = (strokePx * 4f).coerceAtLeast(16.dp.toPx())
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(activeWidth - barWidth / 2f, midY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f),
                )
            }
        }
    }
}

private fun Modifier.seekable(
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    onDraggingChange: (Boolean) -> Unit = {},
): Modifier = pointerInput(onValueChange, onValueChangeFinished) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val width = size.width.toFloat().coerceAtLeast(1f)
        onDraggingChange(true)
        onValueChange((down.position.x / width).coerceIn(0f, 1f))
        var pointerId = down.id
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId }
                ?: event.changes.firstOrNull { it.pressed }
                ?: break
            pointerId = change.id
            if (!change.pressed) {
                change.consume()
                break
            }
            change.consume()
            onValueChange((change.position.x / width).coerceIn(0f, 1f))
        }
        onDraggingChange(false)
        onValueChangeFinished?.invoke()
    }
}
