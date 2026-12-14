/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.widget.Toast
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.frikimusic.data.model.*
import com.frikimusic.data.repository.WrappedSongPreview
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class YearPage(val base: Long, val a: Long, val b: Long) {
    Intro(0xFF0B0B10, 0xFFD7FF4A, 0xFF7A4DFF),
    FirstSong(0xFF140A2E, 0xFF2FE0D0, 0xFF7A4DFF),
    Minutes(0xFF04160F, 0xFF16E08A, 0xFFD7FF4A),
    Machine(0xFF0A0F2C, 0xFF4F8BFF, 0xFFFF4FD8),
    Months(0xFF1B0715, 0xFFFF4FA3, 0xFFFFA63D),
    Journey(0xFF1D0B04, 0xFFFF6A3D, 0xFFFFC53D),
    Receipt(0xFF101014, 0xFF9B6BFF, 0xFF2FC9FF),
    Card(0xFF12061F, 0xFFC6FF3D, 0xFFFF4FA3),
    Artists(0xFF071A1C, 0xFF2FE0D0, 0xFFD7FF4A),
    Genres(0xFF190A0A, 0xFFFF5A3D, 0xFF7A4DFF),
    Status(0xFF17051A, 0xFFFF4FD8, 0xFF5B3DFF),
    Age(0xFF06141F, 0xFF4FE0FF, 0xFFFFD84F),
    Summary(0xFF0B0B10, 0xFFD7FF4A, 0xFFFF4FA3),
}

private val MonthShort = listOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC")

