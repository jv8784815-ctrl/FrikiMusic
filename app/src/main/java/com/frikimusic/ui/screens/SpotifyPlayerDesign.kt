package com.frikimusic.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.viewmodel.ArtistAbout
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import kotlin.math.abs
import kotlinx.coroutines.delay

private val SpotifyGreen = Color(0xFF1ED760)

// ======================================================================
//  Iconos vectoriales propios (24x24) con el trazo del reproductor de Spotify
// ======================================================================

private fun spotifyVector(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(build).build()

private fun ImageVector.Builder.stroked(d: String, width: Float = 2f) = addPath(
    pathData = addPathNodes(d),
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = width,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

private fun ImageVector.Builder.filled(d: String) = addPath(
    pathData = addPathNodes(d),
    fill = SolidColor(Color.Black),
)

private val IconChevronDown = spotifyVector("chevronDown") {
    stroked("M4.5 8.5L12 16L19.5 8.5", 1.8f)
}

private val IconKebab = spotifyVector("kebab") {
    filled("M12 3.2a1.7 1.7 0 1 1 0 3.4a1.7 1.7 0 0 1 0-3.4z")
    filled("M12 10.3a1.7 1.7 0 1 1 0 3.4a1.7 1.7 0 0 1 0-3.4z")
    filled("M12 17.4a1.7 1.7 0 1 1 0 3.4a1.7 1.7 0 0 1 0-3.4z")
}

/** Círculo con "+" (guardar en tu biblioteca). */
private val IconAddCircle = spotifyVector("addCircle") {
    stroked("M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18z", 1.9f)
    stroked("M12 7.6v8.8M7.6 12h8.8", 1.9f)
}

/** Círculo verde relleno (la marca se dibuja aparte en negro). */
private val IconCheckDisc = spotifyVector("checkDisc") {
    filled("M12 2.5a9.5 9.5 0 1 1 0 19a9.5 9.5 0 0 1 0-19z")
}

private val IconCheckMark = spotifyVector("checkMark") {
    stroked("M7.4 12.4l3.1 3.1l6.1-6.6", 2f)
}

private val IconShuffle = spotifyVector("shuffle") {
    stroked("M2.8 6.8h2.9c1.5 0 2.9.7 3.8 1.9l4.8 6.6c.9 1.2 2.3 1.9 3.8 1.9h2.6")
    stroked("M18.7 14.7l2.5 2.5l-2.5 2.5")
    stroked("M2.8 17.2h2.9c1.5 0 2.9-.7 3.8-1.9l1.2-1.6M13.1 10.3l1.2-1.6c.9-1.2 2.3-1.9 3.8-1.9h2.6")
    stroked("M18.7 4.3l2.5 2.5l-2.5 2.5")
}

private val IconPrevious = spotifyVector("previous") {
    filled("M4.6 4.4h2.9v15.2H4.6z")
    filled("M19.6 5.3v13.4a.7.7 0 0 1-1.1.6L8.4 12.6a.7.7 0 0 1 0-1.2l10.1-6.7a.7.7 0 0 1 1.1.6z")
}

private val IconNext = spotifyVector("next") {
    filled("M16.5 4.4h2.9v15.2h-2.9z")
    filled("M4.4 5.3v13.4a.7.7 0 0 0 1.1.6l10.1-6.7a.7.7 0 0 0 0-1.2L5.5 4.7a.7.7 0 0 0-1.1.6z")
}

private val IconPlay = spotifyVector("play") {
    filled("M8 5.4v13.2a.9.9 0 0 0 1.4.8l10.4-6.6a.9.9 0 0 0 0-1.5L9.4 4.6A.9.9 0 0 0 8 5.4z")
}

/** Temporizador de apagado (cronómetro). */
private val IconTimer = spotifyVector("timer") {
    stroked("M12 5.2a8.2 8.2 0 1 1 0 16.4a8.2 8.2 0 0 1 0-16.4z")
    stroked("M9.6 2.4h4.8M12 2.4v2.8")
    stroked("M12 13.4V9")
}

/** Conectar a un dispositivo. */
private val IconDevices = spotifyVector("devices") {
    stroked("M10.8 7.2h8.4a1.6 1.6 0 0 1 1.6 1.6v10.4a1.6 1.6 0 0 1-1.6 1.6h-8.4a1.6 1.6 0 0 1-1.6-1.6V8.8a1.6 1.6 0 0 1 1.6-1.6z", 1.8f)
    stroked("M15 13.4a2.6 2.6 0 1 1 0 5.2a2.6 2.6 0 0 1 0-5.2z", 1.8f)
    filled("M15 9.6a.95.95 0 1 1 0 1.9a.95.95 0 0 1 0-1.9z")
    stroked("M7.4 3.4H4.4A1.6 1.6 0 0 0 2.8 5v11.2a1.6 1.6 0 0 0 1.6 1.6h2.2", 1.8f)
}

private val IconShare = spotifyVector("share") {
    stroked("M18 2.8a2.7 2.7 0 1 1 0 5.4a2.7 2.7 0 0 1 0-5.4z", 1.8f)
    stroked("M6 9.3a2.7 2.7 0 1 1 0 5.4a2.7 2.7 0 0 1 0-5.4z", 1.8f)
    stroked("M18 15.8a2.7 2.7 0 1 1 0 5.4a2.7 2.7 0 0 1 0-5.4z", 1.8f)
    stroked("M8.4 10.7l7.2-4.1M8.4 13.3l7.2 4.1", 1.8f)
}

private val IconQueue = spotifyVector("queue") {
    stroked("M7 3.2h10a2 2 0 0 1 0 4H7a2 2 0 0 1 0-4z", 1.8f)
    stroked("M3.5 12h17M3.5 17h17", 1.8f)
}

// ======================================================================
//  Pantalla
// ======================================================================

/**
 * Reproductor estilo Spotify (versión actual): degradado con el color de la portada, portada
 * grande, línea de letra actual bajo la portada, botón ⊕, controles con temporizador, fila de
 * dispositivos / compartir / cola y, debajo, la tarjeta "Vista previa de la letra".
 *
 * Gestos extra: mantener pulsado el botón de aleatorio cambia el modo de repetición.
 */
@Composable
internal fun SpotifyPlayerDesign(
    song: Song,
    isPlaying: Boolean,
    isLoadingPlayback: Boolean,
    progress: Long,
    duration: Long,
    isLiked: Boolean,
    isShuffled: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    isSleepTimerActive: Boolean,
    lyrics: List<LyricsLine>,
    currentLyricIndex: Int,
    artistAbout: ArtistAbout?,
    onBack: () -> Unit,
    onOptionsClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onQueueClick: () -> Unit,
    onOutputClick: () -> Unit,
    onTimerClick: () -> Unit,
    onShare: () -> Unit,
    onLyricsClick: () -> Unit,
    onArtistClick: () -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val context = LocalContext.current
    val artworkColor by rememberArtworkAccentColor(song.thumbnailUrl, MaterialTheme.colorScheme.primary)
    val accent by animateColorAsState(
        targetValue = if (appearance.useArtworkColors) artworkColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(650),
        label = "spotifyAccent"
    )


    // ---- Paleta derivada del color de la portada (mismo tono, distinto brillo) ----
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(accent.toArgb(), it) }
    val hue = hsv[0]
    val sat = hsv[1]
    val gradientTop = Color.hsv(hue, (sat * 0.85f).coerceIn(0f, 0.75f), 0.62f)
    val pageDark = Color.hsv(hue, (sat * 0.60f).coerceIn(0f, 0.45f), 0.09f)
    val cardTop = Color.hsv(hue, (sat * 0.95f).coerceIn(0f, 0.85f), 0.44f)
    val cardBottom = Color.hsv(hue, (sat * 0.95f).coerceIn(0f, 0.85f), 0.50f)
    val lyricTint = Color.hsv(hue, (sat * 0.65f).coerceIn(0f, 0.62f), 0.95f)

    // ---- Estado de seek ----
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
        drag != null -> (drag * duration).toLong()
        pending != null -> pending
        else -> progress
    }
    val fraction = when {
        duration <= 0L -> 0f
        drag != null -> drag
        else -> (shownMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    val hasLyrics = lyrics.isNotEmpty()
    val currentLine = lyrics.getOrNull(currentLyricIndex)
        ?.let { if (it.isInstrumental || it.text.isBlank()) "♪" else it.text }
        .orEmpty()

    val latestShuffle by rememberUpdatedState(onToggleShuffle)
    val latestRepeat by rememberUpdatedState(onToggleRepeat)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(pageDark),
    ) {
        val artSide = maxWidth - 48.dp - 16.dp
        // La tarjeta de letra asoma un poco por debajo, como en Spotify.
        val sectionHeight = maxOf(
            if (hasLyrics) maxHeight - 28.dp else maxHeight,
            artSide + 520.dp,
        )
        val gradientEndPx = with(LocalDensity.current) { sectionHeight.toPx() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // El degradado forma parte del contenido: se desplaza con él.
                .background(
                    Brush.verticalGradient(
                        colors = listOf(gradientTop, pageDark),
                        startY = 0f,
                        endY = gradientEndPx,
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sectionHeight)
                    .padding(horizontal = 24.dp),
            ) {
                // ---------- Barra superior ----------
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IconChevronDown, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val album = song.album?.takeIf { it.isNotBlank() }
                        Text(
                            text = if (album != null) "Reproduciendo desde Álbum" else "Reproduciendo desde tu biblioteca",
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = album ?: song.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOptionsClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IconKebab, contentDescription = "Más opciones", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }

                Spacer(Modifier.height(6.dp))

                // ---------- Portada ----------
                com.frikimusic.ui.components.DotSwapArtwork(
                    url = song.thumbnailUrl,
                    contentDescription = song.title,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(14.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )

                // ---------- Línea de letra actual bajo la portada ----------
                if (hasLyrics) {
                    Spacer(Modifier.weight(1f))
                    Crossfade(
                        targetState = currentLine,
                        animationSpec = tween(300),
                        label = "spotifyCurrentLine",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                    ) { line ->
                        Text(
                            text = line,
                            color = Color.White,
                            fontSize = 18.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // ---------- Título, artista y guardar ----------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artist,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLiked) {
                            Icon(IconCheckDisc, contentDescription = "Guardada", tint = SpotifyGreen, modifier = Modifier.size(32.dp))
                            Icon(IconCheckMark, contentDescription = null, tint = Color.Black, modifier = Modifier.size(32.dp))
                        } else {
                            Icon(IconAddCircle, contentDescription = "Guardar", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // ---------- Barra de progreso ----------
                SpotifySeekBar(
                    fraction = fraction,
                    onChange = { dragFraction = it },
                    onFinish = { value ->
                        dragFraction = null
                        if (duration > 0L) {
                            val target = (value * duration).toLong().coerceIn(0L, duration)
                            pendingSeekMs = target
                            onSeek(target)
                        }
                    },
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = spotifyTime(shownMs),
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = spotifyTime(duration),
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.End,
                        )
                    }
                    com.frikimusic.ui.components.MixingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Spacer(Modifier.weight(1f))

                // ---------- Controles: aleatorio, anterior, play/pausa, siguiente, temporizador ----------
                Row(
                    modifier = Modifier
                        .bleedHorizontal(10.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Aleatorio (toque) / Repetir (mantener)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { latestShuffle() },
                                    onLongPress = { latestRepeat() },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IconShuffle,
                            contentDescription = "Aleatorio",
                            tint = if (isShuffled) SpotifyGreen else Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                        if (isShuffled) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = (-3).dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(SpotifyGreen)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onSkipPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IconPrevious,
                            contentDescription = "Anterior",
                            tint = if (hasPrevious) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isLoadingPlayback -> CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp),
                            )
                            isPlaying -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(width = 5.dp, height = 20.dp).clip(RoundedCornerShape(1.5.dp)).background(Color.Black))
                                Box(Modifier.size(width = 5.dp, height = 20.dp).clip(RoundedCornerShape(1.5.dp)).background(Color.Black))
                            }
                            else -> Icon(IconPlay, contentDescription = "Reproducir", tint = Color.Black, modifier = Modifier.size(36.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onSkipNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IconNext,
                            contentDescription = "Siguiente",
                            tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTimerClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IconTimer,
                            contentDescription = "Temporizador de apagado",
                            tint = if (isSleepTimerActive) SpotifyGreen else Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // ---------- Fila inferior: dispositivos, compartir, cola ----------
                Row(
                    modifier = Modifier
                        .bleedHorizontal(10.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOutputClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IconDevices, contentDescription = "Conectar a un dispositivo", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onShare),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IconShare, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onQueueClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IconQueue, contentDescription = "Cola", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
            }

            // ---------- Tarjeta "Vista previa de la letra" ----------
            if (hasLyrics) {
                SpotifyLyricsPreviewCard(
                    lyrics = lyrics,
                    currentIndex = currentLyricIndex,
                    cardTop = cardTop,
                    cardBottom = cardBottom,
                    lyricTint = lyricTint,
                    onOpenLyrics = onLyricsClick,
                )
            }
            // ---------- Tarjeta "Acerca del artista" ----------
            if (artistAbout != null && (artistAbout.imageUrl != null || !artistAbout.biography.isNullOrBlank())) {
                Spacer(Modifier.height(12.dp))
                SpotifyArtistAboutCard(
                    about = artistAbout,
                    cardBase = lerp(pageDark, Color.White, 0.10f),
                    onArtistClick = onArtistClick,
                )
            }
            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(32.dp)
            )
        }
    }
}

/** Deja que el contenido se extienda [amount] a cada lado para alinear iconos con el borde visual. */
private fun Modifier.bleedHorizontal(amount: Dp): Modifier = layout { measurable, constraints ->
    val extra = (amount * 2).roundToPx()
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-amount.roundToPx(), 0)
    }
}

@Composable
private fun SpotifySeekBar(
    fraction: Float,
    onChange: (Float) -> Unit,
    onFinish: (Float) -> Unit,
) {
    val latestChange by rememberUpdatedState(onChange)
    val latestFinish by rememberUpdatedState(onFinish)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) latestFinish((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                var last = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (size.width > 0) last = (offset.x / size.width).coerceIn(0f, 1f)
                        latestChange(last)
                    },
                    onDragEnd = { latestFinish(last) },
                    onDragCancel = { latestFinish(last) },
                    onHorizontalDrag = { change, _ ->
                        if (size.width > 0) last = (change.position.x / size.width).coerceIn(0f, 1f)
                        latestChange(last)
                        change.consume()
                    },
                )
            }
            .drawBehind {
                val trackHeight = 4.dp.toPx()
                val knobRadius = 6.dp.toPx()
                val y = size.height / 2f
                val radius = CornerRadius(trackHeight / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(0f, y - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = radius,
                )
                val activeWidth = size.width * fraction
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, y - trackHeight / 2f),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = radius,
                )
                drawCircle(
                    color = Color.White,
                    radius = knobRadius,
                    center = Offset(activeWidth.coerceIn(knobRadius, size.width - knobRadius), y),
                )
            }
    )
}

