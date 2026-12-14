/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CanvasArtworkRepository @Inject constructor(
    private val spotifyCanvas: SpotifyCanvasRepository,
) {
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()
    val spotifyConnected = spotifyCanvas.connected

    suspend fun resolve(
        request: CanvasPlaybackRequest,
        policy: CanvasPolicy,
        forceRefresh: Boolean = false,
    ): CanvasArtwork? = withContext(Dispatchers.IO) {
        if (request.mediaId.isBlank()) return@withContext null

        if (!forceRefresh) findCachedArtwork(request, policy)?.let { return@withContext it }
        if (!policy.networkAllowed) return@withContext null

        CanvasNetworkAccess.check()
        val searchTerms = CanvasSearchCandidates.create(request)
        val artwork = findFromProviders(request, policy.configuration.source, searchTerms, forceRefresh)
            ?: return@withContext null

        CanvasNetworkAccess.check(artwork.source)
        val stored = if (forceRefresh) {
            CanvasArtworkPlaybackCache.replace(request.mediaId, artwork)
        } else {
            CanvasArtworkPlaybackCache.put(request.mediaId, artwork)
        }
        if (forceRefresh) changes.update { revision -> revision + 1L }
        stored
    }

    private fun findCachedArtwork(request: CanvasPlaybackRequest, policy: CanvasPolicy): CanvasArtwork? {
        val cached = CanvasArtworkPlaybackCache.get(request.mediaId, preferCachedOnly = true) ?: return null
        if (!policy.configuration.source.accepts(cached.source) || !cached.matches(request)) return null
        return if (policy.networkAllowed) cached else cached.copy(static = null)
    }

    private suspend fun findFromProviders(
        request: CanvasPlaybackRequest,
        selectedSource: CanvasSource,
        searchTerms: List<Pair<String, String>>,
        forceRefresh: Boolean,
    ): CanvasArtwork? {
        for (provider in providerPriority) {
            if (!selectedSource.accepts(provider)) continue
            if (request.requireVertical && provider == CanvasSource.TIDAL) continue

            val match = try {
                withTimeoutOrNull(provider.timeoutMillis) {
                    findProviderMatch(provider, request, searchTerms, forceRefresh)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                CanvasLog.w(failure, "Canvas lookup failed: %s", provider)
                null
            }
            if (match != null) return match
        }
        return null
    }

    private suspend fun findProviderMatch(
        provider: CanvasSource,
        request: CanvasPlaybackRequest,
        searchTerms: List<Pair<String, String>>,
        forceRefresh: Boolean,
    ): CanvasArtwork? {
        for ((title, artist) in searchTerms) {
            CanvasNetworkAccess.check(provider)
            val candidate = when (provider) {
                CanvasSource.BETTER_LYRICS, CanvasSource.APPLE_MUSIC -> BetterLyricsCanvas.getBySongArtist(
                    song = title,
                    artist = artist,
                    storefront = request.storefront,
                    source = provider,
                    requireVertical = request.requireVertical,
                    forceRefresh = forceRefresh,
                )
                CanvasSource.TIDAL -> TidalCanvasProvider.getBySongArtist(title, artist, request.storefront)
                CanvasSource.SPOTIFY -> spotifyCanvas.getBySongArtist(title, artist)
                CanvasSource.ALL -> null
            }
            candidate?.takeIf { it.matches(request) }?.let { return it }
        }
        return null
    }

    private fun CanvasArtwork.matches(request: CanvasPlaybackRequest): Boolean {
        if (!matchesSongIdentity(request.title, request.artist)) return false
        val animation = if (request.requireVertical) preferredVerticalAnimationUrl else preferredAnimationUrl
        return !animation.isNullOrBlank()
    }

    private val CanvasSource.timeoutMillis: Long
        get() = if (this == CanvasSource.SPOTIFY) 45_000L else 20_000L

    private companion object {
        val providerPriority = listOf(
            CanvasSource.BETTER_LYRICS,
            CanvasSource.APPLE_MUSIC,
            CanvasSource.TIDAL,
            CanvasSource.SPOTIFY,
        )
    }
}

private object CanvasSearchCandidates {
    private val squareNote = Regex("\\s*\\[[^]]*]")
    private val contributorNote = Regex("\\s*\\((?:feat\\.?|ft\\.?|featuring|with)\\b[^)]*\\)", RegexOption.IGNORE_CASE)
    private val productionNote = Regex(
        "\\s*\\((?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)[^)]*\\)",
        RegexOption.IGNORE_CASE,
    )
    private val trailingProduction = Regex(
        "\\s*-\\s*(?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)\\b.*$",
        RegexOption.IGNORE_CASE,
    )
    private val artistJoin = Regex(
        "(?:\\s*,\\s*|\\s*&\\s*|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
        RegexOption.IGNORE_CASE,
    )
    private val whitespace = Regex("\\s+")

    fun create(request: CanvasPlaybackRequest): List<Pair<String, String>> {
        val normalizedTitle = cleanTitle(request.title)
        val normalizedArtist = artistJoin.find(request.artist)?.let { request.artist.take(it.range.first) }
            .orElse(request.artist)
            .tidy()
        return linkedSetOf(
            normalizedTitle to normalizedArtist,
            request.title to normalizedArtist,
            normalizedTitle to request.artist,
            request.title to request.artist,
        ).filter { (title, artist) -> title.isNotBlank() && artist.isNotBlank() }
    }

    private fun cleanTitle(source: String): String =
        source.replace(squareNote, " ")
            .replace(contributorNote, " ")
            .replace(productionNote, " ")
            .replace(trailingProduction, " ")
            .tidy()
            .trim('-')
            .tidy()

    private fun String.tidy(): String = replace(whitespace, " ").trim()

    private fun String?.orElse(fallback: String): String = this ?: fallback
}
