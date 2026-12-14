/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frikimusic.player.RepeatMode
import com.frikimusic.ui.theme.LikeRed
import com.frikimusic.ui.theme.PlayerCream
import com.frikimusic.ui.theme.PlayerCreamInk
import com.frikimusic.ui.theme.PlayerDesign

@Composable
internal fun FrikiPlayerControls(
    design: PlayerDesign,
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    isLiked: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
) {
    when (design) {
        PlayerDesign.MINIMALISTA -> MinimalTransportRow(
            isPlaying, isLoadingPlayback, hasNext, hasPrevious, isShuffled, repeatMode,
            onTogglePlay, onNext, onPrevious, onToggleShuffle, onToggleRepeat
        )
        PlayerDesign.CINEMATICO -> CinematicTransportRow(
            isPlaying, isLoadingPlayback, hasNext, hasPrevious, isShuffled, repeatMode,
            onTogglePlay, onNext, onPrevious, onToggleShuffle, onToggleRepeat
        )
        PlayerDesign.RETRO, PlayerDesign.COMPACTO -> ClassicTransportRow(
            isPlaying, isLoadingPlayback, hasNext, hasPrevious, repeatMode, isLiked,
            onTogglePlay, onNext, onPrevious, onToggleRepeat, onToggleLike
        )
        PlayerDesign.EXPRESIVO -> ExpressiveTransportRow(
            isPlaying, isLoadingPlayback, hasNext, hasPrevious, isShuffled, repeatMode,
            onTogglePlay, onNext, onPrevious, onToggleShuffle, onToggleRepeat
        )
        else -> ModernTransportRow(
            isPlaying, isLoadingPlayback, hasNext, hasPrevious, onTogglePlay, onNext, onPrevious
        )
    }
}

@Composable
private fun MinimalTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TransportButton(
            Icons.Default.Shuffle,
            if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
            Color.White.copy(alpha = if (isShuffled) 1f else 0.4f),
            22.dp,
            Modifier.size(40.dp),
            RoundedCornerShape(10.dp),
            onShuffle
        )
        TransportButton(
            Icons.Default.SkipPrevious, "Anterior",
            Color.White.copy(alpha = if (hasPrevious) 0.9f else 0.4f), 26.dp,
            Modifier.size(52.dp), RoundedCornerShape(14.dp), onPrevious,
            enabled = hasPrevious, background = Color.White.copy(alpha = 0.08f)
        )
        MainTransportButton(
            isPlaying, isLoading, onPlay, Modifier.size(70.dp), CircleShape,
            Color.White, Color.Black, 34.dp, 30.dp
        )
        TransportButton(
            Icons.Default.SkipNext, "Siguiente",
            Color.White.copy(alpha = if (hasNext) 0.9f else 0.4f), 26.dp,
            Modifier.size(52.dp), RoundedCornerShape(14.dp), onNext,
            enabled = hasNext, background = Color.White.copy(alpha = 0.08f)
        )
        TransportButton(
            repeatIcon(repeatMode), repeatDescription(repeatMode),
            Color.White.copy(alpha = if (repeatMode == RepeatMode.OFF) 0.4f else 1f), 22.dp,
            Modifier.size(40.dp), RoundedCornerShape(10.dp), onRepeat
        )
    }
}

@Composable
private fun ModernTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val playHeight = maxWidth / 6f
        val playWidth = playHeight * 1.6f
        val sideHeight = playHeight * 0.8f
        val sideWidth = sideHeight * 1.3f

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                Icons.Default.SkipPrevious, "Anterior", Color.Black, 32.dp,
                Modifier.size(sideWidth, sideHeight), RoundedCornerShape(32.dp), onPrevious,
                enabled = hasPrevious, background = Color.White
            )
            Spacer(Modifier.width(16.dp))
            MainTransportButton(
                isPlaying, isLoading, onPlay, Modifier.size(playWidth, playHeight),
                RoundedCornerShape(32.dp), Color.White, Color.Black, 34.dp, 30.dp
            )
            Spacer(Modifier.width(16.dp))
            TransportButton(
                Icons.Default.SkipNext, "Siguiente", Color.Black, 32.dp,
                Modifier.size(sideWidth, sideHeight), RoundedCornerShape(32.dp), onNext,
                enabled = hasNext, background = Color.White
            )
        }
    }
}

