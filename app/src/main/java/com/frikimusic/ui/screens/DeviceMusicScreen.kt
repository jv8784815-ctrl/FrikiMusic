/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.DeviceAudioTrack
import com.frikimusic.ui.components.AddToPlaylistSheet
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.formatSongDuration
import com.frikimusic.ui.theme.onAccentColor
import com.frikimusic.ui.viewmodel.DeviceLibraryViewModel
import java.text.Normalizer

 
 
 
 
 
 
 
 

private val DEVICE_TABS = listOf("Canciones", "Artistas", "Álbumes", "Playlists")

private enum class DeviceSort(val label: String) {
    Title("Título"),
    Artist("Artista"),
    Duration("Duración"),
}

private data class DeviceArtist(
    val name: String,
    val tracks: List<DeviceAudioTrack>,
    val artistPhotoUri: String? = null,
) {
    val artUri: String? get() = artistPhotoUri?.takeIf(String::isNotBlank)
        ?: tracks.firstNotNullOfOrNull { it.artUri }
}

private data class DeviceAlbum(val key: String, val title: String, val artist: String, val tracks: List<DeviceAudioTrack>) {
    val artUri: String? get() = tracks.firstNotNullOfOrNull { it.artUri }
}

private fun List<DeviceAudioTrack>.toArtists(artistPhotos: Map<String, String>): List<DeviceArtist> =
    groupBy { it.artist.trim().lowercase() }
        .values
        .map { group ->
            val name = group.first().artist
            DeviceArtist(name, group.sortedBy { it.title.lowercase() }, artistPhotos[name.trim().lowercase()])
        }
        .sortedBy { it.name.lowercase() }

private fun List<DeviceAudioTrack>.toAlbums(): List<DeviceAlbum> =
    filter { !it.album.isNullOrBlank() }
        .groupBy { (it.album ?: "").trim().lowercase() + "|" + it.artist.trim().lowercase() }
        .map { (key, group) ->
            DeviceAlbum(
                key = key,
                title = group.first().album.orEmpty(),
                artist = group.first().artist,
                tracks = group.sortedBy { it.title.lowercase() },
            )
        }
        .sortedBy { it.title.lowercase() }

private fun DeviceAudioTrack.matches(q: String): Boolean =
    title.lowercase().contains(q) || artist.lowercase().contains(q) || (album?.lowercase()?.contains(q) == true)

private fun List<DeviceAudioTrack>.sortedWithMode(sort: DeviceSort, ascending: Boolean): List<DeviceAudioTrack> {
    val comparator: Comparator<DeviceAudioTrack> = when (sort) {
        DeviceSort.Title -> compareBy<DeviceAudioTrack> { it.title.lowercase() }
        DeviceSort.Artist -> compareBy<DeviceAudioTrack> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
        DeviceSort.Duration -> compareBy<DeviceAudioTrack> { it.durationSeconds }
    }
    return sortedWith(if (ascending) comparator else comparator.reversed())
}

 
private fun sectionLetter(track: DeviceAudioTrack, sort: DeviceSort): String {
    val key = if (sort == DeviceSort.Artist) track.artist else track.title
    val c = Normalizer.normalize(key.trim(), Normalizer.Form.NFD).firstOrNull()?.uppercaseChar()
    return if (c != null && c in 'A'..'Z') c.toString() else "#"
}

 
private fun fallbackColors(seed: String): List<Color> {
    val hue = (kotlin.math.abs(seed.hashCode().toLong()) % 360L).toFloat()
    return listOf(Color.hsv(hue, 0.50f, 0.64f), Color.hsv((hue + 40f) % 360f, 0.58f, 0.40f))
}

