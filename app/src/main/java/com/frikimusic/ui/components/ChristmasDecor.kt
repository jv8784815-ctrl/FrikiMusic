package com.frikimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ambientación navideña de toda la app: escarcha arriba, copos de nieve dibujados a línea,
 * una guirnalda de luces que parpadea despacio y nieve cayendo en tres planos de profundidad.
 * No recibe toques: se pinta por encima del contenido y deja pasar todos los gestos.
 */
@Composable
fun ChristmasDecor(modifier: Modifier = Modifier) {
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        // ~30 fps: a la vista es igual de fluido y gasta bastante menos batería.
        var start = -1L
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (start < 0) start = now
                if (now - last >= 30_000_000L) {
                    last = now
                    clock.longValue = now - start
                }
            }
        }
    }
    val flakes = remember { buildFlakes() }
    val swags = remember { buildGarland() }

    // El tiempo solo se lee dentro del dibujo: cada fotograma repinta, no recompone.
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = clock.longValue / 1_000_000_000f
        drawFrost()
        SnowflakeArt.forEach { drawSnowflakeArt(it, t) }
        swags.forEach { drawSwag(it, t) }
        drawSnow(flakes, t)
    }
}

// ── Nieve ───────────────────────────────────────────────────────────────────────────────────

private class Flake(
    val x: Float,
    val y0: Float,
    val depth: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
)

private fun buildFlakes(): List<Flake> {
    val rnd = Random(1224)
    return List(74) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            depth = rnd.nextFloat().pow(1.5f),
            swayAmp = 6f + rnd.nextFloat() * 16f,
            swayFreq = 0.35f + rnd.nextFloat() * 0.8f,
            phase = rnd.nextFloat() * 6.28f,
        )
    }
}

private fun DrawScope.drawSnow(flakes: List<Flake>, t: Float) {
    val w = size.width
    val h = size.height
    val margin = 24.dp.toPx()
    val span = h + margin * 2
    flakes.forEach { f ->
        val r = lerp(1.0.dp.toPx(), 4.4.dp.toPx(), f.depth)
        val speed = lerp(15.dp.toPx(), 58.dp.toPx(), f.depth)
        val y = ((f.y0 * span + t * speed) % span) - margin
        val drift = t * 6.dp.toPx() * (0.35f + f.depth)
        val x = (((f.x * w + drift + sin(t * f.swayFreq + f.phase) * f.swayAmp.dp.toPx()) % w) + w) % w
        val center = Offset(x, y)
        if (r < 2.4.dp.toPx()) {
            // Copos lejanos: puntos nítidos y pequeños.
            drawCircle(Color.White.copy(alpha = 0.50f + 0.30f * f.depth), r, center)
        } else {
            // Copos cercanos: desenfocados, como si estuvieran fuera de foco.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.22f), Color.Transparent),
                    center = center,
                    radius = r * 1.7f,
                ),
                radius = r * 1.7f,
                center = center,
            )
        }
    }
}

// ── Escarcha y copos dibujados a línea ──────────────────────────────────────────────────────

private fun DrawScope.drawFrost() {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFBFD9FF).copy(alpha = 0.11f), Color.Transparent),
            startY = 0f,
            endY = 190.dp.toPx(),
        ),
        size = Size(size.width, 190.dp.toPx()),
    )
}

private class FlakeArt(
    val xFraction: Float,
    val yDp: Float,
    val radiusDp: Float,
    val startDeg: Float,
    val degPerSecond: Float,
    val alpha: Float,
)

private val SnowflakeArt = listOf(
    FlakeArt(0.04f, 36f, 76f, 12f, 1.6f, 0.20f),
    FlakeArt(0.94f, 100f, 46f, 40f, -2.2f, 0.16f),
    FlakeArt(0.63f, 24f, 22f, 5f, 3.0f, 0.15f),
    FlakeArt(0.27f, 74f, 15f, 20f, -3.5f, 0.12f),
    FlakeArt(0.81f, 20f, 30f, 0f, 2.0f, 0.13f),
)

private fun DrawScope.drawSnowflakeArt(a: FlakeArt, t: Float) {
    val center = Offset(
        x = size.width * a.xFraction,
        y = a.yDp.dp.toPx() + sin(t * 0.35f + a.xFraction * 9f) * 2.5.dp.toPx(),
    )
    snowflake(
        center = center,
        radius = a.radiusDp.dp.toPx(),
        rotation = (a.startDeg + a.degPerSecond * t) * (PI.toFloat() / 180f),
        color = Color(0xFFDDEBFF).copy(alpha = a.alpha),
        stroke = 1.3.dp.toPx(),
    )
}

