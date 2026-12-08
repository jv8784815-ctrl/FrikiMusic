package com.frikimusic.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.R
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.player.RepeatMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Reproductor "Indefinido": póster de cómic rojo y negro con astillas, trama de puntos,
 * paneles inclinados con borde blanco y sombra roja. Todo se dibuja con Canvas (sin imágenes),
 * incluidos los iconos, que tienen un trazo propio y angular.
 *
 * Coordenadas internas: lienzo de 720 x 1600 que se escala de forma uniforme a la pantalla.
 *
 *  - Estrella superior izquierda -> volver.
 *  - Portada                     -> la canción actual.
 *  - Barra                       -> arrastrar / tocar para buscar.
 */

private val IndRed = Color(0xFFE8101F)
private val IndBlack = Color(0xFF060606)
private val IndWhite = Color(0xFFFFFFFF)

private const val CANVAS_W = 720f
private const val CANVAS_H = 1600f

// ----------------------------------------------------------------------
//  Formas poligonales (fracciones 0..1 del rectángulo que las contiene)
// ----------------------------------------------------------------------

private val PtsHeader = listOf(
    Offset(0.02f, 0.24f), Offset(0.97f, 0f), Offset(1f, 0.58f),
    Offset(0.96f, 0.76f), Offset(0.03f, 1f), Offset(0f, 0.55f),
)
private val PtsTitle = listOf(
    Offset(0f, 0.20f), Offset(0.965f, 0f), Offset(1f, 0.34f),
    Offset(0.95f, 0.56f), Offset(0.985f, 0.82f), Offset(0.03f, 1f),
)
private val PtsPrev = listOf(
    Offset(0.04f, 0.16f), Offset(0.98f, 0f), Offset(0.92f, 0.78f),
    Offset(0.99f, 0.96f), Offset(0f, 1f),
)
private val PtsNext = listOf(
    Offset(0.02f, 0.02f), Offset(0.96f, 0.18f), Offset(1f, 1f),
    Offset(0.06f, 0.88f), Offset(0f, 0.7f),
)
private val PtsCola = listOf(
    Offset(0.03f, 0.14f), Offset(0.97f, 0f), Offset(1f, 0.62f),
    Offset(0.95f, 0.86f), Offset(0f, 1f),
)
private val PtsLetras = listOf(
    Offset(0f, 0.04f), Offset(0.97f, 0.18f), Offset(1f, 0.95f),
    Offset(0.04f, 1f), Offset(0.02f, 0.6f),
)
private val PtsHex = listOf(
    Offset(0.5f, 0f), Offset(0.96f, 0.22f), Offset(0.98f, 0.78f),
    Offset(0.5f, 1f), Offset(0.04f, 0.8f), Offset(0.02f, 0.24f),
)
private val PtsFrame = listOf(
    Offset(0f, 0.012f), Offset(0.995f, 0f), Offset(1f, 0.99f), Offset(0.008f, 1f),
)

private fun polyPath(pts: List<Offset>, w: Float, h: Float): Path = Path().apply {
    pts.forEachIndexed { i, p ->
        if (i == 0) moveTo(p.x * w, p.y * h) else lineTo(p.x * w, p.y * h)
    }
    close()
}

private class PolyShape(private val pts: List<Offset>) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(polyPath(pts, size.width, size.height))
}

/** Capa de un panel: cuánto se encoge hacia dentro (px) y de qué color se pinta. */
private class PanelLayer(val inset: Float, val color: Color)

private fun DrawScope.drawPanel(
    pts: List<Offset>,
    shadow: Float,
    shadowColor: Color,
    layers: List<PanelLayer>,
) {
    val w = size.width
    val h = size.height
    val path = polyPath(pts, w, h)
    if (shadow > 0f) translate(shadow, shadow) { drawPath(path, shadowColor) }
    layers.forEach { layer ->
        val sx = ((w - 2f * layer.inset) / w).coerceAtLeast(0.02f)
        val sy = ((h - 2f * layer.inset) / h).coerceAtLeast(0.02f)
        scale(sx, sy, pivot = Offset(w / 2f, h / 2f)) { drawPath(path, layer.color) }
    }
}

