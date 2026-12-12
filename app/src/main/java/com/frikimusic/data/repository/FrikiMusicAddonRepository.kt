package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.Song
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val ADDON_CATEGORY_MUSIC_SOURCE = "music-source"

data class FrikiMusicQualityOption(val label: String, val value: String)

data class FrikiMusicAddon(
    val id: String,
    val name: String,
    val version: String,
    val baseUrl: String,
    val enabled: Boolean = true,
    val allowDownloads: Boolean = true,
    val qualityOptions: List<FrikiMusicQualityOption> = emptyList(),
    val selectedQuality: String? = null,
    val settingDefaults: Map<String, String> = emptyMap(),
)

data class AddonOperationResult(val success: Boolean, val message: String)

data class FrikiMusicCatalogAddon(
    val id: String,
    val name: String,
    val version: String,
    val category: String,
    val description: String,
    val baseUrl: String,
    val publisher: String,
    val verified: Boolean,
    val tags: List<String> = emptyList(),
) {
    val installable: Boolean
        get() = category.isBlank() || category.equals(ADDON_CATEGORY_MUSIC_SOURCE, ignoreCase = true)
}

@Singleton
class FrikiMusicAddonRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("frikimusic_addons", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val _addons = MutableStateFlow(loadAddons())
    val addons: StateFlow<List<FrikiMusicAddon>> = _addons.asStateFlow()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    private val playbackHttp = http.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    private data class CachedUrl(val url: String, val createdAt: Long, val stream: ResolvedStream? = null)
    private data class AddonFailure(val count: Int, val retryAt: Long)
    private val resolvedUrls = LinkedHashMap<String, CachedUrl>(64, 0.75f, true)
    private val mimeTypesByUrl = LinkedHashMap<String, String>(64, 0.75f, true)
    private val knownMisses = LinkedHashMap<String, Long>(64, 0.75f, true)
    private val addonFailures = HashMap<String, AddonFailure>()

    suspend fun cachedCatalog(): List<FrikiMusicCatalogAddon> = withContext(Dispatchers.IO) {
        preferences.getString(PREF_CATALOG, null)
            ?.let { cached -> runCatching { parseCatalog(cached) }.getOrNull() }
            .orEmpty()
    }

    suspend fun fetchCatalog(): Result<List<FrikiMusicCatalogAddon>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = REGISTRY_URL.toHttpUrlOrNull()
                ?: throw IllegalStateException("La URL del catálogo no es válida.")
            val cached = preferences.getString(PREF_CATALOG, null)
            val etag = preferences.getString(PREF_CATALOG_ETAG, null)
            val builder = Request.Builder().url(url).header("Accept", "application/json").get()
            if (cached != null && etag != null) builder.header("If-None-Match", etag)
            http.newCall(builder.build()).execute().use { response ->
                if (response.code == 304 && cached != null) return@use parseCatalog(cached)
                if (!response.isSuccessful) throw IllegalStateException("El catálogo respondió HTTP ${response.code}.")
                if (response.request.url.scheme != "https") throw IllegalStateException("El catálogo debe usar HTTPS.")
                val body = readBoundedBody(response)
                    ?: throw IllegalStateException("El catálogo está vacío o supera el tamaño permitido.")
                val parsed = parseCatalog(body)
                preferences.edit()
                    .putString(PREF_CATALOG, body)
                    .putString(PREF_CATALOG_ETAG, response.header("ETag"))
                    .apply()
                parsed
            }
        }
    }

    private fun parseCatalog(body: String): List<FrikiMusicCatalogAddon> {
        val root = JsonParser.parseString(body).asJsonObject
        val schemaVersion = root.get("schemaVersion")?.let { runCatching { it.asInt }.getOrNull() } ?: 1
        if (schemaVersion < 1) throw IllegalStateException("Versión de catálogo no válida: $schemaVersion.")
        val entries = root.getAsJsonArray("addons")
            ?: throw IllegalStateException("El catálogo no contiene la lista de addons.")
        return entries.mapNotNull { element ->
            val item = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = item.stringValue("id")?.trim().orEmpty()
            val name = item.stringValue("name")?.trim().orEmpty()
            val baseUrl = item.stringValue("baseUrl")?.trim().orEmpty()
            val safeUrl = normalizeBaseUrl(baseUrl)?.toString() ?: return@mapNotNull null
            if (!id.matches(ID_REGEX) || name.isBlank()) return@mapNotNull null
            FrikiMusicCatalogAddon(
                id = id,
                name = name,
                version = item.stringValue("version").orEmpty(),
                category = item.stringValue("category").orEmpty(),
                description = item.stringValue("description").orEmpty(),
                baseUrl = safeUrl,
                publisher = item.stringValue("publisher").orEmpty(),
                verified = item.booleanValue("verified"),
                tags = item.getAsJsonArray("tags")?.mapNotNull { it.asStringOrNull() }.orEmpty(),
            )
        }
    }

    private fun readBoundedBody(response: Response): String? {
        val body = response.body ?: return null
        if (body.contentLength() > MAX_JSON_BYTES) return null
        val source = body.source()
        source.request(MAX_JSON_BYTES + 1)
        if (source.buffer.size > MAX_JSON_BYTES) return null
        return source.buffer.readUtf8().takeIf { it.isNotEmpty() }
    }

    suspend fun addAddon(input: String, expectedId: String? = null): AddonOperationResult = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(input)
            ?: return@withContext AddonOperationResult(false, "Introduce una URL HTTPS válida del addon.")
        try {
            val manifestUrl = appendPath(base, "manifest.json")
            val manifest = getJson(http, manifestUrl)
            val manifestId = manifest.stringValue("id").orEmpty().trim()
            val name = manifest.stringValue("name")?.trim().orEmpty()
            if (manifestId.isBlank() || name.isBlank()) {
                return@withContext AddonOperationResult(false, "El manifest no incluye un id y nombre válidos.")
            }
            if (expectedId != null && manifestId != expectedId) {
                return@withContext AddonOperationResult(
                    false,
                    "El manifest del addon no coincide con la entrada del catálogo. Instalación cancelada.",
                )
            }
            val manifestCategory = manifest.stringValue("category")?.trim().orEmpty()
            if (manifestCategory.isNotEmpty() && !manifestCategory.equals(ADDON_CATEGORY_MUSIC_SOURCE, ignoreCase = true)) {
                return@withContext AddonOperationResult(
                    false,
                    "Este addon es de tipo «$manifestCategory» y todavía no se puede usar en FrikiMusic. Solo se admiten fuentes de música.",
                )
            }
            if (manifest.booleanValue("frikimusicAuth")) {
                return@withContext AddonOperationResult(
                    false,
                    "Este addon exige autenticación exclusiva de otra app y no se puede usar aquí.",
                )
            }
            val resources = manifest.getAsJsonArray("resources")
                ?.mapNotNull { it.asStringOrNull() }
                .orEmpty()
            if (resources.isNotEmpty() && "search" !in resources) {
                return@withContext AddonOperationResult(false, "El addon debe ofrecer el recurso search.")
            }

            val settings = manifest.getAsJsonArray("settings") ?: JsonArray()
            val qualityOptions = mutableListOf<FrikiMusicQualityOption>()
            val settingDefaults = linkedMapOf<String, String>()
            settings.forEach { item ->
                val setting = item.asJsonObjectOrNull() ?: return@forEach
                val key = setting.stringValue("key")?.trim().orEmpty()
                if (key.isBlank()) return@forEach
                val options = setting.getAsJsonArray("options")
                    ?.mapNotNull { optionElement ->
                        val option = optionElement.asJsonObjectOrNull() ?: return@mapNotNull null
                        val value = option.stringValue("value") ?: return@mapNotNull null
                        FrikiMusicQualityOption(option.stringValue("label") ?: value, value)
                    }
                    .orEmpty()
                if (key.equals("quality", ignoreCase = true)) {
                    qualityOptions += options
                } else {
                    setting.stringValue("default")?.let { settingDefaults[key] = it }
                }
            }
            val addon = FrikiMusicAddon(
                id = manifestId,
                name = name,
                version = manifest.stringValue("version").orEmpty(),
                baseUrl = base.toString(),
                allowDownloads = manifest.allowDownloads(),
                qualityOptions = qualityOptions,
                selectedQuality = qualityOptions.firstOrNull()?.value,
                settingDefaults = settingDefaults,
            )
            var updated = false
            synchronized(this@FrikiMusicAddonRepository) {
                val previous = _addons.value.firstOrNull { it.id == addon.id }
                val merged = if (previous == null) addon else addon.copy(
                    enabled = previous.enabled,
                    selectedQuality = previous.selectedQuality
                        ?.takeIf { quality -> addon.qualityOptions.any { it.value == quality } }
                        ?: addon.selectedQuality,
                )
                _addons.value = if (previous == null) {
                    listOf(merged) + _addons.value
                } else {
                    _addons.value.map { if (it.id == merged.id) merged else it }
                }
                updated = previous != null
                persist()
            }
            if (updated) dropAddonState(addon.id)
            AddonOperationResult(true, if (updated) "Addon «${addon.name}» actualizado." else "Addon «${addon.name}» agregado.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AddonOperationResult(false, error.message ?: "No se pudo leer el manifest del addon.")
        }
    }

    fun setEnabled(id: String, enabled: Boolean) = update(id) { it.copy(enabled = enabled) }

    fun setQuality(id: String, quality: String) = update(id) { addon ->
        if (addon.qualityOptions.any { it.value == quality }) addon.copy(selectedQuality = quality) else addon
    }

    fun remove(id: String) {
        synchronized(this) {
            _addons.value = _addons.value.filterNot { it.id == id }
            persist()
            dropAddonState(id)
        }
    }

    private fun dropAddonState(id: String) {
        synchronized(resolvedUrls) {
            val removedKeys = resolvedUrls.keys.filter { it.startsWith("$id:") }
            removedKeys.forEach { key -> resolvedUrls.remove(key)?.url?.let(mimeTypesByUrl::remove) }
            knownMisses.keys.removeAll { it.startsWith("$id:") }
            addonFailures.remove(id)
        }
    }

    fun invalidate(videoId: String) {
        synchronized(resolvedUrls) {
            val removedKeys = resolvedUrls.keys.filter { it.endsWith(":$videoId") }
            removedKeys.forEach { key -> resolvedUrls.remove(key)?.url?.let(mimeTypesByUrl::remove) }
            knownMisses.keys.removeAll { it.endsWith(":$videoId") }
        }
    }

    fun mimeTypeForStream(url: String): String? = synchronized(resolvedUrls) { mimeTypesByUrl[url] }

    suspend fun resolveForSong(song: Song, qualityTier: String, forDownload: Boolean = false): String? =
        resolveFirst(song, qualityTier, forDownload)?.url

    fun lookupCandidate(song: Song, qualityTier: String): Deferred<UpgradeCandidate?>? {
        if (song.isLive) return null
        val now = System.currentTimeMillis()
        if (_addons.value.none { it.enabled && !isCoolingDown(it.id, now) }) return null
        return QualityUpgrade.scope.async {
            try {
                resolveFirst(song, qualityTier, false)?.let {
                    UpgradeCandidate(it.url, it.mimeType, it.durationSec, it.kbps, it.lossless)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun probeStream(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).header("Range", "bytes=0-1023").get().build()
            playbackHttp.newCall(request).await().use { response ->
                val type = response.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                (response.code == 200 || response.code == 206) && !type.startsWith("text/") && !type.contains("json")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun resolveFirst(song: Song, qualityTier: String, forDownload: Boolean): ResolvedStream? {
        if (song.isLive) return null
        val now = System.currentTimeMillis()
        val candidates = _addons.value.filter {
            it.enabled && (!forDownload || it.allowDownloads) && !isCoolingDown(it.id, now)
        }
        if (candidates.isEmpty()) return null
        return coroutineScope {
            val results = Channel<ResolvedStream?>(candidates.size)
            val jobs = candidates.map { addon ->
                launch { results.send(resolveWithAddon(addon, song, qualityTier, forDownload)) }
            }
            var found: ResolvedStream? = null
            repeat(candidates.size) {
                if (found == null) found = results.receive()
            }
            jobs.forEach { it.cancel() }
            found
        }
    }

    private suspend fun resolveWithAddon(
        addon: FrikiMusicAddon,
        song: Song,
        qualityTier: String,
        forDownload: Boolean,
    ): ResolvedStream? {
        val requestedQuality = addon.selectedQuality ?: qualityTier
        val cacheKey = "${addon.id}:$requestedQuality:${song.videoId}"
        val now = System.currentTimeMillis()
        synchronized(resolvedUrls) {
            val missAt = knownMisses[cacheKey]
            if (missAt != null) {
                if (now - missAt < NEGATIVE_TTL_MS) return null
                knownMisses.remove(cacheKey)
            }
            val cached = resolvedUrls[cacheKey]?.takeIf { now - it.createdAt < CACHE_TTL_MS }
            if (cached != null) {
                val isManifestStream = mimeTypesByUrl[cached.url]?.startsWith("application/") == true
                return if (forDownload && isManifestStream) null else (cached.stream ?: ResolvedStream(cached.url, mimeTypesByUrl[cached.url]))
            }
        }
        return try {
            val stream = withContext(Dispatchers.IO) { resolveFromAddon(addon, song, qualityTier) }
            clearFailures(addon.id)
            if (stream == null) {
                rememberMiss(cacheKey)
                null
            } else {
                rememberStream(cacheKey, stream)
                if (forDownload && stream.mimeType?.startsWith("application/") == true) null else stream
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            registerFailure(addon.id)
            null
        }
    }

    private fun rememberStream(cacheKey: String, stream: ResolvedStream) {
        synchronized(resolvedUrls) {
            knownMisses.remove(cacheKey)
            resolvedUrls[cacheKey] = CachedUrl(stream.url, System.currentTimeMillis(), stream)
            stream.mimeType?.let { mimeTypesByUrl[stream.url] = it }
            while (resolvedUrls.size > MAX_CACHE_ENTRIES) {
                val evicted = resolvedUrls.remove(resolvedUrls.keys.first())
                evicted?.url?.let(mimeTypesByUrl::remove)
            }
        }
    }

    private fun rememberMiss(cacheKey: String) {
        synchronized(resolvedUrls) {
            knownMisses[cacheKey] = System.currentTimeMillis()
            while (knownMisses.size > MAX_MISS_ENTRIES) {
                knownMisses.remove(knownMisses.keys.first())
            }
        }
    }

    private fun isCoolingDown(id: String, now: Long): Boolean =
        synchronized(resolvedUrls) { addonFailures[id]?.let { now < it.retryAt } == true }

    private fun registerFailure(id: String) {
        synchronized(resolvedUrls) {
            val count = (addonFailures[id]?.count ?: 0) + 1
            val backoff = (BASE_COOLDOWN_MS shl (count - 1).coerceAtMost(5)).coerceAtMost(MAX_COOLDOWN_MS)
            addonFailures[id] = AddonFailure(count, System.currentTimeMillis() + backoff)
        }
    }

    private fun clearFailures(id: String) {
        synchronized(resolvedUrls) { addonFailures.remove(id) }
    }

    private data class ResolvedStream(
        val url: String,
        val mimeType: String?,
        val durationSec: Int? = null,
        val kbps: Int? = null,
        val lossless: Boolean = false,
    )

    private suspend fun resolveFromAddon(addon: FrikiMusicAddon, song: Song, qualityTier: String): ResolvedStream? {
        val base = normalizeBaseUrl(addon.baseUrl) ?: return null
        val searchUrl = base.newBuilder()
            .encodedPath("${base.encodedPath.trimEnd('/')}/search")
            .addQueryParameter("q", "${song.title} ${song.artist}".trim())
            .apply { querySettings(addon, qualityTier).forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
        val search = getJson(playbackHttp, searchUrl)
        val tracks = search.getAsJsonArray("tracks") ?: search.getAsJsonArray("results") ?: JsonArray()
        val match = tracks.mapNotNull { it.asJsonObjectOrNull() }
            .mapNotNull { track -> scoreTrack(track, song)?.let { score -> track to score } }
            .maxByOrNull { it.second }
            ?.first ?: return null

        if (match.booleanValue("encrypted")) return null
        val directUrl = match.stringValue("streamURL")
            ?: match.stringValue("streamUrl")
            ?: match.stringValue("url")
        if (!directUrl.isNullOrBlank()) {
            return secureAudioUrl(directUrl)?.let {
                ResolvedStream(it, mimeTypeForTrack(match), trackDurationSec(match), trackKbps(match), trackLossless(match))
            }
        }

        val trackId = match.stringValue("id") ?: return null
        val streamUrl = base.newBuilder()
            .encodedPath("${base.encodedPath.trimEnd('/')}/stream")
            .addPathSegment(trackId)
            .apply { querySettings(addon, qualityTier).forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
        val stream = getJson(playbackHttp, streamUrl)
        if (stream.booleanValue("encrypted")) return null
        val url = stream.stringValue("url") ?: stream.stringValue("streamURL") ?: stream.stringValue("streamUrl")
        return url?.let(::secureAudioUrl)?.let {
            ResolvedStream(
                it,
                mimeTypeForTrack(stream),
                trackDurationSec(match) ?: trackDurationSec(stream),
                trackKbps(stream) ?: trackKbps(match),
                trackLossless(stream) || trackLossless(match),
            )
        }
    }

    private fun trackDurationSec(track: JsonObject): Int? {
        val raw = track.doubleValue("duration") ?: track.doubleValue("durationSeconds") ?: return null
        val seconds = if (raw > 10_000) raw / 1000.0 else raw
        return seconds.toInt().takeIf { it > 0 }
    }

    private fun trackKbps(track: JsonObject): Int? {
        val raw = listOf("bitrate", "bitrateKbps", "bitRate", "kbps").firstNotNullOfOrNull { key -> track.doubleValue(key) }
        if (raw != null && raw > 0) {
            val kbps = if (raw > 10_000) raw / 1000.0 else raw
            return kbps.toInt().takeIf { it in 16..1500 }
        }
        val text = listOf("audioQuality", "quality", "format").mapNotNull { key -> track.stringValue(key) }.joinToString(" ")
        val match = KBPS_REGEX.find(text) ?: return null
        return (match.groups[1] ?: match.groups[2])?.value?.toIntOrNull()?.takeIf { it in 16..1500 }
    }

    private fun trackLossless(track: JsonObject): Boolean {
        val text = listOf("codec", "container", "format", "audioQuality", "quality")
            .mapNotNull { key -> track.stringValue(key) }
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        return LOSSLESS_MARKERS.any { it in text }
    }

    private fun mimeTypeForTrack(track: JsonObject): String? {
        when (track.stringValue("manifest")?.lowercase(Locale.ROOT)) {
            "hls" -> return "application/x-mpegURL"
            "dash" -> return "application/dash+xml"
        }
        val format = listOf("codec", "container", "format", "audioQuality")
            .mapNotNull { key -> track.stringValue(key) }
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        return when {
            "flac" in format -> "audio/flac"
            "alac" in format || "m4a" in format || "mp4" in format || "aac" in format -> "audio/mp4"
            "wav" in format -> "audio/wav"
            "aiff" in format || "aif" in format -> "audio/aiff"
            "opus" in format && "webm" in format -> "audio/webm"
            "opus" in format || "ogg" in format -> "audio/ogg"
            "mp3" in format -> "audio/mpeg"
            else -> null
        }
    }

    private fun querySettings(addon: FrikiMusicAddon, qualityTier: String): Map<String, String> = buildMap {
        put("quality", addon.selectedQuality ?: qualityTier)
        addon.settingDefaults.forEach { (key, value) -> put(key, value) }
    }

    private fun scoreTrack(track: JsonObject, song: Song): Int? {
        val title = track.stringValue("title") ?: return null
        if (versionMarkers(title) != versionMarkers(song.title)) return null
        val candidateTitle = normalizeText(title)
        val wantedTitle = normalizeText(song.title)
        if (candidateTitle.isBlank() || wantedTitle.isBlank()) return null
        val titleSimilarity = similarity(candidateTitle, wantedTitle)
        val titleContains = candidateTitle.contains(wantedTitle) || wantedTitle.contains(candidateTitle)
        if (titleSimilarity < 0.72 && !titleContains) return null

        val artist = normalizeText(track.stringValue("artist").orEmpty())
        val wantedArtist = normalizeText(song.artist)
        val artistMatches = artist.isBlank() || artist.contains(wantedArtist) || wantedArtist.contains(artist) ||
            containmentSimilarity(artist, wantedArtist) >= 0.6
        if (!artistMatches) return null

        val candidateDuration = track.doubleValue("duration") ?: track.doubleValue("durationSeconds")
        if (candidateDuration != null && song.durationSeconds > 0) {
            val seconds = if (candidateDuration > 10_000) candidateDuration / 1000.0 else candidateDuration
            val tolerance = (song.durationSeconds * 0.08).toInt().coerceIn(5, 12)
            if (kotlin.math.abs(seconds - song.durationSeconds) > tolerance) return null
        }
        return (titleSimilarity * 100).toInt() + if (artistMatches && artist.isNotBlank()) 20 else 0
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) continuation.resume(response) else response.close()
            }
        })
    }

    private suspend fun getJson(client: OkHttpClient, url: HttpUrl): JsonObject {
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        val response = client.newCall(request).await()
        return withContext(Dispatchers.IO) { readJson(response) }
    }

    private fun readJson(response: Response): JsonObject {
        response.use {
            if (response.header("WWW-Authenticate")?.contains("FrikiMusic", ignoreCase = true) == true) {
                throw IllegalStateException("Este addon exige autenticación exclusiva de otra app y no se puede usar aquí.")
            }
            if (!response.isSuccessful) throw IllegalStateException("El addon respondió HTTP ${response.code}.")
            if (response.request.url.scheme != "https") throw IllegalStateException("El addon redirigió a una conexión no segura.")
            val payload = readBoundedBody(response)
                ?: throw IllegalStateException("El addon devolvió una respuesta vacía o demasiado grande.")
            val parsed = try {
                JsonParser.parseString(payload)
            } catch (_: Exception) {
                throw IllegalStateException("La URL no devolvió JSON válido. Usa la URL del addon, no la página del catálogo.")
            }
            if (!parsed.isJsonObject) throw IllegalStateException("La respuesta del addon debe ser un objeto JSON.")
            return parsed.asJsonObject
        }
    }

    private fun normalizeBaseUrl(input: String): HttpUrl? {
        val parsed = input.trim().toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https" || parsed.fragment != null || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        val builder = parsed.newBuilder()
        if (parsed.pathSegments.lastOrNull().equals("manifest.json", ignoreCase = true)) {
            val parentPath = parsed.encodedPath.substringBeforeLast('/').ifBlank { "/" }
            builder.encodedPath(parentPath)
        }
        return builder.build()
    }

    private fun appendPath(base: HttpUrl, segment: String): HttpUrl = base.newBuilder()
        .encodedPath("${base.encodedPath.trimEnd('/')}/$segment")
        .build()

    private fun secureAudioUrl(raw: String): String? = raw.toHttpUrlOrNull()
        ?.takeIf { it.scheme == "https" }
        ?.toString()

    private fun similarity(left: String, right: String): Double {
        if (left == right) return 1.0
        val distance = levenshtein(left, right)
        return 1.0 - distance.toDouble() / maxOf(left.length, right.length, 1)
    }

    private fun containmentSimilarity(left: String, right: String): Double {
        val a = left.split(' ').filter(String::isNotBlank).toSet()
        val b = right.split(' ').filter(String::isNotBlank).toSet()
        if (a.isEmpty() || b.isEmpty()) return 0.0
        return a.intersect(b).size.toDouble() / minOf(a.size, b.size)
    }

    private fun versionMarkers(raw: String): Set<String> {
        val lowered = raw.lowercase(Locale.ROOT)
        val segments = mutableListOf<String>()
        BRACKET_CONTENT_REGEX.findAll(lowered).forEach { segments += it.groupValues[1] }
        val dash = lowered.indexOf(" - ")
        if (dash >= 0) segments += lowered.substring(dash + 3)
        if (segments.isEmpty()) return emptySet()
        val text = segments.joinToString(" ")
        return VERSION_MARKERS.filter { (_, regex) -> regex.containsMatchIn(text) }.map { it.first }.toSet()
    }

    private fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                current[j + 1] = minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + if (a[i] == b[j]) 0 else 1,
                )
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun normalizeText(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(DIACRITICS_REGEX, "")
        .replace(BRACKETED_REGEX, " ")
        .replace(NON_ALNUM_REGEX, " ")
        .trim()
        .replace(WHITESPACE_REGEX, " ")

    private fun JsonObject.stringValue(key: String): String? = get(key)?.takeIf { !it.isJsonNull }
        ?.let { runCatching { it.asString }.getOrNull() }

    private fun JsonObject.booleanValue(key: String): Boolean {
        val value = get(key)?.takeIf { !it.isJsonNull } ?: return false
        return runCatching {
            when {
                value.isJsonPrimitive && value.asJsonPrimitive.isBoolean -> value.asBoolean
                value.isJsonPrimitive && value.asJsonPrimitive.isNumber -> value.asInt != 0
                else -> value.asString.equals("true", ignoreCase = true) || value.asString == "1"
            }
        }.getOrDefault(false)
    }

    private fun JsonObject.allowDownloads(): Boolean {
        val value = get("allowDownloads")?.takeIf { !it.isJsonNull } ?: return true
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean else value.asInt != 0
        }.getOrDefault(true)
    }

    private fun JsonObject.intValue(key: String): Int? = get(key)?.let { runCatching { it.asInt }.getOrNull() }

    private fun JsonObject.doubleValue(key: String): Double? = get(key)?.let { runCatching { it.asDouble }.getOrNull() }

    private fun com.google.gson.JsonElement.asStringOrNull(): String? =
        if (isJsonPrimitive) runCatching { asString }.getOrNull() else null

    private fun com.google.gson.JsonElement.asJsonObjectOrNull(): JsonObject? =
        if (isJsonObject) asJsonObject else null

    private fun update(id: String, transform: (FrikiMusicAddon) -> FrikiMusicAddon) {
        synchronized(this) {
            _addons.value = _addons.value.map { if (it.id == id) transform(it) else it }
            persist()
        }
    }

    /**
     * Se guarda con claves JSON fijas a mano. Antes se usaba Gson por reflexión y, en la versión
     * release, R8 renombra los campos de [FrikiMusicAddon]: lo guardado no se podía leer al
     * reabrir la app y el addon desaparecía.
     */
    private fun persist() {
<<<<<<< HEAD
        // Claves escritas a mano: con gson.toJson(data class) el APK release (R8) guarda los campos con
        // nombres ofuscados y al reabrir la app parseStoredAddon no los reconoce y el addon "desaparece".
        val array = JsonArray()
        _addons.value.forEach { addon ->
            val item = JsonObject()
            item.addProperty("id", addon.id)
            item.addProperty("name", addon.name)
            item.addProperty("version", addon.version)
            item.addProperty("baseUrl", addon.baseUrl)
            item.addProperty("enabled", addon.enabled)
            item.addProperty("allowDownloads", addon.allowDownloads)
            val options = JsonArray()
            addon.qualityOptions.forEach { option ->
                val o = JsonObject()
                o.addProperty("label", option.label)
                o.addProperty("value", option.value)
                options.add(o)
            }
            item.add("qualityOptions", options)
            addon.selectedQuality?.let { item.addProperty("selectedQuality", it) }
            val defaults = JsonObject()
            addon.settingDefaults.forEach { (key, value) -> defaults.addProperty(key, value) }
            item.add("settingDefaults", defaults)
            array.add(item)
        }
        // commit() y no apply(): si el sistema mata el proceso justo después de agregar, no se pierde.
=======
        val array = JsonArray()
        _addons.value.forEach { addon ->
            array.add(JsonObject().apply {
                addProperty("id", addon.id)
                addProperty("name", addon.name)
                addProperty("version", addon.version)
                addProperty("baseUrl", addon.baseUrl)
                addProperty("enabled", addon.enabled)
                addProperty("allowDownloads", addon.allowDownloads)
                addon.selectedQuality?.let { addProperty("selectedQuality", it) }
                add("qualityOptions", JsonArray().also { options ->
                    addon.qualityOptions.forEach { option ->
                        options.add(JsonObject().apply {
                            addProperty("label", option.label)
                            addProperty("value", option.value)
                        })
                    }
                })
                add("settingDefaults", JsonObject().also { defaults ->
                    addon.settingDefaults.forEach { (key, value) -> defaults.addProperty(key, value) }
                })
            })
        }
        // commit(): el addon debe quedar en disco aunque el sistema cierre la app justo después.
>>>>>>> 166ffdc (.)
        preferences.edit().putString(PREF_ADDONS, array.toString()).commit()
    }

    private fun loadAddons(): List<FrikiMusicAddon> = runCatching {
        val raw = preferences.getString(PREF_ADDONS, null) ?: return@runCatching emptyList()
        JsonParser.parseString(raw).asJsonArray.mapNotNull { parseStoredAddon(it) }
    }.getOrDefault(emptyList())

    private fun parseStoredAddon(element: JsonElement): FrikiMusicAddon? {
        val item = element.asJsonObjectOrNull() ?: return null
        val id = item.stringValue("id")?.takeIf(String::isNotBlank) ?: return null
        val name = item.stringValue("name")?.takeIf(String::isNotBlank) ?: return null
        val baseUrl = item.stringValue("baseUrl")?.let { normalizeBaseUrl(it) }?.toString() ?: return null
        val options = item.getAsJsonArray("qualityOptions")?.mapNotNull { optionElement ->
            val option = optionElement.asJsonObjectOrNull() ?: return@mapNotNull null
            val value = option.stringValue("value") ?: return@mapNotNull null
            FrikiMusicQualityOption(option.stringValue("label") ?: value, value)
        }.orEmpty()
        val selected = item.stringValue("selectedQuality")
            ?.takeIf { quality -> options.any { it.value == quality } }
            ?: options.firstOrNull()?.value
        val defaults = linkedMapOf<String, String>()
        item.get("settingDefaults")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (key, value) ->
            value.asStringOrNull()?.let { defaults[key] = it }
        }
        return FrikiMusicAddon(
            id = id,
            name = name,
            version = item.stringValue("version").orEmpty(),
            baseUrl = baseUrl,
            enabled = item.booleanOr("enabled", true),
            allowDownloads = item.allowDownloads(),
            qualityOptions = options,
            selectedQuality = selected,
            settingDefaults = defaults,
        )
    }

    private fun JsonObject.booleanOr(key: String, default: Boolean): Boolean {
        val value = get(key)?.takeIf { !it.isJsonNull } ?: return default
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean else value.asInt != 0
        }.getOrDefault(default)
    }

    private companion object {
        const val PREF_ADDONS = "addons_json"
        const val REGISTRY_URL = "https://raw.githubusercontent.com/FrikiMusic/FrikiMusic-Addons/main/registry/index.json"
        const val CACHE_TTL_MS = 3 * 60 * 1000L
        const val MAX_CACHE_ENTRIES = 64
        const val MAX_MISS_ENTRIES = 256
        const val NEGATIVE_TTL_MS = 10 * 60 * 1000L
        const val BASE_COOLDOWN_MS = 30_000L
        const val MAX_COOLDOWN_MS = 10 * 60 * 1000L
        const val MAX_JSON_BYTES = 1_000_000L
        const val PREF_CATALOG = "catalog_json"
        const val PREF_CATALOG_ETAG = "catalog_etag"
        val KBPS_REGEX = Regex("(?:(\\d{2,4})\\s*k(?:bps)?\\b)|(?:[_-](\\d{3,4})\\b)", RegexOption.IGNORE_CASE)
        val LOSSLESS_MARKERS = listOf("flac", "alac", "wav", "aiff", "lossless", "hi-res", "hires", "hi_res")
        val ID_REGEX = Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{2,127}")
        val DIACRITICS_REGEX = Regex("\\p{Mn}+")
        val BRACKETED_REGEX = Regex("\\([^)]*\\)|\\[[^]]*]")
        val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")
        val WHITESPACE_REGEX = Regex("\\s+")
        val BRACKET_CONTENT_REGEX = Regex("[(\\[]([^)\\]]*)[)\\]]")
        val VERSION_MARKERS = listOf(
            "live" to Regex("\\blive\\b"),
            "remix" to Regex("\\bremix(ed)?\\b"),
            "acoustic" to Regex("\\bacoustic\\b"),
            "instrumental" to Regex("\\binstrumental\\b"),
            "karaoke" to Regex("\\bkaraoke\\b"),
            "cover" to Regex("\\bcover\\b"),
            "sped" to Regex("\\bsped\\s*up\\b"),
            "slowed" to Regex("\\bslowed\\b"),
            "reverb" to Regex("\\breverb\\b"),
            "nightcore" to Regex("\\bnightcore\\b"),
            "demo" to Regex("\\bdemo\\b"),
            "8d" to Regex("\\b8d\\b"),
        )
    }
}
