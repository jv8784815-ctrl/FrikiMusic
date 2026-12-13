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

    /** Suma solo segundos a una escucha que ya se contó (progreso en vivo): no cuenta otra reproducción. */
    fun addSeconds(e: PlayEvent, delta: Int, zone: ZoneId) {
        val at = Instant.ofEpochMilli(e.playedAtMillis).atZone(zone)
        val secs = delta.toLong()
        seconds += secs
        hours[at.hour] += secs
        weekdays[at.dayOfWeek.value - 1] += secs
        songs[e.songId]?.let { it.seconds += secs }
        val name = e.artist.primaryArtistName().trim()
        if (name.isNotBlank()) artists[name.lowercase()]?.let { it.seconds += secs }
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
    val ageSongs: List<Tally> = emptyList(),
    val age: AgeGuess? = null,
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
        ageSongs = songs.take(12),
        topArtists = artists.take(10),
        firstSong = songs.filter { it.firstAt != Long.MAX_VALUE }.minByOrNull { it.firstAt },
        topSongByMonth = (1..12).map { byMonth[it]?.songs?.get(top?.id)?.plays ?: 0 },
    )
}

/** Edad "adivinada" a partir del año de lanzamiento de tus canciones más escuchadas. */
data class AgeGuess(val age: Int, val medianYear: Int, val birthYear: Int, val found: Int)

/** Mediana (ponderada por reproducciones) del año de tus canciones; se asume que la música que más
 *  suena es la de cuando tenías ~17 años. Devuelve null si hay menos de 3 canciones con año conocido. */
fun guessAge(songs: List<Tally>, years: Map<String, Int>, now: Int): AgeGuess? {
    val sample = songs.mapNotNull { s -> years[s.id]?.let { it to s.plays.coerceAtLeast(1) } }
    if (sample.size < 3) return null
    val sorted = sample.sortedBy { it.first }
    val half = sorted.sumOf { it.second } / 2.0
    var acc = 0
    var median = sorted.last().first
    for ((year, weight) in sorted) {
        acc += weight
        if (acc >= half) { median = year; break }
    }
    val birth = (median - 17).coerceIn(now - 75, now - 12)
    return AgeGuess(now - birth, median, birth, sample.size)
}

/** Título y frase graciosa según la edad adivinada. */
fun ageText(a: AgeGuess): Pair<String, String> {
    val decade = a.medianYear / 10 * 10
    val line = when {
        a.age <= 18 -> "Generación presente"
        a.age <= 25 -> "Vas con la hora"
        a.age <= 35 -> "Alma de los $decade"
        a.age <= 49 -> "Cuerpo aquí, cabeza en ${a.medianYear}"
        else -> "Clásico de los $decade"
    }
    val why = "Tus canciones suenan a ${a.medianYear}, así que naciste hacia ${a.birthYear}. ¿Acerté?"
    return line to why
}

/** "Estado sonoro": título y explicación según cómo escuchas. El primero que se cumple gana. */
fun soundStatus(d: YearData): Pair<String, String> {
    val secs = d.seconds.coerceAtLeast(1L)
    val plays = d.plays.coerceAtLeast(1)
    val artistShare = (d.topArtists.firstOrNull()?.seconds ?: 0L).toFloat() / secs
    val songShare = (d.topSongs.firstOrNull()?.plays ?: 0).toFloat() / plays
    val variety = d.uniqueArtists.toFloat() / plays
    val hoursPerDay = secs / d.activeDays.coerceAtLeast(1) / 3600f
    val monthShare = (d.monthSeconds.maxOrNull() ?: 0L).toFloat() / secs
    val topGenre = d.genres.firstOrNull()
    val topTwo = d.topArtists.take(2).sumOf { it.seconds }.toFloat() / secs
    val topFive = d.topArtists.take(5).sumOf { it.seconds }.toFloat() / secs
    val firstHalf = d.monthSeconds.take(3).sum().toFloat() / secs
    val lastQuarter = d.monthSeconds.takeLast(3).sum().toFloat() / secs
    val sameFirstAndTop = d.firstSong != null && d.firstSong.id == d.topSongs.firstOrNull()?.id
    return when {
        artistShare >= 0.35f -> "Casados" to "Tú y ${d.topArtists.first().title} ya comparten cuenta."
        songShare >= 0.10f -> "En bucle" to "Encontraste una canción y no la soltaste."
        d.streak >= 90 -> "Sin días libres" to "${d.streak} días seguidos escuchando. La música no pide vacaciones."
        hoursPerDay >= 5f -> "Maratonista" to "${"%.1f".format(hoursPerDay)} horas por cada día que entras. Eso ya es un trabajo."
        d.peakHour in 0..4 -> "Turno de noche" to "Tu hora fuerte son las ${d.peakHour}:00. Los vecinos ya te conocen."
        d.peakHour in 5..8 -> "Madrugador" to "A las ${d.peakHour}:00 ya tienes los audífonos puestos."
        monthShare >= 0.25f -> "Fase intensa" to "Un solo mes se llevó el ${(monthShare * 100).toInt()} % de tu año."
        topGenre != null && topGenre.percent >= 65 -> "Un solo carril" to "El ${topGenre.percent} % de tu año es ${topGenre.name}. Cero dudas."
        variety >= 0.25f -> "Relación abierta" to "Un artista distinto cada rato. Sin compromisos."
        d.genres.size >= 4 && (topGenre?.percent ?: 100) <= 35 -> "Todoterreno" to "Cuatro géneros en tu podio y ninguno manda."
        d.uniqueSongs >= 400 -> "Cazador de rarezas" to "${d.uniqueSongs} canciones distintas. Siempre buscando la próxima."
        d.activeDays >= 250 -> "De rutina" to "Sonaste ${d.activeDays} días del año. Hábito sano."
        topTwo >= 0.50f -> "Dúo dinámico" to "Dos artistas se llevan la mitad de tu año."
        topFive >= 0.65f -> "Club selecto" to "Cinco artistas mandan en tu año. Los demás hacen fila."
        sameFirstAndTop -> "De principio a fin" to "La primera canción de tu año sigue siendo tu favorita."
        firstHalf >= 0.40f -> "Arranque fuerte" to "Un ${(firstHalf * 100).toInt()} % de tu año se fue en los tres primeros meses."
        lastQuarter >= 0.40f -> "Final de película" to "Dejaste lo mejor para los últimos tres meses."
        d.uniqueArtists >= 150 -> "Coleccionista de artistas" to "${d.uniqueArtists} artistas distintos. Tienes de todo."
        hoursPerDay < 0.5f -> "Dosis pequeñas" to "Poca música por día, pero constante. Sin atracones."
        d.peakHour in 12..14 -> "Hora del almuerzo" to "Tu música suena más fuerte pasado el mediodía."
        d.peakHour in 15..18 -> "Tarde de sofá" to "Tu hora fuerte son las ${d.peakHour}:00. Plan tranquilo."
        artistShare >= 0.18f -> "Relación estable" to "Tienes favoritos y vuelves siempre."
        else -> "Conociéndose" to "Un poco de todo, todavía decidiendo."
    }
}