/** Panel inclinado: sombra roja, borde blanco, fondo negro y un fino filete rojo por dentro. */
@Composable
private fun ShardPanel(
    pts: List<Offset>,
    u: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier = modifier.drawBehind {
            drawPanel(
                pts = pts,
                shadow = 7f * u,
                shadowColor = IndRed,
                layers = listOf(
                    PanelLayer(0f, IndWhite),
                    PanelLayer(7f * u, IndBlack),
                    PanelLayer(15f * u, IndRed),
                    PanelLayer(18.5f * u, IndBlack),
                ),
            )
        },
        content = content,
    )
}

// ----------------------------------------------------------------------
//  Interacción
// ----------------------------------------------------------------------

@Composable
private fun Modifier.pressable(label: String, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.91f else 1f, tween(90), label = "indPress")
    return this
        .graphicsLayer {
            scaleX = s
            scaleY = s
            alpha = if (enabled) 1f else 0.4f
        }
        .semantics { contentDescription = label }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

// ----------------------------------------------------------------------
//  Iconos propios: angulares, con cortes diagonales y un toque rojo
// ----------------------------------------------------------------------

private enum class IndGlyph { PREV, NEXT, PLAY, PAUSE, SHARE, HEART, MORE, QUEUE, LYRICS, SHUFFLE, REPEAT, REPEAT_ONE }

private fun DrawScope.fillPoly(c: Color, vararg v: Float) {
    val p = Path()
    p.moveTo(v[0], v[1])
    var i = 2
    while (i < v.size) {
        p.lineTo(v[i], v[i + 1])
        i += 2
    }
    p.close()
    drawPath(p, c)
}

private fun DrawScope.strokePoly(c: Color, width: Float, closed: Boolean, vararg v: Float) {
    val p = Path()
    p.moveTo(v[0], v[1])
    var i = 2
    while (i < v.size) {
        p.lineTo(v[i], v[i + 1])
        i += 2
    }
    if (closed) p.close()
    drawPath(p, c, style = Stroke(width = width, cap = StrokeCap.Butt, join = StrokeJoin.Miter, miter = 6f))
}

private fun DrawScope.diamond(c: Color, cx: Float, cy: Float, r: Float) =
    fillPoly(c, cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy)

