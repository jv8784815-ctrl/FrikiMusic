package com.frikimusic.data.remote

import android.util.Log
import com.frikimusic.data.model.*
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val InnerTubeDiacriticsRegex = Regex("\\p{M}+")
// Filtro "En directo" de la búsqueda de YouTube.
private const val LIVE_FILTER_PARAMS = "EgJAAQ=="

private val ChannelNoiseWords = listOf(
    "official", "oficial", "vevo", "music", "musica", "topic", "tv", "channel", "canal", "records", "live", "vivo",
)

// Marcas que indican una transmisión en directo en los resultados de YouTube.
private val LiveMarkers = listOf(
    "BADGE_STYLE_TYPE_LIVE_NOW",
    "THUMBNAIL_OVERLAY_BADGE_STYLE_LIVE",
    "\"style\":\"LIVE\"",
    "\"iconType\":\"LIVE\"",
    "LIVE_NOW",
    "EN DIRECTO",
    "lo están viendo",
    "están viendo",
    "watching",
)

// Marcas de verificado / artista oficial en la cabecera de un canal de YouTube.
private val VerifiedBadgeTokens = listOf(
    "BADGE_STYLE_TYPE_VERIFIED",
    "OFFICIAL_ARTIST_BADGE",
    "CHECK_CIRCLE_FILLED",
    "CHECK_CIRCLE_THICK",
    "AUDIO_BADGE",
)
private val CompactCountRegex = Regex(
    "\\d[\\d.,]*(?:\\s?(?:mil millones|millones|mil|[KMB])(?![a-zA-ZáéíóúÁÉÍÓÚ]))?",
    RegexOption.IGNORE_CASE,
)

