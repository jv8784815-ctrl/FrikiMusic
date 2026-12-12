package com.frikimusic.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.ExperimentalAnimationApi
import com.frikimusic.ui.components.DotSwapArtwork
import kotlin.math.abs
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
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
import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.viewmodel.HomeArtist
import com.frikimusic.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HomeFeedMaxWidth = 1_200.dp
private val HomeInset = 20.dp
private val HomeShelfGap = 28.dp
private val HomeCoverRadius = 10.dp
private val HomeRailCover = 140.dp

private val HomeMoods = listOf(
    "Para sentirte bien", "Romance", "Relajarse", "Fiesta",
    "Energía", "Trayecto", "Concentrarse", "Dormir",
)

private val HomeGenres = listOf(
    "Pop", "Rock", "Hip hop", "Reggaetón", "Electrónica", "Latina",
    "Indie", "Jazz", "Clásica", "R&B", "Salsa", "Baladas",
    "Dormir", "Concentrarse", "Trayecto",
)

@Immutable
private class HomeTheme(
    val backdrop: Color,
    val ink: Color,
    val soft: Color,
    val faint: Color,
    val line: Color,
    val fill: Color,
    val solid: Color,
    val inverse: Color,
    val display: TextStyle,
    val hero: TextStyle,
    val title: TextStyle,
    val label: TextStyle,
    val cardTitle: TextStyle,
    val cardSub: TextStyle,
    val chip: TextStyle,
)

private val LocalHomeTheme = staticCompositionLocalOf<HomeTheme> { error("HomeTheme no disponible") }

