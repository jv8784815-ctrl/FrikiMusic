/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.data.model.Song
import com.frikimusic.ui.components.PeriodStatsShareDialog
import com.frikimusic.ui.components.SongStatsShareDialog
import com.frikimusic.ui.components.TestCover
import com.frikimusic.ui.components.TestDisplay
import com.frikimusic.ui.components.TestEdge
import com.frikimusic.ui.components.TestHairline
import com.frikimusic.ui.components.TestKey
import com.frikimusic.ui.components.TestMatted
import com.frikimusic.ui.components.TestSectionHeading
import com.frikimusic.ui.components.TestSerifItalic
import com.frikimusic.ui.components.TestType
import com.frikimusic.ui.components.testInk
import com.frikimusic.ui.components.testReveal
import com.frikimusic.ui.components.testTap
import com.frikimusic.ui.components.testTwoDigits
import com.frikimusic.ui.viewmodel.ArtistStat
import com.frikimusic.ui.viewmodel.ListeningByDate
import com.frikimusic.ui.viewmodel.ListeningBySlot
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SongStat
import com.frikimusic.ui.viewmodel.StatisticsViewModel
import com.frikimusic.ui.viewmodel.StatsScreenState
import com.frikimusic.ui.viewmodel.StatsUiData
import kotlin.math.roundToInt

private val TestDayLetters = listOf("D", "L", "M", "X", "J", "V", "S")

@Composable
internal fun TestStatisticsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    viewModel: StatisticsViewModel,
) {
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val yearPickerOpen by viewModel.yearPickerOpen.collectAsStateWithLifecycle()
    var shareSong by remember { mutableStateOf<SongStat?>(null) }
    var sharePeriod by remember { mutableStateOf(false) }
    val ink = testInk()
    val data = (screenState as? StatsScreenState.Success)?.data

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 1.1f,
                    ),
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = TestEdge)
                    .padding(top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TestKey(onClick = onBack, size = 38.dp, description = "Volver") {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "ESTADÍSTICAS",
                    style = TestType.labelLarge.copy(letterSpacing = 0.32.em),
                    color = ink.copy(alpha = 0.85f),
                )
                Spacer(Modifier.weight(1f))
                if (data != null && data.availableYears.size > 1) {
                    TestKey(onClick = viewModel::showYearPicker, size = 38.dp, description = "Elegir año") {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Spacer(Modifier.size(38.dp))
                }
            }

            when (val state = screenState) {
                is StatsScreenState.Loading -> Unit
                is StatsScreenState.Empty -> TestStatsMessage("Todavía no hay reproducciones registradas.")
                is StatsScreenState.Error -> TestStatsMessage(state.message)
                is StatsScreenState.Success -> TestStatsContent(
                    data = state.data,
                    accent = accentColor,
                    onOptionSelected = viewModel::onOptionSelected,
                    onChipIndexChanged = viewModel::onChipIndexChanged,
                    onToggleExpanded = viewModel::toggleSongListExpanded,
                    onArtistClick = onArtistClick,
                    onSongClick = onSongClick,
                    onShareSong = { shareSong = it },
                    onSharePeriod = { sharePeriod = true },
                )
            }
        }
    }

    if (data != null && yearPickerOpen) {
        AlertDialog(
            onDismissRequest = viewModel::dismissYearPicker,
            title = { Text("Elegir año") },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(data.availableYears, key = { _, year -> year }) { _, year ->
                        TextButton(onClick = { viewModel.selectYear(year, data.availableYears) }) {
                            Text(year.toString())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissYearPicker) { Text("Cerrar") }
            },
        )
    }

    if (data != null) {
        shareSong?.let { song ->
            val rank = data.visibleRankedSongs.indexOfFirst { it.songId == song.songId }
                .takeIf { it >= 0 }
                ?.let { it + 1 }
            SongStatsShareDialog(
                song = song.toSong(),
                plays = song.plays,
                listenedSeconds = song.listenedSeconds,
                rank = rank,
                accentColor = accentColor,
                onDismiss = { shareSong = null },
            )
        }
        if (sharePeriod) {
            PeriodStatsShareDialog(
                option = data.selectedOption,
                periodLabel = data.periodChipLabels.firstOrNull { it.first == data.selectedPeriodIndex }?.second
                    ?: data.selectedOption.label,
                summary = data.listeningSummary,
                topArtist = data.mostPlayedArtists.firstOrNull(),
                topSong = data.visibleRankedSongs.firstOrNull(),
                accentColor = accentColor,
                onDismiss = { sharePeriod = false },
            )
        }
    }
}

