/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.frikimusic.R
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.AudioQualityBadge
import com.frikimusic.ui.components.TestDisplay
import com.frikimusic.ui.components.TestHairline
import com.frikimusic.ui.components.TestKey
import com.frikimusic.ui.components.TestMatted
import com.frikimusic.ui.components.TestPlayerInk
import com.frikimusic.ui.components.TestSerifItalic
import com.frikimusic.ui.components.TestType
import com.frikimusic.ui.components.ThinSlider
import com.frikimusic.ui.components.testTap
import com.frikimusic.ui.haptics.Haptic
import com.frikimusic.ui.haptics.rememberHaptics
import com.frikimusic.ui.icons.FrikiMusicIcons
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.PlayerViewModel
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.delay

private const val TEST_RULER_STEPS = 80
private val TestPlayerBlack = Color(0xFF060607)
private val TestPlayerSide = 28.dp

@Composable
internal fun TestPlayerDesign(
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
    val ink = TestPlayerInk
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(900),
        label = "testPlayerAccent",
    )

    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val currentLyricIndex by viewModel.currentLyricIndex.collectAsStateWithLifecycle()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val audioFormatInfo by viewModel.audioFormatInfo.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()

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
    val smoothFraction = animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(if (drag != null) 0 else 450, easing = LinearEasing),
        label = "testRulerFraction",
    )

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

    val breathe by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 140f),
        label = "testPlayerBreathe",
    )
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TestPlayerBlack),
    ) {
        val showVolume = maxHeight >= 690.dp
        val frameGap = 10.dp
        val art = (maxHeight - if (showVolume) 480.dp else 420.dp)
            .coerceIn(176.dp, (maxWidth - TestPlayerSide * 2 - frameGap * 2).coerceAtMost(380.dp))
        val artBox = art + frameGap * 2

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val cy = (topInset + 56.dp + artBox / 2).toPx()
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.40f * breathe),
                                accent.copy(alpha = 0.10f * breathe),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, cy),
                            radius = size.width * 1.05f,
                        ),
                    )
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, TestPlayerBlack.copy(alpha = 0.92f), TestPlayerBlack),
                            startY = cy + size.width * 0.15f,
                            endY = cy + size.width * 0.95f,
                        ),
                    )
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topInset + 6.dp)
                    .padding(horizontal = TestPlayerSide),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ink.copy(alpha = 0.3f)),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "REPRODUCIENDO DESDE",
                    style = TestType.label,
                    color = ink.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.album?.takeIf { it.isNotBlank() } ?: "tu cola",
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(artBox)
                    .pointerInput(song.id, hasNext, hasPrevious) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = {
                                if (total < -110f && hasNext) {
                                    haptics.play(Haptic.SkipNext)
                                    onSkipNext()
                                } else if (total > 110f && hasPrevious) {
                                    haptics.play(Haptic.SkipPrevious)
                                    onSkipPrevious()
                                }
                            },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                total += amount
                            },
                        )
                    }
                    .graphicsLayer {
                        scaleX = breathe
                        scaleY = breathe
                    },
            ) {
                TestMatted(
                    modifier = Modifier.fillMaxSize(),
                    gap = frameGap,
                    keyline = ink.copy(alpha = 0.26f),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.06f)),
                    ) {
                        Crossfade(
                            targetState = song.thumbnailUrl,
                            animationSpec = tween(450),
                            label = "testArtCrossfade",
                        ) { url ->
                            AsyncImage(
                                model = url.artworkAtSize(1024),
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = TestPlayerSide),
            ) {
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Crossfade(
                            targetState = song,
                            animationSpec = tween(380),
                            label = "testTitleCrossfade",
                        ) { shown ->
                            Column {
                                Text(
                                    text = shown.title,
                                    style = TextStyle(
                                        fontFamily = TestDisplay,
                                        fontWeight = FontWeight.W500,
                                        fontSize = 32.sp,
                                        lineHeight = 34.sp,
                                        letterSpacing = (-0.01).em,
                                    ),
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.basicMarquee(),
                                )
                                Text(
                                    text = shown.artist,
                                    style = TestType.aside.copy(fontSize = 18.sp, lineHeight = 22.sp),
                                    color = lerp(ink, accent, 0.4f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.basicMarquee(),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    TestKey(
                        onClick = {
                            haptics.play(if (isLiked) Haptic.ToggleOff else Haptic.ToggleOn)
                            onToggleLike()
                        },
                        size = 42.dp,
                        ink = ink,
                        filled = isLiked,
                        description = if (isLiked) "Quitar de favoritos" else "Añadir a favoritos",
                    ) {
                        Icon(
                            imageVector = if (isLiked) FrikiMusicIcons.HeartFilled else FrikiMusicIcons.Heart,
                            contentDescription = null,
                            tint = if (isLiked) TestPlayerBlack else ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TestKey(
                        onClick = onOptionsClick,
                        size = 42.dp,
                        ink = ink,
                        description = "Más opciones",
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = null, tint = ink, modifier = Modifier.size(21.dp))
                    }
                }

                TestLyricLine(
                    lyricsAvailable = lyrics.isNotEmpty(),
                    isLoading = isLoadingLyrics,
                    text = lyrics.getOrNull(currentLyricIndex)
                        ?.takeIf { !it.isInstrumental }
                        ?.text
                        ?.takeIf { it.isNotBlank() },
                    ink = ink,
                    onClick = onLyricsClick,
                    modifier = Modifier.padding(top = 6.dp),
                )

                Spacer(Modifier.weight(1f))

                TestRuler(
                    fraction = { smoothFraction.value },
                    accent = accent,
                    ink = ink,
                    onChange = { dragFraction = it },
                    onFinished = {
                        val target = dragFraction?.let { (duration * it).roundToLong() }
                        dragFraction = null
                        if (target != null && duration > 0L) {
                            haptics.play(Haptic.Select)
                            pendingSeekMs = target
                            onSeek(target)
                        }
                    },
                )
                Box(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = testClock(shownMs),
                            style = TestType.mono,
                            color = if (drag != null) accent else ink.copy(alpha = 0.7f),
                        )
                        Text(
                            text = "-" + testClock((duration - shownMs).coerceAtLeast(0L)),
                            style = TestType.mono,
                            color = ink.copy(alpha = 0.45f),
                        )
                    }
                    val qualityBadge = audioQuality
                    if (com.frikimusic.ui.components.LocalCrossfadeActive.current) {
                        com.frikimusic.ui.components.MixingIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = ink.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                        )
                    } else if (appearance.showCodecOnPlayer && qualityBadge != null) {
                        AudioQualityBadge(
                            qualityBadge,
                            Modifier.align(Alignment.Center),
                            compact = true,
                        )
                    } else if (appearance.showCodecOnPlayer && !audioFormatInfo.isNullOrBlank()) {
                        Text(
                            text = audioFormatInfo.orEmpty().uppercase(),
                            style = TestType.label,
                            color = ink.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 56.dp),
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TestTransportGlyph(
                        icon = R.drawable.ic_bc_player_previous,
                        description = "Anterior",
                        enabled = hasPrevious,
                        ink = ink,
                        onClick = {
                            haptics.play(Haptic.SkipPrevious)
                            onSkipPrevious()
                        },
                    )
                    TestPlayButton(
                        isPlaying = isPlaying,
                        isLoading = isLoadingPlayback,
                        ink = ink,
                        onClick = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            onPlayPause()
                        },
                    )
                    TestTransportGlyph(
                        icon = R.drawable.ic_bc_player_next,
                        description = "Siguiente",
                        enabled = hasNext,
                        ink = ink,
                        onClick = {
                            haptics.play(Haptic.SkipNext)
                            onSkipNext()
                        },
                    )
                }

                Spacer(Modifier.weight(1f))

                if (showVolume) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeDown,
                            contentDescription = null,
                            tint = ink.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        ThinSlider(
                            value = volume,
                            onValueChange = {
                                volumeDragging = true
                                volume = it
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVolume).roundToInt(), 0)
                            },
                            onValueChangeFinished = { volumeDragging = false },
                            idleHeight = 3.dp,
                            activeHeight = 7.dp,
                            activeColor = ink.copy(alpha = 0.92f),
                            inactiveColor = ink.copy(alpha = 0.2f),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = ink.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                TestHairline(ink = ink, alpha = 0.12f)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    TestDockKey(
                        label = "LETRA",
                        highlighted = showLyrics,
                        ink = ink,
                        description = if (showLyrics) "Cerrar letra" else "Abrir letra",
                        onClick = onLyricsClick,
                    ) { tint ->
                        Icon(FrikiMusicIcons.LyricsQuote, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    TestDockKey(
                        label = outputName,
                        highlighted = false,
                        ink = ink,
                        description = "Salida de audio",
                        onClick = onOutputClick,
                    ) { tint ->
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                    }
                    TestDockKey(
                        label = "TEMPORIZADOR",
                        highlighted = false,
                        ink = ink,
                        description = "Temporizador",
                        onClick = onTimerClick,
                    ) { tint ->
                        Icon(Icons.Outlined.Timer, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                    }
                    TestDockKey(
                        label = "COLA",
                        highlighted = false,
                        ink = ink,
                        description = "A continuación",
                        onClick = onQueueClick,
                    ) { tint ->
                        Icon(FrikiMusicIcons.Queue, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun TestLyricLine(
    lyricsAvailable: Boolean,
    isLoading: Boolean,
    text: String?,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when {
        text != null -> text
        lyricsAvailable -> "♪"
        isLoading -> "Buscando letra…"
        else -> "Letra no disponible"
    }
    val dim = text == null && !lyricsAvailable
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(14.dp)
                .height(0.75.dp)
                .background(ink.copy(alpha = if (dim) 0.25f else 0.6f)),
        )
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 })
                    .togetherWith(fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 3 })
            },
            label = "testLyricLine",
            modifier = Modifier.weight(1f, fill = false),
        ) { shown ->
            Text(
                text = shown,
                style = TextStyle(
                    fontFamily = TestSerifItalic,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.W400,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                ),
                color = if (dim) ink.copy(alpha = 0.4f) else ink.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TestRuler(
    fraction: () -> Float,
    accent: Color,
    ink: Color,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val latestChange by rememberUpdatedState(onChange)
    val latestFinished by rememberUpdatedState(onFinished)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastTick = -1
                    var lastBuzz = 0L
                    fun emit(x: Float) {
                        val f = (x / size.width).coerceIn(0f, 1f)
                        val tick = (f * TEST_RULER_STEPS).roundToInt()
                        val now = System.currentTimeMillis()
                        if (tick != lastTick && now - lastBuzz >= 28L) {
                            lastTick = tick
                            lastBuzz = now
                            haptics.play(Haptic.Select)
                        }
                        latestChange(f)
                    }
                    emit(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.positionChanged()) {
                            emit(change.position.x)
                            change.consume()
                        }
                    }
                    latestFinished()
                }
            },
    ) {
        val f = fraction()
        val w = size.width
        val cy = size.height / 2f
        val stepPx = w / TEST_RULER_STEPS
        val stroke = 1.2.dp.toPx()
        for (i in 0..TEST_RULER_STEPS) {
            val pos = i.toFloat() / TEST_RULER_STEPS
            val base = when {
                i % 10 == 0 -> 16.dp.toPx()
                i % 5 == 0 -> 11.dp.toPx()
                else -> 7.dp.toPx()
            }
            val d = (pos - f) / 0.06f
            val lens = exp(-d * d)
            val tall = base + lens * 18.dp.toPx()
            val played = pos <= f
            drawLine(
                color = if (played) ink.copy(alpha = 0.92f) else ink.copy(alpha = 0.24f),
                start = Offset(i * stepPx, cy - tall / 2f),
                end = Offset(i * stepPx, cy + tall / 2f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        drawLine(
            color = accent,
            start = Offset(f * w, cy - 24.dp.toPx()),
            end = Offset(f * w, cy + 24.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun TestPlayButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    ink: Color,
    onClick: () -> Unit,
) {
    val semanticsLabel = if (isPlaying) "Pausar" else "Reproducir"
    Box(
        modifier = Modifier
            .size(96.dp)
            .semantics { contentDescription = semanticsLabel }
            .testTap(onClick = onClick)
            .border(0.75.dp, ink.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(ink),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = TestPlayerBlack, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            } else {
                Crossfade(targetState = isPlaying, animationSpec = tween(200), label = "testPlayGlyph") { playing ->
                    Icon(
                        painter = painterResource(if (playing) R.drawable.ic_bc_player_pause else R.drawable.ic_bc_player_play),
                        contentDescription = null,
                        tint = TestPlayerBlack,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TestTransportGlyph(
    icon: Int,
    description: String,
    enabled: Boolean,
    ink: Color,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.28f,
        label = "testTransportAlpha",
    )
    Box(
        modifier = Modifier
            .size(64.dp)
            .semantics { contentDescription = description }
            .then(if (enabled) Modifier.testTap(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = ink.copy(alpha = alpha),
            modifier = Modifier.size(38.dp),
        )
    }
}

@Composable
private fun TestDockKey(
    label: String,
    highlighted: Boolean,
    ink: Color,
    description: String,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (highlighted) TestPlayerBlack else ink.copy(alpha = 0.85f)
    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestKey(
            onClick = onClick,
            size = 44.dp,
            ink = ink,
            filled = highlighted,
            description = description,
        ) {
            icon(tint)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label.uppercase(),
            style = TestType.label.copy(fontSize = 7.5.sp, letterSpacing = 0.14.em),
            color = if (highlighted) ink.copy(alpha = 0.9f) else ink.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private fun testClock(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
