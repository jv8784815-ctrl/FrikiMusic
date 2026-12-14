/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.WrappedArtist
import com.frikimusic.data.model.WrappedData
import com.frikimusic.data.model.WrappedGenre
import com.frikimusic.data.model.WrappedSong
import com.frikimusic.data.model.primaryArtistName
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.exp
import javax.inject.Singleton

@Singleton
class WrappedRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val history: PlayHistoryRepository,
    private val artistPhotos: ArtistPhotoRepository,
    private val artistGenres: ArtistGenreRepository,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun keyOf(year: Int, month: Int): String = "%04d-%02d".format(year, month)

    fun currentKey(): String = YearMonth.now(zone).let { keyOf(it.year, it.monthValue) }

    fun previousKey(): String = YearMonth.now(zone).minusMonths(1).let { keyOf(it.year, it.monthValue) }

    fun availableMonths(): List<String> {
        val fromEvents = history.events.value
            .groupBy { monthKeyOf(it.playedAtMillis) }
            .filterValues { it.size >= MIN_PLAYS }
            .keys
        val archived = preferences.all.keys
            .filter { it.startsWith(ARCHIVE_PREFIX) }
            .map { it.removePrefix(ARCHIVE_PREFIX) }
        return (fromEvents + archived).distinct().sortedDescending()
    }

    fun demo(): WrappedData {
        val real = availableMonths().firstOrNull()?.let { load(it) }
        val base = real ?: sampleData()
        val artists = padArtists(base.topArtists)
        val songs = padSongs(base.topSongs)
        return base.copy(
            topArtists = artists,
            topSongs = songs,
            longestStreak = if (base.longestStreak >= 2) base.longestStreak else 7,
            newArtists = if (base.newArtists > 0) base.newArtists else 4,
            previousTotalSeconds = base.previousTotalSeconds ?: (base.totalSeconds * 0.78).toLong(),
            inProgress = false,
        )
    }

    fun artistNames(data: WrappedData): List<String> {
        val fromHistory = history.events.value
            .filter { monthKeyOf(it.playedAtMillis) == data.monthKey }
            .groupBy { it.artist.primaryArtistName().trim().lowercase() }
            .filterKeys { it.isNotBlank() }
            .values
            .sortedByDescending { plays -> plays.sumOf { it.listenedSeconds } }
            .map { plays -> plays.first().artist.primaryArtistName().trim() }
        return fromHistory
            .ifEmpty { (data.artistPool ?: data.topArtists).map { it.name } }
            .filterNot { it.startsWith(SAMPLE_ARTIST_PREFIX) }
            .take(COUNTRY_ARTISTS)
    }

    suspend fun withGenres(data: WrappedData): WrappedData {
        if (!data.topGenres.isNullOrEmpty()) return data
        val pool = (data.artistPool ?: data.topArtists)
            .filterNot { it.name.startsWith(SAMPLE_ARTIST_PREFIX) }
            .take(GENRE_ARTISTS)
        if (pool.isEmpty()) return data
        val byArtist = artistGenres.genresFor(pool.map { it.name })
        val totals = LinkedHashMap<String, Long>()
        pool.forEach { artist ->
            val genre = byArtist[artist.name] ?: return@forEach
            totals[genre] = (totals[genre] ?: 0L) + artist.listenedSeconds.toLong().coerceAtLeast(1L)
        }
        if (totals.isEmpty()) return data
        val sum = totals.values.sum().coerceAtLeast(1L)
        val genres = totals.entries
            .sortedByDescending { it.value }
            .take(GENRE_COUNT)
            .map { WrappedGenre(it.key, it.value, (it.value * 100 / sum).toInt().coerceAtLeast(1)) }
        return data.copy(topGenres = genres)
    }

    suspend fun demoWithGenres(): WrappedData {
        val enriched = withGenres(demo())
        if (!enriched.topGenres.isNullOrEmpty()) return enriched
        return enriched.copy(
            topGenres = listOf(
                WrappedGenre("Rap", 52_000L, 48),
                WrappedGenre("Trap", 26_000L, 24),
                WrappedGenre("Pop", 17_000L, 16),
                WrappedGenre("Rock", 13_000L, 12),
            ),
        )
    }

    private fun padArtists(real: List<WrappedArtist>): List<WrappedArtist> {
        val filler = (1..TOP_COUNT).map {
            WrappedArtist(name = "$SAMPLE_ARTIST_PREFIX $it", thumbnailUrl = "", plays = 60 - it * 8, listenedSeconds = (60 - it * 8) * 210)
        }
        return (real + filler.drop(real.size)).take(TOP_COUNT)
    }

    private fun padSongs(real: List<WrappedSong>): List<WrappedSong> {
        val filler = (1..TOP_COUNT).map {
            WrappedSong(
                songId = "demo_$it",
                title = "Canción de ejemplo $it",
                artist = "$SAMPLE_ARTIST_PREFIX $it",
                thumbnailUrl = "",
                plays = 40 - it * 6,
                listenedSeconds = (40 - it * 6) * 200,
            )
        }
        return (real + filler.drop(real.size)).take(TOP_COUNT)
    }

    private fun sampleData(): WrappedData {
        val previous = YearMonth.now(zone).minusMonths(1)
        val hours = List(24) { hour -> (3600.0 * exp(-((hour - 22.0) * (hour - 22.0)) / 18.0)).toLong() + 240L }
        val weekdays = listOf(5400L, 4800L, 5100L, 6200L, 8800L, 12400L, 9300L)
        return WrappedData(
            monthKey = keyOf(previous.year, previous.monthValue),
            year = previous.year,
            month = previous.monthValue,
            totalSeconds = 61_800L * 3,
            totalPlays = 640,
            uniqueSongs = 212,
            uniqueArtists = 58,
            activeDays = 26,
            daysInMonth = previous.lengthOfMonth(),
            longestStreak = 9,
            peakHour = 22,
            hourSeconds = hours,
            weekdaySeconds = weekdays,
            topArtists = emptyList(),
            topSongs = emptyList(),
            newArtists = 11,
            previousTotalSeconds = 61_800L * 2,
        )
    }

    private fun closingDay(today: java.time.LocalDate): Int = minOf(30, today.lengthOfMonth())

    fun pendingPromptKey(): String? {
        val today = java.time.LocalDate.now(zone)
        if (today.monthValue == 12) return null
        if (today.dayOfMonth < closingDay(today)) return null
        val current = currentKey()
        val last = preferences.getString(KEY_LAST_PROMPT, null)
        if (last != null && last >= current) return null
        return current
    }

    private fun isLastDayOf(year: Int, month: Int): Boolean {
        val today = java.time.LocalDate.now(zone)
        return today.year == year && today.monthValue == month && today.dayOfMonth >= closingDay(today)
    }

    fun markPrompted(key: String) {
        preferences.edit().putString(KEY_LAST_PROMPT, key).apply()
    }

    fun load(key: String): WrappedData? {
        val parts = key.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val completed = key < currentKey()
        if (completed) {
            archived(key)?.let { return it }
        }
        val built = build(year, month, completed) ?: return null
        if (completed) {
            preferences.edit().putString(ARCHIVE_PREFIX + key, gson.toJson(built)).apply()
        }
        return built
    }

    private fun archived(key: String): WrappedData? = runCatching {
        preferences.getString(ARCHIVE_PREFIX + key, null)?.let { gson.fromJson(it, WrappedData::class.java) }
    }.getOrNull()

    private fun monthKeyOf(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).let { keyOf(it.year, it.monthValue) }

    private fun build(year: Int, month: Int, completed: Boolean): WrappedData? {
        val yearMonth = YearMonth.of(year, month)
        val start = yearMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val all = history.events.value
        val events = all.filter { it.playedAtMillis in start until end }
        if (events.size < MIN_PLAYS) return null

        val songs = events
            .groupBy { it.songId }
            .map { (_, plays) ->
                val last = plays.maxBy { it.playedAtMillis }
                WrappedSong(
                    songId = last.songId,
                    title = last.title,
                    artist = last.artist,
                    thumbnailUrl = last.thumbnailUrl,
                    plays = plays.size,
                    listenedSeconds = plays.sumOf { it.listenedSeconds },
                )
            }
            .sortedWith(compareByDescending<WrappedSong> { it.plays }.thenByDescending { it.listenedSeconds })

        val artistGroups = events
            .groupBy { it.artist.primaryArtistName().trim().lowercase() }
            .filterKeys { it.isNotBlank() }

        val artists = artistGroups
            .map { (_, plays) ->
                val displayName = plays.groupingBy { it.artist.primaryArtistName().trim() }
                    .eachCount()
                    .maxByOrNull { it.value }!!.key
                val fallbackThumbnail = plays.maxByOrNull { it.playedAtMillis }?.thumbnailUrl.orEmpty()
                WrappedArtist(
                    name = displayName,
                    thumbnailUrl = artistPhotos.cachedPhoto(displayName) ?: fallbackThumbnail,
                    plays = plays.size,
                    listenedSeconds = plays.sumOf { it.listenedSeconds },
                )
            }
            .sortedByDescending { it.listenedSeconds }

        artists.take(TOP_COUNT).forEach { artistPhotos.ensurePhoto(it.name) }

        val days = events.map { Instant.ofEpochMilli(it.playedAtMillis).atZone(zone).toLocalDate() }.distinct().sorted()
        val hourSeconds = LongArray(24)
        val weekdaySeconds = LongArray(7)
        events.forEach { event ->
            val moment = Instant.ofEpochMilli(event.playedAtMillis).atZone(zone)
            hourSeconds[moment.hour] += event.listenedSeconds.toLong()
            weekdaySeconds[moment.dayOfWeek.value - 1] += event.listenedSeconds.toLong()
        }
        val peakHour = hourSeconds.indices.maxByOrNull { hourSeconds[it] } ?: 0

        val seenBefore = all.asSequence()
            .filter { it.playedAtMillis < start }
            .map { it.artist.primaryArtistName().trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        val hasEarlierHistory = seenBefore.isNotEmpty()
        val newArtists = if (hasEarlierHistory) artistGroups.keys.count { it !in seenBefore } else 0

        val previousStart = yearMonth.minusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val previousEvents = all.filter { it.playedAtMillis in previousStart until start }
        val previousTotal = previousEvents.takeIf { it.size >= MIN_PLAYS }
            ?.sumOf { it.listenedSeconds.toLong() }

        return WrappedData(
            monthKey = keyOf(year, month),
            year = year,
            month = month,
            totalSeconds = events.sumOf { it.listenedSeconds.toLong() },
            totalPlays = events.size,
            uniqueSongs = songs.size,
            uniqueArtists = artistGroups.size,
            activeDays = days.size,
            daysInMonth = yearMonth.lengthOfMonth(),
            longestStreak = longestStreak(days),
            peakHour = peakHour,
            hourSeconds = hourSeconds.toList(),
            weekdaySeconds = weekdaySeconds.toList(),
            topArtists = artists.take(TOP_COUNT),
            artistPool = artists.take(POOL_COUNT).map { it.copy(thumbnailUrl = "") },
            topSongs = songs.take(TOP_COUNT),
            newArtists = newArtists,
            previousTotalSeconds = previousTotal,
            inProgress = !completed && !isLastDayOf(year, month),
        )
    }

    private fun longestStreak(days: List<LocalDate>): Int {
        if (days.isEmpty()) return 0
        var best = 1
        var current = 1
        for (index in 1 until days.size) {
            if (days[index].toEpochDay() - days[index - 1].toEpochDay() == 1L) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    private companion object {
        const val PREFS_NAME = "wrapped_months"
        const val ARCHIVE_PREFIX = "month_"
        const val KEY_LAST_PROMPT = "last_prompt_key"
        const val MIN_PLAYS = 10
        const val TOP_COUNT = 5
        const val POOL_COUNT = 12
        const val GENRE_ARTISTS = 10
        const val GENRE_COUNT = 4
        const val COUNTRY_ARTISTS = 60
        const val SAMPLE_ARTIST_PREFIX = "Artista de ejemplo"
    }
}
