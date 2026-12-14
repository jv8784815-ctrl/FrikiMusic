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
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

private const val FRIKIMUSIC_WEB_URL = "https://frikimusic.org/"

 



@Composable
fun SongStatsShareDialog(
    song: Song,
    plays: Int,
    listenedSeconds: Int,
    rank: Int?,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSharing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val busy = isSharing || isSaving || !ready

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartir estadísticas") },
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
                    SongStatsShareCard(
                        song = song,
                        plays = plays,
                        listenedSeconds = listenedSeconds,
                        rank = rank,
                        accentColor = accentColor,
                        onReady = { ready = true },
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
                            val saved = saveStatsImageToGallery(context, bitmap)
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
                            shareStatsImage(context, bitmap, song)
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
fun SongStatsShareCard(
    song: Song,
    plays: Int,
    listenedSeconds: Int,
    rank: Int?,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
) {
    val (hours, minutes) = remember(listenedSeconds) {
        val totalMinutes = listenedSeconds / 60
        (totalMinutes / 60).toLong() to (totalMinutes % 60).toLong()
    }
    StatsPosterFrame(
        accent = accentColor,
        coverUrl = song.thumbnailUrl,
        leftTag = "frikimusic.org",
        rightTag = if (rank != null) "Nº ${if (rank < 10) "0$rank" else rank.toString()} EN TU TOP" else "TU CANCIÓN",
        onReady = onReady,
        modifier = modifier,
    ) {
        Text(
            song.title,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.8).sp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            song.artist.ifBlank { "Artista desconocido" },
            color = accentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(16.dp))
        PosterHairline()
        PosterGridRow(
            plays.toString(), if (plays == 1) "reproducción" else "reproducciones",
            if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m", "escuchadas",
        )
        PosterHairline()
    }
}

private val BorderStrokeSoftWhiteStats = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))

private fun shareStatsImage(context: Context, bitmap: Bitmap, song: Song) {
    runCatching {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "stats_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Mis estadísticas de \"${song.title}\" en FrikiMusic — $FRIKIMUSIC_WEB_URL")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir estadísticas"))
    }
}

private fun saveStatsImageToGallery(context: Context, bitmap: Bitmap): Boolean = runCatching {
    val name = "frikimusic_stats_${System.currentTimeMillis()}.png"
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
