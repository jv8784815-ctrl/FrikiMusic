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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
fun LyricsShareDialog(song: Song, lines: List<String>, accentColor: Color, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSharing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val busy = isSharing || isSaving

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartir letra") },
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
                    LyricsShareCard(song = song, lines = lines, accentColor = accentColor)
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
                            val saved = saveLyricsImageToGallery(context, bitmap)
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
                            shareLyricsImage(context, bitmap)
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
fun LyricsShareCard(song: Song, lines: List<String>, accentColor: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val artworkModel = remember(song.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(song.thumbnailUrl.highQualityArtwork())
            .build()
    }
    val textShadow = Shadow(color = Color.Black.copy(alpha = 0.65f), blurRadius = 12f)
    val (fontSize, lineHeight) = remember(lines) { lyricsFontSizeFor(lines) }

    Box(
        modifier = modifier
            .width(320.dp)
            .heightIn(min = 300.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(accentColor)
            .border(BorderStrokeSoftWhite, RoundedCornerShape(28.dp))
    ) {

        AsyncImage(
            model = artworkModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .blur(30.dp)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.32f),
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.28f),
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                ) {
                    AsyncImage(
                        model = artworkModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        song.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall.copy(shadow = textShadow),
                        maxLines = 1,
                    )
                    Text(
                        song.artist.ifBlank { "Artista desconocido" },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodySmall.copy(shadow = textShadow),
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "\u275D",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                )
                lines.forEach { line ->
                    Text(
                        line,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        textAlign = TextAlign.Start,
                    )
                }
            }

        }
    }
}

private fun lyricsFontSizeFor(lines: List<String>): Pair<androidx.compose.ui.unit.TextUnit, androidx.compose.ui.unit.TextUnit> {
    val lineCount = lines.size.coerceAtLeast(1)
    val totalChars = lines.sumOf { it.length }
    return when {
        lineCount <= 1 && totalChars <= 45 -> 30.sp to 36.sp
        totalChars <= 90 && lineCount <= 3 -> 23.sp to 29.sp
        totalChars <= 160 && lineCount <= 5 -> 18.sp to 23.sp
        totalChars <= 240 -> 15.sp to 19.sp
        else -> 13.sp to 17.sp
    }
}

private val BorderStrokeSoftWhite = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))

private fun shareLyricsImage(context: Context, bitmap: Bitmap) {
    runCatching {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "lyrics_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, FRIKIMUSIC_WEB_URL)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir letra"))
    }
}

private fun saveLyricsImageToGallery(context: Context, bitmap: Bitmap): Boolean = runCatching {
    val name = "frikimusic_lyrics_${System.currentTimeMillis()}.png"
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
