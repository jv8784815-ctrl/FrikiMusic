package com.frikimusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

private const val SpectrumBars = 9
private const val SpectrumMaxFraction = 0.88f
private const val SpectrumTallest = 3
private val SpectrumGap = 5.dp
private val SpectrumEnvelope = floatArrayOf(0.50f, 0.66f, 0.84f, 1.00f, 0.90f, 0.72f, 0.80f, 0.58f, 0.42f)
private val SpectrumRate = intArrayOf(1, 2, 1, 3, 2, 1, 3, 2, 1)

// Altura relativa (0..1) de cada columna. Con la música parada queda una silueta fija;
// al sonar, cada columna respira a su propio ritmo. Los ritmos son enteros para que el bucle no dé saltos.
private fun spectrumFraction(i: Int, phase: Float, amp: Float, lag: Float = 0f): Float {
    val wave = sin(2.0 * PI * ((phase - lag) * SpectrumRate[i] + i * 0.37)).toFloat()
    return SpectrumEnvelope[i] * (0.80f + 0.20f * amp * wave)
}

/**
 * Tercer diseño de la cabecera: la portada cortada en columnas, como un ecualizador.
 * Cada columna enseña el trozo de portada que le toca y sube y baja con la música.
 */
@Composable
fun SurcoSpectrum(
    width: Dp,
    height: Dp,
    coverUrl: String?,
    accent: Color,
    playing: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
) {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            phase.floatValue = (phase.floatValue + dt / 2.6f) % 1f
        }
    }
    val amp = animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(700),
        label = "spectrumAmp",
    )
    Box(
        modifier = modifier
            .size(width, height)
            .tapGestures(onClick, onDoubleClick),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val gap = SpectrumGap.toPx()
                    val barW = (size.width - gap * (SpectrumBars - 1)) / SpectrumBars
                    val head = CornerRadius(barW / 2f)
                    val foot = CornerRadius(3.dp.toPx())
                    val path = Path()
                    for (i in 0 until SpectrumBars) {
                        val barH = size.height * SpectrumMaxFraction * spectrumFraction(i, phase.floatValue, amp.value)
                        val left = i * (barW + gap)
                        path.addRoundRect(
                            RoundRect(left, size.height - barH, left + barW, size.height, head, head, foot, foot),
                        )
                    }
                    clipPath(path) { this@drawWithContent.drawContent() }
                }
                .background(accent.copy(alpha = 0.18f)),
        ) {
            if (!coverUrl.isNullOrBlank()) {
                DotSwapArtwork(
                    url = coverUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    cell = 4.dp,
                )
            }
        }
        // Marcas de pico flotando sobre cada columna, como en un analizador de espectro.
        Canvas(Modifier.fillMaxSize()) {
            val gap = SpectrumGap.toPx()
            val barW = (size.width - gap * (SpectrumBars - 1)) / SpectrumBars
            val lift = 9.dp.toPx()
            for (i in 0 until SpectrumBars) {
                val now = spectrumFraction(i, phase.floatValue, amp.value)
                val before = spectrumFraction(i, phase.floatValue, amp.value, lag = 0.10f)
                val y = size.height - size.height * SpectrumMaxFraction * max(now, before) - lift
                val left = i * (barW + gap)
                drawLine(
                    color = if (i == SpectrumTallest) accent else Color.White.copy(alpha = 0.45f),
                    start = Offset(left + barW * 0.15f, y),
                    end = Offset(left + barW * 0.85f, y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
