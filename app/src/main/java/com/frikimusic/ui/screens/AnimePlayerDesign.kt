/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.player.RepeatMode
import com.frikimusic.ui.components.MixingIndicator
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.theme.CutieheartFontFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private val AnimeInk = Color(0xFF09070C)
private val AnimeInkSoft = Color(0xFF140E18)
private val AnimeGlass = Color(0xFF241A28)
private val AnimeMauve = Color(0xFF5B3A5E)
private val AnimeOrchid = Color(0xFFB77AB5)
private val AnimeSakura = Color(0xFFF2A2E6)
private val AnimeSakuraBright = Color(0xFFFFD2F6)

private data class AnimeOrbit(
    val tilt: Float,
    val rxFactor: Float,
    val ryFactor: Float,
    val frontAlpha: Float,
)

private val AnimeOrbits = listOf(
    AnimeOrbit(tilt = -20f, rxFactor = 0.71f, ryFactor = 0.28f, frontAlpha = 0.95f),
    AnimeOrbit(tilt = 23f, rxFactor = 0.60f, ryFactor = 0.46f, frontAlpha = 0.55f),
)

private val AnimeDiamondShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(animeDiamondPath(size))
}

private val AnimeFlowerShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(animeFlowerPath(size))
}

private fun animeDiamondPath(size: Size): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val exponent = 1.3f
    val steps = 96
    val path = Path()
    for (i in 0..steps) {
        val t = (2.0 * PI * i / steps).toFloat()
        val c = cos(t)
        val s = sin(t)
        val denominator = (abs(c).pow(exponent) + abs(s).pow(exponent)).pow(1f / exponent)
        val x = cx + cx * c / denominator
        val y = cy + cy * s / denominator
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun animeFlowerPath(size: Size): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val base = min(cx, cy)
    val steps = 180
    val path = Path()
    for (i in 0..steps) {
        val t = (2.0 * PI * i / steps).toFloat()
        val radius = base * (0.80f + 0.20f * abs(cos(3f * (t + (PI / 2.0).toFloat()))))
        val x = cx + radius * cos(t)
        val y = cy + radius * sin(t)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun animePetalPath(radius: Float): Path = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-0.55f * radius, -0.25f * radius, -0.52f * radius, -0.95f * radius, -0.13f * radius, -radius)
    lineTo(0f, -0.84f * radius)
    lineTo(0.13f * radius, -radius)
    cubicTo(0.52f * radius, -0.95f * radius, 0.55f * radius, -0.25f * radius, 0f, 0f)
    close()
}

