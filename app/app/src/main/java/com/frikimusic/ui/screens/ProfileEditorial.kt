package com.frikimusic.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ProfileHairline(modifier: Modifier = Modifier, alpha: Float = 0.10f) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = alpha)))
}

/**
 * La foto de perfil como etiqueta de un disco: surcos finos alrededor, un reflejo que da vueltas muy despacio
 * y un aro del color de acento.
 */
@Composable
internal fun ProfileDisc(
    accent: Color,
    diameter: Dp,
    modifier: Modifier = Modifier,
    avatar: @Composable (Dp) -> Unit,
) {
    val spin = rememberInfiniteTransition(label = "profileDisc")
    val sheen = spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "profileSheen",
    )
    val label = diameter * 0.46f
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(0f to Color(0xFF17171B), 1f to Color(0xFF08080A), center = c, radius = r),
                radius = r,
                center = c,
            )
            var rr = r * 0.97f
            var i = 0
            while (rr > r * 0.58f) {
                val strong = i % 12 == 0
                val alpha = 0.035f + 0.03f * ((i * 7) % 5) / 4f
                drawCircle(
                    color = if (strong) accent.copy(alpha = 0.38f) else Color.White.copy(alpha = alpha),
                    radius = rr,
                    center = c,
                    style = Stroke(0.8.dp.toPx()),
                )
                rr -= 2.1.dp.toPx()
                i++
            }
            rotate(sheen.value, pivot = c) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.10f to Color.White.copy(alpha = 0.10f),
                        0.20f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.60f to Color.White.copy(alpha = 0.10f),
                        0.70f to Color.Transparent,
                        1f to Color.Transparent,
                        center = c,
                    ),
                    radius = r,
                    center = c,
                )
            }
            drawCircle(Color.White.copy(alpha = 0.12f), radius = r - 0.5.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
        }
        Box(
            Modifier
                .size(label)
                .clip(CircleShape)
                .border(3.dp, accent, CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) { avatar(label - 14.dp) }
    }
}

/** Fila de cifras separadas por filetes; los números suben al aparecer. */
@Composable
internal fun ProfileStatsRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.fillMaxWidth().padding(horizontal = StatsEdge)) {
        ProfileHairline()
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            stats.forEachIndexed { index, (value, label) ->
                if (index > 0) Box(Modifier.fillMaxHeight().width(1.dp).background(ink.copy(alpha = 0.10f)))
                Column(
                    Modifier.weight(1f).padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val number = value.toLongOrNull()
                    if (number != null) {
                        CountUp(number, fontSize = 30.sp, color = ink)
                    } else {
                        Text(value, fontSize = 30.sp, fontWeight = FontWeight.Light, color = ink, maxLines = 1)
                    }
                    Text(label, fontSize = 11.5.sp, color = ink.copy(alpha = 0.58f), maxLines = 1)
                }
            }
        }
        ProfileHairline()
    }
}

@Composable
internal fun ProfileTopRow(
    rank: Int,
    title: String,
    artist: String,
    plays: Int?,
    accent: Color,
    art: @Composable () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = StatsEdge, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "0$rank",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = if (rank == 1) accent else ink.copy(alpha = 0.34f),
                modifier = Modifier.width(30.dp),
            )
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(6.dp))) { art() }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(artist, fontSize = 12.5.sp, color = ink.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (plays != null) {
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    CountUp(plays.toLong(), fontSize = 24.sp, color = if (rank == 1) accent else ink)
                    Text(if (plays == 1) "vez" else "veces", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                }
            }
        }
        ProfileHairline(Modifier.padding(start = StatsEdge + 44.dp, end = StatsEdge), alpha = 0.07f)
    }
}

/** Funda de disco con el vinilo asomando por la derecha. */
@Composable
internal fun ProfileSleeve(
    title: String,
    artist: String,
    accent: Color,
    modifier: Modifier = Modifier,
    cover: Dp = 128.dp,
    peek: Dp = 30.dp,
    art: @Composable () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.width(cover + peek)) {
        Box(Modifier.width(cover + peek).height(cover)) {
            Canvas(Modifier.align(Alignment.CenterEnd).size(cover * 0.94f)) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color(0xFF0B0B0E), radius = r, center = c)
                var rr = r * 0.95f
                var i = 0
                while (rr > r * 0.40f) {
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 6 == 0) 0.10f else 0.04f),
                        radius = rr,
                        center = c,
                        style = Stroke(0.7.dp.toPx()),
                    )
                    rr -= 2.4.dp.toPx()
                    i++
                }
                drawCircle(accent, radius = r * 0.26f, center = c)
                drawCircle(Color(0xFF0B0B0E), radius = r * 0.04f, center = c)
            }
            Box(Modifier.size(cover).clip(RoundedCornerShape(6.dp))) { art() }
        }
        Spacer(Modifier.height(8.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(cover))
        Text(artist, fontSize = 12.sp, color = ink.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(cover))
    }
}
