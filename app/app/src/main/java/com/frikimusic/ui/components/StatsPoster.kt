package com.frikimusic.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt

private val PosterInk = Color(0xFF08080A)
private const val PosterCols = 40
private const val PosterRows = 28
private val PosterDotArea = 224.dp
private val PosterTicks = floatArrayOf(0.40f, 0.70f, 0.50f, 1.00f, 0.60f, 0.80f, 0.35f, 0.90f, 0.55f, 0.75f, 0.45f, 0.65f, 0.30f, 0.50f)

/**
 * Marco común de las fichas para compartir: la portada convertida en puntos que se deshacen
 * hacia el negro, con el contenido editorial debajo. Pinta con Canvas, así la captura sale exacta.
 */
@Composable
internal fun StatsPosterFrame(
    accent: Color,
    coverUrl: String?,
    leftTag: String,
    rightTag: String,
    onReady: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    var field by remember(coverUrl) { mutableStateOf<DotField?>(null) }
    LaunchedEffect(coverUrl) {
        field = if (coverUrl.isNullOrBlank()) null else loadDotField(context, coverUrl, PosterCols, PosterRows, false, 0.5f, 0f)
        onReady()
    }
    Box(
        modifier = modifier
            .width(320.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PosterInk)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(10.dp)),
    ) {
        Canvas(Modifier.fillMaxWidth().height(PosterDotArea)) {
            val cellX = size.width / PosterCols
            val cellY = size.height / PosterRows
            val maxR = minOf(cellX, cellY) * 0.52f
            val f = field
            for (row in 0 until PosterRows) {
                val y = (row + 0.5f) * cellY
                val v = y / size.height
                // Los puntos se apagan hacia abajo hasta fundirse con el negro de la ficha.
                val fade = 1f - dotSmooth(((v - 0.50f) / 0.50f).coerceIn(0f, 1f))
                if (fade <= 0.01f) continue
                for (col in 0 until PosterCols) {
                    val x = (col + 0.5f) * cellX
                    if (f != null) {
                        val i = row * f.cols + col
                        val tone = f.tone[i]
                        val r = maxR * sqrt(tone) * (0.55f + 0.45f * fade)
                        if (r < 0.35f) continue
                        drawCircle(
                            Color(dotMixArgb(f.ink[i], 0xFFFFFFFF.toInt(), 0.10f)).copy(alpha = fade),
                            r,
                            Offset(x, y),
                        )
                    } else {
                        // Sin portada: una trama de acento que se desvanece igual.
                        val wave = 0.5f + 0.5f * kotlin.math.sin((col * 0.55f) + (row * 0.35f))
                        drawCircle(accent.copy(alpha = fade * 0.9f), maxR * (0.25f + 0.55f * wave) * fade, Offset(x, y))
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent)),
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("FRIKIMUSIC", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, color = Color.White.copy(alpha = 0.78f))
            Spacer(Modifier.weight(1f))
            Text(rightTag, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 156.dp, bottom = 20.dp),
            content = {
                content()
                Spacer(Modifier.height(16.dp))
                PosterFooter(accent, leftTag)
            },
        )
    }
}

@Composable
internal fun PosterHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
}

@Composable
internal fun PosterHero(hours: Long, minutes: Long, label: String) {
    val unit = SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Light, letterSpacing = 0.sp, color = Color.White.copy(alpha = 0.55f))
    Text(
        text = buildAnnotatedString {
            if (hours > 0) {
                append(hours.toString())
                withStyle(unit) { append("h ") }
                append(if (minutes < 10) "0$minutes" else minutes.toString())
            } else {
                append(minutes.toString())
            }
            withStyle(unit) { append("m") }
        },
        maxLines = 1,
        style = TextStyle(fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.Light, letterSpacing = (-2.5).sp, fontFeatureSettings = "tnum", color = Color.White),
    )
    Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun PosterCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 12.dp)) {
        Text(
            value,
            maxLines = 1,
            style = TextStyle(fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, fontFeatureSettings = "tnum", color = Color.White),
        )
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.58f), maxLines = 1)
    }
}

@Composable
internal fun PosterGridRow(leftValue: String, leftLabel: String, rightValue: String, rightLabel: String) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        PosterCell(leftValue, leftLabel, Modifier.weight(1f))
        Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = 0.14f)))
        PosterCell(rightValue, rightLabel, Modifier.weight(1f).padding(start = 16.dp))
    }
}

@Composable
internal fun PosterLine(tag: String, value: String, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tag, fontSize = 9.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp, color = accent, modifier = Modifier.width(68.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PosterFooter(accent: Color, leftTag: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(leftTag, fontSize = 10.sp, letterSpacing = 1.sp, color = Color.White.copy(alpha = 0.5f))
        Canvas(Modifier.width(98.dp).height(20.dp)) {
            val step = size.width / PosterTicks.size
            PosterTicks.forEachIndexed { i, h ->
                val x = step * i + step / 2f
                drawLine(
                    color = if (i == 3) accent else Color.White.copy(alpha = 0.34f),
                    start = Offset(x, size.height),
                    end = Offset(x, size.height * (1f - h)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
