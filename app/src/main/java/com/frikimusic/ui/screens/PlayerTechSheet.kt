/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.data.audio.AudioQuality
import com.frikimusic.data.audio.AudioTechInfo
import com.frikimusic.data.audio.QualityTier
import com.frikimusic.data.model.Song
import com.frikimusic.ui.components.AudioQualityBadge
import java.util.Locale

private val LosslessGreen = Color(0xFF4CD08B)
private val LossyAmber = Color(0xFFFFB454)

private fun tierColor(tier: QualityTier): Color = when (tier) {
    QualityTier.BRONZE -> Color(0xFFE59870)
    QualityTier.SILVER -> Color(0xFFD3D8E2)
    QualityTier.GOLD -> Color(0xFFF4C74F)
    QualityTier.DIAMOND -> Color(0xFF86D6FF)
}

private fun formatHz(hz: Int): String =
    if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.getDefault(), "%.1f kHz", hz / 1000f)

private fun formatBytes(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return if (mb >= 1) String.format(Locale.getDefault(), "%.2f MB", mb) else String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0)
}

private fun resolvedKbps(quality: AudioQuality?, tech: AudioTechInfo?): Int? =
    quality?.bitrateKbps ?: tech?.averageKbps ?: tech?.peakKbps

private fun buildReport(song: Song, quality: AudioQuality?, tech: AudioTechInfo?): String = buildString {
    appendLine("${song.title} - ${song.artist}")
    if (quality != null) {
        appendLine("Tipo: ${if (quality.lossless) "Sin pérdida (lossless)" else "Con pérdida (lossy)"}")
        appendLine("Nivel: ${quality.tier.label}")
        appendLine("Códec: ${quality.codec}")
        quality.sampleRateHz?.let { appendLine("Frecuencia: ${formatHz(it)}") }
        quality.bitDepth?.let { appendLine("Profundidad: $it bit") }
    }
    resolvedKbps(quality, tech)?.let { appendLine("Tasa de bits: $it kbps") }
    tech?.mimeType?.let { appendLine("MIME: $it") }
    tech?.containerMimeType?.let { appendLine("Contenedor: $it") }
    tech?.codecs?.let { appendLine("Códecs: $it") }
    tech?.channelLabel?.let { appendLine("Canales: $it") }
    tech?.decoder?.let { appendLine("Decodificador: $it") }
    tech?.output?.let { appendLine("Salida: $it") }
    tech?.itag?.let { appendLine("itag: $it") }
    tech?.source?.let { appendLine("Fuente: $it") }
    tech?.sizeBytes?.let { appendLine("Tamaño: ${formatBytes(it)}") }
}.trim()

@Composable
internal fun AudioTechSheetContent(
    song: Song,
    quality: AudioQuality?,
    tech: AudioTechInfo?,
    accentColor: Color,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Analytics, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Estadísticas para nerds", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${song.title} · ${song.artist}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (quality == null && tech == null) {
            Surface(shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerHigh) {
                Text(
                    "Todavía no hay datos del audio. Reproduce la canción unos segundos y vuelve a abrir esta ficha.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }

        if (quality != null) {
            QualityVerdictCard(quality, accentColor)
        }

        val kbps = resolvedKbps(quality, tech)
        val statCells = buildList {
            add("CÓDEC" to (quality?.codec ?: tech?.mimeType?.substringAfterLast('/')?.uppercase(Locale.ROOT) ?: "—"))
            add("TASA DE BITS" to (kbps?.let { "$it kbps" } ?: "—"))
            add("FRECUENCIA" to (quality?.sampleRateHz?.let { formatHz(it) } ?: "—"))
            add(
                "PROFUNDIDAD" to when {
                    quality?.bitDepth != null -> "${quality.bitDepth} bit"
                    quality?.lossless == false -> "Variable"
                    else -> "—"
                },
            )
        }
        statCells.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { (label, value) ->
                    StatTile(label = label, value = value, accentColor = accentColor, modifier = Modifier.weight(1f))
                }
            }
        }

        val rows = buildList {
            tech?.mimeType?.let { add("Formato (MIME)" to it) }
            tech?.containerMimeType?.let { add("Contenedor" to it) }
            tech?.codecs?.let { add("Códecs" to it) }
            tech?.channelLabel?.let { add("Canales" to it) }
            if (tech?.averageKbps != null && tech.peakKbps != null && tech.averageKbps != tech.peakKbps) {
                add("Bitrate medio / pico" to "${tech.averageKbps} / ${tech.peakKbps} kbps")
            }
            kbps?.let { add("Consumo por minuto" to formatBytes(it * 1000L / 8 * 60)) }
            tech?.sizeBytes?.let { add("Tamaño del stream" to formatBytes(it)) }
            tech?.source?.let { add("Fuente" to it) }
            tech?.itag?.let { add("itag" to it) }
            tech?.decoder?.let { add("Decodificador" to it) }
            tech?.let { add("Motor de audio" to if (it.highQualityEngine) "Motor propio" else "Estándar (Android)") }
            tech?.output?.let { add("Salida" to it) }
        }
        if (rows.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerHigh) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    rows.forEachIndexed { index, (label, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(0.9f),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                value,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.1f),
                            )
                        }
                        if (index != rows.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                color = colors.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    manager.setPrimaryClip(ClipData.newPlainText("Ficha técnica", buildReport(song, quality, tech)))
                    Toast.makeText(context, "Ficha técnica copiada", Toast.LENGTH_SHORT).show()
                },
            shape = RoundedCornerShape(18.dp),
            color = accentColor.copy(alpha = 0.16f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Copiar ficha técnica", color = accentColor, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun QualityVerdictCard(quality: AudioQuality, accent: Color) {
    val color = accent
    val verdictColor = if (quality.lossless) LosslessGreen else LossyAmber
    val shape = RoundedCornerShape(24.dp)
    val hiRes = quality.lossless && ((quality.bitDepth ?: 0) >= 24 || (quality.sampleRateHz ?: 0) > 48_000)
    val brush = remember(color) {
        Brush.linearGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.05f)))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush)
            .border(BorderStroke(1.dp, color.copy(alpha = 0.35f)), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.frikimusic.ui.components.QualityTeto(tier = quality.tier, height = 44.dp, accent = accent)
            Spacer(Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(50), color = verdictColor.copy(alpha = 0.2f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(verdictColor),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (quality.lossless) "SIN PÉRDIDA" else "CON PÉRDIDA",
                        color = verdictColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }
        Column {
            Text(
                when {
                    hiRes -> "Alta resolución"
                    quality.lossless -> "Calidad CD sin pérdida"
                    else -> "Audio comprimido"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                quality.detail,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            QualityTier.entries.forEachIndexed { index, tier ->
                val reached = index <= quality.tier.ordinal
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (reached) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        tier.label,
                        fontSize = 10.sp,
                        fontWeight = if (tier == quality.tier) FontWeight.Bold else FontWeight.Normal,
                        color = if (tier == quality.tier) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, accentColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = lerp(MaterialTheme.colorScheme.surfaceContainerHigh, accentColor, 0.06f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                label,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
