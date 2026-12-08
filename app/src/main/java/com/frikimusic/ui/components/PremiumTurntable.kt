package com.frikimusic.ui.components

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Escena del tocadiscos "premium". Todo se dibuja en un lienzo lógico de 450 x 600
 * y se escala al ancho disponible, así se ve igual en cualquier pantalla.
 */

private const val SW = 450f
private const val SH = 600f
private val VC = Offset(300f, 300f)          // centro del vinilo
private val PIVOT = Offset(392f, 90f)        // pivote del brazo
private const val PLAY_DEG = 144.2f          // ángulo del brazo reproduciendo
private const val REST_DEG = 181f            // ángulo del brazo en reposo (fuera del disco)
private const val ARM_L = 228.3f             // largo del tubo
private const val HS_OFFSET = -24f           // giro del portacápsula respecto al tubo
private const val SPIN_DEG_PER_SEC = 70f

private val LabelCyan = Color(0xFF46CDE0)
private val LabelBlue = Color(0xFF4FB4E8)
private val LabelIndigo = Color(0xFF6B72F0)

// ---------------------------------------------------------------------------------------
// Vinilo
// ---------------------------------------------------------------------------------------

/** Dibuja el disco completo (surcos, pistas, etiqueta con texto y フ) centrado en [VC] con radio 250. */
internal fun DrawScope.drawRecordFace() {
    val c = VC
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF1A1E29),
            0.55f to Color(0xFF0B0D14),
            1f to Color(0xFF05060A),
            center = c,
            radius = 250f,
        ),
        radius = 250f,
        center = c,
    )

    // Surcos finos con variación determinista de brillo
    var i = 0
    var r = 112f
    while (r < 246f) {
        val a = 0.025f + ((i * 37) % 11) / 11f * 0.05f
        drawCircle(Color.White.copy(alpha = a), radius = r, center = c, style = Stroke(width = 0.45f))
        r += 1.35f
        i++
    }
    // Separaciones entre pistas
    listOf(128f, 160f, 196f, 226f).forEach { g ->
        drawCircle(Color.Black.copy(alpha = 0.55f), radius = g, center = c, style = Stroke(width = 3.2f))
        drawCircle(Color.White.copy(alpha = 0.10f), radius = g + 2.2f, center = c, style = Stroke(width = 0.5f))
    }
    drawCircle(Color.White.copy(alpha = 0.10f), radius = 249f, center = c, style = Stroke(width = 1f))
    drawCircle(Color(0xFF04050A), radius = 107f, center = c)

    // Etiqueta
    drawCircle(
        brush = Brush.linearGradient(
            listOf(LabelCyan, LabelBlue, LabelIndigo),
            start = Offset(215f, 215f),
            end = Offset(385f, 385f),
        ),
        radius = 85f,
        center = c,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(270f, 275f),
            radius = 68f,
        ),
        radius = 85f,
        center = c,
    )
    drawCircle(Color.White.copy(alpha = 0.55f), radius = 84f, center = c, style = Stroke(width = 1f))
    drawCircle(
        Color.White.copy(alpha = 0.22f),
        radius = 76f,
        center = c,
        style = Stroke(width = 0.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 3f))),
    )
    drawCircle(Color.White.copy(alpha = 0.28f), radius = 34f, center = c, style = Stroke(width = 0.6f))

    // Textos de la etiqueta
    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(224, 255, 255, 255)
            textSize = 8.4f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.3f
        }
        val arc = android.graphics.Path().apply { addArc(RectF(236f, 236f, 364f, 364f), 180f, 359f) }
        nc.drawTextOnPath("FRIKIMUSIC · ESTÉREO · 33⅓ RPM", arc, 4f, 0f, ring)

        val side = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(180, 255, 255, 255)
            textSize = 6.8f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.45f
        }
        nc.drawText("LADO A", 300f, 344f, side)

        val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        nc.drawText("フ", 300f, 287f, glyph)
    }

    drawCircle(Color(0xFF04060B), radius = 9f, center = c)
    drawCircle(Color.White.copy(alpha = 0.35f), radius = 9f, center = c, style = Stroke(width = 0.8f))
}