@Composable
private fun CinematicTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
) {
    val centerCorner by animateDpAsState(
        if (isPlaying) 28.dp else 44.dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "frikiCenterCorner"
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val centerSize = 88.dp
        val sideWidth = (maxWidth - centerSize - 40.dp) / 2f
        val scale = (((sideWidth - 12.dp) / 102.dp).coerceIn(0.6f, 1f))
        val wideSize = 56.dp * scale
        val narrowSize = 46.dp * scale
        val iconWide = 28.dp * scale
        val iconNarrow = 22.dp * scale
        val spacing = 12.dp * scale

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TransportButton(
                    Icons.Default.Shuffle,
                    if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                    Color.White.copy(alpha = if (isShuffled) 1f else 0.6f), iconNarrow,
                    Modifier.size(narrowSize), RoundedCornerShape(16.dp * scale), onShuffle,
                    background = Color.White.copy(alpha = if (isShuffled) 0.2f else 0.08f)
                )
                Spacer(Modifier.width(spacing))
                TransportButton(
                    Icons.Default.SkipPrevious, "Anterior",
                    Color.White.copy(alpha = if (hasPrevious) 1f else 0.4f), iconWide,
                    Modifier.size(wideSize), RoundedCornerShape(18.dp * scale), onPrevious,
                    enabled = hasPrevious, background = Color.White.copy(alpha = 0.15f)
                )
            }

            MainTransportButton(
                isPlaying, isLoading, onPlay,
                Modifier.padding(horizontal = 20.dp).size(centerSize),
                RoundedCornerShape(centerCorner), PlayerCream, PlayerCreamInk, 44.dp, 40.dp
            )

            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TransportButton(
                    Icons.Default.SkipNext, "Siguiente",
                    Color.White.copy(alpha = if (hasNext) 1f else 0.4f), iconWide,
                    Modifier.size(wideSize), RoundedCornerShape(18.dp * scale), onNext,
                    enabled = hasNext, background = Color.White.copy(alpha = 0.15f)
                )
                Spacer(Modifier.width(spacing))
                TransportButton(
                    repeatIcon(repeatMode), repeatDescription(repeatMode),
                    Color.White.copy(alpha = if (repeatMode == RepeatMode.OFF) 0.6f else 1f), iconNarrow,
                    Modifier.size(narrowSize), RoundedCornerShape(16.dp * scale), onRepeat,
                    background = Color.White.copy(alpha = if (repeatMode == RepeatMode.OFF) 0.08f else 0.2f)
                )
            }
        }
    }
}

@Composable
private fun ExpressiveTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isShuffled: Boolean,
    repeatMode: RepeatMode,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.08f)).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                Icons.Default.SkipPrevious, "Anterior",
                Color.White.copy(alpha = if (hasPrevious) 1f else 0.4f), 28.dp,
                Modifier.weight(1f).height(56.dp),
                RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                onPrevious, enabled = hasPrevious, background = Color.White.copy(alpha = 0.14f)
            )
            Spacer(Modifier.width(6.dp))
            MainTransportButton(
                isPlaying, isLoading, onPlay, Modifier.size(88.dp, 80.dp),
                RoundedCornerShape(28.dp), Color.White, Color.Black, 44.dp, 36.dp
            )
            Spacer(Modifier.width(6.dp))
            TransportButton(
                Icons.Default.SkipNext, "Siguiente",
                Color.White.copy(alpha = if (hasNext) 1f else 0.4f), 28.dp,
                Modifier.weight(1f).height(56.dp),
                RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                onNext, enabled = hasNext, background = Color.White.copy(alpha = 0.14f)
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            TransportButton(
                Icons.Default.Shuffle,
                if (isShuffled) "Aleatorio activado" else "Aleatorio desactivado",
                if (isShuffled) LikeRed else Color.White.copy(alpha = 0.5f), 20.dp,
                Modifier.size(40.dp), CircleShape, onShuffle,
                background = if (isShuffled) LikeRed.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
            )
            Spacer(Modifier.width(16.dp))
            TransportButton(
                repeatIcon(repeatMode), repeatDescription(repeatMode),
                if (repeatMode != RepeatMode.OFF) LikeRed else Color.White.copy(alpha = 0.5f), 20.dp,
                Modifier.size(40.dp), CircleShape, onRepeat,
                background = if (repeatMode != RepeatMode.OFF) LikeRed.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
            )
        }
    }
}

@Composable
private fun ClassicTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    repeatMode: RepeatMode,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRepeat: () -> Unit,
    onLike: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TransportButton(
                repeatIcon(repeatMode), repeatDescription(repeatMode),
                Color.White.copy(alpha = if (repeatMode == RepeatMode.OFF) 0.5f else 1f), 26.dp,
                Modifier.size(48.dp), CircleShape, onRepeat
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TransportButton(
                Icons.Default.SkipPrevious, "Anterior",
                Color.White.copy(alpha = if (hasPrevious) 1f else 0.4f), 28.dp,
                Modifier.size(48.dp), CircleShape, onPrevious, enabled = hasPrevious
            )
        }
        MainTransportButton(
            isPlaying, isLoading, onPlay, Modifier.size(72.dp), CircleShape,
            Color.White, Color.Black, 32.dp, 28.dp
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TransportButton(
                Icons.Default.SkipNext, "Siguiente",
                Color.White.copy(alpha = if (hasNext) 1f else 0.4f), 28.dp,
                Modifier.size(48.dp), CircleShape, onNext, enabled = hasNext
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TransportButton(
                if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                "Me gusta", if (isLiked) LikeRed else Color.White, 26.dp,
                Modifier.size(48.dp), CircleShape, onLike
            )
        }
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier,
    shape: Shape,
    onClick: () -> Unit,
    enabled: Boolean = true,
    background: Color = Color.Transparent,
) {
    Box(
        modifier = modifier.clip(shape).background(background).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun MainTransportButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    shape: Shape,
    background: Color,
    foreground: Color,
    iconSize: Dp,
    progressSize: Dp,
) {
    Box(
        modifier = modifier.clip(shape).background(background).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(progressSize),
                color = foreground,
                strokeWidth = 2.5.dp
            )
        } else {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                tint = foreground,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private fun repeatIcon(mode: RepeatMode): ImageVector =
    if (mode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat

private fun repeatDescription(mode: RepeatMode): String = when (mode) {
    RepeatMode.OFF -> "Repetir desactivado"
    RepeatMode.ALL -> "Repetir todas"
    RepeatMode.ONE -> "Repetir una"
}
