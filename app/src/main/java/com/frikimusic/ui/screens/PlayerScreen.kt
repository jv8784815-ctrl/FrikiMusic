package com.frikimusic.ui.screens

import androidx.compose.material3.MaterialTheme

import com.frikimusic.ui.theme.LikeRed
import com.frikimusic.ui.theme.PlayerCream
import com.frikimusic.ui.theme.PlayerCreamInk
import com.frikimusic.ui.theme.onAccentColor

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.ui.components.ScanningLoadingIndicator
import com.frikimusic.ui.components.StyledPlaybackSlider
import com.frikimusic.ui.components.LiveBadge
import com.frikimusic.ui.viewmodel.PlayerViewModel
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.PlayerSliderStyle
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.player.RepeatMode
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineStart
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle


@Stable
internal class PlayerCollapseState {
    var artworkBounds by mutableStateOf<Rect?>(null)
}

internal val LocalPlayerCollapse = staticCompositionLocalOf<PlayerCollapseState?> { null }

@Composable
internal fun Modifier.reportPlayerArtwork(): Modifier {
    val state = LocalPlayerCollapse.current ?: return this
    return this.onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInRoot()
        if (state.artworkBounds != bounds) state.artworkBounds = bounds
    }
}

@Composable
fun PlayerScreen(
    song: Song,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    collapseTargetBottomInset: Dp = 140.dp,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val crossfading by viewModel.isCrossfading.collectAsStateWithLifecycle()
    val qualityUpgrading by viewModel.qualityUpgrading.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        com.frikimusic.ui.components.LocalCrossfadeActive provides crossfading,
        com.frikimusic.ui.components.LocalQualityUpgrading provides qualityUpgrading,
    ) {
        PlayerScreenContent(
            song = song,
            onBack = onBack,
            onArtistClick = onArtistClick,
            collapseTargetBottomInset = collapseTargetBottomInset,
            viewModel = viewModel,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerScreenContent(
    song: Song,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    collapseTargetBottomInset: Dp,
    viewModel: PlayerViewModel,
) {
    val context = LocalContext.current
    val appearance = LocalAppearanceSettings.current
    var lastInteractionAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAutoAod by remember { mutableStateOf(false) }

    LaunchedEffect(appearance.aodAutoActivation, showAutoAod) {
        val idleSeconds = appearance.aodAutoActivation.seconds
        if (idleSeconds <= 0 || showAutoAod) return@LaunchedEffect
        while (true) {
            delay(1000)
            if (System.currentTimeMillis() - lastInteractionAt >= idleSeconds * 1000L
            ) {
                showAutoAod = true
            }
        }
    }

    val dragOffsetY = remember { Animatable(0f) }
    val dragOffsetX = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    val currentOnBack by rememberUpdatedState(onBack)
    val sheetDismissSpec = remember {
        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }
    val sheetReturnSpec = remember {
        spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    }
    val collapseFraction = 0.6f
    val collapseState = remember { PlayerCollapseState() }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val liveSong by viewModel.currentSong.collectAsStateWithLifecycle()
    var caughtUp by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(liveSong?.id, song.id) {
        if (liveSong?.id == song.id) caughtUp = true
    }
    val artworkSong = if (caughtUp) (liveSong ?: song) else song
    val backdropAccent by rememberArtworkAccentColor(artworkSong.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val backdropColor = lerp(backdropAccent, Color(0xFF11131E), 0.6f)
    val ghostModel = remember(artworkSong.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(artworkSong.thumbnailUrl.highQualityArtwork())
            .allowHardware(false)
            .build()
    }
    val progressOf: () -> Float = {
        (dragOffsetY.value / (containerHeightPx * collapseFraction).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
    val showGhost by remember { derivedStateOf { dragOffsetY.value > 0f } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                containerHeightPx = it.height.toFloat()
                containerWidthPx = it.width.toFloat()
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    lastInteractionAt = System.currentTimeMillis()
                }
            }
            .pointerInput(showAutoAod, appearance.gestureSwipeDownToClose) {
                if (showAutoAod || !appearance.gestureSwipeDownToClose) return@pointerInput
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPointerInputChange(down)
                    var dragStarted = false
                    var dragCompleted = false
                    try {
                        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            dragStarted = true
                            lastInteractionAt = System.currentTimeMillis()
                            velocityTracker.addPointerInputChange(change)
                            dragScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragOffsetY.snapTo((dragOffsetY.value + overSlop).coerceAtLeast(0f))
                            }
                        } ?: return@awaitEachGesture

                        dragCompleted = verticalDrag(drag.id) { change ->
                            velocityTracker.addPointerInputChange(change)
                            val deltaY = change.positionChange().y
                            val deltaX = change.positionChange().x
                            change.consume()
                            dragScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragOffsetY.snapTo((dragOffsetY.value + deltaY).coerceAtLeast(0f))
                                dragOffsetX.snapTo(dragOffsetX.value + deltaX)
                            }
                        }
                        if (dragCompleted) {
                            val velocity = velocityTracker.calculateVelocity().y
                            val collapseDistance = containerHeightPx * collapseFraction
                            val shouldDismiss = when {
                                velocity > 700f -> true
                                velocity < -400f -> false
                                else -> dragOffsetY.value > containerHeightPx * 0.2f
                            }
                            dragScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                if (shouldDismiss) {
                                    launch { dragOffsetX.animateTo(0f, animationSpec = sheetDismissSpec) }
                                    dragOffsetY.animateTo(
                                        targetValue = collapseDistance.coerceAtLeast(dragOffsetY.value),
                                        animationSpec = sheetDismissSpec,
                                    )
                                    currentOnBack()
                                } else {
                                    launch { dragOffsetX.animateTo(0f, animationSpec = sheetReturnSpec) }
                                    dragOffsetY.animateTo(0f, animationSpec = sheetReturnSpec)
                                }
                            }
                        }
                    } finally {
                        velocityTracker.resetTracking()
                        if (dragStarted && !dragCompleted) {
                            dragScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                launch { dragOffsetX.animateTo(0f, animationSpec = sheetReturnSpec) }
                                dragOffsetY.animateTo(0f, animationSpec = sheetReturnSpec)
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - progressOf() }
                .background(backdropColor)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (1f - progressOf() * 5f).coerceIn(0f, 1f) }
        ) {
            CompositionLocalProvider(LocalPlayerCollapse provides collapseState) {
                PlayerScreenContent(song = song, onBack = onBack, onArtistClick = onArtistClick, viewModel = viewModel)
            }
        }

        if (showGhost && containerWidthPx > 0f && containerHeightPx > 0f) {
            val gutter = with(density) { 24.dp.toPx() }
            val start = collapseState.artworkBounds ?: Rect(
                left = gutter,
                top = containerHeightPx * 0.16f,
                right = containerWidthPx - gutter,
                bottom = containerHeightPx * 0.16f + (containerWidthPx - gutter * 2f),
            )
            val targetSize = with(density) { 48.dp.toPx() }
            val targetLeft = with(density) { 20.dp.toPx() }
            val targetTop = containerHeightPx - with(density) { collapseTargetBottomInset.toPx() } * 0.75f - targetSize / 2f
            val startCorner = with(density) { 14.dp.toPx() }
            val endCorner = with(density) { 10.dp.toPx() }
            AsyncImage(
                model = ghostModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(
                        width = with(density) { start.width.toDp() },
                        height = with(density) { start.height.toDp() },
                    )
                    .graphicsLayer {
                        val progress = progressOf()
                        val endScale = targetSize / start.width.coerceAtLeast(1f)
                        val scale = 1f + (endScale - 1f) * progress
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale
                        scaleY = scale
                        translationX = start.left + (targetLeft - start.left) * progress + dragOffsetX.value * (1f - progress)
                        translationY = start.top + (targetTop - start.top) * progress
                        val appear = (progress * 14f).coerceIn(0f, 1f)
                        val vanish = if (progress < 0.92f) 1f else (1f - (progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
                        alpha = appear * vanish
                        shape = RoundedCornerShape(
                            with(density) { ((startCorner + (endCorner - startCorner) * progress) / scale.coerceAtLeast(0.01f)).toDp() }
                        )
                        clip = true
                    }
            )
        }

        if (showAutoAod) {
            AlwaysOnDisplayScreen(
                onBack = {
                    showAutoAod = false
                    lastInteractionAt = System.currentTimeMillis()
                },
                viewModel = viewModel,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerScreenContent(
    song: Song,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
    songDownloadViewModel: com.frikimusic.ui.viewmodel.SongDownloadViewModel = hiltViewModel()
) {

    var requestedSongId by remember { mutableStateOf(song.id) }
    var hasCaughtUpToRequest by remember { mutableStateOf(false) }

    LaunchedEffect(song.id) {
        requestedSongId = song.id
        hasCaughtUpToRequest = false
        viewModel.playSong(song)
    }

    val reactiveSong by viewModel.currentSong.collectAsStateWithLifecycle()

    LaunchedEffect(reactiveSong?.id, requestedSongId) {
        if (reactiveSong?.id == requestedSongId) {
            hasCaughtUpToRequest = true
        }
    }

    val displaySong = if (hasCaughtUpToRequest) (reactiveSong ?: song) else song

    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoadingPlayback by viewModel.isLoadingPlayback.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val audioFormatInfo by viewModel.audioFormatInfo.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val currentLyricIndex by viewModel.currentLyricIndex.collectAsStateWithLifecycle()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val hasNext by viewModel.hasNext.collectAsStateWithLifecycle(initialValue = false)
    val hasPrevious by viewModel.hasPrevious.collectAsStateWithLifecycle(initialValue = false)
    val isLiked = likedSongs.contains(displaySong.id)

    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val isShuffled by viewModel.isShuffled.collectAsStateWithLifecycle()

    var showQueue by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showPlayerOptions by remember { mutableStateOf(false) }
    var showTechInfo by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    var showLyricsSelection by remember { mutableStateOf(false) }
    val sleepTimerMinutes by viewModel.sleepTimerMinutes.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val appearanceSettings = LocalAppearanceSettings.current
    val fallbackArtworkColor = MaterialTheme.colorScheme.primary
     
     
     
     
    val artworkColor by rememberArtworkAccentColor(displaySong.thumbnailUrl, fallbackArtworkColor)
    val artworkModel = remember(displaySong.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(displaySong.thumbnailUrl.highQualityArtwork())

            .allowHardware(false)
            .build()
    }
    val animatedArtworkColor by animateColorAsState(
        targetValue = if (appearanceSettings.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(650),
        label = "playerArtworkColor"
    )
    val accentContentColor = onAccentColor(animatedArtworkColor, 0.48f)
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var volume by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        volume = if (maxVol > 0) currentVol / maxVol else 0f
    }

    val implementedAlternateDesigns = setOf(
        com.frikimusic.ui.theme.PlayerDesign.RETRO,
        com.frikimusic.ui.theme.PlayerDesign.MODERNO,
        com.frikimusic.ui.theme.PlayerDesign.MINIMALISTA,
        com.frikimusic.ui.theme.PlayerDesign.CINEMATICO,
        com.frikimusic.ui.theme.PlayerDesign.EXPRESIVO,
    )

    if (appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.COMPACTO) {
    LittlePlayerDesign(
        song = displaySong,
        isPlaying = isPlaying,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        onBack = onBack,
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onQueueClick = { showQueue = true },
        onOptionsClick = { showPlayerOptions = true },
        onSeek = viewModel::seekTo,
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
    )
    } else if (!isLandscape && appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.IPOD) {
    IPodPlayerDesign(
        song = displaySong,
        isPlaying = isPlaying,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        onBack = onBack,
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onQueueClick = { showQueue = true },
        onOptionsClick = { showPlayerOptions = true },
        onSeek = viewModel::seekTo,
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
    )
    } else if (!isLandscape && appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.SPOTIFY) {
    val aboutViewModel: com.frikimusic.ui.viewmodel.ArtistAboutViewModel = hiltViewModel()
    val artistAbout by aboutViewModel.about.collectAsStateWithLifecycle()
    LaunchedEffect(displaySong.artist) { aboutViewModel.load(displaySong.artist) }
    SpotifyPlayerDesign(
        song = displaySong,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        isShuffled = isShuffled,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        isSleepTimerActive = sleepTimerMinutes > 0,
        lyrics = lyrics,
        currentLyricIndex = currentLyricIndex,
        artistAbout = artistAbout,
        onBack = onBack,
        onOptionsClick = { showPlayerOptions = true },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
        onToggleShuffle = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
        onToggleRepeat = { com.frikimusic.ui.Haptics.confirm(); viewModel.toggleRepeatMode() },
        onSeek = viewModel::seekTo,
        onQueueClick = { showQueue = true },
        onOutputClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        onTimerClick = { showSleepTimer = true },
        onShare = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${displaySong.videoId}")
            }
            context.startActivity(Intent.createChooser(intent, "Compartir canción"))
        },
        onLyricsClick = viewModel::toggleLyrics,
        onArtistClick = { onArtistClick(displaySong.artist) },
    )
    } else if (!isLandscape && appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.INDEFINIDO) {
    IndefinidoPlayerDesign(
        song = displaySong,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        isShuffled = isShuffled,
        repeatMode = repeatMode,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        onBack = onBack,
        onOptionsClick = { showPlayerOptions = true },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
        onToggleShuffle = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
        onToggleRepeat = { com.frikimusic.ui.Haptics.confirm(); viewModel.toggleRepeatMode() },
        onSeek = viewModel::seekTo,
        onQueueClick = { showQueue = true },
        onLyricsClick = viewModel::toggleLyrics,
        onShare = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${displaySong.videoId}")
            }
            context.startActivity(Intent.createChooser(intent, "Compartir canción"))
        },
        onArtistClick = { onArtistClick(displaySong.artist) },
    )
    } else if (!isLandscape && appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.ANIME) {
    AnimePlayerDesign(
        song = displaySong,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        isShuffled = isShuffled,
        repeatMode = repeatMode,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        lyrics = lyrics,
        currentLyricIndex = currentLyricIndex,
        isLoadingLyrics = isLoadingLyrics,
        onBack = onBack,
        onOutputClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        onOptionsClick = { showPlayerOptions = true },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
        onToggleShuffle = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
        onToggleRepeat = { com.frikimusic.ui.Haptics.confirm(); viewModel.toggleRepeatMode() },
        onSeek = viewModel::seekTo,
        onQueueClick = { showQueue = true },
        onLyricsClick = viewModel::toggleLyrics,
    )
    } else if (!isLandscape && appearanceSettings.appLook == com.frikimusic.ui.theme.AppLook.TEST) {
    TestPlayerDesign(
        song = displaySong,
        viewModel = viewModel,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        onOptionsClick = { showPlayerOptions = true },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
        onSeek = viewModel::seekTo,
        onQueueClick = { showQueue = true },
        onOutputClick = {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        },
        onTimerClick = { showSleepTimer = true },
        onLyricsClick = viewModel::toggleLyrics,
    )
    } else if (!isLandscape && appearanceSettings.playerDesign == com.frikimusic.ui.theme.PlayerDesign.PORTADA_COMPLETA) {
    FullCoverPlayerDesign(
        song = displaySong,
        viewModel = viewModel,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        onOptionsClick = { showPlayerOptions = true },
        onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
        onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
        onSkipNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
        onSkipPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
        onSeek = viewModel::seekTo,
        onQueueClick = { showQueue = true },
        onOutputClick = {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        },
        onTimerClick = { showSleepTimer = true },
        onLyricsClick = viewModel::toggleLyrics,
    )
    } else if (!isLandscape && appearanceSettings.playerDesign in implementedAlternateDesigns) {
    AlternatePlayerDesign(
        design = appearanceSettings.playerDesign,
        song = displaySong,
        viewModel = viewModel,
        isPlaying = isPlaying,
        isLoadingPlayback = isLoadingPlayback,
        progress = progress,
        duration = duration,
        isLiked = isLiked,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        isShuffled = isShuffled,
        repeatMode = repeatMode,
        onBack = onBack,
        onArtistClick = { onArtistClick(displaySong.artist) },
        onOptions = { showPlayerOptions = true },
        onQueueClick = { showQueue = true },
        onTimerClick = { showSleepTimer = true },
        onOutputClick = {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        },
        onLyricsClick = viewModel::toggleLyrics,
    )
    } else {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        lerp(animatedArtworkColor, Color(0xFF20243A), 0.18f),
                        lerp(animatedArtworkColor, Color(0xFF171A2A), 0.48f),
                        lerp(animatedArtworkColor, Color(0xFF11131E), 0.70f)
                    )
                )
            )
    ) {

        run {

        AsyncImage(
            model = artworkModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.18f)
                .blur(54.dp)
                .alpha(if (appearanceSettings.useArtworkColors) 0.30f else 0f)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 26.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Cerrar",
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Now Playing",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = displaySong.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { showPlayerOptions = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Más",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                PlayerContent(
                    song = displaySong,
                    isPlaying = isPlaying,
                    isLiked = isLiked,
                    artworkModel = artworkModel,
                    onArtistClick = { onArtistClick(displaySong.artist) },
                    onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(displaySong) } },
                    onOptions = { showPlayerOptions = true },
                    sliderStyle = LocalAppearanceSettings.current.playerSliderStyle,
                    progress = progress,
                    duration = duration,
                    onSeek = viewModel::seekTo,
                    onSwipeUp = { if (appearanceSettings.gestureSwipeUpToLyrics) viewModel.toggleLyrics() },
                    onSwipeLeft = { if (appearanceSettings.gestureSwipeLeftNext && hasNext) viewModel.playNext() },
                    onSwipeRight = { if (appearanceSettings.gestureSwipeRightPrevious && hasPrevious) viewModel.playPrevious() }
                )
            }

            PlayerBottomControls(
                isPlaying = isPlaying,
                isLoadingPlayback = isLoadingPlayback,
                showLyrics = showLyrics,
                isLoadingLyrics = isLoadingLyrics,
                hasNext = hasNext,
                hasPrevious = hasPrevious,
                isShuffled = isShuffled,
                repeatMode = repeatMode,
                accentColor = animatedArtworkColor,
                accentContentColor = accentContentColor,
                volume = volume,
                onVolumeChange = {
                    volume = it
                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val targetVol = (it * maxVol).roundToInt()
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                },
                onTogglePlay = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
                onToggleLyrics = viewModel::toggleLyrics,
                onNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
                onPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
                onToggleShuffle = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
                onToggleRepeat = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleRepeatMode() },
                onQueueClick = { showQueue = true },
                onTimerClick = { showSleepTimer = true },
                onOutputClick = {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                },
                progress = progress,
                duration = duration,
                onSeek = viewModel::seekTo,
                audioFormatInfo = audioFormatInfo,
                audioQuality = audioQuality,
            )
        }

        }
    }
    }

    if (showLyrics) {
        val lyricsSource by viewModel.lyricsSource.collectAsStateWithLifecycle()
        val lyricsOffsetMs by viewModel.lyricsOffsetMs.collectAsStateWithLifecycle()
        FrikiMusicLyricsScreen(
            song = displaySong,
            lyrics = lyrics,
            currentIndex = currentLyricIndex,
            progress = progress,
            duration = duration,
            isPlaying = isPlaying,
            isLoading = isLoadingLyrics,
            lyricsSource = lyricsSource,
            hasNext = hasNext,
            hasPrevious = hasPrevious,
            accentColor = animatedArtworkColor,
            volume = volume,
            onVolumeChange = {
                volume = it
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val targetVol = (it * maxVol).roundToInt()
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
            },
            onBack = viewModel::toggleLyrics,
            onPlayPause = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
            onNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
            onPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
            onSeek = viewModel::seekTo,
            onRetry = { viewModel.retryLyrics() },
            onShareLyrics = { showLyricsSelection = true },
            lyricsOffsetMs = lyricsOffsetMs,
            onLyricsOffsetChange = viewModel::setLyricsOffset,
        )
    }

    if (showLyricsSelection) {
        com.frikimusic.ui.components.LyricsSelectionScreen(
            song = displaySong,
            lyrics = lyrics,
            accentColor = animatedArtworkColor,
            onDismiss = { showLyricsSelection = false }
        )
    }

    if (showQueue) {
        val queueContainerColor = lerp(animatedArtworkColor, Color(0xFF15172A), 0.62f)
        val queueContentColor = onAccentColor(queueContainerColor, 0.5f)
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            containerColor = queueContainerColor,
            contentColor = queueContentColor,
        ) {
            val queue by viewModel.queue.collectAsStateWithLifecycle()
            val currentIndex by viewModel.currentIndex.collectAsStateWithLifecycle()
            val current = queue.getOrNull(currentIndex)
            val currentIsLiked = current?.let { likedSongs.contains(it.id) } ?: false
            val totalQueueSeconds = queue.sumOf { it.durationSeconds }

            var autoplaySimilar by remember { mutableStateOf(true) }
            var queueRowMenuIndex by remember { mutableStateOf<Int?>(null) }

            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp)) {
                if (current != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = current.thumbnailUrl.artworkAtSize(384),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                                color = queueContentColor,
                            )
                            Text(
                                text = current.artist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = queueContentColor.copy(alpha = 0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(current) } }) {
                            Icon(
                                imageVector = if (currentIsLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (currentIsLiked) "Quitar de favoritos" else "Añadir a favoritos",
                                tint = if (currentIsLiked) animatedArtworkColor else queueContentColor
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(queueContentColor.copy(alpha = 0.1f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${queue.size} canciones · ${formatQueueDuration(totalQueueSeconds)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = queueContentColor.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QueuePillButton(
                        icon = Icons.Filled.Shuffle,
                        contentDescription = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                        active = isShuffled,
                        onClick = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                    QueuePillButton(
                        icon = when (repeatMode) {
                            RepeatMode.ONE -> Icons.Filled.RepeatOne
                            RepeatMode.ALL -> Icons.Filled.Repeat
                            RepeatMode.OFF -> Icons.Outlined.Repeat
                        },
                        contentDescription = when (repeatMode) { RepeatMode.OFF -> "Repetir desactivado"; RepeatMode.ALL -> "Repetir todas"; RepeatMode.ONE -> "Repetir una" },
                        active = repeatMode != RepeatMode.OFF,
                        onClick = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleRepeatMode() },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                    QueuePillButton(
                        icon = Icons.Filled.AllInclusive,
                        contentDescription = "Reproducir música similar automáticamente",
                        active = autoplaySimilar,
                        onClick = { autoplaySimilar = !autoplaySimilar },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(2f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QueuePillButton(
                        icon = Icons.Default.Lyrics,
                        contentDescription = "Ver letras",
                        active = showLyrics,
                        onClick = {
                            if (!showLyrics) {
                                viewModel.toggleLyrics()
                            }
                            showQueue = false
                        },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                    QueuePillButton(
                        icon = Icons.Outlined.NightsStay,
                        contentDescription = "Temporizador",
                        active = sleepTimerMinutes > 0,
                        onClick = {
                            showQueue = false
                            showSleepTimer = true
                        },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                    QueuePillButton(
                        icon = Icons.Default.Share,
                        contentDescription = "Compartir",
                        active = false,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${displaySong.videoId}")
                            }
                            context.startActivity(Intent.createChooser(intent, "Compartir canción"))
                        },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                    QueuePillButton(
                        icon = Icons.Default.Bluetooth,
                        contentDescription = "Salida de audio",
                        active = false,
                        onClick = {
                            showQueue = false
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        activeColor = animatedArtworkColor,
                        contentColor = queueContentColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Continúa reproduciendo",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = queueContentColor,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 2.dp)
                )
                Text(
                    text = if (autoplaySimilar) "Reproducir automáticamente música similar" else "A continuación",
                    style = MaterialTheme.typography.bodyMedium,
                    color = queueContentColor.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
                )

                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    itemsIndexed(items = queue, key = { index, item -> "$index-${item.id}" }) { queueIndex, queueSong ->
                        val isCurrent = queueIndex == currentIndex
                        val canReorder = queueIndex > currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isCurrent)
                                        Modifier.background(animatedArtworkColor.copy(alpha = 0.28f))
                                    else Modifier
                                )
                                .clickable { viewModel.playSong(queueSong) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))) {
                                AsyncImage(
                                    model = queueSong.thumbnailUrl.artworkAtSize(192),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = queueSong.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isCurrent) animatedArtworkColor else queueContentColor
                                )
                                Text(
                                    text = queueSong.artist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCurrent) animatedArtworkColor.copy(alpha = 0.8f) else queueContentColor.copy(alpha = 0.65f)
                                )
                            }
                            Box {
                                IconButton(onClick = { queueRowMenuIndex = queueIndex }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Opciones",
                                        tint = queueContentColor.copy(alpha = 0.7f)
                                    )
                                }
                                DropdownMenu(
                                    expanded = queueRowMenuIndex == queueIndex,
                                    onDismissRequest = { queueRowMenuIndex = null }
                                ) {
                                    if (canReorder) {
                                        DropdownMenuItem(
                                            text = { Text("Subir") },
                                            leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) },
                                            enabled = queueIndex > currentIndex + 1,
                                            onClick = {
                                                viewModel.moveQueueItem(queueIndex, queueIndex - 1)
                                                queueRowMenuIndex = null
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Bajar") },
                                            leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) },
                                            enabled = queueIndex < queue.lastIndex,
                                            onClick = {
                                                viewModel.moveQueueItem(queueIndex, queueIndex + 1)
                                                queueRowMenuIndex = null
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Quitar de la cola") },
                                            leadingIcon = { Icon(Icons.Filled.Close, null) },
                                            onClick = {
                                                viewModel.removeFromQueue(queueIndex)
                                                queueRowMenuIndex = null
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Ver artista") },
                                            leadingIcon = { Icon(Icons.Filled.Person, null) },
                                            onClick = {
                                                onArtistClick(queueSong.artist)
                                                queueRowMenuIndex = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showPlayerOptions) {
        val alternateDesignsWithDirectButtons = setOf(
            com.frikimusic.ui.theme.PlayerDesign.RETRO,
            com.frikimusic.ui.theme.PlayerDesign.MODERNO,
            com.frikimusic.ui.theme.PlayerDesign.MINIMALISTA,
            com.frikimusic.ui.theme.PlayerDesign.CINEMATICO,
            com.frikimusic.ui.theme.PlayerDesign.EXPRESIVO,
        )
        val usesDirectButtons = !isLandscape && appearanceSettings.playerDesign in alternateDesignsWithDirectButtons
        val karaokeActive by com.frikimusic.player.karaoke.KaraokeMode.enabled.collectAsStateWithLifecycle()
        val karaokeAvailable by com.frikimusic.player.karaoke.KaraokeMode.available.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { showPlayerOptions = false }) {
            PlayerOptionsSheet(
                song = displaySong,
                audioQuality = audioQuality,
                accentColor = animatedArtworkColor,
                onTechInfo = {
                    showPlayerOptions = false
                    showTechInfo = true
                },
                karaokeActive = karaokeActive,
                karaokeAvailable = karaokeAvailable,
                onKaraoke = { com.frikimusic.player.karaoke.KaraokeMode.toggle() },
                hideShare = usesDirectButtons,
                hideTimer = usesDirectButtons,
                hideLyrics = usesDirectButtons,
                hideQueue = usesDirectButtons,
                showLyricsShareOption = showLyrics && lyrics.isNotEmpty(),
                onShare = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${displaySong.videoId}")
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartir canción"))
                },
                onArtist = {
                    showPlayerOptions = false
                    onArtistClick(displaySong.artist)
                },
                onSleepTimer = {
                    showPlayerOptions = false
                    showSleepTimer = true
                },
                onAddToQueue = {
                    viewModel.addToQueue(displaySong)
                    showPlayerOptions = false
                },
                onAddToPlaylist = {
                    showPlayerOptions = false
                    showAddToPlaylist = true
                },
                onDownloadLyrics = {
                    showPlayerOptions = false
                    showLyricsSelection = true
                },
                onDownloadSong = {
                    showPlayerOptions = false
                    songDownloadViewModel.download(displaySong)
                },
                onOpenQueue = {
                    showPlayerOptions = false
                    showQueue = true
                },
                onShowLyrics = {
                    showPlayerOptions = false
                    if (!showLyrics) {
                        viewModel.toggleLyrics()
                    }
                },
                onAudioOutput = {
                    showPlayerOptions = false
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
            )
        }
    }

    if (showTechInfo) {
        val audioTechInfo by viewModel.audioTechInfo.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { showTechInfo = false }) {
            CompositionLocalProvider(com.frikimusic.ui.components.LocalQualityUpgrading provides false) {
                AudioTechSheetContent(
                    song = displaySong,
                    quality = audioQuality,
                    tech = audioTechInfo,
                    accentColor = animatedArtworkColor,
                )
            }
        }
    }

    if (showAddToPlaylist) {
        com.frikimusic.ui.components.AddToPlaylistSheet(
            song = displaySong,
            accentColor = animatedArtworkColor,
            onDismiss = { showAddToPlaylist = false },
        )
    }

    if (showSleepTimer) {
        AlertDialog(
            onDismissRequest = { showSleepTimer = false },
            title = { Text("Temporizador") },
            text = {
                Column {
                    Text(if (sleepTimerMinutes > 0) "Activo: $sleepTimerMinutes min" else "Inactivo")
                    Spacer(modifier = Modifier.height(16.dp))
                    listOf(0, 15, 30, 45, 60).forEach { mins ->
                        TextButton(
                            onClick = {
                                viewModel.setSleepTimer(mins)
                                showSleepTimer = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (mins == 0) "Desactivar" else "$mins minutos")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimer = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun PlayerContent(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    artworkModel: Any,
    onArtistClick: () -> Unit,
    onToggleLike: () -> Unit,
    onOptions: () -> Unit,
    sliderStyle: PlayerSliderStyle,
    progress: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onSwipeUp: () -> Unit = {},
    onSwipeLeft: () -> Unit = {},
    onSwipeRight: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
    val currentOnSwipeUp = rememberUpdatedState(onSwipeUp)
    val currentOnSwipeLeft = rememberUpdatedState(onSwipeLeft)
    val currentOnSwipeRight = rememberUpdatedState(onSwipeRight)
    val scale by animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0.97f,
            animationSpec = tween(600, easing = EaseOutCubic),
            label = "coverScale"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .reportPlayerArtwork()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(LocalAppearanceSettings.current.thumbnailCornerRadius.dp))
                .background(Color(0xFF25283A))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var accumulatedX = 0f
                        var accumulatedY = 0f
                        var yieldedToSheet = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            accumulatedX += delta.x
                            accumulatedY += delta.y
                            val slop = viewConfiguration.touchSlop
                            if (accumulatedY > slop && abs(accumulatedY) > abs(accumulatedX)) {
                                yieldedToSheet = true
                                break
                            }
                            if (abs(accumulatedX) > slop || accumulatedY < -slop) change.consume()
                        }
                        if (!yieldedToSheet) {
                            val swipeThresholdPx = 90f
                            if (abs(accumulatedX) > abs(accumulatedY) && abs(accumulatedX) > swipeThresholdPx) {
                                if (accumulatedX < 0) currentOnSwipeLeft.value() else currentOnSwipeRight.value()
                            } else if (accumulatedY < -swipeThresholdPx && abs(accumulatedY) > abs(accumulatedX)) {
                                currentOnSwipeUp.value()
                            }
                        }
                    }
                }
        ) {
            com.frikimusic.ui.components.DotSwapArtwork(
                url = song.thumbnailUrl,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize()
            )
            com.frikimusic.ui.components.PlayerCanvasLayer(
                song = song,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onArtistClick)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val likeScale = remember { Animatable(1f) }
                LaunchedEffect(isLiked) {
                    if (isLiked) {
                        likeScale.snapTo(0.6f)
                        likeScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            )
                        )
                    } else {
                        likeScale.snapTo(1f)
                    }
                }
                FilledTonalIconButton(
                    onClick = onToggleLike,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = if (isLiked) MaterialTheme.colorScheme.primary else Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta",
                        modifier = Modifier.scale(likeScale.value)
                    )
                }
                FilledTonalIconButton(
                    onClick = onOptions,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.MoreHoriz, "Opciones")
                }
            }
        }
    }
}

private fun isRtlText(text: String): Boolean {
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE,
            -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE,
            -> return false
        }
    }
    return false
}

