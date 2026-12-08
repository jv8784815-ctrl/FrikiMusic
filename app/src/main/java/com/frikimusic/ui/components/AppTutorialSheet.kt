package com.frikimusic.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class TourPage(
    val eyebrow: String,
    val title: String,
    val body: String,
    val accent: Color,
)

private val TourPages = listOf(
    TourPage(
        eyebrow = "Reproduce",
        title = "Toca y suena",
        body = "Toca cualquier canción del inicio para reproducirla al instante. Usa Sorpréndeme cuando no sepas qué escuchar.",
        accent = Premium.Accent,
    ),
    TourPage(
        eyebrow = "Reproductor",
        title = "Desliza el reproductor",
        body = "Desliza hacia abajo para minimizarlo, hacia arriba sobre la carátula para ver la letra y a los lados para cambiar de canción.",
        accent = Premium.Cyan,
    ),
    TourPage(
        eyebrow = "Descubre",
        title = "Busca lo que quieras",
        body = "Escribe una canción, artista o álbum en Buscar y guarda tus favoritas en tus playlists.",
        accent = Premium.Violet,
    ),
    TourPage(
        eyebrow = "Biblioteca",
        title = "Conecta tus cuentas",
        body = "En Ajustes puedes conectar Spotify, YouTube Music o elegir una carpeta de tu dispositivo.",
        accent = Premium.Success,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTutorialSheet(onFinish: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pagerState = rememberPagerState(pageCount = { TourPages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == TourPages.lastIndex

    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onFinish() }
    }

    ModalBottomSheet(
        onDismissRequest = onFinish,
        sheetState = sheetState,
        containerColor = Color(0xFF070B14),
        contentColor = Premium.TextHi,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
            )
        },
    ) {
        val accent by animateColorAsState(TourPages[pagerState.currentPage].accent, tween(600), label = "tourAccent")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.width * 0.95f,
                        ),
                    )
                }
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 18.dp),
        ) {
            // Cabecera: "GUÍA RÁPIDA  01 / 04" + Saltar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniEqualizer(color = accent)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "GUÍA RÁPIDA",
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "0${pagerState.currentPage + 1} / 0${TourPages.size}",
                    color = Premium.TextLo,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.width(84.dp), contentAlignment = Alignment.CenterEnd) {
                    StableVisibility(visible = !isLast, enter = fadeIn(), exit = fadeOut()) {
                        TextButton(onClick = close) { Text("Saltar", color = Premium.TextMid) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                pageSpacing = 16.dp,
            ) { page ->
                TourPageContent(page = page, pagerState = pagerState)
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(TourPages.size) { index ->
                        val selected = index == pagerState.currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 26.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                            label = "tourDotWidth",
                        )
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(if (selected) accent else Color.White.copy(alpha = 0.16f)),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                PremiumPillButton(
                    text = if (isLast) "¡Vamos!" else "Siguiente",
                    onClick = {
                        if (isLast) close()
                        else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
                )
            }
        }
    }
}

@Composable
private fun TourPageContent(page: Int, pagerState: PagerState) {
    val info = TourPages[page]
    val active = pagerState.currentPage == page
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(250.dp)
                .graphicsLayer {
                    // parallax suave al deslizar entre páginas
                    val off = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    translationX = off * size.width * 0.18f
                    alpha = (1f - abs(off) * 0.6f).coerceIn(0f, 1f)
                    val sc = 1f - abs(off) * 0.06f
                    scaleX = sc
                    scaleY = sc
                },
        ) {
            TourPanel(accent = info.accent) {
                when (page) {
                    0 -> TapIllustration(active)
                    1 -> GestureIllustration(active, info.accent)
                    2 -> SearchIllustration(active, info.accent)
                    else -> ConnectIllustration(active)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(info.accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = info.eyebrow.uppercase(),
                color = info.accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.6.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = info.title,
            color = Premium.TextHi,
            fontSize = 27.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = info.body,
            color = Premium.TextLo,
            fontSize = 14.5.sp,
            lineHeight = 22.sp,
            modifier = Modifier.height(70.dp),
        )
    }
}

/** Marco común de las ilustraciones: degradado, cuadrícula de puntos y orbes que flotan. */
@Composable
private fun TourPanel(accent: Color, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val transition = rememberInfiniteTransition(label = "tourOrbs")
    val o by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbPhase",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF111829), Color(0xFF080C16))))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))),
                shape,
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(Color.White.copy(alpha = 0.05f), radius = 1.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val c1 = Offset(size.width * (0.18f + 0.15f * o), size.height * (0.22f + 0.10f * o))
            val r1 = size.width * 0.55f
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent), center = c1, radius = r1), radius = r1, center = c1)
            val c2 = Offset(size.width * (0.85f - 0.12f * o), size.height * (0.85f - 0.10f * o))
            val r2 = size.width * 0.45f
            drawCircle(Brush.radialGradient(listOf(Premium.Indigo.copy(alpha = 0.22f), Color.Transparent), center = c2, radius = r2), radius = r2, center = c2)
        }
        content()
    }
}

