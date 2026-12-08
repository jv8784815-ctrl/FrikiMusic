package com.frikimusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val BadgeLobes = 8
private const val BadgeAmplitude = 0.085f

/**
 * Insignia de "artista verificado": sello festoneado con una palomita.
 *
 * Al aparecer hace un "pop" con rebote y un pequeño giro. Si [animate] es false se dibuja
 * directamente en su estado final (útil para listas o títulos pequeños).
 */
@Composable
fun VerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = Color(0xFF3B9CFF),
    checkColor: Color = Color.White,
    animate: Boolean = true,
    delayMillis: Int = 0,
) {
    val scale = remember { Animatable(if (animate) 0f else 1f) }
    val rotation = remember { Animatable(if (animate) -50f else 0f) }

    if (animate) {
        LaunchedEffect(Unit) {
            delay(delayMillis.toLong())
            // Pop con rebote + giro que se asienta
            launch { scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow)) }
            rotation.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
            }
            .semantics { contentDescription = "Artista verificado" },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val maxRadius = minOf(cx, cy)
        val baseRadius = maxRadius / (1f + BadgeAmplitude)

        val seal = Path()
        val steps = BadgeLobes * 24
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
            val r = baseRadius * (1f + BadgeAmplitude * cos(BadgeLobes * theta))
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) seal.moveTo(x, y) else seal.lineTo(x, y)
        }
        seal.close()
        drawPath(seal, color)

        val w = this.size.width
        val h = this.size.height
        val check = Path().apply {
            moveTo(w * 0.29f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.66f)
            lineTo(w * 0.71f, h * 0.37f)
        }
        drawPath(
            path = check,
            color = checkColor,
            style = Stroke(
                width = w * 0.105f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