private fun DrawScope.snowflake(center: Offset, radius: Float, rotation: Float, color: Color, stroke: Float) {
    fun dir(angle: Float) = Offset(cos(angle), sin(angle))
    for (i in 0 until 6) {
        val angle = rotation + i * (PI.toFloat() / 3f)
        val d = dir(angle)
        drawLine(color, center, center + d * radius, stroke, StrokeCap.Round)
        // Ramas laterales: dos pares, el de fuera más corto, como un cristal real.
        listOf(0.38f to 0.30f, 0.62f to 0.21f).forEach { (pos, len) ->
            val base = center + d * (radius * pos)
            listOf(-1f, 1f).forEach { side ->
                val branch = dir(angle + side * 0.92f)
                drawLine(color, base, base + branch * (radius * len), stroke, StrokeCap.Round)
            }
        }
        // Horquilla en la punta.
        val tip = center + d * (radius * 0.84f)
        listOf(-1f, 1f).forEach { side ->
            val fork = dir(angle + side * 0.6f)
            drawLine(color, tip, tip + fork * (radius * 0.16f), stroke, StrokeCap.Round)
        }
    }
    drawCircle(color, radius = stroke * 1.4f, center = center)
}

// ── Guirnalda de luces ──────────────────────────────────────────────────────────────────────

private class Bulb(
    val t: Float,
    val color: Color,
    val size: Float,
    val phase: Float,
    val speed: Float,
)

private class Swag(
    val x0: Float,
    val x1: Float,
    val sagDp: Float,
    val bulbs: List<Bulb>,
)

private val BulbColors = listOf(
    Color(0xFFD9534B), // rojo apagado
    Color(0xFFFFD79A), // blanco cálido
    Color(0xFFF2AE45), // ámbar
    Color(0xFF6FBF7E), // verde
    Color(0xFF8DB8F0), // azul hielo
    Color(0xFFFFD79A),
)

private fun buildGarland(): List<Swag> {
    val rnd = Random(2512)
    // Puntos de sujeción irregulares (nadie cuelga una guirnalda con regla).
    val anchors = listOf(-0.03f, 0.24f + rnd.nextFloat() * 0.04f, 0.50f + rnd.nextFloat() * 0.04f, 0.76f + rnd.nextFloat() * 0.03f, 1.03f)
    var colorIndex = rnd.nextInt(BulbColors.size)
    return anchors.zipWithNext().map { (a, b) ->
        val count = 5 + rnd.nextInt(2)
        val bulbs = List(count) { i ->
            colorIndex = (colorIndex + 1 + rnd.nextInt(2)) % BulbColors.size
            Bulb(
                t = ((i + 1f) / (count + 1f) + (rnd.nextFloat() - 0.5f) * 0.05f).coerceIn(0.06f, 0.94f),
                color = BulbColors[colorIndex],
                size = 0.85f + rnd.nextFloat() * 0.3f,
                phase = rnd.nextFloat() * 6.28f,
                speed = 0.6f + rnd.nextFloat() * 1.0f,
            )
        }
        Swag(a, b, sagDp = 13f + rnd.nextFloat() * 7f, bulbs = bulbs)
    }
}

private fun DrawScope.drawSwag(swag: Swag, t: Float) {
    val y0 = -2.dp.toPx()
    val p0 = Offset(swag.x0 * size.width, y0)
    val p2 = Offset(swag.x1 * size.width, y0)
    val p1 = Offset((p0.x + p2.x) / 2f, y0 + swag.sagDp.dp.toPx() * 2f)

    // Cable: curva cuadrática (pasada a cúbica, que Compose dibuja en todas las versiones).
    val wire = Path().apply {
        moveTo(p0.x, p0.y)
        cubicTo(
            p0.x + (p1.x - p0.x) * 2f / 3f, p0.y + (p1.y - p0.y) * 2f / 3f,
            p2.x + (p1.x - p2.x) * 2f / 3f, p2.y + (p1.y - p2.y) * 2f / 3f,
            p2.x, p2.y,
        )
    }
    drawPath(wire, Color(0xFF0E1511).copy(alpha = 0.78f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))

    swag.bulbs.forEach { bulb ->
        val u = bulb.t
        val x = (1 - u) * (1 - u) * p0.x + 2 * (1 - u) * u * p1.x + u * u * p2.x
        val y = (1 - u) * (1 - u) * p0.y + 2 * (1 - u) * u * p1.y + u * u * p2.y
        val glow = 0.72f + 0.28f * sin(t * bulb.speed + bulb.phase)
        val radius = 3.3.dp.toPx() * bulb.size

        // Casquillo
        val socketH = 3.4.dp.toPx()
        drawRect(
            color = Color(0xFF1A211C),
            topLeft = Offset(x - 1.3.dp.toPx(), y),
            size = Size(2.6.dp.toPx(), socketH),
        )
        val center = Offset(x, y + socketH + radius * 0.9f)

        // Halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bulb.color.copy(alpha = 0.42f * glow), Color.Transparent),
                center = center,
                radius = radius * 5.2f,
            ),
            radius = radius * 5.2f,
            center = center,
        )
        // Cristal y brillo
        drawCircle(bulb.color.copy(alpha = 0.55f + 0.45f * glow), radius, center)
        drawCircle(Color.White.copy(alpha = 0.55f * glow), radius * 0.32f, center + Offset(-radius * 0.3f, -radius * 0.3f))
    }
}
