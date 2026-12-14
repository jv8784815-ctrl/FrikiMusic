/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.primaryArtistName
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.PlayHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

private val deviceZone: ZoneId = ZoneId.systemDefault()

data class SongStat(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val album: String?,
    val plays: Int,
    val durationSeconds: Int,
    val listenedSeconds: Int,
)
data class ArtistStat(val name: String, val plays: Int, val listenedSeconds: Int, val thumbnailUrl: String)
data class AlbumStat(val name: String, val thumbnailUrl: String, val plays: Int, val listenedSeconds: Int)
data class ListeningByDate(val epochDay: Long, val dayLabel: String, val timeListenedSeconds: Long)

sealed interface StatsScreenState {
    data object Loading : StatsScreenState
    data object Empty : StatsScreenState
    data class Success(val data: StatsUiData) : StatsScreenState
    data class Error(val message: String) : StatsScreenState
}

data class StatsUiData(
    val selectedOption: OptionStats,
    val selectedPeriodIndex: Int,
    val periodChipLabels: List<Pair<Int, String>>,
    val visibleRankedSongs: List<SongStat>,
    val rankedSongCount: Int,
    val mostPlayedArtists: List<ArtistStat>,
    val mostPlayedAlbums: List<AlbumStat>,
    val listeningByHour: List<ListeningBySlot>,
    val listeningByDayOfWeek: List<ListeningBySlot>,
    val listeningTrend: List<ListeningByDate>,
    val listeningSummary: ListeningSummary,
    val availableYears: List<Int>,
    val isSongListExpanded: Boolean,
    val canExpandSongList: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val history: PlayHistoryRepository,
    private val artistPhotoRepository: ArtistPhotoRepository,
) : ViewModel() {

    private val selectedOption = MutableStateFlow(OptionStats.CONTINUOUS)
    private val indexChips = MutableStateFlow(0)
    private val isSongListExpanded = MutableStateFlow(false)
    private val isYearPickerOpen = MutableStateFlow(false)

    val yearPickerOpen: StateFlow<Boolean> = isYearPickerOpen.asStateFlow()

    fun onOptionSelected(option: OptionStats) {
        if (selectedOption.value == option) return
        selectedOption.value = option
        indexChips.value = 0
        isSongListExpanded.value = false
    }

    fun onChipIndexChanged(index: Int) {
        if (indexChips.value == index) return
        indexChips.value = index
        isSongListExpanded.value = false
    }

    fun toggleSongListExpanded() {
        isSongListExpanded.value = !isSongListExpanded.value
    }

    fun showYearPicker() {
        isYearPickerOpen.value = true
    }

    fun dismissYearPicker() {
        isYearPickerOpen.value = false
    }

    fun selectYear(year: Int, availableYears: List<Int>) {
        val index = availableYears.indexOf(year).coerceAtLeast(0)
        selectedOption.value = OptionStats.YEARS
        indexChips.value = index
        isSongListExpanded.value = false
        isYearPickerOpen.value = false
    }

    private fun periodPair() = combine(selectedOption, indexChips) { opt, idx -> opt to idx }

    private val firstEventMillis = history.events.map { events -> events.minOfOrNull { it.playedAtMillis } }

    private val filteredEvents =
        combine(history.events, periodPair()) { events, (selection, index) ->
            val now = LocalDateTime.now()
            val from = statToPeriodStart(selection, index, now)
            val to = statToPeriodEnd(selection, index, now)
            events.filter { it.playedAtMillis in from..to }
        }

    private val meta = combine(firstEventMillis, artistPhotoRepository.photos) { first, _ -> first }

    private val trend = history.events.map { events -> computeTrend(events) }

    val screenState: StateFlow<StatsScreenState> =
        combine(
            filteredEvents,
            meta,
            selectedOption,
            indexChips,
            isSongListExpanded,
            trend,
        ) { flowValues ->
            @Suppress("UNCHECKED_CAST")
            val events = flowValues[0] as List<PlayEvent>
            val firstEvent = flowValues[1] as Long?
            val option = flowValues[2] as OptionStats
            val chipIndex = flowValues[3] as Int
            val expanded = flowValues[4] as Boolean
            val listeningTrend = flowValues[5] as List<ListeningByDate>

            if (history.events.value.isEmpty()) return@combine StatsScreenState.Empty

            val aggregate = aggregate(events)
            val chipLabels = buildPeriodChipLabels(option, firstEvent)
            val availableYears = computeAvailableYears(firstEvent)

            StatsScreenState.Success(
                StatsUiData(
                    selectedOption = option,
                    selectedPeriodIndex = chipIndex,
                    periodChipLabels = chipLabels,
                    visibleRankedSongs = if (expanded) aggregate.songs else aggregate.songs.take(COLLAPSED_SONG_COUNT),
                    rankedSongCount = aggregate.songs.size,
                    mostPlayedArtists = aggregate.artists,
                    mostPlayedAlbums = aggregate.albums,
                    listeningByHour = aggregate.byHour,
                    listeningByDayOfWeek = aggregate.byDay,
                    listeningTrend = listeningTrend,
                    listeningSummary = aggregate.summary,
                    availableYears = availableYears,
                    isSongListExpanded = expanded,
                    canExpandSongList = aggregate.songs.size > COLLAPSED_SONG_COUNT,
                ),
            )
        }.flowOn(Dispatchers.Default)
            .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(StatsScreenState.Error("No se pudieron cargar las estadísticas."))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsScreenState.Loading,
        )

    private fun computeAvailableYears(firstEventMillis: Long?): List<Int> {
        val currentYear = LocalDateTime.now().year
        val startYear = firstEventMillis?.let {
            Instant.ofEpochMilli(it).atZone(deviceZone).year
        } ?: currentYear
        return (currentYear downTo startYear).toList()
    }

    private data class Aggregate(
        val songs: List<SongStat>,
        val artists: List<ArtistStat>,
        val albums: List<AlbumStat>,
        val byHour: List<ListeningBySlot>,
        val byDay: List<ListeningBySlot>,
        val summary: ListeningSummary,
    )

    private fun aggregate(events: List<PlayEvent>): Aggregate {
        val songs = events
            .groupBy { it.songId }
            .map { (_, plays) ->
                val last = plays.maxBy { it.playedAtMillis }
                SongStat(
                    songId = last.songId,
                    title = last.title,
                    artist = last.artist,
                    thumbnailUrl = last.thumbnailUrl,
                    album = last.album,
                    plays = plays.size,
                    durationSeconds = last.durationSeconds,
                    listenedSeconds = plays.sumOf { it.listenedSeconds },
                )
            }
            .sortedByDescending { it.plays }

        val artists = events
            .groupBy { it.artist.primaryArtistName().trim().lowercase() }
            .filter { it.key.isNotBlank() }
            .map { (_, plays) ->
                val displayName = plays.groupingBy { it.artist.primaryArtistName().trim() }
                    .eachCount()
                    .maxByOrNull { it.value }!!.key
                val fallbackThumbnail = plays.maxByOrNull { it.playedAtMillis }?.thumbnailUrl.orEmpty()
                ArtistStat(
                    name = displayName,
                    plays = plays.size,
                    listenedSeconds = plays.sumOf { it.listenedSeconds },
                    thumbnailUrl = artistPhotoRepository.cachedPhoto(displayName) ?: fallbackThumbnail,
                )
            }
            .sortedByDescending { it.listenedSeconds }

        artists.take(6).forEach { artistPhotoRepository.ensurePhoto(it.name) }

        val albums = events
            .filter { !it.album.isNullOrBlank() && !it.album.equals(it.title, ignoreCase = true) }
            .groupBy { it.album!! }
            .map { (name, plays) ->
                AlbumStat(
                    name = name,
                    thumbnailUrl = plays.first().thumbnailUrl,
                    plays = plays.size,
                    listenedSeconds = plays.sumOf { it.listenedSeconds },
                )
            }
            .sortedByDescending { it.listenedSeconds }

        val hourTotals = LongArray(24)
        val dayTotals = LongArray(7)
        events.forEach { event ->
            hourTotals[hourOf(event.playedAtMillis)] += event.listenedSeconds.toLong()
            dayTotals[dayOfWeekOf(event.playedAtMillis)] += event.listenedSeconds.toLong()
        }
        val byHour = hourTotals.indices.map { hour ->
            ListeningBySlot(slot = hour, timeListenedSeconds = hourTotals[hour])
        }
        val byDay = dayTotals.indices.map { day ->
            ListeningBySlot(slot = day, timeListenedSeconds = dayTotals[day])
        }

        val summary = ListeningSummary(
            totalPlayCount = events.size,
            totalTimeListenedSeconds = events.sumOf { it.listenedSeconds.toLong() },
            uniqueSongsCount = songs.size,
            uniqueArtistsCount = artists.size,
            uniqueAlbumsCount = albums.size,
        )

        return Aggregate(songs = songs, artists = artists, albums = albums, byHour = byHour, byDay = byDay, summary = summary)
    }

     
    private fun computeTrend(events: List<PlayEvent>): List<ListeningByDate> {
        val today = java.time.LocalDate.now()
        val dayLabelFormatter = DateTimeFormatter.ofPattern("EEE d", java.util.Locale("es", "ES"))
        val byEpochDay = events.groupBy {
            Instant.ofEpochMilli(it.playedAtMillis).atZone(deviceZone).toLocalDate().toEpochDay()
        }
        return (13 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val seconds = byEpochDay[date.toEpochDay()]?.sumOf { it.listenedSeconds.toLong() } ?: 0L
            ListeningByDate(
                epochDay = date.toEpochDay(),
                dayLabel = date.format(dayLabelFormatter),
                timeListenedSeconds = seconds,
            )
        }
    }

    private fun hourOf(millis: Long): Int =
        Instant.ofEpochMilli(millis).atZone(deviceZone).hour

    private fun dayOfWeekOf(millis: Long): Int =
        Instant.ofEpochMilli(millis).atZone(deviceZone).dayOfWeek.value % 7

    private companion object {
        const val COLLAPSED_SONG_COUNT = 5
    }
}
