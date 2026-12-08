package com.frikimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
    modifier: Modifier = Modifier,
) {
    val foregroundColor = Color.White
    var sliderPosition by remember(song.id) { mutableStateOf<Long?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    BackHandler(onBack = onBack)

    Box(modifier = modifier.fillMaxSize()) {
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
                        progress = progress,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        accentColor = accentColor,
                        onRetry = onRetry,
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
            } else {
                LyricsView(
                    song = song,
                    lyrics = lyrics,
                    currentIndex = currentIndex,
                    progress = progress,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    accentColor = accentColor,
                    onRetry = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                )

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
    val backgroundBrush = remember(accentColor) {
        Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = 0.55f),
                Color(0xFF14141A).copy(alpha = 0.88f),
                Color.Black.copy(alpha = 0.97f),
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
            .background(Color.Black),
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
                    .scale(1.15f)
                    .blur(50.dp)
                    .alpha(0.6f),
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(backgroundBrush))
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f)))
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
