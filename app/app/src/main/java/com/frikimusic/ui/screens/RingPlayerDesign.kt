package com.frikimusic.ui.screens

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.R
import com.frikimusic.data.model.Song
import com.frikimusic.ui.components.ArtworkMeshBackdrop
import com.frikimusic.ui.components.DotSwapArtwork
import com.frikimusic.ui.components.ThinSlider
import com.frikimusic.ui.components.rememberArtworkMesh
import com.frikimusic.ui.haptics.Haptic
import com.frikimusic.ui.haptics.rememberHaptics
import com.frikimusic.ui.icons.FrikiMusicIcons
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.PlayerBackgroundDark
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.PlayerViewModel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.delay

private val RING_GUTTER = 30.dp
private const val RING_TICKS = 120
private const val RING_STEP_DEG = 360f / RING_TICKS
private const val RING_TOUCH_INNER = 0.60f
private const val RING_BUZZ_GAP_MS = 22L

/**
 * Reproductor "Anillo": la portada vive en el centro de un disco de marcas, como los surcos de un vinilo.
 * El anillo gira una vuelta completa por canción; se arrastra con el dedo para avanzar o retroceder
 * y cada marca que pasa bajo la aguja vibra. Las marcas cercanas a la aguja crecen como bajo una lupa.
 */
@Composable
internal fun RingPlayerDesign(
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
        label = "ringAccent",
    )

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
    // El anillo se interpola entre actualizaciones para que gire suave; con el dedo sigue al instante.
    val smoothFraction = animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(if (drag != null) 0 else 450, easing = LinearEasing),
        label = "ringFraction",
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayerBackgroundDark),
    ) {
        val dial = minOf(maxWidth - RING_GUTTER * 2 + 36.dp, maxHeight * 0.45f).coerceAtLeast(220.dp)

        ArtworkMeshBackdrop(mesh = mesh, seam = dial + 90.dp)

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
                    .background(Color.White.copy(alpha = 0.32f)),
            )
            Text(
                text = "Reproduciendo desde ${song.album?.takeIf { it.isNotBlank() } ?: "la cola"}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = RING_GUTTER),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.statusBarsPadding().height(44.dp))

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                RingDial(
                    song = song,
                    accent = accent,
                    diameter = dial,
                    fraction = smoothFraction,
                    shownMs = shownMs,
                    durationMs = duration,
                    dragging = drag != null,
                    startFraction = fraction,
                    onDragFraction = { dragFraction = it },
                    onDragFinished = {
                        val target = dragFraction?.let { (duration * it).roundToLong() }
                        dragFraction = null
                        if (target != null && duration > 0L) {
                            haptics.play(Haptic.Select)
                            pendingSeekMs = target
                            onSeek(target)
                        }
                    },
                    onCenterTap = onPlayPause,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = RING_GUTTER),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        key(song.id) {
                            Text(
                                text = song.title,
                                style = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(),
                            )
                            Text(
                                text = song.artist,
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(),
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
                        .padding(top = 2.dp),
                )

                Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = coverTime(shownMs),
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Text(
                            text = "-" + coverTime((duration - shownMs).coerceAtLeast(0L)),
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                    val qualityBadge = audioQuality
                    if (appearance.showCodecOnPlayer && qualityBadge != null) {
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
                                .padding(horizontal = 48.dp),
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
                        size = 44.dp,
                        enabled = hasPrevious,
                        haptic = Haptic.SkipPrevious,
                        onClick = onSkipPrevious,
                    )
                    if (isLoadingPlayback) {
                        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                        }
                    } else {
                        TransportGlyph(
                            icon = if (isPlaying) R.drawable.ic_bc_player_pause else R.drawable.ic_bc_player_play,
                            description = if (isPlaying) "Pausar" else "Reproducir",
                            size = 64.dp,
                            touchSize = 84.dp,
                            haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                            onClick = onPlayPause,
                        )
                    }
                    TransportGlyph(
                        icon = R.drawable.ic_bc_player_next,
                        description = "Siguiente",
                        size = 44.dp,
                        enabled = hasNext,
                        haptic = Haptic.SkipNext,
                        onClick = onSkipNext,
                    )
                }

                Spacer(Modifier.weight(1f))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    ThinSlider(
                        value = volume,
                        onValueChange = {
                            volumeDragging = true
                            volume = it
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVolume).roundToInt(), 0)
                        },
                        onValueChangeFinished = { volumeDragging = false },
                        idleHeight = 6.dp,
                        activeHeight = 10.dp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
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
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillSegment(icon = Icons.Rounded.Headphones, iconSize = 23.dp, description = "Salida de audio", onClick = onOutputClick)
                        Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.20f)))
                        PillSegment(icon = Icons.Outlined.Timer, iconSize = 22.dp, description = "Temporizador", onClick = onTimerClick)
                    }
                    BottomGlyph(icon = FrikiMusicIcons.Queue, description = "A continuación", highlighted = false, onClick = onQueueClick)
                }

                Text(
                    text = outputName,
                    style = TextStyle(fontSize = 11.sp),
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
}

