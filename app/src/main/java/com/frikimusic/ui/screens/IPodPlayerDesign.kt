package com.frikimusic.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reproductor estilo iPod clásico: cuerpo con pantalla LCD arriba y "click wheel" abajo.
 *
 * Rueda:
 *  - Girar el dedo alrededor de la rueda  -> avanza / retrocede la canción (scrub).
 *  - MENU (arriba)                        -> volver.
 *  - |<< (izquierda) / >>| (derecha)      -> anterior / siguiente.
 *  - Play/Pausa (abajo)                   -> reproducir / pausar.
 *  - Botón central (toque)                -> me gusta.
 *  - Botón central (mantener)             -> opciones de la canción.
 *  - Tocar la pantalla                    -> cola de reproducción.
 */
@Composable
internal fun IPodPlayerDesign(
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
    val context = LocalContext.current
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(650),
        label = "ipodAccent"
    )
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = if (darkTheme) IPodPalette.Black else IPodPalette.White
    val pageBackground = if (darkTheme) {
        lerp(accent, Color(0xFF0E0F14), 0.60f)
    } else {
        lerp(accent, Color.White, 0.60f)
    }

    val artworkModel = remember(song.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(song.thumbnailUrl.artworkAtSize(600))
            .allowHardware(false)
            .build()
    }

    // ---- Estado de seek (igual que el resto de diseños) ----
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }
    var tickAccumulator by remember { mutableStateOf(0f) }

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

    val scrub = scrubMs
    val pending = pendingSeekMs
    val shownMs = when {
        scrub != null -> scrub
        pending != null -> pending
        else -> progress
    }
    val fraction = if (duration > 0L) (shownMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    // ---- Acciones de la rueda (siempre con los valores más recientes) ----
    val rotate: (Float) -> Unit = { delta ->
        if (duration > 0L) {
            // Una vuelta completa recorre como máximo 2 minutos de canción.
            val span = min(duration, 120_000L).toFloat()
            val base = scrubMs ?: pendingSeekMs ?: progress
            val moved = (delta / (2f * PI.toFloat())) * span
            scrubMs = (base + moved).toLong().coerceIn(0L, duration)
            tickAccumulator += abs(delta)
            if (tickAccumulator > 0.20f) {
                tickAccumulator = 0f
                com.frikimusic.ui.Haptics.tick()
            }
        }
    }
    val rotateEnd: () -> Unit = {
        val target = scrubMs
        if (target != null) {
            pendingSeekMs = target
            onSeek(target)
            scrubMs = null
        }
        tickAccumulator = 0f
    }
    val latestRotate by rememberUpdatedState(rotate)
    val latestRotateEnd by rememberUpdatedState(rotateEnd)
    val latestBack by rememberUpdatedState(onBack)
    val latestPlayPause by rememberUpdatedState(onPlayPause)
    val latestNext by rememberUpdatedState { if (hasNext) onSkipNext() }
    val latestPrevious by rememberUpdatedState { if (hasPrevious) onSkipPrevious() }
    val latestLike by rememberUpdatedState(onToggleLike)
    val latestOptions by rememberUpdatedState(onOptionsClick)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val bodyWidth = minOf(maxWidth - 32.dp, (maxHeight - 16.dp) * 0.58f, 420.dp)
        val bodyHeight = bodyWidth / 0.58f
        val s = bodyWidth.value / 300f // factor de escala para tipografías y márgenes

        Column(
            modifier = Modifier
                .width(bodyWidth)
                .height(bodyHeight)
                .shadow(22.dp, RoundedCornerShape((26 * s).dp))
                .clip(RoundedCornerShape((26 * s).dp))
                .background(Brush.verticalGradient(listOf(palette.bodyTop, palette.bodyBottom)))
                .border(1.dp, palette.bodyBorder, RoundedCornerShape((26 * s).dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height((20 * s).dp))

            // ================= PANTALLA LCD =================
            val lcdWidth = bodyWidth * 0.86f
            Box(
                modifier = Modifier
                    .width(lcdWidth)
                    .height(lcdWidth * 0.78f)
                    .clip(RoundedCornerShape((9 * s).dp))
                    .background(Color(0xFF17181B))
                    .padding((3 * s).dp)
                    .clip(RoundedCornerShape((6 * s).dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                lerp(accent, Color.White, 0.90f),
                                lerp(accent, Color.White, 0.74f),
                            )
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onQueueClick,
                    )
            ) {
                val lcdText = Color(0xFF14161C)
                val lcdSubText = Color(0xFF14161C).copy(alpha = 0.62f)

                Column(modifier = Modifier.fillMaxSize()) {
                    // Barra de título
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((22 * s).dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.95f), lerp(accent, Color.White, 0.55f))
                                )
                            )
                            .padding(horizontal = (7 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = null,
                            tint = lcdText,
                            modifier = Modifier.size((13 * s).dp),
                        )
                        Text(
                            text = "Reproduciendo",
                            color = lcdText,
                            fontSize = (11.5f * s).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        if (isLiked) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFD7263D),
                                modifier = Modifier.size((11 * s).dp),
                            )
                            Spacer(Modifier.width((5 * s).dp))
                        }
                        IPodBattery(scale = s, color = lcdText)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(lcdText.copy(alpha = 0.25f))
                    )

                    // Carátula + datos
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = (10 * s).dp, vertical = (8 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size((88 * s).dp)
                                .clip(RoundedCornerShape((2 * s).dp))
                                .background(lcdText.copy(alpha = 0.12f))
                                .border(1.dp, lcdText.copy(alpha = 0.45f), RoundedCornerShape((2 * s).dp))
                        ) {
                            AsyncImage(
                                model = artworkModel,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.width((10 * s).dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        ) {
                            Text(
                                text = song.title,
                                color = lcdText,
                                fontSize = (14 * s).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height((3 * s).dp))
                            Text(
                                text = song.artist,
                                color = lcdText,
                                fontSize = (12 * s).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val album = song.album
                            if (!album.isNullOrBlank()) {
                                Text(
                                    text = album,
                                    color = lcdSubText,
                                    fontSize = (12 * s).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Barra de progreso + tiempos
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (10 * s).dp, end = (10 * s).dp, bottom = (8 * s).dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((9 * s).dp)
                                .clip(RoundedCornerShape((2 * s).dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFB9BCC2), Color(0xFFF4F5F7))
                                    )
                                )
                                .border(1.dp, lcdText.copy(alpha = 0.45f), RoundedCornerShape((2 * s).dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                lerp(accent, Color(0xFF0B3D91), 0.35f),
                                                lerp(accent, Color(0xFF0B3D91), 0.70f),
                                            )
                                        )
                                    )
                            )
                        }
                        Spacer(Modifier.height((3 * s).dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = ipodTime(shownMs),
                                    color = lcdText,
                                    fontSize = (10.5f * s).sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "-" + ipodTime((duration - shownMs).coerceAtLeast(0L)),
                                    color = lcdText,
                                    fontSize = (10.5f * s).sp,
                                    textAlign = TextAlign.End,
                                )
                            }
                            com.frikimusic.ui.components.MixingIndicator(
                                modifier = Modifier.align(Alignment.Center),
                                color = lcdText,
                                fontSize = (9.5f * s).sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // ================= CLICK WHEEL =================
            val wheelSize = bodyWidth * 0.72f
            val centerFraction = 0.36f // diámetro del botón central respecto a la rueda
            Box(
                modifier = Modifier
                    .size(wheelSize)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(listOf(palette.wheelTop, palette.wheelBottom))
                    )
                    .border(1.dp, palette.bodyBorder, CircleShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val startRel = down.position - center
                            val startDist = startRel.getDistance()
                            val outerRadius = size.width / 2f
                            val centerRadius = size.width * centerFraction / 2f

                            // --- Botón central: toque = me gusta, mantener = opciones ---
                            if (startDist <= centerRadius) {
                                var finishedBeforeTimeout = false
                                val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    val result = waitForUpOrCancellation()
                                    finishedBeforeTimeout = true
                                    result
                                }
                                if (finishedBeforeTimeout) {
                                    if (up != null) {
                                        com.frikimusic.ui.Haptics.tick()
                                        latestLike()
                                    }
                                } else {
                                    com.frikimusic.ui.Haptics.confirm()
                                    latestOptions()
                                    waitForUpOrCancellation()
                                }
                                return@awaitEachGesture
                            }

                            if (startDist > outerRadius) return@awaitEachGesture

                            // --- Anillo: girar = scrub, tocar = botones de zona ---
                            var lastAngle = atan2(startRel.y, startRel.x)
                            var total = 0f
                            var rotating = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val rel = change.position - center
                                val angle = atan2(rel.y, rel.x)
                                var delta = angle - lastAngle
                                if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
                                if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
                                lastAngle = angle
                                total += delta
                                if (!rotating && abs(total) > 0.22f) {
                                    rotating = true
                                    latestRotate(total)
                                    change.consume()
                                } else if (rotating) {
                                    latestRotate(delta)
                                    change.consume()
                                }
                            }

                            if (rotating) {
                                latestRotateEnd()
                            } else {
                                val deg = Math.toDegrees(atan2(startRel.y, startRel.x).toDouble())
                                com.frikimusic.ui.Haptics.tick()
                                when {
                                    deg >= -135.0 && deg < -45.0 -> latestBack()      // MENU
                                    deg >= -45.0 && deg < 45.0 -> latestNext()        // >>|
                                    deg >= 45.0 && deg < 135.0 -> latestPlayPause()   // play/pausa
                                    else -> latestPrevious()                          // |<<
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val label = palette.wheelLabel
                Text(
                    text = "MENU",
                    color = label,
                    fontSize = (13 * s).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = (16 * s).dp),
                )
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = if (hasPrevious) label else label.copy(alpha = 0.4f),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (14 * s).dp)
                        .size((26 * s).dp),
                )
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Siguiente",
                    tint = if (hasNext) label else label.copy(alpha = 0.4f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = (14 * s).dp)
                        .size((26 * s).dp),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (16 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Reproducir / Pausar",
                        tint = label,
                        modifier = Modifier.size((20 * s).dp),
                    )
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = label,
                        modifier = Modifier
                            .offset(x = (-6 * s).dp)
                            .size((20 * s).dp),
                    )
                }

                // Botón central
                Box(
                    modifier = Modifier
                        .size(wheelSize * centerFraction)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(palette.centerTop, palette.centerBottom)))
                        .border(1.dp, palette.bodyBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta",
                        tint = if (isLiked) Color(0xFFD7263D) else label.copy(alpha = 0.55f),
                        modifier = Modifier.size((20 * s).dp),
                    )
                }
            }

            Spacer(Modifier.height((26 * s).dp))
        }
    }
}

