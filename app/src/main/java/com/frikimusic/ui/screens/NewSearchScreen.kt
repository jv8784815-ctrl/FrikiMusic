package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.components.SearchResultsSkeleton
import com.frikimusic.ui.components.VinylRecord
import com.frikimusic.ui.viewmodel.SearchTab
import com.frikimusic.ui.viewmodel.SearchViewModel

/** Search del look "Nueva": misma cabecera, numeración, sintonizador y filas que Home (Surco). */
@Composable
fun NewSearchScreen(
    modifier: Modifier,
    viewModel: SearchViewModel,
    onSongClick: (Song) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val songResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val artistResults by viewModel.artistResults.collectAsStateWithLifecycle()
    val albumResults by viewModel.albumResults.collectAsStateWithLifecycle()
    val liveResults by viewModel.liveResults.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()

    val accent = rememberSurcoAccent(currentSong?.thumbnailUrl)
    val ink = MaterialTheme.colorScheme.onBackground
    val totalResults = songResults.size + artistResults.size + albumResults.size + liveResults.size
    val hasSearched = query.trim().length >= 2

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .widthIn(max = SurcoMaxWidth)
                .fillMaxSize()
                .align(Alignment.TopCenter),
        ) {
            SurcoPageHeader(
                kicker = if (hasSearched && totalResults > 0) "$totalResults resultados" else "Explorar",
                title = "Buscar",
                accent = accent,
                spinning = isSearching,
            )
            Spacer(Modifier.height(18.dp))
            SurcoSearchField(
                query = query,
                accent = accent,
                onQueryChange = viewModel::onSearchQueryChange,
                onSearch = viewModel::performSearch,
            )

            if (hasSearched && (isSearching || totalResults > 0)) {
                Spacer(Modifier.height(10.dp))
                val tabs = listOf(
                    SearchTab.ALL to "Todo",
                    SearchTab.SONGS to "Canciones (${songResults.size})",
                    SearchTab.ARTISTS to "Artistas (${artistResults.size})",
                    SearchTab.ALBUMS to "Álbumes (${albumResults.size})",
                )
                SurcoTuner(
                    moods = tabs.map { it.second },
                    selected = tabs.firstOrNull { it.first == selectedTab }?.second,
                    accent = accent,
                    onSelect = { label -> tabs.firstOrNull { it.second == label }?.let { viewModel.selectTab(it.first) } },
                )
            }

            Spacer(Modifier.height(8.dp))

            when {
                isSearching && totalResults == 0 -> {
                    Box(Modifier.weight(1f).padding(horizontal = SurcoEdge)) {
                        SearchResultsSkeleton(modifier = Modifier.fillMaxWidth())
                    }
                }

                !hasSearched -> SurcoSearchState(
                    title = if (query.isBlank()) "Busca tu próxima canción favorita" else "Sigue escribiendo",
                    message = if (query.isBlank()) {
                        "Escribe el nombre de una canción, artista o álbum para empezar."
                    } else {
                        "Escribe al menos dos caracteres para buscar."
                    },
                    accent = accent,
                    spinning = false,
                    modifier = Modifier.weight(1f),
                )

                totalResults == 0 -> SurcoSearchState(
                    title = "Sin resultados",
                    message = "No encontramos nada para \"$query\". Prueba con otro término.",
                    accent = accent,
                    spinning = false,
                    modifier = Modifier.weight(1f),
                )

                else -> {
                    if (isSearching) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SurcoEdge),
                            color = accent,
                            trackColor = ink.copy(alpha = 0.08f),
                        )
                    }
                    val showArtists = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ARTISTS
                    val showAlbums = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ALBUMS
                    val showSongs = selectedTab == SearchTab.ALL || selectedTab == SearchTab.SONGS

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp + LocalBottomBarInset.current),
                        modifier = Modifier.weight(1f),
                    ) {
                        var section = 0
                        if (showArtists && artistResults.isNotEmpty()) {
                            val n = ++section
                            item(key = "n_s_head_artists") {
                                SurcoHeading(
                                    number = n,
                                    title = "Artistas",
                                    accent = accent,
                                    label = "${artistResults.size}",
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                                )
                            }
                            itemsIndexed(artistResults, key = { _, a -> "n_s_artist_${a.name}" }) { _, artist ->
                                SurcoArtistRow(artist = artist, accent = accent, onClick = { onArtistClick(artist.name) })
                            }
                        }

                        if (showSongs && liveResults.isNotEmpty()) {
                            val n = ++section
                            item(key = "n_s_head_live") {
                                SurcoHeading(
                                    number = n,
                                    title = if (liveResults.all { it.isLive }) "En directo" else "Enlace",
                                    accent = accent,
                                    label = "${liveResults.size}",
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                                )
                            }
                            itemsIndexed(liveResults, key = { _, s -> "n_s_live_${s.id}" }) { index, station ->
                                SurcoTrackRow(
                                    number = index + 1,
                                    song = station,
                                    isActive = currentSong?.id == station.id,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onClick = {
                                        viewModel.playSong(station)
                                        onSongClick(station)
                                    },
                                    trailing = { SurcoQueueButton(accent) { viewModel.addToQueue(station) } },
                                )
                            }
                        }

                        if (showAlbums && albumResults.isNotEmpty()) {
                            val n = ++section
                            item(key = "n_s_head_albums") {
                                SurcoHeading(
                                    number = n,
                                    title = "Álbumes",
                                    accent = accent,
                                    label = "${albumResults.size}",
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                                )
                            }
                            items(albumResults, key = { "n_s_album_${it.id}" }) { album ->
                                SurcoAlbumRow(
                                    album = album,
                                    accent = accent,
                                    onClick = {
                                        viewModel.playAlbum(album)
                                        onAlbumClick(album)
                                    },
                                )
                            }
                        }

                        if (showSongs && songResults.isNotEmpty()) {
                            val n = ++section
                            item(key = "n_s_head_songs") {
                                SurcoHeading(
                                    number = n,
                                    title = "Canciones",
                                    accent = accent,
                                    label = "${songResults.size}",
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                                )
                            }
                            itemsIndexed(songResults, key = { _, s -> "n_s_song_${s.id}" }) { index, song ->
                                SurcoTrackRow(
                                    number = index + 1,
                                    song = song,
                                    isActive = currentSong?.id == song.id,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onClick = {
                                        viewModel.playSong(song)
                                        onSongClick(song)
                                    },
                                    trailing = { SurcoQueueButton(accent) { viewModel.addToQueue(song) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurcoSearchField(
    query: String,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val focus = LocalFocusManager.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SurcoEdge)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Buscar", tint = accent, modifier = Modifier.size(22.dp))
            }
            Box(modifier = Modifier.weight(1f).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.3).sp,
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        onSearch()
                        focus.clearFocus()
                    }),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = "Canciones, artistas, álbumes…",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-0.3).sp,
                                color = ink.copy(alpha = 0.36f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    },
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Limpiar", tint = ink.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(26.dp).height(1.dp).background(accent))
            Box(Modifier.weight(1f).height(1.dp).background(ink.copy(alpha = 0.12f)))
        }
    }
}

