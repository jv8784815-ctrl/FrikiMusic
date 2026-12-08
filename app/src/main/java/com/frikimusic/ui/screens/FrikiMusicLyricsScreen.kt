package com.frikimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.frikimusic.ui.theme.toneFor
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.ui.components.StyledPlaybackSlider
import com.frikimusic.ui.theme.LocalAppearanceSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrikiMusicLyricsScreen(
    song: Song,
    lyrics: List<LyricsLine>,
    currentIndex: Int,
    progress: Long,
    duration: Long,
    isPlaying: Boolean,
    isLoading: Boolean,
    lyricsSource: String?,
    hasNext: Boolean,
    hasPrevious: Boolean,
    accentColor: Color,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onRetry: () -> Unit,
    onShareLyrics: () -> Unit,
    lyricsOffsetMs: Long = 0L,
    onLyricsOffsetChange: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val foregroundColor = Color.White
    var sliderPosition by remember(song.id) { mutableStateOf<Long?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showOffsetEditor by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var wasHiddenOnLastTouch by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    BackHandler(onBack = onBack)

    // Tras unos segundos sin tocar la pantalla se esconden los controles y quedan solo las letras.
    val isDraggingSlider = sliderPosition != null
    LaunchedEffect(interactionTick, isDraggingSlider, showMoreMenu, showOffsetEditor) {
        controlsVisible = true
        if (isDraggingSlider || showMoreMenu || showOffsetEditor) return@LaunchedEffect
        delay(CONTROLS_AUTO_HIDE_MS)
        controlsVisible = false
    }
    val seekWithOffset = rememberUpdatedState(lyricsOffsetMs)

    val onLineClick: (LyricsLine) -> Unit = { line ->
        // El primer toque con los controles ocultos solo los vuelve a mostrar.
        if (!wasHiddenOnLastTouch) {
            onSeek((line.timeMs - seekWithOffset.value).coerceAtLeast(0L))
        }
    }
    val lyricsProgress = progress + lyricsOffsetMs

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    wasHiddenOnLastTouch = !controlsVisible
                    interactionTick++
                }
            },
    ) {
        FrikiMusicLyricsBackground(song = song, accentColor = accentColor)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .semantics { contentDescription = "Cerrar letras" }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onBack,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(foregroundColor.copy(alpha = 0.32f)),
                )
            }

            FrikiMusicLyricsHeader(
                song = song,
                foregroundColor = foregroundColor,
                onCloseClick = onBack,
                onMoreClick = { showMoreMenu = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LyricsView(
                        song = song,
                        lyrics = lyrics,
                        currentIndex = currentIndex,
                        progress = lyricsProgress,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        accentColor = accentColor,
                        onRetry = onRetry,
                        onLineClick = onLineClick,
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .padding(end = 32.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .widthIn(max = 420.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (showOffsetEditor) {
                            LyricsOffsetEditor(
                                offsetMs = lyricsOffsetMs,
                                onOffsetChange = onLyricsOffsetChange,
                                onClose = { showOffsetEditor = false },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn(tween(250)) + expandVertically(tween(300)),
                            exit = fadeOut(tween(250)) + shrinkVertically(tween(300)),
                        ) {
                        FrikiMusicLyricsControls(
                            progress = progress,
                            duration = duration,
                            sliderPosition = sliderPosition,
                            isPlaying = isPlaying,
                            isLoading = isLoading && lyrics.isEmpty(),
                            volume = volume,
                            hasNext = hasNext,
                            hasPrevious = hasPrevious,
                            foregroundColor = foregroundColor,
                            onPositionChange = { sliderPosition = it },
                            onPositionChangeFinished = {
                                sliderPosition?.let(onSeek)
                                sliderPosition = null
                            },
                            onVolumeChange = onVolumeChange,
                            onPreviousClick = onPrevious,
                            onPlayPauseClick = onPlayPause,
                            onNextClick = onNext,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        }
                    }
                }
            } else {
                LyricsView(
                    song = song,
                    lyrics = lyrics,
                    currentIndex = currentIndex,
                    progress = lyricsProgress,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    accentColor = accentColor,
                    onRetry = onRetry,
                    onLineClick = onLineClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                )

                if (showOffsetEditor) {
                    LyricsOffsetEditor(
                        offsetMs = lyricsOffsetMs,
                        onOffsetChange = onLyricsOffsetChange,
                        onClose = { showOffsetEditor = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    )
                } else AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(tween(250)) + expandVertically(tween(300)),
                    exit = fadeOut(tween(250)) + shrinkVertically(tween(300)),
                ) {
                    FrikiMusicLyricsControls(
                        progress = progress,
                        duration = duration,
                        sliderPosition = sliderPosition,
                        isPlaying = isPlaying,
                        isLoading = isLoading && lyrics.isEmpty(),
                        volume = volume,
                        hasNext = hasNext,
                        hasPrevious = hasPrevious,
                        foregroundColor = foregroundColor,
                        onPositionChange = { sliderPosition = it },
                        onPositionChangeFinished = {
                            sliderPosition?.let(onSeek)
                            sliderPosition = null
                        },
                        onVolumeChange = onVolumeChange,
                        onPreviousClick = onPrevious,
                        onPlayPauseClick = onPlayPause,
                        onNextClick = onNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }

    if (showMoreMenu) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showMoreMenu = false },
            sheetState = sheetState,
        ) {
            FrikiMusicLyricsMenu(
                lyricsSource = lyricsSource,
                hasLyrics = lyrics.isNotEmpty(),
                onRetry = {
                    showMoreMenu = false
                    onRetry()
                },
                onShare = {
                    showMoreMenu = false
                    onShareLyrics()
                },
                offsetMs = lyricsOffsetMs,
                onAdjustSync = {
                    showMoreMenu = false
                    showOffsetEditor = true
                },
                onDismiss = { showMoreMenu = false },
            )
        }
    }
}

@Composable
private fun FrikiMusicLyricsBackground(
    song: Song,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    // Degradado vertical: arriba el color de la carátula, luminoso y saturado; abajo casi negro
    // pero con el mismo matiz (en vez de negro plano).
    val backgroundBrush = remember(accentColor) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to accentColor.toneFor(0.58f, maxSaturation = 0.55f).copy(alpha = 0.92f),
                0.30f to accentColor.toneFor(0.36f, maxSaturation = 0.55f).copy(alpha = 0.90f),
                0.62f to accentColor.toneFor(0.12f, maxSaturation = 0.45f).copy(alpha = 0.96f),
                1.00f to accentColor.toneFor(0.04f, maxSaturation = 0.40f),
            ),
        )
    }
    val context = LocalContext.current
    val artworkModel = remember(song.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(song.thumbnailUrl.highQualityArtwork())
            .allowHardware(false)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(accentColor.toneFor(0.04f, maxSaturation = 0.40f)),
    ) {
        AnimatedContent(
            targetState = song.thumbnailUrl,
            transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(500)) },
            label = "frikimusic-lyrics-bg",
        ) {
            AsyncImage(
                model = artworkModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.3f)
                    .blur(70.dp)
                    .alpha(0.38f),
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(backgroundBrush))
    }
}

