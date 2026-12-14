/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.toBitmap
import com.frikimusic.data.model.WrappedCountries
import com.frikimusic.ui.theme.extractMostFrequentColor
import com.frikimusic.ui.theme.toneFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.WrappedArtist
import com.frikimusic.data.model.WrappedData
import com.frikimusic.data.model.WrappedGenre
import com.frikimusic.data.model.WrappedSong
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.repository.WrappedSongPreview
import com.frikimusic.ui.theme.rememberArtworkTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val PAGE_MS = 7000
internal const val WEB_LABEL = "frikimusic.org"
internal const val BRAND_GLYPH = "フ"
private const val PHOTO_AGENT = "FrikiMusic/1.0 (artist profile image)"
internal val WrappedInk = Color(0xFF07050D)
internal val Lime = Color(0xFFD7FF4A)
internal val SpanishLocale = Locale("es")

private enum class WrappedPage { Intro, Minutes, TopArtist, TopArtists, Countries, TopSong, TopSongs, Genres, Habits, Streak, Summary }

private class WrappedPalette(
    val base: Color,
    val blobs: List<Color>,
    val accent: Color,
    val soft: Color,
)

private val IntroPalette = WrappedPalette(
    Color(0xFF0C0618), listOf(Color(0xFF7A4DFF), Color(0xFFC6FF3D), Color(0xFF2FC9FF)), Lime, Color(0xFFD9CCFF),
)
private val MinutesPalette = WrappedPalette(
    Color(0xFF06140E), listOf(Color(0xFF16E08A), Color(0xFF2A6BFF), Color(0xFFD7FF4A)), Lime, Color(0xFFBFFFE2),
)
private val ArtistPalette = WrappedPalette(
    Color(0xFF0B0712), listOf(Color(0xFF7A4DFF), Color(0xFFFF4FA3)), Lime, Color(0xFFE6DDFF),
)
private val ArtistsPalette = WrappedPalette(
    Color(0xFF16061C), listOf(Color(0xFFFF4FA3), Color(0xFF7B4DFF), Color(0xFFFFA63D)), Color(0xFFFFC2EA), Color(0xFFFFD9F2),
)
private val CountriesPalette = WrappedPalette(
    Color(0xFF07121A), listOf(Color(0xFF2FC9FF), Color(0xFF7A4DFF), Color(0xFF16E08A)), Lime, Color(0xFFCFEFFF),
)
private val PaletteOrder = listOf(
    "Intro", "Minutes", "TopArtist", "TopArtists", "Countries",
    "TopSong", "TopSongs", "Genres", "Habits", "Streak", "Summary",
)
private val LocalCoverColors = staticCompositionLocalOf { emptyList<Color>() }

private fun mixedPalette(palette: WrappedPalette, order: Int, covers: List<Color>): WrappedPalette {
    if (covers.isEmpty()) return palette
    val pool = if (covers.size >= 3) covers else covers + covers.map { it.shiftHue(38f) } + covers.map { it.shiftHue(-38f) }
    val ordered = if ((order / pool.size) % 2 == 0) pool else pool.reversed()
    val start = order % pool.size
    val rotated = ordered.drop(start) + ordered.take(start)
    return WrappedPalette(
        base = rotated.first().toneFor(0.07f, maxSaturation = 0.6f),
        blobs = rotated.take(3).map { it.toneFor(0.40f, maxSaturation = 0.8f) },
        accent = palette.accent,
        soft = palette.soft,
    )
}

