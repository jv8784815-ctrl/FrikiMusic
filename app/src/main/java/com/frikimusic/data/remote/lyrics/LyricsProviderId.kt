/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

 






enum class LyricsProviderId(
    val preferenceKey: String,
    val displayName: String,
    val supportsWordTiming: Boolean,
    val defaultEnabled: Boolean = true,
) {
    LRC_RED(
        preferenceKey = "LyricsProviderLrcRedEnabled",
        displayName = "lrc.red",
        supportsWordTiming = true,
    ),
    BINI_LYRICS(
        preferenceKey = "LyricsProviderBiniLyricsEnabled",
        displayName = "BiniLyrics",
        supportsWordTiming = true,
    ),
    BETTER_LYRICS(
        preferenceKey = "LyricsProviderBetterLyricsEnabled",
        displayName = "BetterLyrics",
        supportsWordTiming = true,
    ),
    BETTER_LYRICS_QQ(
        preferenceKey = "LyricsProviderBetterLyricsQqEnabled",
        displayName = "QQ Music · Portato",
        supportsWordTiming = true,
    ),
    MEGALOBIZ(
        preferenceKey = "LyricsProviderMegalobizEnabled",
        displayName = "Megalobiz",
        supportsWordTiming = false,
    ),
    PAXSENIX_MUSIXMATCH(
        preferenceKey = "LyricsProviderPaxsenixMusixmatchEnabled",
        displayName = "Musixmatch / Paxsenix",
        supportsWordTiming = true,
        defaultEnabled = false,
    ),
    PAXSENIX_APPLE_MUSIC(
        preferenceKey = "LyricsProviderPaxsenixAppleMusicEnabled",
        displayName = "Apple Music / Paxsenix",
        supportsWordTiming = true,
        defaultEnabled = false,
    ),
    PAXSENIX_SPOTIFY(
        preferenceKey = "LyricsProviderPaxsenixSpotifyEnabled",
        displayName = "Spotify / Paxsenix",
        supportsWordTiming = false,
        defaultEnabled = false,
    ),
    PAXSENIX_NETEASE(
        preferenceKey = "LyricsProviderPaxsenixNeteaseEnabled",
        displayName = "NetEase / Paxsenix",
        supportsWordTiming = false,
        defaultEnabled = false,
    ),
    PAXSENIX_YOUTUBE(
        preferenceKey = "LyricsProviderPaxsenixYouTubeEnabled",
        displayName = "YouTube / Paxsenix",
        supportsWordTiming = false,
        defaultEnabled = false,
    ),
    KUGOU(
        preferenceKey = "LyricsProviderKuGouEnabled",
        displayName = "KuGou",
        supportsWordTiming = false,
    ),
    LRCLIB(
        preferenceKey = "LyricsProviderLrcLibEnabled",
        displayName = "LRCLIB",
        supportsWordTiming = false,
    ),
    SIMPMUSIC(
        preferenceKey = "LyricsProviderSimpMusicEnabled",
        displayName = "SimpMusic",
        supportsWordTiming = false,
    ),
    UNISON(
        preferenceKey = "LyricsProviderUnisonEnabled",
        displayName = "Unison",
        supportsWordTiming = false,
    ),
    YOULY_PLUS(
        preferenceKey = "LyricsProviderYouLyPlusEnabled",
        displayName = "Karaoke por palabra",
        supportsWordTiming = true,
    ),
    PAXSENIX(
        preferenceKey = "LyricsProviderPaxsenixCombinedEnabled",
        displayName = "Paxsenix",
        supportsWordTiming = true,
    );

    companion object {
         
        val DEFAULT_PRIORITY: List<LyricsProviderId> = listOf(
            LRC_RED,
            BINI_LYRICS,
            YOULY_PLUS,
            BETTER_LYRICS,
            BETTER_LYRICS_QQ,
            SIMPMUSIC,
            LRCLIB,
            PAXSENIX,
            UNISON,
            KUGOU,
            MEGALOBIZ,
            PAXSENIX_MUSIXMATCH,
            PAXSENIX_APPLE_MUSIC,
            PAXSENIX_SPOTIFY,
            PAXSENIX_NETEASE,
            PAXSENIX_YOUTUBE,
        )

        fun fromPreferenceKey(key: String): LyricsProviderId? = entries.firstOrNull { it.preferenceKey == key }
    }
}
