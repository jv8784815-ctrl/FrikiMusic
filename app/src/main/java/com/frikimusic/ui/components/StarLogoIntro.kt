package com.frikimusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Para que la intro corra una sola vez por proceso (no se repite al rotar la pantalla). */
object StartupIntroGate {
    @Volatile
    var consumed = false
}

/**
 * Datos de la animación en arreglos planos (sin objetos por estrella) para que dibujar ~400
 * estrellas por cuadro no genere basura.
 *
 * Los destinos salen de muestrear el logo REAL de la app, así que si cambias el ícono la intro
 * dibuja el logo nuevo sin tocar nada.
 */
private class StarField(
    val count: Int,
    // Destino en píxeles del logo recortado, relativo a su centro.
    val tx: FloatArray,
    val ty: FloatArray,
    // Origen: ángulo y fracción del radio de pantalla.
    val startAngle: FloatArray,
    val startRadius: FloatArray,
    val delay: FloatArray,
    val swirl: FloatArray,
    val size: FloatArray,
    val phase: FloatArray,
    val warmth: FloatArray,
    val links: IntArray,
    val ambientX: FloatArray,
    val ambientY: FloatArray,
    val ambientPhase: FloatArray,
    val logo: ImageBitmap,
    val logoW: Int,
    val logoH: Int,
)

private const val TRAVEL_MS = 2600
private const val HOLD_MS = 320L
private const val FADE_OUT_MS = 380

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun buildStarField(context: Context): StarField? {
    val src = BitmapFactory.decodeResource(context.resources, R.drawable.app_icon_classic_fg) ?: return null
    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    src.recycle()

    // Cobertura 0..1: sirve tanto si el ícono es oscuro sobre blanco como sobre transparente.
    val cov = FloatArray(w * h)
    var minX = w; var minY = h; var maxX = -1; var maxY = -1
    for (y in 0 until h) for (x in 0 until w) {
        val c = px[y * w + x]
        val a = (c ushr 24) / 255f
        val lum = (0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)) / 255f
        val v = a * ((0.75f - lum) / 0.5f).coerceIn(0f, 1f)
        cov[y * w + x] = v
        if (v > 0.5f) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
    }
    if (maxX < 0) return null
    val pad = 6
    minX = max(0, minX - pad); minY = max(0, minY - pad)
    maxX = min(w - 1, maxX + pad); maxY = min(h - 1, maxY + pad)
    val lw = maxX - minX + 1
    val lh = maxY - minY + 1

    // Logo en blanco con alfa = cobertura; después se tiñe con el color del tema.
    val mask = IntArray(lw * lh)
    for (y in 0 until lh) for (x in 0 until lw) {
        val a = (cov[(y + minY) * w + (x + minX)] * 255f).toInt().coerceIn(0, 255)
        mask[y * lw + x] = (a shl 24) or 0x00FFFFFF
    }
    val logoBmp = Bitmap.createBitmap(mask, lw, lh, Bitmap.Config.ARGB_8888)

    // Estrellas repartidas con distancia mínima (se ve como constelación, no como ruido).
    val rnd = Random(7)
    val minDist = max(lw, lh) * 0.034f
    val maxStars = 420
    val xs = ArrayList<Float>(maxStars)
    val ys = ArrayList<Float>(maxStars)
    var tries = 0
    while (xs.size < maxStars && tries < 30_000) {
        tries++
        val x = rnd.nextInt(lw)
        val y = rnd.nextInt(lh)
        if (cov[(y + minY) * w + (x + minX)] < 0.6f) continue
        var ok = true
        for (i in xs.indices) {
            if (hypot(xs[i] - x, ys[i] - y) < minDist) { ok = false; break }
        }
        if (ok) { xs.add(x.toFloat()); ys.add(y.toFloat()) }
    }
    val n = xs.size
    if (n < 40) return null

    val tx = FloatArray(n) { xs[it] - lw / 2f }
    val ty = FloatArray(n) { ys[it] - lh / 2f }

    // Orígenes distintos en cada arranque; el logo final siempre es el mismo.
    val live = Random(System.nanoTime())
    val startAngle = FloatArray(n) { live.nextFloat() * (2f * PI.toFloat()) }
    val startRadius = FloatArray(n) { 0.55f + live.nextFloat() * 0.6f }
    // Las estrellas más cercanas al centro llegan primero: el logo "cuaja" desde adentro.
    val delay = FloatArray(n) { i ->
        val d = hypot(tx[i], ty[i]) / (max(lw, lh) * 0.6f)
        (0.02f + d.coerceIn(0f, 1f) * 0.10f + live.nextFloat() * 0.10f)
    }
    // Giro casi siempre en el mismo sentido: se siente como un remolino y no como un enjambre.
    val swirl = FloatArray(n) { 0.35f + live.nextFloat() * 0.75f }
    val size = FloatArray(n) { 0.9f + live.nextFloat() * live.nextFloat() * 2.4f }
    val phase = FloatArray(n) { live.nextFloat() * 6.2832f }
    val warmth = FloatArray(n) { live.nextFloat() }

    // Uniones: cada estrella se enlaza con hasta 2 vecinas cercanas.
    val link = ArrayList<Int>()
    val reach = minDist * 1.6f
    for (i in 0 until n) {
        var made = 0
        val order = (0 until n).filter { it != i }
            .sortedBy { hypot(tx[it] - tx[i], ty[it] - ty[i]) }
        for (j in order) {
            if (made >= 2) break
            val d = hypot(tx[j] - tx[i], ty[j] - ty[i])
            if (d > reach) break
            if (j > i) { link.add(i); link.add(j); made++ }
        }
    }

    val ambient = 36
    return StarField(
        count = n,
        tx = tx, ty = ty,
        startAngle = startAngle, startRadius = startRadius,
        delay = delay, swirl = swirl, size = size, phase = phase, warmth = warmth,
        links = link.toIntArray(),
        ambientX = FloatArray(ambient) { live.nextFloat() },
        ambientY = FloatArray(ambient) { live.nextFloat() },
        ambientPhase = FloatArray(ambient) { live.nextFloat() * 6.2832f },
        logo = logoBmp.asImageBitmap(),
        logoW = lw,
        logoH = lh,
    )
}