private fun Color.shiftHue(degrees: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    hsl[0] = (hsl[0] + degrees + 360f) % 360f
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun paletteKey(page: WrappedPage): Int = PaletteOrder.indexOf(page.name)

private val SongPalette = WrappedPalette(
    Color(0xFF1A0A06), listOf(Color(0xFFFF6A3D), Color(0xFFFFC53D), Color(0xFFFF3D81)), Color(0xFFFFE36B), Color(0xFFFFD8C2),
)
private val SongsPalette = WrappedPalette(
    Color(0xFF060C1C), listOf(Color(0xFF2F6BFF), Color(0xFF2FE0D0), Color(0xFF9B6BFF)), Color(0xFF9CF5EA), Color(0xFFCFDBFF),
)
private val GenresPalette = WrappedPalette(
    Color(0xFF12061A), listOf(Color(0xFFFF5A3D), Color(0xFF7A4DFF), Color(0xFF2FE0D0)), Lime, Color(0xFFFFD9CF),
)
private val HabitsPalette = WrappedPalette(
    Color(0xFF0A0A1E), listOf(Color(0xFF5B3DFF), Color(0xFFFF4FD8), Color(0xFF3DFFB5)), Lime, Color(0xFFD5D0FF),
)
private val StreakPalette = WrappedPalette(
    Color(0xFF12080C), listOf(Color(0xFFFF4D4D), Color(0xFFFFB13D), Color(0xFF9B4DFF)), Color(0xFFFFD36B), Color(0xFFFFD9D0),
)
private val SummaryPalette = WrappedPalette(
    Color(0xFF0C0618), listOf(Color(0xFF7A4DFF), Color(0xFFC6FF3D), Color(0xFFFF4FA3)), Lime, Color(0xFFD9CCFF),
)

private fun paletteName(palette: WrappedPalette): String =
    WrappedPage.entries.first { paletteFor(it) === palette }.name

private fun paletteFor(page: WrappedPage): WrappedPalette = when (page) {
    WrappedPage.Intro -> IntroPalette
    WrappedPage.Minutes -> MinutesPalette
    WrappedPage.TopArtist -> ArtistPalette
    WrappedPage.TopArtists -> ArtistsPalette
    WrappedPage.Countries -> CountriesPalette
    WrappedPage.TopSong -> SongPalette
    WrappedPage.TopSongs -> SongsPalette
    WrappedPage.Genres -> GenresPalette
    WrappedPage.Habits -> HabitsPalette
    WrappedPage.Streak -> StreakPalette
    WrappedPage.Summary -> SummaryPalette
}

private fun pagesFor(data: WrappedData, hasCountries: Boolean): List<WrappedPage> = buildList {
    add(WrappedPage.Intro)
    add(WrappedPage.Minutes)
    if (data.topArtists.isNotEmpty()) add(WrappedPage.TopArtist)
    if (data.topArtists.size >= 2) add(WrappedPage.TopArtists)
    if (hasCountries) add(WrappedPage.Countries)
    if (data.topSongs.isNotEmpty()) add(WrappedPage.TopSong)
    if (data.topSongs.size >= 2) add(WrappedPage.TopSongs)
    if (!data.topGenres.isNullOrEmpty()) add(WrappedPage.Genres)
    add(WrappedPage.Habits)
    if (data.longestStreak >= 2 || data.newArtists > 0) add(WrappedPage.Streak)
    add(WrappedPage.Summary)
}

fun wrappedMonthName(month: Int): String =
    java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, SpanishLocale)
        .replaceFirstChar { it.titlecase(SpanishLocale) }

fun wrappedMonthLabel(key: String): String {
    val parts = key.split("-")
    val year = parts.getOrNull(0) ?: return key
    val month = parts.getOrNull(1)?.toIntOrNull() ?: return key
    return "${wrappedMonthName(month)} $year"
}

@Composable
fun WrappedScreen(data: WrappedData, preview: WrappedSongPreview, countries: WrappedCountries?, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        WrappedContent(data = data, preview = preview, countries = countries, onDismiss = onDismiss)
    }
}