private val WordBoundaryRegex = Regex("(?<= )|(?= )")

private fun String.toWordUnits(): List<String> =
    split(WordBoundaryRegex).filter { it.isNotEmpty() }

private val LyricsSmoothDecelerateEasing = androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)

private val frikiMusicLyricsFontFamily = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.frikimusic.R.font.sfprodisplaybold)
)

 
private fun Modifier.lyricsFadingEdge(vertical: androidx.compose.ui.unit.Dp): Modifier =
    graphicsLayer(alpha = 0.99f).drawWithContent {
        drawContent()
        val px = vertical.toPx()
        val stops = arrayOf(
            0.0f to Color.Transparent,
            0.3f to Color.Black.copy(alpha = 0.15f),
            0.5f to Color.Black.copy(alpha = 0.4f),
            0.7f to Color.Black.copy(alpha = 0.7f),
            0.85f to Color.Black.copy(alpha = 0.9f),
            1.0f to Color.Black,
        )
        drawRect(
            brush = Brush.verticalGradient(colorStops = stops, startY = 0f, endY = px),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
        drawRect(
            brush = Brush.verticalGradient(colorStops = stops, startY = size.height, endY = size.height - px),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

private const val LYRICS_MANUAL_SCROLL_TIMEOUT_MS = 3000L

@Composable
internal fun LyricsView(
    song: com.frikimusic.data.model.Song,
    lyrics: List<com.frikimusic.data.model.LyricsLine>,
    currentIndex: Int,
    progress: Long,
    isPlaying: Boolean,
    isLoading: Boolean,
    accentColor: Color,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onLineClick: ((com.frikimusic.data.model.LyricsLine) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val appearance = LocalAppearanceSettings.current
     
     
     
     
     
     
     
    val smoothProgressState = rememberSmoothPlaybackPositionState(progress, isPlaying)

    var isManualScrolling by remember { mutableStateOf(false) }
    var lastManualScrollTime by remember { mutableLongStateOf(0L) }
    val nestedScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    isManualScrolling = true
                    lastManualScrollTime = System.currentTimeMillis()
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(isManualScrolling, lastManualScrollTime) {
        if (isManualScrolling) {
            delay(LYRICS_MANUAL_SCROLL_TIMEOUT_MS)
            isManualScrolling = false
        }
    }

    BoxWithConstraints(modifier = modifier) {

         
        LaunchedEffect(currentIndex, isManualScrolling, lyrics.size, maxHeight) {
            if (currentIndex < 0 || currentIndex >= lyrics.size || isManualScrolling) return@LaunchedEffect
            val info = listState.layoutInfo
            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == currentIndex }
            if (itemInfo != null) {
                val viewportHeight = info.viewportEndOffset - info.viewportStartOffset
                val center = info.viewportStartOffset + viewportHeight / 2
                val offset = itemInfo.offset + itemInfo.size / 2 - center
                if (abs(offset) > 5) {
                    listState.animateScrollBy(
                        value = offset.toFloat(),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessLow,
                        ),
                    )
                }
            } else if (abs(currentIndex - listState.firstVisibleItemIndex) > 15) {
                listState.scrollToItem(currentIndex)
            } else {
                listState.animateScrollToItem(currentIndex, scrollOffset = 0)
            }
        }
        when {
            isLoading -> {
                ScanningLoadingIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    indicatorSize = 40.dp,
                    strokeWidth = 4.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            lyrics.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No lyrics available",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    TextButton(onClick = onRetry) {
                        Text("Retry")
                    }
                }
            }
            else -> {
                CompositionLocalProvider(
                    LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = frikiMusicLyricsFontFamily),
                ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .lyricsFadingEdge(72.dp)
                        .nestedScroll(nestedScrollConnection),
                    contentPadding = PaddingValues(top = maxHeight / 2, bottom = maxHeight / 2),
                    horizontalAlignment = Alignment.Start
                ) {
                    itemsIndexed(lyrics) { index, line ->
                        val isCurrent = index == currentIndex
                        val isPast = index < currentIndex
                        val nextLine = lyrics.getOrNull(index + 1)
                        val estimatedEnd = nextLine?.timeMs ?: line.timeMs + 4_000L
                        val progressiveLight = if (isCurrent && estimatedEnd > line.timeMs) {
                            ((smoothProgressState.value - line.timeMs).toFloat() / (estimatedEnd - line.timeMs).toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        val vocalEndMs = line.words.lastOrNull()?.endMs
                        val isMidSongGap = isCurrent &&
                            vocalEndMs != null &&
                            nextLine != null &&
                            (nextLine.timeMs - vocalEndMs) >= 4_000L &&
                            smoothProgressState.value >= vocalEndMs &&
                            smoothProgressState.value < nextLine.timeMs
                        val showSilence = isCurrent && (line.isInstrumental || isMidSongGap)

                        val distanceFromFocus = abs(index - currentIndex)
                        val isMinimalMotion = appearance.lyricsMotion == com.frikimusic.ui.theme.LyricsMotion.MINIMAL
                        val lineAlpha = when {
                            isCurrent -> 1f
                            isManualScrolling -> when (distanceFromFocus) {
                                1 -> 0.72f
                                2 -> 0.56f
                                3 -> 0.40f
                                else -> 0.28f
                            }
                            distanceFromFocus == 1 -> 0.52f
                            distanceFromFocus == 2 -> 0.30f
                            distanceFromFocus == 3 -> 0.18f
                            else -> 0.10f
                        }
                        val alpha by animateFloatAsState(
                            targetValue = lineAlpha,
                            animationSpec = tween(400, easing = LyricsSmoothDecelerateEasing),
                            label = "lyricAlpha"
                        )

                        val targetBlurDp = when {
                            isCurrent || isManualScrolling || isMinimalMotion -> 0f
                            distanceFromFocus == 1 -> 2f
                            distanceFromFocus == 2 -> 5f
                            else -> 12f
                        }
                        val animatedBlurDp by animateFloatAsState(
                            targetValue = targetBlurDp,
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                            label = "lyricBlur"
                        )

                        val scale by animateFloatAsState(
                            targetValue = 1f,
                            animationSpec = tween(380, easing = FastOutSlowInEasing),
                            label = "lyricScale"
                        )

                        val color by animateColorAsState(
                            targetValue = Color.White,
                            animationSpec = tween(180),
                            label = "lyricColor"
                        )

                        val lineText = remember(line.text, line.words) {
                            line.words.joinToString(separator = "") { it.text }.ifBlank { line.text }
                        }
                        val lineIsRtl = remember(lineText) { isRtlText(lineText) }
                        val baseLayoutDirection = LocalLayoutDirection.current
                        val lineLayoutDirection = remember(lineIsRtl, baseLayoutDirection) {
                            if (lineIsRtl) LayoutDirection.Rtl else baseLayoutDirection
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides lineLayoutDirection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (onLineClick != null) {
                                            Modifier.clickable(
                                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                indication = null,
                                            ) {
                                                isManualScrolling = false
                                                onLineClick(line)
                                            }
                                        } else Modifier
                                    )
                                    .padding(horizontal = 24.dp, vertical = appearance.lyricsLineSpacing.dp / 2)
                                    .then(
                                        if (!isCurrent && !isMinimalMotion) {
                                            Modifier.blur(animatedBlurDp.dp, animatedBlurDp.dp)
                                        } else Modifier
                                    )
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    },
                                horizontalAlignment = Alignment.Start
                            ) {
                                if (showSilence) {
                                    InstrumentalBreakItem(color = color)
                                } else if (line.words.isNotEmpty()) {
                                    KaraokeLineText(
                                        line = line,
                                        positionState = smoothProgressState,
                                        staticPosition = line.timeMs,
                                        isCurrent = isCurrent,
                                        isPast = isPast,
                                        isRtl = lineIsRtl,
                                        fontSize = appearance.lyricsTextSize,
                                        baseColor = if (isCurrent) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.7f),
                                        glowEnabled = appearance.lyricsMotion == com.frikimusic.ui.theme.LyricsMotion.GLOW,
                                    )
                                } else {
                                    LyricsLineLrcBounce(
                                        text = line.text,
                                        isActive = isCurrent,
                                        textColor = color.copy(alpha = if (isCurrent) 1f else 0.52f),
                                        fontSize = appearance.lyricsTextSize,
                                        lineSpacing = 1.3f,
                                        isAllBackground = false,
                                        lyricsFontFamily = null,
                                        textAlign = TextAlign.Start,
                                        bounceFactor = 0f,
                                        glowEnabled = appearance.lyricsMotion == com.frikimusic.ui.theme.LyricsMotion.GLOW,
                                        progressiveLight = progressiveLight,
                                    )
                                }

                                if (!showSilence && !line.translatedText.isNullOrBlank()) {
                                    Text(
                                        text = line.translatedText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = if (isCurrent) (appearance.lyricsTextSize * 0.52f).sp else (appearance.lyricsTextSize * 0.46f).sp
                                        ),
                                        color = color.copy(alpha = 0.72f),
                                        textAlign = TextAlign.Start,
                                        fontWeight = FontWeight.Medium,
                                        fontStyle = FontStyle.Italic,
                                        maxLines = 2,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }

    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeLineText(
    line: com.frikimusic.data.model.LyricsLine,
    positionState: State<Long>,
    staticPosition: Long,
    isCurrent: Boolean,
    isPast: Boolean,
    isRtl: Boolean,
    fontSize: Float,
    baseColor: Color,
    glowEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val appearance = LocalAppearanceSettings.current
    val mainWords = remember(line.words) { line.words.filter { !it.isBackground } }
    val bgWords = remember(line.words) { line.words.filter { it.isBackground } }
    val arrangement = Arrangement.Start

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        if (mainWords.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = arrangement,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                mainWords.forEach { word ->
                    AnimatedKaraokeWord(
                        word = word,
                        positionState = positionState,
                        staticPosition = staticPosition,
                        fontSize = fontSize,
                        inactiveColor = baseColor,
                        activeColor = Color.White,
                        glowColor = accent,
                        isLineCurrent = isCurrent,
                        isLinePast = isPast,
                        isBackground = false,
                        isRtl = isRtl,
                        glowEnabled = glowEnabled,
                        bounceFactor = 1f,
                        glowFactor = 1f,
                        fillTransitionWidth = 8f,
                    )
                }
            }
        }
        if (bgWords.isNotEmpty()) {
            if (mainWords.isNotEmpty()) Spacer(modifier = Modifier.height(4.dp))
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth().alpha(0.85f),
                horizontalArrangement = arrangement,
            ) {
                bgWords.forEach { word ->
                    AnimatedKaraokeWord(
                        word = word,
                        positionState = positionState,
                        staticPosition = staticPosition,
                        fontSize = fontSize * 0.7f,
                        inactiveColor = baseColor,
                        activeColor = Color.White,
                        glowColor = accent,
                        isLineCurrent = isCurrent,
                        isLinePast = isPast,
                        isBackground = true,
                        isRtl = isRtl,
                        glowEnabled = glowEnabled,
                        bounceFactor = 1f,
                        glowFactor = 1f,
                        fillTransitionWidth = 8f,
                    )
                }
            }
        }
    }
}

private data class WordPlaybackState(
    val progress: Float,
    val isWordActive: Boolean,
    val isWordComplete: Boolean,
)

@Composable
private fun AnimatedKaraokeWord(
    word: com.frikimusic.data.model.LyricsWord,
    positionState: State<Long>,
    staticPosition: Long,
    fontSize: Float,
    inactiveColor: Color,
    activeColor: Color,
    glowColor: Color,
    isLineCurrent: Boolean,
    isLinePast: Boolean,
    isBackground: Boolean,
    isRtl: Boolean,
    glowEnabled: Boolean,
    bounceFactor: Float,
    glowFactor: Float,
    fillTransitionWidth: Float,
) {
    if (word.text == " ") {
        Text(text = " ", fontSize = fontSize.sp, color = Color.Transparent)
        return
    }

    val wordDuration = (word.endMs - word.startMs).coerceAtLeast(1L)

     
     
     
     
     
     
     
     
    val wordState by remember(word, isLineCurrent, isLinePast, staticPosition) {
        derivedStateOf {
            val position = if (isLineCurrent) positionState.value else staticPosition
            val isWordComplete = isLinePast || (isLineCurrent && position >= word.endMs)
            val isWordActive = isLineCurrent && position >= word.startMs && position < word.endMs
            val progress = when {
                isWordComplete -> 1f
                !isLineCurrent -> 0f
                position <= word.startMs -> 0f
                else -> ((position - word.startMs).toFloat() / wordDuration).coerceIn(0f, 1f)
            }
            WordPlaybackState(progress, isWordActive, isWordComplete)
        }
    }
    val isWordComplete = wordState.isWordComplete
    val isWordActive = wordState.isWordActive
    val progress = wordState.progress

    val effectiveBounce = if (glowEnabled) bounceFactor else 0f
    val effectiveGlow = if (glowEnabled) glowFactor else 0f

    val sinProgress = kotlin.math.sin(progress * kotlin.math.PI).toFloat()
    val wordScale = 1f + (0.015f * effectiveBounce * sinProgress)

    val targetFloat = if (isWordActive) -4f * effectiveBounce * sinProgress else 0f
    val floatOffset by animateFloatAsState(
        targetValue = targetFloat,
        animationSpec = tween(if (isWordActive) 50 else 350, easing = FastOutSlowInEasing),
        label = "karaokeFloatOffset",
    )

    val glowProgress = (progress * 2f).coerceAtMost(1f)
    val glowAlpha = if (isWordActive) glowProgress * 0.45f * effectiveGlow else 0f
    val glowRadius = if (isWordActive) glowProgress * 12f * effectiveGlow else 0f

    val fontWeight = if (isLineCurrent || isLinePast) FontWeight.ExtraBold else FontWeight.SemiBold
    val glowPadding = 10.dp

    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val glowPaddingPx = glowPadding.roundToPx()
                val looseConstraints = constraints.copy(
                    minWidth = 0,
                    maxWidth = constraints.maxWidth,
                    minHeight = 0,
                    maxHeight = androidx.compose.ui.unit.Constraints.Infinity,
                )
                val placeable = measurable.measure(looseConstraints)
                val coreWidth = (placeable.width - glowPaddingPx * 2).coerceAtLeast(0)
                val coreHeight = (placeable.height - glowPaddingPx * 2).coerceAtLeast(0)
                layout(coreWidth, coreHeight) {
                    placeable.place(-glowPaddingPx, -glowPaddingPx)
                }
            }
            .graphicsLayer {
                clip = false
                translationY = floatOffset * this.density
                scaleX = wordScale
                scaleY = wordScale
            },
    ) {
        Text(
            text = word.text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSize.sp,
                fontWeight = fontWeight,
                lineHeight = (fontSize * 1.35f).sp,
            ),
            color = inactiveColor.copy(alpha = if (isBackground) inactiveColor.alpha * 0.7f else inactiveColor.alpha),
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(glowPadding),
        )

        if (isWordComplete || isWordActive || isLinePast) {
            Text(
                text = word.text,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = fontSize.sp,
                    fontWeight = fontWeight,
                    lineHeight = (fontSize * 1.35f).sp,
                    shadow = if (glowAlpha > 0f) {
                        Shadow(
                            color = glowColor.copy(alpha = glowAlpha),
                            offset = Offset.Zero,
                            blurRadius = glowRadius.coerceAtLeast(1f),
                        )
                    } else null,
                ),
                color = activeColor.copy(alpha = if (isBackground) 0.75f else 1f),
                maxLines = 1,
                overflow = TextOverflow.Visible,
                modifier = if (isWordActive && !isWordComplete) {
                    Modifier
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val edgeWidth = fillTransitionWidth.dp.toPx()
                            val center = if (isRtl) {
                                size.width - ((size.width + edgeWidth * 2) * progress - edgeWidth)
                            } else {
                                (size.width + edgeWidth * 2) * progress - edgeWidth
                            }
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = if (isRtl) {
                                        listOf(Color.Transparent, Color.Black)
                                    } else {
                                        listOf(Color.Black, Color.Transparent)
                                    },
                                    startX = center - edgeWidth,
                                    endX = center + edgeWidth,
                                ),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        }
                        .padding(glowPadding)
                } else {
                    Modifier.padding(glowPadding)
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsLineLrcBounce(
    text: String,
    isActive: Boolean,
    textColor: Color,
    fontSize: Float,
    lineSpacing: Float,
    isAllBackground: Boolean,
    lyricsFontFamily: androidx.compose.ui.text.font.FontFamily?,
    textAlign: TextAlign,
    bounceFactor: Float,
    glowEnabled: Boolean,
    progressiveLight: Float,
) {
    val words = remember(text) { text.toWordUnits() }
    val fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold
    val fontStyle = if (isAllBackground) FontStyle.Italic else FontStyle.Normal
    val scaleAnimatables = remember(words.size) { List(words.size) { Animatable(1f) } }
    val floatAnimatables = remember(words.size) { List(words.size) { Animatable(0f) } }

    LaunchedEffect(isActive) {
        if (!isActive || bounceFactor == 0f) return@LaunchedEffect
        words.indices.forEach { i ->
            launch {
                delay(i * 40L)
                try {
                    scaleAnimatables[i].animateTo(
                        targetValue = 1f + 0.045f * bounceFactor,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh,
                        ),
                    )
                    scaleAnimatables[i].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                } finally {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { scaleAnimatables[i].snapTo(1f) }
                }
            }
            launch {
                delay(i * 40L)
                try {
                    floatAnimatables[i].animateTo(
                        targetValue = -5f * bounceFactor,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh,
                        ),
                    )
                    floatAnimatables[i].animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                } finally {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { floatAnimatables[i].snapTo(0f) }
                }
            }
        }
    }

    val glowShadow = if (isActive && glowEnabled) {
        Shadow(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f + progressiveLight * 0.62f),
            offset = Offset.Zero,
            blurRadius = 7f + progressiveLight * 22f,
        )
    } else null

    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = when (textAlign) {
            TextAlign.Center -> Arrangement.Center
            TextAlign.End -> Arrangement.End
            else -> Arrangement.Start
        },
    ) {
        words.forEachIndexed { i, word ->
            Text(
                text = word,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = fontSize.sp,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    lineHeight = (fontSize * lineSpacing).sp,
                    fontFamily = lyricsFontFamily,
                    shadow = glowShadow,
                ),
                color = textColor,
                modifier = Modifier.graphicsLayer {
                    scaleX = scaleAnimatables[i].value
                    scaleY = scaleAnimatables[i].value
                    translationY = floatAnimatables[i].value
                },
            )
        }
    }
}

 