/** Disco girando en bucle. Útil como adorno en otras pantallas. */
@Composable
fun PremiumVinylDisc(modifier: Modifier = Modifier, spinSeconds: Int = 28) {
    val transition = rememberInfiniteTransition(label = "premiumVinylDisc")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(spinSeconds * 1000, easing = LinearEasing)),
        label = "discAngle",
    )
    Canvas(modifier.graphicsLayer { rotationZ = angle }) {
        scale(size.minDimension / 500f, Offset.Zero) {
            translate(-50f, -50f) { drawRecordFace() }
        }
    }
}

// ---------------------------------------------------------------------------------------
// Brazo
// ---------------------------------------------------------------------------------------

private fun tubeBrush(h: Float) = Brush.verticalGradient(
    0f to Color(0xFF6E7688),
    0.35f to Color(0xFFF4F7FD),
    0.55f to Color(0xFFC3CADB),
    1f to Color(0xFF4D5465),
    startY = -h,
    endY = h,
)

private fun stylusPoint(deg: Float): Offset {
    val a = Math.toRadians(deg.toDouble())
    val b = Math.toRadians((deg + HS_OFFSET).toDouble())
    return Offset(
        PIVOT.x + ARM_L * cos(a).toFloat() + 57.6f * cos(b).toFloat(),
        PIVOT.y + ARM_L * sin(a).toFloat() + 57.6f * sin(b).toFloat(),
    )
}

private fun DrawScope.drawPod() {
    withTransform({ translate(PIVOT.x, PIVOT.y); rotate(PLAY_DEG, Offset.Zero) }) {
        for (k in 3 downTo 0) {
            val g = k * 3.5f
            drawRoundRect(
                Color.Black.copy(alpha = 0.10f),
                topLeft = Offset(-66f - g + 5f, -46f - g + 12f),
                size = Size(118f + 2 * g, 92f + 2 * g),
                cornerRadius = CornerRadius(30f + g),
            )
        }
        drawRoundRect(Color(0xFF0D1017), Offset(-66f, -46f), Size(118f, 92f), CornerRadius(30f))
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.06f), Color(0xFF8EA2FF).copy(alpha = 0.18f)),
                start = Offset(-66f, -46f),
                end = Offset(52f, 46f),
            ),
            topLeft = Offset(-66f, -46f),
            size = Size(118f, 92f),
            cornerRadius = CornerRadius(30f),
            style = Stroke(width = 1.2f),
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.05f),
            Offset(-62f, -42f),
            Size(110f, 84f),
            CornerRadius(26f),
            style = Stroke(width = 0.8f),
        )
        listOf(-30f, 30f).forEach { y ->
            drawCircle(Color(0xFF1B2030), radius = 2.6f, center = Offset(30f, y))
            drawCircle(Color.White.copy(alpha = 0.25f), radius = 2.6f, center = Offset(30f, y), style = Stroke(width = 0.6f))
            drawLine(Color.Black, Offset(28.6f, y), Offset(31.4f, y), strokeWidth = 0.8f)
        }
    }
}

private fun DrawScope.drawArmShadow(deg: Float, lift: Float) {
    val dx = 4f + 14f * lift
    val dy = 10f + 22f * lift
    for (k in 0..2) {
        val g = k * 2.4f
        val a = 0.13f - k * 0.03f
        withTransform({ translate(PIVOT.x + dx, PIVOT.y + dy); rotate(deg, Offset.Zero) }) {
            drawRoundRect(
                Color.Black.copy(alpha = a),
                Offset(-72f - g, -4.4f - g),
                Size(ARM_L + 72f + 2 * g - 6f, 8.8f + 2 * g),
                CornerRadius(4f + g),
            )
            drawRoundRect(
                Color.Black.copy(alpha = a),
                Offset(-62f - g, -14.5f - g),
                Size(34f + 2 * g, 29f + 2 * g),
                CornerRadius(5f + g),
            )
            withTransform({ translate(ARM_L, 0f); rotate(HS_OFFSET, Offset.Zero) }) {
                drawRoundRect(
                    Color.Black.copy(alpha = a),
                    Offset(2f - g, -9f - g),
                    Size(52f + 2 * g, 18f + 2 * g),
                    CornerRadius(5f + g),
                )
            }
        }
    }
}

