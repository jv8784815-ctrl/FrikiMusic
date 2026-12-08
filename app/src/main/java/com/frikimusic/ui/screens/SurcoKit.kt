package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.frikimusic.ui.components.VinylRecord
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor

/**
 * Piezas del look "Nueva" (Surco) que comparten Library y Search para que se vean igual que Home.
 * Los componentes más grandes (SurcoHeading, SurcoTrackRow, SurcoTuner…) viven en NewHomeScreen.kt.
 */

/** Mismo acento que usa Home: el color de la portada actual si "colores de portada" está activo. */
@Composable
internal fun rememberSurcoAccent(thumbnailUrl: String?): Color {
    val appearance = LocalAppearanceSettings.current
    val sampled by rememberArtworkAccentColor(thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) sampled else MaterialTheme.colorScheme.primary,
        animationSpec = tween(700),
        label = "surcoPageAccent",
    )
    return accent
}

/** Cabecera de página: disco + "FRIKIMUSIC", línea en mayúsculas con el acento y título grande y ligero. */
@Composable
internal fun SurcoPageHeader(
    kicker: String,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    titleAccent: String? = null,
    spinning: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val spin = rememberSpin(spinning, 3_500)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = SurcoEdge, end = 16.dp, top = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VinylRecord(
                diameter = 22.dp,
                rotation = { spin.floatValue },
                labelColor = accent,
                labelAccent = accent.copy(alpha = 0.55f),
                showSheen = false,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "FRIKIMUSIC",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp,
                color = muted,
            )
            Spacer(Modifier.weight(1f))
            trailing?.invoke(this)
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = kicker.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.5.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildAnnotatedString {
                append(title)
                if (titleAccent != null) {
                    append("\n")
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(titleAccent) }
                }
            },
            fontSize = 40.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.2).sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Barra superior de las subpantallas de Library: botón fantasma de volver + título ligero. */
@Composable
internal fun SurcoSubBar(
    title: String,
    accent: Color,
    onBack: () -> Unit,
    onSettings: (() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurcoGhostButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = muted, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.5).sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onSettings != null) {
            SurcoGhostButton(onClick = onSettings) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Ajustes de audios locales",
                    tint = muted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/**
 * Tarjeta numerada con icono (colecciones, selector de origen, cuentas).
 * El fondo es el color actual (el de la carátula) un poco más oscuro, y lo de adentro
 * (icono, números, textos) va en un tono más claro para que se lea como tarjeta.
 */
@Composable
internal fun SurcoIndexRow(
    number: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(22.dp)
    val cardColor = remember(accent) { lerp(accent, Color.Black, 0.42f) }
    val chipColor = remember(accent) { lerp(accent, Color.White, 0.30f) }
    val onCard = Color.White
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SurcoEdge, vertical = 5.dp)
            .shadow(elevation = 2.dp, shape = shape, clip = false)
            .clip(shape)
            .background(cardColor)
            .border(1.dp, chipColor.copy(alpha = 0.22f), shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(chipColor.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = chipColor, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    color = onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = onCard.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            } else {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = onCard.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