@Composable
fun YearWrappedScreen(data: YearData, preview: WrappedSongPreview, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val pages = remember(data) {
            YearPage.entries.filter {
                when (it) {
                    YearPage.FirstSong -> data.firstSong != null
                    YearPage.Journey, YearPage.Receipt -> data.topSongs.isNotEmpty()
                    YearPage.Card, YearPage.Artists -> data.topArtists.isNotEmpty()
                    YearPage.Genres -> data.genres.isNotEmpty()
                    YearPage.Age -> data.age != null
                    else -> true
                }
            }
        }
        var index by remember { mutableIntStateOf(0) }
        var holding by remember { mutableStateOf(false) }
        var sharing by remember { mutableStateOf(false) }
        val paused = holding || sharing
        val progress = remember(index) { Animatable(0f) }
        val page = pages[index.coerceAtMost(pages.lastIndex)]
        val layer = rememberGraphicsLayer()

        LaunchedEffect(index, paused) {
            if (paused || index >= pages.lastIndex) return@LaunchedEffect
            progress.animateTo(1f, tween((8000 * (1f - progress.value)).toInt().coerceAtLeast(1), easing = LinearEasing))
            index++
        }
        val song = data.topSongs.firstOrNull()?.let { WrappedSong(it.id, it.title, it.artist, it.thumb, it.plays, it.seconds.toInt()) }
        val musical = page == YearPage.Journey || page == YearPage.Receipt
        LaunchedEffect(musical, paused) {
            if (song != null && musical && !paused) {
                if (preview.ensureCached(song)) preview.play(song)
            } else preview.pause()
        }
        DisposableEffect(Unit) { onDispose { preview.stop() } }

        Column(Modifier.fillMaxSize().background(Color(page.base)).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                pages.indices.forEach { i ->
                    val fill = if (i < index) 1f else if (i == index) progress.value else 0f
                    Box(Modifier.weight(1f).height(3.dp).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.White))
                    }
                }
            }
            IconButton(onDismiss, Modifier.align(Alignment.End).size(40.dp)) {
                Icon(Icons.Filled.Close, "Cerrar", tint = Color.White)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), Alignment.Center) {
                val h = minOf(maxHeight, maxWidth * (16f / 9f))
                Box(
                    Modifier.size(h * (9f / 16f), h)
                        .clip(RoundedCornerShape(22.dp))
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                        .pointerInput(pages.size) {
                            detectTapGestures(
                                onPress = { holding = true; tryAwaitRelease(); holding = false },
                                onTap = {
                                    sharing = false
                                    if (it.x < size.width * 0.3f) index = (index - 1).coerceAtLeast(0)
                                    else index = (index + 1).coerceAtMost(pages.lastIndex)
                                },
                            )
                        },
                ) {
                    AnimatedContent(
                        targetState = page,
                        transitionSpec = { (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 1.08f)) togetherWith fadeOut(tween(220)) },
                        label = "yearPage",
                    ) { YearCard(it, data) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(24.dp, 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val name = "FrikiMusic_Wrapped_${data.year}_${page.name}"
                OutlinedButton(
                    onClick = {
                        sharing = true
                        scope.launch {
                            val ok = saveWrappedImage(context, layer.toImageBitmap().asAndroidBitmap(), name)
                            Toast.makeText(context, if (ok) "Imagen guardada" else "No se pudo guardar", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    modifier = Modifier.weight(1f),
                ) { Text("Descargar", color = Color.White) }
                Button(
                    onClick = {
                        sharing = true
                        scope.launch {
                            shareWrappedImage(context, layer.toImageBitmap().asAndroidBitmap(), "Mi ${data.year} en FrikiMusic — https://$WEB_LABEL/")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.weight(1f),
                ) { Text("Compartir", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun TopoBackground(page: YearPage) {
    val phase by rememberInfiniteTransition(label = "topo").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "topoPhase",
    )
    Canvas(Modifier.fillMaxSize().background(Color(page.base))) {
        val w = size.width
        val h = size.height
        listOf(
            Color(page.a) to Offset(w * (0.8f + 0.2f * cos(phase)), h * (0.15f + 0.08f * sin(phase))),
            Color(page.b) to Offset(w * (0.2f - 0.2f * sin(phase)), h * (0.82f + 0.08f * cos(phase))),
        ).forEach { (color, c) ->
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), c, w * 0.9f), w * 0.9f, c)
            for (ring in 1..9) {
                val path = Path()
                for (step in 0..72) {
                    val t = step * (2 * PI).toFloat() / 72
                    val r = w * 0.11f * ring * (1f + 0.11f * sin(3 * t + phase + ring * 0.5f) + 0.06f * cos(5 * t - phase))
                    val x = c.x + r * cos(t)
                    val y = c.y + r * sin(t)
                    if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color.copy(alpha = 0.28f), style = Stroke(2.5f))
            }
        }
    }
}

@Composable
private fun T(text: String, size: TextUnit = 15.sp, color: Color = Color.White, weight: FontWeight = FontWeight.Medium, modifier: Modifier = Modifier, lines: Int = 3) {
    Text(text = text, modifier = modifier, color = color, fontSize = size, fontWeight = weight, lineHeight = size * 1.15f, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Art(url: String, modifier: Modifier) {
    AsyncImage(
        model = photoRequest(url.artworkAtSize(544)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.12f)),
    )
}

private fun dateText(millis: Long): String =
    DateTimeFormatter.ofPattern("d 'de' MMMM, HH:mm", SpanishLocale).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
private fun YearCard(page: YearPage, d: YearData) {
    val accent = Color(page.a)
    Box(Modifier.fillMaxSize()) {
        TopoBackground(page)
        Row(Modifier.fillMaxWidth().padding(22.dp, 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            T("$BRAND_GLYPH FrikiMusic", 16.sp, weight = FontWeight.Bold)
            T(if (d.isTest) "PRUEBA · ${d.year}" else "WRAPPED ${d.year}", 12.sp, accent, FontWeight.Black)
        }
        Column(
            Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 64.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            when (page) {
                YearPage.Intro -> {
                    Reveal(100) { FitText("TU ${d.year}", 80.sp, Modifier.fillMaxWidth()) }
                    Reveal(350) { FitText("WRAPPED", 80.sp, Modifier.fillMaxWidth(), color = accent) }
                    Spacer(Modifier.height(16.dp))
                    Reveal(700) { T("Todos tus meses, en una sola historia.", 18.sp) }
                }
                YearPage.FirstSong -> d.firstSong?.let { s ->
                    Reveal(0) { T("Así empezó tu año", 26.sp, accent, FontWeight.Black) }
                    Spacer(Modifier.height(20.dp))
                    Reveal(250) { Art(s.thumb, Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) }
                    Spacer(Modifier.height(18.dp))
                    Reveal(500) { T(s.title, 28.sp, weight = FontWeight.Black) }
                    Reveal(600) { T(s.artist, 17.sp) }
                    Reveal(800) { T(dateText(s.firstAt), 14.sp, accent) }
                }
                YearPage.Minutes -> {
                    val minutes = (d.seconds / 60).toInt()
                    T("Este año escuchaste", 20.sp)
                    FitText(formatCount(rememberCountUp(minutes)), 110.sp, Modifier.fillMaxWidth(), sizeFrom = formatCount(minutes), color = accent)
                    T("minutos", 34.sp, weight = FontWeight.Black)
                    Spacer(Modifier.height(24.dp))
                    Reveal(1600) { T("Son %.1f días sin parar.".format(d.seconds / 86400f), 17.sp) }
                    Reveal(1900) { T("${formatCount(d.plays)} reproducciones · ${d.activeDays} días con música · racha de ${d.streak}", 15.sp) }
                }
                YearPage.Machine -> {
                    val max = d.monthSeconds.max().coerceAtLeast(1)
                    val best = d.monthSeconds.indexOf(d.monthSeconds.max())
                    T("Máquina del tiempo", 26.sp, accent, FontWeight.Black)
                    T("Tu mes más intenso fue ${wrappedMonthName(best + 1).lowercase(SpanishLocale)}.", 17.sp)
                    Spacer(Modifier.height(18.dp))
                    d.monthSeconds.forEachIndexed { i, s ->
                        Reveal(200 + i * 110) {
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                T(MonthShort[i], 11.sp, modifier = Modifier.width(34.dp))
                                Box(Modifier.weight(1f)) {
                                    Box(Modifier.fillMaxWidth((s.toFloat() / max).coerceAtLeast(0.02f)).height(17.dp)
                                        .clip(RoundedCornerShape(9.dp)).background(if (i == best) accent else Color.White.copy(alpha = 0.55f)))
                                }
                                T("${s / 60} min", 11.sp, modifier = Modifier.width(64.dp).padding(start = 6.dp), lines = 1)
                            }
                        }
                    }
                }
                YearPage.Months -> {
                    T("Un año, doce canciones", 24.sp, accent, FontWeight.Black)
                    Spacer(Modifier.height(14.dp))
                    d.monthTop.withIndex().chunked(3).forEachIndexed { row, items ->
                        Reveal(200 + row * 250) {
                            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items.forEach { (i, s) ->
                                    Column(Modifier.weight(1f)) {
                                        Art(s?.thumb.orEmpty(), Modifier.fillMaxWidth().aspectRatio(1.25f))
                                        T(MonthShort[i], 11.sp, accent, FontWeight.Black)
                                        T(s?.title ?: "—", 10.sp, lines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
                YearPage.Journey -> {
                    val s = d.topSongs.first()
                    T("Tu canción del año", 20.sp, accent, FontWeight.Black)
                    Spacer(Modifier.height(14.dp))
                    Reveal(200) { Art(s.thumb, Modifier.fillMaxWidth(0.55f).aspectRatio(1f)) }
                    Spacer(Modifier.height(12.dp))
                    Reveal(400) { T(s.title, 26.sp, weight = FontWeight.Black, lines = 2) }
                    T("${s.artist} · ${s.plays} veces", 15.sp)
                    if (s.firstAt != Long.MAX_VALUE) T("La conociste el ${dateText(s.firstAt)}", 12.sp, accent)
                    Spacer(Modifier.height(16.dp))
                    val max = d.topSongByMonth.max().coerceAtLeast(1)
                    Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                        d.topSongByMonth.forEach { v ->
                            Box(Modifier.weight(1f).fillMaxHeight((v.toFloat() / max).coerceAtLeast(0.04f)).background(accent))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T("ENE", 10.sp); T("DIC", 10.sp) }
                }
                YearPage.Receipt -> Reveal(100) {
                    Column(Modifier.fillMaxWidth().background(Color(0xFFF4F1E8), RoundedCornerShape(4.dp)).padding(18.dp)) {
                        val ink = Color(0xFF17151A)
                        @Composable fun mono(t: String) = Text(t, color = ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        T("RECIBO MUSICAL ${d.year}", 20.sp, ink, FontWeight.Black)
                        mono("--------------------------------")
                        d.topSongs.forEachIndexed { i, s ->
                            Reveal(300 + i * 200) {
                                Column(Modifier.padding(vertical = 4.dp)) {
                                    T("${i + 1}. ${s.title}", 15.sp, ink, FontWeight.Bold, lines = 1)
                                    mono("${s.artist}  x${s.plays}")
                                }
                            }
                        }
                        mono("--------------------------------")
                        mono("CANCIONES DISTINTAS: ${d.uniqueSongs}")
                        mono("HORA PUNTA: %02d:00".format(d.peakHour))
                        mono("GRACIAS POR ESCUCHAR")
                    }
                }
                YearPage.Card -> {
                    val artist = d.topArtists.first()
                    T("Cromo de tu artista n.º 1", 22.sp, accent, FontWeight.Black)
                    Spacer(Modifier.height(18.dp))
                    var flipped by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { flipped = true }
                    val turn by animateFloatAsState(if (flipped) 0f else 180f, tween(1300, 300), label = "flip")
                    Column(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { rotationY = turn; cameraDistance = 14f * density }
                            .background(Brush.linearGradient(listOf(accent, Color(page.b), Color(0xFF2FC9FF))), RoundedCornerShape(20.dp))
                            .border(2.dp, Color.White, RoundedCornerShape(20.dp))
                            .padding(12.dp),
                    ) {
                        Art(artist.thumb, Modifier.fillMaxWidth().aspectRatio(1f))
                        Spacer(Modifier.height(10.dp))
                        T(artist.title, 28.sp, Color.Black, FontWeight.Black, lines = 2)
                        T("${artist.seconds / 60} min · ${artist.plays} plays · edición ${d.year}", 13.sp, Color.Black, FontWeight.Bold)
                    }
                }
                YearPage.Artists -> {
                    T("Tus artistas del año", 26.sp, accent, FontWeight.Black)
                    Spacer(Modifier.height(16.dp))
                    d.topArtists.take(5).forEachIndexed { i, a ->
                        Reveal(200 + i * 180) {
                            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                T("${i + 1}", 34.sp, accent, FontWeight.Black, Modifier.width(36.dp))
                                Art(a.thumb, Modifier.size(56.dp))
                                Column(Modifier.padding(start = 12.dp)) {
                                    T(a.title, 18.sp, weight = FontWeight.Black, lines = 1)
                                    T("${a.seconds / 60} min", 12.sp)
                                }
                            }
                        }
                    }
                }
                YearPage.Genres -> {
                    T("Tu sonido del año", 22.sp, accent, FontWeight.Black)
                    FitText(d.genres.first().name, 70.sp, Modifier.fillMaxWidth(), lines = 2)
                    Spacer(Modifier.height(24.dp))
                    d.genres.forEachIndexed { i, g ->
                        Reveal(300 + i * 180) { T("${g.percent} %  ${g.name}", (26 - i * 3).sp, weight = FontWeight.Black) }
                    }
                }
                YearPage.Status -> {
                    val (title, why) = soundStatus(d)
                    T("Tu estado sonoro es…", 20.sp)
                    Spacer(Modifier.height(16.dp))
                    Reveal(900) { FitText(title, 72.sp, Modifier.fillMaxWidth(), lines = 2, color = accent) }
                    Spacer(Modifier.height(16.dp))
                    Reveal(1400) { T(why, 18.sp) }
                }
                YearPage.Age -> d.age?.let { a ->
                    val (line, why) = ageText(a)
                    T("Por tus canciones, tienes…", 20.sp)
                    Spacer(Modifier.height(16.dp))
                    Reveal(900) { FitText("${a.age} años", 72.sp, Modifier.fillMaxWidth(), lines = 1, color = accent) }
                    Spacer(Modifier.height(16.dp))
                    Reveal(1400) { T(line, 22.sp, weight = FontWeight.Black) }
                    Spacer(Modifier.height(8.dp))
                    Reveal(1900) { T(why, 16.sp) }
                }
                YearPage.Summary -> {
                    d.topArtists.firstOrNull()?.let { Art(it.thumb, Modifier.fillMaxWidth(0.5f).aspectRatio(1f).align(Alignment.CenterHorizontally)) }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Artistas" to d.topArtists.take(5).map { it.title }, "Canciones" to d.topSongs.map { it.title }).forEach { (label, names) ->
                            Column(Modifier.weight(1f)) {
                                T(label, 12.sp, accent, FontWeight.Black)
                                names.forEachIndexed { i, n -> T("${i + 1}  $n", 13.sp, lines = 1) }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    T("${formatCount((d.seconds / 60).toInt())} minutos", 30.sp, accent, FontWeight.Black)
                    T(listOfNotNull(d.genres.firstOrNull()?.name, soundStatus(d).first).joinToString(" · "), 15.sp)
                    T(WEB_LABEL, 12.sp)
                }
            }
        }
    }
}