private fun DrawScope.drawTonearm(deg: Float) {
    withTransform({ translate(PIVOT.x, PIVOT.y); rotate(deg, Offset.Zero) }) {
        // Eje del contrapeso
        drawRoundRect(tubeBrush(3.2f), Offset(-72f, -3.2f), Size(74f, 6.4f), CornerRadius(3f))

        // Contrapeso con moleteado
        drawRoundRect(
            Brush.verticalGradient(
                0f to Color(0xFF3A4152),
                0.3f to Color(0xFF7C8497),
                0.5f to Color(0xFF2A303D),
                1f to Color(0xFF0C0F16),
                startY = -14.5f,
                endY = 14.5f,
            ),
            Offset(-62f, -14.5f),
            Size(34f, 29f),
            CornerRadius(5f),
        )
        var x = -60f
        while (x <= -30f) {
            drawLine(Color.Black.copy(alpha = 0.35f), Offset(x, -14f), Offset(x, 14f), strokeWidth = 0.7f)
            drawLine(Color.White.copy(alpha = 0.07f), Offset(x + 1.2f, -14f), Offset(x + 1.2f, 14f), strokeWidth = 0.5f)
            x += 3f
        }
        drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(-62f, -14.5f), Size(34f, 29f), CornerRadius(5f), style = Stroke(width = 0.8f))
        drawRoundRect(tubeBrush(12f), Offset(-65f, -12f), Size(4f, 24f), CornerRadius(2f))
        drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(-62f, -14.5f), Size(34f, 4f), CornerRadius(2f))

        // Tubo con estrechamiento y brillo
        val tube = Path().apply {
            moveTo(0f, -4.4f)
            lineTo(ARM_L - 6f, -3.1f)
            lineTo(ARM_L - 6f, 3.1f)
            lineTo(0f, 4.4f)
            close()
        }
        drawPath(tube, tubeBrush(4.4f))
        drawLine(
            Color.White.copy(alpha = 0.75f),
            Offset(6f, -1.7f),
            Offset(ARM_L - 12f, -1.3f),
            strokeWidth = 0.7f,
            cap = StrokeCap.Round,
        )

        // Anillos de sujeción
        listOf(58f to 5f, 124f to 3.4f).forEach { (px, w) ->
            drawRoundRect(Color(0xFF2A3040), Offset(px, -5.6f), Size(w, 11.2f), CornerRadius(1.6f))
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(px, -5.6f), Size(w, 11.2f), CornerRadius(1.6f), style = Stroke(width = 0.6f))
        }

        // Collar moleteado
        drawRoundRect(tubeBrush(6.4f), Offset(ARM_L - 8f, -6.4f), Size(10f, 12.8f), CornerRadius(2.2f))
        listOf(ARM_L - 5f, ARM_L - 2.5f, ARM_L).forEach { lx ->
            drawLine(Color.Black.copy(alpha = 0.35f), Offset(lx, -6.4f), Offset(lx, 6.4f), strokeWidth = 0.6f)
        }

        // Portacápsula + cápsula
        withTransform({ translate(ARM_L, 0f); rotate(HS_OFFSET, Offset.Zero) }) {
            // levanta-dedo
            val finger = Path().apply {
                moveTo(14f, 6.5f)
                cubicTo(14f, 15f, 10f, 22f, 3f, 25f)
            }
            drawPath(finger, Color(0xFFC9D0E0), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
            drawPath(finger, Color.White.copy(alpha = 0.35f), style = Stroke(width = 0.6f, cap = StrokeCap.Round))

            // placa
            val plate = Path().apply {
                moveTo(2f, -6.5f)
                lineTo(40f, -10f)
                quadraticTo(44f, -10f, 44f, -6f)
                lineTo(44f, 6f)
                quadraticTo(44f, 10f, 40f, 10f)
                lineTo(2f, 6.5f)
                close()
            }
            drawPath(
                plate,
                Brush.verticalGradient(0f to Color(0xFF2C3344), 1f to Color(0xFF0F131D), startY = -10f, endY = 10f),
            )
            drawPath(plate, Color.White.copy(alpha = 0.18f), style = Stroke(width = 0.7f))
            drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(6f, -4f), Size(26f, 1.2f), CornerRadius(0.6f))

            // cuerpo de la cápsula
            drawRoundRect(Color(0xFF10131C), Offset(22f, -8.2f), Size(31f, 16.4f), CornerRadius(2.4f))
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(22f, -8.2f), Size(31f, 16.4f), CornerRadius(2.4f), style = Stroke(width = 0.7f))
            drawRoundRect(
                Brush.linearGradient(
                    listOf(Color(0xFF8A98FF), Color(0xFF4E5FE0)),
                    start = Offset(25f, -5.6f),
                    end = Offset(46f, 5.6f),
                ),
                Offset(25f, -5.6f),
                Size(21f, 11.2f),
                CornerRadius(1.6f),
            )
            drawRoundRect(Color.White.copy(alpha = 0.30f), Offset(25f, -5.6f), Size(21f, 3.2f), CornerRadius(1.4f))

            // pines de colores
            drawCircle(Color(0xFFE5484D), 1.25f, Offset(21f, -4.6f))
            drawCircle(Color(0xFFF2F4F8), 1.25f, Offset(21f, -1.55f))
            drawCircle(Color(0xFF3FBF72), 1.25f, Offset(21f, 1.55f))
            drawCircle(Color(0xFF4A7DFF), 1.25f, Offset(21f, 4.6f))

            // aguja
            val needle = Path().apply {
                moveTo(53f, -1.4f)
                lineTo(57.5f, 0f)
                lineTo(53f, 1.4f)
                close()
            }
            drawPath(needle, Color(0xFFCFD5E3))
            drawCircle(Color.White, 0.9f, Offset(57.6f, 0f))
        }
    }
}