@Composable
private fun RingDial(
    song: Song,
    accent: Color,
    diameter: Dp,
    fraction: State<Float>,
    shownMs: Long,
    durationMs: Long,
    dragging: Boolean,
    startFraction: Float,
    onDragFraction: (Float) -> Unit,
    onDragFinished: () -> Unit,
    onCenterTap: () -> Unit,
) {
    val haptics = rememberHaptics()
    val latestStart by rememberUpdatedState(startFraction)
    val latestDragFraction by rememberUpdatedState(onDragFraction)
    val latestDragFinished by rememberUpdatedState(onDragFinished)
    val readout by animateFloatAsState(if (dragging) 1f else 0f, tween(180), label = "ringReadout")
    val artDiameter = diameter - 84.dp

    Box(
        modifier = Modifier
            .size(diameter)
            .pointerInput(Unit) {
                var active = false
                var lastAngle = 0f
                var acc = 0f
                var lastTick = -1
                var lastBuzz = 0L
                detectDragGestures(
                    onDragStart = { start ->
                        val c = Offset(this.size.width / 2f, this.size.height / 2f)
                        val d = start - c
                        active = hypot(d.x, d.y) >= this.size.width / 2f * RING_TOUCH_INNER
                        if (active) {
                            lastAngle = atan2(d.y, d.x)
                            acc = latestStart
                            lastTick = (acc * RING_TICKS).toInt()
                        }
                    },
                    onDrag = { change, _ ->
                        if (!active) return@detectDragGestures
                        change.consume()
                        val c = Offset(this.size.width / 2f, this.size.height / 2f)
                        val d = change.position - c
                        val angle = atan2(d.y, d.x)
                        var delta = angle - lastAngle
                        if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
                        if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
                        lastAngle = angle
                        // Una vuelta completa del anillo recorre la canción entera.
                        acc = (acc + delta / (2f * PI.toFloat())).coerceIn(0f, 1f)
                        latestDragFraction(acc)
                        val tick = (acc * RING_TICKS).toInt()
                        if (tick != lastTick) {
                            lastTick = tick
                            val now = System.nanoTime() / 1_000_000L
                            if (now - lastBuzz >= RING_BUZZ_GAP_MS) {
                                lastBuzz = now
                                haptics.play(Haptic.Tick)
                            }
                        }
                    },
                    onDragEnd = {
                        if (active) latestDragFinished()
                        active = false
                    },
                    onDragCancel = {
                        if (active) latestDragFinished()
                        active = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val f = fraction.value
            val radius = this.size.minDimension / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val outer = radius - 12.dp.toPx()
            val rotation = f * 360f
            val current = f * RING_TICKS

            drawCircle(
                brush = Brush.radialGradient(
                    0.55f to accent.copy(alpha = 0.20f),
                    1f to Color.Transparent,
                    center = c,
                    radius = radius * 1.04f,
                ),
                radius = radius * 1.04f,
                center = c,
            )
            drawCircle(Color.White.copy(alpha = 0.10f), radius = outer + 3.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.06f), radius = outer - 40.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))

            for (j in 0 until RING_TICKS) {
                // Las marcas se reparten en sentido antihorario y el anillo gira en horario con el tiempo:
                // la marca j queda bajo la aguja cuando f * RING_TICKS == j.
                val angleDeg = -j * RING_STEP_DEG + rotation
                val rel = ((angleDeg + 180f) % 360f + 360f) % 360f - 180f
                val lens = exp(-(rel / 14f) * (rel / 14f))
                val major = j % 10 == 0
                val len = (if (major) 14.dp else 7.dp).toPx() + 9.dp.toPx() * lens
                val played = j <= current
                val base = when {
                    played && major -> 1f
                    played -> 0.78f
                    major -> 0.42f
                    else -> 0.22f
                }
                val alpha = (base + 0.5f * lens).coerceAtMost(1f)
                val color = if (played) accent.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
                val rad = angleDeg * (PI / 180.0).toFloat()
                val dx = sin(rad)
                val dy = -cos(rad)
                drawLine(
                    color = color,
                    start = Offset(c.x + dx * outer, c.y + dy * outer),
                    end = Offset(c.x + dx * (outer - len), c.y + dy * (outer - len)),
                    strokeWidth = (if (major) 2.4.dp else 1.6.dp).toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // La aguja, fija arriba.
            val top = c.y - radius
            val needle = Path().apply {
                moveTo(c.x - 6.dp.toPx(), top + 1.dp.toPx())
                lineTo(c.x + 6.dp.toPx(), top + 1.dp.toPx())
                lineTo(c.x, top + 10.dp.toPx())
                close()
            }
            drawPath(needle, color = accent)
        }

        Box(
            modifier = Modifier
                .size(artDiameter)
                .reportPlayerArtwork()
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCenterTap,
                ),
            contentAlignment = Alignment.Center,
        ) {
            DotSwapArtwork(
                url = song.thumbnailUrl,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f * readout)),
            )
            if (readout > 0.01f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = coverTime(shownMs),
                        style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = readout),
                    )
                    Text(
                        text = "-" + coverTime((durationMs - shownMs).coerceAtLeast(0L)),
                        style = TextStyle(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.7f * readout),
                    )
                }
            }
        }
    }
}
