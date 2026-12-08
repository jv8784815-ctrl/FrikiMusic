package com.frikimusic.data.remote

import android.util.Log
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.AudioQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeStreamExtractor @Inject constructor() {

    companion object {
        const val TAG = "Frikimusic"
    }

    init {

        NewPipe.init(NewPipeDownloader.getInstance())
    }

    suspend fun getAudioStreamUrl(videoId: String, quality: AudioQuality = AudioQuality.AUTOMATIC): String? =
        withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "Extrayendo stream con NewPipeExtractor para: $videoId (calidad=$quality)")

                val url = "https://music.youtube.com/watch?v=$videoId"
                val streamInfo = StreamInfo.getInfo(ServiceList.YouTube, url)

                if (streamInfo.audioStreams.isEmpty()) {
                    Log.e(TAG, "NewPipe: No se encontraron streams de audio")
                    return@withContext null
                }

                 
                 
                 
                 
                 
                Log.d(
                    TAG,
                    "NewPipe: ${streamInfo.audioStreams.size} formatos de audio disponibles: " +
                        streamInfo.audioStreams.joinToString { s ->
                            "${s.codec ?: "?"}@${s.bitrate}bps(avg=${s.averageBitrate})"
                        }
                )

                val chosen = pickAudioStream(streamInfo.audioStreams, quality) { it.bitrate }
                val streamUrl = chosen?.url
                Log.d(
                    TAG,
                    "NewPipe stream elegido: ${streamUrl != null}, bitrate=${chosen?.bitrate}, codec=${chosen?.codec}",
                )

                streamUrl

            } catch (e: Exception) {
                Log.e(TAG, "NewPipeExtractor error", e)
                null
            }
        }

    internal fun <T> pickAudioStream(streams: List<T>, quality: AudioQuality, bitrateOf: (T) -> Int): T? {
        if (streams.isEmpty()) return null

         
         
         
        fun codecRank(stream: T): Int {
            val name = (stream as? org.schabi.newpipe.extractor.stream.AudioStream)?.codec.orEmpty()
            return when {
                name.contains("opus", ignoreCase = true) -> 3
                name.contains("aac", ignoreCase = true) || name.contains("mp4a", ignoreCase = true) -> 2
                name.isBlank() -> 0
                else -> 1
            }
        }

        val sortedByBitrateAsc = streams.sortedWith(compareBy(bitrateOf).thenBy(::codecRank))
        return when (quality) {
            AudioQuality.AUTOMATIC, AudioQuality.MAXIMUM -> sortedByBitrateAsc.last()
            AudioQuality.LOW -> sortedByBitrateAsc.first()
            AudioQuality.MEDIUM -> sortedByBitrateAsc[indexForFraction(sortedByBitrateAsc.size, 0.4)]
            AudioQuality.HIGH -> sortedByBitrateAsc[indexForFraction(sortedByBitrateAsc.size, 0.75)]
        }
    }

    private fun indexForFraction(size: Int, fraction: Double): Int =
        (size * fraction).toInt().coerceIn(0, size - 1)

    /**
     * URL HLS (lista maestra .m3u8) de una transmisión en directo. Las transmisiones en vivo
     * no tienen formatos de audio sueltos, solo este manifiesto. null si no es un directo.
     */
    suspend fun getLiveStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM
            val hls = info.hlsUrl?.takeIf { it.isNotBlank() }
            Log.d(TAG, "NewPipe live($videoId): tipo=${info.streamType}, hls=${hls != null}")
            hls?.takeIf { isLive || info.audioStreams.isEmpty() }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo directo con NewPipe", e)
            null
        }
    }

    /** Datos básicos de un vídeo / directo a partir de su ID (para enlaces pegados en el buscador). */
    suspend fun getVideoAsSong(videoId: String): Song? = withContext(Dispatchers.IO) {
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            val live = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM
            Song(
                id = videoId,
                title = info.name,
                artist = info.uploaderName.orEmpty().ifBlank { if (live) "En directo" else "YouTube" },
                durationSeconds = if (live) 0 else info.duration.toInt(),
                thumbnailUrl = info.thumbnails.maxByOrNull { it.height }?.url.orEmpty(),
                videoId = videoId,
                isLive = live,
            )
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo leer el enlace $videoId", e)
            null
        }
    }

    suspend fun getStreamInfo(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        try {
            val url = "https://music.youtube.com/watch?v=$videoId"
            StreamInfo.getInfo(ServiceList.YouTube, url)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo info con NewPipe", e)
            null
        }
    }

    suspend fun searchMusic(query: String): List<Song> = withContext(Dispatchers.IO) {
        try {
            val searchExtractor = ServiceList.YouTube.getSearchExtractor(query)
            searchExtractor.fetchPage()

            val songs = mutableListOf<Song>()
            searchExtractor.initialPage.items.forEach { item ->
                if (item is org.schabi.newpipe.extractor.stream.StreamInfoItem) {
                    songs.add(
                        Song(
                            id = item.url.substringAfter("v="),
                            title = item.name,
                            artist = item.uploaderName,
                            durationSeconds = item.duration.toInt(),
                            thumbnailUrl = item.thumbnails.maxByOrNull { it.height }?.url ?: "",
                            videoId = item.url.substringAfter("v=")
                        )
                    )
                }
            }
            songs
        } catch (e: Exception) {
            Log.e(TAG, "Error búsqueda NewPipe", e)
            emptyList()
        }
    }
}
