/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import com.frikimusic.ui.components.RecargaDeFormas
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.AlbumSource
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.PlaylistSource
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.social.SocialPerson
import com.frikimusic.spotify.models.SpotifyHomeFeedItem
import com.frikimusic.spotify.models.SpotifyHomeFeedSection
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.ShimmerBlock
import com.frikimusic.ui.components.SongRailSkeleton
import com.frikimusic.ui.components.StatisticsIcon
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
import com.frikimusic.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TestMaxWidth = 1_200.dp

private val TestMoods = listOf(
    "Para sentirte bien", "Romance", "Relajarse", "Fiesta",
    "Energía", "Trayecto", "Concentrarse", "Dormir",
)

private val TestGenres = listOf(
    "Pop", "Rock", "Hip hop", "Reggaetón", "Electrónica", "Latina",
    "Indie", "Jazz", "Clásica", "R&B", "Salsa", "Baladas",
    "Dormir", "Concentrarse", "Trayecto",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestHomeScreen(
    onSongClick: (Song) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onLocalPlaylistClick: (LocalPlaylist) -> Unit,
    onSettingsClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onRoomModeClick: () -> Unit,
    modifier: Modifier,
    viewModel: HomeViewModel,
) {
    val recentSongs by viewModel.recentSongs.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val moodSongs by viewModel.moodSongs.collectAsStateWithLifecycle()
    val selectedMood by viewModel.selectedMood.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val spotifyAuthenticated by viewModel.spotifyAuthenticated.collectAsStateWithLifecycle()
    val spotifyHome by viewModel.spotifyHome.collectAsStateWithLifecycle()
    val guestHomeSections by viewModel.guestHomeSections.collectAsStateWithLifecycle()
    val quickPicks by viewModel.quickPicks.collectAsStateWithLifecycle()
    val isLoadingQuickPicks by viewModel.isLoadingQuickPicks.collectAsStateWithLifecycle()
    val localPlaylists by viewModel.localPlaylists.collectAsStateWithLifecycle()
    val forgottenFavorites by viewModel.forgottenFavorites.collectAsStateWithLifecycle()
    val similarRecommendations by viewModel.similarRecommendations.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val aiDjEnabled by viewModel.aiDjEnabled.collectAsStateWithLifecycle()
    val friendsListening by viewModel.friendsListening.collectAsStateWithLifecycle()
    val isStartingAiDj by viewModel.isStartingAiDj.collectAsStateWithLifecycle()
    val aiDjError by viewModel.aiDjError.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val scope = rememberCoroutineScope()

    aiDjError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissAiDjError,
            title = { Text("Modo DJ con IA") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissAiDjError) { Text("Entendido") }
            },
        )
    }

    val accentSourceThumbnail = currentSong?.thumbnailUrl ?: quickPicks.firstOrNull()?.thumbnailUrl
        ?: recentSongs.firstOrNull()?.thumbnailUrl
    val sampledAccent by rememberArtworkAccentColor(accentSourceThumbnail, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) sampledAccent else MaterialTheme.colorScheme.primary,
        animationSpec = tween(900),
        label = "testAccent",
    )
    val ink = testInk()
    val lazyListState = rememberLazyListState()

    val quickPicksShelf = guestHomeSections.firstOrNull { testIsQuickPicksTitle(it.title) }
    val shelfSongs = quickPicksShelf?.songs.orEmpty()
    val heroFromQuickPicks = shelfSongs.isEmpty()
    val heroSongs = (if (heroFromQuickPicks) quickPicks else shelfSongs).take(10)
    val dailyDiscover = if (heroFromQuickPicks) quickPicks.drop(10).take(12) else quickPicks.take(12)
    val quickAccess = (recentSongs.ifEmpty { quickPicks }).take(5)
    val keepListening = recentSongs.drop(5).take(14)
    val plateSong = currentSong ?: recentSongs.firstOrNull() ?: heroSongs.firstOrNull()

    val onPlay: (Song) -> Unit = { song -> viewModel.playSong(song); onSongClick(song) }
    val onRadio: (Song) -> Unit = { song -> viewModel.startRadio(song); onSongClick(song) }
    val onSurprise: () -> Unit = {
        (quickPicks + recentSongs + forgottenFavorites + similarRecommendations)
            .distinctBy { it.id }
            .randomOrNull()
            ?.let(onPlay)
    }
    val onMoodToggle: (String) -> Unit = { mood ->
        if (selectedMood == mood) viewModel.clearMood() else viewModel.selectMood(mood)
    }

    val initialLoading = (isLoading || isLoadingQuickPicks) && heroSongs.isEmpty() && recentSongs.isEmpty()
    val showFeed = selectedMood == null
    val spotifySections = if (spotifyAuthenticated && appearance.showSpotifyContent) {
        spotifyHome?.sections.orEmpty()
            .filter { appearance.isSpotifySectionVisible(it.title) }
            .filterNot { testIsContinueListening(it.title) }
    } else {
        emptyList()
    }

    val pageBackdrop = com.frikimusic.ui.theme.artworkAwareBackdrop()

    Box(modifier = modifier.fillMaxSize().background(pageBackdrop)) {
        RecargaDeFormas(
            recargando = isRefreshing,
            onRecargar = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .widthIn(max = TestMaxWidth)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                var sectionNo = 0

                item(key = "t_header") {
                    Column {
                        TestMasthead(
                            userName = userName,
                            accent = accent,
                            onSettingsClick = onSettingsClick,
                            onStatisticsClick = onStatisticsClick,
                            onRoomModeClick = onRoomModeClick,
                        )
                        Spacer(Modifier.height(30.dp))
                        TestPlate(
                            song = plateSong,
                            hasCurrent = currentSong != null,
                            isPlaying = isPlaying,
                            accent = accent,
                            scroll = {
                                if (lazyListState.firstVisibleItemIndex == 0) {
                                    lazyListState.firstVisibleItemScrollOffset.toFloat()
                                } else {
                                    0f
                                }
                            },
                            onOpen = {
                                plateSong?.let { song ->
                                    if (currentSong != null) onSongClick(song) else onPlay(song)
                                }
                            },
                            onSurprise = onSurprise,
                        )
                    }
                }

                if (appearance.showHomeChips) {
                    item(key = "t_index") {
                        TestIndex(
                            moods = TestMoods,
                            selected = selectedMood,
                            accent = accent,
                            onSelect = onMoodToggle,
                            modifier = Modifier.padding(top = 30.dp, bottom = 4.dp),
                        )
                    }
                }

                if (!showFeed) {
                    val mood = selectedMood.orEmpty()
                    val no = ++sectionNo
                    item(key = "t_mood_title") {
                        TestSectionHeading(
                            number = no,
                            title = if (mood in TestGenres) "Lo mejor de $mood" else "Para $mood",
                            accent = accent,
                            modifier = Modifier.padding(top = 30.dp, bottom = 6.dp),
                            onPlayAll = moodSongs.firstOrNull()?.let { first -> { onPlay(first) } },
                        )
                    }
                    when {
                        isLoading && moodSongs.isEmpty() -> item(key = "t_mood_loading") {
                            SongRailSkeleton(cardSize = 142.dp)
                        }
                        moodSongs.isEmpty() -> item(key = "t_mood_empty") {
                            Text(
                                text = "No se encontraron recomendaciones para esta sección.",
                                style = TestType.aside,
                                color = ink.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = TestEdge, vertical = 16.dp),
                            )
                        }
                        else -> itemsIndexed(moodSongs, key = { index, song -> "t_mood_${index}_${song.id}" }) { index, song ->
                            TestTrackRow(
                                number = index + 1,
                                song = song,
                                isActive = currentSong?.id == song.id,
                                isPlaying = isPlaying,
                                accent = accent,
                                onClick = { onPlay(song) },
                            )
                        }
                    }
                }

                if (showFeed) {
                    if (initialLoading) {
                        item(key = "t_loading") {
                            Column(modifier = Modifier.padding(top = 24.dp)) {
                                ShimmerBlock(
                                    modifier = Modifier
                                        .padding(horizontal = TestEdge)
                                        .fillMaxWidth()
                                        .height(240.dp),
                                    shape = RoundedCornerShape(3.dp),
                                )
                                Spacer(Modifier.height(20.dp))
                                SongRailSkeleton(cardSize = 142.dp)
                            }
                        }
                    }

                    if (heroSongs.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_posters") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(
                                    number = no,
                                    title = quickPicksShelf?.title ?: "Selecciones rápidas",
                                    accent = accent,
                                    kicker = "Para ti",
                                )
                                Spacer(Modifier.height(18.dp))
                                TestPosterPager(
                                    songs = heroSongs,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onSongClick = onPlay,
                                )
                            }
                        }
                    }

                    if (quickAccess.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_quick_head") {
                            TestSectionHeading(
                                number = no,
                                title = "Acceso rápido",
                                accent = accent,
                                modifier = Modifier.padding(top = 46.dp, bottom = 6.dp),
                            )
                        }
                        itemsIndexed(quickAccess, key = { index, song -> "t_quick_${index}_${song.id}" }) { index, song ->
                            TestTrackRow(
                                number = index + 1,
                                song = song,
                                isActive = currentSong?.id == song.id,
                                isPlaying = isPlaying,
                                accent = accent,
                                onClick = { onPlay(song) },
                            )
                        }
                        item(key = "t_quick_surprise") {
                            TestSurpriseRow(accent = accent, onClick = onSurprise)
                        }
                    } else if (!initialLoading) {
                        item(key = "t_empty") {
                            TestEmpty(accent = accent, onSurprise = onSurprise)
                        }
                    }

                    item(key = "t_ai_dj") {
                        TestDjStrip(
                            enabled = aiDjEnabled,
                            working = isStartingAiDj,
                            accent = accent,
                            modifier = Modifier.padding(top = 38.dp),
                            onClick = {
                                if (aiDjEnabled) viewModel.startAiDjMode() else onSettingsClick()
                            },
                        )
                    }

                    if (friendsListening.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_friends") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(
                                    number = no,
                                    title = "Escuchando ahora",
                                    accent = accent,
                                    kicker = "Tus amistades",
                                )
                                Spacer(Modifier.height(18.dp))
                                TestFriendsRail(
                                    friends = friendsListening,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onSongClick = onPlay,
                                )
                            }
                        }
                    }

                    if (dailyDiscover.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_daily") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(
                                    number = no,
                                    title = "Tu descubrimiento diario",
                                    accent = accent,
                                    onPlayAll = { onPlay(dailyDiscover.first()) },
                                )
                                Spacer(Modifier.height(20.dp))
                                TestCardRail(
                                    songs = dailyDiscover,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onSongClick = onPlay,
                                    onRadio = onRadio,
                                    onQueue = viewModel::addToQueue,
                                )
                            }
                        }
                    } else if (isLoadingQuickPicks && quickPicks.isEmpty() && !initialLoading) {
                        val no = ++sectionNo
                        item(key = "t_daily_loading") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(number = no, title = "Recomendado para ti", accent = accent)
                                Spacer(Modifier.height(20.dp))
                                SongRailSkeleton(cardSize = 142.dp)
                            }
                        }
                    }

                    if (keepListening.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_keep") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(number = no, title = "Sigue escuchando", accent = accent)
                                Spacer(Modifier.height(20.dp))
                                TestContactSheet(
                                    songs = keepListening,
                                    currentSong = currentSong,
                                    accent = accent,
                                    onSongClick = onPlay,
                                )
                            }
                        }
                    }

                    if (localPlaylists.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_playlists") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(number = no, title = "Tus playlists", accent = accent)
                                Spacer(Modifier.height(22.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = TestEdge),
                                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                                ) {
                                    itemsIndexed(localPlaylists.take(12), key = { _, item -> "t_pl_${item.id}" }) { _, playlist ->
                                        TestFolder(
                                            playlist = playlist,
                                            accent = accent,
                                            onClick = { onLocalPlaylistClick(playlist) },
                                            onPlay = {
                                                playlist.songs.firstOrNull()?.let { first ->
                                                    viewModel.playLocalPlaylist(playlist)
                                                    onSongClick(first)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (forgottenFavorites.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_forgotten_head") {
                            TestSectionHeading(
                                number = no,
                                title = "Favoritos olvidados",
                                accent = accent,
                                modifier = Modifier.padding(top = 46.dp, bottom = 6.dp),
                                onPlayAll = { onPlay(forgottenFavorites.first()) },
                            )
                        }
                        itemsIndexed(forgottenFavorites.take(6), key = { index, song -> "t_forgotten_${index}_${song.id}" }) { index, song ->
                            var menuOpen by remember { mutableStateOf(false) }
                            TestTrackRow(
                                number = index + 1,
                                song = song,
                                isActive = currentSong?.id == song.id,
                                isPlaying = isPlaying,
                                accent = accent,
                                onClick = { onPlay(song) },
                                trailing = {
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(
                                                Icons.Default.MoreVert,
                                                contentDescription = "Más opciones",
                                                tint = ink.copy(alpha = 0.55f),
                                            )
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Iniciar radio") },
                                                leadingIcon = { Icon(Icons.Outlined.Radio, contentDescription = null) },
                                                onClick = { menuOpen = false; onRadio(song) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Añadir a la cola") },
                                                leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                                                onClick = { menuOpen = false; viewModel.addToQueue(song) },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }

                    if (similarRecommendations.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_similar") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(
                                    number = no,
                                    title = "Más como esto",
                                    accent = accent,
                                    kicker = "Según lo que más escuchas",
                                )
                                Spacer(Modifier.height(20.dp))
                                TestCardRail(
                                    songs = similarRecommendations,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onSongClick = onPlay,
                                    onRadio = onRadio,
                                    onQueue = viewModel::addToQueue,
                                )
                            }
                        }
                    }

                    if (guestHomeSections.isNotEmpty()) {
                        val sections = guestHomeSections.filterNot { it === quickPicksShelf }.take(4)
                        val base = sectionNo
                        sectionNo += sections.size
                        itemsIndexed(sections, key = { _, section -> "t_guest_${section.title}" }) { index, section ->
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(number = base + index + 1, title = section.title, accent = accent)
                                Spacer(Modifier.height(20.dp))
                                if (index % 2 == 0) {
                                    TestCardRail(
                                        songs = section.songs,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        accent = accent,
                                        onSongClick = onPlay,
                                        onRadio = onRadio,
                                        onQueue = viewModel::addToQueue,
                                    )
                                } else {
                                    TestContactSheet(
                                        songs = section.songs,
                                        currentSong = currentSong,
                                        accent = accent,
                                        onSongClick = onPlay,
                                    )
                                }
                            }
                        }
                    }

                    if (artists.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "t_artists") {
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSectionHeading(number = no, title = "Artistas que escuchaste", accent = accent)
                                Spacer(Modifier.height(22.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = TestEdge),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(artists, key = { _, artist -> "t_artist_${artist.name}" }) { index, artist ->
                                        TestPortrait(
                                            name = artist.name,
                                            photo = artist.thumbnailUrl,
                                            index = index,
                                            onClick = { onArtistClick(artist.name) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (spotifySections.isNotEmpty()) {
                        val spotifyBase = sectionNo
                        sectionNo += spotifySections.size
                        itemsIndexed(spotifySections, key = { _, section -> "t_spotify_${section.title}" }) { index, section ->
                            Column(modifier = Modifier.padding(top = 46.dp)) {
                                TestSpotifySection(
                                    section = section,
                                    number = spotifyBase + index + 1,
                                    accent = accent,
                                    onArtistClick = onArtistClick,
                                    onAlbumClick = onAlbumClick,
                                    onPlaylistClick = onPlaylistClick,
                                )
                            }
                        }
                    }
                }

                val genresNo = ++sectionNo
                item(key = "t_genres") {
                    Column(modifier = Modifier.padding(top = 52.dp)) {
                        TestSectionHeading(number = genresNo, title = "Géneros y estados de ánimo", accent = accent)
                        Spacer(Modifier.height(10.dp))
                        TestGenreIndex(
                            genres = TestGenres,
                            selected = selectedMood,
                            accent = accent,
                            onPick = { genre ->
                                viewModel.selectMood(genre)
                                scope.launch { lazyListState.animateScrollToItem(0) }
                            },
                        )
                    }
                }

                item(key = "t_colophon") {
                    TestColophon(
                        accent = accent,
                        modifier = Modifier.padding(top = 56.dp),
                        onClick = { scope.launch { lazyListState.animateScrollToItem(0) } },
                    )
                }

                item(key = "t_bottom") {
                    Spacer(Modifier.height(48.dp + LocalBottomBarInset.current))
                }
            }
        }
    }
}

private fun testIsContinueListening(title: String?): Boolean {
    val t = title.orEmpty().lowercase()
    return t.contains("sigue escuchando") || t.contains("jump back") || t.contains("recent") || t.contains("reciente")
}

private fun testIsQuickPicksTitle(title: String): Boolean {
    val normalized = title.lowercase()
        .replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u")
    return (normalized.contains("seleccion") && normalized.contains("rapid")) ||
        normalized.contains("quick pick")
}

private fun testGreeting(hour: Int): String = when (hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

@Composable
private fun TestMasthead(
    userName: String?,
    accent: Color,
    onSettingsClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onRoomModeClick: () -> Unit,
) {
    val ink = testInk()
    val now = remember { LocalDateTime.now() }
    val dateLine = remember {
        now.format(DateTimeFormatter.ofPattern("EEEE · d MMM", Locale.forLanguageTag("es"))).uppercase()
    }
    val clock = remember { now.format(DateTimeFormatter.ofPattern("HH:mm")) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = TestEdge)
            .padding(top = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "FRIKIMUSIC",
                style = TestType.labelLarge.copy(letterSpacing = 0.36.em),
                color = ink.copy(alpha = 0.86f),
            )
            Spacer(Modifier.weight(1f))
            TestKey(onClick = onStatisticsClick, size = 36.dp, description = "Estadísticas") {
                StatisticsIcon(color = ink.copy(alpha = 0.82f))
            }
            Spacer(Modifier.width(8.dp))
            TestKey(onClick = onRoomModeClick, size = 36.dp, description = "Modo sala") {
                Icon(Icons.Default.Groups, contentDescription = null, tint = ink.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            TestKey(onClick = onSettingsClick, size = 36.dp, description = "Ajustes") {
                Icon(Icons.Default.Settings, contentDescription = null, tint = ink.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(34.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = dateLine, style = TestType.label, color = ink.copy(alpha = 0.55f), maxLines = 1)
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(0.75.dp)
                    .background(ink.copy(alpha = 0.14f)),
            )
            Spacer(Modifier.width(12.dp))
            Text(text = clock, style = TestType.mono, color = ink.copy(alpha = 0.55f))
        }
        Spacer(Modifier.height(16.dp))
        val nameColor = lerp(ink, accent, 0.4f)
        Text(
            text = buildAnnotatedString {
                append(testGreeting(now.hour))
                if (!userName.isNullOrBlank()) {
                    append(",\n")
                    withStyle(
                        SpanStyle(
                            fontFamily = TestSerifItalic,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.W400,
                            fontSize = 44.sp,
                            color = nameColor,
                        ),
                    ) { append(userName) }
                }
            },
            style = TestType.masthead,
            color = ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TestPlate(
    song: Song?,
    hasCurrent: Boolean,
    isPlaying: Boolean,
    accent: Color,
    scroll: () -> Float,
    onOpen: () -> Unit,
    onSurprise: () -> Unit,
) {
    val ink = testInk()
    val onInk = MaterialTheme.colorScheme.background
    val label = when {
        song == null -> "PARA EMPEZAR"
        hasCurrent && isPlaying -> "SUENA AHORA"
        hasCurrent -> "EN PAUSA"
        else -> "TU ÚLTIMA ESCUCHA"
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge),
    ) {
        val side = maxWidth.coerceAtMost(440.dp)
        Column(modifier = Modifier.width(side)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(10.dp))
                Text(text = label, style = TestType.label, color = ink.copy(alpha = 0.7f))
                Spacer(Modifier.weight(1f))
                if (hasCurrent && isPlaying) {
                    PlayingEqualizer(color = accent, modifier = Modifier.width(14.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(side)
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                                center = center,
                                radius = this.size.minDimension * 0.82f,
                            ),
                        )
                    },
            ) {
                TestMatted(modifier = Modifier.fillMaxSize(), gap = 9.dp) {
                    if (song != null) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(2.dp))
                                .testTap(onClick = onOpen),
                        ) {
                            AsyncImage(
                                model = song.thumbnailUrl.artworkAtSize(768),
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.1f
                                        scaleY = 1.1f
                                        translationY = scroll() * 0.06f
                                    },
                            )
                        }
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .testTap(onClick = onSurprise),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = ink.copy(alpha = 0.35f),
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "Aún no hay nada por aquí",
                        style = TestType.display,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = song?.artist ?: "Reproduce algo y tu Home empezará a llenarse.",
                        style = TestType.aside.copy(fontSize = 17.sp, lineHeight = 21.sp),
                        color = ink.copy(alpha = 0.66f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(16.dp))
                TestKey(
                    onClick = if (song != null) onOpen else onSurprise,
                    size = 58.dp,
                    filled = true,
                    description = if (song != null) "Reproducir ${song.title}" else "Sorpréndeme",
                ) {
                    if (hasCurrent && isPlaying) {
                        PlayingEqualizer(color = onInk, modifier = Modifier.width(16.dp))
                    } else {
                        Icon(
                            if (song != null) Icons.Default.PlayArrow else Icons.Default.Shuffle,
                            contentDescription = null,
                            tint = onInk,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TestIndex(
    moods: List<String>,
    selected: String?,
    accent: Color,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = testInk()
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth()) {
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge))
        LazyRow(
            contentPadding = PaddingValues(horizontal = TestEdge),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            itemsIndexed(moods, key = { _, mood -> mood }) { _, mood ->
                val on = mood == selected
                val fraction by animateFloatAsState(
                    targetValue = if (on) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
                    label = "testIndexUnderline",
                )
                val color by animateColorAsState(
                    targetValue = if (on) ink else ink.copy(alpha = 0.5f),
                    animationSpec = tween(240),
                    label = "testIndexColor",
                )
                Text(
                    text = mood,
                    style = TextStyle(
                        fontFamily = if (on) TestDisplay else TestSerifItalic,
                        fontStyle = if (on) FontStyle.Normal else FontStyle.Italic,
                        fontWeight = if (on) FontWeight.W600 else FontWeight.W400,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                    ),
                    color = color,
                    maxLines = 1,
                    modifier = Modifier
                        .testTap {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(mood)
                        }
                        .drawBehind {
                            val y = size.height - 4.dp.toPx()
                            drawLine(
                                color = accent,
                                start = Offset(0f, y),
                                end = Offset(size.width * fraction, y),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                        .padding(vertical = 14.dp),
                )
            }
        }
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge))
    }
}

@Composable
private fun TestPosterPager(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
) {
    val ink = testInk()
    val onInk = MaterialTheme.colorScheme.background
    val pager = rememberPagerState(pageCount = { songs.size })
    LaunchedEffect(pager, songs.size) {
        while (true) {
            delay(7_000)
            if (songs.size > 1 && !pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % songs.size)
            }
        }
    }
    val posterWidth = (LocalConfiguration.current.screenWidthDp.dp * 0.64f).coerceAtMost(300.dp)
    val posterHeight = posterWidth * 1.25f
    val track by animateFloatAsState(
        targetValue = (pager.currentPage + 1f) / songs.size.coerceAtLeast(1),
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 120f),
        label = "testPosterTrack",
    )

    Column {
        HorizontalPager(
            state = pager,
            pageSize = PageSize.Fixed(posterWidth),
            contentPadding = PaddingValues(horizontal = TestEdge),
            pageSpacing = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(posterHeight + 144.dp),
        ) { page ->
            val song = songs[page]
            val active = currentSong?.id == song.id
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                        val k = 1f - kotlin.math.abs(offset)
                        scaleX = lerpFloat(0.93f, 1f, k)
                        scaleY = lerpFloat(0.93f, 1f, k)
                        alpha = lerpFloat(0.5f, 1f, k)
                    },
            ) {
                Spacer(Modifier.height(58.dp))
                Box(
                    modifier = Modifier
                        .width(posterWidth)
                        .height(posterHeight)
                        .testTap { onSongClick(song) },
                ) {
                    TestCover(
                        url = song.thumbnailUrl,
                        modifier = Modifier.fillMaxSize(),
                        corner = 2.dp,
                        pixels = 768,
                        description = song.title,
                    )
                    Text(
                        text = testTwoDigits(page + 1),
                        style = TextStyle(
                            fontFamily = TestDisplay,
                            fontWeight = FontWeight.W300,
                            fontSize = 112.sp,
                            lineHeight = 112.sp,
                            drawStyle = Stroke(width = 1.2f),
                        ),
                        color = ink.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-6).dp, y = (-46).dp),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ink),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (active && isPlaying) {
                            PlayingEqualizer(color = onInk, modifier = Modifier.width(13.dp))
                        } else {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Reproducir ${song.title}",
                                tint = onInk,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = song.title,
                    style = TestType.cardTitle.copy(fontSize = 22.sp, lineHeight = 24.sp),
                    color = if (active) accent else ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(posterWidth),
                )
                Text(
                    text = song.artist,
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(posterWidth),
                )
            }
        }
        if (songs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = TestEdge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = testTwoDigits(pager.currentPage + 1), style = TestType.mono, color = ink.copy(alpha = 0.75f))
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(ink.copy(alpha = 0.14f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(track)
                            .background(accent),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(text = testTwoDigits(songs.size), style = TestType.mono, color = ink.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun TestTrackRow(
    number: Int,
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ink = testInk()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onClick = onClick)
                .padding(horizontal = TestEdge, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = testTwoDigits(number),
                style = TestType.mono,
                color = if (isActive) accent else ink.copy(alpha = 0.34f),
                modifier = Modifier.width(30.dp),
            )
            TestCover(
                url = song.thumbnailUrl,
                modifier = Modifier.size(52.dp),
                corner = 2.dp,
                pixels = 192,
                description = song.title,
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = TestType.title,
                    color = if (isActive) accent else ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isActive && isPlaying) {
                PlayingEqualizer(color = accent, modifier = Modifier.padding(horizontal = 8.dp).width(14.dp))
            }
            trailing?.invoke()
        }
        TestHairline(
            modifier = Modifier.padding(start = TestEdge + 46.dp, end = TestEdge),
            alpha = 0.08f,
        )
    }
}

@Composable
private fun TestSurpriseRow(accent: Color, onClick: () -> Unit) {
    val ink = testInk()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTap(onClick = onClick)
            .padding(horizontal = TestEdge, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 46.dp)
                .size(32.dp)
                .clip(CircleShape)
                .border(0.75.dp, accent.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = "Sorpréndeme",
            style = TestType.aside.copy(fontSize = 18.sp, lineHeight = 22.sp),
            color = ink.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun TestEmpty(accent: Color, onSurprise: () -> Unit) {
    val ink = testInk()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestMatted(modifier = Modifier.size(112.dp), gap = 8.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Aún no hay nada por aquí",
            style = TestType.heading,
            color = ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Reproduce algo y tu Home empezará a llenarse.",
            style = TestType.aside,
            color = ink.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onSurprise) {
            Text("Sorpréndeme", style = TestType.labelLarge, color = accent)
        }
    }
}

@Composable
private fun TestDjStrip(
    enabled: Boolean,
    working: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = testInk()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge)
            .testReveal(),
    ) {
        TestHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onClick = onClick)
                .padding(vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "MODO DJ  ·  IA", style = TestType.label, color = accent)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (enabled) "Deja que la IA arme tu sesión" else "Activa el modo DJ en ajustes",
                    style = TestType.display.copy(fontSize = 25.sp, lineHeight = 28.sp),
                    color = ink,
                )
            }
            Spacer(Modifier.width(16.dp))
            TestKey(onClick = onClick, size = 44.dp, description = "Iniciar modo DJ") {
                if (working) {
                    CircularProgressIndicator(color = ink, strokeWidth = 1.5.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        TestHairline()
    }
}

@Composable
private fun TestFriendsRail(
    friends: List<SocialPerson>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
) {
    val ink = testInk()
    LazyRow(
        contentPadding = PaddingValues(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(friends, key = { _, person -> "t_friend_${person.userId}" }) { _, friend ->
            val videoId = friend.videoId.orEmpty()
            val song = Song(
                id = videoId,
                title = friend.title.orEmpty(),
                artist = friend.artist.orEmpty(),
                durationSeconds = 0,
                thumbnailUrl = friend.artworkUrl.orEmpty(),
                videoId = videoId,
            )
            val sameSong = currentSong?.id == videoId
            val shape = RoundedCornerShape(3.dp)
            Row(
                modifier = Modifier
                    .width(284.dp)
                    .clip(shape)
                    .border(0.75.dp, ink.copy(alpha = 0.16f), shape)
                    .testTap { onSongClick(song) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TestCover(
                    url = song.thumbnailUrl,
                    modifier = Modifier.size(64.dp),
                    corner = 2.dp,
                    pixels = 240,
                    description = song.title,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = friend.displayName.uppercase(),
                        style = TestType.label,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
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
                if (sameSong && isPlaying) {
                    PlayingEqualizer(color = accent, modifier = Modifier.padding(start = 8.dp).width(14.dp))
                }
            }
        }
    }
}

@Composable
private fun TestCardRail(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
    onRadio: (Song) -> Unit,
    onQueue: (Song) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(songs, key = { index, song -> "t_card_${index}_${song.id}" }) { _, song ->
            val active = currentSong?.id == song.id
            TestCard(
                coverUrl = song.thumbnailUrl,
                title = song.title,
                subtitle = song.artist,
                size = 156.dp,
                active = active,
                playing = active && isPlaying,
                accent = accent,
                onClick = { onSongClick(song) },
                onRadio = { onRadio(song) },
                onQueue = { onQueue(song) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TestCard(
    coverUrl: String?,
    title: String,
    subtitle: String,
    size: Dp,
    active: Boolean,
    playing: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onRadio: (() -> Unit)? = null,
    onQueue: (() -> Unit)? = null,
) {
    val ink = testInk()
    var menuOpen by remember { mutableStateOf(false) }
    val bar by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "testCardBar",
    )
    Column(
        modifier = Modifier
            .width(size)
            .testTap(
                onLongClick = if (onRadio != null) ({ menuOpen = true }) else null,
                onClick = onClick,
            ),
    ) {
        Box(modifier = Modifier.size(size)) {
            TestCover(
                url = coverUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 2.dp,
                pixels = 512,
                description = title,
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(bar)
                    .height(2.dp)
                    .background(accent),
            )
            if (playing) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingEqualizer(color = Color.White, modifier = Modifier.width(11.dp))
                }
            }
            if (onRadio != null) {
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Iniciar radio") },
                        leadingIcon = { Icon(Icons.Outlined.Radio, contentDescription = null) },
                        onClick = { menuOpen = false; onRadio() },
                    )
                    if (onQueue != null) {
                        DropdownMenuItem(
                            text = { Text("Añadir a la cola") },
                            leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                            onClick = { menuOpen = false; onQueue() },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Text(
            text = title,
            style = TestType.cardTitle,
            color = if (active) accent else ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle.uppercase(),
            style = TestType.label,
            color = ink.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TestContactSheet(
    songs: List<Song>,
    currentSong: Song?,
    accent: Color,
    onSongClick: (Song) -> Unit,
) {
    val columns = remember(songs) { songs.chunked(2) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(columns, key = { column, pair -> "t_sheet_${column}_${pair.first().id}" }) { column, pair ->
            Column(
                modifier = Modifier.padding(top = if (column % 2 == 1) 24.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEachIndexed { row, song ->
                    TestTile(
                        song = song,
                        number = column * 2 + row + 1,
                        active = currentSong?.id == song.id,
                        accent = accent,
                        onClick = { onSongClick(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TestTile(
    song: Song,
    number: Int,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(124.dp)
            .testTap(onClick = onClick),
    ) {
        TestCover(
            url = song.thumbnailUrl,
            modifier = Modifier.fillMaxSize(),
            corner = 2.dp,
            pixels = 384,
            description = song.title,
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                .padding(start = 9.dp, end = 9.dp, top = 22.dp, bottom = 8.dp),
        ) {
            Text(
                text = testTwoDigits(number),
                style = TestType.mono.copy(fontSize = 9.sp),
                color = if (active) accent else Color.White.copy(alpha = 0.6f),
            )
            Text(
                text = song.title,
                style = TestType.title.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TestFolder(
    playlist: LocalPlaylist,
    accent: Color,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    val ink = testInk()
    val onAccent = MaterialTheme.colorScheme.background
    val size = 128.dp
    val step = 12.dp
    val covers = playlist.songs.map { it.thumbnailUrl }
    Column(
        modifier = Modifier
            .width(size + step * 2)
            .testTap(onClick = onClick),
    ) {
        Box(modifier = Modifier.size(size + step * 2)) {
            TestCover(
                url = covers.getOrNull(2),
                modifier = Modifier
                    .offset(x = step * 2, y = 0.dp)
                    .size(size)
                    .graphicsLayer { alpha = 0.42f },
                corner = 2.dp,
                pixels = 256,
            )
            TestCover(
                url = covers.getOrNull(1),
                modifier = Modifier
                    .offset(x = step, y = step)
                    .size(size)
                    .graphicsLayer { alpha = 0.7f },
                corner = 2.dp,
                pixels = 256,
            )
            val frontUrl = playlist.coverUri ?: covers.getOrNull(0)
            Box(
                modifier = Modifier
                    .offset(x = 0.dp, y = step * 2)
                    .size(size),
                contentAlignment = Alignment.Center,
            ) {
                TestCover(
                    url = frontUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 2.dp,
                    pixels = 384,
                    description = playlist.name,
                )
                if (frontUrl.isNullOrBlank()) {
                    Icon(
                        Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = ink.copy(alpha = 0.4f),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            if (playlist.songs.isNotEmpty()) {
                TestKey(
                    onClick = onPlay,
                    size = 34.dp,
                    filled = true,
                    description = "Reproducir ${playlist.name}",
                    modifier = Modifier.offset(x = size - 40.dp, y = size - 4.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = onAccent, modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = playlist.name,
            style = TestType.cardTitle,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = (if (playlist.songs.size == 1) "1 canción" else "${playlist.songs.size} canciones").uppercase(),
            style = TestType.label,
            color = ink.copy(alpha = 0.5f),
            maxLines = 1,
        )
    }
}

@Composable
private fun TestPortrait(
    name: String,
    photo: String?,
    index: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(116.dp)
            .height(156.dp)
            .testTap(onClick = onClick),
    ) {
        TestCover(
            url = photo,
            modifier = Modifier.fillMaxSize(),
            corner = 2.dp,
            pixels = 384,
            grayscale = true,
            description = name,
        )
        Text(
            text = testTwoDigits(index + 1),
            style = TestType.mono.copy(fontSize = 9.sp),
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
        Text(
            text = name.uppercase(),
            style = TestType.label.copy(letterSpacing = 0.14.em),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .padding(start = 9.dp, end = 9.dp, top = 28.dp, bottom = 9.dp),
        )
    }
}

@Composable
private fun TestSpotifySection(
    section: SpotifyHomeFeedSection,
    number: Int,
    accent: Color,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
) {
    if (section.items.isEmpty()) return
    TestSectionHeading(number = number, title = section.title ?: "Spotify", accent = accent, kicker = "Spotify")
    Spacer(Modifier.height(20.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(section.items, key = { index, item -> "${index}_${item.hashCode()}" }) { index, item ->
            when (item) {
                is SpotifyHomeFeedItem.Artist -> TestPortrait(
                    name = item.name,
                    photo = item.imageUrl,
                    index = index,
                    onClick = { onArtistClick(item.name) },
                )
                is SpotifyHomeFeedItem.Album -> TestCard(
                    coverUrl = item.imageUrl,
                    title = item.name,
                    subtitle = item.artists.joinToString { it.name },
                    size = 140.dp,
                    active = false,
                    playing = false,
                    accent = accent,
                    onClick = {
                        onAlbumClick(
                            Album(
                                item.id,
                                item.name,
                                item.artists.firstOrNull()?.name.orEmpty(),
                                null,
                                item.imageUrl.orEmpty(),
                                item.albumType ?: "Álbum",
                                AlbumSource.SPOTIFY,
                            ),
                        )
                    },
                )
                is SpotifyHomeFeedItem.Playlist -> TestCard(
                    coverUrl = item.imageUrl,
                    title = item.name,
                    subtitle = "Playlist",
                    size = 140.dp,
                    active = false,
                    playing = false,
                    accent = accent,
                    onClick = {
                        onPlaylistClick(
                            Playlist(item.id, item.name, item.imageUrl.orEmpty(), item.totalCount, source = PlaylistSource.SPOTIFY),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun TestGenreIndex(
    genres: List<String>,
    selected: String?,
    accent: Color,
    onPick: (String) -> Unit,
) {
    val ink = testInk()
    val rows = remember(genres) { genres.chunked(2) }
    Column(modifier = Modifier.padding(horizontal = TestEdge)) {
        rows.forEachIndexed { rowIndex, pair ->
            Row(modifier = Modifier.fillMaxWidth()) {
                pair.forEachIndexed { column, genre ->
                    val number = rowIndex * 2 + column + 1
                    val picked = selected == genre
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .testTap { onPick(genre) }
                            .padding(vertical = 14.dp)
                            .padding(end = if (column == 0) 14.dp else 0.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = testTwoDigits(number),
                            style = TestType.mono.copy(fontSize = 9.sp),
                            color = if (picked) accent else ink.copy(alpha = 0.32f),
                            modifier = Modifier.padding(end = 8.dp, bottom = 5.dp),
                        )
                        Text(
                            text = genre,
                            style = TextStyle(
                                fontFamily = TestDisplay,
                                fontWeight = if (picked) FontWeight.W600 else FontWeight.W400,
                                fontSize = 24.sp,
                                lineHeight = 26.sp,
                                letterSpacing = (-0.01).em,
                            ),
                            color = if (picked) accent else ink.copy(alpha = 0.9f),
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
private fun TestColophon(
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val ink = testInk()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge)
            .testReveal(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .width(28.dp)
                .height(0.75.dp)
                .background(accent),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = "FRIKIMUSIC",
            style = TextStyle(
                fontFamily = TestDisplay,
                fontWeight = FontWeight.W400,
                fontSize = 22.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.42.em,
            ),
            color = ink.copy(alpha = 0.85f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Escucha con calma.",
            style = TestType.aside,
            color = ink.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(24.dp))
        TestKey(onClick = onClick, size = 40.dp, description = "Volver al inicio") {
            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = ink.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
        }
    }
}