private fun DrawScope.drawGlyph(glyph: IndGlyph, tint: Color, accent: Color, filled: Boolean) {
    // Los iconos de transporte llevan una sombra roja desplazada.
    val transport = glyph == IndGlyph.PREV || glyph == IndGlyph.NEXT ||
        glyph == IndGlyph.PLAY || glyph == IndGlyph.PAUSE
    if (transport) {
        translate(1.1f, 1.1f) { drawTransport(glyph, accent) }
        drawTransport(glyph, tint)
        return
    }
    when (glyph) {
        IndGlyph.SHARE -> {
            strokePoly(tint, 1.8f, false, 18f, 5f, 6f, 12f, 18f, 19f)
            diamond(tint, 18f, 5f, 3.3f)
            diamond(accent, 6f, 12f, 3.3f)
            diamond(tint, 18f, 19f, 3.3f)
        }
        IndGlyph.HEART -> {
            val heart = floatArrayOf(
                12f, 21.5f, 2.8f, 11.8f, 2.8f, 7.2f, 6f, 3.8f, 9.8f, 3.8f,
                12f, 6.8f, 14.2f, 3.8f, 18f, 3.8f, 21.2f, 7.2f, 21.2f, 11.8f,
            )
            if (filled) fillPoly(accent, *heart)
            strokePoly(tint, 1.8f, true, *heart)
            strokePoly(tint.copy(alpha = 0.6f), 1.1f, false, 12f, 6.8f, 9.2f, 12f, 12f, 15.5f)
        }
        IndGlyph.MORE -> {
            diamond(tint, 12f, 4.5f, 2.7f)
            diamond(accent, 12f, 12f, 2.7f)
            diamond(tint, 12f, 19.5f, 2.7f)
        }
        IndGlyph.QUEUE -> {
            strokePoly(tint, 2.1f, false, 2.5f, 5.5f, 15f, 4.4f)
            strokePoly(tint, 2.1f, false, 2.5f, 11.5f, 15f, 10.4f)
            strokePoly(tint, 2.1f, false, 2.5f, 17.5f, 10.5f, 16.8f)
            fillPoly(accent, 17.5f, 9.5f, 22.8f, 14f, 17.5f, 18.5f)
        }
        IndGlyph.LYRICS -> {
            strokePoly(tint, 1.8f, true, 3f, 4f, 21f, 3f, 20.5f, 16f, 12.5f, 16.3f, 7f, 21f, 7.6f, 16.6f, 3.4f, 16.4f)
            strokePoly(tint, 1.6f, false, 7f, 8.2f, 17f, 7.6f)
            strokePoly(accent, 1.6f, false, 7f, 12f, 14f, 11.6f)
        }
        IndGlyph.SHUFFLE -> {
            strokePoly(tint, 2f, false, 2.5f, 7f, 8.5f, 7f, 15f, 17f, 18.5f, 17f)
            fillPoly(tint, 17.5f, 13.8f, 22.8f, 17f, 17.5f, 20.2f)
            strokePoly(tint, 2f, false, 2.5f, 17f, 8.5f, 17f, 15f, 7f, 18.5f, 7f)
            fillPoly(tint, 17.5f, 3.8f, 22.8f, 7f, 17.5f, 10.2f)
        }
        IndGlyph.REPEAT, IndGlyph.REPEAT_ONE -> {
            strokePoly(tint, 2f, false, 3.5f, 12f, 3.5f, 8.2f, 6.7f, 5f, 17f, 5f)
            fillPoly(tint, 16f, 1.6f, 21.8f, 5f, 16f, 8.4f)
            strokePoly(tint, 2f, false, 20.5f, 12f, 20.5f, 15.8f, 17.3f, 19f, 7f, 19f)
            fillPoly(tint, 8f, 15.6f, 2.2f, 19f, 8f, 22.4f)
            if (glyph == IndGlyph.REPEAT_ONE) {
                strokePoly(accent, 1.9f, false, 10.3f, 10.6f, 12.6f, 9f, 12.6f, 15f)
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawTransport(glyph: IndGlyph, c: Color) {
    when (glyph) {
        IndGlyph.PREV -> {
            fillPoly(c, 3.5f, 4f, 6.5f, 3f, 6.5f, 21f, 3.5f, 20f)
            fillPoly(c, 21f, 3.5f, 21f, 20.5f, 8.5f, 12f)
        }
        IndGlyph.NEXT -> {
            fillPoly(c, 20.5f, 4f, 17.5f, 3f, 17.5f, 21f, 20.5f, 20f)
            fillPoly(c, 3f, 3.5f, 3f, 20.5f, 15.5f, 12f)
        }
        IndGlyph.PLAY -> fillPoly(c, 6.5f, 3f, 21f, 12f, 6.5f, 21f)
        IndGlyph.PAUSE -> {
            fillPoly(c, 7f, 3f, 11f, 3f, 9f, 21f, 5f, 21f)
            fillPoly(c, 15f, 3f, 19f, 3f, 17f, 21f, 13f, 21f)
        }
        else -> Unit
    }
}

@Composable
private fun IndGlyphIcon(
    glyph: IndGlyph,
    size: Dp,
    tint: Color = IndWhite,
    accent: Color = IndRed,
    filled: Boolean = false,
) {
    Canvas(Modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) { drawGlyph(glyph, tint, accent, filled) }
    }
}

// ----------------------------------------------------------------------
//  Estrella, fondo y barra de progreso
// ----------------------------------------------------------------------

private fun starPath(cx: Float, cy: Float, r: Float, innerRatio: Float = 0.45f): Path {
    val p = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) r else r * innerRatio
        val a = (-90.0 + i * 36.0) * PI / 180.0
        val x = cx + (radius * cos(a)).toFloat()
        val y = cy + (radius * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

@Composable
private fun IndStar(modifier: Modifier) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val shift = r * 0.07f
        translate(shift, shift) { drawPath(starPath(c.x, c.y, r), IndRed) }
        drawPath(starPath(c.x, c.y, r), IndWhite)
        drawPath(starPath(c.x, c.y, r * 0.86f), IndBlack)
        drawPath(starPath(c.x, c.y, r * 0.68f), IndWhite)
        drawPath(starPath(c.x, c.y, r * 0.54f), IndBlack)
        drawPath(starPath(c.x, c.y, r * 0.30f), IndRed)
        drawPath(starPath(c.x, c.y, r * 0.18f), IndBlack)
    }
}

@Composable
private fun IndefinidoBackground(modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.indefinido_bg),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun IndSlider(
    fraction: Float,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestScrub by rememberUpdatedState(onScrub)
    val latestEnd by rememberUpdatedState(onScrubEnd)
    var box by remember { mutableStateOf(IntSize(1, 1)) }

    fun fractionAt(x: Float): Float {
        val pad = box.height / 2f
        val span = (box.width - 2f * pad).coerceAtLeast(1f)
        return ((x - pad) / span).coerceIn(0f, 1f)
    }

    Canvas(
        modifier
            .onSizeChanged { box = it }
            .pointerInput(enabled) {
                if (enabled) detectTapGestures { offset ->
                    latestScrub(fractionAt(offset.x))
                    latestEnd()
                }
            }
            .pointerInput(enabled) {
                if (enabled) detectHorizontalDragGestures(
                    onDragStart = { offset -> latestScrub(fractionAt(offset.x)) },
                    onDragEnd = { latestEnd() },
                    onDragCancel = { latestEnd() },
                ) { change, _ ->
                    change.consume()
                    latestScrub(fractionAt(change.position.x))
                }
            },
    ) {
        val h = size.height
        val w = size.width
        val pad = h / 2f
        val cy = h / 2f
        val x0 = pad
        val x1 = w - pad
        val tx = x0 + (x1 - x0) * fraction
        val line = h * 0.13f
        drawLine(Color.White.copy(alpha = 0.28f), Offset(x0, cy), Offset(x1, cy), strokeWidth = line)
        if (tx > x0) {
            drawLine(IndRed, Offset(x0, cy), Offset(tx, cy), strokeWidth = line * 2.3f)
            drawLine(IndWhite, Offset(x0, cy), Offset(tx, cy), strokeWidth = line)
        }
        val r = h * 0.44f
        fun diamondPath(rr: Float) = Path().apply {
            moveTo(tx, cy - rr); lineTo(tx + rr * 0.8f, cy); lineTo(tx, cy + rr); lineTo(tx - rr * 0.8f, cy); close()
        }
        translate(r * 0.14f, r * 0.14f) { drawPath(diamondPath(r), IndRed) }
        drawPath(diamondPath(r), IndWhite)
        drawPath(diamondPath(r * 0.72f), IndBlack)
        drawPath(diamondPath(r * 0.36f), IndRed)
    }
}

// ----------------------------------------------------------------------
//  Botones
// ----------------------------------------------------------------------

/** Botón hexagonal irregular (compartir / me gusta / más). */
@Composable
private fun HexBadge(
    glyph: IndGlyph,
    u: Float,
    rotation: Float,
    label: String,
    modifier: Modifier,
    glyphSize: Dp,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    ShardPanel(
        pts = PtsHex,
        u = u * 0.62f,
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .pressable(label, onClick = onClick),
    ) {
        Box(Modifier.matchParentSizeCompat(), contentAlignment = Alignment.Center) {
            IndGlyphIcon(glyph, glyphSize, filled = filled)
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxSize()

/** Botón redondo (aleatorio / repetir). Se rellena de rojo cuando está activo. */
@Composable
private fun RoundBadge(
    glyph: IndGlyph,
    active: Boolean,
    u: Float,
    label: String,
    modifier: Modifier,
    glyphSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .drawBehind {
                val r = size.minDimension / 2f
                translate(5f * u, 5f * u) { drawCircle(IndRed, r) }
                drawCircle(IndWhite, r)
                drawCircle(IndBlack, r - 6f * u)
                drawCircle(if (active) IndRed else IndBlack, r - 11f * u)
                drawCircle(IndBlack, r - 16f * u)
                if (active) drawCircle(IndRed.copy(alpha = 0.35f), r - 16f * u)
            }
            .pressable(label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        IndGlyphIcon(glyph, glyphSize, tint = if (active) IndWhite else IndWhite.copy(alpha = 0.85f))
    }
}

@Composable
private fun PlayButton(
    isPlaying: Boolean,
    loading: Boolean,
    u: Float,
    glyphSize: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val spin = if (loading) {
        val transition = rememberInfiniteTransition(label = "indLoading")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
            label = "indSpin",
        ).value
    } else {
        0f
    }
    Box(
        modifier = modifier
            .drawBehind {
                val r = size.minDimension / 2f
                translate(8f * u, 8f * u) { drawCircle(IndRed, r) }
                drawCircle(IndWhite, r)
                drawCircle(IndBlack, r - 9f * u)
                drawCircle(IndRed, r - 18f * u, style = Stroke(width = 7f * u))
                drawCircle(IndBlack, r - 25f * u)
                // marcas en forma de rombo alrededor del aro
                for (k in 0 until 4) {
                    val a = (k * 90.0 + 45.0) * PI / 180.0
                    val cx = center.x + ((r - 14.5f * u) * cos(a)).toFloat()
                    val cy = center.y + ((r - 14.5f * u) * sin(a)).toFloat()
                    val d = 5.5f * u
                    val p = Path().apply {
                        moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close()
                    }
                    drawPath(p, IndWhite)
                }
                if (loading) {
                    drawArc(
                        color = IndWhite,
                        startAngle = spin,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - (r - 18f * u), center.y - (r - 18f * u)),
                        size = Size((r - 18f * u) * 2f, (r - 18f * u) * 2f),
                        style = Stroke(width = 7f * u, cap = StrokeCap.Butt),
                    )
                }
            }
            .pressable(if (isPlaying) "Pausar" else "Reproducir", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(start = if (isPlaying) 0.dp else glyphSize * 0.06f)) {
            IndGlyphIcon(if (isPlaying) IndGlyph.PAUSE else IndGlyph.PLAY, glyphSize)
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(total / 60L, total % 60L)
}

// ----------------------------------------------------------------------
//  Pantalla
// ----------------------------------------------------------------------

@Composable
internal fun IndefinidoPlayerDesign(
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
    onBack: () -> Unit,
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
    onShare: () -> Unit,
    onArtistClick: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val artworkModel = remember(song.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(song.thumbnailUrl.highQualityArtwork())
            .allowHardware(false)
            .build()
    }

    // ---- Estado de búsqueda (igual que el resto de diseños) ----
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(pendingSeekMs) {
        if (pendingSeekMs != null) {
            delay(1200)
            pendingSeekMs = null
        }
    }
    LaunchedEffect(progress) {
        val target = pendingSeekMs
        if (target != null && abs(progress - target) < 1500L) pendingSeekMs = null
    }

    val scrub = scrubFraction
    val pending = pendingSeekMs
    val shownMs: Long = when {
        scrub != null -> (scrub * duration).toLong()
        pending != null -> pending
        else -> progress
    }
    val fraction = if (duration > 0L) (shownMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Box(Modifier.fillMaxSize().background(IndBlack)) {
        IndefinidoBackground(Modifier.fillMaxSize())

        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val u = min(constraints.maxWidth / CANVAS_W, constraints.maxHeight / CANVAS_H)
            val xOff = (constraints.maxWidth - CANVAS_W * u) / 2f / u
            val yOff = (constraints.maxHeight - CANVAS_H * u) / 2f / u

            fun d(v: Float): Dp = with(density) { (v * u).toDp() }
            fun Modifier.at(x: Float, y: Float, w: Float, h: Float): Modifier =
                this.offset(d(x + xOff), d(y + yOff)).size(d(w), d(h))

            fun sp(v: Float) = with(density) { (v * u).toSp() }

            // ---------------- Estrella superior (volver) ----------------
            IndStar(
                Modifier
                    .at(4f, 14f, 190f, 190f)
                    .graphicsLayer { rotationZ = -12f }
                    .pressable("Volver", onClick = onBack),
            )

            // ---------------- Cabecera ----------------
            ShardPanel(PtsHeader, u, Modifier.at(196f, 26f, 306f, 92f).graphicsLayer { rotationZ = -1.5f }) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Now Playing",
                        color = IndWhite,
                        fontSize = sp(44f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            HexBadge(
                glyph = IndGlyph.MORE,
                u = u,
                rotation = 6f,
                label = "Más opciones",
                modifier = Modifier.at(582f, 30f, 74f, 74f),
                glyphSize = d(40f),
                onClick = onOptionsClick,
            )

            // ---------------- Portada ----------------
            // Marcos de atrás
            Box(
                Modifier
                    .at(36f, 200f, 560f, 556f)
                    .graphicsLayer { rotationZ = -4f }
                    .drawBehind {
                        drawPanel(
                            PtsFrame, 0f, IndRed,
                            listOf(PanelLayer(0f, IndWhite), PanelLayer(6f * u, IndBlack)),
                        )
                    },
            )
            Box(
                Modifier
                    .at(102f, 204f, 566f, 566f)
                    .graphicsLayer { rotationZ = 2.4f }
                    .drawBehind {
                        drawPanel(
                            PtsFrame, 9f * u, IndRed,
                            listOf(PanelLayer(0f, IndWhite), PanelLayer(6f * u, IndBlack)),
                        )
                    },
            )
            // Marco principal con la portada
            Box(
                Modifier
                    .at(70f, 176f, 576f, 576f)
                    .graphicsLayer { rotationZ = -1.6f }
                    .drawBehind {
                        drawPanel(
                            PtsFrame, 12f * u, IndRed,
                            listOf(
                                PanelLayer(0f, IndWhite),
                                PanelLayer(8f * u, IndBlack),
                                PanelLayer(26f * u, IndWhite),
                            ),
                        )
                    }
                    .padding(d(34f)),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(PolyShape(PtsFrame))
                        .background(IndWhite),
                ) {
                    AsyncImage(
                        model = artworkModel,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Estrella intermedia (sobre la esquina de la portada)
            IndStar(
                Modifier
                    .at(-22f, 662f, 176f, 176f)
                    .graphicsLayer { rotationZ = 10f },
            )

            // ---------------- Título / artista ----------------
            ShardPanel(PtsTitle, u, Modifier.at(30f, 774f, 396f, 156f).graphicsLayer { rotationZ = -3f }) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(start = d(46f), end = d(40f), top = d(20f), bottom = d(14f)),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Text(
                        text = song.title,
                        color = IndWhite,
                        fontSize = sp(52f),
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        color = IndWhite.copy(alpha = 0.92f),
                        fontSize = sp(32f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onArtistClick,
                        ),
                    )
                }
            }
            HexBadge(IndGlyph.SHARE, u, -4f, "Compartir", Modifier.at(440f, 822f, 94f, 94f), d(46f), onClick = onShare)
            HexBadge(
                IndGlyph.HEART, u, 5f, if (isLiked) "Quitar de me gusta" else "Me gusta",
                Modifier.at(548f, 818f, 94f, 94f), d(46f), filled = isLiked, onClick = onToggleLike,
            )
            HexBadge(IndGlyph.MORE, u, -2f, "Más opciones", Modifier.at(646f, 826f, 70f, 94f), d(44f), onClick = onOptionsClick)

            // ---------------- Barra de progreso ----------------
            IndSlider(
                fraction = fraction,
                enabled = duration > 0L,
                onScrub = { scrubFraction = it },
                onScrubEnd = {
                    val f = scrubFraction
                    if (f != null && duration > 0L) {
                        val target = (f * duration).toLong()
                        pendingSeekMs = target
                        onSeek(target)
                    }
                    scrubFraction = null
                },
                modifier = Modifier.at(36f, 936f, 648f, 66f),
            )
            Text(
                text = formatMs(shownMs),
                color = IndWhite,
                fontSize = sp(30f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.at(46f, 1000f, 220f, 44f),
            )
            Text(
                text = formatMs(duration),
                color = IndWhite,
                fontSize = sp(30f),
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                modifier = Modifier.at(454f, 1000f, 220f, 44f),
            )
            Box(
                modifier = Modifier.at(150f, 1000f, 420f, 44f),
                contentAlignment = Alignment.Center,
            ) {
                com.frikimusic.ui.components.MixingIndicator(
                    color = IndWhite,
                    fontSize = sp(22f),
                )
            }

            // ---------------- Controles ----------------
            ShardPanel(
                PtsPrev, u,
                Modifier
                    .at(78f, 1072f, 176f, 118f)
                    .graphicsLayer { rotationZ = -3f }
                    .pressable("Anterior", enabled = hasPrevious, onClick = onSkipPrevious),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { IndGlyphIcon(IndGlyph.PREV, d(62f)) }
            }
            ShardPanel(
                PtsNext, u,
                Modifier
                    .at(478f, 1080f, 166f, 112f)
                    .graphicsLayer { rotationZ = 3f }
                    .pressable("Siguiente", enabled = hasNext, onClick = onSkipNext),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { IndGlyphIcon(IndGlyph.NEXT, d(62f)) }
            }
            PlayButton(
                isPlaying = isPlaying,
                loading = isLoadingPlayback,
                u = u,
                glyphSize = d(84f),
                modifier = Modifier.at(250f, 1040f, 220f, 220f),
                onClick = onPlayPause,
            )

            // ---------------- Cola / Letras ----------------
            ShardPanel(
                PtsCola, u,
                Modifier
                    .at(52f, 1250f, 286f, 100f)
                    .graphicsLayer { rotationZ = -2f }
                    .pressable("Cola de reproducción", onClick = onQueueClick),
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    IndGlyphIcon(IndGlyph.QUEUE, d(48f))
                    Spacer(Modifier.width(d(16f)))
                    Text("Cola", color = IndWhite, fontSize = sp(38f), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            ShardPanel(
                PtsLetras, u,
                Modifier
                    .at(392f, 1260f, 286f, 96f)
                    .graphicsLayer { rotationZ = 2f }
                    .pressable("Letras", onClick = onLyricsClick),
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    IndGlyphIcon(IndGlyph.LYRICS, d(48f))
                    Spacer(Modifier.width(d(16f)))
                    Text("Letras", color = IndWhite, fontSize = sp(38f), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            // ---------------- Aleatorio / Repetir ----------------
            RoundBadge(
                glyph = IndGlyph.SHUFFLE,
                active = isShuffled,
                u = u,
                label = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                modifier = Modifier.at(244f, 1370f, 92f, 92f),
                glyphSize = d(46f),
                onClick = onToggleShuffle,
            )
            RoundBadge(
                glyph = if (repeatMode == RepeatMode.ONE) IndGlyph.REPEAT_ONE else IndGlyph.REPEAT,
                active = repeatMode != RepeatMode.OFF,
                u = u,
                label = when (repeatMode) {
                    RepeatMode.OFF -> "Repetir desactivado"
                    RepeatMode.ALL -> "Repetir todas"
                    RepeatMode.ONE -> "Repetir una"
                },
                modifier = Modifier.at(386f, 1366f, 92f, 92f),
                glyphSize = d(46f),
                onClick = onToggleRepeat,
            )

            // ---------------- Estrella inferior ----------------
            IndStar(
                Modifier
                    .at(-62f, 1372f, 216f, 216f)
                    .graphicsLayer { rotationZ = -8f },
            )
        }
    }
}