@Singleton
class InnerTubeService @Inject constructor(
    private val api: InnerTubeApi
) {
    companion object {
        const val TAG = "Frikimusic"

        const val API_KEY = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"

        const val CLIENT_VERSION = "1.20260818.08.00"
    }

    @Volatile
    private var visitorData: String = ""
    private val visitorDataMutex = Mutex()
    private val visitorDataClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    // Si la obtención de visitorData falla, no se reintenta en cada petición (cada intento
    // podía bloquear búsquedas y perfiles hasta 10 s). Se vuelve a intentar tras un enfriamiento.
    @Volatile
    private var visitorDataFailedAtMs = 0L
    private val visitorDataRetryCooldownMs = 30_000L

     
     
     
    private suspend fun ensureVisitorData() {
        if (visitorData.isNotBlank()) return
        val failedAt = visitorDataFailedAtMs
        if (failedAt != 0L && System.currentTimeMillis() - failedAt < visitorDataRetryCooldownMs) return
        visitorDataMutex.withLock {
            if (visitorData.isNotBlank()) return
            val lastFail = visitorDataFailedAtMs
            if (lastFail != 0L && System.currentTimeMillis() - lastFail < visitorDataRetryCooldownMs) return
            try {
                withContext(Dispatchers.IO) { fetchVisitorData() }
                if (visitorData.isBlank()) visitorDataFailedAtMs = System.currentTimeMillis()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                visitorDataFailedAtMs = System.currentTimeMillis()
                Log.w(TAG, "No se pudo obtener visitorData", error)
            }
        }
    }

    private fun fetchVisitorData() {
        val request = Request.Builder()
            .url("https://music.youtube.com")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            .build()
        visitorDataClient.newCall(request).execute().use { response ->
            val regex = Regex("\"visitorData\":\"([^\"]+)\"")
            // visitorData va en el encabezado de la página: basta con leer el inicio (≈400 KB)
            // en vez de descargar y procesar el HTML completo.
            val head = response.peekBody(400_000L).string()
            val match = regex.find(head) ?: regex.find(response.body?.string().orEmpty())
            if (match != null) {
                visitorData = match.groupValues[1]
                Log.d(TAG, "VisitorData obtenido: ${visitorData.take(20)}...")
            }
        }
    }

    suspend fun prepareForSearch() = withContext(Dispatchers.IO) {
        ensureVisitorData()
    }

    suspend fun searchMusic(query: String): SearchResult = withContext(Dispatchers.IO) {
        try {
            ensureVisitorData()
            val request = SearchRequest(
                context = ClientContext(
                    client = ClientContext.Client(
                        clientName = "WEB_REMIX",
                        clientVersion = CLIENT_VERSION,
                        hl = "es",
                        gl = "US",
                        visitorData = visitorData,
                        musicAppInfo = ClientContext.Client.MusicAppInfo()
                    )
                ),
                query = query,
                params = "Eg-KAQwIARAAGAAgACgAMABqChAEEAMQCRAFEAo%3D"
            )

            Log.d(TAG, "=== BÚSQUEDA ===")
            Log.d(TAG, "Query: $query")
            Log.d(TAG, "API Key: ${API_KEY.take(10)}...")
            Log.d(TAG, "VisitorData: ${visitorData.take(20)}...")

            val response = api.search(key = API_KEY, request = request)
            Log.d(TAG, "Respuesta recibida. Contents es null? ${response.contents == null}")

            val songs = parseSearchResponse(response)
            Log.d(TAG, "Canciones parseadas: ${songs.size}")
            songs.forEachIndexed { i, song ->
                Log.d(TAG, "  [$i] ${song.title} - ${song.artist} (id: ${song.videoId})")
            }

            SearchResult(songs = songs)
        } catch (error: CancellationException) {
            throw error
        } catch (e: Exception) {
            Log.e(TAG, "Error en búsqueda", e)
            SearchResult(songs = emptyList())
        }
    }

    suspend fun searchArtistAlbums(artist: String): List<Album> = withContext(Dispatchers.IO) {
        try {
            ensureVisitorData()
            val response = api.search(
                key = API_KEY,
                request = SearchRequest(
                    context = musicContext(),
                    query = artist,
                    params = "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D",
                ),
            )
            response.contents?.findNamedObjects("musicResponsiveListItemRenderer").orEmpty()
                .mapNotNull(::parseAlbum)

                .filter { album -> album.artist.hasArtistCredit(artist) }
                .distinctBy { it.id }
                .sortedWith(compareByDescending<Album> { it.year ?: Int.MIN_VALUE }.thenBy { it.title.lowercase() })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Error cargando álbumes de $artist", error)
            emptyList()
        }
    }

    suspend fun searchArtistProfileImage(artist: String): String? = withContext(Dispatchers.IO) {
        try {
            val artistCard = findArtistCardRenderer(artist) ?: return@withContext null
            val cardThumbnail = artistCard.extractNestedThumbnail().takeIf(String::isNotBlank)
            val browseId = artistCard.extractBrowseId()
                ?: return@withContext cardThumbnail
            val artistPage = try {
                browseArtistPage(browseId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo abrir la página de $artist para su foto", error)
                null
            }
            val pageThumbnail = artistPage?.let { page ->
                listOf(
                    "musicImmersiveHeaderRenderer",
                    "musicResponsiveHeaderRenderer",
                    "musicVisualHeaderRenderer",
                ).firstNotNullOfOrNull { rendererName ->
                    page.findNamedObjects(rendererName)
                        .firstOrNull()
                        ?.extractNestedThumbnail()
                        ?.takeIf(String::isNotBlank)
                }
            }
            pageThumbnail ?: cardThumbnail
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudo obtener la foto de la página de $artist", error)
            null
        }
    }

     
    suspend fun searchArtists(query: String): List<RelatedArtist> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        ensureVisitorData()

        try {
            val response = api.search(
                key = API_KEY,
                request = SearchRequest(context = musicContext(), query = query, params = "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"),
            )
            val contents = response.contents ?: return@withContext emptyList()
            val artistCards = contents.findNamedObjects("musicTwoRowItemRenderer") +
                contents.findNamedObjects("musicCardShelfRenderer").filter { it.looksLikeArtistCard() } +
                contents.findNamedObjects("musicResponsiveListItemRenderer").filter { it.looksLikeArtistCard() }
            artistCards.mapNotNull { renderer -> renderer.toRelatedArtistOrNull() }
                .distinctBy { it.name.normalizeCredit() }
                .take(15)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Búsqueda filtrada de artistas falló para '$query'", error)
            emptyList()
        }
    }

    private fun JsonObject.toRelatedArtistOrNull(): RelatedArtist? {
        val title = cardTitleText()
        if (title.isBlank()) return null
        return RelatedArtist(name = title, thumbnailUrl = extractNestedThumbnail())
    }

    private class TimedValue<T>(val value: T, val createdAt: Long = System.currentTimeMillis()) {
        fun isFresh(ttlMs: Long) = System.currentTimeMillis() - createdAt < ttlMs
    }

     
     
     
     
    private val artistCardCache = ConcurrentHashMap<String, TimedValue<JsonObject>>()
    private val artistCardLocks = ConcurrentHashMap<String, Mutex>()
    private val artistPageCache = ConcurrentHashMap<String, TimedValue<JsonObject>>()
    private val artistPageLocks = ConcurrentHashMap<String, Mutex>()
    private val artistCacheTtlMs = 10 * 60 * 1000L

    private suspend fun findArtistCardRenderer(artist: String): JsonObject? {
        val key = artist.normalizeCredit()
        artistCardCache[key]?.takeIf { it.isFresh(artistCacheTtlMs) }?.let { return it.value }
        val lock = artistCardLocks.getOrPut(key) { Mutex() }
        return lock.withLock {
            artistCardCache[key]?.takeIf { it.isFresh(artistCacheTtlMs) }?.let { return@withLock it.value }
            val card = withContext(Dispatchers.IO) {
                ensureVisitorData()
                findArtistCardViaFilteredSearch(artist)
                    ?: findArtistCardViaUnfilteredSearch(artist)
            }
            if (card != null) artistCardCache[key] = TimedValue(card)
            card
        }
    }

    private suspend fun browseArtistPage(browseId: String): JsonObject {
        artistPageCache[browseId]?.takeIf { it.isFresh(artistCacheTtlMs) }?.let { return it.value }
        val lock = artistPageLocks.getOrPut(browseId) { Mutex() }
        return lock.withLock {
            artistPageCache[browseId]?.takeIf { it.isFresh(artistCacheTtlMs) }?.let { return@withLock it.value }
            val page = withContext(Dispatchers.IO) {
                api.browse(
                    key = API_KEY,
                    request = BrowseRequest(context = musicContext(), browseId = browseId),
                )
            }
            artistPageCache[browseId] = TimedValue(page)
            page
        }
    }

    private suspend fun findArtistCardViaFilteredSearch(artist: String): JsonObject? {
        return try {
            val response = api.search(
                key = API_KEY,
                request = SearchRequest(context = musicContext(), query = artist, params = "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"),
            )
            val cards = response.contents?.findNamedObjects("musicTwoRowItemRenderer").orEmpty()
            Log.d(TAG, "findArtistCardRenderer($artist) [filtrado]: ${cards.size} fichas de artista encontradas")
            pickBestArtistCard(cards, artist)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Falló la búsqueda filtrada de artista para $artist", error)
            null
        }
    }

    private suspend fun findArtistCardViaUnfilteredSearch(artist: String): JsonObject? {
        return try {

            val response = api.search(
                key = API_KEY,
                request = SearchRequest(context = musicContext(), query = artist, params = ""),
            )
            val contents = response.contents ?: return null

            val cardShelves = contents.findNamedObjects("musicCardShelfRenderer")
                .filter { it.looksLikeArtistCard() }
            val rows = contents.findNamedObjects("musicTwoRowItemRenderer")

            val listItems = contents.findNamedObjects("musicResponsiveListItemRenderer")
                .filter { it.looksLikeArtistCard() }
            Log.d(
                TAG,
                "findArtistCardRenderer($artist) [sin filtrar]: ${cardShelves.size} card shelves, " +
                    "${rows.size} fichas de fila, ${listItems.size} ítems de lista candidatos a artista",
            )

            cardShelves.firstOrNull()
                ?: pickBestArtistCard(listItems, artist)
                ?: pickBestArtistCard(rows.filter { it.looksLikeArtistCard() }, artist)
                ?: pickBestArtistCard(rows, artist)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Falló la búsqueda sin filtrar de artista para $artist", error)
            null
        }
    }

    private fun pickBestArtistCard(cards: List<JsonObject>, artist: String): JsonObject? {
        val exact = cards.firstOrNull { renderer ->
            renderer.cardTitleText().normalizeCredit() == artist.normalizeCredit()
        }
        return exact ?: cards.firstOrNull()
    }

    private fun JsonObject.cardTitleText(): String {
        getAsJsonObject("title")?.getAsJsonArray("runs")
            ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }
            ?.takeIf(String::isNotBlank)
            ?.let { return it }
        return extractTitle(this).orEmpty()
    }

    private fun JsonObject.looksLikeArtistCard(): Boolean {
        val subtitle = getAsJsonObject("subtitle")?.getAsJsonArray("runs")
            ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }.orEmpty()
        if (subtitle.mentionsArtistCategory()) return true

        val flexSubtitle = getAsJsonArray("flexColumns")
            ?.let { columns -> if (columns.size() > 1) columns.get(1).asJsonObject else null }
            ?.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
            ?.getAsJsonObject("text")?.getAsJsonArray("runs")
            ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }.orEmpty()
        return flexSubtitle.mentionsArtistCategory()
    }

    private fun String.mentionsArtistCategory(): Boolean =
        contains("Artist", ignoreCase = true) || contains("Artista", ignoreCase = true)

    private fun JsonObject.extractBrowseId(): String? {
        getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint")?.get("browseId")?.asString
            ?.let { return it }
        return findNamedObjects("browseEndpoint").firstOrNull()?.get("browseId")?.asString
    }

    suspend fun getRelatedArtists(artist: String): List<RelatedArtist> = withContext(Dispatchers.IO) {
        try {
            val artistCard = findArtistCardRenderer(artist) ?: run {
                Log.w(TAG, "getRelatedArtists($artist): no se encontró ficha de artista")
                return@withContext emptyList()
            }
            val ownBrowseId = artistCard.extractBrowseId() ?: run {
                Log.w(TAG, "getRelatedArtists($artist): la ficha de artista no tiene browseId")
                return@withContext emptyList()
            }
            Log.d(TAG, "getRelatedArtists($artist): browseId=$ownBrowseId")

            val response = browseArtistPage(ownBrowseId)

            val cards = response.findNamedObjects("musicTwoRowItemRenderer")
            Log.d(TAG, "getRelatedArtists($artist): ${cards.size} tarjetas en la página del artista")

            val related = cards.mapNotNull { renderer ->
                    val endpoint = renderer.getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint")
                        ?: return@mapNotNull null
                    val browseId = endpoint.get("browseId")?.takeIf { it.isJsonPrimitive }?.asString
                    if (browseId == null || !browseId.startsWith("UC") || browseId == ownBrowseId) return@mapNotNull null
                    val pageType = endpoint.findNamedObjects("browseEndpointContextMusicConfig").firstOrNull()
                        ?.get("pageType")?.takeIf { it.isJsonPrimitive }?.asString
                    if (pageType != null && pageType != "MUSIC_PAGE_TYPE_ARTIST" && pageType != "MUSIC_PAGE_TYPE_USER_CHANNEL") {
                        return@mapNotNull null
                    }
                    val name = renderer.getAsJsonObject("title")?.getAsJsonArray("runs")
                        ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }?.trim().orEmpty()
                    if (name.isBlank()) return@mapNotNull null
                    RelatedArtist(name, renderer.extractNestedThumbnail())
                }
                .distinctBy { it.name.normalizeCredit() }
                .take(12)
            Log.d(TAG, "getRelatedArtists($artist): ${related.size} artistas relacionados finales")
            related
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron cargar artistas relacionados de $artist", error)
            emptyList()
        }
    }

    /**
     * Lee la cabecera de la página del artista: oyentes mensuales, suscriptores y la
     * insignia de artista oficial (OFFICIAL_ARTIST_BADGE). Reutiliza la caché de la página.
     */
    suspend fun getArtistHeader(artist: String): ArtistHeader? = withContext(Dispatchers.IO) {
        try {
            val card = findArtistCardRenderer(artist) ?: return@withContext null
            val browseId = card.extractBrowseId()
            val page = browseId?.let {
                try {
                    browseArtistPage(it)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Log.w(TAG, "getArtistHeader($artist): no se pudo abrir la página", error)
                    null
                }
            }
            val header = page?.let { p ->
                listOf(
                    "musicImmersiveHeaderRenderer",
                    "musicVisualHeaderRenderer",
                    "musicResponsiveHeaderRenderer",
                ).firstNotNullOfOrNull { name -> p.findNamedObjects(name).firstOrNull() }
            }

            val monthly = header?.textOf("monthlyListenerCount")?.let(::extractCompactCount)
            val subscribeButton = header?.findNamedObjects("subscribeButtonRenderer")?.firstOrNull()
            val subscribers = (
                subscribeButton?.textOf("subscriberCountText")
                    ?: subscribeButton?.textOf("subscriberCountWithSubscribeText")
                    ?: header?.textOf("subscriptionButton")
                )?.let(::extractCompactCount)
            val verified = header?.hasOfficialArtistBadge() == true || card.hasOfficialArtistBadge()

            ArtistHeader(monthlyListeners = monthly, subscribers = subscribers, isVerified = verified)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudo leer la cabecera de $artist", error)
            null
        }
    }

    private val channelVerifiedCache = ConcurrentHashMap<String, TimedValue<Boolean>>()
    private val channelVerifiedTtlMs = 24 * 60 * 60 * 1000L
    private val webClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    /**
     * ¿Es un artista verificado? YouTube Music no expone ese dato en la página del artista,
     * así que se consulta el canal en YouTube (cliente WEB) y se busca la insignia de
     * verificado / artista oficial en su cabecera. Se cachea 24 h por canal.
     */
    suspend fun isArtistVerified(artist: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val card = findArtistCardRenderer(artist) ?: return@withContext false
            if (card.hasOfficialArtistBadge()) return@withContext true
            val browseId = card.extractBrowseId() ?: return@withContext false
            val page = try {
                browseArtistPage(browseId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                null
            }
            val header = page?.let(::artistHeaderRenderer)
            if (header?.hasOfficialArtistBadge() == true) return@withContext true

            val channelId = header?.findNamedObjects("subscribeButtonRenderer")?.firstOrNull()
                ?.get("channelId")?.takeIf { it.isJsonPrimitive }?.asString
                ?: browseId.takeIf { it.startsWith("UC") }
                ?: return@withContext false

            channelVerifiedCache[channelId]?.takeIf { it.isFresh(channelVerifiedTtlMs) }
                ?.let { return@withContext it.value }

            val verified = fetchChannelVerified(channelId)
            Log.d(TAG, "isArtistVerified($artist): canal=$channelId verificado=$verified")
            if (verified != null) channelVerifiedCache[channelId] = TimedValue(verified)
            verified == true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudo comprobar si $artist está verificado", error)
            false
        }
    }

    /**
     * Estaciones / transmisiones en directo que coinciden con [query]. Usa la búsqueda de
     * YouTube con el filtro "En directo"; si no devuelve nada, repite sin filtro pidiendo
     * resultados con marca de directo. Entiende tanto `videoRenderer` como el formato nuevo
     * `lockupViewModel`. Solo se aceptan directos publicados en el canal del propio artista.
     */
    suspend fun searchLiveStations(query: String, limit: Int = 6): List<Song> = withContext(Dispatchers.IO) {
        try {
            val artistKey = query.normalizeCredit().filter { it.isLetterOrDigit() }
            if (artistKey.isEmpty()) return@withContext emptyList()

            fun matches(song: Song): Boolean = channelBelongsToArtist(song.artist, artistKey)

            val filtered = fetchWebSearch(query, LIVE_FILTER_PARAMS)
                ?.let { parseLiveCandidates(it, requireLiveMarker = false) }.orEmpty()
            var found = filtered.filter(::matches)
            Log.d(TAG, "directos('$query'): con filtro=${filtered.size}, coinciden=${found.size}")

            if (found.isEmpty()) {
                val plain = fetchWebSearch("$query en vivo", null)
                    ?.let { parseLiveCandidates(it, requireLiveMarker = true) }.orEmpty()
                found = plain.filter(::matches)
                Log.d(TAG, "directos('$query'): sin filtro=${plain.size}, coinciden=${found.size}")
            }
            found.distinctBy { it.videoId }.take(limit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron buscar directos para '$query'", error)
            emptyList()
        }
    }

    private fun channelBelongsToArtist(channel: String, artistKey: String): Boolean {
        var key = channel.normalizeCredit().filter { it.isLetterOrDigit() }
        if (key == artistKey) return true
        var changed = true
        while (changed) {
            changed = false
            for (noise in ChannelNoiseWords) {
                if (key.length > noise.length && key.endsWith(noise)) {
                    key = key.removeSuffix(noise)
                    changed = true
                } else if (key.length > noise.length && key.startsWith(noise)) {
                    key = key.removePrefix(noise)
                    changed = true
                }
            }
            if (key == artistKey) return true
        }
        return key == artistKey
    }

    private fun fetchWebSearch(query: String, params: String?): JsonObject? {
        val paramsPart = params?.let { ""","params":${com.google.gson.JsonPrimitive(it)}""" }.orEmpty()
        val body = """{"context":{"client":{"clientName":"WEB","clientVersion":"2.20260801.00.00","hl":"es"}},"query":${com.google.gson.JsonPrimitive(query)}$paramsPart}"""
        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false&key=AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .header("Accept-Language", "es-419,es;q=0.9")
            .build()
        webClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "Búsqueda web de directos: HTTP ${response.code}")
                return null
            }
            return JsonParser.parseString(response.body?.string().orEmpty())
                .takeIf { it.isJsonObject }?.asJsonObject
        }
    }

    private fun parseLiveCandidates(json: JsonObject, requireLiveMarker: Boolean): List<Song> {
        val songs = mutableListOf<Song>()

        // Formato clásico
        for (renderer in json.findNamedObjects("videoRenderer")) {
            val videoId = renderer.get("videoId")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val raw = renderer.toString()
            val marked = hasLiveMarker(raw)
            val noDuration = renderer.get("lengthText") == null
            if (!marked && (requireLiveMarker || !noDuration)) continue
            val title = renderer.textOf("title") ?: continue
            val channel = renderer.textOf("ownerText") ?: renderer.textOf("longBylineText").orEmpty()
            val thumb = renderer.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
                ?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
            songs += liveSong(videoId, title, channel, thumb)
        }

        // Formato nuevo (lockupViewModel)
        for (lockup in json.findNamedObjects("lockupViewModel")) {
            if (lockup.get("contentType")?.asString?.contains("VIDEO") != true) continue
            val videoId = lockup.get("contentId")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val raw = lockup.toString()
            if (requireLiveMarker && !hasLiveMarker(raw)) continue
            val meta = lockup.getAsJsonObject("metadata")?.getAsJsonObject("lockupMetadataViewModel")
            val title = meta?.getAsJsonObject("title")?.get("content")?.asString ?: continue
            val channel = meta.getAsJsonObject("metadata")?.getAsJsonObject("contentMetadataViewModel")
                ?.getAsJsonArray("metadataRows")?.firstOrNull()?.asJsonObject
                ?.getAsJsonArray("metadataParts")?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("text")?.get("content")?.asString.orEmpty()
            val thumb = lockup.getAsJsonObject("contentImage")?.getAsJsonObject("thumbnailViewModel")
                ?.getAsJsonObject("image")?.getAsJsonArray("sources")
                ?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
            songs += liveSong(videoId, title, channel, thumb)
        }
        return songs.distinctBy { it.videoId }
    }

    private fun hasLiveMarker(raw: String): Boolean = LiveMarkers.any { raw.contains(it, ignoreCase = true) }

    private fun liveSong(videoId: String, title: String, channel: String, thumb: String) = Song(
        id = videoId,
        title = title,
        artist = channel.ifBlank { "En directo" },
        durationSeconds = 0,
        thumbnailUrl = thumb,
        videoId = videoId,
        isLive = true,
    )

    private fun artistHeaderRenderer(page: JsonObject): JsonObject? = listOf(
        "musicImmersiveHeaderRenderer",
        "musicVisualHeaderRenderer",
        "musicResponsiveHeaderRenderer",
    ).firstNotNullOfOrNull { name -> page.findNamedObjects(name).firstOrNull() }

    /** null = no se pudo consultar (red/HTTP); true/false = resultado fiable. */
    private fun fetchChannelVerified(channelId: String): Boolean? {
        val body = """{"context":{"client":{"clientName":"WEB","clientVersion":"2.20260801.00.00","hl":"es","gl":"US"}},"browseId":"$channelId"}"""
        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false&key=AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .build()
        webClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string().orEmpty()
            val json = JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val header = listOf("pageHeaderRenderer", "c4TabbedHeaderRenderer", "channelHeaderRenderer")
                .firstNotNullOfOrNull { name -> json.findNamedObjects(name).firstOrNull() }
                ?: return false
            val headerJson = header.toString()
            return VerifiedBadgeTokens.any { headerJson.contains(it) }
        }
    }

    private fun JsonObject.hasOfficialArtistBadge(): Boolean =
        toString().contains("OFFICIAL_ARTIST_BADGE")

    /** Texto de un campo InnerTube con forma {runs:[{text}]} o {simpleText}. */
    private fun JsonObject.textOf(key: String): String? {
        val node = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        node.getAsJsonArray("runs")
            ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }
            ?.trim()?.takeIf(String::isNotBlank)?.let { return it }
        return node.get("simpleText")?.asString?.trim()?.takeIf(String::isNotBlank)
    }

    /** "9,81 M de oyentes mensuales" -> "9,81 M". */
    private fun extractCompactCount(raw: String): String? =
        CompactCountRegex.find(raw)?.value?.trim()?.takeIf(String::isNotBlank)

    suspend fun getAlbumSongs(albumId: String): List<Song> = withContext(Dispatchers.IO) {
        getAlbumSongsDirect(albumId).ifEmpty { getAlbumSongsViaEngine(albumId) }
    }

    private suspend fun getAlbumSongsDirect(albumId: String): List<Song> = withContext(Dispatchers.IO) {
        try {
            ensureVisitorData()
            api.browse(
                key = API_KEY,
                request = BrowseRequest(context = musicContext(), browseId = albumId),
            ).findNamedObjects("musicResponsiveListItemRenderer")
                .mapNotNull(::parseSongRenderer)
                .distinctBy { it.id }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Error cargando canciones del álbum $albumId", error)
            emptyList()
        }
    }

    suspend fun getArtistSongs(artist: String): List<Song> = withContext(Dispatchers.IO) {
        try {
            val artistCard = findArtistCardRenderer(artist) ?: run {
                Log.w(TAG, "getArtistSongs($artist): no se encontró ficha de artista")
                return@withContext emptyList()
            }
            val browseId = artistCard.extractBrowseId() ?: run {
                Log.w(TAG, "getArtistSongs($artist): la ficha de artista no tiene browseId")
                return@withContext emptyList()
            }
            val response = browseArtistPage(browseId)
            val songs = response.findNamedObjects("musicResponsiveListItemRenderer")
                .mapNotNull(::parseSongRenderer)
                .distinctBy { it.id }
            Log.d(TAG, "getArtistSongs($artist): ${songs.size} canciones en la página del artista")
            songs
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron cargar las canciones de la página de $artist", error)
            emptyList()
        }
    }

    private fun musicContext() = ClientContext(
        client = ClientContext.Client(
            clientName = "WEB_REMIX",
            clientVersion = CLIENT_VERSION,
            hl = "es",
            gl = "US",
            visitorData = visitorData,
            musicAppInfo = ClientContext.Client.MusicAppInfo(),
        ),
    )

    suspend fun getStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            ensureVisitorData()

            val request = PlayerRequest(
                context = ClientContext(
                    client = ClientContext.Client(
                        clientName = "WEB_REMIX",
                        clientVersion = CLIENT_VERSION,
                        hl = "es",
                        gl = "US",
                        visitorData = visitorData
                    )
                ),
                videoId = videoId
            )

            Log.d(TAG, "=== PLAYER ===")
            Log.d(TAG, "VideoId: $videoId")

            val response = api.getPlayer(key = API_KEY, request = request)

            val status = response.playabilityStatus?.get("status")?.asString
            val reason = response.playabilityStatus?.get("reason")?.asString
            val errorScreen = response.playabilityStatus?.getAsJsonObject("errorScreen")
            Log.d(TAG, "PlayabilityStatus: $status")
            Log.d(TAG, "Reason: $reason")

            if (status == "LOGIN_REQUIRED") {
                Log.e(TAG, "Video requiere login")
                return@withContext null
            }
            if (status == "UNPLAYABLE") {
                Log.e(TAG, "Video no disponible: $reason")
                return@withContext null
            }
            if (status != "OK") {
                Log.e(TAG, "Status desconocido: $status")
                return@withContext null
            }

            extractBestAudioUrl(response)
        } catch (error: CancellationException) {
            throw error
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo stream", e)
            null
        }
    }

    private fun parseSearchResponse(response: InnerTubeSearchResponse): List<Song> {
        val songs = mutableListOf<Song>()
        val contents = response.contents ?: return songs

        try {
            val tabbed = contents.getAsJsonObject("tabbedSearchResultsRenderer")
            if (tabbed != null) {
                val tabs = tabbed.getAsJsonArray("tabs")
                tabs?.forEach { tab ->
                    val tabRenderer = tab.asJsonObject.getAsJsonObject("tabRenderer")
                    val content = tabRenderer?.getAsJsonObject("content")
                    parseContentSections(content, songs)
                }
            }

            if (songs.isEmpty()) {
                parseContentSections(contents, songs)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando búsqueda", e)
        }

        return songs
    }

    private fun parseContentSections(content: JsonObject?, songs: MutableList<Song>) {
        if (content == null) return
        try {
            val sectionList = content.getAsJsonObject("sectionListRenderer")
            val sections = sectionList?.getAsJsonArray("contents")
            sections?.forEach { section ->
                val sectionObj = section.asJsonObject
                val musicShelf = sectionObj.getAsJsonObject("musicShelfRenderer")
                if (musicShelf != null) {
                    val items = musicShelf.getAsJsonArray("contents")
                    items?.forEach { item ->
                        parseMusicItem(item.asJsonObject, songs)
                    }
                }
                val itemSection = sectionObj.getAsJsonObject("itemSectionRenderer")
                if (itemSection != null) {
                    val itemContents = itemSection.getAsJsonArray("contents")
                    itemContents?.forEach { itemContent ->
                        val innerShelf = itemContent.asJsonObject.getAsJsonObject("musicShelfRenderer")
                        if (innerShelf != null) {
                            val innerItems = innerShelf.getAsJsonArray("contents")
                            innerItems?.forEach { innerItem ->
                                parseMusicItem(innerItem.asJsonObject, songs)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando secciones", e)
        }
    }

    private fun parseMusicItem(itemObj: JsonObject, songs: MutableList<Song>) {
        try {
            val renderer = itemObj.getAsJsonObject("musicResponsiveListItemRenderer") ?: return
            parseSongRenderer(renderer)?.let(songs::add)
        } catch (_: Exception) {}
    }

    private fun parseSongRenderer(renderer: JsonObject): Song? {
        val videoId = extractVideoId(renderer) ?: return null
        val title = extractTitle(renderer) ?: return null
        return Song(
            id = videoId,
            title = title,
            artist = extractArtist(renderer) ?: "Artista desconocido",
            durationSeconds = extractDuration(renderer),
            thumbnailUrl = extractThumbnail(renderer),
            videoId = videoId,
            album = extractAlbum(renderer),
            isExplicit = renderer.hasExplicitBadge(),
        )
    }

    /** YouTube Music marca el contenido explícito con un badge MUSIC_EXPLICIT_BADGE. */
    private fun JsonObject.hasExplicitBadge(): Boolean =
        getAsJsonArray("badges")?.toString()?.contains("MUSIC_EXPLICIT_BADGE") == true

    private fun com.frikimusic.ytengine.innertube.models.SongItem.toAppSong(): Song = Song(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Artista desconocido" },
        durationSeconds = duration ?: 0,
        thumbnailUrl = thumbnail,
        videoId = id,
        album = album?.name,
        albumId = album?.id,
        isExplicit = explicit,
    )

    /** Plan B cuando el parser propio no encuentra canciones: el motor de ytengine lee más variantes de página. */
    private suspend fun getAlbumSongsViaEngine(albumId: String): List<Song> = try {
        val items = if (albumId.startsWith("MPRE")) {
            com.frikimusic.ytengine.innertube.YouTube.album(albumId).getOrNull()?.songs
        } else {
            com.frikimusic.ytengine.innertube.YouTube.playlist(albumId.removePrefix("VL")).getOrNull()?.songs
        }.orEmpty()
        items.map { it.toAppSong() }.distinctBy { it.id }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Log.w(TAG, "Plan B del álbum $albumId falló", error)
        emptyList()
    }

    private fun parseAlbum(renderer: JsonObject): Album? {
        val browseId = renderer.getAsJsonObject("navigationEndpoint")
            ?.getAsJsonObject("browseEndpoint")
            ?.get("browseId")?.asString?.takeIf { it.startsWith("MPRE") } ?: return null
        val title = extractTitle(renderer)?.trim().orEmpty()
        if (title.isBlank()) return null
        val metadata = try {
            renderer.getAsJsonArray("flexColumns")
                ?.let { columns -> if (columns.size() > 1) columns.get(1).asJsonObject else null }
                ?.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                ?.getAsJsonObject("text")?.getAsJsonArray("runs")
                ?.joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }.orEmpty()
        } catch (_: Exception) { "" }
        val year = Regex("\\b(19|20)\\d{2}\\b").find(metadata)?.value?.toIntOrNull()
        val parts = metadata.split("•").map(String::trim)
        val type = parts.firstOrNull().orEmpty().ifBlank { "Álbum" }
        val artist = parts.drop(1).firstOrNull { it.isNotBlank() && it != year?.toString() }.orEmpty()
        return Album(browseId, title, artist, year, extractThumbnail(renderer), type)
    }

    private fun String.hasArtistCredit(artist: String): Boolean {
        val expected = artist.normalizeCredit()
        val credit = normalizeCredit()
        if (expected.isBlank() || credit.isBlank()) return false
        return Regex("(^|[^a-z0-9])${Regex.escape(expected)}($|[^a-z0-9])").containsMatchIn(credit)
    }

    private fun String.normalizeCredit(): String =
        java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
            .replace(InnerTubeDiacriticsRegex, "")
            .lowercase()
            .trim()

    private fun JsonObject.findNamedObjects(name: String): List<JsonObject> = buildList {
        fun visit(node: com.google.gson.JsonElement) {
            when {
                node.isJsonObject -> node.asJsonObject.entrySet().forEach { (key, value) ->
                    if (key == name && value.isJsonObject) add(value.asJsonObject)
                    visit(value)
                }
                node.isJsonArray -> node.asJsonArray.forEach(::visit)
            }
        }
        visit(this@findNamedObjects)
    }

    private fun extractVideoId(renderer: JsonObject): String? {
        try {
            val overlay = renderer.getAsJsonObject("overlay")
            val thumbnailOverlay = overlay?.getAsJsonObject("musicItemThumbnailOverlayRenderer")
            val content = thumbnailOverlay?.getAsJsonObject("content")
            val playButton = content?.getAsJsonObject("musicPlayButtonRenderer")
            val navigation = playButton?.getAsJsonObject("playNavigationEndpoint")
            val watchEndpoint = navigation?.getAsJsonObject("watchEndpoint")
            watchEndpoint?.get("videoId")?.asString?.let { return it }
        } catch (_: Exception) {}

        try {
            val flexColumns = renderer.getAsJsonArray("flexColumns")
            if (flexColumns != null && flexColumns.size() > 0) {
                val firstColumn = flexColumns.get(0).asJsonObject
                val flexRenderer = firstColumn.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                val text = flexRenderer?.getAsJsonObject("text")
                val runs = text?.getAsJsonArray("runs")
                if (runs != null && runs.size() > 0) {
                    val firstRun = runs.get(0).asJsonObject
                    val navigation = firstRun.getAsJsonObject("navigationEndpoint")
                    val watchEndpoint = navigation?.getAsJsonObject("watchEndpoint")
                    watchEndpoint?.get("videoId")?.asString?.let { return it }
                }
            }
        } catch (_: Exception) {}

        try {
            val doubleTap = renderer.getAsJsonObject("doubleTapCommand")
            val watchEndpoint = doubleTap?.getAsJsonObject("watchEndpoint")
            watchEndpoint?.get("videoId")?.asString?.let { return it }
        } catch (_: Exception) {}

        return null
    }

    private fun extractTitle(renderer: JsonObject): String? {
        try {
            val flexColumns = renderer.getAsJsonArray("flexColumns")
            if (flexColumns != null && flexColumns.size() > 0) {
                val firstColumn = flexColumns.get(0).asJsonObject
                val flexRenderer = firstColumn.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                val text = flexRenderer?.getAsJsonObject("text")
                val runs = text?.getAsJsonArray("runs")
                if (runs != null && runs.size() > 0) {
                    return runs.get(0).asJsonObject.get("text")?.asString
                }
            }
        } catch (_: Exception) {}
        return null
    }

    private fun extractArtist(renderer: JsonObject): String? {
        try {
            val flexColumns = renderer.getAsJsonArray("flexColumns")
            if (flexColumns != null && flexColumns.size() > 1) {
                val secondColumn = flexColumns.get(1).asJsonObject
                val flexRenderer = secondColumn.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                val text = flexRenderer?.getAsJsonObject("text")
                val runs = text?.getAsJsonArray("runs")
                if (runs != null && runs.size() > 0) {

                    val artist = runs.asSequence()
                        .map { it.asJsonObject.get("text")?.asString.orEmpty() }
                        .takeWhile { it.trim() != "•" }
                        .joinToString("")
                        .trim()
                    return artist.ifEmpty { null }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    private fun extractAlbum(renderer: JsonObject): String? {
        try {
            val flexColumns = renderer.getAsJsonArray("flexColumns")
            if (flexColumns != null && flexColumns.size() > 1) {
                val secondColumn = flexColumns.get(1).asJsonObject
                val flexRenderer = secondColumn.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                val text = flexRenderer?.getAsJsonObject("text")
                val runs = text?.getAsJsonArray("runs") ?: return null
                val candidates = runs.mapNotNull { it.asJsonObject.get("text")?.asString }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != "•" && !it.matches(durationRegex) }

                return candidates.drop(1).lastOrNull()
            }
        } catch (_: Exception) {}
        return null
    }

    private val durationRegex = Regex("^\\d{1,3}(:\\d{2}){1,2}$")

    private fun extractDuration(renderer: JsonObject): Int {
        try {
            val fixedColumns = renderer.getAsJsonArray("fixedColumns")
            if (fixedColumns != null && fixedColumns.size() > 0) {
                val firstFixed = fixedColumns.get(0).asJsonObject
                val fixedRenderer = firstFixed.getAsJsonObject("musicResponsiveListItemFixedColumnRenderer")
                val text = fixedRenderer?.getAsJsonObject("text")
                val runs = text?.getAsJsonArray("runs")
                if (runs != null && runs.size() > 0) {
                    val durationText = runs.get(0).asJsonObject.get("text")?.asString?.trim()
                    if (durationText != null && durationRegex.matches(durationText)) {
                        return parseDuration(durationText)
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            val flexColumns = renderer.getAsJsonArray("flexColumns")
            if (flexColumns != null && flexColumns.size() > 1) {
                val secondColumn = flexColumns.get(1).asJsonObject
                val flexRenderer = secondColumn.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                val runs = flexRenderer?.getAsJsonObject("text")?.getAsJsonArray("runs")
                runs?.forEach { run ->
                    val textStr = run.asJsonObject.get("text")?.asString?.trim()
                    if (textStr != null && durationRegex.matches(textStr)) {
                        return parseDuration(textStr)
                    }
                }
            }
        } catch (_: Exception) {}

        return 0
    }

    private fun extractThumbnail(renderer: JsonObject): String {
        try {
            val thumbnail = renderer.getAsJsonObject("thumbnail")
            val musicThumbnail = thumbnail?.getAsJsonObject("musicThumbnailRenderer")
            val thumbObj = musicThumbnail?.getAsJsonObject("thumbnail")
            val thumbnails = thumbObj?.getAsJsonArray("thumbnails")
            if (thumbnails != null && thumbnails.size() > 0) {
                val lastThumb = thumbnails.get(thumbnails.size() - 1).asJsonObject
                return lastThumb.get("url")?.asString ?: ""
            }
        } catch (_: Exception) {}
        return ""
    }

    private fun JsonObject.extractNestedThumbnail(): String {
        return findNamedObjects("musicThumbnailRenderer").firstOrNull()
            ?.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
            ?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
    }

    private fun parseDuration(duration: String): Int {
        val clean = duration.trim()
        val parts = clean.split(":").map { it.trim().toIntOrNull() ?: 0 }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    private fun extractBestAudioUrl(response: InnerTubePlayerResponse): String? {
        val streamingData = response.streamingData ?: return null
        return try {
            var bestUrl: String? = null
            var bestBitrate = 0L

            val adaptiveFormats = streamingData.getAsJsonArray("adaptiveFormats")
            Log.d(TAG, "adaptiveFormats count: ${adaptiveFormats?.size()}")

            adaptiveFormats?.forEach { format ->
                val obj = format.asJsonObject
                val mimeType = obj.get("mimeType")?.asString ?: ""
                val url = obj.get("url")?.asString
                val bitrate = obj.get("bitrate")?.asLong ?: 0
                Log.d(TAG, "Format: $mimeType, bitrate: $bitrate, hasUrl: ${url != null}")
                if (mimeType.startsWith("audio") && url != null && bitrate > bestBitrate) {
                    bestUrl = url
                    bestBitrate = bitrate
                }
            }

            if (bestUrl == null) {
                val formats = streamingData.getAsJsonArray("formats")
                formats?.forEach { format ->
                    val obj = format.asJsonObject
                    val url = obj.get("url")?.asString
                    if (url != null) {
                        bestUrl = url
                    }
                }
            }

            if (bestUrl == null) {
                val adaptiveFormats2 = streamingData.getAsJsonArray("adaptiveFormats")
                adaptiveFormats2?.forEach { format ->
                    val obj = format.asJsonObject
                    val mimeType = obj.get("mimeType")?.asString ?: ""
                    if (mimeType.startsWith("audio")) {
                        val cipher = obj.get("signatureCipher")?.asString
                        if (cipher != null) {
                            val regex = Regex("url=([^&]+)")
                            val match = regex.find(cipher)
                            match?.let {
                                bestUrl = java.net.URLDecoder.decode(it.groupValues[1], "UTF-8")
                            }
                        }
                    }
                }
            }

            Log.d(TAG, "Best audio URL found: ${bestUrl != null}")
            bestUrl
        } catch (e: Exception) {
            Log.e(TAG, "Error extrayendo URL de audio", e)
            null
        }
    }
}
