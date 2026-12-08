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
import com.frikimusic.data.model.Song
import java.util.Locale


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