/**
 * Intro de arranque: puntos de luz entran girando desde los bordes, se enlazan entre sí como una
 * constelación y se funden en el logo de FrikiMusic. Toca la pantalla para saltarla.
 * Se puede desactivar en Ajustes > Apariencia > Animación de inicio.
 */
@Composable
fun StarLogoIntro(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground

    var field by remember { mutableStateOf<StarField?>(null) }
    val progress = remember { Animatable(0f) }
    val overall = remember { Animatable(1f) }
    var skip by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val built = withContext(Dispatchers.Default) { runCatching { buildStarField(context) }.getOrNull() }
        if (built == null) onFinished() else field = built
    }
    LaunchedEffect(field) {
        if (field == null) return@LaunchedEffect
        progress.animateTo(1f, tween(TRAVEL_MS, easing = LinearEasing))
        delay(HOLD_MS)
        overall.animateTo(0f, tween(FADE_OUT_MS))
        onFinished()
    }
    LaunchedEffect(skip) {
        if (!skip) return@LaunchedEffect
        overall.animateTo(0f, tween(220))
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .alpha(overall.value)
            .background(bg)
            .pointerInput(Unit) { detectTapGestures { skip = true } },
    ) {
        val f = field ?: return@BoxWithConstraints
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.44f
            val logoDrawH = min(h * 0.28f, w * 0.50f)
            val s = logoDrawH / f.logoH
            val halfDiag = hypot(w, h) / 2f
            val dp1 = density
            val intro = smooth(p / 0.08f)
            val fill = smooth((p - 0.74f) / 0.22f)
            val linkAlpha = smooth((p - 0.50f) / 0.26f) * (1f - fill)

            // Estrellas de fondo: solo titilan y se apagan cuando aparece el logo.
            for (i in f.ambientX.indices) {
                val tw = 0.5f + 0.5f * sin(f.ambientPhase[i] + p * 14f)
                val a = intro * tw * 0.35f * (1f - fill)
                if (a > 0.01f) {
                    drawCircle(
                        color = ink.copy(alpha = a),
                        radius = 0.9f * dp1,
                        center = Offset(f.ambientX[i] * w, f.ambientY[i] * h),
                    )
                }
            }

            // Brillo detrás del logo.
            val glow = smooth((p - 0.55f) / 0.35f) * (0.55f + 0.45f * sin(p * 9f)) * 0.5f
            if (glow > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = glow * 0.55f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = logoDrawH * 1.1f,
                    ),
                    radius = logoDrawH * 1.1f,
                    center = Offset(cx, cy),
                )
            }

            val posX = FloatArray(f.count)
            val posY = FloatArray(f.count)
            val prog = FloatArray(f.count)

            for (i in 0 until f.count) {
                val u = ((p - f.delay[i]) / 0.50f).coerceIn(0f, 1f)
                prog[i] = u
                val e = 1f - (1f - u) * (1f - u) * (1f - u)

                val targetX = cx + f.tx[i] * s
                val targetY = cy + f.ty[i] * s
                val startX = cx + cos(f.startAngle[i]) * halfDiag * f.startRadius[i]
                val startY = cy + sin(f.startAngle[i]) * halfDiag * f.startRadius[i]
                val dx = targetX - startX
                val dy = targetY - startY
                val dist = max(1f, hypot(dx, dy))
                val ctrlX = (startX + targetX) / 2f + (-dy / dist) * f.swirl[i] * dist * 0.42f
                val ctrlY = (startY + targetY) / 2f + (dx / dist) * f.swirl[i] * dist * 0.42f

                fun bx(t: Float) = (1 - t) * (1 - t) * startX + 2 * (1 - t) * t * ctrlX + t * t * targetX
                fun by(t: Float) = (1 - t) * (1 - t) * startY + 2 * (1 - t) * t * ctrlY + t * t * targetY

                val x = bx(e)
                val y = by(e)
                posX[i] = x
                posY[i] = y

                val tw = 0.65f + 0.35f * sin(f.phase[i] + p * 38f)
                val settle = if (u >= 1f) 1f else 0f
                val a = intro *
                    (0.28f + 0.72f * min(1f, u * 4f)) *
                    (tw * (1f - settle) + (0.85f + 0.15f * tw) * settle) *
                    (1f - 0.9f * fill)
                if (a <= 0.01f) continue

                val color = lerp(accent, ink, f.warmth[i] * 0.6f)
                val r = f.size[i] * dp1 * (1f - 0.55f * fill)

                // Estela corta mientras viaja.
                if (u in 0.001f..0.97f) {
                    val e0 = max(0f, e - 0.075f)
                    drawLine(
                        color = color.copy(alpha = a * 0.45f * (1f - u)),
                        start = Offset(bx(e0), by(e0)),
                        end = Offset(x, y),
                        strokeWidth = r * 0.8f,
                    )
                }
                if (f.size[i] > 2.2f) {
                    drawCircle(color.copy(alpha = a * 0.22f), radius = r * 3.2f, center = Offset(x, y))
                    val g = r * 3.4f
                    drawLine(color.copy(alpha = a * 0.55f), Offset(x - g, y), Offset(x + g, y), strokeWidth = 0.7f * dp1)
                    drawLine(color.copy(alpha = a * 0.55f), Offset(x, y - g), Offset(x, y + g), strokeWidth = 0.7f * dp1)
                }
                drawCircle(color.copy(alpha = a), radius = r, center = Offset(x, y))
            }

            // Uniones entre estrellas que ya llegaron.
            if (linkAlpha > 0.01f) {
                var k = 0
                while (k < f.links.size) {
                    val a = f.links[k]
                    val b = f.links[k + 1]
                    val ready = min(prog[a], prog[b])
                    if (ready > 0.9f) {
                        drawLine(
                            color = lerp(accent, ink, 0.35f).copy(alpha = linkAlpha * 0.5f * smooth((ready - 0.9f) / 0.1f)),
                            start = Offset(posX[a], posY[a]),
                            end = Offset(posX[b], posY[b]),
                            strokeWidth = 0.8f * dp1,
                        )
                    }
                    k += 2
                }
            }

            // Logo sólido que se funde sobre la constelación.
            if (fill > 0.001f) {
                val sc = 0.94f + 0.06f * fill
                scale(sc, sc, pivot = Offset(cx, cy)) {
                    drawImage(
                        image = f.logo,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(f.logoW, f.logoH),
                        dstOffset = IntOffset((cx - f.logoW * s / 2f).toInt(), (cy - f.logoH * s / 2f).toInt()),
                        dstSize = IntSize((f.logoW * s).toInt(), (f.logoH * s).toInt()),
                        alpha = fill,
                        colorFilter = ColorFilter.tint(lerp(accent, ink, 0.15f)),
                    )
                }
            }
        }

        // El logo va centrado al 44% de la altura; el texto queda justo debajo.
        val logoBottom = maxHeight * 0.44f + minOf(maxHeight * 0.28f, maxWidth * 0.50f) / 2f
        Text(
            text = "FRIKIMUSIC",
            color = ink.copy(alpha = 0.6f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = logoBottom + 30.dp)
                .alpha(smooth((progress.value - 0.82f) / 0.16f)),
        )
    }
}
