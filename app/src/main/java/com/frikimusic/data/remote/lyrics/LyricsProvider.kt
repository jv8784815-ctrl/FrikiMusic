/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult

 







interface LyricsProvider {
     
    val id: LyricsProviderId

     
    val name: String
        get() = id.displayName

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String? = null,
        album: String? = null,
    ): Result<LyricsResult>
}