private fun DrawScope.animeGlow(center: Offset, radius: Float, color: Color, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.animeSparkle(center: Offset, radius: Float, color: Color, stretch: Float = 1f) {
    val ry = radius * stretch
    val k = radius * 0.16f
    val ky = ry * 0.16f
    val path = Path().apply {
        moveTo(center.x, center.y - ry)
        quadraticBezierTo(center.x + k, center.y - ky, center.x + radius, center.y)
        quadraticBezierTo(center.x + k, center.y + ky, center.x, center.y + ry)
        quadraticBezierTo(center.x - k, center.y + ky, center.x - radius, center.y)
        quadraticBezierTo(center.x - k, center.y - ky, center.x, center.y - ry)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.animeSakura(center: Offset, radius: Float, rotation: Float, fill: Color, vein: Color) {
    val petal = animePetalPath(radius)
    val veinWidth = max(1f, radius * 0.025f)
    translate(center.x, center.y) {
        rotate(rotation, pivot = Offset.Zero) {
            for (i in 0 until 5) {
                rotate(72f * i, pivot = Offset.Zero) {
                    drawPath(petal, fill)
                    drawLine(vein, Offset.Zero, Offset(0f, -radius * 0.62f), strokeWidth = veinWidth, cap = StrokeCap.Round)
                }
            }
            drawCircle(vein, radius * 0.07f, Offset.Zero)
        }
    }
}

private fun DrawScope.animeOrbits(center: Offset, sidePx: Float, front: Boolean) {
    val strokeWidth = 1.3.dp.toPx()
    AnimeOrbits.forEach { orbit ->
        val rx = sidePx * orbit.rxFactor
        val ry = sidePx * orbit.ryFactor
        rotate(orbit.tilt, pivot = center) {
            drawArc(
                color = AnimeSakura.copy(alpha = if (front) orbit.frontAlpha else 0.5f),
                startAngle = if (front) 0f else 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun Modifier.animePress(label: String, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, tween(110), label = "animePress")
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .semantics {
            contentDescription = label
            role = Role.Button
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

@Composable
internal fun AnimePlayerDesign(
    song: Song,
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    progress: Long,
    duration: Long,
    isLiked: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    hasNext: Boolean,
    hasPrevious: Boolean,
    lyrics: List<LyricsLine>,
    currentLyricIndex: Int,
    isLoadingLyrics: Boolean,
    onBack: () -> Unit,
    onOutputClick: () -> Unit,
    onOptionsClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onQueueClick: () -> Unit,
    onLyricsClick: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(AnimeInk)) {
        AnimeBackdrop()
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AnimeTopBar(onBack = onBack, onOutputClick = onOutputClick, onOptionsClick = onOptionsClick)
            AnimeArtworkStage(
                song = song,
                isPlaying = isPlaying,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 30.dp, end = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontFamily = CutieheartFontFamily,
                        fontSize = 30.sp,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = song.artist,
                        color = AnimeOrchid,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Quitar de favoritos" else "Añadir a favoritos",
                        tint = AnimeSakura,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AnimeSeekBar(
                progress = progress,
                duration = duration,
                onSeek = onSeek,
                modifier = Modifier.padding(horizontal = 18.dp),
            )
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(animeTime(progress), color = AnimeOrchid, fontSize = 13.sp)
                    Text(animeTime(duration), color = AnimeOrchid, fontSize = 13.sp)
                }
                MixingIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = AnimeSakura,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimeDiamondButton(
                    icon = Icons.Rounded.Shuffle,
                    label = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                    size = 48.dp,
                    active = isShuffled,
                    onClick = onToggleShuffle,
                )
                AnimeDiamondButton(
                    icon = Icons.Rounded.SkipPrevious,
                    label = "Anterior",
                    size = 56.dp,
                    enabled = hasPrevious,
                    onClick = onSkipPrevious,
                )
                AnimePlayButton(
                    isPlaying = isPlaying,
                    isLoading = isLoadingPlayback,
                    onClick = onPlayPause,
                )
                AnimeDiamondButton(
                    icon = Icons.Rounded.SkipNext,
                    label = "Siguiente",
                    size = 56.dp,
                    enabled = hasNext,
                    onClick = onSkipNext,
                )
                AnimeDiamondButton(
                    icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    label = when (repeatMode) {
                        RepeatMode.OFF -> "Repetir desactivado"
                        RepeatMode.ALL -> "Repetir todas"
                        RepeatMode.ONE -> "Repetir una"
                    },
                    size = 48.dp,
                    active = repeatMode != RepeatMode.OFF,
                    onClick = onToggleRepeat,
                )
            }
            Spacer(Modifier.height(20.dp))
            AnimeLyricsPill(
                lyrics = lyrics,
                currentIndex = currentLyricIndex,
                isLoading = isLoadingLyrics,
                isPlaying = isPlaying,
                onClick = onLyricsClick,
            )
            Spacer(Modifier.height(14.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimeQueueButton(onClick = onQueueClick)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AnimeBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                0f to AnimeInk,
                0.72f to AnimeInk,
                1f to Color(0xFF1E1024),
            ),
        )
        animeGlow(Offset(w * 0.5f, h * 0.42f), w * 0.95f, AnimeSakura, 0.06f)
        animeSakura(
            center = Offset(w * 0.80f, h * 0.075f),
            radius = w * 0.21f,
            rotation = 18f,
            fill = AnimeMauve.copy(alpha = 0.5f),
            vein = AnimeInk.copy(alpha = 0.7f),
        )
        animeSakura(
            center = Offset(w * 0.03f, h * 0.955f),
            radius = w * 0.25f,
            rotation = -12f,
            fill = AnimeMauve.copy(alpha = 0.55f),
            vein = AnimeInk.copy(alpha = 0.7f),
        )
        val hairline = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
        drawPath(
            path = Path().apply {
                moveTo(w * 0.42f, 0f)
                cubicTo(w * 0.50f, h * 0.10f, w * 0.80f, h * 0.14f, w * 1.02f, h * 0.22f)
            },
            color = AnimeSakura.copy(alpha = 0.5f),
            style = hairline,
        )
        drawPath(
            path = Path().apply {
                moveTo(w * 0.46f, 0f)
                cubicTo(w * 0.54f, h * 0.15f, w * 0.86f, h * 0.20f, w * 1.02f, h * 0.31f)
            },
            color = AnimeSakura.copy(alpha = 0.3f),
            style = hairline,
        )
        drawPath(
            path = Path().apply {
                moveTo(w, h * 0.66f)
                cubicTo(w * 0.96f, h * 0.86f, w * 0.82f, h * 0.97f, w * 0.45f, h)
                lineTo(w, h)
                close()
            },
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, AnimeOrchid.copy(alpha = 0.22f)),
                start = Offset(w * 0.5f, h * 0.7f),
                end = Offset(w, h),
            ),
        )
        drawPath(
            path = Path().apply {
                moveTo(w * 1.02f, h * 0.62f)
                cubicTo(w * 0.94f, h * 0.80f, w * 0.80f, h * 0.93f, w * 0.40f, h * 0.985f)
            },
            color = AnimeSakura.copy(alpha = 0.4f),
            style = hairline,
        )
        animeSparkle(Offset(w * 0.42f, h * 0.085f), 10.dp.toPx(), AnimeSakura)
        animeSparkle(Offset(w * 0.08f, h * 0.18f), 3.dp.toPx(), AnimeSakura.copy(alpha = 0.6f))
        animeSparkle(Offset(w * 0.32f, h * 0.94f), 9.dp.toPx(), AnimeSakura.copy(alpha = 0.55f))
        animeSparkle(Offset(w * 0.89f, h * 0.915f), 9.dp.toPx(), AnimeSakura.copy(alpha = 0.7f))
    }
}

@Composable
private fun AnimeTopBar(onBack: () -> Unit, onOutputClick: () -> Unit, onOptionsClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimeGlassButton(Icons.Rounded.KeyboardArrowDown, "Cerrar reproductor", 56.dp, onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimeGlassButton(Icons.Rounded.Cast, "Salida de audio", 52.dp, onOutputClick)
            AnimeGlassButton(Icons.Rounded.MoreVert, "Más opciones", 46.dp, onOptionsClick)
        }
    }
}

@Composable
private fun AnimeGlassButton(icon: ImageVector, label: String, width: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .animePress(label, onClick)
            .width(width)
            .height(42.dp)
            .clip(shape)
            .background(AnimeGlass.copy(alpha = 0.6f))
            .border(1.dp, AnimeSakura.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = AnimeSakura, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun AnimeArtworkStage(song: Song, isPlaying: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth * 0.62f, maxHeight * 0.70f)
        val artworkShape = RoundedCornerShape(36.dp)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            animeGlow(center, side.toPx() * 0.95f, AnimeSakura, 0.10f)
            animeOrbits(center, side.toPx(), front = false)
        }
        Box(
            modifier = Modifier
                .size(side)
                .clip(artworkShape)
                .background(Brush.linearGradient(listOf(Color(0xFF4A4350), Color(0xFF362F3B))))
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(AnimeSakura.copy(alpha = 0.55f), AnimeSakura.copy(alpha = 0.12f), AnimeSakura.copy(alpha = 0.75f))),
                    artworkShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.size(side * 0.28f),
            )
            AsyncImage(
                model = song.thumbnailUrl.highQualityArtwork(),
                contentDescription = "Portada de ${song.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val sidePx = side.toPx()
            animeOrbits(center, sidePx, front = true)
            val corner = Offset(center.x - sidePx / 2f + 4.dp.toPx(), center.y - sidePx / 2f + 4.dp.toPx())
            animeGlow(corner, 40.dp.toPx(), AnimeSakura, 0.55f)
            animeSakura(corner, 22.dp.toPx(), -14f, AnimeSakura, AnimeInk.copy(alpha = 0.55f))
            val tail = Offset(center.x + sidePx / 2f - 6.dp.toPx(), center.y + sidePx / 2f - 6.dp.toPx())
            animeGlow(tail, 34.dp.toPx(), AnimeSakura, 0.5f)
            animeSparkle(tail, 16.dp.toPx(), AnimeSakura)
            animeSparkle(Offset(size.width * 0.88f, center.y - sidePx * 0.34f), 8.dp.toPx(), AnimeSakura)
            animeGlow(Offset(size.width * 0.9f, center.y + sidePx * 0.1f), 22.dp.toPx(), AnimeSakura, 0.4f)
            animeSparkle(Offset(size.width * 0.9f, center.y + sidePx * 0.1f), 12.dp.toPx(), AnimeSakura)
            animeSparkle(Offset(size.width * 0.88f, center.y + sidePx * 0.62f), 11.dp.toPx(), AnimeSakura.copy(alpha = 0.8f))
            animeSparkle(Offset(size.width * 0.14f, center.y + sidePx * 0.06f), 8.dp.toPx(), AnimeSakura.copy(alpha = 0.85f), stretch = 2.6f)
            animeSparkle(Offset(size.width * 0.08f, center.y - sidePx * 0.62f), 3.dp.toPx(), AnimeSakura.copy(alpha = 0.6f))
        }
        AnimeOrbitStar(side = side, isPlaying = isPlaying)
    }
}

@Composable
private fun AnimeOrbitStar(side: Dp, isPlaying: Boolean) {
    if (!isPlaying) return
    val transition = rememberInfiniteTransition(label = "animeOrbit")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), AnimRepeatMode.Restart),
        label = "animeOrbitAngle",
    )
    val orbit = AnimeOrbits.first()
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val sidePx = side.toPx()
        val a = Math.toRadians(angle.toDouble()).toFloat()
        val tilt = Math.toRadians(orbit.tilt.toDouble()).toFloat()
        val ex = sidePx * orbit.rxFactor * cos(a)
        val ey = sidePx * orbit.ryFactor * sin(a)
        val position = Offset(
            center.x + ex * cos(tilt) - ey * sin(tilt),
            center.y + ex * sin(tilt) + ey * cos(tilt),
        )
        animeGlow(position, 18.dp.toPx(), AnimeSakuraBright, 0.7f)
        animeSparkle(position, 7.dp.toPx(), AnimeSakuraBright)
    }
}

