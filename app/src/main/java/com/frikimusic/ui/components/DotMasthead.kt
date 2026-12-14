/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.frikimusic.data.model.artworkAtSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

private val DotCellSize = 5.5.dp
private const val DotMaxCovers = 8
private const val DotLoadSize = 360
private const val DotHoldMs = 7_000L
private const val DotSpread = 0.85f
private const val DotMinRadius = 0.35f
private val DotVaporMagenta = 0xFFFF4FD8.toInt()
private val DotVaporCyan = 0xFF4DF3FF.toInt()
private val DotWhite = 0xFFFFFFFF.toInt()
private val DotBlack = 0xFF000000.toInt()

@Immutable
internal class DotField(
    val cols: Int,
    val rows: Int,
    val tone: FloatArray,
    val ink: IntArray,
)

internal fun dotMixArgb(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    val r = (((a shr 16) and 0xFF) * (1f - k) + ((b shr 16) and 0xFF) * k).toInt()
    val g = (((a shr 8) and 0xFF) * (1f - k) + ((b shr 8) and 0xFF) * k).toInt()
    val bl = ((a and 0xFF) * (1f - k) + (b and 0xFF) * k).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
}

internal fun dotSmooth(x: Float): Float = x * x * (3f - 2f * x)

internal fun dotAnimationsDisabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

internal fun buildDotField(
    source: Bitmap,
    cols: Int,
    rows: Int,
    onLight: Boolean,
    topBias: Float = 0.35f,
    lift: Float = 0.22f,
): DotField? {
    if (cols < 2 || rows < 2 || source.width < 2 || source.height < 2) return null
    val aspect = cols.toFloat() / rows
    var cropW = source.width
    var cropH = (cropW / aspect).toInt()
    if (cropH > source.height) {
        cropH = source.height
        cropW = (cropH * aspect).toInt()
    }
    cropW = cropW.coerceIn(1, source.width)
    cropH = cropH.coerceIn(1, source.height)
    val left = (source.width - cropW) / 2
    val top = ((source.height - cropH) * topBias).toInt()
    val cropped = Bitmap.createBitmap(source, left, top, cropW, cropH)
    val scaled = Bitmap.createScaledBitmap(cropped, cols, rows, true)
    val pixels = IntArray(cols * rows)
    scaled.getPixels(pixels, 0, cols, 0, 0, cols, rows)
    if (scaled !== cropped) scaled.recycle()
    if (cropped !== source) cropped.recycle()
    val tone = FloatArray(pixels.size)
    val ink = IntArray(pixels.size)
    for (i in pixels.indices) {
        val p = pixels[i] or DotBlack
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val contrasted = ((luma - 0.5f) * 1.55f + 0.5f).coerceIn(0f, 1f)
        tone[i] = if (onLight) 1f - contrasted else contrasted
        ink[i] = if (onLight) dotMixArgb(p, DotBlack, 0.3f) else dotMixArgb(p, DotWhite, lift)
    }
    return DotField(cols, rows, tone, ink)
}

internal suspend fun loadDotField(
    context: Context,
    url: String,
    cols: Int,
    rows: Int,
    onLight: Boolean,
    topBias: Float = 0.35f,
    lift: Float = 0.22f,
): DotField? {
    val request = ImageRequest.Builder(context)
        .data(url.artworkAtSize(DotLoadSize))
        .size(DotLoadSize, DotLoadSize)
        .allowHardware(false)
        .build()
    val result = SingletonImageLoader.get(context).execute(request)
    val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return null
    return withContext(Dispatchers.Default) {
        runCatching { buildDotField(bitmap, cols, rows, onLight, topBias, lift) }.getOrNull()
    }
}

@Composable
private fun rememberDotFields(
    urls: List<String>,
    cols: Int,
    rows: Int,
    onLight: Boolean,
): SnapshotStateMap<String, DotField> {
    val context = LocalContext.current
    val fields = remember(cols, rows, onLight) { mutableStateMapOf<String, DotField>() }
    LaunchedEffect(urls, cols, rows, onLight) {
        if (cols < 2 || rows < 2) return@LaunchedEffect
        for (url in urls) {
            if (fields.containsKey(url)) continue
            val built = loadDotField(context, url, cols, rows, onLight) ?: continue
            fields[url] = built
        }
    }
    return fields
}

private fun DrawScope.drawDots(from: DotField, to: DotField?, progress: Float, origin: Offset) {
    val cols = from.cols
    val total = cols * from.rows
    val cell = size.width / cols
    val maxRadius = cell * 0.58f
    val morph = to != null && to.cols == cols && to.rows == from.rows
    if (!morph) {
        for (i in 0 until total) {
            val radius = maxRadius * sqrt(from.tone[i])
            if (radius < DotMinRadius) continue
            drawCircle(
                Color(from.ink[i]),
                radius,
                Offset((i % cols + 0.5f) * cell, (i / cols + 0.5f) * cell),
            )
        }
        return
    }
    val target = to!!
    val ox = origin.x * size.width
    val oy = origin.y * size.height
    val far = maxOf(
        hypot(ox, oy),
        hypot(size.width - ox, oy),
        hypot(ox, size.height - oy),
        hypot(size.width - ox, size.height - oy),
    ).coerceAtLeast(1f)
    for (i in 0 until total) {
        var cx = (i % cols + 0.5f) * cell
        var cy = (i / cols + 0.5f) * cell
        val dx = cx - ox
        val dy = cy - oy
        val dist = hypot(dx, dy)
        val d = dist / far
        val local = dotSmooth((progress * (1f + DotSpread) - d * DotSpread).coerceIn(0f, 1f))
        var tone = from.tone[i] + (target.tone[i] - from.tone[i]) * local
        var ink = dotMixArgb(from.ink[i], target.ink[i], local)
        val wave = 4f * local * (1f - local)
        if (wave > 0.001f) {
            if (dist > 0.5f) {
                val push = wave * cell * 0.9f
                cx += dx / dist * push
                cy += dy / dist * push
            }
            tone = (tone + wave * 0.25f).coerceAtMost(1f)
            ink = dotMixArgb(ink, dotMixArgb(DotVaporMagenta, DotVaporCyan, d), wave * 0.6f)
        }
        val radius = maxRadius * sqrt(tone.coerceIn(0f, 1f))
        if (radius < DotMinRadius) continue
        drawCircle(Color(ink), radius, Offset(cx, cy))
    }
}