@Composable
private fun rememberHomeTheme(): HomeTheme {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val dark = scheme.background.luminance() < 0.5f
    val pageBackdrop = com.frikimusic.ui.theme.artworkAwareBackdrop()
    return remember(scheme.background, scheme.onBackground, type, pageBackdrop) {
        val base = if (dark) Color.White else scheme.onBackground
        HomeTheme(
<<<<<<< HEAD
            backdrop = pageBackdrop,
=======
            backdrop = scheme.background,
>>>>>>> 166ffdc (.)
            ink = base.copy(alpha = 0.94f),
            soft = base.copy(alpha = 0.58f),
            faint = base.copy(alpha = 0.42f),
            line = base.copy(alpha = 0.14f),
            fill = base.copy(alpha = 0.07f),
            solid = base,
            inverse = if (dark) Color.Black else scheme.background,
            display = type.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.03).em),
            hero = type.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.03).em),
            title = type.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.02).em),
            label = type.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.12.em),
            cardTitle = type.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = (-0.01).em),
            cardSub = type.bodySmall.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
            chip = type.labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSongClick: (Song) -> Unit,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
    onPlaylistClick: (Playlist) -> Unit = {},
    onLocalPlaylistClick: (LocalPlaylist) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onStatisticsClick: () -> Unit = {},
    onRoomModeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {

    val appLook = LocalAppearanceSettings.current.appLook
    if (appLook == AppLook.TEST) {
        TestHomeScreen(
            onSongClick = onSongClick,
            onArtistClick = onArtistClick,
            onAlbumClick = onAlbumClick,
            onPlaylistClick = onPlaylistClick,
            onLocalPlaylistClick = onLocalPlaylistClick,
            onSettingsClick = onSettingsClick,
            onStatisticsClick = onStatisticsClick,
            onRoomModeClick = onRoomModeClick,
            modifier = modifier,
            viewModel = viewModel,
        )
        return
    }
    if (appLook == AppLook.NUEVA) {
        NewHomeScreen(
            onSongClick = onSongClick,
            onArtistClick = onArtistClick,
            onAlbumClick = onAlbumClick,
            onPlaylistClick = onPlaylistClick,
            onLocalPlaylistClick = onLocalPlaylistClick,
            onSettingsClick = onSettingsClick,
            onStatisticsClick = onStatisticsClick,
            onRoomModeClick = onRoomModeClick,
            modifier = modifier,
            viewModel = viewModel,
        )
        return
    }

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

    val lazyListState = rememberLazyListState()

    val quickPicksShelf = guestHomeSections.firstOrNull { isQuickPicksShelfTitle(it.title) }
    val shelfSongs = quickPicksShelf?.songs.orEmpty()
    val heroFromQuickPicks = shelfSongs.isEmpty()
    val heroSongs = (if (heroFromQuickPicks) quickPicks else shelfSongs).take(10)

    val dailyDiscover = if (heroFromQuickPicks) quickPicks.drop(10).take(12) else quickPicks.take(12)

    val quickAccess = (recentSongs.ifEmpty { quickPicks }).take(5)

    val keepListening = recentSongs.drop(5).take(14)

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

    val homeTheme = rememberHomeTheme()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    CompositionLocalProvider(LocalHomeTheme provides homeTheme) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(homeTheme.backdrop),
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .widthIn(max = HomeFeedMaxWidth)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                ) {
                    item(key = "home_header") {
                        HomeHeader(
                            userName = userName,
                            onSettingsClick = onSettingsClick,
                            onStatisticsClick = onStatisticsClick,
                            onRoomModeClick = onRoomModeClick,
                        )
                    }

                    item(key = "home_category_chips") {
                        MoodChips(
                            selected = selectedMood,
                            onSelect = onMoodToggle,
                            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
                        )
                    }

                    if (!showFeed) {
                        val mood = selectedMood.orEmpty()
                        item(key = "home_mood_title") {
                            ShelfHeader(
                                title = if (mood in HomeGenres) "Lo mejor de $mood" else "Para $mood",
                                onPlayAll = moodSongs.firstOrNull()?.let { first -> { onPlay(first) } },
                            )
                        }
                        when {
                            isLoading && moodSongs.isEmpty() -> item(key = "home_mood_loading") {
                                SongRailSkeleton(cardSize = HomeRailCover)
                            }
                            moodSongs.isEmpty() -> item(key = "home_mood_empty") {
                                Text(
                                    "No se encontraron recomendaciones para esta sección.",
                                    style = homeTheme.cardSub,
                                    color = homeTheme.soft,
                                    modifier = Modifier.padding(horizontal = HomeInset, vertical = 8.dp),
                                )
                            }
                            else -> itemsIndexed(moodSongs, key = { _, song -> "home_mood_${song.id}" }) { _, song ->
                                HomeTrackRow(
                                    song = song,
                                    isActive = currentSong?.id == song.id,
                                    isPlaying = isPlaying,
                                    onClick = { onPlay(song) },
                                    modifier = Modifier.padding(horizontal = HomeInset - 6.dp),
                                )
                            }
                        }
                    }

                    if (showFeed) {
                        if (initialLoading) {
                            item(key = "home_loading") {
                                Column {
                                    ShimmerBlock(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(homeHeroHeight(screenWidthDp)),
                                        shape = RoundedCornerShape(0.dp),
                                    )
                                    Spacer(Modifier.height(HomeShelfGap))
                                    SongRailSkeleton(cardSize = HomeRailCover)
                                }
                            }
                        }

                        if (heroSongs.isNotEmpty()) {
                            item(key = "home_hero") {
                                HomeHero(
                                    songs = heroSongs,
                                    label = quickPicksShelf?.title ?: "Selecciones rápidas",
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    heroHeight = homeHeroHeight(screenWidthDp),
                                    onSongClick = onPlay,
                                )
                            }
                        }

                        if (quickAccess.isNotEmpty()) {
                            item(key = "home_quick_access") {
                                Shelf {
                                    ShelfHeader("Acceso rápido")
                                    QuickAccessGrid(
                                        songs = quickAccess,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                        onSurprise = onSurprise,
                                    )
                                }
                            }
                        } else if (!initialLoading) {
                            item(key = "home_empty") {
                                Shelf { EmptyHomeCard(onSurprise = onSurprise) }
                            }
                        }

                        item(key = "home_ai_dj") {
                            Shelf {
                                HomeAiDjRow(
                                    isEnabled = aiDjEnabled,
                                    isWorking = isStartingAiDj,
                                    onClick = {
                                        if (aiDjEnabled) viewModel.startAiDjMode() else onSettingsClick()
                                    },
                                )
                            }
                        }

                        if (friendsListening.isNotEmpty()) {
                            item(key = "home_friends_listening") {
                                Shelf {
                                    ShelfHeader(title = "Escuchando ahora", label = "Tus amistades")
                                    FriendsListeningRail(
                                        friends = friendsListening,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                    )
                                }
                            }
                        }

                        if (dailyDiscover.isNotEmpty()) {
                            item(key = "home_daily_discover") {
                                Shelf {
                                    ShelfHeader(
                                        title = "Tu descubrimiento diario",
                                        onPlayAll = { onPlay(dailyDiscover.first()) },
                                    )
                                    DailyDiscoverRow(
                                        songs = dailyDiscover,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                    )
                                }
                            }
                        } else if (isLoadingQuickPicks && quickPicks.isEmpty() && !initialLoading) {
                            item(key = "home_quick_picks_loading") {
                                Shelf {
                                    ShelfHeader("Recomendado para ti")
                                    SongRailSkeleton(cardSize = HomeRailCover)
                                }
                            }
                        }

                        if (keepListening.isNotEmpty()) {
                            item(key = "home_keep_listening") {
                                Shelf {
                                    ShelfHeader("Sigue escuchando")
                                    TrackColumns(
                                        songs = keepListening,
                                        maxRows = 3,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                    )
                                }
                            }
                        }

                        if (localPlaylists.isNotEmpty()) {
                            item(key = "home_local_playlists") {
                                Shelf {
                                    ShelfHeader("Tus playlists")
                                    LocalPlaylistRail(
                                        playlists = localPlaylists,
                                        onPlaylistClick = onLocalPlaylistClick,
                                        onPlayClick = { playlist ->
                                            playlist.songs.firstOrNull()?.let { first ->
                                                viewModel.playLocalPlaylist(playlist)
                                                onSongClick(first)
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        if (forgottenFavorites.isNotEmpty()) {
                            item(key = "home_forgotten_favorites") {
                                Shelf {
                                    ShelfHeader(
                                        title = "Favoritos olvidados",
                                        onPlayAll = { onPlay(forgottenFavorites.first()) },
                                    )
                                    TrackColumns(
                                        songs = forgottenFavorites,
                                        maxRows = 4,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                        onStartRadio = onRadio,
                                        onAddToQueue = viewModel::addToQueue,
                                    )
                                }
                            }
                        }

                        if (similarRecommendations.isNotEmpty()) {
                            item(key = "home_similar") {
                                Shelf {
                                    ShelfHeader("Más como esto", label = "Basado en lo que más escuchas")
                                    SongRail(
                                        songs = similarRecommendations,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                        onStartRadio = onRadio,
                                    )
                                }
                            }
                        }

                        if (guestHomeSections.isNotEmpty()) {
                            itemsIndexed(
                                items = guestHomeSections.filterNot { it === quickPicksShelf }.take(4),
                                key = { index, it -> "home_guest_${index}_${it.title}" },
                            ) { _, section ->
                                Shelf {
                                    ShelfHeader(section.title)
                                    SongRail(
                                        songs = section.songs,
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        onSongClick = onPlay,
                                        onStartRadio = onRadio,
                                    )
                                }
                            }
                        }

                        if (artists.isNotEmpty()) {
                            item(key = "home_artists") {
                                Shelf {
                                    ShelfHeader("Artistas que escuchaste")
                                    HorizontalArtistList(artists = artists, onArtistClick = onArtistClick)
                                }
                            }
                        }

                        if (spotifyAuthenticated && appearance.showSpotifyContent && spotifyHome != null) {
                            // Spotify puede devolver dos secciones con el mismo título; la clave lleva el índice.
                            itemsIndexed(
                                items = spotifyHome!!.sections
                                    .filter { appearance.isSpotifySectionVisible(it.title) }
                                    .filterNot { isContinueListening(it.title) },
                                key = { index, it -> "home_spotify_${index}_${it.title}" },
                            ) { _, section ->
                                Shelf {
                                    SpotifyHomeSection(
                                        section = section,
                                        onArtistClick = onArtistClick,
                                        onAlbumClick = onAlbumClick,
                                        onPlaylistClick = onPlaylistClick,
                                        onPlayItem = viewModel::playSpotifyItem,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "home_genres") {
                        Shelf {
                            ShelfHeader("Géneros y estados de ánimo")
                            GenreGrid(
                                genres = HomeGenres,
                                selected = selectedMood,
                                onSelect = { genre ->
                                    viewModel.selectMood(genre)
                                    scope.launch { lazyListState.animateScrollToItem(0) }
                                },
                            )
                        }
                    }

                    item(key = "home_bottom_spacer") {
                        Spacer(Modifier.height(32.dp + LocalBottomBarInset.current))
                    }
                }
            }
        }
    }
}

private fun homeHeroHeight(screenWidthDp: Int): Dp = minOf((screenWidthDp * 1.32f).dp, 600.dp)

private fun isContinueListening(title: String?): Boolean {
    val t = title.orEmpty().lowercase()
    return t.contains("sigue escuchando") || t.contains("jump back") || t.contains("recent") || t.contains("reciente")
}

private fun isQuickPicksShelfTitle(title: String): Boolean {
    val normalized = title.lowercase()
        .replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u")
    return (normalized.contains("seleccion") && normalized.contains("rapid")) ||
        normalized.contains("quick pick")
}

private fun greetingForHour(hour: Int): String = when (hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}


@Composable
private fun Shelf(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = HomeShelfGap),
        content = content,
    )
}

@Composable
private fun ShelfHeader(
    title: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    onPlayAll: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val t = LocalHomeTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = HomeInset, vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            label?.let {
                Text(
                    text = it.uppercase(),
                    style = t.label,
                    color = t.faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = t.title,
                color = t.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onPlayAll != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, t.line, CircleShape)
                    .clickable(onClick = onPlayAll),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Reproducir todo: $title",
                    tint = t.ink,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Ver todo",
                tint = t.faint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun HomeHeader(
    userName: String?,
    onSettingsClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onRoomModeClick: () -> Unit,
) {
    val t = LocalHomeTheme.current
    val hour = remember { java.time.LocalTime.now().hour }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = HomeInset, end = 8.dp, top = 8.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "FRIKIMUSIC",
                style = t.label.copy(fontSize = 12.sp, letterSpacing = 0.18.em),
                color = t.soft,
            )
            Spacer(Modifier.weight(1f))
            HeaderIconButton(onClick = onStatisticsClick) { StatisticsIcon(color = t.soft) }
            HeaderIconButton(onClick = onRoomModeClick) {
                Icon(Icons.Default.Groups, contentDescription = "Modo sala", tint = t.soft, modifier = Modifier.size(22.dp))
            }
            HeaderIconButton(onClick = onSettingsClick) {
                Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = t.soft, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = greetingForHour(hour).uppercase(),
            style = t.label,
            color = t.faint,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (!userName.isNullOrBlank()) userName else "Tu música",
            style = t.display,
            color = t.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeaderIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MoodChips(
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHomeTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeMoods.forEach { mood ->
            val isSelected = selected == mood
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (isSelected) Modifier.background(t.solid) else Modifier.border(1.dp, t.line, CircleShape),
                    )
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(mood) })
                    .padding(horizontal = 15.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mood,
                    style = t.chip,
                    color = if (isSelected) t.inverse else t.ink.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeHero(
    songs: List<Song>,
    label: String,
    currentSong: Song?,
    isPlaying: Boolean,
    heroHeight: Dp,
    onSongClick: (Song) -> Unit,
) {
    val t = LocalHomeTheme.current
    var index by remember { mutableIntStateOf(0) }
    val count = songs.size
    LaunchedEffect(count) {
        if (index >= count) index = 0
    }
    LaunchedEffect(count, index) {
        if (count > 1) {
            delay(7_000)
            index = (index + 1) % count
        }
    }
    val song = songs[index.coerceIn(0, count - 1)]
    val active = currentSong?.id == song.id
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .pointerInput(count) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (count > 1 && abs(total) > 80f) {
                            index = if (total < 0f) (index + 1) % count else (index + count - 1) % count
                        }
                    },
                    onDragCancel = { total = 0f },
                    onHorizontalDrag = { _, delta -> total += delta },
                )
            }
            .clickable { onSongClick(song) },
    ) {
        DotSwapArtwork(
            url = song.thumbnailUrl,
            contentDescription = song.title,
            modifier = Modifier.fillMaxSize().background(t.fill),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to t.backdrop.copy(alpha = 0.30f),
                        0.22f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.80f to t.backdrop.copy(alpha = 0.88f),
                        1f to t.backdrop,
                    ),
                ),
        )
        AnimatedContent(
            targetState = song,
            transitionSpec = {
                fadeIn(tween(550, delayMillis = 350)) togetherWith fadeOut(tween(300))
            },
            contentKey = { it.id },
            modifier = Modifier.align(Alignment.BottomStart),
            label = "heroText",
        ) { shown ->
            val shownActive = currentSong?.id == shown.id
            Column(
                modifier = Modifier.padding(start = HomeInset, end = HomeInset, bottom = 44.dp),
            ) {
                Text(
                    text = label.uppercase(),
                    style = t.label,
                    color = t.ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = shown.title,
                    style = t.hero,
                    color = t.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = shown.artist,
                    style = t.cardTitle.copy(fontWeight = FontWeight.Normal, fontSize = 15.sp),
                    color = t.soft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.solid)
                        .clickable { onSongClick(shown) }
                        .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (shownActive && isPlaying) {
                        PlayingEqualizer(color = t.inverse, modifier = Modifier.width(14.dp))
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = t.inverse, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (shownActive && isPlaying) "Reproduciendo" else "Reproducir",
                        style = t.chip.copy(fontWeight = FontWeight.SemiBold),
                        color = t.inverse,
                    )
                }
            }
        }
        if (count > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = HomeInset, bottom = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(count) { dot ->
                    val selected = dot == index
                    val width by animateDpAsState(if (selected) 18.dp else 6.dp, tween(250), label = "heroBarWidth")
                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (selected) t.ink else t.line),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAccessGrid(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onSurprise: () -> Unit,
) {
    val tiles: List<Song?> = songs.take(5) + listOf<Song?>(null)
    Column(
        modifier = Modifier.padding(horizontal = HomeInset),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowTiles.forEach { song ->
                    Box(modifier = Modifier.weight(1f)) {
                        if (song == null) {
                            SurpriseTile(onClick = onSurprise)
                        } else {
                            QuickAccessTile(
                                song = song,
                                isActive = currentSong?.id == song.id,
                                isPlaying = isPlaying,
                                onClick = { onSongClick(song) },
                            )
                        }
                    }
                }
                repeat(2 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalHomeTheme.current
    val shape = RoundedCornerShape(HomeCoverRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(t.fill)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl.artworkAtSize(192),
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).background(t.fill),
        )
        Text(
            text = song.title,
            style = t.cardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
            color = t.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        )
        if (isActive && isPlaying) {
            PlayingEqualizer(
                color = t.ink,
                modifier = Modifier.padding(end = 12.dp).width(14.dp),
            )
        }
    }
}

@Composable
private fun SurpriseTile(onClick: () -> Unit) {
    val t = LocalHomeTheme.current
    val shape = RoundedCornerShape(HomeCoverRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .border(1.dp, t.line, shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Shuffle, contentDescription = null, tint = t.ink, modifier = Modifier.size(22.dp))
        }
        Text(
            text = "Sorpréndeme",
            style = t.cardTitle.copy(fontSize = 13.sp),
            color = t.ink,
            maxLines = 1,
            modifier = Modifier.padding(end = 12.dp),
        )
    }
}

@Composable
private fun EmptyHomeCard(onSurprise: () -> Unit) {
    val t = LocalHomeTheme.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeInset)
            .clip(shape)
            .border(1.dp, t.line, shape)
            .padding(22.dp),
    ) {
        Text("Empieza a escuchar", style = t.title, color = t.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "Lo que reproduzcas aparecerá aquí. Busca algo o deja que te sorprendamos.",
            style = t.cardSub.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = t.soft,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(t.solid)
                .clickable(onClick = onSurprise)
                .padding(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = null, tint = t.inverse, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sorpréndeme", style = t.chip.copy(fontWeight = FontWeight.SemiBold), color = t.inverse)
        }
    }
}

@Composable
private fun HomeAiDjRow(
    isEnabled: Boolean,
    isWorking: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalHomeTheme.current
    val shape = RoundedCornerShape(14.dp)
    val subtitle = when {
        isWorking -> "Escuchando tus gustos y eligiendo qué sigue…"
        isEnabled -> "Una sesión hecha a tu medida, con voz propia"
        else -> "Conecta tu API key de Gemini y despiértalo"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeInset)
            .clip(shape)
            .border(1.dp, t.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = t.ink.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isWorking) "Armando tu sesión" else if (isEnabled) "DJ con IA" else "DJ con IA · sin activar",
                style = t.cardTitle.copy(fontSize = 15.sp),
                color = t.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = t.cardSub,
                color = t.soft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (isWorking) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = t.ink)
        } else {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = t.faint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FriendsListeningRail(
    friends: List<SocialPerson>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
) {
    val t = LocalHomeTheme.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(friends, key = { index, it -> "friend_${it.userId}_$index" }) { _, friend ->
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
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .width(280.dp)
                    .clip(shape)
                    .background(t.fill)
                    .clickable { onSongClick(song) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(HomeCoverRadius))
                        .background(t.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    if (song.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = song.thumbnailUrl.artworkAtSize(240),
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = t.soft)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(com.frikimusic.ui.components.avatarShapeFor(friend.avatarShape.orEmpty()))
                                .background(t.line),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!friend.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = friend.avatarUrl,
                                    contentDescription = friend.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    friend.displayName.trim().take(1).uppercase().ifBlank { "F" },
                                    style = t.label,
                                    color = t.ink,
                                )
                            }
                        }
                        Text(
                            friend.displayName,
                            style = t.cardSub,
                            color = t.soft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(song.title, style = t.cardTitle, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = t.cardSub, color = t.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (sameSong && isPlaying) {
                    PlayingEqualizer(color = t.ink, modifier = Modifier.width(14.dp))
                } else {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Escuchar lo mismo",
                        tint = t.ink,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyDiscoverRow(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
) {
    val t = LocalHomeTheme.current
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState),
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(songs, key = { index, it -> "daily_${it.id}_$index" }) { _, song ->
            val isActive = currentSong?.id == song.id
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(250.dp)
                    .clip(shape)
                    .clickable { onSongClick(song) },
            ) {
                AsyncImage(
                    model = song.thumbnailUrl.artworkAtSize(640),
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().background(t.fill),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f))),
                )
                Row(
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = Color.White,
                            style = t.cardTitle.copy(fontSize = 15.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.artist,
                            color = Color.White.copy(alpha = 0.7f),
                            style = t.cardSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isActive && isPlaying) {
                            PlayingEqualizer(color = Color.Black, modifier = Modifier.width(14.dp))
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackColumns(
    songs: List<Song>,
    maxRows: Int,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onStartRadio: ((Song) -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
) {
    val rows = minOf(maxRows, songs.size).coerceAtLeast(1)
    val rowHeight = 60.dp
    val gridState = rememberLazyGridState()
    val itemWidth = minOf((LocalConfiguration.current.screenWidthDp * 0.88f).dp, 420.dp)
    LazyHorizontalGrid(
        state = gridState,
        rows = GridCells.Fixed(rows),
        flingBehavior = rememberSnapFlingBehavior(gridState),
        contentPadding = PaddingValues(horizontal = HomeInset - 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier.fillMaxWidth().height(rowHeight * rows),
    ) {
        itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { _, song ->
            var menuOpen by remember { mutableStateOf(false) }
            val hasMenu = onStartRadio != null || onAddToQueue != null
            HomeTrackRow(
                song = song,
                isActive = currentSong?.id == song.id,
                isPlaying = isPlaying,
                onClick = { onSongClick(song) },
                modifier = Modifier.width(itemWidth).height(rowHeight),
                trailing = if (hasMenu) {
                    {
                        val t = LocalHomeTheme.current
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "Más opciones",
                                    tint = t.soft,
                                )
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                onStartRadio?.let { startRadio ->
                                    DropdownMenuItem(
                                        text = { Text("Iniciar radio") },
                                        leadingIcon = { Icon(Icons.Outlined.Radio, contentDescription = null) },
                                        onClick = { menuOpen = false; startRadio(song) },
                                    )
                                }
                                onAddToQueue?.let { addToQueue ->
                                    DropdownMenuItem(
                                        text = { Text("Añadir a la cola") },
                                        leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                                        onClick = { menuOpen = false; addToQueue(song) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun HomeTrackRow(
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val t = LocalHomeTheme.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) t.fill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl.artworkAtSize(192),
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(t.fill),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.title, style = t.cardTitle, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = t.cardSub, color = t.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isActive && isPlaying) {
            PlayingEqualizer(color = t.ink, modifier = Modifier.padding(horizontal = 8.dp).width(14.dp))
        }
        trailing?.invoke()
    }
}

@Composable
private fun GenreGrid(
    genres: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    val t = LocalHomeTheme.current
    val tileHeight = 46.dp
    val gap = 8.dp
    LazyHorizontalGrid(
        rows = GridCells.Fixed(3),
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = Modifier.fillMaxWidth().height(tileHeight * 3 + gap * 2),
    ) {
        items(genres.size, key = { genres[it] }) { index ->
            val genre = genres[index]
            val isSelected = selected == genre
            Box(
                modifier = Modifier
                    .width(148.dp)
                    .height(tileHeight)
                    .clip(RoundedCornerShape(HomeCoverRadius))
                    .background(if (isSelected) t.solid else t.fill)
                    .selectable(selected = isSelected, role = Role.Button, onClick = { onSelect(genre) })
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    genre,
                    style = t.cardTitle,
                    color = if (isSelected) t.inverse else t.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SongRail(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onStartRadio: ((Song) -> Unit)? = null,
) {
    val t = LocalHomeTheme.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(songs.take(12), key = { index, it -> "${it.id}_$index" }) { _, song ->
            val isActive = currentSong?.id == song.id
            Column(modifier = Modifier.width(HomeRailCover).clickable { onSongClick(song) }) {
                Box {
                    AsyncImage(
                        model = song.thumbnailUrl.artworkAtSize(512),
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(HomeRailCover)
                            .clip(RoundedCornerShape(HomeCoverRadius))
                            .background(t.fill),
                    )
                    if (isActive && isPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            PlayingEqualizer(color = Color.White, modifier = Modifier.width(14.dp))
                        }
                    }
                    if (onStartRadio != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .clickable { onStartRadio(song) },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Radio,
                                contentDescription = "Iniciar radio a partir de esta canción",
                                tint = Color.White,
                                modifier = Modifier.padding(6.dp).size(16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(song.title, style = t.cardTitle, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = t.cardSub, color = t.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HorizontalArtistList(
    artists: List<HomeArtist>,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHomeTheme.current
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(artists, key = { index, it -> "${it.name}_$index" }) { _, artist ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(100.dp).clickable { onArtistClick(artist.name) },
            ) {
                AsyncImage(
                    model = artist.thumbnailUrl.artworkAtSize(384),
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(t.fill),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    artist.name,
                    style = t.cardTitle.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
                    color = t.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LocalPlaylistRail(
    playlists: List<LocalPlaylist>,
    onPlaylistClick: (LocalPlaylist) -> Unit,
    onPlayClick: (LocalPlaylist) -> Unit,
) {
    val t = LocalHomeTheme.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(playlists.take(12), key = { index, it -> "${it.id}_$index" }) { _, playlist ->
            Column(modifier = Modifier.width(HomeRailCover).clickable { onPlaylistClick(playlist) }) {
                Box {
                    val coverModifier = Modifier
                        .size(HomeRailCover)
                        .clip(RoundedCornerShape(HomeCoverRadius))
                        .background(t.fill)
                    if (playlist.coverUri != null) {
                        AsyncImage(
                            model = playlist.coverUri,
                            contentDescription = playlist.name,
                            contentScale = ContentScale.Crop,
                            modifier = coverModifier,
                        )
                    } else {
                        Box(modifier = coverModifier, contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.QueueMusic,
                                contentDescription = null,
                                tint = t.faint,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                    if (playlist.songs.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable { onPlayClick(playlist) },
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Reproducir ${playlist.name}",
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(playlist.name, style = t.cardTitle, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (playlist.songs.size == 1) "1 canción" else "${playlist.songs.size} canciones",
                    style = t.cardSub,
                    color = t.soft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SpotifyHomeSection(
    section: SpotifyHomeFeedSection,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onPlayItem: (SpotifyHomeFeedItem) -> Unit,
) {
    if (section.items.isEmpty()) return
    val t = LocalHomeTheme.current
    ShelfHeader(section.title ?: "Spotify")
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(section.items, key = { index, it -> "${it.hashCode()}_$index" }) { _, item ->
            when (item) {
                is SpotifyHomeFeedItem.Artist -> {
                    Column(
                        Modifier.width(112.dp).clickable { onArtistClick(item.name) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(104.dp).clip(CircleShape).background(t.fill),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = t.cardTitle, color = t.ink)
                        Text("Artista", style = t.cardSub, color = t.soft)
                    }
                }
                is SpotifyHomeFeedItem.Album -> {
                    Column(
                        Modifier.width(HomeRailCover).clickable {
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
                    ) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(HomeRailCover).clip(RoundedCornerShape(HomeCoverRadius)).background(t.fill),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = t.cardTitle, color = t.ink)
                        Text(
                            item.artists.joinToString { it.name },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = t.cardSub,
                            color = t.soft,
                        )
                    }
                }
                is SpotifyHomeFeedItem.Playlist -> {
                    Column(
                        Modifier.width(HomeRailCover).clickable {
                            onPlaylistClick(
                                Playlist(item.id, item.name, item.imageUrl.orEmpty(), item.totalCount, source = PlaylistSource.SPOTIFY),
                            )
                        },
                    ) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(HomeRailCover).clip(RoundedCornerShape(HomeCoverRadius)).background(t.fill),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = t.cardTitle, color = t.ink)
                        Text("Playlist", style = t.cardSub, color = t.soft)
                    }
                }
            }
        }
    }
}