@Composable
private fun AnimeSeekBar(progress: Long, duration: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val safeDuration = duration.coerceAtLeast(1L)
    val canSeek = duration > 0L
    val fraction = dragFraction ?: (progress.toFloat() / safeDuration).coerceIn(0f, 1f)
    val latestSeek by rememberUpdatedState(onSeek)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(safeDuration, canSeek) {
                if (!canSeek) return@pointerInput
                detectTapGestures { offset ->
                    val inset = 12.dp.toPx()
                    val f = ((offset.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                    latestSeek((f * safeDuration).toLong())
                }
            }
            .pointerInput(safeDuration, canSeek) {
                if (!canSeek) return@pointerInput
                val inset = 12.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFraction = ((offset.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFraction?.let { latestSeek((it * safeDuration).toLong()) }
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = ((change.position.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                    },
                )
            },
    ) {
        val inset = 12.dp.toPx()
        val cy = size.height / 2f
        val start = inset
        val end = size.width - inset
        val x = start + (end - start) * fraction
        val track = 3.dp.toPx()
        drawLine(AnimeSakura.copy(alpha = 0.2f), Offset(start, cy), Offset(end, cy), track, StrokeCap.Round)
        if (x > start) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(AnimeOrchid, AnimeSakura),
                    startX = start,
                    endX = max(x, start + 1f),
                ),
                start = Offset(start, cy),
                end = Offset(x, cy),
                strokeWidth = track,
                cap = StrokeCap.Round,
            )
        }
        animeGlow(Offset(x, cy), 22.dp.toPx(), AnimeSakura, 0.45f)
        animeSakura(Offset(x, cy), 11.dp.toPx(), fraction * 360f, AnimeSakura, AnimeInk.copy(alpha = 0.6f))
    }
}