private fun DrawScope.drawPivotCap() {
    val c = PIVOT
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = 29f, center = Offset(c.x + 4f, c.y + 8f))
    drawCircle(Color(0xFF1B2030), radius = 27.5f, center = c)
    drawCircle(Color.White.copy(alpha = 0.25f), radius = 27.5f, center = c, style = Stroke(width = 1f))
    drawCircle(
        Brush.sweepGradient(
            listOf(
                Color(0xFF4D5466), Color(0xFFE8ECF5), Color(0xFF778094), Color(0xFFFAFBFE),
                Color(0xFF636B7E), Color(0xFFD6DBE8), Color(0xFF4D5466),
            ),
            center = c,
        ),
        radius = 26f,
        center = c,
    )
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF2A3142), Color(0xFF0D1017)),
            center = Offset(c.x - 5f, c.y - 6f),
            radius = 26f,
        ),
        radius = 17f,
        center = c,
    )
    drawCircle(Color.White.copy(alpha = 0.18f), radius = 17f, center = c, style = Stroke(width = 1f))
    drawCircle(
        Brush.sweepGradient(
            listOf(Color(0xFF8B93A6), Color(0xFFF4F6FB), Color(0xFF8B93A6), Color(0xFF4D5466), Color(0xFF8B93A6)),
            center = c,
        ),
        radius = 6f,
        center = c,
    )
}

private fun DrawScope.drawSheen(drift: Float, alpha: Float) {
    rotate(degrees = -50f + drift, pivot = VC) {
        drawCircle(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.06f to Color.White.copy(alpha = 0.12f * alpha),
                0.13f to Color.Transparent,
                0.50f to Color.Transparent,
                0.56f to Color.White.copy(alpha = 0.08f * alpha),
                0.63f to Color.Transparent,
                1f to Color.Transparent,
                center = VC,
            ),
            radius = 249f,
            center = VC,
        )
    }
}

// ---------------------------------------------------------------------------------------
// Escena completa
// ---------------------------------------------------------------------------------------

