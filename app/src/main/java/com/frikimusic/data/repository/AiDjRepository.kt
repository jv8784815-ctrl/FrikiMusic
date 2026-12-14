/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.primaryArtistName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow

@Singleton
class AiDjRepository @Inject constructor(
    private val playHistoryRepository: PlayHistoryRepository,
    private val geminiApiSettingsRepository: GeminiApiSettingsRepository,
    private val memoryStore: AiDjMemoryStore,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private data class Angle(val id: String, val instruction: String)

    suspend fun generateIntro(): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = geminiApiSettingsRepository.apiKey.value
        if (apiKey.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Falta configurar la API key de Gemini"))
        }
        runCatching {
            val angle = pickAngle()
            val prompt = buildPrompt(angle)
            val body = buildRequestBody(prompt).toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$ENDPOINT_BASE/$MODEL:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .post(body)
                .build()
            val raw = client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gemini respondió ${response.code}: $responseBody")
                }
                extractText(responseBody) ?: throw IllegalStateException("Gemini no devolvió texto")
            }
            val (intro, genres) = parseReply(raw)
            val cleanIntro = sanitizeForSpeech(intro)
            if (cleanIntro.isBlank()) throw IllegalStateException("Gemini devolvió una intro vacía")
            memoryStore.recordIntro(cleanIntro)
            memoryStore.recordAngle(angle.id)
            memoryStore.recordSession()
            genres?.let { memoryStore.saveTasteNotes(it) }
            cleanIntro
        }
    }

    fun topArtists(limit: Int = 6): List<String> {
        val events = playHistoryRepository.events.value
        if (events.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return events.groupBy { it.artist.primaryArtistName() }
            .mapValues { entry -> entry.value.sumOf { weightOf(it, now) } }
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    fun newArtistsLately(limit: Int = 3): List<String> {
        val events = playHistoryRepository.events.value
        if (events.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val cutoff = now - TimeUnit.DAYS.toMillis(NEW_ARTIST_WINDOW_DAYS)
        return events.groupBy { it.artist.primaryArtistName() }
            .filter { (_, plays) -> plays.minOf { it.playedAtMillis } >= cutoff && plays.size >= 2 }
            .entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .map { it.key }
    }

    fun skippedArtists(limit: Int = 3): List<String> {
        val events = playHistoryRepository.events.value
        return events.groupBy { it.artist.primaryArtistName() }
            .filter { (_, plays) -> plays.size >= 3 && plays.map { completionOf(it) }.average() < SKIP_COMPLETION }
            .entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .map { it.key }
    }

    private fun pickAngle(): Angle {
        val recent = memoryStore.recentAngles().toSet()
        val daysSinceLast = (System.currentTimeMillis() - memoryStore.lastSessionMillis()) / TimeUnit.DAYS.toMillis(1)
        val hasHistory = memoryStore.lastSessionMillis() > 0L
        val hasNewArtists = newArtistsLately().isNotEmpty()
        val pool = ANGLES.filter { angle ->
            when (angle.id) {
                "comeback" -> hasHistory && daysSinceLast >= 2
                "discovery" -> hasNewArtists
                else -> true
            }
        }
        val fresh = pool.filter { it.id !in recent }
        return (fresh.ifEmpty { pool }).random()
    }

    private fun buildPrompt(angle: Angle): String {
        val now = System.currentTimeMillis()
        val clock = LocalDateTime.now()
        return buildString {
            appendLine("MOMENTO: ${dayPartOf(clock.hour)} de ${dayNameOf(clock.dayOfWeek)}, son las ${clock.hour}:${clock.minute.toString().padStart(2, '0')}.")
            appendLine("SESIONES DE DJ PREVIAS: ${memoryStore.sessionCount.value}.")
            val last = memoryStore.lastSessionMillis()
            if (last > 0L) {
                val hours = TimeUnit.MILLISECONDS.toHours(now - last)
                appendLine("ÚLTIMA SESIÓN DE DJ: hace ${if (hours < 48) "$hours horas" else "${hours / 24} días"}.")
            }
            appendLine(buildTasteSummary())
            memoryStore.tasteNotes.value?.let { appendLine("ESTILOS QUE YA HABÍAS DEDUCIDO DE ESTA PERSONA: $it.") }
            val previous = memoryStore.recentIntros()
            if (previous.isNotEmpty()) {
                appendLine("BIENVENIDAS ANTERIORES (prohibido repetir sus arranques, giros o chistes):")
                previous.take(PROMPT_INTROS).forEach { appendLine("- $it") }
            }
            appendLine("ENFOQUE DE HOY: ${angle.instruction}")
        }
    }

    private fun buildTasteSummary(): String {
        val events = playHistoryRepository.events.value
        if (events.isEmpty()) return "HISTORIAL: todavía no tiene reproducciones registradas en la app."
        val now = System.currentTimeMillis()
        val recentCutoff = now - TimeUnit.DAYS.toMillis(RECENT_WINDOW_DAYS)
        val recent = events.filter { it.playedAtMillis >= recentCutoff }.ifEmpty { events }

        val topArtists = topArtists(5)
        val topSongs = recent.groupBy { it.songId }
            .entries
            .sortedByDescending { entry -> entry.value.sumOf { weightOf(it, now) } }
            .take(4)
            .mapNotNull { entry -> entry.value.firstOrNull() }
            .map { "${it.title} de ${it.artist}" }
        val lastPlayed = events.take(5).map { "${it.title} de ${it.artist}" }
        val newArtists = newArtistsLately()
        val skipped = skippedArtists()
        val typicalHour = events.take(300)
            .groupBy { dayPartOf(java.time.Instant.ofEpochMilli(it.playedAtMillis).atZone(java.time.ZoneId.systemDefault()).hour) }
            .maxByOrNull { it.value.size }?.key

        return buildString {
            if (topArtists.isNotEmpty()) appendLine("ARTISTAS QUE MÁS ESCUCHA (de mayor a menor): ${topArtists.joinToString(", ")}.")
            if (topSongs.isNotEmpty()) appendLine("CANCIONES QUE MÁS REPITE: ${topSongs.joinToString("; ")}.")
            if (lastPlayed.isNotEmpty()) appendLine("LO ÚLTIMO QUE SONÓ: ${lastPlayed.joinToString("; ")}.")
            if (newArtists.isNotEmpty()) appendLine("ARTISTAS QUE DESCUBRIÓ HACE POCO: ${newArtists.joinToString(", ")}.")
            if (skipped.isNotEmpty()) appendLine("ARTISTAS QUE SUELE SALTEAR: ${skipped.joinToString(", ")}.")
            typicalHour?.let { appendLine("SUELE ESCUCHAR MÁS DE: $it.") }
            appendLine("TOTAL DE REPRODUCCIONES REGISTRADAS: ${events.size}.")
        }.trim()
    }

    private fun weightOf(event: PlayEvent, now: Long): Double {
        val ageDays = ((now - event.playedAtMillis).coerceAtLeast(0L)).toDouble() / TimeUnit.DAYS.toMillis(1)
        val decay = 0.5.pow(ageDays / HALF_LIFE_DAYS)
        return (0.25 + completionOf(event)) * decay
    }

    private fun completionOf(event: PlayEvent): Double =
        if (event.durationSeconds > 0) {
            (event.listenedSeconds.toDouble() / event.durationSeconds).coerceIn(0.0, 1.0)
        } else {
            0.5
        }

    private fun dayPartOf(hour: Int): String = when (hour) {
        in 5..11 -> "la mañana"
        in 12..17 -> "la tarde"
        in 18..22 -> "la noche"
        else -> "la madrugada"
    }

    private fun dayNameOf(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "lunes"
        DayOfWeek.TUESDAY -> "martes"
        DayOfWeek.WEDNESDAY -> "miércoles"
        DayOfWeek.THURSDAY -> "jueves"
        DayOfWeek.FRIDAY -> "viernes"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private fun buildRequestBody(prompt: String): String {
        val payload = buildJsonObject {
            put("system_instruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", JsonPrimitive(SYSTEM_PROMPT)) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", JsonPrimitive(prompt)) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("maxOutputTokens", JsonPrimitive(320))
                put("temperature", JsonPrimitive(1.15))
                put("topP", JsonPrimitive(0.95))
                put("responseMimeType", JsonPrimitive("application/json"))
            })
        }
        return payload.toString()
    }

    private fun extractText(body: String): String? {
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val candidates = root["candidates"]?.jsonArray ?: return null
        val firstCandidate = candidates.firstOrNull()?.jsonObject ?: return null
        val parts = firstCandidate["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
        return parts.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content?.trim()
    }

    private fun parseReply(raw: String): Pair<String, String?> {
        val cleaned = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = runCatching { Json.parseToJsonElement(cleaned).jsonObject }.getOrNull()
        val intro = obj?.get("intro")?.jsonPrimitive?.content
        val genres = obj?.get("generos")?.jsonPrimitive?.content
        return if (intro != null) intro to genres else cleaned to null
    }

    private fun sanitizeForSpeech(text: String): String =
        text.replace(Regex("[*_#`\"“”]"), "")
            .replace(Regex("[\\p{So}\\p{Cs}]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private companion object {
        const val ENDPOINT_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
        const val MODEL = "gemini-3.1-flash-lite"
        const val HALF_LIFE_DAYS = 14.0
        const val RECENT_WINDOW_DAYS = 21L
        const val NEW_ARTIST_WINDOW_DAYS = 4L
        const val SKIP_COMPLETION = 0.3
        const val PROMPT_INTROS = 8

        val ANGLES = listOf(
            Angle("top_artist", "Gira la bienvenida alrededor de su artista favorito del momento y lo que se nota que le provoca."),
            Angle("time_of_day", "Conecta la bienvenida con la hora y el día actuales, y con el ánimo que suele traer ese momento."),
            Angle("discovery", "Comenta que hoy vas a mezclar algo que apenas está descubriendo con lo que ya domina."),
            Angle("streak", "Haz notar con humor una canción que repite demasiado."),
            Angle("genre_mood", "Habla del estilo o género que domina sus últimas semanas, sin nombrar más de dos artistas."),
            Angle("comeback", "Menciona que lleva un tiempo sin sesión de DJ y que ya lo extrañabas."),
            Angle("challenge", "Lánzale un pequeño reto: hoy vas a intentar sorprenderlo sin salirte de su gusto."),
            Angle("radio_vibe", "Preséntate como locutor de un programa de radio nocturno imaginario con nombre propio e inventado en el momento."),
            Angle("memory", "Haz referencia a algo concreto de lo último que sonó, como si lo recordaras de una charla anterior."),
        )

        const val SYSTEM_PROMPT = "Eres un DJ de radio con personalidad propia que habla en español latinoamericano " +
            "natural: cercano, con humor y ritmo, sin frases de manual ni cursilería. Recibes un perfil real de lo que " +
            "escucha un oyente y debes armar la bienvenida hablada para arrancar su sesión de Modo DJ. Reglas estrictas: " +
            "1) Entre 2 y 3 frases y menos de 45 palabras. " +
            "2) Nunca abras con saludos genéricos como hola, bienvenido o qué onda, y no repitas el arranque, el giro ni " +
            "el chiste de ninguna bienvenida anterior que se te muestre. " +
            "3) Menciona artistas o canciones concretas del perfil de forma natural, sin hacer listas. " +
            "4) No inventes datos que no estén en el perfil y no menciones lo que suele saltear, salvo para bromear con cariño. " +
            "5) Sin emojis, asteriscos, comillas ni hashtags, porque el texto se convierte a voz. " +
            "6) Responde únicamente con un JSON con dos campos: intro, con la bienvenida; y generos, con 3 a 5 géneros " +
            "o estilos que deduces de sus gustos, separados por comas."
    }
}
