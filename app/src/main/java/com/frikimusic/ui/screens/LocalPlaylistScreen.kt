/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.LoopingVideoCover
import com.frikimusic.ui.components.MiniPlayer
import com.frikimusic.ui.components.PlaybackFraction
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.PlaylistEditorSheet
import com.frikimusic.ui.viewmodel.LocalPlaylistDetailViewModel
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle

 





@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalPlaylistScreen(
    playlistId: String,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    accentColor: Color,
    viewModel: LocalPlaylistDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(playlistId) { viewModel.load(playlistId) }
    val playlist by remember(playlistId) { viewModel.playlistState(playlistId) }.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()

    val current = playlist
    if (current == null) {
         
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var showEditor by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val shareScope = rememberCoroutineScope()
    val shareContext = androidx.compose.ui.platform.LocalContext.current
    var sharing by remember { mutableStateOf(false) }

    fun shareLink() {
        if (sharing) return
        if (!viewModel.shareAvailable) {
            com.frikimusic.ui.feedback.AppFeedback.show("Compartir no está configurado en esta versión de la app")
            return
        }
        sharing = true
        com.frikimusic.ui.feedback.AppFeedback.show("Creando enlace…")
        shareScope.launch {
            viewModel.createShareLink().fold(
                onSuccess = { result ->
                    if (result.skipped > 0) {
                        com.frikimusic.ui.feedback.AppFeedback.show("${result.skipped} canciones no se incluyeron (del dispositivo o más de 500)")
                    }
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, "Escucha mi playlist «${current.name}» en FrikiMusic:\n${result.url}")
                    }
                    shareContext.startActivity(android.content.Intent.createChooser(send, "Compartir playlist"))
                },
                onFailure = { com.frikimusic.ui.feedback.AppFeedback.show(it.message ?: "No se pudo crear el enlace") },
            )
            sharing = false
        }
    }

    fun stopSharing() {
        shareScope.launch {
            viewModel.stopSharing().fold(
                onSuccess = { com.frikimusic.ui.feedback.AppFeedback.show("Los enlaces de esta playlist se desactivaron") },
                onFailure = { com.frikimusic.ui.feedback.AppFeedback.show(it.message ?: "No se pudo desactivar") },
            )
        }
    }

     
     
    var songs by remember(current.id) { mutableStateOf(current.songs) }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    LaunchedEffect(current.songs) { if (draggingIndex == null) songs = current.songs }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.firstVisibleItemScrollOffset > 60 || listState.firstVisibleItemIndex > 0 } }
    val topBarColor by animateColorAsState(targetValue = if (isScrolled) surfaceColor else Color.Transparent, label = "playlistTopBarColor")

    val downloading = current.songs.count { downloads[it.id]?.state == DownloadState.DOWNLOADING } > 0

    Box(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                LocalPlaylistHero(playlist = current, accentColor = accentColor)
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    com.frikimusic.ui.components.CollectionActionButtons(
                        enabled = current.songs.isNotEmpty(),
                        primaryColor = accentColor,
                        onPrimaryColor = MaterialTheme.colorScheme.onPrimary,
                        secondaryColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        onSecondaryColor = MaterialTheme.colorScheme.onSurface,
                        onPlay = { viewModel.playInOrder(current.songs) },
                        onShuffle = { viewModel.playRandom(current.songs) },
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { viewModel.downloadAll(current.songs) },
                        enabled = current.songs.isNotEmpty() && !downloading,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (downloading) "Descargando playlist…" else "Descargar playlist", maxLines = 1)
                    }
                }
            }

            if (songs.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Aún no hay canciones aquí", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Usa \"Añadir a playlist\" desde el reproductor.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val isDragging = draggingIndex == index
                    ReorderableSongRow(
                        index = index,
                        song = song,
                        state = downloads[song.id]?.state,
                        isActive = currentSong?.id == song.id,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        isDragging = isDragging,
                        dragOffsetY = if (isDragging) dragOffsetY else 0f,
                        onClick = { viewModel.play(song, current.songs); onSongClick(song) },
                        onDownload = { viewModel.downloadSong(song) },
                        onRemove = { viewModel.removeSong(song.id) },
                        onDragStart = { draggingIndex = index; dragOffsetY = 0f },
                        onDrag = { deltaY, rowHeightPx ->
                            dragOffsetY += deltaY
                            val from = draggingIndex ?: return@ReorderableSongRow
                            val shift = (dragOffsetY / rowHeightPx).roundToInt()
                            if (shift != 0) {
                                val to = (from + shift).coerceIn(0, songs.lastIndex)
                                if (to != from) {
                                    songs = songs.toMutableList().apply { add(to, removeAt(from)) }
                                    viewModel.moveSong(from, to)
                                    draggingIndex = to
                                    dragOffsetY -= shift * rowHeightPx
                                }
                            }
                        },
                        onDragEnd = { draggingIndex = null; dragOffsetY = 0f },
                    )
                }
            }
        }

        TopAppBar(
            title = { if (isScrolled) Text(current.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White)
                }
            },
            actions = {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opciones", tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Editar nombre y portada") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { showMenu = false; showEditor = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Compartir playlist") },
                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                        onClick = { showMenu = false; shareLink() },
                    )
                    if (remember(showMenu) { viewModel.hasShareLinks() }) {
                        DropdownMenuItem(
                            text = { Text("Dejar de compartir") },
                            leadingIcon = { Icon(Icons.Outlined.LinkOff, contentDescription = null) },
                            onClick = { showMenu = false; stopSharing() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Eliminar playlist") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = { showMenu = false; showDeleteConfirm = true },
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = topBarColor, titleContentColor = MaterialTheme.colorScheme.onSurface),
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

    if (showEditor) {
        PlaylistEditorSheet(
            sheetTitle = "Editar playlist",
            initialName = current.name,
            existingCoverUri = current.coverUri,
            existingCoverIsVideo = current.coverIsVideo,
            confirmLabel = "Guardar",
            accentColor = accentColor,
            onConfirm = { name, coverUri, coverIsVideo ->
                viewModel.rename(name)
                if (coverUri != null) viewModel.setCoverFromGallery(coverUri, coverIsVideo)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("¿Eliminar \"${current.name}\"?") },
            text = { Text("Esto borra la playlist de FrikiMusic. Las canciones descargadas no se eliminan.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deletePlaylist(); showDeleteConfirm = false; onBack() }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun LocalPlaylistHero(playlist: LocalPlaylist, accentColor: Color) {
    Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
        when {
            playlist.coverUri != null && playlist.coverIsVideo -> LoopingVideoCover(videoUri = playlist.coverUri, modifier = Modifier.matchParentSize())
            playlist.coverUri != null -> AsyncImage(model = playlist.coverUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            playlist.songs.isNotEmpty() -> PlaylistMosaic(songs = playlist.songs, modifier = Modifier.matchParentSize())
            else -> Box(modifier = Modifier.matchParentSize().background(accentColor.copy(alpha = 0.4f)))
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.15f),
                        0.55f to Color.Black.copy(alpha = 0.35f),
                        1f to Color.Black.copy(alpha = 0.75f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                com.frikimusic.ui.components.MetaPill("${playlist.songs.size} canciones", Color.White, Color.White.copy(alpha = 0.18f))
                val duration = com.frikimusic.ui.components.formatTotalDuration(playlist.songs.sumOf { it.durationSeconds })
                if (duration.isNotEmpty()) {
                    com.frikimusic.ui.components.MetaPill(duration, Color.White, Color.White.copy(alpha = 0.18f))
                }
            }
        }
    }
}

 
@Composable
private fun PlaylistMosaic(songs: List<Song>, modifier: Modifier = Modifier) {
    val thumbs = songs.map { it.thumbnailUrl.artworkAtSize(512) }.filter { it.isNotBlank() }.distinct().take(4)
    Row(modifier = modifier) {
        if (thumbs.size < 2) {
            AsyncImage(model = thumbs.firstOrNull(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().weight(1f))
        } else {
            Column(modifier = Modifier.fillMaxHeight().weight(1f)) {
                AsyncImage(model = thumbs.getOrNull(0), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().weight(1f))
                if (thumbs.size > 2) AsyncImage(model = thumbs.getOrNull(2), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().weight(1f))
            }
            Column(modifier = Modifier.fillMaxHeight().weight(1f)) {
                AsyncImage(model = thumbs.getOrNull(1), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().weight(1f))
                if (thumbs.size > 3) AsyncImage(model = thumbs.getOrNull(3), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun ReorderableSongRow(
    index: Int,
    song: Song,
    state: DownloadState?,
    isActive: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (deltaY: Float, rowHeightPx: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    var rowHeightPx by remember { mutableStateOf(0f) }
    var showMenu by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> rowHeightPx = coordinates.size.height.toFloat() }
            .graphicsLayer {
                translationY = dragOffsetY
                shadowElevation = if (isDragging) 12f else 0f
            }
            .background(if (isDragging) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(
            Icons.Default.DragHandle,
            contentDescription = "Arrastrar para reordenar",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(end = 6.dp)
                .pointerInput(index) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (rowHeightPx > 0f) onDrag(dragAmount.y, rowHeightPx)
                        },
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd,
                    )
                },
        )
        AsyncImage(
            model = song.thumbnailUrl.artworkAtSize(192),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
            )
            Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isActive && isPlaying) {
            PlayingEqualizer(color = accent, modifier = Modifier.padding(horizontal = 8.dp))
        }
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(if (state == DownloadState.COMPLETED) "Ya descargada" else "Descargar") },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                    enabled = state != DownloadState.COMPLETED && state != DownloadState.DOWNLOADING,
                    onClick = { showMenu = false; onDownload() },
                )
                DropdownMenuItem(
                    text = { Text("Quitar de la playlist") },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = { showMenu = false; onRemove() },
                )
            }
        }
    }
}
