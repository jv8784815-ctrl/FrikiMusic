/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.material3.MaterialTheme

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.StyledPlaybackSlider
import com.frikimusic.ui.theme.AodStyle
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.PlayerSliderStyle
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.PlayerViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private data class AodState(
    val song: Song?,
    val isPlaying: Boolean,
    val progress: Long,
    val duration: Long,
    val currentLyric: String?,
    val sliderStyle: PlayerSliderStyle,
    val accentColor: Color,
    val onSeek: (Float) -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
)

@Composable
fun AlwaysOnDisplayScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity

    DisposableEffect(Unit) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val song by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val currentLyricIndex by viewModel.currentLyricIndex.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current

    val fallbackColor = MaterialTheme.colorScheme.primary
    val rawAccentColor by rememberArtworkAccentColor(song?.thumbnailUrl, fallbackColor)
    val accentColor by androidx.compose.animation.animateColorAsState(
        targetValue = rawAccentColor,
        animationSpec = tween(700),
        label = "aodAccentColor",
    )

    val currentLyric = lyrics.getOrNull(currentLyricIndex)?.text?.takeIf { it.isNotBlank() }

    val state = AodState(
        song = song,
        isPlaying = isPlaying,
        progress = progress,
        duration = duration,
        currentLyric = currentLyric,
        sliderStyle = appearance.playerSliderStyle,
        accentColor = accentColor,
        onSeek = { fraction -> viewModel.seekTo((fraction * duration).toLong()) },
        onTogglePlayPause = viewModel::togglePlayPause,
        onNext = viewModel::playNext,
        onPrevious = viewModel::playPrevious,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onBack),
    ) {
        when (appearance.aodStyle) {
            AodStyle.CLASSIC -> AodClassic(state)
            AodStyle.BACKGROUND -> AodBackground(state)
            AodStyle.MINIMAL -> AodMinimal(state)
            AodStyle.LARGE -> AodLarge(state)
            AodStyle.SPOTLIGHT -> AodSpotlight(state)
        }
    }
}

@Composable
private fun AodTitleArtist(
    song: Song?,
    color: Color,
    titleSize: androidx.compose.ui.unit.TextUnit = 22.sp,
    artistSize: androidx.compose.ui.unit.TextUnit = 15.sp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = song?.title.orEmpty(),
            color = color,
            fontSize = titleSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(),
        )
        Text(
            text = song?.artist.orEmpty(),
            color = color.copy(alpha = 0.7f),
            fontSize = artistSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AodLyricLine(text: String?, color: Color = Color.White) {
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(tween(300)),
        exit = fadeOut(tween(300)),
    ) {
        Text(
            text = text.orEmpty(),
            color = color.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
private fun AodControls(
    state: AodState,
    tint: Color = Color.White,
    playPauseSize: androidx.compose.ui.unit.Dp = 72.dp,
    sideSize: androidx.compose.ui.unit.Dp = 48.dp,
    spacing: androidx.compose.ui.unit.Dp = 28.dp,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = state.onPrevious, modifier = Modifier.size(sideSize)) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Anterior",
                tint = tint,
                modifier = Modifier.size(sideSize * 0.66f),
            )
        }
        IconButton(
            onClick = state.onTogglePlayPause,
            modifier = Modifier
                .size(playPauseSize)
                .clip(CircleShape)
                .background(tint),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                tint = Color.Black,
                modifier = Modifier.size(playPauseSize * 0.5f),
            )
        }
        IconButton(onClick = state.onNext, modifier = Modifier.size(sideSize)) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Siguiente",
                tint = tint,
                modifier = Modifier.size(sideSize * 0.66f),
            )
        }
    }
}

@Composable
private fun AodSlider(state: AodState, activeColor: Color = Color.White) {
    val sliderValue = if (state.duration > 0L) {
        (state.progress.toFloat() / state.duration.toFloat()).coerceIn(0f, 1f)
    } else 0f
    StyledPlaybackSlider(
        style = state.sliderStyle,
        value = sliderValue,
        onValueChange = state.onSeek,
        activeColor = activeColor,
        inactiveColor = activeColor.copy(alpha = 0.24f),
        isPlaying = state.isPlaying,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AodBackground(state: AodState) {
    Box(modifier = Modifier.fillMaxSize()) {
        state.song?.let { current ->
            AsyncImage(
                model = current.thumbnailUrl.artworkAtSize(384),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(60.dp)
                    .alpha(0.55f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            state.accentColor.copy(alpha = 0.35f),
                            Color.Black.copy(alpha = 0.75f),
                            Color.Black,
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(1.dp))

            AsyncImage(
                model = state.song?.thumbnailUrl?.artworkAtSize(768),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(28.dp)),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                AodTitleArtist(state.song, Color.White)
                AodLyricLine(state.currentLyric)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AodSlider(state)
                AodControls(state)
            }
        }
    }
}

@Composable
private fun AodClassic(state: AodState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(modifier = Modifier.height(1.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            AsyncImage(
                model = state.song?.thumbnailUrl?.artworkAtSize(768),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            AodTitleArtist(state.song, Color.White)
            AodLyricLine(state.currentLyric)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AodSlider(state)
            AodControls(state, playPauseSize = 64.dp, sideSize = 44.dp)
        }
    }
}

@Composable
private fun AodMinimal(state: AodState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(modifier = Modifier.height(1.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = state.song?.thumbnailUrl?.artworkAtSize(256),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            AodTitleArtist(state.song, Color.White.copy(alpha = 0.9f), titleSize = 17.sp, artistSize = 13.sp)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AodSlider(state, activeColor = Color.White.copy(alpha = 0.8f))
            IconButton(
                onClick = state.onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun AodLarge(state: AodState) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(56.dp))

        AsyncImage(
            model = state.song?.thumbnailUrl?.artworkAtSize(768),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(top = 28.dp, bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AodTitleArtist(state.song, Color.White)
            AodLyricLine(state.currentLyric)
            AodSlider(state)
            AodControls(state)
        }
    }
}

@Composable
private fun AodSpotlight(state: AodState) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            state.accentColor.copy(alpha = 0.55f),
                            state.accentColor.copy(alpha = 0.12f),
                            Color.Black,
                        ),
                        center = Offset(this@BoxWithConstraints.constraints.maxWidth / 2f, 0f),
                        radius = this@BoxWithConstraints.constraints.maxWidth.toFloat() * 1.1f,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(1.dp))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .blur(50.dp)
                        .background(state.accentColor.copy(alpha = 0.45f), CircleShape),
                )
                AsyncImage(
                    model = state.song?.thumbnailUrl?.artworkAtSize(768),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(26.dp)),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                AodTitleArtist(state.song, Color.White)
                AodLyricLine(state.currentLyric)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AodSlider(state)
                AodControls(state)
            }
        }
    }
}
