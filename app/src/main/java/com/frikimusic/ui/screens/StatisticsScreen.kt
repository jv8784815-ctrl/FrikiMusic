package com.frikimusic.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.PeriodStatsShareDialog
import com.frikimusic.ui.components.SongStatsShareDialog
import com.frikimusic.ui.theme.AccentBlendWarm1
import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.AccentBlendWarm2
import com.frikimusic.ui.viewmodel.AlbumStat
import com.frikimusic.ui.viewmodel.ArtistStat
import com.frikimusic.ui.viewmodel.ListeningByDate
import com.frikimusic.ui.viewmodel.ListeningBySlot
import com.frikimusic.ui.viewmodel.ListeningSummary
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SongStat
import com.frikimusic.ui.viewmodel.StatisticsViewModel
import com.frikimusic.ui.viewmodel.StatsScreenState
import com.frikimusic.ui.viewmodel.StatsUiData
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import android.graphics.Color as AndroidColor
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    onBack: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onArtistClick: (String) -> Unit = {},
    onSongClick: (Song) -> Unit = {},
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    if (LocalAppearanceSettings.current.appLook == AppLook.TEST) {
        TestStatisticsScreen(
            onBack = onBack,
            accentColor = accentColor,
            onArtistClick = onArtistClick,
            onSongClick = onSongClick,
            viewModel = viewModel,
        )
        return
    }
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val isYearPickerOpen by viewModel.yearPickerOpen.collectAsStateWithLifecycle()
    var shareSong by remember { mutableStateOf<SongStat?>(null) }
    val wrappedViewModel: com.frikimusic.ui.viewmodel.WrappedViewModel = hiltViewModel()
    val wrappedMonths by wrappedViewModel.months.collectAsStateWithLifecycle()
    var showWrappedPicker by remember { mutableStateOf(false) }
    if (showWrappedPicker) {
        WrappedMonthPickerDialog(
            months = wrappedMonths,
            onPick = { key ->
                showWrappedPicker = false
                wrappedViewModel.open(key)
            },
            onDismiss = { showWrappedPicker = false },
            onPickYear = {
                showWrappedPicker = false
                wrappedViewModel.openYear()
            },
        )
    }

    val page = MaterialTheme.colorScheme.background
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(page)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.85f, 0f),
                        radius = size.width * 0.95f,
                    ),
                )
            },
        containerColor = Color.Transparent,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Estadísticas", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { wrappedViewModel.openYear(test = true) }) {
                        Icon(Icons.Filled.Celebration, contentDescription = "Probar Wrapped anual")
                    }
                    IconButton(onClick = wrappedViewModel::openDemo) {
                        Icon(Icons.Filled.Science, contentDescription = "Probar resumen")
                    }
                    IconButton(
                        onClick = {
                            wrappedViewModel.refreshMonths()
                            showWrappedPicker = true
                        }
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Resumen del mes")
                    }
                    val data = (screenState as? StatsScreenState.Success)?.data
                    if (data != null && data.availableYears.size > 1) {
                        IconButton(onClick = viewModel::showYearPicker) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Elegir año")
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
            )
        }
    ) { padding ->
        when (val state = screenState) {
            is StatsScreenState.Loading -> Unit
            is StatsScreenState.Empty -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(
                        "Todavía no hay reproducciones registradas.",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 32.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            is StatsScreenState.Error -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                }
            }
            is StatsScreenState.Success -> {
                var showPeriodShare by remember { mutableStateOf(false) }
                StatsContent(
                    data = state.data,
                    accent = accentColor,
                    onOptionSelected = viewModel::onOptionSelected,
                    onChipIndexChanged = viewModel::onChipIndexChanged,
                    onToggleExpanded = viewModel::toggleSongListExpanded,
                    onArtistClick = onArtistClick,
                    onSongClick = onSongClick,
                    onShareSong = { shareSong = it },
                    onSharePeriod = { showPeriodShare = true },
                    modifier = Modifier.padding(top = padding.calculateTopPadding()),
                )

                if (isYearPickerOpen) {
                    StatsYearPickerDialog(
                        availableYears = state.data.availableYears,
                        onSelectYear = { year -> viewModel.selectYear(year, state.data.availableYears) },
                        onDismiss = viewModel::dismissYearPicker,
                    )
                }

                shareSong?.let { song ->
                    val rank = state.data.visibleRankedSongs.indexOfFirst { it.songId == song.songId }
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

                if (showPeriodShare) {
                    PeriodStatsShareDialog(
                        option = state.data.selectedOption,
                        periodLabel = state.data.periodChipLabels.firstOrNull { it.first == state.data.selectedPeriodIndex }?.second
                            ?: state.data.selectedOption.label,
                        summary = state.data.listeningSummary,
                        topArtist = state.data.mostPlayedArtists.firstOrNull(),
                        topSong = state.data.visibleRankedSongs.firstOrNull(),
                        accentColor = accentColor,
                        onDismiss = { showPeriodShare = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsContent(
    data: StatsUiData,
    accent: Color,
    onOptionSelected: (OptionStats) -> Unit,
    onChipIndexChanged: (Int) -> Unit,
    onToggleExpanded: () -> Unit,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onShareSong: (SongStat) -> Unit,
    onSharePeriod: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val periodLabel = data.periodChipLabels.firstOrNull { it.first == data.selectedPeriodIndex }?.second
        ?: data.selectedOption.label
    val maxPlays = data.visibleRankedSongs.maxOfOrNull { it.plays } ?: 0
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        var no = 0

        item(key = "rangeControls") {
            StatsRange(
                selectedOption = data.selectedOption,
                selectedIndex = data.selectedPeriodIndex,
                chipLabels = data.periodChipLabels,
                accent = accent,
                onOptionSelected = onOptionSelected,
                onChipIndexChanged = onChipIndexChanged,
            )
        }

        if (data.listeningSummary.totalPlayCount > 0) {
            val n = ++no
            item(key = "overview") {
                Column(Modifier.padding(top = 34.dp)) {
                    StatsHeading(number = n, title = "Tu tiempo", accent = accent)
                    Spacer(Modifier.height(18.dp))
                    StatsGrid(
                        summary = data.listeningSummary,
                        option = data.selectedOption,
                        periodLabel = periodLabel,
                        accent = accent,
                        onShare = onSharePeriod,
                    )
                }
            }
        }

        if (data.mostPlayedArtists.isNotEmpty()) {
            val n = ++no
            item(key = "artistDistribution") {
                Column(Modifier.padding(top = 34.dp)) {
                    StatsHeading(number = n, title = "Reparto por artista", accent = accent)
                    Spacer(Modifier.height(16.dp))
                    SegmentedArtistChart(
                        artists = data.mostPlayedArtists.take(5),
                        totalTimeListened = data.listeningSummary.totalTimeListenedSeconds,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = StatsEdge),
                    )
                }
            }
        }

        if (data.mostPlayedArtists.isNotEmpty() || data.visibleRankedSongs.isNotEmpty()) {
            val n = ++no
            item(key = "spotlights") {
                Column(Modifier.padding(top = 34.dp)) {
                    StatsHeading(number = n, title = "Lo más tuyo", accent = accent)
                    Spacer(Modifier.height(16.dp))
                    StatsFavorites(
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
            item(key = "listeningTrend") {
                Column(Modifier.padding(top = 34.dp)) {
                    StatsHeading(number = n, title = "Últimos 14 días", accent = accent)
                    Spacer(Modifier.height(16.dp))
                    ListeningTrendChart(
                        trend = data.listeningTrend,
                        modifier = Modifier.padding(horizontal = StatsEdge),
                    )
                }
            }
        }

        if (data.listeningByDayOfWeek.any { it.timeListenedSeconds > 0 } || data.listeningByHour.any { it.timeListenedSeconds > 0 }) {
            val n = ++no
            item(key = "listeningPatterns") {
                Column(Modifier.padding(top = 34.dp)) {
                    StatsHeading(number = n, title = "Cuándo escuchas", accent = accent)
                    Spacer(Modifier.height(16.dp))
                    StatsListeningPatterns(
                        daySlots = data.listeningByDayOfWeek,
                        hourSlots = data.listeningByHour,
                        modifier = Modifier.padding(horizontal = StatsEdge),
                    )
                }
            }
        }

        if (data.visibleRankedSongs.isNotEmpty()) {
            val n = ++no
            item(key = "songsHeader") {
                StatsHeading(
                    number = n,
                    title = "Canciones",
                    accent = accent,
                    trailing = "${data.rankedSongCount} en total",
                    modifier = Modifier.padding(top = 34.dp, bottom = 8.dp),
                )
            }
            itemsIndexed(items = data.visibleRankedSongs, key = { _, song -> song.songId }) { index, song ->
                StatsRankRow(
                    song = song,
                    rank = index + 1,
                    maxPlays = maxPlays,
                    accent = accent,
                    onClick = { onSongClick(song.toSong()) },
                    onShare = { onShareSong(song) },
                )
            }
        }

        if (data.canExpandSongList) {
            item(key = "songListExpansion") {
                TextButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = StatsEdge, vertical = 4.dp),
                ) {
                    Icon(if (data.isSongListExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (data.isSongListExpanded) "Mostrar menos" else "Mostrar las ${data.rankedSongCount}",
                        color = accent,
                    )
                }
            }
        }

        if (data.mostPlayedArtists.isNotEmpty()) {
            val n = ++no
            item(key = "artistsHeader") {
                StatsHeading(
                    number = n,
                    title = "Artistas",
                    accent = accent,
                    trailing = data.mostPlayedArtists.size.toString(),
                    modifier = Modifier.padding(top = 34.dp, bottom = 16.dp),
                )
            }
            item(key = "artistsShelf") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = StatsEdge),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(data.mostPlayedArtists, key = { "artist-${it.name}" }) { artist ->
                        ArtistShelfCard(
                            artist = artist,
                            modifier = Modifier
                                .width(120.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onArtistClick(artist.name) },
                        )
                    }
                }
            }
        }

        if (data.mostPlayedAlbums.isNotEmpty()) {
            val n = ++no
            item(key = "albumsHeader") {
                StatsHeading(
                    number = n,
                    title = "Álbumes",
                    accent = accent,
                    trailing = data.mostPlayedAlbums.size.toString(),
                    modifier = Modifier.padding(top = 34.dp, bottom = 16.dp),
                )
            }
            item(key = "albumsShelf") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = StatsEdge),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(data.mostPlayedAlbums, key = { "album-${it.name}" }) { album ->
                        AlbumShelfCard(album = album, modifier = Modifier.width(140.dp))
                    }
                }
            }
        }
    }
}