private fun groupedShape(index: Int, count: Int): RoundedCornerShape {
    val big = 22.dp
    val small = 6.dp
    val first = index == 0
    val last = index == count - 1
    return RoundedCornerShape(
        topStart = if (first) big else small,
        topEnd = if (first) big else small,
        bottomStart = if (last) big else small,
        bottomEnd = if (last) big else small,
    )
}

 
 
 

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceMusicContent(
    padding: PaddingValues,
    accentColor: Color,
    tracks: List<DeviceAudioTrack>,
    currentSong: Song?,
    isPlaying: Boolean,
    whatsappNote: String?,
    onAddToQueue: (Song) -> Unit,
    onPlaylistClick: (String) -> Unit,
    viewModel: DeviceLibraryViewModel,
    bottomInset: Dp,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
     
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var songForPlaylist by remember { mutableStateOf<Song?>(null) }

    val devicePlaylists by viewModel.devicePlaylists.collectAsStateWithLifecycle()
    val artistPhotos by viewModel.artistPhotos.collectAsStateWithLifecycle()
    val q = query.trim().lowercase()

    val artists = remember(tracks, artistPhotos) { tracks.toArtists(artistPhotos) }
    val albums = remember(tracks) { tracks.toAlbums() }

    BackHandler(enabled = detail != null) { detail = null }

    Column(Modifier.fillMaxSize().padding(padding)) {
        DeviceSearchPill(query = query, onQueryChange = { query = it })

        val openDetail = detail
        if (openDetail == null) {
            DeviceTabChips(selected = tab, accentColor = accentColor, onSelect = { tab = it })
        }

        if (openDetail != null) {
            val isArtist = openDetail.startsWith("artist:")
            val key = openDetail.substringAfter(':')
            val detailTracks: List<DeviceAudioTrack>
            val title: String
            val subtitle: String
            if (isArtist) {
                val artist = artists.firstOrNull { it.name.trim().lowercase() == key }
                detailTracks = artist?.tracks.orEmpty()
                title = artist?.name ?: "Artista"
                subtitle = "${detailTracks.size} canciones"
            } else {
                val album = albums.firstOrNull { it.key == key }
                detailTracks = album?.tracks.orEmpty()
                title = album?.title ?: "Álbum"
                subtitle = "${album?.artist.orEmpty()} · ${detailTracks.size} canciones"
            }
            val shown = if (q.isEmpty()) detailTracks else detailTracks.filter { it.matches(q) }
            val heroSongs = remember(shown) { shown.map { it.asSong() } }
            DeviceSongList(
                tracks = shown,
                accentColor = accentColor,
                currentSong = currentSong,
                isPlaying = isPlaying,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = { songForPlaylist = it },
                viewModel = viewModel,
                bottomInset = bottomInset,
                allowSort = false,
                showHero = true,
                hero = {
                    DeviceHeroCard(
                        label = if (isArtist) "ARTISTA" else "ÁLBUM",
                        title = title,
                        subtitle = subtitle,
                        covers = detailTracks.mapNotNull { it.artUri }.distinct().take(4),
                        seed = title,
                        accentColor = accentColor,
                        onPlay = { heroSongs.firstOrNull()?.let { viewModel.playQueue(heroSongs, it) } },
                        onShuffle = { heroSongs.randomOrNull()?.let { viewModel.playQueue(heroSongs, it, shuffle = true) } },
                        onBack = { detail = null },
                    )
                },
            )
        } else {
            when (tab) {
                0 -> {
                    val shown = if (q.isEmpty()) tracks else tracks.filter { it.matches(q) }
                    val heroSongs = remember(tracks) { tracks.map { it.asSong() } }
                    DeviceSongList(
                        tracks = shown,
                        accentColor = accentColor,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = { songForPlaylist = it },
                        viewModel = viewModel,
                        bottomInset = bottomInset,
                        allowSort = true,
                        showHero = q.isEmpty(),
                        hero = {
                            DeviceHeroCard(
                                label = "EN TU DISPOSITIVO",
                                title = "Tu música",
                                subtitle = buildString {
                                    append("${tracks.size} canciones · ${artists.size} artistas · ${albums.size} álbumes")
                                    if (whatsappNote != null) append("\n$whatsappNote")
                                },
                                covers = tracks.mapNotNull { it.artUri }.distinct().take(4),
                                seed = "tu-musica",
                                accentColor = accentColor,
                                onPlay = { heroSongs.firstOrNull()?.let { viewModel.playQueue(heroSongs, it) } },
                                onShuffle = { heroSongs.randomOrNull()?.let { viewModel.playQueue(heroSongs, it, shuffle = true) } },
                            )
                        },
                    )
                }
                1 -> {
                    val shown = if (q.isEmpty()) artists else artists.filter { it.name.lowercase().contains(q) }
                    if (shown.isEmpty()) DeviceEmptyHint("No hay artistas que coincidan") else LazyVerticalGrid(
                        columns = GridCells.Adaptive(140.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(shown, key = { "artist-${it.name.lowercase()}" }) { artist ->
                            DeviceCollectionTile(
                                title = artist.name,
                                subtitle = "${artist.tracks.size} canciones",
                                artUri = artist.artUri,
                                fallbackIcon = Icons.Filled.Person,
                                circular = true,
                                onClick = { detail = "artist:" + artist.name.trim().lowercase() },
                            )
                        }
                    }
                }
                2 -> {
                    val shown = if (q.isEmpty()) albums else albums.filter {
                        it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                    }
                    if (shown.isEmpty()) DeviceEmptyHint("No hay álbumes que coincidan") else LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(shown, key = { "album-${it.key}" }) { album ->
                            DeviceCollectionTile(
                                title = album.title,
                                subtitle = "${album.artist} · ${album.tracks.size}",
                                artUri = album.artUri,
                                fallbackIcon = Icons.Filled.Album,
                                circular = false,
                                onClick = { detail = "album:" + album.key },
                            )
                        }
                    }
                }
                else -> {
                    val shown = if (q.isEmpty()) devicePlaylists else devicePlaylists.filter { it.name.lowercase().contains(q) }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        item(key = "new-playlist") {
                            NewPlaylistTile(accentColor = accentColor, onClick = { showCreate = true })
                        }
                        items(shown, key = { "device-playlist-${it.id}" }) { playlist ->
                            DevicePlaylistTile(playlist = playlist, onClick = { onPlaylistClick(playlist.id) })
                        }
                        if (shown.isEmpty()) {
                            item(key = "playlists-hint", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    if (devicePlaylists.isEmpty()) "Crea una playlist y añade canciones de tu dispositivo con el botón ⋮ de cada fila."
                                    else "No hay playlists que coincidan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateDevicePlaylistDialog(
            onConfirm = { name ->
                val created = viewModel.createPlaylist(name)
                showCreate = false
                onPlaylistClick(created.id)
            },
            onDismiss = { showCreate = false },
        )
    }

    songForPlaylist?.let { song ->
        AddToPlaylistSheet(song = song, accentColor = accentColor, onDismiss = { songForPlaylist = null })
    }
}

 
 
 

@Composable
private fun DeviceSearchPill(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text("Buscar en tu dispositivo…") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Filled.Clear, contentDescription = "Borrar búsqueda") }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        ),
    )
}

