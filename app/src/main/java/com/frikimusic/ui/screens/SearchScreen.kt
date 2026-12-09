package com.frikimusic.ui.screens

import com.frikimusic.ui.components.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.SearchResultsSkeleton
import com.frikimusic.ui.components.SongItem
import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.viewmodel.SearchTab
import com.frikimusic.ui.viewmodel.SearchViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
    onSongClick: (Song) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
) {
    if (LocalAppearanceSettings.current.appLook == AppLook.TEST) {
        TestSearchScreen(
            modifier = modifier,
            viewModel = viewModel,
            onSongClick = onSongClick,
            onArtistClick = onArtistClick,
            onAlbumClick = onAlbumClick,
        )
        return
    }
    if (LocalAppearanceSettings.current.appLook == AppLook.NUEVA) {
        NewSearchScreen(
            modifier = modifier,
            viewModel = viewModel,
            onSongClick = onSongClick,
            onArtistClick = onArtistClick,
            onAlbumClick = onAlbumClick,
        )
        return
    }
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val songResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val artistResults by viewModel.artistResults.collectAsStateWithLifecycle()
    val albumResults by viewModel.albumResults.collectAsStateWithLifecycle()
    val liveResults by viewModel.liveResults.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()

    val totalResults = songResults.size + artistResults.size + albumResults.size + liveResults.size
    val hasSearched = query.trim().length >= 2

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp)
        ) {
            Text(
                text = "Buscar",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            TextField(
                value = query,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = {
                    Text(
                        "Canciones, artistas, álbumes…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Buscar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { viewModel.performSearch() }),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    errorIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                )
            )

            if (hasSearched && (isSearching || totalResults > 0)) {
                Spacer(modifier = Modifier.height(14.dp))
                SearchTabRow(
                    selectedTab = selectedTab,
                    songCount = songResults.size,
                    artistCount = artistResults.size,
                    albumCount = albumResults.size,
                    onTabSelected = viewModel::selectTab,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isSearching && totalResults == 0 -> SearchResultsSkeleton(modifier = Modifier.weight(1f))

                !hasSearched -> SearchEmptyState(
                    icon = Icons.Default.Search,
                    title = if (query.isBlank()) "Busca tu próxima canción favorita" else "Sigue escribiendo",
                    message = if (query.isBlank()) {
                        "Escribe el nombre de una canción, artista o álbum para empezar."
                    } else {
                        "Escribe al menos dos caracteres para buscar."
                    },
                    modifier = Modifier.weight(1f),
                )

                totalResults == 0 -> SearchEmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = "Sin resultados",
                    message = "No encontramos nada para \"$query\". Prueba con otro término.",
                    modifier = Modifier.weight(1f),
                )

                else -> {
                    if (isSearching) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = LocalBottomBarInset.current),
                        modifier = Modifier.weight(1f)
                    ) {
                        val showArtists = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ARTISTS
                        val showAlbums = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ALBUMS
                        val showSongs = selectedTab == SearchTab.ALL || selectedTab == SearchTab.SONGS

                        if (showArtists && artistResults.isNotEmpty()) {
                            item { SearchSectionHeader("Artistas") }
                            items(items = artistResults, key = { "artist-${it.name}" }) { artist ->
                                ArtistResultRow(artist = artist, onClick = { onArtistClick(artist.name) })
                            }
                        }

                        if (showSongs && liveResults.isNotEmpty()) {
                            item { SearchSectionHeader(if (liveResults.all { it.isLive }) "En directo" else "Enlace") }
                            items(items = liveResults, key = { "live-${it.id}" }) { station ->
                                SongItem(
                                    song = station,
                                    isPlaying = currentSong?.id == station.id && isPlaying,
                                    onClick = {
                                        viewModel.playSong(station)
                                        onSongClick(station)
                                    },
                                    onArtistClick = null,
                                    onAddToQueue = { viewModel.addToQueue(station) }
                                )
                            }
                        }

                        if (showAlbums && albumResults.isNotEmpty()) {
                            item { SearchSectionHeader("Álbumes") }
                            items(items = albumResults, key = { "album-${it.id}" }) { album ->
                                AlbumResultRow(
                                    album = album,
                                    onClick = {
                                        viewModel.playAlbum(album)
                                        onAlbumClick(album)
                                    },
                                )
                            }
                        }

                        if (showSongs && songResults.isNotEmpty()) {
                            item { SearchSectionHeader("Canciones") }
                            items(items = songResults, key = { "song-${it.id}" }) { song ->
                                SongItem(
                                    song = song,
                                    isPlaying = currentSong?.id == song.id && isPlaying,
                                    onClick = {
                                        viewModel.playSong(song)
                                        onSongClick(song)
                                    },
                                    onArtistClick = { onArtistClick(song.artist) },
                                    onAddToQueue = { viewModel.addToQueue(song) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTabRow(
    selectedTab: SearchTab,
    songCount: Int,
    artistCount: Int,
    albumCount: Int,
    onTabSelected: (SearchTab) -> Unit,
) {
    val tabs = listOf(
        SearchTab.ALL to "Todo",
        SearchTab.SONGS to "Canciones · $songCount",
        SearchTab.ARTISTS to "Artistas · $artistCount",
        SearchTab.ALBUMS to "Álbumes · $albumCount",
    )
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        items(tabs.size) { index ->
            val (tab, label) = tabs[index]
            FilterChip(
                selected = selectedTab == tab,
                onClick = { onTabSelected(tab) },
                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                shape = RoundedCornerShape(50),
            )
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun ArtistResultRow(artist: RelatedArtist, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artist.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = artist.thumbnailUrl.artworkAtSize(192),
                contentDescription = artist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Artista",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlbumResultRow(album: Album, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))) {
            if (album.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = album.thumbnailUrl.artworkAtSize(192),
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Album, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Álbum · ${album.artist}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Reproducir álbum",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun SearchEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}
