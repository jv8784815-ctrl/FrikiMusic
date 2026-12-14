/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import com.frikimusic.ui.theme.onAccentColor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.MiniPlayer
import com.frikimusic.ui.components.PlaybackFraction
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.ScanningLoadingIndicator
import com.frikimusic.ui.components.SongListSkeleton
import com.frikimusic.ui.theme.rememberArtworkTint
import com.frikimusic.ui.viewmodel.AlbumViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    album: Album,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    var showDownloadProgress by remember { mutableStateOf(false) }
    LaunchedEffect(album.id, album.source) { viewModel.load(album) }

    val completed = songs.count { downloads[it.id]?.state == DownloadState.COMPLETED }
    val active = songs.filter { downloads[it.id]?.state == DownloadState.DOWNLOADING }
    val totalProgress = if (songs.isEmpty()) 0f else songs.sumOf { (downloads[it.id]?.progress ?: 0f).toDouble() }.toFloat() / songs.size

    val surfaceColor = albumBackdrop(album.thumbnailUrl.artworkAtSize(1080))
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemScrollOffset > 100 || listState.firstVisibleItemIndex > 0 }
    }
    val topBarColor by animateColorAsState(
        targetValue = if (isScrolled) surfaceColor else Color.Transparent,
        label = "albumTopBarColor"
    )

    Box(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                AlbumHeroSection(
                    album = album,
                    backdrop = surfaceColor,
                    songCount = songs.size,
                    totalSeconds = songs.sumOf { it.durationSeconds },
                    onShuffle = { viewModel.playAll(true) },
                    onPlay = { viewModel.playAll(false) },
                    isDownloading = active.isNotEmpty(),
                    downloadedCount = completed,
                    downloadProgress = totalProgress,
                )
            }
            if (loading) item { SongListSkeleton(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), rows = 6) }
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                AlbumSongRow(
                    number = index + 1,
                    song = song,
                    state = downloads[song.id]?.state,
                    progress = downloads[song.id]?.progress ?: 0f,
                    isActive = currentSong?.id == song.id,
                    isPlaying = currentSong?.id == song.id && isPlaying,
                    onClick = { viewModel.play(song); onSongClick(song) },
                    onDownload = { viewModel.download(song) },
                )
            }
            item { Spacer(modifier = Modifier.height(if (currentSong != null) 72.dp else 0.dp)) }
        }

        TopAppBar(
            title = {
                if (isScrolled) {
                    Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White,
                    )
                }
            },
            actions = {
                val iconTint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White
                IconButton(onClick = { viewModel.downloadAll() }, enabled = songs.isNotEmpty()) {
                    Icon(Icons.Default.Download, "Descargar álbum", tint = iconTint)
                }
                IconButton(onClick = { showDownloadProgress = true }) {
                    Icon(Icons.Default.FormatListBulleted, "Progreso de descargas", tint = iconTint)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = topBarColor,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        currentSong?.let { song ->
            PlaybackFraction(viewModel.progress, viewModel.duration) { miniPlayerProgress ->
                MiniPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    progress = miniPlayerProgress,
                    onPlayPause = viewModel::togglePlayPause,
                    onClick = { onSongClick(song) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (showDownloadProgress) {
        ModalBottomSheet(onDismissRequest = { showDownloadProgress = false }) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Descargas del álbum", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("$completed de ${songs.size} canciones guardadas localmente", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(progress = { totalProgress }, modifier = Modifier.fillMaxWidth())
                songs.forEach { song ->
                    val task = downloads[song.id]
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(song.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when (task?.state) {
                                DownloadState.COMPLETED -> "Lista"
                                DownloadState.DOWNLOADING -> "${(task.progress * 100).toInt()}%"
                                DownloadState.FAILED -> "Error"
                                else -> "Pendiente"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

 





@Composable
private fun albumBackdrop(coverUrl: String): Color {
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val tint by rememberArtworkTint(coverUrl)
    val animated by animateColorAsState(
        targetValue = if (dark) tint else surface,
        animationSpec = tween(650),
        label = "albumBackdrop",
    )
    return animated
}

@Composable
private fun AlbumHeroSection(
    album: Album,
    backdrop: Color,
    songCount: Int,
    totalSeconds: Int,
    onShuffle: () -> Unit,
    onPlay: () -> Unit,
    isDownloading: Boolean,
    downloadedCount: Int,
    downloadProgress: Float,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val imageProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "albumHeroImage",
    )
    val heroHeight = (LocalConfiguration.current.screenWidthDp * 1.15f).dp.coerceIn(400.dp, 580.dp)
    val ink = Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
            .background(backdrop)
    ) {
        AsyncImage(
            model = album.thumbnailUrl.artworkAtSize(1080),
            contentDescription = album.title,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = imageProgress
                    val zoom = 1.12f - 0.12f * imageProgress
                    scaleX = zoom
                    scaleY = zoom
                },
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.40f),
                        0.22f to Color.Transparent,
                        0.45f to Color.Transparent,
                        0.78f to backdrop.copy(alpha = 0.80f),
                        1f to backdrop,
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = listOfNotNull(album.type, album.artist.takeIf { it.isNotBlank() }, album.year?.toString()).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = ink.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp),
            ) {
                if (songCount > 0) {
                    com.frikimusic.ui.components.MetaPill("$songCount canciones", ink, ink.copy(alpha = 0.16f))
                }
                val duration = com.frikimusic.ui.components.formatTotalDuration(totalSeconds)
                if (duration.isNotEmpty()) {
                    com.frikimusic.ui.components.MetaPill(duration, ink, ink.copy(alpha = 0.16f))
                }
            }

            com.frikimusic.ui.components.CollectionActionButtons(
                enabled = songCount > 0,
                primaryColor = ink,
                onPrimaryColor = Color.Black,
                secondaryColor = ink.copy(alpha = 0.18f),
                onSecondaryColor = ink,
                onPlay = onPlay,
                onShuffle = onShuffle,
                modifier = Modifier.padding(top = 20.dp),
            )

            if (isDownloading) {
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = ink,
                    trackColor = ink.copy(alpha = 0.2f),
                )
                Text(
                    text = "Descargando $downloadedCount de $songCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumSongRow(
    number: Int,
    song: Song,
    state: DownloadState?,
    progress: Float,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    ListItem(
        headlineContent = {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
            )
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.isExplicit) {
                    com.frikimusic.ui.components.ExplicitBadge()
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("${song.artist} · ${song.durationSeconds / 60}:${(song.durationSeconds % 60).toString().padStart(2, '0')}")
            }
        },
        leadingContent = {
            Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                if (isActive && isPlaying) {
                    PlayingEqualizer(color = accent)
                } else {
                    Text(number.toString(), color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        trailingContent = {
            IconButton(onClick = onDownload, enabled = state != DownloadState.DOWNLOADING && state != DownloadState.COMPLETED) {
                if (state == DownloadState.DOWNLOADING) {
                    ScanningLoadingIndicator(indicatorSize = 26.dp, strokeWidth = 2.5.dp)
                } else {
                    Icon(Icons.Default.Download, if (state == DownloadState.COMPLETED) "Descargada" else "Descargar")
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (isActive) Modifier.background(accent.copy(alpha = 0.08f)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
    )
}
