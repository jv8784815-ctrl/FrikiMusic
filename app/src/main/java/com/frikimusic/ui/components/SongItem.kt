/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.toBitmap
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.SingletonImageLoader
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.theme.ArtworkColorCache
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.extractMostFrequentColor
import com.frikimusic.ui.viewmodel.SongDownloadViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongItem(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onArtistClick: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null
) {
    val appearanceSettings = LocalAppearanceSettings.current
    val context = LocalContext.current
    var showMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val downloadViewModel: SongDownloadViewModel = hiltViewModel()
    val downloadTasks = downloadViewModel.tasks.collectAsStateWithLifecycle()
    val downloadTask by androidx.compose.runtime.remember(downloadTasks, song.id) {
        derivedStateOf { downloadTasks.value[song.id] }
    }

    val artworkModel = androidx.compose.runtime.remember(song.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(song.thumbnailUrl.artworkAtSize(192))
            .build()
    }
    val fallbackArtworkColor = MaterialTheme.colorScheme.primary
    var artworkColor by androidx.compose.runtime.remember(song.thumbnailUrl) {
        androidx.compose.runtime.mutableStateOf(
            song.thumbnailUrl?.let(ArtworkColorCache::get) ?: fallbackArtworkColor
        )
    }
    LaunchedEffect(song.thumbnailUrl) {
        val url = song.thumbnailUrl ?: return@LaunchedEffect
        val cached = ArtworkColorCache.get(url)
        if (cached != null) {
            artworkColor = cached
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(url.artworkAtSize(64))
                .size(32, 32)
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap(
                width = 32,
                height = 32,
                config = Bitmap.Config.ARGB_8888,
            )
            bitmap?.let { extractMostFrequentColor(it, fallbackArtworkColor) }
        }
        if (extracted != null) {
            ArtworkColorCache.put(url, extracted)
            artworkColor = extracted
        }
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPlaying)
                artworkColor.copy(alpha = 0.38f)
            else
                artworkColor.copy(alpha = 0.16f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(appearanceSettings.thumbnailCornerRadius.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                AsyncImage(
                    model = artworkModel,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (song.isExplicit) {
                        ExplicitBadge()
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = song.artist.ifBlank { "Artista desconocido" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = artworkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onArtistClick != null) {
                            Modifier.clickable(onClick = onArtistClick)
                        } else {
                            Modifier
                        }
                    )
                    if (song.isLive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        LiveBadge()
                    } else if (song.durationSeconds > 0) {
                        Text(
                            text = " · ${formatSongDuration(song.durationSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isPlaying) {
                PlayingEqualizer(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(18.dp),
                )
            } else {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (onAddToQueue != null) {
                            DropdownMenuItem(
                                text = {

                                    Text(
                                        text = "Añadir a la cola de reproducción",
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.basicMarquee()
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null)
                                },
                                onClick = {
                                    onAddToQueue()
                                    showMenu = false
                                }
                            )
                        }
                        if (onStartRadio != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Iniciar radio",
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.basicMarquee()
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.Radio, contentDescription = null) },
                                onClick = {
                                    onStartRadio()
                                    showMenu = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (downloadTask?.state == DownloadState.COMPLETED) "Descargada" else "Descargar",
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.basicMarquee()
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                            enabled = downloadTask?.state != DownloadState.DOWNLOADING && downloadTask?.state != DownloadState.COMPLETED,
                            onClick = {
                                downloadViewModel.download(song)
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Compartir") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                val intent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}")
                                }
                                context.startActivity(android.content.Intent.createChooser(intent, "Compartir"))
                                showMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

fun formatSongDuration(totalSeconds: Int): String {
    if (totalSeconds <= 0) return "0:00"
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