@Composable
fun DotMasthead(
    covers: List<String>,
    active: Boolean,
    modifier: Modifier = Modifier,
    scrollOffset: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val background = MaterialTheme.colorScheme.background
    val onLight = background.luminance() > 0.5f
    val reduce = remember { dotAnimationsDisabled(context) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val cellPx = with(density) { DotCellSize.toPx() }
    val cols = if (box.width > 0) (box.width / cellPx).roundToInt().coerceIn(28, 140) else 0
    val rows = if (cols > 0) (box.height.toFloat() / box.width * cols).roundToInt().coerceAtLeast(2) else 0
    val urls = remember(covers) { covers.filter { it.isNotBlank() }.distinct().take(DotMaxCovers) }
    val fields = rememberDotFields(urls, cols, rows, onLight)
    val ready = urls.filter { fields.containsKey(it) }
    var shownUrl by remember { mutableStateOf<String?>(null) }
    var comingUrl by remember { mutableStateOf<String?>(null) }
    var origin by remember { mutableStateOf(Offset(0.5f, 0.4f)) }
    var busy by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val emerge = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val current = shownUrl?.takeIf { fields.containsKey(it) } ?: ready.firstOrNull()

    val advance: (Offset) -> Unit = advance@{ from ->
        if (busy || current == null || ready.size < 2) return@advance
        val next = ready[(ready.indexOf(current) + 1) % ready.size]
        busy = true
        scope.launch {
            origin = from
            comingUrl = next
            progress.snapTo(0f)
            if (reduce) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 24f))
            }
            shownUrl = next
            comingUrl = null
            progress.snapTo(0f)
            busy = false
        }
    }
    val latestAdvance by rememberUpdatedState(advance)

    LaunchedEffect(current != null) {
        if (current == null) return@LaunchedEffect
        if (reduce) emerge.snapTo(1f) else emerge.animateTo(1f, spring(dampingRatio = 1f, stiffness = 40f))
    }

    LaunchedEffect(active, ready.size, reduce) {
        if (!active || reduce || ready.size < 2) return@LaunchedEffect
        while (true) {
            delay(DotHoldMs)
            latestAdvance(Offset(Random.nextFloat(), Random.nextFloat() * 0.8f))
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { box = it },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scrolled = scrollOffset()
                    translationY = scrolled * 0.4f
                    alpha = emerge.value * (1f - scrolled / (size.height.coerceAtLeast(1f) * 0.9f)).coerceIn(0f, 1f)
                }
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestAdvance(Offset(tap.x / size.width, tap.y / size.height))
                    }
                },
        ) {
            val a = current?.let { fields[it] }
            if (a != null) {
                val b = comingUrl?.let { fields[it] }
                drawDots(a, b, progress.value, origin)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val reach = size.width.coerceAtLeast(1f)
                    drawRect(
                        Brush.radialGradient(
                            0f to Color(DotVaporMagenta).copy(alpha = if (onLight) 0.10f else 0.20f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 1.02f),
                            radius = reach * 0.9f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            0f to Color(DotVaporCyan).copy(alpha = if (onLight) 0.08f else 0.14f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.95f, 0f),
                            radius = reach * 0.7f,
                        ),
                    )
                },
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to background.copy(alpha = 0.55f),
                        0.55f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to background.copy(alpha = 0.5f),
                        0.3f to Color.Transparent,
                        0.62f to background.copy(alpha = 0.3f),
                        1f to background,
                    ),
                ),
        )
        content()
    }
}

@Composable
fun DotColophon(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    height: Dp = 380.dp,
) {
    val density = LocalDensity.current
    val background = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val onLight = background.luminance() > 0.5f
    var box by remember { mutableStateOf(IntSize.Zero) }
    val cellPx = with(density) { DotCellSize.toPx() }
    val cols = if (box.width > 0) (box.width / cellPx).roundToInt().coerceIn(28, 140) else 0
    val rows = if (cols > 0) (box.height.toFloat() / box.width * cols).roundToInt().coerceAtLeast(2) else 0
    val urls = remember(coverUrl) { listOfNotNull(coverUrl?.takeIf { it.isNotBlank() }) }
    val fields = rememberDotFields(urls, cols, rows, onLight)
    val emerge = remember { Animatable(0f) }
    val field = urls.firstOrNull()?.let { fields[it] }
    LaunchedEffect(field != null) {
        if (field != null) emerge.animateTo(1f, spring(dampingRatio = 1f, stiffness = 30f))
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .onSizeChanged { box = it },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = emerge.value }) {
            if (field != null) drawDots(field, null, 0f, Offset.Zero)
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to background,
                        0.45f to Color.Transparent,
                        0.78f to background.copy(alpha = 0.55f),
                        1f to background,
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "フ",
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                color = ink.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "FRIKIMUSIC",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 5.sp,
                color = ink.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
