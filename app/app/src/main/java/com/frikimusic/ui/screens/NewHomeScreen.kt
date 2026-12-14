/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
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
import com.frikimusic.ui.components.AiDjBanner
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.ShimmerBlock
import com.frikimusic.ui.components.SongRailSkeleton
import com.frikimusic.ui.components.StatisticsIcon
import com.frikimusic.ui.components.SurcoArch
import com.frikimusic.ui.components.SurcoDisc
import com.frikimusic.ui.components.SurcoSpectrum
import com.frikimusic.ui.components.SurcoRunout
import com.frikimusic.ui.components.VinylRecord
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.onAccentColor
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SurcoMaxWidth = 1_200.dp
private val SurcoEdge = 22.dp
private val SurcoMastheadHeight = 520.dp

private val SurcoMoods = listOf(
    "Para sentirte bien", "Romance", "Relajarse", "Fiesta",
    "Energía", "Trayecto", "Concentrarse", "Dormir",
)

private val SurcoGenres = listOf(
    "Pop", "Rock", "Hip hop", "Reggaetón", "Electrónica", "Latina",
    "Indie", "Jazz", "Clásica", "R&B", "Salsa", "Baladas",
    "Dormir", "Concentrarse", "Trayecto",
)

private val SurcoGenreSizes = listOf(30, 19, 24, 17, 34, 21)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewHomeScreen(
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
        animationSpec = tween(700),
        label = "surcoAccent",
    )
    val ink = MaterialTheme.colorScheme.onBackground
    val haptic = LocalHapticFeedback.current
    var mastheadDesign by rememberSaveable { mutableIntStateOf(0) }

    val lazyListState = rememberLazyListState()

    val quickPicksShelf = guestHomeSections.firstOrNull { surcoIsQuickPicksTitle(it.title) }
    val shelfSongs = quickPicksShelf?.songs.orEmpty()
    val heroFromQuickPicks = shelfSongs.isEmpty()
    val heroSongs = (if (heroFromQuickPicks) quickPicks else shelfSongs).take(10)
    val dailyDiscover = if (heroFromQuickPicks) quickPicks.drop(10).take(12) else quickPicks.take(12)
    val quickAccess = (recentSongs.ifEmpty { quickPicks }).take(5)
    val keepListening = recentSongs.drop(5).take(14)
    val discSong = currentSong ?: recentSongs.firstOrNull() ?: heroSongs.firstOrNull()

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
            .filterNot { surcoIsContinueListening(it.title) }
    } else {
        emptyList()
    }

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .widthIn(max = SurcoMaxWidth)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                var sectionNo = 0

                item(key = "n_header") {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxWidth()
                            .height(SurcoMastheadHeight)
                            .clipToBounds(),
                    ) {
                        val onArtClick: (() -> Unit)? = discSong?.let { song ->
                            { if (currentSong != null) onSongClick(song) else onPlay(song) }
                        }
                        val onArtDouble: () -> Unit = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            mastheadDesign = (mastheadDesign + 1) % 3
                        }
                        Crossfade(
                            targetState = mastheadDesign,
                            animationSpec = tween(520),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val scrolled = if (lazyListState.firstVisibleItemIndex == 0) {
                                        lazyListState.firstVisibleItemScrollOffset.toFloat()
                                    } else {
                                        4_000f
                                    }
                                    translationY = scrolled * 0.3f
                                    alpha = (1f - scrolled / (SurcoMastheadHeight.toPx() * 0.9f)).coerceIn(0f, 1f)
                                },
                            label = "surcoMastheadDesign",
                        ) { design ->
                            when (design) {
                                0 -> {
                                val disc = (maxWidth * 0.98f).coerceAtMost(430.dp)
                                val discX = maxWidth - disc * 0.70f
                                val discY = SurcoMastheadHeight - disc * 0.70f
                                Box(Modifier.fillMaxSize()) {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .drawBehind {
                                                val c = Offset((discX + disc / 2).toPx(), (discY + disc / 2).toPx())
                                                drawRect(
                                                    Brush.radialGradient(
                                                        colors = listOf(
                                                            accent.copy(alpha = 0.32f),
                                                            accent.copy(alpha = 0.08f),
                                                            Color.Transparent,
                                                        ),
                                                        center = c,
                                                        radius = disc.toPx() * 0.95f,
                                                    ),
                                                )
                                            },
                                    )
                                    SurcoDisc(
                                        diameter = disc,
                                        coverUrl = discSong?.thumbnailUrl,
                                        accent = accent,
                                        spinning = isPlaying,
                                        modifier = Modifier.offset(x = discX, y = discY),
                                        onClick = onArtClick,
                                        onDoubleClick = onArtDouble,
                                    )
                                }
                                }
                                1 -> {
                                val archW = (maxWidth * 0.46f).coerceAtMost(260.dp)
                                val archH = SurcoMastheadHeight - 210.dp
                                Box(Modifier.fillMaxSize()) {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .drawBehind {
                                                val c = Offset(size.width - (archW / 2 + 44.dp).toPx(), size.height * 0.70f)
                                                drawRect(
                                                    Brush.radialGradient(
                                                        colors = listOf(
                                                            accent.copy(alpha = 0.30f),
                                                            accent.copy(alpha = 0.07f),
                                                            Color.Transparent,
                                                        ),
                                                        center = c,
                                                        radius = archW.toPx() * 1.5f,
                                                    ),
                                                )
                                            },
                                    )
                                    SurcoArch(
                                        width = archW,
                                        height = archH,
                                        coverUrl = discSong?.thumbnailUrl,
                                        accent = accent,
                                        playing = isPlaying,
                                        modifier = Modifier.align(Alignment.BottomEnd),
                                        onClick = onArtClick,
                                        onDoubleClick = onArtDouble,
                                    )
                                }
                                }
                                else -> {
                                    val barsW = (maxWidth * 0.50f).coerceAtMost(280.dp)
                                    val barsH = SurcoMastheadHeight - 210.dp
                                    Box(Modifier.fillMaxSize()) {
                                        Box(
                                            Modifier
                                                .matchParentSize()
                                                .drawBehind {
                                                    val c = Offset(size.width - (barsW / 2 + SurcoEdge).toPx(), size.height * 0.62f)
                                                    drawRect(
                                                        Brush.radialGradient(
                                                            colors = listOf(
                                                                accent.copy(alpha = 0.30f),
                                                                accent.copy(alpha = 0.07f),
                                                                Color.Transparent,
                                                            ),
                                                            center = c,
                                                            radius = barsW.toPx() * 1.4f,
                                                        ),
                                                    )
                                                },
                                        )
                                        SurcoSpectrum(
                                            width = barsW,
                                            height = barsH,
                                            coverUrl = discSong?.thumbnailUrl,
                                            accent = accent,
                                            playing = isPlaying,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = SurcoEdge, bottom = 28.dp),
                                            onClick = onArtClick,
                                            onDoubleClick = onArtDouble,
                                        )
                                    }
                                }
                            }
                        }
                        SurcoHeader(
                            userName = userName,
                            accent = accent,
                            spinning = isPlaying,
                            onSettingsClick = onSettingsClick,
                            onStatisticsClick = onStatisticsClick,
                            onRoomModeClick = onRoomModeClick,
                        )
                        currentSong?.let { song ->
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .widthIn(max = maxWidth * when (mastheadDesign) { 0 -> 0.62f; 1 -> 0.36f; else -> 0.34f })
                                    .padding(start = SurcoEdge, bottom = 28.dp),
                            ) {
                                Text(
                                    text = if (isPlaying) "SONANDO AHORA" else "EN PAUSA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 3.sp,
                                    color = accent,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 26.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = (-0.5).sp,
                                    color = ink,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (appearance.showHomeChips) {
                    item(key = "n_tuner") {
                        SurcoTuner(
                            moods = SurcoMoods,
                            selected = selectedMood,
                            accent = accent,
                            onSelect = onMoodToggle,
                            modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                        )
                    }
                }

                if (!showFeed) {
                    val mood = selectedMood.orEmpty()
                    val no = ++sectionNo
                    item(key = "n_mood_title") {
                        SurcoHeading(
                            number = no,
                            title = if (mood in SurcoGenres) "Lo mejor de $mood" else "Para $mood",
                            accent = accent,
                            modifier = Modifier.padding(top = 26.dp, bottom = 6.dp),
                            onPlayAll = moodSongs.firstOrNull()?.let { first -> { onPlay(first) } },
                        )
                    }
                    when {
                        isLoading && moodSongs.isEmpty() -> item(key = "n_mood_loading") {
                            SongRailSkeleton(cardSize = 142.dp)
                        }
                        moodSongs.isEmpty() -> item(key = "n_mood_empty") {
                            Text(
                                "No se encontraron recomendaciones para esta sección.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = SurcoEdge, vertical = 12.dp),
                            )
                        }
                        else -> itemsIndexed(moodSongs, key = { _, song -> "n_mood_${song.id}" }) { index, song ->
                            SurcoTrackRow(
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
                        item(key = "n_loading") {
                            Column(modifier = Modifier.padding(top = 24.dp)) {
                                ShimmerBlock(
                                    modifier = Modifier
                                        .padding(horizontal = SurcoEdge)
                                        .fillMaxWidth()
                                        .height(260.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                Spacer(Modifier.height(20.dp))
                                SongRailSkeleton(cardSize = 142.dp)
                            }
                        }
                    }

                    if (heroSongs.isNotEmpty()) {
                        item(key = "n_hero") {
                            Column(modifier = Modifier.padding(top = 22.dp)) {
                                SurcoHero(
                                    songs = heroSongs,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    title = quickPicksShelf?.title ?: "Selecciones rápidas",
                                    onSongClick = onPlay,
                                )
                            }
                        }
                    }

                    if (quickAccess.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "n_quick_head") {
                            SurcoHeading(
                                number = no,
                                title = "Acceso rápido",
                                accent = accent,
                                modifier = Modifier.padding(top = 40.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(quickAccess, key = { _, song -> "n_quick_${song.id}" }) { index, song ->
                            SurcoTrackRow(
                                number = index + 1,
                                song = song,
                                isActive = currentSong?.id == song.id,
                                isPlaying = isPlaying,
                                accent = accent,
                                onClick = { onPlay(song) },
                            )
                        }
                        item(key = "n_quick_surprise") {
                            SurcoSurpriseRow(accent = accent, onClick = onSurprise)
                        }
                    } else if (!initialLoading) {
                        item(key = "n_empty") {
                            SurcoEmpty(accent = accent, onSurprise = onSurprise)
                        }
                    }

                    item(key = "n_ai_dj") {
                        AiDjBanner(
                            modifier = Modifier.padding(top = 30.dp, bottom = 6.dp),
                            accentColor = accent,
                            isEnabled = aiDjEnabled,
                            isWorking = isStartingAiDj,
                            onClick = {
                                if (aiDjEnabled) viewModel.startAiDjMode() else onSettingsClick()
                            },
                        )
                    }

                    if (friendsListening.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "n_friends") {
                            Column(modifier = Modifier.padding(top = 34.dp)) {
                                SurcoHeading(
                                    number = no,
                                    title = "Escuchando ahora",
                                    label = "Tus amistades",
                                    accent = accent,
                                )
                                Spacer(Modifier.height(16.dp))
                                SurcoFriendsRail(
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
                        item(key = "n_daily") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(
                                    number = no,
                                    title = "Tu descubrimiento diario",
                                    accent = accent,
                                    onPlayAll = { onPlay(dailyDiscover.first()) },
                                )
                                Spacer(Modifier.height(18.dp))
                                SurcoSleeveRail(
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
                        item(key = "n_daily_loading") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(number = no, title = "Recomendado para ti", accent = accent)
                                Spacer(Modifier.height(18.dp))
                                SongRailSkeleton(cardSize = 142.dp)
                            }
                        }
                    }

                    if (keepListening.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "n_keep") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(number = no, title = "Sigue escuchando", accent = accent)
                                Spacer(Modifier.height(18.dp))
                                SurcoLooseDiscRail(
                                    songs = keepListening,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    onSongClick = onPlay,
                                )
                            }
                        }
                    }

                    if (localPlaylists.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "n_playlists") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(number = no, title = "Tus playlists", accent = accent)
                                Spacer(Modifier.height(20.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = SurcoEdge),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    items(localPlaylists.take(12), key = { "n_pl_${it.id}" }) { playlist ->
                                        SurcoPlaylistStack(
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
                        item(key = "n_forgotten_head") {
                            SurcoHeading(
                                number = no,
                                title = "Favoritos olvidados",
                                accent = accent,
                                modifier = Modifier.padding(top = 40.dp, bottom = 8.dp),
                                onPlayAll = { onPlay(forgottenFavorites.first()) },
                            )
                        }
                        itemsIndexed(forgottenFavorites.take(6), key = { _, song -> "n_forgotten_${song.id}" }) { index, song ->
                            var menuOpen by remember { mutableStateOf(false) }
                            SurcoTrackRow(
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
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        item(key = "n_similar") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(
                                    number = no,
                                    title = "Más como esto",
                                    label = "Basado en lo que más escuchas",
                                    accent = accent,
                                )
                                Spacer(Modifier.height(18.dp))
                                SurcoSleeveRail(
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
                        itemsIndexed(sections, key = { _, section -> "n_guest_${section.title}" }) { index, section ->
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(number = base + index + 1, title = section.title, accent = accent)
                                Spacer(Modifier.height(18.dp))
                                if (index % 2 == 0) {
                                    SurcoSleeveRail(
                                        songs = section.songs,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        accent = accent,
                                        onSongClick = onPlay,
                                        onRadio = onRadio,
                                        onQueue = viewModel::addToQueue,
                                    )
                                } else {
                                    SurcoLooseDiscRail(
                                        songs = section.songs,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        accent = accent,
                                        onSongClick = onPlay,
                                    )
                                }
                            }
                        }
                    }

                    if (artists.isNotEmpty()) {
                        val no = ++sectionNo
                        item(key = "n_artists") {
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoHeading(number = no, title = "Artistas que escuchaste", accent = accent)
                                Spacer(Modifier.height(20.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = SurcoEdge),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(artists, key = { _, artist -> "n_artist_${artist.name}" }) { index, artist ->
                                        SurcoArtist(
                                            name = artist.name,
                                            photo = artist.thumbnailUrl,
                                            index = index,
                                            accent = accent,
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
                        itemsIndexed(spotifySections, key = { _, section -> "n_spotify_${section.title}" }) { index, section ->
                            Column(modifier = Modifier.padding(top = 40.dp)) {
                                SurcoSpotifySection(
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
                item(key = "n_genres") {
                    Column(modifier = Modifier.padding(top = 48.dp)) {
                        SurcoHeading(number = genresNo, title = "Géneros y estados de ánimo", accent = accent)
                        Spacer(Modifier.height(20.dp))
                        FlowRow(
                            modifier = Modifier.padding(horizontal = SurcoEdge),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SurcoGenres.forEachIndexed { index, genre ->
                                val picked = selectedMood == genre
                                Text(
                                    text = genre,
                                    fontSize = SurcoGenreSizes[index % SurcoGenreSizes.size].sp,
                                    fontWeight = if (index % 3 == 0) FontWeight.SemiBold else FontWeight.Light,
                                    letterSpacing = (-0.5).sp,
                                    color = if (picked) accent else ink.copy(alpha = if (index % 2 == 0) 0.92f else 0.58f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.selectMood(genre)
                                            scope.launch { lazyListState.animateScrollToItem(0) }
                                        }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "n_colophon") {
                    SurcoRunout(
                        accent = accent,
                        spinning = isPlaying,
                        modifier = Modifier.padding(top = 40.dp),
                        onClick = { scope.launch { lazyListState.animateScrollToItem(0) } },
                    )
                }

                item(key = "n_bottom") {
                    Spacer(Modifier.height(48.dp + LocalBottomBarInset.current))
                }
            }
        }
    }
}

private fun surcoIsContinueListening(title: String?): Boolean {
    val t = title.orEmpty().lowercase()
    return t.contains("sigue escuchando") || t.contains("jump back") || t.contains("recent") || t.contains("reciente")
}

private fun surcoIsQuickPicksTitle(title: String): Boolean {
    val normalized = title.lowercase()
        .replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u")
    return (normalized.contains("seleccion") && normalized.contains("rapid")) ||
        normalized.contains("quick pick")
}

private fun surcoGreeting(hour: Int): String = when (hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

private fun surcoTwoDigits(n: Int): String = "%02d".format(n)

@Composable
private fun rememberSpin(active: Boolean, periodMs: Int = 9_000): FloatState {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val deltaMs = (now - last) / 1_000_000f
            angle.floatValue = (angle.floatValue + deltaMs * 360f / periodMs) % 360f
            last = now
        }
    }
    return angle
}

@Composable
private fun SurcoHeader(
    userName: String?,
    accent: Color,
    spinning: Boolean,
    onSettingsClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onRoomModeClick: () -> Unit,
) {
    val hour = remember { LocalTime.now().hour }
    val dateLine = remember {
        LocalDate.now()
            .format(DateTimeFormatter.ofPattern("EEEE · d MMM", Locale.forLanguageTag("es")))
            .uppercase()
    }
    val spin = rememberSpin(spinning, 3_500)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = SurcoEdge, end = 16.dp, top = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VinylRecord(
                diameter = 22.dp,
                rotation = { spin.floatValue },
                labelColor = accent,
                labelAccent = accent.copy(alpha = 0.55f),
                showSheen = false,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "FRIKIMUSIC",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp,
                color = muted,
            )
            Spacer(Modifier.weight(1f))
            SurcoGhostButton(onClick = onStatisticsClick) { StatisticsIcon(color = muted) }
            Spacer(Modifier.width(8.dp))
            SurcoGhostButton(onClick = onRoomModeClick) {
                Icon(Icons.Default.Groups, contentDescription = "Modo sala", tint = muted, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(8.dp))
            SurcoGhostButton(onClick = onSettingsClick) {
                Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = muted, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.height(30.dp))
        Text(
            text = dateLine,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.5.sp,
            color = accent,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildAnnotatedString {
                append(surcoGreeting(hour))
                if (!userName.isNullOrBlank()) {
                    append(",\n")
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(userName) }
                }
            },
            fontSize = 40.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.2).sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SurcoGhostButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun SurcoTuner(
    moods: List<String>,
    selected: String?,
    accent: Color,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .padding(horizontal = SurcoEdge),
        ) {
            val step = 7.dp.toPx()
            val minor = 5.dp.toPx()
            val major = 10.dp.toPx()
            val stroke = 1.dp.toPx()
            var x = 0f
            var i = 0
            while (x <= size.width) {
                val isMajor = i % 5 == 0
                drawLine(
                    color = ink.copy(alpha = if (isMajor) 0.30f else 0.13f),
                    start = Offset(x, size.height),
                    end = Offset(x, size.height - if (isMajor) major else minor),
                    strokeWidth = stroke,
                )
                x += step
                i++
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = SurcoEdge),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(moods, key = { it }) { mood ->
                val on = mood == selected
                val color by animateColorAsState(
                    targetValue = if (on) accent else ink.copy(alpha = 0.55f),
                    animationSpec = tween(220),
                    label = "surcoTunerColor",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(mood)
                        }
                        .padding(vertical = 10.dp),
                ) {
                    Text(
                        text = mood,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = color,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (on) accent else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun SurcoHeading(
    number: Int,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    onPlayAll: (() -> Unit)? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SurcoEdge),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (label != null) "${surcoTwoDigits(number)}  ·  ${label.uppercase()}" else surcoTwoDigits(number),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = title,
                    fontSize = 27.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.6).sp,
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onPlayAll != null) {
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, accent.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onPlayAll),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Reproducir todo: $title",
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(1.dp)
                    .background(accent),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(ink.copy(alpha = 0.10f)),
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .padding(start = 54.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(ink.copy(alpha = 0.045f)),
        )
    }
}

@Composable
private fun SurcoHero(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    title: String,
    onSongClick: (Song) -> Unit,
) {
    val pager = rememberPagerState(pageCount = { songs.size })
    LaunchedEffect(pager, songs.size) {
        while (true) {
            delay(6_000)
            if (songs.size > 1 && !pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % songs.size)
            }
        }
    }
    val ink = MaterialTheme.colorScheme.onBackground
    val pageWidth = (LocalConfiguration.current.screenWidthDp.dp - SurcoEdge * 2).coerceAtMost(520.dp)
    val cover = pageWidth * 0.68f

    Column {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = SurcoEdge),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(cover + 132.dp),
        ) { page ->
            val song = songs[page]
            val active = currentSong?.id == song.id
            val spin = rememberSpin(active && isPlaying, 7_000)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                        val k = 1f - kotlin.math.abs(offset)
                        scaleX = lerp(0.92f, 1f, k)
                        scaleY = lerp(0.92f, 1f, k)
                        alpha = lerp(0.45f, 1f, k)
                    },
            ) {
                VinylRecord(
                    diameter = cover * 0.96f,
                    rotation = { spin.floatValue },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = cover * 0.40f, y = cover * 0.02f),
                    labelColor = accent,
                    labelAccent = accent.copy(alpha = 0.55f),
                )
                AsyncImage(
                    model = song.thumbnailUrl.artworkAtSize(768),
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(cover)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onSongClick(song) },
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(120.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${title.uppercase()}  ·  ${surcoTwoDigits(page + 1)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 2.sp,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = song.title,
                            fontSize = 24.sp,
                            lineHeight = 27.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.5).sp,
                            color = ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = song.artist,
                            fontSize = 14.sp,
                            color = ink.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .clickable { onSongClick(song) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (active && isPlaying) {
                            PlayingEqualizer(color = onAccentColor(accent), modifier = Modifier.width(16.dp))
                        } else {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Reproducir ${song.title}",
                                tint = onAccentColor(accent),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }
        if (songs.size > 1) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SurcoEdge),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(songs.size) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(if (index == pager.currentPage) accent else ink.copy(alpha = 0.14f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SurcoTrackRow(
    number: Int,
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = SurcoEdge, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = surcoTwoDigits(number),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = if (isActive) accent else ink.copy(alpha = 0.34f),
                modifier = Modifier.width(30.dp),
            )
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(192),
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isActive) accent else ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    fontSize = 12.5.sp,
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SurcoEdge + 44.dp, end = SurcoEdge)
                .height(1.dp)
                .background(ink.copy(alpha = 0.07f)),
        )
    }
}

@Composable
private fun SurcoSurpriseRow(accent: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SurcoEdge, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 44.dp)
                .size(34.dp)
                .clip(CircleShape)
                .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Sorpréndeme",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = accent,
        )
    }
}

@Composable
private fun SurcoEmpty(accent: Color, onSurprise: () -> Unit) {
    val spin = rememberSpin(true, 12_000)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SurcoEdge, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VinylRecord(
            diameter = 120.dp,
            rotation = { spin.floatValue },
            labelColor = accent,
            labelAccent = accent.copy(alpha = 0.55f),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Aún no hay nada por aquí",
            fontSize = 22.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Reproduce algo y tu Home empezará a llenarse.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onSurprise) {
            Text("Sorpréndeme", color = accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SurcoSleeveRail(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
    onRadio: (Song) -> Unit,
    onQueue: (Song) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = SurcoEdge),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(songs, key = { "n_sleeve_${it.id}" }) { song ->
            val active = currentSong?.id == song.id
            SurcoSleeve(
                coverUrl = song.thumbnailUrl,
                title = song.title,
                subtitle = song.artist,
                size = 146.dp,
                active = active,
                spinning = active && isPlaying,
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
private fun SurcoSleeve(
    coverUrl: String?,
    title: String,
    subtitle: String,
    size: Dp,
    active: Boolean,
    spinning: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onRadio: (() -> Unit)? = null,
    onQueue: (() -> Unit)? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    var menuOpen by remember { mutableStateOf(false) }
    val spin = rememberSpin(spinning, 8_000)
    val slide by animateDpAsState(
        targetValue = if (active) size * 0.54f else size * 0.40f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 170f),
        label = "surcoSleeveSlide",
    )
    val width = size * 1.48f
    Column(
        modifier = Modifier
            .width(width)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onRadio != null) ({ menuOpen = true }) else null,
            ),
    ) {
        Box(modifier = Modifier.width(width).height(size)) {
            VinylRecord(
                diameter = size * 0.94f,
                rotation = { spin.floatValue },
                modifier = Modifier.offset(x = slide, y = size * 0.03f),
                labelColor = accent,
                labelAccent = accent.copy(alpha = 0.55f),
                showSheen = active,
            )
            AsyncImage(
                model = coverUrl?.artworkAtSize(512),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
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
        Spacer(Modifier.height(9.dp))
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) accent else ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(size),
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = ink.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(size),
        )
    }
}

@Composable
private fun SurcoLooseDiscRail(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = SurcoEdge),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(songs, key = { "n_loose_${it.id}" }) { song ->
            val active = currentSong?.id == song.id
            SurcoLooseDisc(
                coverUrl = song.thumbnailUrl,
                title = song.title,
                subtitle = song.artist,
                size = 118.dp,
                active = active,
                spinning = active && isPlaying,
                accent = accent,
                onClick = { onSongClick(song) },
            )
        }
    }
}

@Composable
private fun SurcoLooseDisc(
    coverUrl: String?,
    title: String,
    subtitle: String,
    size: Dp,
    active: Boolean,
    spinning: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val spin = rememberSpin(spinning, 8_000)
    Column(
        modifier = Modifier
            .width(size)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = coverUrl?.artworkAtSize(384),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = spin.floatValue }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, if (active) accent else ink.copy(alpha = 0.14f), CircleShape),
            )
            Box(
                modifier = Modifier
                    .size(size * 0.13f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, ink.copy(alpha = 0.28f), CircleShape),
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) accent else ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = subtitle,
            fontSize = 11.5.sp,
            color = ink.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SurcoPlaylistStack(
    playlist: LocalPlaylist,
    accent: Color,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val size = 132.dp
    val covers = playlist.songs.map { it.thumbnailUrl }
    Column(
        modifier = Modifier
            .width(size + 26.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.size(size + 26.dp, size + 14.dp)) {
            SurcoStackLayer(url = covers.getOrNull(2), size = size, rotation = 7f, dx = 26.dp, dy = 0.dp)
            SurcoStackLayer(url = covers.getOrNull(1), size = size, rotation = 3.5f, dx = 13.dp, dy = 6.dp)
            SurcoStackLayer(
                url = playlist.coverUri ?: covers.getOrNull(0),
                size = size,
                rotation = 0f,
                dx = 0.dp,
                dy = 12.dp,
                placeholder = true,
            )
            if (playlist.songs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .offset(x = size - 42.dp, y = size - 30.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Reproducir ${playlist.name}",
                        tint = onAccentColor(accent),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = playlist.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (playlist.songs.size == 1) "1 canción" else "${playlist.songs.size} canciones",
            fontSize = 12.sp,
            color = ink.copy(alpha = 0.58f),
            maxLines = 1,
        )
    }
}

@Composable
private fun SurcoStackLayer(
    url: String?,
    size: Dp,
    rotation: Float,
    dx: Dp,
    dy: Dp,
    placeholder: Boolean = false,
) {
    Box(
        modifier = Modifier
            .offset(x = dx, y = dy)
            .size(size)
            .graphicsLayer { rotationZ = rotation }
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (placeholder) {
            Icon(
                Icons.Default.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

@Composable
private fun SurcoArtist(
    name: String,
    photo: String?,
    index: Int,
    accent: Color,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 1.5.dp.toPx()
                drawCircle(
                    color = ink.copy(alpha = 0.10f),
                    radius = size.minDimension / 2f - inset,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawArc(
                    color = accent.copy(alpha = 0.9f),
                    startAngle = -90f + index * 47f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            AsyncImage(
                model = photo?.artworkAtSize(384),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SurcoFriendsRail(
    friends: List<SocialPerson>,
    currentSong: Song?,
    isPlaying: Boolean,
    accent: Color,
    onSongClick: (Song) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    LazyRow(
        contentPadding = PaddingValues(horizontal = SurcoEdge),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(friends, key = { "n_friend_${it.userId}" }) { friend ->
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
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .width(276.dp)
                    .clip(shape)
                    .border(1.dp, ink.copy(alpha = 0.12f), shape)
                    .clickable { onSongClick(song) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.14f)),
                ) {
                    if (song.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = song.thumbnailUrl.artworkAtSize(240),
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = friend.displayName.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.5.sp,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        fontSize = 12.sp,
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
private fun SurcoSpotifySection(
    section: SpotifyHomeFeedSection,
    number: Int,
    accent: Color,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
) {
    if (section.items.isEmpty()) return
    SurcoHeading(number = number, title = section.title ?: "Spotify", label = "Spotify", accent = accent)
    Spacer(Modifier.height(18.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = SurcoEdge),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(section.items, key = { it.hashCode() }) { item ->
            when (item) {
                is SpotifyHomeFeedItem.Artist -> SurcoArtist(
                    name = item.name,
                    photo = item.imageUrl,
                    index = item.name.length,
                    accent = accent,
                    onClick = { onArtistClick(item.name) },
                )
                is SpotifyHomeFeedItem.Album -> SurcoSleeve(
                    coverUrl = item.imageUrl,
                    title = item.name,
                    subtitle = item.artists.joinToString { it.name },
                    size = 132.dp,
                    active = false,
                    spinning = false,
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
                is SpotifyHomeFeedItem.Playlist -> SurcoSleeve(
                    coverUrl = item.imageUrl,
                    title = item.name,
                    subtitle = "Playlist",
                    size = 132.dp,
                    active = false,
                    spinning = false,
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
