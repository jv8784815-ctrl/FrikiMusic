/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.data.model.Song
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.delay

@Composable
internal fun LittlePlayerDesign(
    song: Song,
    isPlaying: Boolean,
    progress: Long,
    duration: Long,
    isLiked: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onToggleLike: () -> Unit,
    onQueueClick: () -> Unit,
    onOptionsClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(650),
        label = "littleAccent"
    )
    val background = lerp(accent, Color(0xFF0E0F14), 0.55f)
    val fillColor = lerp(accent, Color.White, 0.12f).copy(alpha = 0.40f)
    val textColor = Color.White

    val vertical = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE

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
        if (target != null && abs(progress - target) < 1500L) pendingSeekMs = null
    }

    val drag = dragFraction
    val pending = pendingSeekMs
    val shownMs = when {
        drag != null -> (duration * drag).roundToLong()
        pending != null -> pending
        else -> progress
    }
    val fraction = if (duration > 0L) (shownMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    val latestFraction by rememberUpdatedState(fraction)
    val latestDuration by rememberUpdatedState(duration)
    val latestHasNext by rememberUpdatedState(hasNext)
    val latestHasPrevious by rememberUpdatedState(hasPrevious)
    val latestSeek by rememberUpdatedState(onSeek)
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrevious by rememberUpdatedState(onSkipPrevious)

    val timeText = "${littleTime(shownMs)}/${littleTime(duration)}"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .pointerInput(vertical) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val length = if (vertical) size.height else size.width
                        val position = if (vertical) offset.y else offset.x
                        if (position < length / 2f) {
                            if (latestHasPrevious) latestSkipPrevious()
                        } else {
                            if (latestHasNext) latestSkipNext()
                        }
                    }
                )
            }
            .pointerInput(vertical) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val length = (if (vertical) size.height else size.width).toFloat()
                    val startAxis = if (vertical) down.position.y else down.position.x
                    val reach = (latestFraction * length).coerceAtLeast(24.dp.toPx())
                    if (latestDuration <= 0L || startAxis > reach) return@awaitEachGesture

                    var seeking = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!seeking && (change.position - down.position).getDistance() > slop) {
                            seeking = true
                        }
                        if (seeking) {
                            val axis = if (vertical) change.position.y else change.position.x
                            dragFraction = (axis / length).coerceIn(0f, 1f)
                            change.consume()
                        }
                    }
                    if (seeking) {
                        val target = dragFraction?.let { (latestDuration * it).roundToLong() }
                        dragFraction = null
                        if (target != null) {
                            pendingSeekMs = target
                            latestSeek(target)
                        }
                    }
                }
            }
    ) {
        com.frikimusic.ui.components.PlayerCanvasLayer(
            song = song,
            isPlaying = isPlaying,
            preferVertical = vertical,
            scrimAlpha = 0.42f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .then(
                    if (vertical) {
                        Modifier.fillMaxWidth().fillMaxHeight(fraction)
                    } else {
                        Modifier.fillMaxHeight().fillMaxWidth(fraction)
                    }
                )
                .background(fillColor)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .then(if (vertical) Modifier.quarterTurnClockwise() else Modifier)
        ) {
            LittleContent(
                song = song,
                isPlaying = isPlaying,
                isLiked = isLiked,
                timeText = timeText,
                textColor = textColor,
                onBack = onBack,
                onPlayPause = onPlayPause,
                onToggleLike = onToggleLike,
                onQueueClick = onQueueClick,
                onOptionsClick = onOptionsClick,
            )
        }
    }
}

@Composable
private fun LittleContent(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    timeText: String,
    textColor: Color,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onToggleLike: () -> Unit,
    onQueueClick: () -> Unit,
    onOptionsClick: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = minOf(maxWidth / 420.dp, maxHeight / 260.dp).coerceIn(0.78f, 1.15f)
        val titleSize = (52f * scale).sp
        val timeSize = (40f * scale).sp
        val iconSize = (26f * scale).dp
        val secondary = textColor.copy(alpha = 0.62f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = (20f * scale).dp, vertical = (12f * scale).dp)
        ) {
            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = song.title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "littleTitle"
                    ) { title ->
                        Text(
                            text = title,
                            color = textColor.copy(alpha = 0.96f),
                            fontSize = titleSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.basicMarquee()
                        )
                    }

                    Spacer(Modifier.height((8f * scale).dp))

                    song.album?.takeIf { it.isNotBlank() }?.let { album ->
                        Text(
                            text = album,
                            color = secondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    song.artist.takeIf { it.isNotBlank() }?.let { artist ->
                        Text(
                            text = "de $artist",
                            color = secondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width((16f * scale).dp))

                Text(
                    text = timeText,
                    color = textColor.copy(alpha = 0.88f),
                    fontSize = timeSize,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height((16f * scale).dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LittleIcon(
                    icon = Icons.Default.KeyboardArrowDown,
                    description = "Cerrar reproductor",
                    tint = textColor.copy(alpha = 0.85f),
                    size = iconSize * 1.1f,
                    onClick = onBack
                )

                Spacer(Modifier.weight(1f))

                LittleIcon(
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    description = if (isPlaying) "Pausar" else "Reproducir",
                    tint = textColor.copy(alpha = 0.92f),
                    size = iconSize * 1.15f,
                    onClick = onPlayPause
                )

                Spacer(Modifier.width((10f * scale).dp))

                LittleIcon(
                    icon = if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    description = "Favorito",
                    tint = if (isLiked) MaterialTheme.colorScheme.error.copy(alpha = 0.92f) else textColor.copy(alpha = 0.8f),
                    size = iconSize,
                    onClick = onToggleLike
                )

                Spacer(Modifier.width((10f * scale).dp))

                LittleIcon(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    description = "Cola",
                    tint = textColor.copy(alpha = 0.8f),
                    size = iconSize,
                    onClick = onQueueClick
                )

                Spacer(Modifier.width((10f * scale).dp))

                LittleIcon(
                    icon = Icons.Default.MoreVert,
                    description = "Más opciones",
                    tint = textColor.copy(alpha = 0.8f),
                    size = iconSize,
                    onClick = onOptionsClick
                )
            }
        }
    }
}

@Composable
private fun LittleIcon(
    icon: ImageVector,
    description: String,
    tint: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size + 18.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

private fun Modifier.quarterTurnClockwise(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth,
        )
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            rotationZ = 90f
            translationX = placeable.height.toFloat()
        }
    }
}

private fun littleTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
