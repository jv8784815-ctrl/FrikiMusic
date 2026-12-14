/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.Song
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.TestCover
import com.frikimusic.ui.components.TestDisplay
import com.frikimusic.ui.components.TestEdge
import com.frikimusic.ui.components.TestHairline
import com.frikimusic.ui.components.TestKey
import com.frikimusic.ui.components.TestMatted
import com.frikimusic.ui.components.TestSectionHeading
import com.frikimusic.ui.components.TestSerifItalic
import com.frikimusic.ui.components.TestType
import com.frikimusic.ui.components.testInk
import com.frikimusic.ui.components.testReveal
import com.frikimusic.ui.components.testTap
import com.frikimusic.ui.components.testTwoDigits
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.SearchTab
import com.frikimusic.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.delay

private val TestSearchGenres = listOf(
    "Pop", "Rock", "Hip hop", "Reggaetón", "Electrónica", "Latina",
    "Indie", "Jazz", "Clásica", "R&B", "Salsa", "Baladas",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TestSearchScreen(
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
    val appearance = LocalAppearanceSettings.current
    val focusManager = LocalFocusManager.current
    val ink = testInk()

    val sampledAccent by rememberArtworkAccentColor(currentSong?.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) sampledAccent else MaterialTheme.colorScheme.primary,
        animationSpec = tween(900),
        label = "testSearchAccent",
    )

    val totalResults = songResults.size + artistResults.size + albumResults.size + liveResults.size
    val hasSearched = query.trim().length >= 2
    val showArtists = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ARTISTS
    val showAlbums = selectedTab == SearchTab.ALL || selectedTab == SearchTab.ALBUMS
    val showSongs = selectedTab == SearchTab.ALL || selectedTab == SearchTab.SONGS
    val featured = if (showSongs) songResults.firstOrNull() else null
    val restSongs = if (featured != null) songResults.drop(1) else songResults
    val listState = rememberLazyListState()

    val onPlay: (Song) -> Unit = { song -> viewModel.playSong(song); onSongClick(song) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.02f),
                        radius = size.width * 1.1f,
                    ),
                )
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalBottomBarInset.current + 32.dp),
        ) {
            item(key = "t_s_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = TestEdge)
                        .padding(top = 18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
                        Spacer(Modifier.width(10.dp))
                        Text(text = "BÚSQUEDA", style = TestType.label, color = ink.copy(alpha = 0.6f))
                    }
                    AnimatedVisibility(
                        visible = query.isBlank(),
                        enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(260)),
                    ) {
                        Column(Modifier.padding(top = 14.dp)) {
                            Text(text = "Buscar,", style = TestType.masthead.copy(fontSize = 56.sp, lineHeight = 56.sp), color = ink)
                            Text(
                                text = "sin prisa.",
                                style = TextStyle(
                                    fontFamily = TestSerifItalic,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.W400,
                                    fontSize = 44.sp,
                                    lineHeight = 48.sp,
                                ),
                                color = lerp(ink, accent, 0.45f),
                            )
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    TestSearchField(
                        query = query,
                        accent = accent,
                        searching = isSearching,
                        onChange = viewModel::onSearchQueryChange,
                        onSubmit = {
                            viewModel.performSearch()
                            focusManager.clearFocus()
                        },
                    )
                }
            }

            when {
                isSearching && totalResults == 0 -> item(key = "t_s_searching") {
                    TestSearching(accent = accent)
                }

                !hasSearched -> {
                    if (query.isBlank()) {
                        item(key = "t_s_genres") {
                            Column(Modifier.padding(top = 44.dp)) {
                                TestSectionHeading(
                                    number = 1,
                                    title = "Géneros y estados de ánimo",
                                    accent = accent,
                                    kicker = "Toca uno",
                                )
                                Spacer(Modifier.height(10.dp))
                                TestSearchGenreIndex(
                                    genres = TestSearchGenres,
                                    accent = accent,
                                    onPick = { viewModel.onSearchQueryChange(it) },
                                )
                            }
                        }
                    } else {
                        item(key = "t_s_keep") {
                            TestNote(
                                title = "Sigue escribiendo",
                                message = "Con dos letras basta para empezar.",
                            )
                        }
                    }
                }

                totalResults == 0 -> item(key = "t_s_none") {
                    TestNote(
                        title = "Nada por aquí",
                        message = "Prueba con otro término o revisa cómo está escrito.",
                        accent = accent,
                    )
                }

                else -> {
                    item(key = "t_s_tabs") {
                        Column(Modifier.padding(top = 18.dp)) {
                            TestSearchTabs(
                                selected = selectedTab,
                                songs = songResults.size,
                                artists = artistResults.size,
                                albums = albumResults.size,
                                accent = accent,
                                onSelect = viewModel::selectTab,
                            )
                            if (isSearching) {
                                TestSweep(accent = accent)
                            }
                            Text(
                                text = if (totalResults == 1) "1 hallazgo" else "$totalResults hallazgos",
                                style = TestType.aside,
                                color = ink.copy(alpha = 0.55f),
                                modifier = Modifier.padding(horizontal = TestEdge, vertical = 14.dp),
                            )
                        }
                    }

                    if (featured != null) {
                        item(key = "t_s_featured") {
                            TestFeatured(
                                song = featured,
                                accent = accent,
                                active = currentSong?.id == featured.id,
                                playing = currentSong?.id == featured.id && isPlaying,
                                onClick = { onPlay(featured) },
                            )
                        }
                    }

                    var section = 0

                    if (showSongs && restSongs.isNotEmpty()) {
                        val l = ++section
                        item(key = "t_s_songs_head") {
                            TestSectionHeading(
                                number = l,
                                title = "Canciones",
                                accent = accent,
                                modifier = Modifier.padding(top = 38.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(restSongs, key = { _, song -> "t_s_song_${song.id}" }) { index, song ->
                            TestSongRow(
                                number = index + 2,
                                song = song,
                                accent = accent,
                                active = currentSong?.id == song.id,
                                playing = currentSong?.id == song.id && isPlaying,
                                onClick = { onPlay(song) },
                                onArtist = { onArtistClick(song.artist) },
                                onQueue = { viewModel.addToQueue(song) },
                            )
                        }
                    }

                    if (showArtists && artistResults.isNotEmpty()) {
                        val l = ++section
                        item(key = "t_s_artists_head") {
                            TestSectionHeading(
                                number = l,
                                title = "Artistas",
                                accent = accent,
                                modifier = Modifier.padding(top = 38.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(artistResults, key = { _, artist -> "t_s_artist_${artist.name}" }) { _, artist ->
                            TestArtistRow(artist = artist, onClick = { onArtistClick(artist.name) })
                        }
                    }

                    if (showAlbums && albumResults.isNotEmpty()) {
                        val l = ++section
                        item(key = "t_s_albums_head") {
                            TestSectionHeading(
                                number = l,
                                title = "Álbumes",
                                accent = accent,
                                modifier = Modifier.padding(top = 38.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(albumResults, key = { _, album -> "t_s_album_${album.id}" }) { _, album ->
                            TestAlbumRow(
                                album = album,
                                onClick = {
                                    viewModel.playAlbum(album)
                                    onAlbumClick(album)
                                },
                            )
                        }
                    }

                    if (showSongs && liveResults.isNotEmpty()) {
                        val l = ++section
                        item(key = "t_s_live_head") {
                            TestSectionHeading(
                                number = l,
                                title = if (liveResults.all { it.isLive }) "En directo" else "Enlace",
                                accent = accent,
                                modifier = Modifier.padding(top = 38.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(liveResults, key = { _, station -> "t_s_live_${station.id}" }) { index, station ->
                            TestSongRow(
                                number = index + 1,
                                song = station,
                                accent = accent,
                                active = currentSong?.id == station.id,
                                playing = currentSong?.id == station.id && isPlaying,
                                onClick = { onPlay(station) },
                                onArtist = null,
                                onQueue = { viewModel.addToQueue(station) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TestSearchField(
    query: String,
    accent: Color,
    searching: Boolean,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val ink = testInk()
    var focused by remember { mutableStateOf(false) }
    val underline by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 180f),
        label = "testSearchUnderline",
    )
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(
            fontFamily = TestDisplay,
            fontWeight = FontWeight.W400,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            color = ink,
        ),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TestKey(onClick = onSubmit, size = 44.dp, description = "Buscar") {
                        if (searching) {
                            CircularProgressIndicator(color = ink, strokeWidth = 1.5.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Canciones, artistas, álbumes",
                                style = TextStyle(
                                    fontFamily = TestSerifItalic,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.W400,
                                    fontSize = 22.sp,
                                    lineHeight = 26.sp,
                                ),
                                color = ink.copy(alpha = 0.45f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                    if (query.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        TestKey(onClick = { onChange("") }, size = 34.dp, description = "Limpiar") {
                            Icon(Icons.Default.Close, contentDescription = null, tint = ink.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ink.copy(alpha = 0.16f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(underline)
                            .height(1.dp)
                            .background(accent),
                    )
                }
            }
        },
    )
}

@Composable
private fun TestSearchTabs(
    selected: SearchTab,
    songs: Int,
    artists: Int,
    albums: Int,
    accent: Color,
    onSelect: (SearchTab) -> Unit,
) {
    val ink = testInk()
    val tabs = listOf(
        Triple(SearchTab.ALL, "Todo", songs + artists + albums),
        Triple(SearchTab.SONGS, "Canciones", songs),
        Triple(SearchTab.ARTISTS, "Artistas", artists),
        Triple(SearchTab.ALBUMS, "Álbumes", albums),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        itemsIndexed(tabs, key = { _, tab -> tab.first.name }) { _, tab ->
            val on = tab.first == selected
            val fraction by animateFloatAsState(
                targetValue = if (on) 1f else 0f,
                animationSpec = tween(300),
                label = "testSearchTabUnderline",
            )
            Row(
                modifier = Modifier
                    .testTap { onSelect(tab.first) }
                    .drawBehind {
                        val y = size.height - 3.dp.toPx()
                        drawLine(
                            color = accent,
                            start = Offset(0f, y),
                            end = Offset(size.width * fraction, y),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = tab.second,
                    style = TextStyle(
                        fontFamily = TestDisplay,
                        fontWeight = if (on) FontWeight.W600 else FontWeight.W400,
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                    ),
                    color = if (on) ink else ink.copy(alpha = 0.5f),
                )
                if (tab.third > 0) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = tab.third.toString(),
                        style = TestType.mono.copy(fontSize = 9.sp),
                        color = ink.copy(alpha = 0.4f),
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TestSweep(accent: Color) {
    val ink = testInk()
    val transition = rememberInfiniteTransition(label = "testSweep")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart),
        label = "testSweepPhase",
    )
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge)
            .height(1.dp),
    ) {
        drawLine(ink.copy(alpha = 0.12f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        val segment = size.width * 0.28f
        val start = -segment + (size.width + segment) * phase
        drawLine(
            accent,
            Offset(start.coerceAtLeast(0f), 0f),
            Offset((start + segment).coerceAtMost(size.width), 0f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

@Composable
private fun TestSearching(accent: Color) {
    val ink = testInk()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestSweep(accent = accent)
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Buscando…",
            style = TestType.aside.copy(fontSize = 20.sp, lineHeight = 24.sp),
            color = ink.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun TestSearchGenreIndex(
    genres: List<String>,
    accent: Color,
    onPick: (String) -> Unit,
) {
    val ink = testInk()
    val rows = remember(genres) { genres.chunked(2) }
    Column(modifier = Modifier.padding(horizontal = TestEdge)) {
        rows.forEachIndexed { rowIndex, pair ->
            Row(modifier = Modifier.fillMaxWidth()) {
                pair.forEachIndexed { column, genre ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .testTap { onPick(genre) }
                            .padding(vertical = 14.dp)
                            .padding(end = if (column == 0) 14.dp else 0.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = testTwoDigits(rowIndex * 2 + column + 1),
                            style = TestType.mono.copy(fontSize = 9.sp),
                            color = ink.copy(alpha = 0.32f),
                            modifier = Modifier.padding(end = 8.dp, bottom = 5.dp),
                        )
                        Text(
                            text = genre,
                            style = TextStyle(
                                fontFamily = TestDisplay,
                                fontWeight = FontWeight.W400,
                                fontSize = 24.sp,
                                lineHeight = 26.sp,
                                letterSpacing = (-0.01).em,
                            ),
                            color = ink.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            TestHairline(alpha = 0.09f)
        }
    }
}

@Composable
private fun TestNote(
    title: String,
    message: String,
    accent: Color = testInk(),
) {
    val ink = testInk()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp)
            .padding(top = 56.dp)
            .testReveal(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestMatted(modifier = Modifier.size(84.dp), gap = 7.dp) {
            Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(text = title, style = TestType.heading, color = ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = TestType.aside.copy(fontSize = 17.sp, lineHeight = 22.sp),
            color = ink.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TestFeatured(
    song: Song,
    accent: Color,
    active: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
) {
    val ink = testInk()
    val onInk = MaterialTheme.colorScheme.background
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testReveal()
            .testTap(onClick = onClick)
            .padding(horizontal = TestEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TestMatted(modifier = Modifier.size(144.dp), gap = 6.dp) {
            TestCover(
                url = song.thumbnailUrl,
                modifier = Modifier.fillMaxWidth().height(130.dp),
                corner = 2.dp,
                pixels = 480,
                description = song.title,
            )
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(text = "HALLAZGO PRINCIPAL", style = TestType.label, color = accent)
            Spacer(Modifier.height(8.dp))
            Text(
                text = song.title,
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W500,
                    fontSize = 26.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.01).em,
                ),
                color = if (active) accent else ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artist,
                style = TestType.aside.copy(fontSize = 16.sp, lineHeight = 20.sp),
                color = ink.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            TestKey(onClick = onClick, size = 44.dp, filled = true, description = "Reproducir ${song.title}") {
                if (playing) {
                    PlayingEqualizer(color = onInk, modifier = Modifier.width(14.dp))
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = onInk, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun TestSongRow(
    number: Int,
    song: Song,
    accent: Color,
    active: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onArtist: (() -> Unit)?,
    onQueue: () -> Unit,
) {
    val ink = testInk()
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTap(onLongClick = { menu = true }, onClick = onClick)
                    .padding(horizontal = TestEdge, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = testTwoDigits(number),
                    style = TestType.mono,
                    color = if (active) accent else ink.copy(alpha = 0.32f),
                    modifier = Modifier.width(30.dp),
                )
                TestCover(
                    url = song.thumbnailUrl,
                    modifier = Modifier.size(50.dp),
                    corner = 2.dp,
                    pixels = 192,
                    description = song.title,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = TestType.title,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        style = TestType.aside,
                        color = ink.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (playing) {
                    PlayingEqualizer(color = ink, modifier = Modifier.padding(start = 8.dp).width(14.dp))
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Añadir a la cola") },
                    leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                    onClick = { menu = false; onQueue() },
                )
                if (onArtist != null) {
                    DropdownMenuItem(
                        text = { Text("Ir al artista") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        onClick = { menu = false; onArtist() },
                    )
                }
            }
        }
        TestHairline(modifier = Modifier.padding(start = TestEdge + 44.dp, end = TestEdge), alpha = 0.08f)
    }
}

@Composable
private fun TestArtistRow(artist: RelatedArtist, onClick: () -> Unit) {
    val ink = testInk()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onClick = onClick)
                .padding(horizontal = TestEdge, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(30.dp))
            TestCover(
                url = artist.thumbnailUrl,
                modifier = Modifier.size(50.dp),
                corner = 25.dp,
                pixels = 192,
                grayscale = true,
                description = artist.name,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = TestType.title,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = "ARTISTA", style = TestType.label, color = ink.copy(alpha = 0.45f))
            }
        }
        TestHairline(modifier = Modifier.padding(start = TestEdge + 44.dp, end = TestEdge), alpha = 0.08f)
    }
}

@Composable
private fun TestAlbumRow(album: Album, onClick: () -> Unit) {
    val ink = testInk()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onClick = onClick)
                .padding(horizontal = TestEdge, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(30.dp))
            TestCover(
                url = album.thumbnailUrl,
                modifier = Modifier.size(50.dp),
                corner = 2.dp,
                pixels = 192,
                description = album.title,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = TestType.title,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist,
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(text = "ÁLBUM", style = TestType.label, color = ink.copy(alpha = 0.4f))
        }
        TestHairline(modifier = Modifier.padding(start = TestEdge + 44.dp, end = TestEdge), alpha = 0.08f)
    }
}