/**
 * Tocadiscos animado: el plato y el disco aparecen, el brazo desciende desde fuera del disco,
 * aterriza con un pequeño rebote (y una onda sobre los surcos) y el vinilo empieza a girar.
 * Después queda vivo: brillo que se desplaza y resplandor que respira.
 */
@Composable
fun PremiumTurntableScene(
    modifier: Modifier = Modifier,
    onLanded: () -> Unit = {},
) {
    val enter = remember { Animatable(0f) }
    val armProgress = remember { Animatable(0f) }
    val settle = remember { Animatable(0f) }
    val speed = remember { Animatable(0.18f) }
    val ripple = remember { Animatable(0f) }
    var angle by remember { mutableFloatStateOf(0f) }
    val currentOnLanded by rememberUpdatedState(onLanded)

    val ambient = rememberInfiniteTransition(label = "turntableAmbient")
    val pulse by ambient.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowPulse",
    )
    val drift by ambient.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sheenDrift",
    )

    LaunchedEffect(Unit) {
        launch {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        angle = (angle + (now - last) / 1_000_000_000f * SPIN_DEG_PER_SEC * speed.value) % 360f
                    }
                    last = now
                }
            }
        }
        launch { enter.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        delay(1000)
        armProgress.animateTo(1f, tween(1500, easing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)))
        settle.snapTo(2.4f)
        launch { settle.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 420f)) }
        launch { ripple.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
        launch { speed.animateTo(1f, tween(1700, easing = FastOutSlowInEasing)) }
        currentOnLanded()
    }

    Box(modifier.aspectRatio(SW / SH)) {
        // 1) Resplandor, sombra y plato
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / SW, Offset.Zero) {
                val e = enter.value
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFF4F7BFF).copy(alpha = 0.26f * e * pulse), Color.Transparent),
                        center = VC,
                        radius = 190f,
                    ),
                    radius = 190f,
                    center = VC,
                )
                val shadowCenter = Offset(300f, 326f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.7f * e), Color.Transparent),
                        center = shadowCenter,
                        radius = 300f,
                    ),
                    radius = 300f,
                    center = shadowCenter,
                )
                drawCircle(Color(0xFF0A0D15).copy(alpha = e), radius = 262f, center = VC)
                drawCircle(Color.White.copy(alpha = 0.06f * e), radius = 262f, center = VC, style = Stroke(width = 1f))
                drawCircle(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.30f * e), Color.White.copy(alpha = 0.02f * e), Color(0xFF8EA2FF).copy(alpha = 0.10f * e)),
                        start = Offset(100f, 100f),
                        end = Offset(500f, 500f),
                    ),
                    radius = 256f,
                    center = VC,
                    style = Stroke(width = 1f),
                )
            }
        }

        // 2) Disco (esta capa es la que gira)
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val e = enter.value
                    transformOrigin = TransformOrigin(VC.x / SW, VC.y / SH)
                    rotationZ = angle
                    scaleX = 0.92f + 0.08f * e
                    scaleY = 0.92f + 0.08f * e
                    alpha = e
                },
        ) {
            scale(size.width / SW, Offset.Zero) { drawRecordFace() }
        }

        // 3) Brillo fijo (no gira) + onda al aterrizar
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / SW, Offset.Zero) {
                val e = enter.value
                if (e > 0f) drawSheen(drift, e)
                val rv = ripple.value
                if (rv > 0.001f && rv < 0.999f) {
                    val st = stylusPoint(PLAY_DEG)
                    drawCircle(
                        Color(0xFF8EA2FF).copy(alpha = (1f - rv) * 0.55f),
                        radius = 4f + 46f * rv,
                        center = st,
                        style = Stroke(width = 1.2f),
                    )
                }
            }
        }

        // 4) Base, brazo y tapa del pivote
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = enter.value },
        ) {
            scale(size.width / SW, Offset.Zero) {
                val p = armProgress.value
                val deg = REST_DEG + (PLAY_DEG - REST_DEG) * p + settle.value
                drawPod()
                drawArmShadow(deg, lift = 1f - p.coerceIn(0f, 1f))
                drawTonearm(deg)
                drawPivotCap()
            }
        }
    }
}
