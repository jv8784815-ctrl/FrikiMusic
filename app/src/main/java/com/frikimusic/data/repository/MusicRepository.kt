package com.frikimusic.data.repository

import com.frikimusic.data.model.SearchResult
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.ArtistHeader
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.remote.InnerTubeService
import com.frikimusic.data.remote.InnerTubeStreamExtractor
import com.frikimusic.data.remote.YouTubeStreamExtractor
import com.frikimusic.ui.feedback.AppFeedback
import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private val VideoLinkRegex = Regex("""(?:youtu\.be/|[?&]v=|/live/|/shorts/)([A-Za-z0-9_-]{11})""")

@Singleton
class MusicRepository @Inject constructor(
    private val innerTubeService: InnerTubeService,
    private val streamExtractor: YouTubeStreamExtractor,
    private val innerTubeStreamExtractor: InnerTubeStreamExtractor,
    private val audioSettings: PlayerAudioSettingsRepository,
    private val offlineLibrary: OfflineLibraryRepository,
    private val frikiMusicAddons: FrikiMusicAddonRepository,
    @ApplicationContext private val context: Context,
) {

    private data class CachedStream(val url: String, val createdAt: Long)

     
     
     
    private val streamCacheLock = Any()
    private val streamCache = object : LinkedHashMap<String, CachedStream>(STREAM_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, CachedStream>): Boolean =
            size > STREAM_CACHE_ENTRIES
    }
    private val streamCacheLifetimeMs = 45 * 60 * 1000L

     
     
     
     
     
     
    private val lastKnownStreamUrl = object : LinkedHashMap<String, String>(LAST_KNOWN_STREAM_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, String>): Boolean =
            size > LAST_KNOWN_STREAM_ENTRIES
    }

    fun invalidateStreamCache(videoId: String) {
        val prefix = "$videoId:"
        synchronized(streamCacheLock) {
            streamCache.keys.removeAll { it.startsWith(prefix) }
        }
        frikiMusicAddons.invalidate(videoId)
    }

    suspend fun search(query: String): SearchResult {
        return innerTubeService.searchMusic(query)
    }

    suspend fun prepareForSearch() = innerTubeService.prepareForSearch()

     




    suspend fun getAudioStreamUrlOrNotify(song: Song): String? {
         
         
        song.localUri?.takeIf { isLocalUriReadable(it) }?.let { return it }
        val url = try {
            getAudioStreamUrl(song)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            AppFeedback.error("No se pudo reproducir \"${song.title}\". Revisa tu conexión e inténtalo de nuevo.")
            throw error
        }
        if (url == null) {
            AppFeedback.error("No se pudo reproducir \"${song.title}\". Revisa tu conexión e inténtalo de nuevo.")
        }
        return url
    }

     



    suspend fun localPlaybackUri(videoId: String): String? {
        val track = offlineLibrary.tracks.value.firstOrNull { (it.videoId ?: it.id) == videoId || it.id == videoId }
            ?: return null
        return track.localUri.takeIf { isLocalUriReadable(it) }
    }

     
    suspend fun isLocalUriReadable(uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content") {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            } else {
                val path = uri.path ?: return@runCatching false
                File(path).let { it.isFile && it.length() > 0L }
            }
        }.getOrDefault(false)
    }

     
    fun forgetOfflineTrack(videoId: String) {
        offlineLibrary.tracks.value
            .filter { (it.videoId ?: it.id) == videoId || it.id == videoId }
            .forEach { offlineLibrary.remove(it.id) }
    }

    // IDs que sabemos que son transmisiones en directo (salen de la búsqueda de directos).
    private val liveVideoIds: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    fun isLiveVideo(videoId: String): Boolean = videoId in liveVideoIds

    /**
     * Si [text] es un enlace de YouTube (watch?v=, youtu.be/, /live/, /shorts/), devuelve ese
     * vídeo o directo como canción. null si no es un enlace o no se pudo leer.
     */
    suspend fun resolveVideoLink(text: String): Song? {
        val id = VideoLinkRegex.find(text.trim())?.groupValues?.get(1) ?: return null
        val song = streamExtractor.getVideoAsSong(id) ?: return null
        if (song.isLive) liveVideoIds.add(song.videoId)
        return song
    }

    suspend fun searchLiveStations(query: String): List<Song> =
        innerTubeService.searchLiveStations(query).also { stations ->
            liveVideoIds.addAll(stations.map { it.videoId })
        }

    private suspend fun resolveLiveStream(videoId: String, cacheKey: String): String? {
        val hls = streamExtractor.getLiveStreamUrl(videoId) ?: return null
        liveVideoIds.add(videoId)
        synchronized(streamCacheLock) {
            streamCache[cacheKey] = CachedStream(hls, System.currentTimeMillis())
            lastKnownStreamUrl[videoId] = hls
        }
        return hls
    }

    suspend fun getAudioStreamUrl(
        videoId: String,
        preferLocal: Boolean = true,
        qualityOverride: AudioQuality? = null,
    ): String? {
        if (preferLocal) localPlaybackUri(videoId)?.let { return it }
        val quality = qualityOverride ?: audioSettings.audioQuality.value
        val engine = audioSettings.streamEngine.value
        val cacheKey = "$videoId:${quality.name}:${engine.name}"
        val now = System.currentTimeMillis()
        val cached = synchronized(streamCacheLock) { streamCache[cacheKey] }
        cached?.takeIf { now - it.createdAt < streamCacheLifetimeMs }?.let {
            return it.url
        }

        // Los directos no tienen formatos de audio sueltos: van directo por HLS.
        if (videoId in liveVideoIds) {
            resolveLiveStream(videoId, cacheKey)?.let { return it }
        }

        val primary = when (engine) {
            StreamEngine.INNERTUBE -> innerTubeStreamExtractor.getAudioStreamUrl(videoId, quality)
            StreamEngine.NEWPIPE -> streamExtractor.getAudioStreamUrl(videoId, quality)
        }

         
         
         
        val fresh = primary ?: when (engine) {
            StreamEngine.INNERTUBE -> streamExtractor.getAudioStreamUrl(videoId, quality)
            StreamEngine.NEWPIPE -> innerTubeStreamExtractor.getAudioStreamUrl(videoId, quality)
        }

        if (fresh != null) {
            synchronized(streamCacheLock) {
                streamCache[cacheKey] = CachedStream(fresh, now)
                lastKnownStreamUrl[videoId] = fresh
            }
            return fresh
        }
        // Último recurso: puede ser un directo que la app no conocía (p. ej. guardado en el historial).
        resolveLiveStream(videoId, cacheKey)?.let { return it }
        return synchronized(streamCacheLock) {
            if (qualityOverride == null) lastKnownStreamUrl[videoId] else null
        }
    }

    suspend fun getAudioStreamUrl(
        song: Song,
        preferLocal: Boolean = true,
        qualityOverride: AudioQuality? = null,
        forDownload: Boolean = false,
    ): String? {
        if (preferLocal) localPlaybackUri(song.videoId)?.let { return it }
        val requestedQuality = qualityOverride ?: audioSettings.audioQuality.value
        val qualityTier = when (requestedQuality) {
            AudioQuality.LOW -> "LOW"
            AudioQuality.MEDIUM, AudioQuality.HIGH -> "HIGH"
            AudioQuality.MAXIMUM, AudioQuality.AUTOMATIC -> "LOSSLESS"
        }
        if (forDownload || qualityTier == "LOW" || song.isLive) {
            frikiMusicAddons.resolveForSong(song, qualityTier, forDownload)?.let { return it }
            return getAudioStreamUrl(song.videoId, preferLocal = false, qualityOverride = qualityOverride)
        }
        return resolveStartingFast(song, qualityTier, qualityOverride)
    }

    private class LookupSettled(val candidate: UpgradeCandidate?)

    private suspend fun resolveStartingFast(song: Song, qualityTier: String, qualityOverride: AudioQuality?): String? {
        val lookup = frikiMusicAddons.lookupCandidate(song, qualityTier)
            ?: return getAudioStreamUrl(song.videoId, preferLocal = false, qualityOverride = qualityOverride)
        val settled = withTimeoutOrNull(QualityUpgrade.FAST_BUDGET_MS) { LookupSettled(lookup.await()) }
        if (settled != null) {
            settled.candidate?.let { return it.url }
            return getAudioStreamUrl(song.videoId, preferLocal = false, qualityOverride = qualityOverride)
        }
        val youtube = try {
            getAudioStreamUrl(song.videoId, preferLocal = false, qualityOverride = qualityOverride)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (youtube != null) {
            QualityUpgrade.register(song.videoId, lookup)
            return youtube
        }
        return lookup.await()?.url
    }

    suspend fun probeUpgradeStream(url: String): Boolean = frikiMusicAddons.probeStream(url)

    fun audioMimeTypeForStream(url: String): String? = frikiMusicAddons.mimeTypeForStream(url)

    suspend fun searchArtistAlbums(artist: String): List<Album> = innerTubeService.searchArtistAlbums(artist)

    suspend fun artistProfileImage(artist: String): String? = innerTubeService.searchArtistProfileImage(artist)

    suspend fun getArtistSongs(artist: String): List<Song> = innerTubeService.getArtistSongs(artist)

    suspend fun getAlbumSongs(albumId: String): List<Song> = innerTubeService.getAlbumSongs(albumId)

    suspend fun getRelatedArtists(artist: String): List<RelatedArtist> = innerTubeService.getRelatedArtists(artist)

    suspend fun getArtistHeader(artist: String): ArtistHeader? = innerTubeService.getArtistHeader(artist)

    suspend fun isArtistVerified(artist: String): Boolean = innerTubeService.isArtistVerified(artist)

    suspend fun searchArtists(query: String): List<RelatedArtist> = innerTubeService.searchArtists(query)

    private companion object {
        const val STREAM_CACHE_ENTRIES = 128
        const val LAST_KNOWN_STREAM_ENTRIES = 256
    }

     




    suspend fun getRadioSongs(seedArtist: String, exclude: Set<String> = emptySet()): List<Song> {
        // Todo en paralelo: antes cada artista relacionado se pedía uno tras otro.
        val (ownSongs, relatedSongs) = kotlinx.coroutines.coroutineScope {
            val own = async { requestOrNull { getArtistSongs(seedArtist) }.orEmpty() }
            val relatedJob = async {
                val related = requestOrNull { getRelatedArtists(seedArtist) }.orEmpty().shuffled().take(4)
                related.map { artist ->
                    async { requestOrNull { innerTubeService.getArtistSongs(artist.name) }.orEmpty().shuffled().take(6) }
                }.awaitAll().flatten()
            }
            own.await() to relatedJob.await()
        }
        return (ownSongs + relatedSongs)
            .distinctBy { it.id }
            .filterNot { it.id in exclude }
            .shuffled()
    }

    suspend fun getSimilarArtistSongs(seedArtist: String, relatedLimit: Int = 8, perArtist: Int = 12): List<Song> =
        kotlinx.coroutines.coroutineScope {
            val related = requestOrNull { getRelatedArtists(seedArtist) }.orEmpty().shuffled().take(relatedLimit)
            related.map { artist ->
                async { requestOrNull { innerTubeService.getArtistSongs(artist.name) }.orEmpty().shuffled().take(perArtist) }
            }.awaitAll().flatten().distinctBy { it.id }
        }

    private suspend fun <T> requestOrNull(block: suspend () -> T): T? =
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
}
