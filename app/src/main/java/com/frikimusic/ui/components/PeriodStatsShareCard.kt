/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.viewmodel.ArtistStat
import com.frikimusic.ui.viewmodel.ListeningSummary
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SongStat
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

private const val FRIKIMUSIC_WEB_URL = "https://frikimusic.org/"

private fun periodHeadline(option: OptionStats): String = when (option) {
    OptionStats.WEEKS -> "Tu semana en FrikiMusic"
    OptionStats.MONTHS -> "Tu mes en FrikiMusic"
    OptionStats.YEARS -> "Tu año en FrikiMusic"
    OptionStats.CONTINUOUS -> "Tu resumen en FrikiMusic"
}

 
@Composable
fun PeriodStatsShareDialog(
    option: OptionStats,
    periodLabel: String,
    summary: ListeningSummary,
    topArtist: ArtistStat?,
    topSong: SongStat?,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSharing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val busy = isSharing || isSaving

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartir resumen") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(graphicsLayer)
                        }
                ) {
                    PeriodStatsShareCard(
                        option = option,
                        periodLabel = periodLabel,
                        summary = summary,
                        topArtist = topArtist,
                        topSong = topSong,
                        accentColor = accentColor,
                    )
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    enabled = !busy,
                    onClick = {
                        isSaving = true
                        scope.launch {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            val saved = savePeriodImageToGallery(context, bitmap)
                            Toast.makeText(
                                context,
                                if (saved) "Imagen guardada en la galería" else "No se pudo guardar la imagen",
                                Toast.LENGTH_SHORT
                            ).show()
                            isSaving = false
                        }
                    }
                ) {
                    if (isSaving) {
                        ScanningLoadingIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Download, contentDescription = "Descargar imagen")
                    }
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    onClick = {
                        isSharing = true
                        scope.launch {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            sharePeriodImage(context, bitmap, option)
                            isSharing = false
                            onDismiss()
                        }
                    }
                ) {
                    if (isSharing) {
                        ScanningLoadingIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compartir")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun PeriodStatsShareCard(
    option: OptionStats,
    periodLabel: String,
    summary: ListeningSummary,
    topArtist: ArtistStat?,
    topSong: SongStat?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (LocalAppearanceSettings.current.appLook == AppLook.TEST) {
        TestPeriodShareCard(
            option = option,
            periodLabel = periodLabel,
            summary = summary,
            topArtist = topArtist,
            topSong = topSong,
            accentColor = accentColor,
            modifier = modifier,
        )
        return
    }
    val textShadow = Shadow(color = Color.Black.copy(alpha = 0.65f), blurRadius = 12f)
    val backgroundArtwork = topSong?.thumbnailUrl ?: topArtist?.thumbnailUrl
    val (hours, minutes) = remember(summary.totalTimeListenedSeconds) {
        val totalMinutes = summary.totalTimeListenedSeconds / 60
        (totalMinutes / 60) to (totalMinutes % 60)
    }

    Box(
        modifier = modifier
            .width(320.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(accentColor)
            .border(BorderStrokeSoftWhitePeriod, RoundedCornerShape(28.dp))
    ) {
        if (backgroundArtwork != null) {
            AsyncImage(
                model = backgroundArtwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().blur(40.dp)
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.5f),
                            Color.Black.copy(alpha = 0.3f),
                            Color.Black.copy(alpha = 0.6f),
                        )
                    )
                )
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                periodHeadline(option).uppercase(),
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                periodLabel,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))

            Text(
                if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 48.sp,
                style = MaterialTheme.typography.displaySmall.copy(shadow = textShadow),
            )
            Text(
                "escuchadas",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MiniStat(summary.totalPlayCount.toString(), "reproducciones")
                Box(Modifier.width(1.dp).height(38.dp).background(Color.White.copy(alpha = 0.2f)))
                MiniStat(summary.uniqueSongsCount.toString(), "canciones")
                Box(Modifier.width(1.dp).height(38.dp).background(Color.White.copy(alpha = 0.2f)))
                MiniStat(summary.uniqueArtistsCount.toString(), "artistas")
            }

            if (topArtist != null || topSong != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    topArtist?.let {
                        TopEntityCard(
                            imageUrl = it.thumbnailUrl,
                            label = "Artista top",
                            name = it.name,
                            icon = Icons.Filled.Person,
                            isCircular = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    topSong?.let {
                        TopEntityCard(
                            imageUrl = it.thumbnailUrl,
                            label = "Canción top",
                            name = it.title,
                            icon = Icons.Filled.MusicNote,
                            isCircular = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "FrikiMusic",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun TopEntityCard(
    imageUrl: String,
    label: String,
    name: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isCircular: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .clip(if (isCircular) CircleShape else RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
        Text(
            name,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MiniStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
    }
}

private val BorderStrokeSoftWhitePeriod = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))

private fun sharePeriodImage(context: Context, bitmap: Bitmap, option: OptionStats) {
    runCatching {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "period_stats_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${periodHeadline(option)} — $FRIKIMUSIC_WEB_URL")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir resumen"))
    }
}

private fun savePeriodImageToGallery(context: Context, bitmap: Bitmap): Boolean = runCatching {
    val name = "frikimusic_resumen_${System.currentTimeMillis()}.png"
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FrikiMusic")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val uri = resolver.insert(collection, values) ?: return@runCatching false
    val stream: OutputStream? = resolver.openOutputStream(uri)
    stream?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } ?: return@runCatching false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    true
}.getOrDefault(false)
