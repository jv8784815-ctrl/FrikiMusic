/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.repository.LyricsProviderSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

 




















@Singleton
class LyricsProviderManager @Inject constructor(
    lrcRed: LrcRedProvider,
    biniLyrics: BiniLyricsProvider,
    betterLyrics: BetterLyricsProvider,
    betterLyricsQq: BetterLyricsQqProvider,
    megalobiz: MegalobizProvider,
    paxsenixMusixmatch: PaxsenixMusixmatchProvider,
    paxsenixAppleMusic: PaxsenixAppleMusicProvider,
    paxsenixSpotify: PaxsenixSpotifyProvider,
    paxsenixNetease: PaxsenixNeteaseProvider,
    paxsenixYouTube: PaxsenixYouTubeProvider,
    paxsenix: PaxsenixProvider,
    youLyPlus: YouLyPlusProvider,
    kuGou: KuGouProvider,
    lrcLib: LrcLibProvider,
    simpMusic: SimpMusicProvider,
    unison: UnisonProvider,
    private val settings: LyricsProviderSettingsRepository,
    private val cache: LyricsResponseCache,
) {
    private val providersById: Map<LyricsProviderId, LyricsProvider> = listOf(
        lrcRed,
        biniLyrics,
        betterLyrics,
        betterLyricsQq,
        megalobiz,
        paxsenixMusixmatch,
        paxsenixAppleMusic,
        paxsenixSpotify,
        paxsenixNetease,
        paxsenixYouTube,
        paxsenix,
        youLyPlus,
        kuGou,
        lrcLib,
        simpMusic,
        unison,
    ).associateBy { it.id }

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int = 0,
        videoId: String? = null,
        album: String? = null,
    ): LyricsResult? {
        val cacheKey = cache.key(title, artist, videoId, album)
        cache.get(cacheKey)?.let {
            LyricsLog.d(TAG, "Letras servidas desde caché para \"$title\"")
            return it
        }

        val orderedEnabled = settings.enabledProvidersOrdered.value
        if (orderedEnabled.isEmpty()) {
             
            LyricsLog.w(TAG, "No hay proveedores de letras activos")
            return null
        }

        val providers = orderedEnabled.mapNotNull { providersById[it] }
        val result = LyricsProviderCoordinator.resolve(providers, title, artist, durationSeconds, videoId, album)

         
         
        cache.put(cacheKey, result)
        return result
    }

    private companion object {
        const val TAG = "Frikimusic"
    }
}