// ---------------------------------------------------------------------------------------
// 1) Toca y suena
// ---------------------------------------------------------------------------------------

@Composable
private fun TapIllustration(active: Boolean) {
    val finger = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            playing = false
            finger.snapTo(0f)
            press.snapTo(0f)
            progress.snapTo(0f)
            delay(700)
            finger.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
            press.animateTo(1f, tween(450))
            playing = true
            launch { progress.animateTo(1f, tween(3000, easing = LinearEasing)) }
            delay(3300)
        }
    }

    Box(Modifier.fillMaxSize().padding(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TourSongRow("Noche en vinilo", "FrikiMusic", Premium.Accent, Premium.Indigo, false)
            Box {
                TourSongRow("Luces de neón", "Aurora", Premium.Cyan, Premium.Indigo, playing)
                // onda del toque
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 38.dp)
                        .size(40.dp)
                        .graphicsLayer {
                            val p = press.value
                            scaleX = 0.6f + 1.6f * p
                            scaleY = 0.6f + 1.6f * p
                            alpha = (1f - p) * 0.55f
                        }
                        .clip(CircleShape)
                        .background(Premium.Accent),
                )
                // dedo
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 38.dp)
                        .graphicsLayer {
                            val f = finger.value
                            translationX = (1f - f) * 70.dp.toPx()
                            translationY = (1f - f) * 90.dp.toPx()
                            alpha = (f * 2f).coerceAtMost(1f)
                            val s = 1f - 0.2f * press.value
                            scaleX = s
                            scaleY = s
                        }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                )
            }
            TourSongRow("Marea baja", "Lumen", Premium.Violet, Premium.Indigo, false)
        }
        StableVisibility(
            visible = playing,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            TourMiniPlayer(progress = { progress.value })
        }
    }
}

@Composable
private fun TourSongRow(title: String, artist: String, c1: Color, c2: Color, playing: Boolean) {
    val bg by animateColorAsState(
        if (playing) Premium.Accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
        tween(300),
        label = "rowBg",
    )
    val bd by animateColorAsState(
        if (playing) Premium.Accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.07f),
        tween(300),
        label = "rowBorder",
    )
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, bd, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(c1, c2))),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(title, color = Premium.TextHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = Premium.TextLo, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing) {
            PlayingEqualizer(color = Premium.Accent, modifier = Modifier.width(18.dp).padding(end = 2.dp))
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Premium.TextLo, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun TourMiniPlayer(progress: () -> Float) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF1B2440), Color(0xFF131A2E))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PremiumVinylDisc(Modifier.size(34.dp), spinSeconds = 6)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        ) {
            Text("Luces de neón", color = Premium.TextHi, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .drawBehind {
                        drawRect(
                            Brush.horizontalGradient(listOf(Premium.Accent, Premium.Cyan)),
                            size = Size(size.width * progress(), size.height),
                        )
                    },
            )
        }
        Icon(Icons.Filled.Pause, contentDescription = null, tint = Premium.TextHi, modifier = Modifier.size(22.dp))
    }
}

// ---------------------------------------------------------------------------------------
// 2) Gestos del reproductor
// ---------------------------------------------------------------------------------------

