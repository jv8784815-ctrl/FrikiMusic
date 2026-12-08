package com.frikimusic.ytengine.innertube.utils

import com.frikimusic.ytengine.innertube.models.WatchEndpoint
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object YouTubeUrlParser {
    sealed class ParsedUrl {
        abstract val id: String

        data class Video(override val id: String) : ParsedUrl()

        data class Artist(override val id: String) : ParsedUrl()
    }

    private val linkCandidate = Regex(
        """(?i)(?:https?://)?(?:(?:www|m|music)\.)?(?:youtube\.com|youtu\.be)(?:/[^\s<>]*)?""",
    )
    private val videoKey = Regex("^[A-Za-z0-9_-]{11}$")
    private val playlistBrowseId = Regex("^MPRE[A-Za-z0-9_-]+$")

    fun isYouTubeUrl(text: String): Boolean = parse(text) != null

    fun parse(url: String): ParsedUrl? {
        val source = url.trim().trimEnd('.', ',', ')', ']', '}', '!', '?')
        if (source.isEmpty()) return null
        val candidate = linkCandidate.find(source)?.value ?: source
        val normalized = if (candidate.startsWith("http://", true) || candidate.startsWith("https://", true)) {
            candidate
        } else {
            "https://$candidate"
        }
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val segments = uri.path.orEmpty().split('/').filter(String::isNotEmpty)

        videoId(host, segments, uri.rawQuery)?.let { return ParsedUrl.Video(it) }
        artistId(host, segments)?.let { return ParsedUrl.Artist(it) }
        return null
    }

    fun extractVideoId(url: String): String? = (parse(url) as? ParsedUrl.Video)?.id

    fun createWatchEndpoint(url: String): WatchEndpoint? =
        extractVideoId(url)?.let { videoId -> WatchEndpoint(videoId = videoId) }

    private fun videoId(host: String, path: List<String>, query: String?): String? {
        val fromShortDomain = if (host == "youtu.be") path.firstOrNull() else null
        val fromQuery = if (host.endsWith("youtube.com")) query?.valueOf("v") else null
        val fromPath = if (host.endsWith("youtube.com")) {
            when (path.firstOrNull()) {
                "shorts", "embed", "live", "v" -> path.getOrNull(1)
                else -> null
            }
        } else {
            null
        }
        return sequenceOf(fromQuery, fromShortDomain, fromPath).firstOrNull { it != null && videoKey.matches(it) }
    }

    private fun artistId(host: String, path: List<String>): String? {
        if (host != "music.youtube.com") return null
        val route = path.firstOrNull() ?: return null
        val identifier = path.getOrNull(1) ?: return null
        return when (route) {
            "channel" -> identifier.takeIf { it.isNotBlank() }
            "browse" -> identifier.takeIf(playlistBrowseId::matches)
            else -> null
        }
    }

    private fun String.valueOf(name: String): String? =
        split('&')
            .firstNotNullOfOrNull { pair ->
                val delimiter = pair.indexOf('=')
                if (delimiter < 0) return@firstNotNullOfOrNull null
                val key = decodeQueryPart(pair.substring(0, delimiter))
                if (key != name) return@firstNotNullOfOrNull null
                decodeQueryPart(pair.substring(delimiter + 1))
            }

    private fun decodeQueryPart(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8) }.getOrDefault(value)
}
