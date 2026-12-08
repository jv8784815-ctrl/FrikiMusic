package com.frikimusic.ui.components

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.highQualityArtwork
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val SwapMaxCols = 120
private const val SwapMinCols = 22
private const val SwapMaxDots = 8_000
private const val SwapSpread = 0.80f
private const val SwapScatterCells = 3.2f
private const val SwapPlateAlpha = 0.60f
private const val SwapMinRadius = 0.3f
private const val SwapDurationMs = 1_250
private const val SwapWarmTimeoutMs = 3_000L

private val SwapEasing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)

private class SwapPair(val from: DotField, val to: DotField)

private class SwapScatter(val dx: FloatArray, val dy: FloatArray, val mag: FloatArray)

private fun buildScatter(count: Int): SwapScatter {
    val random = Random(11)
    val dx = FloatArray(count)
    val dy = FloatArray(count)
    val mag = FloatArray(count)
    for (i in 0 until count) {
        val angle = random.nextFloat() * 6.2831855f
        dx[i] = cos(angle)
        dy[i] = sin(angle)
        mag[i] = 0.25f + random.nextFloat() * 0.75f
    }
    return SwapScatter(dx, dy, mag)
}

private fun swapRamp(x: Float, from: Float, to: Float): Float = ((x - from) / (to - from)).coerceIn(0f, 1f)

// Las tres capas se solapan a propósito: la portada vieja se disuelve en puntos,
// los puntos viajan hacia la portada nueva y esta se funde por debajo.
// Nunca hay un salto: en cada instante la suma de capas es continua.
private fun dotPresence(p: Float): Float =
    dotSmooth(swapRamp(p, 0.04f, 0.24f)) * (1f - dotSmooth(swapRamp(p, 0.66f, 0.97f)))

private fun frontAlpha(p: Float, morph: Boolean): Float =
    if (morph) 1f - dotSmooth(swapRamp(p, 0.02f, 0.30f)) else 1f

private fun backAlpha(p: Float, morph: Boolean): Float =
    if (morph) dotSmooth(swapRamp(p, 0.46f, 0.96f)) else dotSmooth(p)

private fun DrawScope.drawSwap(pair: SwapPair, scatter: SwapScatter, progress: Float) {
    val from = pair.from
    val to = pair.to
    val cols = from.cols
    val rows = from.rows
    val total = cols * rows
    if (total > scatter.mag.size || to.cols != cols || to.rows != rows) return
    val presence = dotPresence(progress)
    if (presence <= 0.001f) return
    val cellX = size.width / cols
    val cellY = size.height / rows
    val cell = min(cellX, cellY)
    val maxRadius = cell * 0.58f
    val fullRadius = cell * 0.70f
    val fill = swapRamp(progress, 0.40f, 0.80f)
    drawRect(Color.Black.copy(alpha = SwapPlateAlpha * presence))
    val ox = size.width * 0.5f
    val oy = size.height * 0.5f
    val far = hypot(ox, oy).coerceAtLeast(1f)
    for (i in 0 until total) {
        val bx = (i % cols + 0.5f) * cellX
        val by = (i / cols + 0.5f) * cellY
        val d = hypot(bx - ox, by - oy) / far
        val local = dotSmooth((progress * (1f + SwapSpread) - d * SwapSpread).coerceIn(0f, 1f))
        val tone = (from.tone[i] + (to.tone[i] - from.tone[i]) * local).coerceIn(0f, 1f)
        val wave = 4f * local * (1f - local)
        val push = wave * cell * SwapScatterCells * scatter.mag[i]
        // Al final cada punto crece hasta cubrir su celda con el color real de la portada nueva,
        // así el mosaico ya "es" la imagen antes de que la foto real aparezca debajo.
        val base = maxRadius * sqrt(tone) * (1f + wave * 0.35f)
        val radius = base + (fullRadius - base).coerceAtLeast(0f) * fill * local
        if (radius < SwapMinRadius) continue
        drawCircle(
            Color(dotMixArgb(from.ink[i], to.ink[i], local)).copy(alpha = presence),
            radius,
            Offset(bx + scatter.dx[i] * push, by + scatter.dy[i] * push),
        )
    }
}