@Composable
private fun IPodBattery(scale: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width((18 * scale).dp)
                .height((9 * scale).dp)
                .border(1.dp, color, RoundedCornerShape((1.5f * scale).dp))
                .padding((1.5f * scale).dp)
                .background(color)
        )
        Box(
            modifier = Modifier
                .width((1.5f * scale).dp)
                .height((4 * scale).dp)
                .background(color)
        )
    }
}

private class IPodPalette(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bodyBorder: Color,
    val wheelTop: Color,
    val wheelBottom: Color,
    val centerTop: Color,
    val centerBottom: Color,
    val wheelLabel: Color,
) {
    companion object {
        /** iPod blanco clásico. */
        val White = IPodPalette(
            bodyTop = Color(0xFFFAFAF8),
            bodyBottom = Color(0xFFD9D9D5),
            bodyBorder = Color(0xFFB4B4AF),
            wheelTop = Color(0xFFF1F1EF),
            wheelBottom = Color(0xFFDADAD6),
            centerTop = Color(0xFFFBFBFA),
            centerBottom = Color(0xFFE4E4E0),
            wheelLabel = Color(0xFF8A8A90),
        )

        /** iPod negro (se usa con el tema oscuro). */
        val Black = IPodPalette(
            bodyTop = Color(0xFF34343A),
            bodyBottom = Color(0xFF121214),
            bodyBorder = Color(0xFF050506),
            wheelTop = Color(0xFF2A2A2E),
            wheelBottom = Color(0xFF1A1A1D),
            centerTop = Color(0xFF3A3A40),
            centerBottom = Color(0xFF26262A),
            wheelLabel = Color(0xFFD0D0D6),
        )
    }
}

private fun ipodTime(ms: Long): String {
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
