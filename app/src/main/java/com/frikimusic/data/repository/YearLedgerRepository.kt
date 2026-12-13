package com.frikimusic.data.repository

import android.content.Context
import android.util.Log
import com.frikimusic.data.model.MonthLedger
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.Tally
import com.frikimusic.data.model.WrappedData
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YearLedgerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val gson = Gson()
    private val folder = File(context.filesDir, "wrapped_ledger")
    private val zone: ZoneId get() = ZoneId.systemDefault()

    // Una sola cola: así nunca hay dos escrituras a la vez.
    private val queue = Channel<() -> Unit>(Channel.UNLIMITED)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (task in queue) runCatching(task).onFailure { Log.w("Frikimusic", "Registro anual: ${it.message}") }
        }
    }

    private fun monthOf(millis: Long) = YearMonth.from(Instant.ofEpochMilli(millis).atZone(zone))
    private fun file(ym: YearMonth) = File(folder, "$ym.json")
    private fun read(ym: YearMonth): MonthLedger? = runCatching {
        file(ym).takeIf { it.exists() }?.let { gson.fromJson(it.readText(), MonthLedger::class.java) }
    }.getOrNull()

    private fun write(ym: YearMonth, ledger: MonthLedger) {
        folder.mkdirs()
        val temp = File(folder, "$ym.tmp")
        temp.writeText(gson.toJson(ledger))
        temp.renameTo(file(ym))
    }

    fun add(event: PlayEvent) {
        queue.trySend {
            val ym = monthOf(event.playedAtMillis)
            write(ym, (read(ym) ?: MonthLedger(ym.monthValue)).also { it.add(event, zone) })
        }
    }

    /** Suma segundos a una escucha ya registrada (progreso en vivo). */
    fun addSeconds(event: PlayEvent, deltaSeconds: Int) {
        queue.trySend {
            val ym = monthOf(event.playedAtMillis)
            val ledger = read(ym) ?: return@trySend
            ledger.addSeconds(event, deltaSeconds, zone)
            write(ym, ledger)
        }
    }

    /** Primera vez: rellena con el historial y con los resúmenes mensuales ya archivados. */
    fun backfill(events: List<PlayEvent>) {
        queue.trySend {
            val done = File(folder, "backfill_done")
            if (done.exists()) return@trySend
            val months = events.groupBy { monthOf(it.playedAtMillis) }
                .mapValues { (ym, list) -> MonthLedger(ym.monthValue).also { l -> list.forEach { l.add(it, zone) } } }
                .toMutableMap()
            context.getSharedPreferences("wrapped_months", Context.MODE_PRIVATE).all
                .filterKeys { it.startsWith("month_") }
                .forEach { (key, json) ->
                    runCatching {
                        val ym = YearMonth.parse(key.removePrefix("month_"))
                        val old = gson.fromJson(json as String, WrappedData::class.java)
                        // Si el historial ya recortó ese mes, el archivo tiene más datos.
                        if (old.totalPlays > (months[ym]?.plays ?: 0)) months[ym] = fromArchive(old)
                    }
                }
            months.forEach { (ym, ledger) -> write(ym, ledger) }
            folder.mkdirs()
            done.createNewFile()
        }
    }

    private fun fromArchive(d: WrappedData) = MonthLedger(d.month, d.totalPlays, d.totalSeconds).also { l ->
        d.topSongs.forEach {
            l.songs[it.songId] = Tally(it.songId, it.title, it.artist, it.thumbnailUrl, it.plays, it.listenedSeconds.toLong())
        }
        (d.artistPool ?: d.topArtists).forEach {
            val key = it.name.lowercase()
            l.artists[key] = Tally(key, it.name, it.name, it.thumbnailUrl, it.plays, it.listenedSeconds.toLong())
        }
        d.hourSeconds.take(24).forEachIndexed { i, v -> l.hours[i] = v }
        d.weekdaySeconds.take(7).forEachIndexed { i, v -> l.weekdays[i] = v }
        // Del archivo solo sabemos cuántos días hubo, no cuáles.
        val first = YearMonth.of(d.year, d.month).atDay(1).toEpochDay()
        repeat(d.activeDays) { l.days += first + it }
    }

    suspend fun months(year: Int): List<MonthLedger> {
        val result = CompletableDeferred<List<MonthLedger>>()
        queue.trySend {
            result.complete(runCatching { (1..12).mapNotNull { read(YearMonth.of(year, it)) } }.getOrDefault(emptyList()))
        }
        return result.await()
    }
}