@Composable
private fun WrappedContent(data: WrappedData, preview: WrappedSongPreview, countries: WrappedCountries?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasCountries = (countries?.total ?: 0) > 0
    val pages = remember(data, hasCountries) { pagesFor(data, hasCountries) }
    var index by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    var sharePause by remember { mutableStateOf(false) }
    val paused = holding || sharePause
    val progress = remember(index) { Animatable(0f) }
    val page = pages[index]
    val layer = rememberGraphicsLayer()
    var pendingSave by remember { mutableStateOf<Bitmap?>(null) }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val bitmap = pendingSave
        pendingSave = null
        if (bitmap != null) {
            val saved = granted && saveWrappedImage(context, bitmap, "FrikiMusic_${data.monthKey}_${System.currentTimeMillis()}")
            Toast.makeText(
                context,
                if (saved) "Imagen guardada en la galería" else "No se pudo guardar la imagen",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    fun saveOrRequest(bitmap: Bitmap) {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingSave = bitmap
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        val saved = saveWrappedImage(context, bitmap, "FrikiMusic_${data.monthKey}_${System.currentTimeMillis()}")
        Toast.makeText(
            context,
            if (saved) "Imagen guardada en la galería" else "No se pudo guardar la imagen",
            Toast.LENGTH_SHORT,
        ).show()
    }

    LaunchedEffect(index, paused) {
        if (paused || index >= pages.lastIndex) return@LaunchedEffect
        val remaining = 1f - progress.value
        progress.animateTo(1f, tween((PAGE_MS * remaining).toInt().coerceAtLeast(1), easing = LinearEasing))
        index += 1
    }

    val topSong = data.topSongs.firstOrNull()
    val previewPlaying by preview.isPlaying.collectAsState()

    var foreground by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { foreground = false }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { foreground = true }
    LaunchedEffect(topSong?.songId, foreground) {
        if (topSong == null) return@LaunchedEffect
        if (foreground) {
            if (preview.ensureCached(topSong)) preview.play(topSong)
        } else {
            preview.pause()
        }
    }
    DisposableEffect(Unit) { onDispose { preview.stop() } }

    val artistUrl = data.topArtists.firstOrNull()?.thumbnailUrl
    val songUrl = data.topSongs.firstOrNull()?.thumbnailUrl
    val artistAccent by rememberArtworkTint(artistUrl, fallback = Color(0xFF2F3E5C), userAgent = PHOTO_AGENT, rich = true)
    val songAccent by rememberArtworkTint(songUrl, fallback = Color(0xFF4A2F5C), userAgent = PHOTO_AGENT, rich = true)
    val coverColors = (0 until 5).mapNotNull { slot ->
        val url = data.topSongs.getOrNull(slot)?.thumbnailUrl?.takeIf { it.isNotBlank() }
        val color by rememberArtworkAccentFrom(url)
        color
    }.distinct()
    val backdrop by animateColorAsState(
        mixedPalette(paletteFor(page), paletteKey(page), coverColors).base,
        tween(600),
        label = "wrappedBackdrop",
    )

    Box(modifier = Modifier.fillMaxSize().background(backdrop)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pages.size) {
                    detectTapGestures(
                        onPress = {
                            holding = true
                            tryAwaitRelease()
                            holding = false
                        },
                        onTap = { offset ->
                            sharePause = false
                            if (offset.x < size.width * 0.3f) {
                                if (index > 0) index -= 1
                            } else if (index < pages.lastIndex) {
                                index += 1
                            }
                        },
                    )
                }
        )

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                pages.indices.forEach { i ->
                    val fill = when {
                        i < index -> 1f
                        i == index -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.White))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = Color.White)
                }
            }

            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val cardHeight = minOf(maxHeight, maxWidth * (16f / 9f))
                val cardWidth = cardHeight * (9f / 16f)
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .clip(RoundedCornerShape(22.dp))
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                ) {
                    CompositionLocalProvider(LocalCoverColors provides coverColors) {
                        AnimatedContent(
                            targetState = index,
                            transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(260)) },
                            label = "wrappedPage",
                        ) { current ->
                            val target = pages[current]
                            val tint = if (target == WrappedPage.TopSong || target == WrappedPage.TopSongs) songAccent else artistAccent
                            when (target) {
                                WrappedPage.Intro -> IntroPage(data, tint)
                                WrappedPage.Minutes -> MinutesPage(data, tint)
                                WrappedPage.TopArtist -> TopArtistPage(data, data.topArtists.first(), tint)
                                WrappedPage.TopArtists -> TopArtistsPage(data, data.topArtists, tint)
                                WrappedPage.Countries -> CountriesPage(data, countries, tint)
                                WrappedPage.TopSong -> TopSongPage(data, data.topSongs.first(), tint, previewPlaying)
                                WrappedPage.TopSongs -> TopSongsPage(data, data.topSongs, tint)
                                WrappedPage.Genres -> GenresPage(data, tint)
                                WrappedPage.Habits -> HabitsPage(data, tint)
                                WrappedPage.Streak -> StreakPage(data, tint)
                                WrappedPage.Summary -> SummaryPage(data, tint)
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            sharePause = true
                            scope.launch {
                                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                                saveOrRequest(bitmap)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Descargar", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            sharePause = true
                            scope.launch {
                                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                                shareWrappedImage(
                                    context,
                                    bitmap,
                                    "Mi ${wrappedMonthLabel(data.monthKey)} en FrikiMusic — https://$WEB_LABEL/",
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Compartir", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Aurora(palette: WrappedPalette, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "auroraPhase",
    )
    val colors = palette.blobs
    Canvas(modifier.background(palette.base)) {
        val w = size.width
        val h = size.height
        colors.forEachIndexed { i, color ->
            val a = phase + i * 2.2f
            val center = Offset(
                x = w * (0.5f + 0.42f * cos(a)),
                y = h * (0.18f + 0.3f * (i % 3)) + h * 0.12f * sin(a * 2f),
            )
            val radius = w * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.78f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.6f to Color.Transparent,
                1f to palette.base.copy(alpha = 0.7f),
            )
        )
    }
}

private fun Modifier.pagePadding(): Modifier =
    this.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 78.dp, bottom = 54.dp)

@Composable
private fun Stage(
    data: WrappedData,
    palette: WrappedPalette,
    tint: Color?,
    aurora: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val mixed = mixedPalette(
        palette,
        PaletteOrder.indexOf(paletteName(palette)),
        LocalCoverColors.current.ifEmpty { listOfNotNull(tint) },
    )
    Box(Modifier.fillMaxSize()) {
        if (aurora) {
            Aurora(mixed, Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(mixed.base))
        }
        content()
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 20.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column {
                Text(
                    text = "${wrappedMonthName(data.month)} ${data.year}",
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
                    color = Color.White,
                )
                Spacer(Modifier.height(2.dp))
                SmallCaps("Resumen mensual", color = Color.White.copy(alpha = 0.62f), size = 10.sp)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = BRAND_GLYPH,
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black),
                        color = Color.White,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "FrikiMusic",
                        style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = WEB_LABEL,
                    style = TextStyle(fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.66f),
                )
            }
        }
    }
}

