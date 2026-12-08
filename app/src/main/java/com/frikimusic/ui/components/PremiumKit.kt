package com.frikimusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta fija del nuevo look "premium" (azul noche + acento periwinkle/cian). */
object Premium {
    val Ink = Color(0xFF04060B)
    val Navy = Color(0xFF070B17)
    val Accent = Color(0xFF8EA2FF)
    val Cyan = Color(0xFF5FD0E6)
    val Indigo = Color(0xFF6B72F0)
    val Violet = Color(0xFFB69CFF)
    val TextHi = Color(0xFFF5F7FC)
    val TextMid = Color(0xFFC3C9D8)
    val TextLo = Color(0xFF7D8599)
    val Success = Color(0xFF3DDC84)
    val Danger = Color(0xFFFF5A6A)
}

/** Fondo azul noche con resplandores que "respiran" muy despacio. */
@Composable
fun PremiumBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "premiumBackdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "backdropDrift",
    )
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Premium.Navy, Color(0xFF05080F), Premium.Ink)))
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF465AC8).copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * (1f - 0.06f * drift), 0f),
                radius = w * 1.15f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF2846A0).copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.08f, h * (0.62f + 0.03f * drift)),
                radius = w * 0.95f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF3CBEDC).copy(alpha = 0.09f), Color.Transparent),
                center = Offset(w * 0.6f, h * 0.30f),
                radius = w * 0.7f,
            ),
        )
    }
}

/** Aparece con fade + subida suave; úsalo para escalonar la entrada de los elementos. */
@Composable
fun Modifier.revealIn(visible: Boolean, delayMillis: Int = 0, offsetY: Dp = 18.dp): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(650, delayMillis, FastOutSlowInEasing),
        label = "reveal",
    )
    val px = with(LocalDensity.current) { offsetY.toPx() }
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * px
    }
}

@Composable
fun MiniEqualizer(modifier: Modifier = Modifier, color: Color = Premium.Accent) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    Row(
        modifier = modifier.height(13.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val durations = listOf(520, 700, 610, 780)
        val starts = listOf(0.35f, 0.9f, 0.5f, 1f)
        durations.forEachIndexed { i, d ->
            val h by transition.animateFloat(
                initialValue = starts[i],
                targetValue = if (starts[i] > 0.6f) 0.3f else 1f,
                animationSpec = infiniteRepeatable(tween(d, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "miniEqBar$i",
            )
            Box(
                Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleY = h
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
fun PremiumEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    showEqualizer: Boolean = true,
    showLine: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (showEqualizer) {
            MiniEqualizer()
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = text.uppercase(),
            color = Premium.Accent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 3.sp,
        )
        if (showLine) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Premium.Accent.copy(alpha = 0.45f), Color.Transparent))),
            )
        }
    }
}

@Composable
fun PremiumStepDots(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val selected = i == current
            val width by animateDpAsState(
                targetValue = if (selected) 28.dp else 14.dp,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "stepDotWidth",
            )
            Box(
                Modifier
                    .height(3.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (selected) Brush.horizontalGradient(listOf(Premium.Accent, Premium.Cyan))
                        else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.16f))),
                    ),
            )
        }
    }
}

/** Botón principal: píldora blanca con brillo, flecha en círculo oscuro y resplandor azul. */
@Composable
fun PremiumCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "ctaScale",
    )
    val enabledAlpha by animateFloatAsState(if (enabled) 1f else 0.4f, tween(250), label = "ctaAlpha")
    val ambient = rememberInfiniteTransition(label = "ctaAmbient")
    val shimmer by ambient.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(2600, delayMillis = 1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ctaShimmer",
    )
    val nudge by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ctaNudge",
    )
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = enabledAlpha
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE9EDF7))))
            .drawWithContent {
                drawContent()
                val x = size.width * shimmer
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Premium.Accent.copy(alpha = 0.35f), Color.Transparent),
                        start = Offset(x - 120.dp.toPx(), 0f),
                        end = Offset(x, size.height),
                    ),
                )
            }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(start = 28.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = Color(0xFF070A12),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF141A2B), Color(0xFF070A12)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { translationX = nudge * 3.dp.toPx() },
            )
        }
    }
}

/** Versión compacta del botón (para barras inferiores y hojas). */
@Composable
fun PremiumPillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "pillScale",
    )
    Row(
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE9EDF7))))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, color = Color(0xFF070A12), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = Color(0xFF070A12),
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Píldora de servicio con punto de color que late suavemente. */
@Composable
fun PremiumServiceChip(label: String, dot: Color, index: Int, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "chipDot")
    val glow by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(index * 350),
        ),
        label = "chipGlow",
    )
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.055f), Color.White.copy(alpha = 0.02f))))
            .androidBorder(shape)
            .padding(start = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(14.dp)) {
            drawCircle(dot.copy(alpha = 0.35f * glow), radius = size.minDimension / 2f)
            drawCircle(dot, radius = 3.dp.toPx())
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = Premium.TextMid, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

private fun Modifier.androidBorder(shape: androidx.compose.ui.graphics.Shape): Modifier =
    this.then(Modifier.border(1.dp, Color.White.copy(alpha = 0.09f), shape))
