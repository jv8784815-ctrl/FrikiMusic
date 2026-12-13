package com.frikimusic.data.model

import java.time.Instant
import java.time.ZoneId

data class Tally(
    val id: String, var title: String, var artist: String, var thumb: String,
    var plays: Int = 0, var seconds: Long = 0, var firstAt: Long = Long.MAX_VALUE,
)

/** Resumen compacto de un mes. No se recorta, a diferencia del historial. */
data class MonthLedger(
    val month: Int,
    var plays: Int = 0,
    var seconds: Long = 0,
    val songs: MutableMap<String, Tally> = mutableMapOf(),
    val artists: MutableMap<String, Tally> = mutableMapOf(),
    val days: MutableSet<Long> = mutableSetOf(),
    val hours: LongArray = LongArray(24),
    val weekdays: LongArray = LongArray(7),
) {
    fun add(e: PlayEvent, zone: ZoneId) {
        val at = Instant.ofEpochMilli(e.playedAtMillis).atZone(zone)
        val secs = e.listenedSeconds.toLong()
        plays++
        seconds += secs
        days += at.toLocalDate().toEpochDay()
        hours[at.hour] += secs
        weekdays[at.dayOfWeek.value - 1] += secs
        fun MutableMap<String, Tally>.count(key: String, title: String) {
            val t = getOrPut(key) { Tally(key, title, e.artist, e.thumbnailUrl) }
            t.plays++
            t.seconds += secs
            t.firstAt = minOf(t.firstAt, e.playedAtMillis)
        }
        songs.count(e.songId, e.title)
        val name = e.artist.primaryArtistName().trim()
        if (name.isNotBlank()) artists.count(name.lowercase(), name)
    }
}

data class YearData(
    val year: Int,
    val plays: Int,
    val seconds: Long,
    val uniqueSongs: Int,
    val uniqueArtists: Int,
    val activeDays: Int,
    val streak: Int,
    val peakHour: Int,
    val monthSeconds: List<Long>,
    val monthTop: List<Tally?>,
    val topSongs: List<Tally>,
    val topArtists: List<Tally>,
    val firstSong: Tally?,
    val topSongByMonth: List<Int>,
    val genres: List<WrappedGenre> = emptyList(),
    val isTest: Boolean = false,
)

private val ranking = compareByDescending<Tally> { it.plays }.thenByDescending { it.seconds }

private fun merge(maps: List<Map<String, Tally>>): List<Tally> {
    val out = HashMap<String, Tally>()
    maps.forEach { map ->
        map.forEach { (key, t) ->
            val acc = out.getOrPut(key) { t.copy(plays = 0, seconds = 0, firstAt = Long.MAX_VALUE) }
            acc.plays += t.plays
            acc.seconds += t.seconds
            acc.firstAt = minOf(acc.firstAt, t.firstAt)
            if (t.thumb.isNotBlank()) acc.thumb = t.thumb
        }
    }
    return out.values.sortedWith(ranking)
}

/** Mezcla todos los meses de un año. Devuelve null si no hay nada. */
fun buildYear(year: Int, months: List<MonthLedger>): YearData? {
    if (months.sumOf { it.plays } == 0) return null
    val songs = merge(months.map { it.songs })
    val artists = merge(months.map { it.artists }).sortedByDescending { it.seconds }
    val byMonth = months.associateBy { it.month }
    val days = months.flatMap { it.days }.distinct().sorted()
    var best = 0
    var run = 0
    days.forEachIndexed { i, d ->
        run = if (i > 0 && d - days[i - 1] == 1L) run + 1 else 1
        best = maxOf(best, run)
    }
    val hours = LongArray(24) { h -> months.sumOf { it.hours[h] } }
    val top = songs.firstOrNull()
    return YearData(
        year = year,
        plays = months.sumOf { it.plays },
        seconds = months.sumOf { it.seconds },
        uniqueSongs = songs.size,
        uniqueArtists = artists.size,
        activeDays = days.size,
        streak = best,
        peakHour = hours.indices.maxByOrNull { hours[it] } ?: 0,
        monthSeconds = (1..12).map { byMonth[it]?.seconds ?: 0L },
        monthTop = (1..12).map { byMonth[it]?.songs?.values?.minWithOrNull(ranking) },
        topSongs = songs.take(5),
        topArtists = artists.take(10),
        firstSong = songs.filter { it.firstAt != Long.MAX_VALUE }.minByOrNull { it.firstAt },
        topSongByMonth = (1..12).map { byMonth[it]?.songs?.get(top?.id)?.plays ?: 0 },
    )
}

/** "Estado sonoro": título y explicación según cómo escuchas. */
fun soundStatus(d: YearData): Pair<String, String> {
    val artistShare = (d.topArtists.firstOrNull()?.seconds ?: 0L).toFloat() / d.seconds.coerceAtLeast(1L)
    val songShare = (d.topSongs.firstOrNull()?.plays ?: 0).toFloat() / d.plays.coerceAtLeast(1)
    return when {
        artistShare >= 0.35f -> "Casados" to "Tú y ${d.topArtists.first().title} ya comparten cuenta."
        songShare >= 0.10f -> "En bucle" to "Encontraste una canción y no la soltaste."
        d.uniqueArtists.toFloat() / d.plays.coerceAtLeast(1) >= 0.25f -> "Relación abierta" to "Un artista distinto cada rato. Sin compromisos."
        artistShare >= 0.18f -> "Relación estable" to "Tienes favoritos y vuelves siempre."
        else -> "Conociéndose" to "Un poco de todo, todavía decidiendo."
    }
}