@Composable
private fun SpotifyLyricsPreviewCard(
    lyrics: List<LyricsLine>,
    currentIndex: Int,
    cardTop: Color,
    cardBottom: Color,
    lyricTint: Color,
    onOpenLyrics: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex, lyrics.size) {
        if (lyrics.isEmpty()) return@LaunchedEffect
        if (currentIndex in lyrics.indices) {
            // La línea anterior queda arriba y la actual justo debajo.
            listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
        } else {
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
            .clickable(onClick = onOpenLyrics)
            .padding(bottom = 16.dp),
    ) {
        Text(
            text = "Vista previa de la letra",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )

        // Zona de letra con desvanecido en el borde inferior.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(262.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.72f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(lyrics) { index, line ->
                    val isCurrent = index == currentIndex
                    val textSize by animateFloatAsState(
                        targetValue = if (isCurrent) 23f else 20f,
                        animationSpec = tween(300),
                        label = "spotifyPreviewSize",
                    )
                    val color by animateColorAsState(
                        targetValue = if (isCurrent) Color.White else lyricTint,
                        animationSpec = tween(300),
                        label = "spotifyPreviewColor",
                    )
                    Text(
                        text = if (line.isInstrumental || line.text.isBlank()) "♪" else line.text,
                        color = color,
                        fontSize = textSize.sp,
                        lineHeight = (textSize * 1.2f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Botón "Mostrar la letra"
        Box(
            modifier = Modifier
                .padding(start = 16.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .clickable(onClick = onOpenLyrics)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Mostrar la letra",
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SpotifyArtistAboutCard(
    about: ArtistAbout,
    cardBase: Color,
    onArtistClick: () -> Unit,
) {
    var expanded by remember(about.name) { mutableStateOf(false) }
    val bio = about.biography?.trim().orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(cardBase)
            .clickable(onClick = onArtistClick),
    ) {
        // Foto con el título encima.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(Color.White.copy(alpha = 0.06f)),
        ) {
            if (about.imageUrl != null) {
                AsyncImage(
                    model = about.imageUrl,
                    contentDescription = about.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Degradado para que el título se lea sobre cualquier foto.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.60f), Color.Transparent)
                        )
                    )
            )
            Text(
                text = "Acerca del artista",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
            )
        }

        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = about.name,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (bio.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = bio,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (expanded) "Mostrar menos" else "Mostrar más",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp),
                )
                about.sourceLabel?.takeIf { it.isNotBlank() }?.let { source ->
                    Text(
                        text = "Fuente: $source",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Botón "Ver artista" (contorno, como el botón Seguir de Spotify).
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable(onClick = onArtistClick)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Ver artista",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun spotifyTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}
