package com.frikimusic.ui.screens

import com.frikimusic.ui.components.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.frikimusic.ui.components.EditorialChip
import com.frikimusic.ui.components.EditorialHeader
import com.frikimusic.ui.components.EditorialInset
import com.frikimusic.ui.components.EditorialSearchField
import com.frikimusic.ui.components.EditorialSectionLabel
import com.frikimusic.ui.components.rememberEditorialStyle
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

    val t = rememberEditorialStyle()
    Box(modifier = modifier.fillMaxSize()) {
<<<<<<< HEAD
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
=======
        Column(modifier = Modifier.fillMaxSize()) {
            EditorialHeader(label = "Explora", title = "Buscar")
            Spacer(modifier = Modifier.height(14.dp))

            EditorialSearchField(
                value = query,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = "Canciones, artistas, álbumes...",
                onSearch = viewModel::performSearch,
                modifier = Modifier.padding(horizontal = EditorialInset),
>>>>>>> 166ffdc (.)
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

                !hasSearched -> SearchIdleState(
                    typing = query.isNotBlank(),
                    onGenreClick = { genre ->
                        viewModel.onSearchQueryChange(genre)
                        viewModel.performSearch()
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
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialInset),
                            color = t.solid,
                            trackColor = t.line,
                        )
                    }
<<<<<<< HEAD
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = LocalBottomBarInset.current),
=======
                    Text(
                        text = "$totalResults RESULTADOS",
                        style = t.label,
                        color = t.faint,
                        modifier = Modifier.padding(horizontal = EditorialInset).padding(bottom = 6.dp),
                    )

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = LocalBottomBarInset.current),
>>>>>>> 166ffdc (.)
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

<<<<<<< HEAD
@OptIn(ExperimentalMaterial3Api::class)
=======
private val SearchGenres = listOf(
    "Pop", "Rock", "Hip hop", "Reggaetón", "Electrónica", "Latina",
    "Indie", "Jazz", "Clásica", "R&B", "Salsa", "Baladas",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchIdleState(
    typing: Boolean,
    onGenreClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = rememberEditorialStyle()
    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (typing) {
            Text(
                text = "Escribe al menos dos caracteres para buscar.",
                style = t.cardSub,
                color = t.soft,
                modifier = Modifier.padding(horizontal = EditorialInset, vertical = 4.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        EditorialSectionLabel(title = "Géneros", label = "Para empezar")
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialInset),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchGenres.forEach { genre ->
                EditorialChip(text = genre, selected = false, onClick = { onGenreClick(genre) })
            }
        }
        Spacer(Modifier.height(24.dp + LocalBottomBarInset.current))
    }
}

>>>>>>> 166ffdc (.)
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
<<<<<<< HEAD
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
=======
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { (tab, label) ->
            EditorialChip(text = label, selected = selectedTab == tab, onClick = { onTabSelected(tab) })
>>>>>>> 166ffdc (.)
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    val t = rememberEditorialStyle()
    Text(
        text = title,
<<<<<<< HEAD
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
=======
        style = t.title,
        color = t.ink,
        modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 6.dp),
>>>>>>> 166ffdc (.)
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