@Composable
private fun TestStatsMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = TestType.aside.copy(fontSize = 18.sp, lineHeight = 24.sp),
            color = testInk().copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
    }
}

@Composable
private fun TestStatsContent(
    data: StatsUiData,
    accent: Color,
    onOptionSelected: (OptionStats) -> Unit,
    onChipIndexChanged: (Int) -> Unit,
    onToggleExpanded: () -> Unit,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onShareSong: (SongStat) -> Unit,
    onSharePeriod: () -> Unit,
) {
    val ink = testInk()
    val summary = data.listeningSummary
    val periodLabel = data.periodChipLabels.firstOrNull { it.first == data.selectedPeriodIndex }?.second
        ?: data.selectedOption.label
    val maxPlays = data.visibleRankedSongs.maxOfOrNull { it.plays } ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        var no = 0

        item(key = "t_stats_title") {
            Column(modifier = Modifier.padding(horizontal = TestEdge).padding(top = 18.dp)) {
                Text(
                    text = "Tu escucha,",
                    style = TestType.masthead,
                    color = ink,
                )
                Text(
                    text = periodLabel,
                    style = TextStyle(
                        fontFamily = TestSerifItalic,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.W400,
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                    ),
                    color = accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item(key = "t_stats_range") {
            TestStatsRange(
                selectedOption = data.selectedOption,
                selectedIndex = data.selectedPeriodIndex,
                chipLabels = data.periodChipLabels,
                accent = accent,
                onOptionSelected = onOptionSelected,
                onChipIndexChanged = onChipIndexChanged,
                modifier = Modifier.padding(top = 26.dp),
            )
        }

        if (summary.totalPlayCount > 0) {
            item(key = "t_stats_hero") {
                TestTimeHero(
                    seconds = summary.totalTimeListenedSeconds,
                    summary = summary.totalPlayCount,
                    songs = summary.uniqueSongsCount,
                    artists = summary.uniqueArtistsCount,
                    albums = summary.uniqueAlbumsCount,
                    accent = accent,
                    onShare = onSharePeriod,
                    modifier = Modifier.padding(top = 40.dp),
                )
            }
        }

        if (data.mostPlayedArtists.isNotEmpty()) {
            val n = ++no
            item(key = "t_stats_share") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(number = n, title = "Reparto por artista", accent = accent, kicker = "Tu tiempo")
                    Spacer(Modifier.height(22.dp))
                    TestArtistShare(
                        artists = data.mostPlayedArtists.take(5),
                        totalSeconds = summary.totalTimeListenedSeconds,
                        accent = accent,
                    )
                }
            }
        }

        if (data.mostPlayedArtists.isNotEmpty() || data.visibleRankedSongs.isNotEmpty()) {
            val n = ++no
            item(key = "t_stats_spot") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(number = n, title = "Lo más tuyo", accent = accent, kicker = "Nº 1")
                    Spacer(Modifier.height(22.dp))
                    TestSpotlights(
                        topArtist = data.mostPlayedArtists.firstOrNull(),
                        topSong = data.visibleRankedSongs.firstOrNull(),
                        accent = accent,
                        onArtistClick = onArtistClick,
                        onSongClick = { onSongClick(it.toSong()) },
                    )
                }
            }
        }

        if (data.listeningTrend.any { it.timeListenedSeconds > 0 }) {
            val n = ++no
            item(key = "t_stats_trend") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(number = n, title = "Últimos 14 días", accent = accent)
                    Spacer(Modifier.height(22.dp))
                    TestTrend(trend = data.listeningTrend, accent = accent)
                }
            }
        }

        if (data.listeningByHour.any { it.timeListenedSeconds > 0 } || data.listeningByDayOfWeek.any { it.timeListenedSeconds > 0 }) {
            val n = ++no
            item(key = "t_stats_when") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(number = n, title = "Cuándo escuchas", accent = accent)
                    Spacer(Modifier.height(22.dp))
                    TestWhen(hours = data.listeningByHour, days = data.listeningByDayOfWeek, accent = accent)
                }
            }
        }

        if (data.visibleRankedSongs.isNotEmpty()) {
            val n = ++no
            item(key = "t_stats_songs_head") {
                TestSectionHeading(
                    number = n,
                    title = "Canciones",
                    accent = accent,
                    kicker = "${data.rankedSongCount} en total · mantén para compartir",
                    modifier = Modifier.padding(top = 52.dp, bottom = 6.dp),
                )
            }
            itemsIndexed(data.visibleRankedSongs, key = { _, song -> "t_stats_song_${song.songId}" }) { index, song ->
                TestRankRow(
                    rank = index + 1,
                    song = song,
                    maxPlays = maxPlays,
                    accent = accent,
                    onClick = { onSongClick(song.toSong()) },
                    onShare = { onShareSong(song) },
                )
            }
        }

        if (data.canExpandSongList) {
            item(key = "t_stats_expand") {
                Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = (if (data.isSongListExpanded) "MOSTRAR MENOS" else "MOSTRAR LAS ${data.rankedSongCount}"),
                        style = TestType.labelLarge,
                        color = accent,
                        modifier = Modifier
                            .testTap(onClick = onToggleExpanded)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                }
            }
        }

        if (data.mostPlayedArtists.isNotEmpty()) {
            val n = ++no
            item(key = "t_stats_artists") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(
                        number = n,
                        title = "Artistas",
                        accent = accent,
                        kicker = data.mostPlayedArtists.size.toString(),
                    )
                    Spacer(Modifier.height(22.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = TestEdge),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(data.mostPlayedArtists, key = { _, artist -> "t_stats_artist_${artist.name}" }) { index, artist ->
                            Box(
                                modifier = Modifier
                                    .width(116.dp)
                                    .height(156.dp)
                                    .testTap { onArtistClick(artist.name) },
                            ) {
                                TestCover(
                                    url = artist.thumbnailUrl,
                                    modifier = Modifier.fillMaxSize(),
                                    corner = 2.dp,
                                    pixels = 384,
                                    grayscale = true,
                                    description = artist.name,
                                )
                                Text(
                                    text = testTwoDigits(index + 1),
                                    style = TestType.mono.copy(fontSize = 9.sp),
                                    color = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                                        .padding(start = 9.dp, end = 9.dp, top = 28.dp, bottom = 9.dp),
                                ) {
                                    Text(
                                        text = artist.name.uppercase(),
                                        style = TestType.label.copy(letterSpacing = 0.14.em),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = playCountLabel(artist.plays),
                                        style = TestType.mono.copy(fontSize = 9.sp),
                                        color = Color.White.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (data.mostPlayedAlbums.isNotEmpty()) {
            val n = ++no
            item(key = "t_stats_albums") {
                Column(Modifier.padding(top = 52.dp)) {
                    TestSectionHeading(
                        number = n,
                        title = "Álbumes",
                        accent = accent,
                        kicker = data.mostPlayedAlbums.size.toString(),
                    )
                    Spacer(Modifier.height(22.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = TestEdge),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(data.mostPlayedAlbums, key = { _, album -> "t_stats_album_${album.name}" }) { _, album ->
                            Column(Modifier.width(140.dp)) {
                                TestCover(
                                    url = album.thumbnailUrl,
                                    modifier = Modifier.size(140.dp),
                                    corner = 2.dp,
                                    pixels = 420,
                                    description = album.name,
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = album.name,
                                    style = TestType.cardTitle,
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = playCountLabel(album.plays).uppercase(),
                                    style = TestType.label,
                                    color = ink.copy(alpha = 0.5f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "t_stats_end") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp)
                    .testReveal(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(28.dp).height(0.75.dp).background(accent))
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Cada reproducción cuenta.",
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.5f),
                )
                Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(36.dp))
            }
        }
    }
}

@Composable
private fun TestStatsRange(
    selectedOption: OptionStats,
    selectedIndex: Int,
    chipLabels: List<Pair<Int, String>>,
    accent: Color,
    onOptionSelected: (OptionStats) -> Unit,
    onChipIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = testInk()
    Column(modifier = modifier.fillMaxWidth()) {
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge))
        LazyRow(
            contentPadding = PaddingValues(horizontal = TestEdge),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            itemsIndexed(OptionStats.entries.toList(), key = { _, option -> option.name }) { _, option ->
                val on = option == selectedOption
                val fraction by animateFloatAsState(
                    targetValue = if (on) 1f else 0f,
                    animationSpec = tween(320),
                    label = "testStatsUnderline",
                )
                Text(
                    text = option.label,
                    style = TextStyle(
                        fontFamily = if (on) TestDisplay else TestSerifItalic,
                        fontStyle = if (on) FontStyle.Normal else FontStyle.Italic,
                        fontWeight = if (on) FontWeight.W600 else FontWeight.W400,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                    ),
                    color = if (on) ink else ink.copy(alpha = 0.5f),
                    modifier = Modifier
                        .testTap { onOptionSelected(option) }
                        .drawBehind {
                            val y = size.height - 4.dp.toPx()
                            drawLine(
                                color = accent,
                                start = Offset(0f, y),
                                end = Offset(size.width * fraction, y),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                        .padding(vertical = 14.dp),
                )
            }
        }
        if (chipLabels.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = TestEdge),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                itemsIndexed(chipLabels, key = { _, chip -> chip.first }) { _, chip ->
                    val picked = chip.first == selectedIndex
                    Text(
                        text = chip.second.uppercase(),
                        style = TestType.label,
                        color = if (picked) accent else ink.copy(alpha = 0.45f),
                        maxLines = 1,
                        modifier = Modifier
                            .testTap { onChipIndexChanged(chip.first) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge))
    }
}

@Composable
private fun testCountUp(target: Long, millis: Int = 1_300): Long {
    val animated = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animated.animateTo(target.toFloat(), tween(millis, easing = FastOutSlowInEasing))
    }
    return animated.value.toLong()
}

@Composable
private fun TestTimeHero(
    seconds: Long,
    summary: Int,
    songs: Int,
    artists: Int,
    albums: Int,
    accent: Color,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = testInk()
    val shown = testCountUp(seconds)
    val hours = shown / 3_600L
    val minutes = (shown % 3_600L) / 60L
    val plays = testCountUp(summary.toLong(), 1_000)
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = TestEdge).testReveal()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(text = "TIEMPO ESCUCHADO", style = TestType.label, color = ink.copy(alpha = 0.6f))
            Spacer(Modifier.weight(1f))
            TestKey(onClick = onShare, size = 36.dp, description = "Compartir resumen") {
                Icon(Icons.Filled.Share, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (hours > 0L) hours.toString() else minutes.toString(),
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W300,
                    fontSize = 128.sp,
                    lineHeight = 120.sp,
                    letterSpacing = (-0.03).em,
                ),
                color = ink,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.padding(bottom = 16.dp)) {
                Text(
                    text = if (hours > 0L) "horas" else "minutos",
                    style = TestType.aside.copy(fontSize = 24.sp, lineHeight = 28.sp),
                    color = accent,
                )
                if (hours > 0L) {
                    Text(
                        text = "%02d MIN".format(minutes),
                        style = TestType.mono,
                        color = ink.copy(alpha = 0.6f),
                    )
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        TestHairline()
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            TestFigure(value = plays.toString(), label = "REPRODUCCIONES", modifier = Modifier.weight(1f))
            TestVerticalRule()
            TestFigure(value = songs.toString(), label = "CANCIONES", modifier = Modifier.weight(1f))
            TestVerticalRule()
            TestFigure(value = artists.toString(), label = "ARTISTAS", modifier = Modifier.weight(1f))
            TestVerticalRule()
            TestFigure(value = albums.toString(), label = "ÁLBUMES", modifier = Modifier.weight(1f))
        }
        TestHairline()
    }
}

@Composable
private fun TestVerticalRule() {
    Box(
        Modifier
            .fillMaxHeight()
            .width(0.75.dp)
            .padding(vertical = 14.dp)
            .background(testInk().copy(alpha = 0.14f)),
    )
}

@Composable
private fun TestFigure(value: String, label: String, modifier: Modifier = Modifier) {
    val ink = testInk()
    Column(
        modifier = modifier.padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = TestDisplay,
                fontWeight = FontWeight.W400,
                fontSize = 30.sp,
                lineHeight = 32.sp,
            ),
            color = ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = TestType.label.copy(fontSize = 7.sp, letterSpacing = 0.12.em),
            color = ink.copy(alpha = 0.5f),
            maxLines = 1,
        )
    }
}

@Composable
private fun TestArtistShare(
    artists: List<ArtistStat>,
    totalSeconds: Long,
    accent: Color,
) {
    val ink = testInk()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(1_000, easing = FastOutSlowInEasing),
        label = "testShareGrow",
    )
    val total = totalSeconds.coerceAtLeast(1L).toFloat()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TestEdge),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        artists.forEachIndexed { index, artist ->
            val share = (artist.listenedSeconds / total).coerceIn(0f, 1f)
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = testTwoDigits(index + 1),
                        style = TestType.mono.copy(fontSize = 10.sp),
                        color = if (index == 0) accent else ink.copy(alpha = 0.35f),
                        modifier = Modifier.width(28.dp),
                    )
                    Text(
                        text = artist.name,
                        style = TestType.cardTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(share * 100f).roundToInt()}%",
                        style = TestType.mono,
                        color = ink.copy(alpha = 0.7f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .padding(start = 28.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ink.copy(alpha = 0.12f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((share * grow).coerceAtLeast(0.004f))
                            .background(if (index == 0) accent else ink.copy(alpha = 0.8f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TestSpotlights(
    topArtist: ArtistStat?,
    topSong: SongStat?,
    accent: Color,
    onArtistClick: (String) -> Unit,
    onSongClick: (SongStat) -> Unit,
) {
    val ink = testInk()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TestEdge),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (topSong != null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTap { onSongClick(topSong) },
            ) {
                Text(text = "CANCIÓN", style = TestType.label, color = accent)
                Spacer(Modifier.height(10.dp))
                TestMatted(modifier = Modifier.fillMaxWidth(), gap = 6.dp) {
                    TestCover(
                        url = topSong.thumbnailUrl,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        corner = 2.dp,
                        pixels = 512,
                        description = topSong.title,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = topSong.title,
                    style = TestType.cardTitle,
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playCountLabel(topSong.plays).uppercase(),
                    style = TestType.label,
                    color = ink.copy(alpha = 0.5f),
                )
            }
        }
        if (topArtist != null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTap { onArtistClick(topArtist.name) },
            ) {
                Text(text = "ARTISTA", style = TestType.label, color = accent)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(6.dp + 0.75.dp)) {
                    TestCover(
                        url = topArtist.thumbnailUrl,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        corner = 2.dp,
                        pixels = 512,
                        grayscale = true,
                        description = topArtist.name,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = topArtist.name,
                    style = TestType.cardTitle,
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playCountLabel(topArtist.plays).uppercase(),
                    style = TestType.label,
                    color = ink.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
private fun TestBars(
    values: List<Float>,
    highlight: Int,
    accent: Color,
    height: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
) {
    val ink = testInk()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(values) { shown = true }
    val grow by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "testBarsGrow",
    )
    val peak = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val n = values.size.coerceAtLeast(1)
        val slot = size.width / n
        val minimum = 3.dp.toPx()
        values.forEachIndexed { index, value ->
            val h = (minimum + (value / peak) * (size.height - minimum)) * grow
            val x = slot * index + slot / 2f
            drawLine(
                color = if (index == highlight) accent else ink.copy(alpha = 0.18f + 0.6f * (value / peak)),
                start = Offset(x, size.height),
                end = Offset(x, size.height - h),
                strokeWidth = stroke.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun TestTrend(trend: List<ListeningByDate>, accent: Color) {
    val ink = testInk()
    val values = trend.map { it.timeListenedSeconds.toFloat() }
    val peakIndex = values.indices.maxByOrNull { values[it] } ?: -1
    Column(modifier = Modifier.padding(horizontal = TestEdge)) {
        if (peakIndex >= 0) {
            Text(
                text = "TU DÍA MÁS INTENSO",
                style = TestType.label,
                color = ink.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${trend[peakIndex].dayLabel} · ${formatDuration(trend[peakIndex].timeListenedSeconds)}",
                style = TestType.aside.copy(fontSize = 20.sp, lineHeight = 24.sp),
                color = ink,
            )
            Spacer(Modifier.height(20.dp))
        }
        TestBars(values = values, highlight = peakIndex, accent = accent, height = 120.dp, stroke = 5.dp)
        Spacer(Modifier.height(10.dp))
        TestHairline()
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = trend.firstOrNull()?.dayLabel.orEmpty(), style = TestType.mono, color = ink.copy(alpha = 0.45f))
            Text(text = trend.lastOrNull()?.dayLabel.orEmpty(), style = TestType.mono, color = ink.copy(alpha = 0.45f))
        }
    }
}

@Composable
private fun TestWhen(
    hours: List<ListeningBySlot>,
    days: List<ListeningBySlot>,
    accent: Color,
) {
    val ink = testInk()
    val hourValues = hours.sortedBy { it.slot }.map { it.timeListenedSeconds.toFloat() }
    val dayValues = days.sortedBy { it.slot }.map { it.timeListenedSeconds.toFloat() }
    val peakHour = hourValues.indices.maxByOrNull { hourValues[it] } ?: -1
    val peakDay = dayValues.indices.maxByOrNull { dayValues[it] } ?: -1
    Column(modifier = Modifier.padding(horizontal = TestEdge)) {
        if (hourValues.isNotEmpty() && peakHour >= 0) {
            Text(text = "TU HORA", style = TestType.label, color = ink.copy(alpha = 0.5f))
            Spacer(Modifier.height(4.dp))
            Text(
                text = "%02d:00".format(peakHour),
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W300,
                    fontSize = 56.sp,
                    lineHeight = 58.sp,
                ),
                color = accent,
            )
            Spacer(Modifier.height(16.dp))
            TestBars(values = hourValues, highlight = peakHour, accent = accent, height = 84.dp, stroke = 4.dp)
            Spacer(Modifier.height(8.dp))
            TestHairline()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "23").forEach {
                    Text(text = it, style = TestType.mono, color = ink.copy(alpha = 0.45f))
                }
            }
        }
        if (dayValues.isNotEmpty() && peakDay >= 0) {
            Spacer(Modifier.height(36.dp))
            Text(text = "TU DÍA", style = TestType.label, color = ink.copy(alpha = 0.5f))
            Spacer(Modifier.height(16.dp))
            TestBars(values = dayValues, highlight = peakDay, accent = accent, height = 84.dp, stroke = 14.dp)
            Spacer(Modifier.height(8.dp))
            TestHairline()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                TestDayLetters.forEachIndexed { index, letter ->
                    Text(
                        text = letter,
                        style = TestType.mono,
                        color = if (index == peakDay) accent else ink.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TestRankRow(
    rank: Int,
    song: SongStat,
    maxPlays: Int,
    accent: Color,
    onClick: () -> Unit,
    onShare: () -> Unit,
) {
    val ink = testInk()
    val ratio = if (maxPlays > 0) song.plays.toFloat() / maxPlays else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onLongClick = onShare, onClick = onClick)
                .padding(horizontal = TestEdge, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W300,
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                ),
                color = if (rank == 1) accent else ink.copy(alpha = 0.4f),
                modifier = Modifier.width(44.dp),
                maxLines = 1,
            )
            TestCover(
                url = song.thumbnailUrl,
                modifier = Modifier.size(50.dp),
                corner = 2.dp,
                pixels = 192,
                description = song.title,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = TestType.title,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.1f))) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                            .background(if (rank == 1) accent else ink.copy(alpha = 0.55f)),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "${song.plays}×", style = TestType.mono.copy(fontSize = 13.sp), color = ink)
                Text(
                    text = formatDuration(song.listenedSeconds.toLong()),
                    style = TestType.mono.copy(fontSize = 9.sp),
                    color = ink.copy(alpha = 0.45f),
                )
            }
        }
        TestHairline(modifier = Modifier.padding(start = TestEdge + 44.dp, end = TestEdge), alpha = 0.08f)
    }
}