@Composable
private fun rememberSmoothPlaybackPositionState(reportedPosition: Long, isPlaying: Boolean): State<Long> {
    val shownPosition = remember { mutableLongStateOf(reportedPosition) }
    var anchorPosition by remember { mutableLongStateOf(reportedPosition) }
    var anchorNanos by remember { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(reportedPosition) {
        anchorPosition = reportedPosition
        anchorNanos = System.nanoTime()
        if (!isPlaying) shownPosition.longValue = reportedPosition
    }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            withFrameNanos { frameNanos ->
                shownPosition.longValue = anchorPosition + ((frameNanos - anchorNanos) / 1_000_000L)
            }
        }
    }
    return shownPosition
}

@Composable
private fun SilenceDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "silenceDots")
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { index ->
            val scale by transition.animateFloat(
                initialValue = 0.55f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(430, delayMillis = index * 140, easing = FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "silenceDot$index"
            )
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun InstrumentalBreakItem(color: Color) {
    val transition = rememberInfiniteTransition(label = "instrumentalPulse")
    val noteScale by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "instrumentalNoteScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = "Interludio instrumental",
            tint = color,
            modifier = Modifier.size(34.dp).graphicsLayer {
                scaleX = noteScale
                scaleY = noteScale
            }
        )
        SilenceDots(color)
    }
}