@Composable
private fun SurcoQueueButton(accent: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(
            Icons.Default.QueueMusic,
            contentDescription = "Añadir a la cola",
            tint = accent.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SurcoArtistRow(artist: RelatedArtist, accent: Color, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = SurcoEdge, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (artist.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = artist.thumbnailUrl.artworkAtSize(192),
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = ink.copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "ARTISTA",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.8.sp,
                    color = ink.copy(alpha = 0.5f),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SurcoEdge, end = SurcoEdge)
                .height(1.dp)
                .background(ink.copy(alpha = 0.07f)),
        )
    }
}

@Composable
private fun SurcoAlbumRow(album: Album, accent: Color, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = SurcoEdge, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (album.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = album.thumbnailUrl.artworkAtSize(192),
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Default.Album, contentDescription = null, tint = ink.copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Álbum · ${album.artist}",
                    fontSize = 12.5.sp,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Reproducir álbum",
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SurcoEdge, end = SurcoEdge)
                .height(1.dp)
                .background(ink.copy(alpha = 0.07f)),
        )
    }
}

@Composable
private fun SurcoSearchState(
    title: String,
    message: String,
    accent: Color,
    spinning: Boolean,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val spin = rememberSpin(spinning, 6_000)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
            VinylRecord(
                diameter = 112.dp,
                rotation = { spin.floatValue },
                labelColor = accent,
                labelAccent = accent.copy(alpha = 0.55f),
                showSheen = false,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = title,
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.4).sp,
                color = ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                fontSize = 13.5.sp,
                color = ink.copy(alpha = 0.58f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
