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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.R
import com.frikimusic.data.audio.AudioQuality
import com.frikimusic.data.audio.QualityTier

/**
 * Insignia de calidad de audio: la cabecita del nivel (bronce, plata, oro o diamante) y, al lado,
 * una cápsula con el códec. En modo [compact] la cápsula solo muestra el códec (FLAC, OPUS…); en
 * el normal añade bits, frecuencia o tasa de bits.
 */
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
    val (drawable, color) = when (quality.tier) {
        QualityTier.BRONZE -> R.drawable.quality_bronze to Color(0xFFE59870)
        QualityTier.SILVER -> R.drawable.quality_silver to Color(0xFFD3D8E2)
        QualityTier.GOLD -> R.drawable.quality_gold to Color(0xFFF4C74F)
        QualityTier.DIAMOND -> R.drawable.quality_diamond to Color(0xFF86D6FF)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Image(
            painter = painterResource(drawable),
            contentDescription = "Calidad ${quality.tier.label}",
            contentScale = ContentScale.Fit,
            modifier = if (compact) Modifier.size(width = 30.dp, height = 20.dp) else Modifier.size(width = 45.dp, height = 30.dp),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xCC15151A),
            border = BorderStroke(1.dp, color.copy(alpha = 0.75f)),
        ) {
            Text(
                text = if (compact) quality.codec else quality.detail,
                color = color,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    horizontal = if (compact) 7.dp else 10.dp,
                    vertical = if (compact) 2.dp else 4.dp,
                ),
            )
        }
    }
}