@Composable
private fun PlayerBottomControls(
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    showLyrics: Boolean,
    isLoadingLyrics: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    accentColor: Color,
    accentContentColor: Color,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLyrics: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onQueueClick: () -> Unit,
    onTimerClick: () -> Unit,
    onOutputClick: () -> Unit,
    progress: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    audioFormatInfo: String? = null,
    audioQuality: com.frikimusic.data.audio.AudioQuality? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
    ) {
        val isLiveStream = hiltViewModel<PlayerViewModel>().currentSong
            .collectAsStateWithLifecycle().value?.isLive == true
        val progressFloat = if (duration > 0) progress.toFloat() / duration.toFloat() else 0f
        val sliderStyle = LocalAppearanceSettings.current.playerSliderStyle

        StyledPlaybackSlider(
            style = sliderStyle,
            value = progressFloat.coerceIn(0f, 1f),
            onValueChange = { onSeek((it * duration).toLong()) },
            modifier = Modifier.fillMaxWidth(),
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.26f),
            isPlaying = isPlaying,
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isLiveStream) {
                    LiveBadge()
                    Text(
                        text = formatTime(progress),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = formatTime(progress),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatTime(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            com.frikimusic.ui.components.MixingIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                fontSize = 11.sp,
            )
        }

        if (LocalAppearanceSettings.current.showCodecOnPlayer && audioQuality != null) {
            com.frikimusic.ui.components.AudioQualityBadge(audioQuality, Modifier.padding(top = 6.dp))
        } else if (LocalAppearanceSettings.current.showCodecOnPlayer && !audioFormatInfo.isNullOrBlank()) {
            Text(
                text = audioFormatInfo,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedContent(
            targetState = showLyrics,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220))) togetherWith
                        (fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(150)))
            },
            modifier = Modifier.fillMaxWidth(),
            label = "playerControlsStyle"
        ) { compact ->
            if (compact) {
                CompactPlayerControls(
                    isPlaying = isPlaying,
                    isLoadingPlayback = isLoadingPlayback,
                    hasNext = hasNext,
                    hasPrevious = hasPrevious,
                    isShuffled = isShuffled,
                    repeatMode = repeatMode,
                    accentColor = accentColor,
                    accentContentColor = accentContentColor,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleShuffle = onToggleShuffle,
                    onToggleRepeat = onToggleRepeat
                )
            } else {
                FullPlayerControls(
                    isPlaying = isPlaying,
                    isLoadingPlayback = isLoadingPlayback,
                    hasNext = hasNext,
                    hasPrevious = hasPrevious,
                    isShuffled = isShuffled,
                    repeatMode = repeatMode,
                    accentColor = accentColor,
                    accentContentColor = accentContentColor,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleShuffle = onToggleShuffle,
                    onToggleRepeat = onToggleRepeat
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VolumeMute,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Volumen" },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.26f)
                )
            )
            Icon(
                imageVector = Icons.Default.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onQueueClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color.White.copy(alpha = 0.15f),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cola")
            }

            FilledTonalButton(
                onClick = onToggleLyrics,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (showLyrics) accentColor else Color.White.copy(alpha = 0.15f),
                    contentColor = if (showLyrics) accentContentColor else Color.White,
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isLoadingLyrics) "Cargando" else "Letras")
            }

            IconButton(onClick = onTimerClick) {
                Icon(
                    imageVector = Icons.Outlined.NightsStay,
                    contentDescription = "Sleep timer",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onOutputClick) {
                Icon(
                    imageVector = Icons.Default.Bluetooth,
                    contentDescription = "Output",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FullPlayerControls(
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    accentColor: Color,
    accentContentColor: Color,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                tint = if (isShuffled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onPrevious, enabled = hasPrevious) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier.size(32.dp),
                tint = if (hasPrevious) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }

        FilledIconButton(
            onClick = onTogglePlay,

            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accentColor,
                contentColor = accentContentColor
            ),
            enabled = !isLoadingPlayback
        ) {
            AnimatedContent(
                targetState = isLoadingPlayback,
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (scaleIn(initialScale = 0.55f, animationSpec = tween(220)) + fadeIn(tween(180))) togetherWith
                        (scaleOut(targetScale = 0.55f, animationSpec = tween(180)) + fadeOut(tween(140)))
                },
                label = "fullPlayerPlayButton"
            ) { loading ->
                if (loading) {

                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = accentContentColor,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        modifier = Modifier.size(22.dp),
                        tint = accentContentColor
                    )
                }
            }
        }

        IconButton(onClick = onNext, enabled = hasNext) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                modifier = Modifier.size(32.dp),
                tint = if (hasNext) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }

        IconButton(onClick = onToggleRepeat) {
            Icon(
                imageVector = when (repeatMode) {
                    RepeatMode.ONE -> Icons.Filled.RepeatOne
                    RepeatMode.ALL -> Icons.Filled.Repeat
                    RepeatMode.OFF -> Icons.Outlined.Repeat
                },
                contentDescription = when (repeatMode) { RepeatMode.OFF -> "Repetir desactivado"; RepeatMode.ALL -> "Repetir todas"; RepeatMode.ONE -> "Repetir una" },
                tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompactPlayerControls(
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    accentColor: Color,
    accentContentColor: Color,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = when (repeatMode) {
                    RepeatMode.ONE -> Icons.Filled.RepeatOne
                    RepeatMode.ALL -> Icons.Filled.Repeat
                    RepeatMode.OFF -> Icons.Outlined.Repeat
                },
                contentDescription = when (repeatMode) { RepeatMode.OFF -> "Repetir desactivado"; RepeatMode.ALL -> "Repetir todas"; RepeatMode.ONE -> "Repetir una" },
                modifier = Modifier.size(20.dp),
                tint = if (repeatMode != RepeatMode.OFF) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onPrevious, enabled = hasPrevious, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Default.FastRewind,
                contentDescription = "Previous",
                modifier = Modifier.size(24.dp),
                tint = if (hasPrevious) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }

        FilledIconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .width(56.dp)
                .height(36.dp),
            shape = RoundedCornerShape(percent = 50),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accentColor,
                contentColor = accentContentColor
            ),
            enabled = !isLoadingPlayback
        ) {
            AnimatedContent(
                targetState = isLoadingPlayback,
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (scaleIn(initialScale = 0.55f, animationSpec = tween(220)) + fadeIn(tween(180))) togetherWith
                        (scaleOut(targetScale = 0.55f, animationSpec = tween(180)) + fadeOut(tween(140)))
                },
                label = "compactPlayerPlayButton"
            ) { loading ->
                if (loading) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = accentContentColor,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        modifier = Modifier.size(18.dp),
                        tint = accentContentColor
                    )
                }
            }
        }

        IconButton(onClick = onNext, enabled = hasNext, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Default.FastForward,
                contentDescription = "Next",
                modifier = Modifier.size(24.dp),
                tint = if (hasNext) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }

        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                modifier = Modifier.size(20.dp),
                tint = if (isShuffled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlayerOptionsSheet(
    song: Song,
    audioQuality: com.frikimusic.data.audio.AudioQuality?,
    accentColor: Color,
    showLyricsShareOption: Boolean,
    hideShare: Boolean = false,
    hideTimer: Boolean = false,
    hideLyrics: Boolean = false,
    hideQueue: Boolean = false,
    karaokeActive: Boolean = false,
    karaokeAvailable: Boolean = true,
    onKaraoke: () -> Unit = {},
    onShare: () -> Unit,
    onArtist: () -> Unit,
    onSleepTimer: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadLyrics: () -> Unit,
    onDownloadSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowLyrics: () -> Unit,
    onAudioOutput: () -> Unit,
    onTechInfo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.2f), colors.surfaceContainerHigh.copy(alpha = 0.6f))
                    )
                )
                .padding(12.dp)
        ) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(256),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (audioQuality != null) {
                    Spacer(Modifier.height(6.dp))
                    com.frikimusic.ui.components.AudioQualityBadge(
                        quality = audioQuality,
                        compact = true,
                        modifier = Modifier.clickable(onClick = onTechInfo)
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        val quickOptions = buildList {
            add(Triple(Icons.Outlined.AddCircleOutline, "Añadir a la cola", onAddToQueue))
            add(Triple(Icons.AutoMirrored.Filled.PlaylistAdd, "Añadir a playlist", onAddToPlaylist))
            if (!hideShare) add(Triple(Icons.Default.Share, "Compartir", onShare))
            add(Triple(Icons.Default.Person, "Ver artista", onArtist))
            if (!hideTimer) add(Triple(Icons.Outlined.NightsStay, "Temporizador", onSleepTimer))
            if (!hideQueue) add(Triple(Icons.AutoMirrored.Filled.QueueMusic, "Ver cola", onOpenQueue))
            if (!hideLyrics) add(Triple(Icons.Default.Lyrics, "Ver letras", onShowLyrics))
            add(Triple(Icons.Default.Bluetooth, "Salida de audio", onAudioOutput))
        }

        quickOptions.chunked(4).forEach { rowOptions ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowOptions.forEach { (icon, label, onClick) ->
                    PlayerOptionTile(icon, label, onClick, Modifier.weight(1f), accentColor = accentColor)
                }
                repeat(4 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(6.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh.copy(alpha = 0.7f)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PlayerOptionRow(
                    icon = Icons.Outlined.Analytics,
                    title = "Estadísticas para nerds",
                    subtitle = audioQuality?.detail ?: "Códec, bitrate, formato y más",
                    accentColor = accentColor,
                    onClick = onTechInfo
                )
                HorizontalDivider(modifier = Modifier.padding(start = 70.dp, end = 18.dp), color = colors.outlineVariant.copy(alpha = 0.4f))
                PlayerOptionRow(
                    icon = if (karaokeActive) Icons.Default.MicOff else Icons.Default.Mic,
                    title = if (karaokeActive) "Karaoke activado" else "Modo karaoke",
                    subtitle = when {
                        !karaokeAvailable -> "Solo disponible en estéreo"
                        karaokeActive -> "Cancelación central fuerte; puede atenuar bajo y bombo"
                        else -> "Quita la voz del cantante"
                    },
                    accentColor = accentColor,
                    enabled = karaokeAvailable,
                    active = karaokeActive && karaokeAvailable,
                    onClick = onKaraoke
                )
                HorizontalDivider(modifier = Modifier.padding(start = 70.dp, end = 18.dp), color = colors.outlineVariant.copy(alpha = 0.4f))
                PlayerOptionRow(
                    icon = Icons.Default.Download,
                    title = "Descargar canción",
                    subtitle = "Guárdala para escucharla sin conexión",
                    accentColor = accentColor,
                    onClick = onDownloadSong
                )
                if (showLyricsShareOption) {
                    HorizontalDivider(modifier = Modifier.padding(start = 70.dp, end = 18.dp), color = colors.outlineVariant.copy(alpha = 0.4f))
                    PlayerOptionRow(
                        icon = Icons.Default.Share,
                        title = "Compartir letra",
                        subtitle = "Crea una tarjeta con las líneas que elijas",
                        accentColor = accentColor,
                        onClick = onDownloadLyrics
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    val tint = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (active) accentColor.copy(alpha = 0.22f) else tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (active) accentColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PlayerOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val tint = if (active) accentColor else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = if (active) 0.3f else 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (active) accentColor else accentColor.copy(alpha = 0.95f), modifier = Modifier.size(24.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

private fun formatQueueDuration(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return buildString {
        if (hours > 0) append("${hours}h ")
        if (hours > 0 || minutes > 0) append("${minutes}m ")
        append("${seconds}s")
    }
}

@Composable
private fun QueuePillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    val activeContentColor = onAccentColor(activeColor, 0.5f)
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(50),
        color = if (active) activeColor else contentColor.copy(alpha = 0.12f)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeContentColor else contentColor.copy(alpha = 0.85f)
            )
        }
    }
}


@Composable
private fun AlternatePlayerDesign(
    design: com.frikimusic.ui.theme.PlayerDesign,
    song: Song,
    viewModel: PlayerViewModel,
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    progress: Long,
    duration: Long,
    isLiked: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    onBack: () -> Unit,
    onArtistClick: () -> Unit,
    onOptions: () -> Unit,
    onQueueClick: () -> Unit,
    onTimerClick: () -> Unit,
    onOutputClick: () -> Unit,
    onLyricsClick: () -> Unit,
) {
    val context = LocalContext.current
    val appearanceSettings = LocalAppearanceSettings.current
    val fallbackArtworkColor = MaterialTheme.colorScheme.primary
     
     
     
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, fallbackArtworkColor)
    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val currentLyricIndex by viewModel.currentLyricIndex.collectAsStateWithLifecycle()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val audioFormatInfo by viewModel.audioFormatInfo.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val animatedArtworkColor by animateColorAsState(
        targetValue = if (appearanceSettings.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(800),
        label = "altPlayerArtworkColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        lerp(animatedArtworkColor, Color(0xFF17181F), 0.20f),
                        lerp(animatedArtworkColor, Color(0xFF121319), 0.50f),
                        lerp(animatedArtworkColor, Color(0xFF0D0E12), 0.72f)
                    )
                )
            )
            .systemBarsPadding()
    ) {
        Text(
            text = "Reproduciendo",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 4.dp)
        )

        Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .reportPlayerArtwork()
                ) {
                    com.frikimusic.ui.components.DotSwapArtwork(
                        url = song.thumbnailUrl,
                        contentDescription = song.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    com.frikimusic.ui.components.PlayerCanvasLayer(
                        song = song,
                        isPlaying = isPlaying,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                key(song.id) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee().clickable(onClick = onArtistClick)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().basicMarquee().padding(end = 12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            FrikiPlayerActions(
                design = design,
                isLiked = isLiked,
                onShare = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}")
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartir canción"))
                },
                onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(song) } },
                onOptions = onOptions,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        val progressFloat = if (duration > 0) progress.toFloat() / duration.toFloat() else 0f
        val sliderStyle = appearanceSettings.playerSliderStyle
        StyledPlaybackSlider(
            style = sliderStyle,
            value = progressFloat.coerceIn(0f, 1f),
            onValueChange = { viewModel.seekTo((it * duration).toLong()) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.26f),
            isPlaying = isPlaying,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (song.isLive) {
                    LiveBadge()
                    Text(text = formatTime(progress), style = MaterialTheme.typography.labelMedium, color = Color.White)
                } else {
                    Text(text = formatTime(progress), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text(text = formatTime(duration), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
            com.frikimusic.ui.components.MixingIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White.copy(alpha = 0.85f),
            )
        }

        val qualityBadge = audioQuality
        if (appearanceSettings.showCodecOnPlayer && qualityBadge != null) {
            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                com.frikimusic.ui.components.AudioQualityBadge(qualityBadge)
            }
        } else if (appearanceSettings.showCodecOnPlayer && !audioFormatInfo.isNullOrBlank()) {
            Text(
                text = audioFormatInfo.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            FrikiPlayerControls(
                design = design,
                isPlaying = isPlaying,
                isLoadingPlayback = isLoadingPlayback,
                hasNext = hasNext,
                hasPrevious = hasPrevious,
                isShuffled = isShuffled,
                repeatMode = repeatMode,
                isLiked = isLiked,
                onTogglePlay = { com.frikimusic.ui.Haptics.tick(); viewModel.togglePlayPause() },
                onNext = { com.frikimusic.ui.Haptics.tick(); viewModel.playNext() },
                onPrevious = { com.frikimusic.ui.Haptics.tick(); viewModel.playPrevious() },
                onToggleShuffle = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
                onToggleRepeat = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleRepeatMode() },
                onToggleLike = { com.frikimusic.ui.Haptics.confirm().also { viewModel.toggleLike(song) } },
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        when (design) {
            com.frikimusic.ui.theme.PlayerDesign.MODERNO -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerBottomBarOutlineIcon(icon = Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Cola", onClick = onQueueClick)
                        PlayerBottomBarOutlineIcon(icon = Icons.Outlined.NightsStay, contentDescription = "Temporizador", onClick = onTimerClick)
                        PlayerBottomBarOutlineIcon(icon = Icons.Default.Lyrics, contentDescription = "Letras", onClick = onLyricsClick)
                        PlayerBottomBarOutlineIcon(
                            icon = if (repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = when (repeatMode) { RepeatMode.OFF -> "Repetir desactivado"; RepeatMode.ALL -> "Repetir todas"; RepeatMode.ONE -> "Repetir una" },
                            active = repeatMode != RepeatMode.OFF,
                            onClick = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleRepeatMode() },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(onClick = onOptions),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Más", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
            com.frikimusic.ui.theme.PlayerDesign.MINIMALISTA -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerBottomBarFlatIcon(icon = Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Cola", onClick = onQueueClick)
                    PlayerBottomBarFlatIcon(icon = Icons.Outlined.NightsStay, contentDescription = "Temporizador", onClick = onTimerClick)
                    PlayerBottomBarFlatIcon(icon = Icons.Default.Lyrics, contentDescription = "Letras", onClick = onLyricsClick)
                    PlayerBottomBarFlatIcon(icon = Icons.Default.MoreVert, contentDescription = "Más", onClick = onOptions)
                }
            }
            com.frikimusic.ui.theme.PlayerDesign.CINEMATICO -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerBottomBarLabeledIcon(icon = Icons.AutoMirrored.Filled.QueueMusic, label = "Cola", onClick = onQueueClick)
                    PlayerBottomBarFlatIcon(icon = Icons.Outlined.NightsStay, contentDescription = "Temporizador", onClick = onTimerClick)
                    PlayerBottomBarLabeledIcon(icon = Icons.Default.Lyrics, label = "Letras", onClick = onLyricsClick)
                }
            }
            com.frikimusic.ui.theme.PlayerDesign.EXPRESIVO -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onQueueClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Cola", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onTimerClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.NightsStay, contentDescription = "Temporizador", tint = Color.White, modifier = Modifier.size(22.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onLyricsClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lyrics, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Letras", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerBottomBarIcon(icon = Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Cola", onClick = onQueueClick)
                        PlayerBottomBarIcon(icon = Icons.Outlined.NightsStay, contentDescription = "Temporizador", active = false, onClick = onTimerClick)
                        PlayerBottomBarIcon(icon = Icons.Default.Lyrics, contentDescription = "Letras", onClick = onLyricsClick)
                        PlayerBottomBarIcon(
                            icon = Icons.Default.Shuffle,
                            contentDescription = if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                            active = isShuffled,
                            onClick = { com.frikimusic.ui.Haptics.tick(); viewModel.toggleShuffle() },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onOptions),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Más", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun PlayerBottomBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = if (active) 0.20f else 0.10f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (active) 1f else 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PlayerBottomBarOutlineIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = if (active) 0.9f else 0.45f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (active) 1f else 0.85f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PlayerBottomBarFlatIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PlayerBottomBarLabeledIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun FrikiPlayerActions(
    design: com.frikimusic.ui.theme.PlayerDesign,
    isLiked: Boolean,
    onShare: () -> Unit,
    onToggleLike: () -> Unit,
    onOptions: () -> Unit,
) {
    when (design) {
        com.frikimusic.ui.theme.PlayerDesign.RETRO -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.Black, modifier = Modifier.size(24.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).clickable(onClick = onOptions),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Más", tint = Color.Black, modifier = Modifier.size(24.dp))
                }
            }
        }
        com.frikimusic.ui.theme.PlayerDesign.MODERNO -> {
            val shareShape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 10.dp, bottomEnd = 10.dp)
            val likeShape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 50.dp, bottomEnd = 50.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(42.dp).clip(shareShape).background(Color.White).clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.Black, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier.size(42.dp).clip(likeShape).background(Color.White).clickable(onClick = onToggleLike),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta", tint = Color.Black, modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        com.frikimusic.ui.theme.PlayerDesign.MINIMALISTA -> {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggleLike),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta",
                        tint = if (isLiked) LikeRed.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        com.frikimusic.ui.theme.PlayerDesign.CINEMATICO -> {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(22.dp)) }
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (isLiked) LikeRed.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f)).clickable(onClick = onToggleLike),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta",
                        tint = if (isLiked) LikeRed else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onOptions),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.MoreVert, contentDescription = "Más", tint = Color.White, modifier = Modifier.size(22.dp)) }
            }
        }
        com.frikimusic.ui.theme.PlayerDesign.EXPRESIVO -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isLiked) LikeRed.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onToggleLike),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta",
                        tint = if (isLiked) LikeRed else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 50.dp, bottomEnd = 50.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onOptions),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Más", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
        else -> {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(50)).background(PlayerCream).clickable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Share, contentDescription = "Compartir", tint = PlayerCreamInk, modifier = Modifier.size(22.dp)) }
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(50)).background(PlayerCream).clickable(onClick = onOptions),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.MoreVert, contentDescription = "Más", tint = PlayerCreamInk, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}