@Composable
private fun AnimeDiamondButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .animePress(label) { if (enabled) onClick() }
            .alpha(if (enabled) 1f else 0.38f)
            .size(size)
            .drawBehind {
                if (active) animeGlow(center, this.size.minDimension * 0.9f, AnimeSakura, 0.35f)
            }
            .clip(AnimeDiamondShape)
            .background(if (active) AnimeSakura.copy(alpha = 0.22f) else AnimeGlass.copy(alpha = 0.5f))
            .border(
                width = if (active) 1.6.dp else 1.dp,
                color = AnimeSakura.copy(alpha = if (active) 0.95f else 0.5f),
                shape = AnimeDiamondShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = AnimeSakura, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun AnimePlayButton(isPlaying: Boolean, isLoading: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .animePress(if (isPlaying) "Pausar" else "Reproducir", onClick)
            .size(86.dp)
            .drawBehind {
                animeGlow(center, this.size.minDimension * 0.95f, AnimeSakura, 0.4f)
                rotate(-20f, pivot = center) {
                    drawOval(
                        color = AnimeSakura.copy(alpha = 0.55f),
                        topLeft = Offset(center.x - this.size.width * 0.62f, center.y - this.size.height * 0.26f),
                        size = Size(this.size.width * 1.24f, this.size.height * 0.52f),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
            }
            .clip(AnimeFlowerShape)
            .background(Brush.radialGradient(listOf(Color(0xFF3A2142), AnimeInkSoft)))
            .border(
                1.6.dp,
                Brush.linearGradient(listOf(AnimeSakuraBright, AnimeSakura, AnimeOrchid)),
                AnimeFlowerShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = AnimeSakuraBright,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp),
            )
        } else {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = AnimeSakuraBright,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

@Composable
private fun AnimeLyricsPill(
    lyrics: List<LyricsLine>,
    currentIndex: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val state = animeLyricsState(lyrics, currentIndex, isLoading)
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .animePress("Abrir letra", onClick)
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(AnimeGlass.copy(alpha = 0.8f), AnimeInkSoft.copy(alpha = 0.8f))))
            .border(1.dp, AnimeSakura.copy(alpha = 0.16f), shape)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimeBars(isPlaying = isPlaying)
        Spacer(Modifier.width(16.dp))
        AnimatedContent(
            targetState = state,
            modifier = Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            label = "animeLyric",
        ) { current ->
            Text(
                text = current.text,
                color = if (current.isLine) AnimeSakuraBright else AnimeOrchid,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = if (current.isLine) FontWeight.Medium else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                animeSparkle(Offset(size.width * 0.18f, size.height * 0.16f), 3.5.dp.toPx(), AnimeSakura)
                animeSparkle(Offset(size.width * 0.84f, size.height * 0.28f), 2.5.dp.toPx(), AnimeSakura.copy(alpha = 0.8f))
            }
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AnimeSakura, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun AnimeBars(isPlaying: Boolean) {
    if (isPlaying) {
        PlayingEqualizer(color = AnimeSakura)
    } else {
        Row(
            modifier = Modifier.height(20.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            listOf(7.dp, 12.dp, 7.dp).forEach { barHeight ->
                Box(Modifier.width(3.dp).height(barHeight).clip(CircleShape).background(AnimeSakura.copy(alpha = 0.7f)))
            }
        }
    }
}

@Composable
private fun AnimeQueueButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .animePress("Abrir cola de reproducción", onClick)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(AnimeMauve.copy(alpha = 0.55f), AnimeGlass.copy(alpha = 0.85f), AnimeMauve.copy(alpha = 0.55f)),
                ),
            )
            .border(
                1.2.dp,
                Brush.horizontalGradient(
                    listOf(AnimeSakura.copy(alpha = 0.8f), AnimeSakura.copy(alpha = 0.25f), AnimeSakura.copy(alpha = 0.8f)),
                ),
                shape,
            )
            .padding(start = 8.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AnimeDiamondShape)
                .background(AnimeSakura.copy(alpha = 0.18f))
                .border(1.dp, AnimeSakura.copy(alpha = 0.75f), AnimeDiamondShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = AnimeSakuraBright, modifier = Modifier.size(18.dp))
        }
        Text(
            text = "Cola",
            color = AnimeSakuraBright,
            fontFamily = CutieheartFontFamily,
            fontSize = 20.sp,
        )
        Canvas(modifier = Modifier.size(14.dp)) {
            animeSparkle(Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f, AnimeSakura)
        }
    }
}

private data class AnimeLyricsState(val text: String, val isLine: Boolean)

private fun animeLyricsState(lyrics: List<LyricsLine>, index: Int, isLoading: Boolean): AnimeLyricsState {
    if (isLoading) return AnimeLyricsState("Buscando letra…", false)
    if (lyrics.isEmpty()) return AnimeLyricsState("Sin letra disponible", false)
    if (lyrics.none { it.isSynced }) return AnimeLyricsState("Toca para ver la letra", false)
    val line = lyrics.getOrNull(index) ?: return AnimeLyricsState("♪ ♪ ♪", false)
    if (line.isInstrumental || line.text.isBlank()) return AnimeLyricsState("♪ ♪ ♪", false)
    return AnimeLyricsState(line.text, true)
}

private fun animeTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60L, totalSeconds % 60L)
}
