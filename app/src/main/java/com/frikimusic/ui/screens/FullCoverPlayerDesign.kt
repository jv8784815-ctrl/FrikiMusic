/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import com.frikimusic.ui.theme.PlayerBackgroundDark

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.R
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.ui.components.ArtworkMeshBackdrop
import com.frikimusic.ui.components.ThinSlider
import com.frikimusic.ui.components.rememberArtworkMesh
import com.frikimusic.ui.haptics.Haptic
import com.frikimusic.ui.haptics.rememberHaptics
import com.frikimusic.ui.icons.FrikiMusicIcons
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.PlayerViewModel
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val HERO_FADE_FRACTION = 0.42f
private val PLAYER_GUTTER = 30.dp
private val BOTTOM_ACTION_SIZE = 44.dp
private val PILL_SEGMENT_WIDTH = 54.dp

@Composable
internal fun FullCoverPlayerDesign(
    song: Song,
    viewModel: PlayerViewModel,
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    progress: Long,
    duration: Long,
    isLiked: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onOptionsClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onQueueClick: () -> Unit,
    onOutputClick: () -> Unit,
    onTimerClick: () -> Unit,
    onLyricsClick: () -> Unit,
) {
    val context = LocalContext.current
    val appearance = LocalAppearanceSettings.current
    val haptics = rememberHaptics()
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(800),
        label = "fullCoverAccent"
    )
    val scrim = lerp(accent, Color(0xFF0B0A10), 0.72f)

    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val currentLyricIndex by viewModel.currentLyricIndex.collectAsStateWithLifecycle()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val audioFormatInfo by viewModel.audioFormatInfo.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()

    val mesh = rememberArtworkMesh(song.thumbnailUrl)

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(pendingSeekMs) {
        if (pendingSeekMs != null) {
            delay(1200)
            pendingSeekMs = null
        }
    }
    LaunchedEffect(progress) {
        val target = pendingSeekMs
        if (target != null && kotlin.math.abs(progress - target) < 1500L) pendingSeekMs = null
    }

    val drag = dragFraction
    val pending = pendingSeekMs
    val shownMs = when {
        drag != null -> (duration * drag).roundToLong()
        pending != null -> pending
        else -> progress
    }
    val fraction = if (duration > 0L) (shownMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var volumeDragging by remember { mutableStateOf(false) }
    var outputName by remember { mutableStateOf("Este teléfono") }
    LaunchedEffect(Unit) {
        while (true) {
            if (!volumeDragging) {
                volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
            }
            val device = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            outputName = device?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Este teléfono"
            delay(1000)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayerBackgroundDark)
    ) {
        val heroHeight = minOf(maxWidth, maxHeight * 0.46f)

        ArtworkMeshBackdrop(mesh = mesh, seam = heroHeight)

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(heroHeight)
                .reportPlayerArtwork()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height * (1f - HERO_FADE_FRACTION),
                            endY = size.height,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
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

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(110.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .height(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .width(38.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.32f))
            )
            Text(
                text = "Reproduciendo desde ${song.album?.takeIf { it.isNotBlank() } ?: "la cola"}",
                style = MaterialTheme.typography.labelSmall.copy(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.55f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f,
                    ),
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = PLAYER_GUTTER)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = PLAYER_GUTTER),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(heroHeight + 6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    key(song.id) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee()
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.W500,
                            ),
                            color = Color.White.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                CircleGlyph(
                    icon = if (isLiked) FrikiMusicIcons.HeartFilled else FrikiMusicIcons.Heart,
                    description = if (isLiked) "Quitar de favoritos" else "Añadir a favoritos",
                    active = isLiked,
                    onClick = onToggleLike,
                    haptic = if (isLiked) Haptic.ToggleOff else Haptic.ToggleOn,
                )
                Spacer(Modifier.width(8.dp))
                CircleGlyph(
                    icon = Icons.Rounded.MoreHoriz,
                    description = "Más opciones",
                    onClick = onOptionsClick,
                )
            }

            CurrentLyricLine(
                lyricsAvailable = lyrics.isNotEmpty(),
                isLoading = isLoadingLyrics,
                index = currentLyricIndex,
                text = lyrics.getOrNull(currentLyricIndex)
                    ?.takeIf { !it.isInstrumental }
                    ?.text
                    ?.takeIf { it.isNotBlank() },
                onClick = onLyricsClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )

            ThinSlider(
                value = fraction,
                onValueChange = { dragFraction = it },
                onValueChangeFinished = {
                    val target = dragFraction?.let { (duration * it).roundToLong() }
                    dragFraction = null
                    if (target != null && duration > 0L) {
                        haptics.play(Haptic.Select)
                        pendingSeekMs = target
                        onSeek(target)
                    }
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = coverTime(shownMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                    Text(
                        text = "-" + coverTime((duration - shownMs).coerceAtLeast(0L)),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
                val qualityBadge = audioQuality
                if (com.frikimusic.ui.components.LocalCrossfadeActive.current) {
                    com.frikimusic.ui.components.MixingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                } else if (appearance.showCodecOnPlayer && qualityBadge != null) {
                    com.frikimusic.ui.components.AudioQualityBadge(
                        qualityBadge,
                        Modifier.align(Alignment.Center),
                        compact = true,
                    )
                } else if (appearance.showCodecOnPlayer && !audioFormatInfo.isNullOrBlank()) {
                    Text(
                        text = audioFormatInfo.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 48.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransportGlyph(
                    icon = R.drawable.ic_bc_player_previous,
                    description = "Anterior",
                    size = 48.dp,
                    enabled = hasPrevious,
                    haptic = Haptic.SkipPrevious,
                    onClick = onSkipPrevious,
                )
                if (isLoadingPlayback) {
                    Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                } else {
                    TransportGlyph(
                        icon = if (isPlaying) R.drawable.ic_bc_player_pause else R.drawable.ic_bc_player_play,
                        description = if (isPlaying) "Pausar" else "Reproducir",
                        size = 72.dp,
                        touchSize = 100.dp,
                        haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                        onClick = onPlayPause,
                    )
                }
                TransportGlyph(
                    icon = R.drawable.ic_bc_player_next,
                    description = "Siguiente",
                    size = 48.dp,
                    enabled = hasNext,
                    haptic = Haptic.SkipNext,
                    onClick = onSkipNext,
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                ThinSlider(
                    value = volume,
                    onValueChange = {
                        volumeDragging = true
                        volume = it
                        audioManager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            (it * maxVolume).roundToInt(),
                            0,
                        )
                    },
                    onValueChangeFinished = { volumeDragging = false },
                    idleHeight = 6.dp,
                    activeHeight = 10.dp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomGlyph(
                    icon = FrikiMusicIcons.LyricsQuote,
                    description = if (showLyrics) "Cerrar letra" else "Abrir letra",
                    highlighted = showLyrics,
                    onClick = onLyricsClick,
                )
                Row(
                    modifier = Modifier
                        .height(BOTTOM_ACTION_SIZE)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillSegment(
                        icon = Icons.Rounded.Headphones,
                        iconSize = 23.dp,
                        description = "Salida de audio",
                        onClick = onOutputClick,
                    )
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(Color.White.copy(alpha = 0.20f))
                    )
                    PillSegment(
                        icon = Icons.Outlined.Timer,
                        iconSize = 22.dp,
                        description = "Temporizador",
                        onClick = onTimerClick,
                    )
                }
                BottomGlyph(
                    icon = FrikiMusicIcons.Queue,
                    description = "A continuación",
                    highlighted = false,
                    onClick = onQueueClick,
                )
            }

            Text(
                text = outputName,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .clickable(onClick = onOutputClick)
                    .padding(top = 4.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun CurrentLyricLine(
    lyricsAvailable: Boolean,
    isLoading: Boolean,
    index: Int,
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when {
        text != null -> text
        lyricsAvailable -> ""
        isLoading -> "Buscando letra…"
        else -> "Letra no disponible"
    }
    val dim = text == null && !lyricsAvailable
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        if (text == null && lyricsAvailable) {
            Icon(
                imageVector = FrikiMusicIcons.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        AnimatedContent(
            targetState = index to label,
            transitionSpec = {
                (fadeIn(tween(340)) + slideInVertically(tween(340)) { (it * 0.35f).toInt() })
                    .togetherWith(
                        fadeOut(tween(340)) + slideOutVertically(tween(340)) { -(it * 0.35f).toInt() }
                    )
                    .using(SizeTransform(clip = false))
            },
            label = "currentLyricTransition",
            modifier = Modifier.weight(1f, fill = false),
        ) { (_, shown) ->
            Text(
                text = shown,
                style = MaterialTheme.typography.titleMedium,
                color = if (dim) Color.White.copy(alpha = 0.5f) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (lyricsAvailable) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = FrikiMusicIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun CircleGlyph(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    haptic: Haptic = Haptic.Tap,
) {
    val haptics = rememberHaptics()
    val discAlpha by animateFloatAsState(
        targetValue = if (active) 0.34f else 0.18f,
        label = "glyphDisc",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = discAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = icon,
            animationSpec = tween(durationMillis = 180),
            label = "playerGlyph",
        ) { glyph ->
            Icon(
                imageVector = glyph,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun TransportGlyph(
    icon: Int,
    description: String,
    size: Dp,
    onClick: () -> Unit,
    touchSize: Dp = size,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
) {
    val haptics = rememberHaptics()
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.3f,
        label = "transportAlpha",
    )
    Box(
        modifier = Modifier
            .size(touchSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
            ) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun BottomGlyph(
    icon: ImageVector,
    description: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .size(BOTTOM_ACTION_SIZE)
            .clip(CircleShape)
            .background(if (highlighted) Color.White.copy(alpha = 0.20f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Tap)
                onClick()
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (highlighted) 1f else 0.75f),
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun PillSegment(
    icon: ImageVector,
    iconSize: Dp,
    description: String,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .width(PILL_SEGMENT_WIDTH)
            .height(BOTTOM_ACTION_SIZE)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Tap)
                onClick()
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(iconSize),
        )
    }
}

private fun coverTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
