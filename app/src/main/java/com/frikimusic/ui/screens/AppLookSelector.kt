/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.frikimusic.ui.theme.AppLook

@Composable
internal fun AppLookSelector(
    selected: AppLook,
    accentColor: Color,
    onSelect: (AppLook) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLookOption(
                look = AppLook.TEST,
                title = "Elegante",
                subtitle = "Sobrio y premium, en serif y cristal",
                selected = selected == AppLook.TEST,
                accentColor = accentColor,
                onClick = { onSelect(AppLook.TEST) },
                modifier = Modifier.weight(1f),
            )
            AppLookOption(
                look = AppLook.PREDETERMINADA,
                title = "Predeterminada",
                subtitle = "El de siempre",
                selected = selected == AppLook.PREDETERMINADA,
                accentColor = accentColor,
                onClick = { onSelect(AppLook.PREDETERMINADA) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = "Elegante cambia Home, reproductor, estadísticas, búsqueda, perfil de artista y biblioteca. El resto de pantallas se irán sumando.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
        )
    }
}

@Composable
private fun AppLookOption(
    look: AppLook,
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        animationSpec = tween(220),
        label = "appLookBorder",
    )
    val previewShape = RoundedCornerShape(20.dp)
    val baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.66f)
                .clip(previewShape)
                .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = previewShape),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (look) {
                    AppLook.TEST -> drawTestLookPreview(accentColor)
                    AppLook.PREDETERMINADA -> drawDefaultLookPreview(accentColor, baseSurface, onSurface)
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Seleccionada",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
        )
    }
}

private fun DrawScope.drawDefaultLookPreview(accent: Color, surface: Color, onSurface: Color) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(0f to accent.copy(alpha = 0.22f), 0.5f to Color.Transparent))

    drawRoundRect(accent.copy(alpha = 0.35f), Offset(w * 0.08f, h * 0.06f), Size(w * 0.08f, w * 0.08f), CornerRadius(w * 0.02f))
    drawRoundRect(onSurface.copy(alpha = 0.55f), Offset(w * 0.19f, h * 0.075f), Size(w * 0.30f, h * 0.022f), CornerRadius(h * 0.011f))
    drawCircle(surface, radius = w * 0.045f, center = Offset(w * 0.90f, h * 0.085f))

    drawRoundRect(onSurface.copy(alpha = 0.85f), Offset(w * 0.08f, h * 0.15f), Size(w * 0.55f, h * 0.035f), CornerRadius(h * 0.017f))

    var x = w * 0.08f
    listOf(0.20f, 0.26f, 0.18f).forEachIndexed { i, cw ->
        drawRoundRect(
            if (i == 0) accent.copy(alpha = 0.7f) else surface,
            Offset(x, h * 0.22f),
            Size(w * cw, h * 0.04f),
            CornerRadius(h * 0.02f),
        )
        x += w * (cw + 0.03f)
    }

    val tileW = w * 0.40f
    for (row in 0..1) {
        for (col in 0..1) {
            drawRoundRect(
                surface,
                Offset(w * 0.08f + col * (tileW + w * 0.04f), h * 0.30f + row * h * 0.07f),
                Size(tileW, h * 0.056f),
                CornerRadius(h * 0.014f),
            )
        }
    }

    drawRoundRect(
        brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.35f))),
        topLeft = Offset(w * 0.12f, h * 0.47f),
        size = Size(w * 0.76f, h * 0.30f),
        cornerRadius = CornerRadius(w * 0.07f),
    )
    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.17f, h * 0.70f), Size(w * 0.34f, h * 0.02f), CornerRadius(h * 0.01f))

    for (i in 0..2) {
        drawRoundRect(
            surface,
            Offset(w * 0.08f + i * (w * 0.30f), h * 0.82f),
            Size(w * 0.26f, w * 0.26f),
            CornerRadius(w * 0.04f),
        )
    }
}

private fun DrawScope.drawTestLookPreview(accent: Color) {
    val w = size.width
    val h = size.height
    val ivory = Color(0xFFF4F0E8)
    drawRect(Color(0xFF050506))
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.12f),
            radius = w * 1.1f,
        ),
    )
    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(w * 0.09f, h * 0.06f), Size(w * 0.30f, h * 0.012f), CornerRadius(h * 0.006f))
    drawRoundRect(ivory.copy(alpha = 0.92f), Offset(w * 0.09f, h * 0.12f), Size(w * 0.58f, h * 0.04f), CornerRadius(h * 0.02f))
    drawLine(ivory.copy(alpha = 0.16f), Offset(w * 0.09f, h * 0.2f), Offset(w * 0.91f, h * 0.2f), strokeWidth = 1f)

    val side = w * 0.62f
    val left = (w - side) / 2f
    val top = h * 0.25f
    drawRoundRect(
        color = ivory.copy(alpha = 0.3f),
        topLeft = Offset(left - w * 0.035f, top - w * 0.035f),
        size = Size(side + w * 0.07f, side + w * 0.07f),
        cornerRadius = CornerRadius(w * 0.012f),
        style = Stroke(width = 1f),
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.3f))),
        topLeft = Offset(left, top),
        size = Size(side, side),
        cornerRadius = CornerRadius(w * 0.008f),
    )

    val ty = top + side + h * 0.07f
    drawRoundRect(ivory.copy(alpha = 0.9f), Offset(left, ty), Size(side * 0.7f, h * 0.026f), CornerRadius(h * 0.013f))
    drawRoundRect(ivory.copy(alpha = 0.45f), Offset(left, ty + h * 0.04f), Size(side * 0.45f, h * 0.018f), CornerRadius(h * 0.009f))

    val rulerY = h * 0.84f
    val count = 28
    for (i in 0..count) {
        val x = left + side * i / count
        val tall = if (i % 5 == 0) h * 0.04f else h * 0.022f
        drawLine(
            color = if (i <= 11) ivory.copy(alpha = 0.9f) else ivory.copy(alpha = 0.25f),
            start = Offset(x, rulerY - tall / 2f),
            end = Offset(x, rulerY + tall / 2f),
            strokeWidth = 1f,
        )
    }
    drawLine(accent, Offset(left + side * 11 / count, rulerY - h * 0.035f), Offset(left + side * 11 / count, rulerY + h * 0.035f), strokeWidth = 2f)
    drawCircle(ivory, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.93f))
}