@Composable
internal fun photoRequest(url: String): ImageRequest {
    val context = LocalContext.current
    return remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .httpHeaders(NetworkHeaders.Builder().apply { this["User-Agent"] = PHOTO_AGENT }.build())
            .allowHardware(false)
            .build()
    }
}

@Composable
internal fun Reveal(delayMillis: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "wrappedReveal",
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 36.dp.toPx()
        }
    ) { content() }
}

@Composable
internal fun rememberCountUp(target: Int, durationMillis: Int = 1500, startDelay: Long = 300L): Int {
    val animation = remember { Animatable(0f) }
    LaunchedEffect(target) {
        delay(startDelay)
        animation.animateTo(target.toFloat(), tween(durationMillis, easing = FastOutSlowInEasing))
    }
    return animation.value.toInt()
}

@Composable
internal fun SmallCaps(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.74f),
    size: TextUnit = 12.sp,
) {
    Text(
        text = text.uppercase(SpanishLocale),
        style = TextStyle(fontSize = size, letterSpacing = 2.2.sp, fontWeight = FontWeight.Bold),
        color = color,
        modifier = modifier,
    )
}

@Composable
internal fun Pill(text: String, background: Color, modifier: Modifier = Modifier, contentColor: Color = Color.Black) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = text.uppercase(SpanishLocale),
            style = TextStyle(fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.ExtraBold),
            color = contentColor,
        )
    }
}

@Composable
internal fun FitText(
    text: String,
    maxSize: TextUnit,
    modifier: Modifier = Modifier,
    sizeFrom: String = text,
    lines: Int = 1,
    tracking: TextUnit = (-1.5).sp,
    weight: FontWeight = FontWeight.Black,
    color: Color = Color.White,
    textAlign: TextAlign? = null,
) {
    BoxWithConstraints(modifier) {
        val perLine = (sizeFrom.length / lines.toFloat()).coerceAtLeast(1f)
        val fitted = minOf(maxSize.value, maxWidth.value / (perLine * 0.56f)).sp
        Text(
            text = text,
            fontSize = fitted,
            lineHeight = fitted * 0.98f,
            fontWeight = weight,
            letterSpacing = tracking,
            color = color,
            maxLines = lines,
            softWrap = lines > 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
        )
    }
}

internal fun formatCount(value: Int): String = NumberFormat.getIntegerInstance(SpanishLocale).format(value)

private fun formatListening(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "$hours h $minutes min"
        hours > 0 -> "$hours h"
        else -> "${minutes.coerceAtLeast(1)} min"
    }
}

private fun intensityLabel(minutes: Int): String = when {
    minutes < 30 -> "Calentando motores"
    minutes < 180 -> "Buen ritmo"
    minutes < 600 -> "Modo intenso"
    else -> "Imparable"
}

@Composable
private fun StatBlock(value: String, label: String, soft: Color) {
    Column {
        Text(
            text = value,
            style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
            color = Color.White,
        )
        SmallCaps(label, color = soft.copy(alpha = 0.75f), size = 10.sp)
    }
}