internal fun SongStat.toSong(): Song = Song(
    id = songId,
    title = title,
    artist = artist,
    durationSeconds = durationSeconds,
    thumbnailUrl = thumbnailUrl,
    videoId = songId,
    album = album,
)

@Composable
private fun SegmentedArtistChart(artists: List<ArtistStat>, totalTimeListened: Long, modifier: Modifier = Modifier) {
    val visibleTime = remember(artists) { artists.sumOf { it.listenedSeconds.toLong() } }
    val displayTotal = remember(totalTimeListened, visibleTime) { totalTimeListened.takeIf { it > 0L } ?: visibleTime }
    if (visibleTime == 0L) return

    val segmentData = remember(artists, visibleTime) {
        val rawSegments = artists.mapNotNull { artist ->
            val time = artist.listenedSeconds.toLong()
            if (time <= 0L) return@mapNotNull null
            artist to (time.toFloat() / visibleTime) * 360f
        }
        if (rawSegments.isEmpty()) {
            emptyList()
        } else {
            val topName = rawSegments.maxByOrNull { it.second }?.first?.name
            val retained = rawSegments.filter { (_, sweep) -> sweep >= 1f }.ifEmpty { listOf(rawSegments.maxBy { it.second }) }
            val retainedSweep = retained.sumOf { it.second.toDouble() }.toFloat()
            val remainder = (360f - retainedSweep).coerceAtLeast(0f)
            val completed = retained.map { (artist, sweep) -> artist to (if (artist.name == topName) sweep + remainder else sweep) }
            var startAngle = -90f
            completed.map { (artist, sweep) -> Triple(artist, startAngle, sweep).also { startAngle += sweep } }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val segmentColors = remember(primaryColor, segmentData.size) { createDistinctArtistColors(primaryColor, segmentData.size) }

    OutlinedCard(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp), colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)),
    ) {
        Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(
                Modifier.size(130.dp).drawWithCache {
                    val strokeWidth = size.width * 0.18f
                    val inset = strokeWidth / 2f
                    val arcRect = Rect(inset, inset, size.width - inset, size.height - inset)
                    onDrawBehind {
                        segmentData.forEachIndexed { i, (_, startAngle, sweep) ->
                            val gapDeg = if (segmentData.size > 1) 2f else 0f
                            drawArc(
                                color = segmentColors[i % segmentColors.size],
                                startAngle = startAngle + gapDeg / 2f,
                                sweepAngle = (sweep - gapDeg).coerceAtLeast(0f),
                                useCenter = false,
                                topLeft = Offset(arcRect.left, arcRect.top),
                                size = Size(arcRect.width, arcRect.height),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                            )
                        }
                    }
                },
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                segmentData.forEachIndexed { i, (artist, _, sweep) ->
                    val percentage = (sweep / 360f * 100).toInt()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(segmentColors[i % segmentColors.size]))
                        Text(artist.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("$percentage%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(formatDuration(displayTotal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Tiempo total escuchado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun createDistinctArtistColors(seedColor: Color, count: Int): List<Color> {
    if (count <= 0) return emptyList()
    val seedHsv = FloatArray(3)
    AndroidColor.colorToHSV(seedColor.toArgb(), seedHsv)
    val saturation = seedHsv[1].coerceAtLeast(0.62f)
    val brightness = seedHsv[2].coerceIn(0.68f, 0.88f)
    val hueStep = 360f / count
    return List(count) { index -> Color.hsv((seedHsv[0] + hueStep * index) % 360f, saturation, brightness) }
}

@Composable
private fun StatsListeningPatterns(daySlots: List<ListeningBySlot>, hourSlots: List<ListeningBySlot>, modifier: Modifier = Modifier) {
    val hasDay = daySlots.any { it.timeListenedSeconds > 0 }
    val hasHour = hourSlots.any { it.timeListenedSeconds > 0 }
    if (!hasDay && !hasHour) return

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints {
            if (maxWidth >= 640.dp && hasDay && hasHour) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ListeningByDayChart(daySlots, Modifier.weight(1f))
                    ListeningByHourChart(hourSlots, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (hasDay) ListeningByDayChart(daySlots, Modifier.fillMaxWidth())
                    if (hasHour) ListeningByHourChart(hourSlots, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private val dayLabels = listOf("D", "L", "M", "X", "J", "V", "S")

@Composable
private fun ListeningTrendChart(trend: List<ListeningByDate>, modifier: Modifier = Modifier) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val maxSeconds = remember(trend) { (trend.maxOfOrNull { it.timeListenedSeconds } ?: 1L).coerceAtLeast(1L) }
    val totalMinutes = remember(trend) { trend.sumOf { it.timeListenedSeconds } / 60 }
    val animatedProgress by animateFloatAsState(targetValue = 1f, animationSpec = tween(700), label = "trendChartProgress")

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp), colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Actividad reciente", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text("$totalMinutes min · 14 días", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                if (trend.isEmpty()) return@Canvas
                val stepX = if (trend.size > 1) size.width / (trend.size - 1) else size.width
                val points = trend.mapIndexed { index, day ->
                    val x = stepX * index
                    val fraction = (day.timeListenedSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
                    val y = size.height - (size.height * fraction * animatedProgress)
                    Offset(x, y)
                }

                 
                val areaPath = Path().apply {
                    moveTo(points.first().x, size.height)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, size.height)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.32f), primaryColor.copy(alpha = 0f)),
                    ),
                )

                 
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        val prev = points[i - 1]
                        val curr = points[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                drawPath(path = linePath, color = primaryColor, style = Stroke(width = 6f, cap = StrokeCap.Round))

                 
                points.lastOrNull()?.let { last ->
                    drawCircle(color = primaryColor, radius = 8f, center = last)
                    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 3.5f, center = last)
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                trend.filterIndexed { index, _ -> index % 3 == 0 || index == trend.lastIndex }.forEach { day ->
                    Text(day.dayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ListeningByDayChart(slots: List<ListeningBySlot>, modifier: Modifier = Modifier) {
    val currentDayOfWeek = remember { LocalDateTime.now().dayOfWeek.value % 7 }
    val slotMap = remember(slots) { slots.associateBy { it.slot } }
    val maxTime = remember(slots) { slots.maxOfOrNull { it.timeListenedSeconds } ?: 1L }
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.secondaryContainer

    OutlinedCard(modifier = modifier, shape = RoundedCornerShape(6.dp), colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))) {
        Column(Modifier.padding(20.dp)) {
            Text("Por día de la semana", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                for (day in 0..6) {
                    val time = slotMap[day]?.timeListenedSeconds ?: 0L
                    val fraction = if (maxTime > 0) time.toFloat() / maxTime else 0f
                    val barColor = if (day == currentDayOfWeek) primaryColor else containerColor
                    val animatedFraction by animateFloatAsState(targetValue = fraction, animationSpec = tween(400), label = "bar_$day")
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Box(Modifier.width(22.dp).height(80.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.width(22.dp).height((80 * animatedFraction).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(barColor))
                        }
                        Text(
                            dayLabels[day],
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day == currentDayOfWeek) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (day == currentDayOfWeek) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningByHourChart(slots: List<ListeningBySlot>, modifier: Modifier = Modifier) {
    val slotMap = remember(slots) { slots.associateBy { it.slot } }
    val maxTime = remember(slots) { slots.maxOfOrNull { it.timeListenedSeconds } ?: 1L }
    val peakSlot = remember(slots) { slots.maxByOrNull { it.timeListenedSeconds }?.takeIf { it.timeListenedSeconds > 0 }?.slot }
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val formatter = remember { DateTimeFormatter.ofPattern("ha") }
    val peakLabel = remember(peakSlot) { peakSlot?.let { LocalTime.of(it, 0).format(formatter) } }
    val timeLabels = remember { listOf(0, 6, 12, 18, 0).map { LocalTime.of(it, 0).format(formatter) } }

    OutlinedCard(modifier = modifier, shape = RoundedCornerShape(6.dp), colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))) {
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Por hora del día", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                if (peakLabel != null) {
                    Text("Pico: $peakLabel", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                for (hour in 0..23) {
                    val time = slotMap[hour]?.timeListenedSeconds ?: 0L
                    val fraction = if (maxTime > 0) time.toFloat() / maxTime else 0f
                    val isPeak = hour == peakSlot
                    val barColor = if (isPeak) primaryColor else containerColor.copy(alpha = 0.6f + fraction * 0.4f)
                    val animatedFraction by animateFloatAsState(targetValue = fraction, animationSpec = tween(400), label = "hour_$hour")
                    Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height((48 * animatedFraction).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)).background(barColor))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                timeLabels.forEach { label -> Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun ArtistShelfCard(artist: ArtistStat, modifier: Modifier = Modifier) {
    Column(modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val photo = artist.thumbnailUrl.ifBlank { null }
        if (photo != null) {
            AsyncImage(model = photo.artworkAtSize(384), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp).clip(CircleShape))
        } else {
            Box(Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        Spacer(Modifier.height(8.dp))
        Text(artist.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(
            "${playCountLabel(artist.plays)} · ${formatDuration(artist.listenedSeconds.toLong())}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AlbumShelfCard(album: AlbumStat, modifier: Modifier = Modifier) {
    Column(modifier) {
        AsyncImage(model = album.thumbnailUrl.artworkAtSize(512), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(140.dp).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.height(6.dp))
        Text(album.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${playCountLabel(album.plays)} · ${formatDuration(album.listenedSeconds.toLong())}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatsYearPickerDialog(availableYears: List<Int>, onSelectYear: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Elegir año", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(availableYears, key = { it }) { year ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelectYear(year) },
                        label = { Text(year.toString(), fontWeight = FontWeight.Bold) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

internal fun playCountLabel(plays: Int): String = if (plays == 1) "1 vez" else "$plays veces"

internal fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
