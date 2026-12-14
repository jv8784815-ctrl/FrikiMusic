/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.share

import android.content.Intent
import com.frikimusic.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object ShareLinkInbox {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending

    private val CODE = Regex("^[a-z0-9]{6,32}$")

    fun offer(intent: Intent?) {
        val data = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        if (BuildConfig.SHARE_HOST.isBlank() || !data.host.equals(BuildConfig.SHARE_HOST, ignoreCase = true)) return
        val segments = data.pathSegments
        if (segments.size < 2 || segments[0] != "p") return
        val code = segments[1].lowercase()
        if (CODE.matches(code)) _pending.value = code
    }

    fun consume() {
        _pending.value = null
    }
}