@Composable
private fun IntroPage(data: WrappedData, tint: Color) {
    Stage(data, IntroPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.Center,
        ) {
            Reveal(0) { Pill(if (data.inProgress) "Tu mes hasta ahora" else "Tu mes en música", Lime) }
            Spacer(Modifier.height(22.dp))
            Reveal(150) {
                FitText(
                    text = wrappedMonthName(data.month).uppercase(SpanishLocale),
                    maxSize = 84.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Reveal(320) {
                Text(
                    text = data.year.toString(),
                    style = TextStyle(
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-3).sp,
                        color = Lime,
                        drawStyle = Stroke(width = 3f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun MinutesPage(data: WrappedData, tint: Color) {
    val minutes = (data.totalSeconds / 60).toInt()
    val shown = rememberCountUp(minutes)
    val previous = data.previousTotalSeconds
    val previousMonth = if (data.month == 1) 12 else data.month - 1
    Stage(data, MinutesPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Reveal(0) { Pill(intensityLabel(minutes), Lime) }
                Spacer(Modifier.height(18.dp))
                Reveal(100) { SmallCaps("Este mes escuchaste", color = MinutesPalette.soft) }
                Spacer(Modifier.height(4.dp))
                FitText(
                    text = formatCount(shown),
                    sizeFrom = formatCount(minutes),
                    maxSize = 120.sp,
                    tracking = (-5).sp,
                    color = MinutesPalette.accent,
                    modifier = Modifier.fillMaxWidth(),
                )
                Reveal(500) {
                    Text(
                        text = "minutos",
                        style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black),
                        color = Color.White,
                    )
                }
                Reveal(620) {
                    Text(
                        text = formatListening(data.totalSeconds.toInt()),
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        color = MinutesPalette.soft,
                    )
                }
                if (previous != null && previous > 0L) {
                    val change = ((data.totalSeconds - previous) * 100f / previous).roundToInt()
                    if (change != 0) {
                        Reveal(800, modifier = Modifier.padding(top = 16.dp)) {
                            Text(
                                text = if (change > 0) {
                                    "Un $change % más que en ${wrappedMonthName(previousMonth).lowercase(SpanishLocale)}"
                                } else {
                                    "Un ${abs(change)} % menos que en ${wrappedMonthName(previousMonth).lowercase(SpanishLocale)}"
                                },
                                style = TextStyle(fontSize = 14.sp),
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                    }
                }
            }
            Reveal(1000) {
                Column {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatBlock(formatCount(data.uniqueSongs), "canciones", MinutesPalette.soft)
                        StatBlock(formatCount(data.uniqueArtists), "artistas", MinutesPalette.soft)
                        StatBlock("${data.activeDays}/${data.daysInMonth}", "días activos", MinutesPalette.soft)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopArtistPage(data: WrappedData, artist: WrappedArtist, tint: Color) {
    val zoomProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { zoomProgress.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    Stage(data, ArtistPalette, tint, aurora = false) {
        if (artist.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = photoRequest(artist.thumbnailUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val zoom = 1.14f - 0.14f * zoomProgress.value
                        scaleX = zoom
                        scaleY = zoom
                        alpha = zoomProgress.value
                    },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.2f to Color.Transparent,
                        0.5f to Color.Transparent,
                        0.8f to WrappedInk.copy(alpha = 0.92f),
                        1f to WrappedInk,
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 54.dp),
        ) {
            Reveal(300) { Pill("N.º 1 del mes", Lime) }
            Spacer(Modifier.height(12.dp))
            Reveal(380) { SmallCaps("Tu artista del mes", color = Color.White.copy(alpha = 0.8f)) }
            Spacer(Modifier.height(8.dp))
            Reveal(450) {
                FitText(text = artist.name, maxSize = 64.sp, lines = 2, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            Reveal(650) {
                Text(
                    text = "${formatCount(artist.plays)} reproducciones  ·  ${formatListening(artist.listenedSeconds)}",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }
    }
}

@Composable
private fun TopArtistsPage(data: WrappedData, artists: List<WrappedArtist>, tint: Color) {
    Stage(data, ArtistsPalette, tint) {
        Column(modifier = Modifier.pagePadding()) {
            Reveal(0) { SmallCaps("Tus artistas", color = ArtistsPalette.soft) }
            Reveal(120) {
                Text(
                    text = "Top ${artists.size}",
                    style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp),
                    color = ArtistsPalette.accent,
                )
            }
            Spacer(Modifier.height(14.dp))
            artists.forEachIndexed { i, artist ->
                Reveal(300 + i * 120, modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${i + 1}",
                            style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black),
                            color = ArtistsPalette.accent,
                            modifier = Modifier.width(34.dp),
                        )
                        AsyncImage(
                            model = photoRequest(artist.thumbnailUrl),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatListening(artist.listenedSeconds),
                                style = TextStyle(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSongPage(data: WrappedData, song: WrappedSong, tint: Color, playing: Boolean) {
    Stage(data, SongPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.Center,
        ) {
            Reveal(0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallCaps("Tu canción del mes", color = SongPalette.soft)
                    if (playing) {
                        Spacer(Modifier.width(10.dp))
                        EqualizerBars(SongPalette.accent)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Reveal(200) {
                AsyncImage(
                    model = photoRequest(song.thumbnailUrl.artworkAtSize(768)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .aspectRatio(1f)
                        .rotate(-3f)
                        .shadow(28.dp, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.1f)),
                )
            }
            Spacer(Modifier.height(24.dp))
            Reveal(420) {
                FitText(text = song.title, maxSize = 38.sp, lines = 2, modifier = Modifier.fillMaxWidth(), color = SongPalette.accent)
            }
            Spacer(Modifier.height(6.dp))
            Reveal(540) {
                Text(
                    text = song.artist,
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Reveal(660) { Pill("${formatCount(song.plays)} reproducciones", Color.White) }
        }
    }
}

@Composable
private fun EqualizerBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val speeds = listOf(520, 380, 610, 450)
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        speeds.forEachIndexed { i, ms ->
            val level by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Reverse),
                label = "eq$i",
            )
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(level)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun TopSongsPage(data: WrappedData, songs: List<WrappedSong>, tint: Color) {
    Stage(data, SongsPalette, tint) {
        Column(modifier = Modifier.pagePadding()) {
            Reveal(0) { SmallCaps("Tus canciones", color = SongsPalette.soft) }
            Reveal(120) {
                Text(
                    text = "Top ${songs.size}",
                    style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp),
                    color = SongsPalette.accent,
                )
            }
            Spacer(Modifier.height(14.dp))
            songs.forEachIndexed { i, song ->
                Reveal(300 + i * 120, modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${i + 1}",
                            style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black),
                            color = SongsPalette.accent,
                            modifier = Modifier.width(34.dp),
                        )
                        AsyncImage(
                            model = photoRequest(song.thumbnailUrl.artworkAtSize(192)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.12f)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artist,
                                style = TextStyle(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${song.plays}×",
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = SongsPalette.accent,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

private val WeekdayNames = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
private val WeekdayLetters = listOf("L", "M", "X", "J", "V", "S", "D")

private fun dayPartLabel(hour: Int): String = when (hour) {
    in 5..11 -> "Mañanas"
    in 12..17 -> "Tardes"
    in 18..23 -> "Noches"
    else -> "Madrugadas"
}

@Composable
private fun GrowingBar(fraction: Float, index: Int, highlighted: Boolean, accent: Color, modifier: Modifier = Modifier) {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500)
        on = true
    }
    val height by animateFloatAsState(
        targetValue = if (on) fraction.coerceIn(0.03f, 1f) else 0.03f,
        animationSpec = tween(800, delayMillis = index * 24, easing = FastOutSlowInEasing),
        label = "wrappedBar",
    )
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(height)
                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .background(if (highlighted) accent else Color.White.copy(alpha = 0.3f))
        )
    }
}

@Composable
private fun HabitsPage(data: WrappedData, tint: Color) {
    val hourMax = (data.hourSeconds.maxOrNull() ?: 1L).coerceAtLeast(1L)
    val weekMax = (data.weekdaySeconds.maxOrNull() ?: 1L).coerceAtLeast(1L)
    val strongDay = data.weekdaySeconds.indices.maxByOrNull { data.weekdaySeconds[it] } ?: 0
    Stage(data, HabitsPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Reveal(0) { SmallCaps("Cuándo escuchas", color = HabitsPalette.soft) }
                Reveal(150) {
                    Text(
                        text = "%02d:00".format(data.peakHour),
                        style = TextStyle(fontSize = 84.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp),
                        color = HabitsPalette.accent,
                    )
                }
                Reveal(300) {
                    Text(
                        text = "Tu hora punta  ·  ${dayPartLabel(data.peakHour)}",
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                }
            }
            Reveal(450) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(96.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        data.hourSeconds.forEachIndexed { hour, seconds ->
                            GrowingBar(
                                fraction = seconds.toFloat() / hourMax,
                                index = hour,
                                highlighted = hour == data.peakHour,
                                accent = HabitsPalette.accent,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf("0h", "6h", "12h", "18h", "23h").forEach {
                            Text(it, style = TextStyle(fontSize = 11.sp), color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }
            Reveal(700) {
                Column {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                    Spacer(Modifier.height(14.dp))
                    SmallCaps("Tu día fuerte", color = HabitsPalette.soft, size = 11.sp)
                    Text(
                        text = WeekdayNames[strongDay].replaceFirstChar { it.titlecase(SpanishLocale) },
                        style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
                        color = Color.White,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        data.weekdaySeconds.forEachIndexed { day, seconds ->
                            GrowingBar(
                                fraction = seconds.toFloat() / weekMax,
                                index = day,
                                highlighted = day == strongDay,
                                accent = HabitsPalette.accent,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeekdayLetters.forEach {
                            Text(
                                it,
                                style = TextStyle(fontSize = 11.sp),
                                color = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakPage(data: WrappedData, tint: Color) {
    val streak = rememberCountUp(data.longestStreak, durationMillis = 1100)
    val discovered = rememberCountUp(data.newArtists, durationMillis = 1100, startDelay = 900L)
    Stage(data, StreakPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Reveal(0) { SmallCaps("Constancia", color = StreakPalette.soft) }
                Text(
                    text = "$streak",
                    style = TextStyle(fontSize = 120.sp, fontWeight = FontWeight.Black, letterSpacing = (-6).sp),
                    color = StreakPalette.accent,
                )
                Reveal(400) {
                    Text(
                        text = if (data.longestStreak == 1) "día seguido" else "días seguidos",
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black),
                        color = Color.White,
                    )
                }
                Reveal(600, modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "Escuchaste música ${data.activeDays} de ${data.daysInMonth} días.",
                        style = TextStyle(fontSize = 14.sp),
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
            if (data.newArtists > 0) {
                Reveal(900) {
                    Column {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                        Spacer(Modifier.height(16.dp))
                        SmallCaps("Descubrimientos", color = StreakPalette.soft)
                        Text(
                            text = "$discovered",
                            style = TextStyle(fontSize = 72.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp),
                            color = Color.White,
                        )
                        Text(
                            text = if (data.newArtists == 1) "artista nuevo este mes" else "artistas nuevos este mes",
                            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreBar(genre: WrappedGenre, highlighted: Boolean, accent: Color) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
        started = true
    }
    val fill by animateFloatAsState(
        targetValue = if (started) genre.percent / 100f else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "wrappedGenreBar",
    )
    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = genre.name,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${genre.percent} %",
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black),
                color = if (highlighted) accent else Color.White.copy(alpha = 0.8f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (highlighted) accent else Color.White.copy(alpha = 0.72f))
            )
        }
    }
}

@Composable
private fun GenresPage(data: WrappedData, tint: Color) {
    val genres = data.topGenres.orEmpty()
    val top = genres.firstOrNull()
    Stage(data, GenresPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Reveal(0) { Pill("Tu género del mes", Lime) }
                Spacer(Modifier.height(22.dp))
                if (top != null) {
                    Reveal(150) {
                        FitText(
                            text = top.name,
                            maxSize = 76.sp,
                            modifier = Modifier.fillMaxWidth(),
                            lines = if (top.name.length > 9) 2 else 1,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Reveal(300) {
                        Text(
                            text = "${top.percent} % de lo que escuchaste",
                            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                            color = GenresPalette.soft,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                genres.forEachIndexed { i, genre ->
                    Reveal(450 + i * 120) { GenreBar(genre, i == 0, GenresPalette.accent) }
                }
            }
        }
    }
}

@Composable
private fun SummaryPage(data: WrappedData, tint: Color) {
    val artist = data.topArtists.firstOrNull()
    Stage(data, SummaryPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Pill("Resumen de ${wrappedMonthName(data.month).lowercase(SpanishLocale)}", Lime)
                Spacer(Modifier.height(16.dp))
                if (artist != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = photoRequest(artist.thumbnailUrl),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.12f)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            SmallCaps("Artista del mes", color = SummaryPalette.soft, size = 10.sp)
                            Text(
                                text = artist.name,
                                style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatBlock(formatCount((data.totalSeconds / 60).toInt()), "minutos", SummaryPalette.soft)
                    StatBlock(formatCount(data.uniqueSongs), "canciones", SummaryPalette.soft)
                    StatBlock(formatCount(data.uniqueArtists), "artistas", SummaryPalette.soft)
                }
                data.topGenres.orEmpty().firstOrNull()?.let { genre ->
                    Spacer(Modifier.height(14.dp))
                    StatBlock(genre.name, "género principal", SummaryPalette.soft)
                }
            }
            Column {
                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                Spacer(Modifier.height(12.dp))
                SmallCaps("Top canciones", color = SummaryPalette.soft, size = 11.sp)
                Spacer(Modifier.height(6.dp))
                data.topSongs.take(5).forEachIndexed { i, song ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${i + 1}",
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black),
                            color = Lime,
                            modifier = Modifier.width(24.dp),
                        )
                        Text(
                            text = "${song.title}  ·  ${song.artist}",
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberArtworkAccentFrom(url: String?): State<Color?> {
    val context = LocalContext.current
    return produceState<Color?>(initialValue = null, url) {
        value = null
        if (url == null) return@produceState
        value = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(url.artworkAtSize(128))
                .size(128)
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            (result as? SuccessResult)?.image
                ?.toBitmap(width = 96, height = 96, config = Bitmap.Config.ARGB_8888)
                ?.let { extractMostFrequentColor(it, Color(0xFF4A2F5C)) }
        }
    }
}

private fun flagFor(code: String): String =
    code.uppercase(Locale.ROOT).map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

private fun countryName(code: String): String =
    Locale("", code).getDisplayCountry(SpanishLocale).ifBlank { code }

@Composable
private fun CountriesPage(data: WrappedData, countries: WrappedCountries?, tint: Color) {
    val rows = countries?.rows.orEmpty()
    val loading = countries != null && countries.checked < countries.total
    Stage(data, CountriesPalette, tint) {
        Column(
            modifier = Modifier.pagePadding(),
            verticalArrangement = Arrangement.Center,
        ) {
            Pill("Tus artistas por país", Lime)
            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    loading -> "Buscando… ${countries?.checked ?: 0} de ${countries?.total ?: 0}"
                    rows.isEmpty() -> "No se encontró el país de tus artistas"
                    rows.size == 1 -> "Escuchaste artistas de 1 país"
                    else -> "Escuchaste artistas de ${rows.size} países"
                },
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(18.dp))
            rows.take(6).forEachIndexed { i, row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${i + 1}",
                        style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Black),
                        color = Lime,
                        modifier = Modifier.width(26.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${countryName(row.code)} ${flagFor(row.code)}",
                            style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Black),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = row.artists.take(3).joinToString(" · "),
                            style = TextStyle(fontSize = 12.sp),
                            color = CountriesPalette.soft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (row.artists.size == 1) "1 artista" else "${row.artists.size} artistas",
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
            val unknown = countries?.unknown ?: 0
            if (unknown > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Sin país: $unknown",
                    style = TextStyle(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }
}

internal fun saveWrappedImage(context: Context, bitmap: Bitmap, name: String): Boolean = runCatching {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FrikiMusic")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
    val written = resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } ?: false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    written
}.getOrDefault(false)

internal fun shareWrappedImage(context: Context, bitmap: Bitmap, text: String) {
    runCatching {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "wrapped_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir resumen"))
    }
}

@Composable
fun WrappedMonthPickerDialog(
    months: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    onPickYear: () -> Unit = {},
) {
    val current = remember { java.time.YearMonth.now().let { "%04d-%02d".format(it.year, it.monthValue) } }
    val yearAvailable = remember { java.time.LocalDate.now().monthValue == 12 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resumen del mes") },
        text = {
            if (months.isEmpty()) {
                Text(
                    if (yearAvailable) "No hay resúmenes mensuales disponibles. Tu Wrapped del año sí está listo."
                    else "Todavía no hay suficientes reproducciones para armar tu resumen.",
                )
            } else {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    months.forEach { key ->
                        TextButton(onClick = { onPick(key) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (key == current) "${wrappedMonthLabel(key)}  ·  en curso" else wrappedMonthLabel(key),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        dismissButton = if (yearAvailable) {
            { TextButton(onClick = onPickYear) { Text("Wrapped del año") } }
        } else null,
    )
}