private fun swapRequest(context: Context, url: String, box: IntSize? = null): ImageRequest =
    ImageRequest.Builder(context)
        .data(url.highQualityArtwork())
        .apply { if (box != null && box.width > 0 && box.height > 0) size(box.width, box.height) }
        .allowHardware(false)
        .build()

@Composable
private fun SwapImage(url: String, contentDescription: String?, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(url) { swapRequest(context, url) }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun DotSwapArtwork(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cell: Dp = 5.dp,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduce = remember { dotAnimationsDisabled(context) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val cellPx = with(density) { cell.toPx() }
    val widthPx = box.width.coerceAtLeast(1)
    val heightPx = box.height.coerceAtLeast(1)
    val budgetCols = sqrt(SwapMaxDots.toFloat() * widthPx / heightPx).toInt()
    val cols = if (box.width > 0 && box.height > 0) {
        (box.width / cellPx).roundToInt().coerceIn(SwapMinCols, maxOf(SwapMinCols, min(SwapMaxCols, budgetCols)))
    } else {
        0
    }
    val rows = if (cols > 0) (box.height.toFloat() / box.width * cols).roundToInt().coerceAtLeast(2) else 0

    // Dos casillas de imagen que nunca cambian de modelo mientras se ven: la visible se queda
    // quieta, la oculta carga la nueva y al terminar se intercambian los papeles.
    // Así no hay recarga ni parpadeo cuando termina la animación.
    var urlA by remember { mutableStateOf(url) }
    var urlB by remember { mutableStateOf(url) }
    var frontIsA by remember { mutableStateOf(true) }
    var swapping by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf<SwapPair?>(null) }
    val progress = remember { Animatable(0f) }
    val fields = remember(cols, rows) { HashMap<String, DotField>() }
    val scatter = remember(cols, rows) { buildScatter((cols * rows).coerceAtLeast(1)) }

    LaunchedEffect(url, cols, rows) {
        val front = if (frontIsA) urlA else urlB
        if (url == front) return@LaunchedEffect
        if (cols < 2 || rows < 2 || reduce) {
            if (frontIsA) urlA = url else urlB = url
            return@LaunchedEffect
        }
        if (frontIsA) urlB = url else urlA = url
        val size = box
        // Todo se prepara ANTES de empezar a animar: la portada vieja sigue quieta mientras tanto.
        val warm = async {
            withTimeoutOrNull(SwapWarmTimeoutMs) {
                SingletonImageLoader.get(context).execute(swapRequest(context, url, size))
            }
        }
        val fromField = async {
            fields[front] ?: loadDotField(context, front, cols, rows, false, 0.5f, 0f)?.also { fields[front] = it }
        }
        val toField = async {
            fields[url] ?: loadDotField(context, url, cols, rows, false, 0.5f, 0f)?.also { fields[url] = it }
        }
        val a = fromField.await()
        val b = toField.await()
        warm.await()
        live = if (a != null && b != null) SwapPair(a, b) else null
        swapping = true
        progress.snapTo(0f)
        try {
            progress.animateTo(1f, tween(SwapDurationMs, easing = SwapEasing))
        } finally {
            withContext(NonCancellable) {
                if (progress.value > 0.5f) frontIsA = !frontIsA
                swapping = false
                live = null
                progress.snapTo(0f)
            }
        }
        fields.keys.retainAll(setOf(url))
    }

    Box(
        modifier
            .clipToBounds()
            .onSizeChanged { box = it },
    ) {
        SwapImage(
            url = urlA,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (frontIsA) 0f else 1f)
                .graphicsLayer {
                    alpha = when {
                        !swapping -> if (frontIsA) 1f else 0f
                        frontIsA -> frontAlpha(progress.value, live != null)
                        else -> backAlpha(progress.value, live != null)
                    }
                },
        )
        SwapImage(
            url = urlB,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (frontIsA) 1f else 0f)
                .graphicsLayer {
                    alpha = when {
                        !swapping -> if (frontIsA) 0f else 1f
                        frontIsA -> backAlpha(progress.value, live != null)
                        else -> frontAlpha(progress.value, live != null)
                    }
                },
        )
        Canvas(Modifier.fillMaxSize().zIndex(2f)) {
            if (!swapping) return@Canvas
            val pair = live ?: return@Canvas
            drawSwap(pair, scatter, progress.value)
        }
    }
}