@Composable
private fun FrikiMusicLyricsHeader(
    song: Song,
    foregroundColor: Color,
    onCloseClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(foregroundColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = song.thumbnailUrl.highQualityArtwork(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = foregroundColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = foregroundColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        FrikiMusicHeaderIconButton(
            icon = Icons.Default.Close,
            contentDescription = "Cerrar",
            foregroundColor = foregroundColor,
            onClick = onCloseClick,
        )
        Spacer(modifier = Modifier.width(4.dp))
        FrikiMusicHeaderIconButton(
            icon = Icons.Default.MoreHoriz,
            contentDescription = "Más opciones",
            foregroundColor = foregroundColor,
            onClick = onMoreClick,
        )
    }
}

@Composable
private fun FrikiMusicHeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    foregroundColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(foregroundColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = foregroundColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun FrikiMusicLyricsControls(
    progress: Long,
    duration: Long,
    sliderPosition: Long?,
    isPlaying: Boolean,
    isLoading: Boolean,
    volume: Float,
    hasNext: Boolean,
    hasPrevious: Boolean,
    foregroundColor: Color,
    onPositionChange: (Long) -> Unit,
    onPositionChangeFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasDuration = duration > 0L
    val safeDuration = if (hasDuration) duration else 1L
    val currentPosition = (sliderPosition ?: progress).coerceIn(0L, safeDuration)
    val sliderStyle = LocalAppearanceSettings.current.playerSliderStyle

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        StyledPlaybackSlider(
            style = sliderStyle,
            value = if (hasDuration) currentPosition.toFloat() / safeDuration.toFloat() else 0f,
            onValueChange = { onPositionChange((it * safeDuration).toLong()) },
            onValueChangeFinished = onPositionChangeFinished,
            activeColor = foregroundColor.copy(alpha = 0.94f),
            inactiveColor = foregroundColor.copy(alpha = 0.28f),
            isPlaying = isPlaying,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = frikiMusicFormatTime(currentPosition),
                style = MaterialTheme.typography.labelMedium,
                color = foregroundColor.copy(alpha = 0.54f),
            )
            Text(
                text = if (hasDuration) "-${frikiMusicFormatTime((safeDuration - currentPosition).coerceAtLeast(0L))}" else "",
                style = MaterialTheme.typography.labelMedium,
                color = foregroundColor.copy(alpha = 0.54f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreviousClick, enabled = hasPrevious, modifier = Modifier.size(60.dp)) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = if (hasPrevious) foregroundColor else foregroundColor.copy(alpha = 0.35f),
                    modifier = Modifier.size(38.dp),
                )
            }
            IconButton(onClick = onPlayPauseClick, modifier = Modifier.size(72.dp)) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp), color = foregroundColor)
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        tint = foregroundColor,
                        modifier = Modifier.size(50.dp),
                    )
                }
            }
            IconButton(onClick = onNextClick, enabled = hasNext, modifier = Modifier.size(60.dp)) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Siguiente",
                    tint = if (hasNext) foregroundColor else foregroundColor.copy(alpha = 0.35f),
                    modifier = Modifier.size(38.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.VolumeDown,
                contentDescription = "Volumen mínimo",
                tint = foregroundColor.copy(alpha = 0.66f),
                modifier = Modifier.size(17.dp),
            )
            Slider(
                value = volume.coerceIn(0f, 1f),
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(
                    thumbColor = foregroundColor,
                    activeTrackColor = foregroundColor.copy(alpha = 0.88f),
                    inactiveTrackColor = foregroundColor.copy(alpha = 0.24f),
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            )
            Icon(
                imageVector = Icons.Default.VolumeUp,
                contentDescription = "Volumen máximo",
                tint = foregroundColor.copy(alpha = 0.66f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun FrikiMusicLyricsMenu(
    lyricsSource: String?,
    hasLyrics: Boolean,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    offsetMs: Long,
    onAdjustSync: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(
            text = "Letras",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (lyricsSource != null) {
            Text(
                text = "Fuente: $lyricsSource",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        FrikiMusicMenuItem(
            icon = Icons.Default.Refresh,
            label = "Volver a buscar letras",
            onClick = onRetry,
        )
        if (hasLyrics) {
            FrikiMusicMenuItem(
                icon = Icons.Default.Tune,
                label = if (offsetMs == 0L) "Adelantar o atrasar letra" else "Adelantar o atrasar letra (${formatOffset(offsetMs)})",
                onClick = onAdjustSync,
            )
            FrikiMusicMenuItem(
                icon = Icons.Default.Share,
                label = "Compartir letra",
                onClick = onShare,
            )
        }
        FrikiMusicMenuItem(
            icon = Icons.Default.Close,
            label = "Cerrar",
            onClick = onDismiss,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun FrikiMusicMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.width(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun frikiMusicFormatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private const val CONTROLS_AUTO_HIDE_MS = 6_000L
private const val OFFSET_STEP_MS = 250L

private fun formatOffset(ms: Long): String {
    val sign = if (ms < 0) "-" else if (ms > 0) "+" else ""
    return "%s%.2f s".format(java.util.Locale.US, sign, kotlin.math.abs(ms) / 1000.0)
}

/** Barra para adelantar (+) o atrasar (−) la letra, con pulsación larga para repetir. */
@Composable
private fun LyricsOffsetEditor(
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOffset = rememberUpdatedState(offsetMs)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar ajuste", tint = Color.White)
        }
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .height(52.dp)
                .widthIn(min = 200.dp, max = 280.dp)
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(26.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OffsetRepeatButton(
                icon = Icons.Default.Remove,
                description = "Atrasar letra",
                onStep = { onOffsetChange(currentOffset.value - OFFSET_STEP_MS) },
            )
            Text(
                text = formatOffset(offsetMs).let { if (offsetMs == 0L) "0.00 s" else it },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onOffsetChange(0L) },
                    )
                    .semantics { contentDescription = "Tocar para restablecer" },
            )
            OffsetRepeatButton(
                icon = Icons.Default.Add,
                description = "Adelantar letra",
                onStep = { onOffsetChange(currentOffset.value + OFFSET_STEP_MS) },
            )
        }
    }
}

@Composable
private fun OffsetRepeatButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onStep: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val latestStep = rememberUpdatedState(onStep)
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        latestStep.value()
        delay(400)
        while (true) {
            latestStep.value()
            delay(90)
        }
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White)
    }
}