@Composable
private fun DeviceTabChips(selected: Int, accentColor: Color, onSelect: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(DEVICE_TABS.size) { index ->
            val isSelected = selected == index
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(index) },
                label = { Text(DEVICE_TABS[index]) },
                leadingIcon = if (isSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = accentColor.copy(alpha = 0.30f),
                    selectedLabelColor = accentColor,
                    selectedLeadingIconColor = accentColor,
                ),
                border = null,
            )
        }
    }
}

 
 
 

@Composable
private fun DeviceHeroCard(
    label: String,
    title: String,
    subtitle: String,
    covers: List<String>,
    seed: String,
    accentColor: Color,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accentColor.copy(alpha = 0.36f),
                        accentColor.copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    if (onBack != null) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = accentColor,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(14.dp))
                CoverMosaic(covers = covers, seed = seed, modifier = Modifier.size(108.dp))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    text = "Reproducir",
                    icon = Icons.Filled.PlayArrow,
                    background = accentColor,
                    content = onAccentColor(accentColor),
                    onClick = onPlay,
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "Aleatorio",
                    icon = Icons.Filled.Shuffle,
                    background = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    content = MaterialTheme.colorScheme.onSurface,
                    onClick = onShuffle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    icon: ImageVector,
    background: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

 
@Composable
private fun CoverMosaic(covers: List<String>, seed: String, modifier: Modifier = Modifier) {
    Box(modifier.graphicsLayer { rotationZ = -5f }) {
        if (covers.size <= 1) {
            ArtTile(
                artUri = covers.firstOrNull(),
                seed = seed,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until 2) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 2) {
                            val index = row * 2 + col
                            ArtTile(
                                artUri = covers.getOrNull(index),
                                seed = seed + index,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

 
@Composable
private fun ArtTile(
    artUri: String?,
    seed: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.MusicNote,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(fallbackColors(seed))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.fillMaxSize(0.42f))
        if (artUri != null) {
            AsyncImage(
                model = artUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

 
 
 

@Composable
private fun DeviceSongList(
    tracks: List<DeviceAudioTrack>,
    accentColor: Color,
    currentSong: Song?,
    isPlaying: Boolean,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    viewModel: DeviceLibraryViewModel,
    bottomInset: Dp,
    allowSort: Boolean,
    showHero: Boolean,
    hero: @Composable () -> Unit,
) {
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var ascending by rememberSaveable { mutableStateOf(true) }
    val sort: DeviceSort? = if (allowSort) DeviceSort.entries[sortIndex] else null

    val sorted = remember(tracks, sort, ascending) {
        if (sort == null) tracks else tracks.sortedWithMode(sort, ascending)
    }
     
    val groups = remember(sorted, sort) {
        if (sort == null || sort == DeviceSort.Duration) listOf<Pair<String?, List<DeviceAudioTrack>>>(null to sorted)
        else sorted.groupBy { sectionLetter(it, sort) }.map { (letter, list) -> letter to list }
    }
    val songs = remember(groups) { groups.flatMap { it.second }.map { it.asSong() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp + bottomInset),
    ) {
        if (showHero) {
            item(key = "device-hero") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { hero() }
            }
        }

        if (allowSort && sort != null) {
            item(key = "device-sort") {
                SortRow(
                    sort = sort,
                    ascending = ascending,
                    count = sorted.size,
                    accentColor = accentColor,
                    onSortChange = { sortIndex = it.ordinal },
                    onToggleOrder = { ascending = !ascending },
                )
            }
        }

        if (sorted.isEmpty()) {
            item(key = "device-empty") { DeviceEmptyHint("No hay canciones que coincidan") }
        }

        groups.forEach { (letter, list) ->
            if (letter != null) {
                item(key = "device-letter-$letter") {
                    Text(
                        letter,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = accentColor,
                        modifier = Modifier.padding(start = 28.dp, top = 14.dp, bottom = 6.dp),
                    )
                }
            }
            itemsIndexed(list, key = { _, track -> "device-song-${track.id}" }) { index, track ->
                val song = remember(track) { track.asSong() }
                DeviceTrackRow(
                    track = track,
                    isActive = currentSong?.id == song.id,
                    isPlaying = isPlaying,
                    accentColor = accentColor,
                    shape = groupedShape(index, list.size),
                    onClick = { viewModel.playQueue(songs, song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SortRow(
    sort: DeviceSort,
    ascending: Boolean,
    count: Int,
    accentColor: Color,
    onSortChange: (DeviceSort) -> Unit,
    onToggleOrder: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { menuOpen = true }
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sort.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Ordenar por", modifier = Modifier.size(22.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DeviceSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        trailingIcon = if (option == sort) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = accentColor) }
                        } else null,
                        onClick = { menuOpen = false; onSortChange(option) },
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.18f))
                .clickable(onClick = onToggleOrder),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (ascending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                contentDescription = if (ascending) "Ascendente" else "Descendente",
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            if (count == 1) "1 canción" else "$count canciones",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

 
@Composable
private fun DeviceTrackRow(
    track: DeviceAudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isActive) accentColor.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp)) {
            ArtTile(
                artUri = track.artUri,
                seed = track.artist + "|" + (track.album ?: track.title),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxSize(),
            )
            if (isActive && isPlaying) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingEqualizer(color = Color.White, modifier = Modifier.width(14.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(track.artist.takeIf { it.isNotBlank() }, track.album?.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            track.quality?.let { quality ->
                com.frikimusic.ui.components.AudioQualityBadge(quality, Modifier.padding(top = 3.dp), compact = true)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatSongDuration(track.durationSeconds),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Añadir a la cola") },
                    leadingIcon = { Icon(Icons.Filled.QueueMusic, contentDescription = null) },
                    onClick = { menuOpen = false; onAddToQueue() },
                )
                DropdownMenuItem(
                    text = { Text("Añadir a playlist") },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) },
                    onClick = { menuOpen = false; onAddToPlaylist() },
                )
            }
        }
    }
}

 
 
 

@Composable
private fun DeviceCollectionTile(
    title: String,
    subtitle: String,
    artUri: String?,
    fallbackIcon: ImageVector,
    circular: Boolean,
    onClick: () -> Unit,
) {
    val shape: Shape = if (circular) CircleShape else RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        ArtTile(
            artUri = artUri,
            seed = title,
            shape = shape,
            icon = fallbackIcon,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun NewPlaylistTile(accentColor: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .border(1.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Nueva playlist",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun DevicePlaylistTile(playlist: LocalPlaylist, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        ArtTile(
            artUri = playlist.coverUri?.takeIf { !playlist.coverIsVideo },
            seed = playlist.name,
            shape = RoundedCornerShape(22.dp),
            icon = Icons.Filled.PlaylistPlay,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            playlist.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            if (playlist.songs.size == 1) "1 canción" else "${playlist.songs.size} canciones",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

 
 
 

@Composable
private fun DeviceEmptyHint(message: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CreateDevicePlaylistDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre") },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }) { Text("Crear") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
