package com.frikimusic.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.R
import com.frikimusic.data.audio.AudioQuality
import com.frikimusic.data.audio.QualityTier

val LocalQualityUpgrading = compositionLocalOf { false }

@Composable
private fun QualityUpgradingLabel(modifier: Modifier, compact: Boolean) {
    val transition = rememberInfiniteTransition(label = "qualityUpgrading")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "qualityUpgradingPulse",
    )
    val tint = Color.White.copy(alpha = 0.75f)
    Row(
        modifier = modifier.graphicsLayer { alpha = pulse },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_quality_wave),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(width = 15.dp, height = 8.dp),
        )
        Text(
            text = "Mejorando la calidad",
            color = tint,
            fontSize = if (compact) 11.sp else 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Color de la carátula que suena. El reproductor lo actualiza; las insignias lo leen para teñir a Teto.
 * Si nadie lo fijó, se usa el color primario del tema.
 */
object QualityAccent {
    var color by mutableStateOf(Color.Unspecified)
}

private fun QualityTier.imageRes(): Int = when (this) {
    QualityTier.BRONZE -> R.drawable.quality_bronze
    QualityTier.SILVER -> R.drawable.quality_silver
    QualityTier.GOLD -> R.drawable.quality_gold
    QualityTier.DIAMOND -> R.drawable.quality_diamond
}

/**
 * Pasa la imagen a grises (se conservan las facetas del diamante, el brillo del oro, etc.) y la
 * multiplica por el color de la carátula, normalizado para que siempre quede luminoso.
 */
private fun tetoTintFilter(accent: Color): ColorFilter {
    val peak = maxOf(accent.red, accent.green, accent.blue).coerceAtLeast(0.2f)
    val k = 1.2f / peak
    val r = accent.red * k
    val g = accent.green * k
    val b = accent.blue * k
    val lr = 0.213f
    val lg = 0.715f
    val lb = 0.072f
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                r * lr, r * lg, r * lb, 0f, 0f,
                g * lr, g * lg, g * lb, 0f, 0f,
                b * lr, b * lg, b * lb, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    )
}

/** Teto del nivel de calidad (bronce, plata, oro o diamante) teñido con [accent]. */
@Composable
fun QualityTeto(
    tier: QualityTier,
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    accent: Color = QualityAccent.color.takeOrElse { MaterialTheme.colorScheme.primary },
) {
    val filter = remember(accent) { tetoTintFilter(accent) }
    Image(
        painter = painterResource(tier.imageRes()),
        contentDescription = tier.label,
        colorFilter = filter,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .aspectRatio(256f / 169f),
    )
}

@Composable
fun AudioQualityBadge(
    quality: AudioQuality,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (LocalQualityUpgrading.current) {
        QualityUpgradingLabel(modifier, compact)
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QualityTeto(tier = quality.tier, height = if (compact) 20.dp else 26.dp)
        Text(
            text = if (compact) quality.compactDetail else quality.detail,
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
