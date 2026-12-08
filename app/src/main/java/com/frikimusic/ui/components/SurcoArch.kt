package com.frikimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val ArchRings = 4
private val ArchRingGap = 11.dp
private val ArchShape = RoundedCornerShape(
    topStart = CornerSize(50),
    topEnd = CornerSize(50),
    bottomEnd = CornerSize(6.dp),
    bottomStart = CornerSize(6.dp),
)

private fun DrawScope.archPath(inset: Float, width: Float, height: Float): Path {
    val left = -inset
    val right = width + inset
    val top = -inset
    val radius = (right - left) / 2f
    return Path().apply {
        moveTo(left, height + inset)
        lineTo(left, top + radius)
        arcTo(Rect(left, top, right, top + radius * 2f), 180f, 180f, false)
        lineTo(right, height + inset)
    }
}

@Composable
fun SurcoArch(
    width: Dp,
    height: Dp,
    coverUrl: String?,
    accent: Color,
    playing: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
) {
    val pad = ArchRingGap * ArchRings
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            phase.floatValue = (phase.floatValue + dt / 3.4f) % 1f
        }
    }
    Box(
        modifier = modifier
            .size(width + pad * 2, height + pad)
            .tapGestures(onClick, onDoubleClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = ArchRingGap.toPx()
            val padPx = gap * ArchRings
            val archW = size.width - padPx * 2f
            val archH = size.height - padPx
            translate(padPx, padPx) {
                for (i in 1..ArchRings) {
                    val wave = if (playing) 0.55f + 0.45f * sin(2.0 * PI * (phase.floatValue - i * 0.16f)).toFloat() else 0.7f
                    val base = 0.34f / i
                    drawPath(
                        path = archPath(gap * i, archW, archH),
                        color = (if (i == 1) accent else Color.White).copy(alpha = (base * wave).coerceIn(0f, 1f)),
                        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width, height)
                .clip(ArchShape)
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), ArchShape),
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
    }
}