@Composable
private fun GestureIllustration(active: Boolean, accent: Color) {
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1500)
            step = (step + 1) % 5
        }
    }

    val offsetX by animateDpAsState(
        targetValue = when (step) {
            1 -> (-62).dp
            3 -> 62.dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "gestureX",
    )
    val offsetY by animateDpAsState(
        targetValue = when (step) {
            2 -> (-52).dp
            4 -> 34.dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "gestureY",
    )
    val coverScale by animateFloatAsState(
        targetValue = when (step) {
            2 -> 0.55f
            4 -> 0.72f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "gestureScale",
    )
    val fingerAlpha by animateFloatAsState(if (step == 0) 0f else 0.9f, tween(250), label = "gestureFinger")
    val label = when (step) {
        1 -> "Siguiente"
        2 -> "Letra"
        3 -> "Anterior"
        4 -> "Minimizar"
        else -> "Reproduciendo"
    }

    Box(Modifier.fillMaxSize()) {
        GestureArrow(Icons.Filled.ChevronLeft, step == 1, accent, Modifier.align(Alignment.CenterStart).padding(start = 14.dp))
        GestureArrow(Icons.Filled.ChevronRight, step == 3, accent, Modifier.align(Alignment.CenterEnd).padding(end = 14.dp))
        GestureArrow(Icons.Filled.KeyboardArrowUp, step == 2, accent, Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
        GestureArrow(Icons.Filled.KeyboardArrowDown, step == 4, accent, Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp))

        // Letra que aparece al deslizar hacia arriba
        StableVisibility(
            visible = step == 2,
            enter = fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 2 },
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.Center).offset(y = 38.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pon play a tu mundo", color = Premium.TextHi, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Tu música, tus letras", color = Premium.TextHi.copy(alpha = 0.45f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("y tus cuentas", color = Premium.TextHi.copy(alpha = 0.22f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Carátula
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = offsetX, y = offsetY)
                .graphicsLayer {
                    scaleX = coverScale
                    scaleY = coverScale
                }
                .size(112.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Premium.Indigo, Premium.Cyan)))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            PremiumVinylDisc(Modifier.size(82.dp), spinSeconds = 10)
        }

        // Dedo
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = offsetX, y = offsetY + 30.dp)
                .graphicsLayer { alpha = fingerAlpha }
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
        )

        // Etiqueta del gesto actual
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        ) {
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn(tween(200))) togetherWith (slideOutVertically { -it / 2 } + fadeOut(tween(150)))
                },
                label = "gestureLabel",
            ) { text ->
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.4f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(text, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun GestureArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    accent: Color,
    modifier: Modifier,
) {
    val alpha by animateFloatAsState(if (highlighted) 1f else 0.22f, tween(250), label = "arrowAlpha")
    val scale by animateFloatAsState(
        if (highlighted) 1.2f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "arrowScale",
    )
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = modifier
            .size(32.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
    )
}

// ---------------------------------------------------------------------------------------
// 3) Búsqueda
// ---------------------------------------------------------------------------------------

@Composable
private fun SearchIllustration(active: Boolean, accent: Color) {
    val query = "Tu canción favorita"
    var typed by remember { mutableStateOf("") }
    var showResults by remember { mutableStateOf(false) }
    var added by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "caret")
    val caret by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "caretAlpha",
    )

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            typed = ""
            showResults = false
            added = false
            delay(600)
            for (i in 1..query.length) {
                typed = query.take(i)
                delay(65)
            }
            delay(250)
            showResults = true
            delay(1300)
            added = true
            delay(2300)
        }
    }

    val results = listOf(
        Triple("Tu canción favorita", "Artista · Sencillo", Premium.Violet),
        Triple("Tu canción favorita (Acústica)", "Artista · Álbum", Premium.Cyan),
        Triple("Tu canción favorita (Remix)", "Artista", Premium.Accent),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val barShape = CircleShape
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(barShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, accent.copy(alpha = 0.45f), barShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            if (typed.isEmpty()) {
                Text("Buscar canciones, artistas…", color = Premium.TextLo, fontSize = 14.sp)
            } else {
                Text(typed, color = Premium.TextHi, fontSize = 14.sp)
            }
            if (!showResults) {
                Spacer(Modifier.width(2.dp))
                Box(
                    Modifier
                        .width(1.5.dp)
                        .height(18.dp)
                        .background(accent.copy(alpha = caret)),
                )
            }
        }
        results.forEachIndexed { index, (title, sub, color) ->
            StableVisibility(
                visible = showResults,
                enter = fadeIn(tween(300, delayMillis = index * 120)) +
                    slideInVertically(tween(300, delayMillis = index * 120)) { it / 2 },
                exit = fadeOut(),
            ) {
                val rowShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(rowShape)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), rowShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(color, Premium.Indigo))),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    ) {
                        Text(title, color = Premium.TextHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sub, color = Premium.TextLo, fontSize = 11.sp, maxLines = 1)
                    }
                    if (index == 0) {
                        AnimatedContent(
                            targetState = added,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                            label = "addState",
                        ) { done ->
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (done) accent else Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (done) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = if (done) Color(0xFF070B14) else Premium.TextMid,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// 4) Conectar cuentas
// ---------------------------------------------------------------------------------------

@Composable
private fun ConnectIllustration(active: Boolean) {
    var connected by remember { mutableIntStateOf(0) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            connected = 0
            delay(800)
            repeat(3) {
                connected += 1
                delay(900)
            }
            delay(2200)
        }
    }
    val fill by animateFloatAsState(connected / 3f, tween(500), label = "libraryFill")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        TourConnectRow("Spotify", connected > 0) { SpotifyLogo(size = 24.dp) }
        TourConnectRow("YouTube Music", connected > 1) { YoutubeMusicLogo(size = 24.dp) }
        TourConnectRow("Tu dispositivo", connected > 2) {
            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = Premium.Accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (connected == 3) "Biblioteca lista" else "Sincronizando tu biblioteca…",
                color = if (connected == 3) Premium.Success else Premium.TextLo,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.width(150.dp),
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .drawBehind {
                        drawRect(
                            Brush.horizontalGradient(listOf(Premium.Cyan, Premium.Success)),
                            size = Size(size.width * fill, size.height),
                        )
                    },
            )
        }
    }
}

@Composable
private fun TourConnectRow(name: String, connected: Boolean, logo: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val border by animateColorAsState(
        if (connected) Premium.Success.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
        tween(400),
        label = "connectBorder",
    )
    val bg by animateColorAsState(
        if (connected) Premium.Success.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.05f),
        tween(400),
        label = "connectBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { logo() }
        Text(
            text = name,
            color = Premium.TextHi,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        AnimatedContent(
            targetState = connected,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
            label = "connectStatus",
        ) { done ->
            if (done) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Premium.Success.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Premium.Success, modifier = Modifier.size(16.dp))
                }
            } else {
                Icon(Icons.Filled.Link, contentDescription = null, tint = Premium.TextLo, modifier = Modifier.size(18.dp))
            }
        }
    }
}
