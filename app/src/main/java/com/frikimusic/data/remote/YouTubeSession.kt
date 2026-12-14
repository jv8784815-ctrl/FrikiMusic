/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

data class YouTubeSession(
    val cookie: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val poToken: String? = null
) {
    val isAuthenticated: Boolean
        get() = cookie.split(';').any { it.trim().startsWith("SAPISID=") }

    fun normalized() = copy(
        cookie = cookie.trim(),
        visitorData = visitorData.clean(),
        dataSyncId = dataSyncId.clean()?.let { value ->
            when {
                "||" !in value -> value
                value.endsWith("||") -> value.substringBefore("||")
                else -> value.substringAfter("||")
            }
        },
        poToken = poToken.clean()
    )
}

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
