/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

import com.google.gson.JsonObject

data class SearchRequest(
    val context: ClientContext,
    val query: String,
    val params: String = "Eg-KAQwIARAAGAAgACgAMABqChAEEAMQCRAFEAo%3D"
)

data class PlayerRequest(
    val context: ClientContext,
    val videoId: String,
    val playlistId: String? = null,
    val playbackContext: PlaybackContext = PlaybackContext()
) {
    data class PlaybackContext(
        val contentPlaybackContext: ContentPlaybackContext = ContentPlaybackContext()
    ) {
        data class ContentPlaybackContext(
            val html5Preference: String = "HTML5_PREF_WANTS"
        )
    }
}

data class BrowseRequest(
    val context: ClientContext,
    val browseId: String,
)

data class ClientContext(
    val client: Client,
    val user: User = User(),
    val request: Request = Request(),
    val thirdParty: ThirdParty? = null
) {
    data class Client(
        val clientName: String = "WEB_REMIX",
        val clientVersion: String = "1.20260818.08.00",
        val hl: String = "es",
        val gl: String = "US",
        val utcOffsetMinutes: Int = 0,
        val visitorData: String = "",
        val musicAppInfo: MusicAppInfo? = null,
        val osVersion: String? = null,
        val platform: String? = null
    ) {
        data class MusicAppInfo(
            val musicActivityMasterSwitch: String = "MUSIC_ACTIVITY_MASTER_SWITCH_INDETERMINATE",
            val musicLocationMasterSwitch: String = "MUSIC_LOCATION_MASTER_SWITCH_INDETERMINATE"
        )
    }

    data class User(
        val lockedSafetyMode: Boolean = false
    )

    data class Request(
        val useSsl: Boolean = true,
        val internalExperimentFlags: List<Any> = emptyList(),
        val consistencyTokenJars: List<Any> = emptyList()
    )

    data class ThirdParty(
        val embedUrl: String
    )
}

data class InnerTubeSearchResponse(
    val contents: JsonObject?,
    val responseContext: JsonObject?
)

data class InnerTubePlayerResponse(
    val videoDetails: JsonObject?,
    val streamingData: JsonObject?,
    val playabilityStatus: JsonObject?
)
