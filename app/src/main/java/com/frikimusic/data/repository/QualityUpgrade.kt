/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.audio.AudioQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class UpgradeCandidate(
    val url: String,
    val mimeType: String?,
    val durationSec: Int?,
    val kbps: Int?,
    val lossless: Boolean,
) {
    val isManifest: Boolean
        get() = mimeType?.startsWith("application/") == true
}

object QualityUpgrade {
    const val FAST_BUDGET_MS = 1_500L
    const val LOOKUP_TIMEOUT_MS = 40_000L
    const val QUALITY_WAIT_MS = 4_000L
    const val READY_WAIT_MS = 8_000L
    const val SWAP_WINDOW_MS = 30_000L
    const val MIN_REMAINING_MS = 20_000L
    const val MIN_GAIN_KBPS = 96
    const val DRIFT_SEC = 3

    private const val PENDING_TTL_MS = 10 * 60 * 1000L
    private const val MAX_PENDING = 16

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class Pending(val lookup: Deferred<UpgradeCandidate?>, val createdAt: Long)

    private val pending = ConcurrentHashMap<String, Pending>()
    private val blocked = ConcurrentHashMap.newKeySet<String>()

    fun register(videoId: String, lookup: Deferred<UpgradeCandidate?>) {
        if (videoId in blocked) {
            lookup.cancel()
            return
        }
        prune()
        pending.put(videoId, Pending(lookup, System.currentTimeMillis()))?.lookup?.cancel()
    }

    fun take(videoId: String): Deferred<UpgradeCandidate?>? {
        val entry = pending.remove(videoId) ?: return null
        if (System.currentTimeMillis() - entry.createdAt > PENDING_TTL_MS) {
            entry.lookup.cancel()
            return null
        }
        return entry.lookup
    }

    fun block(videoId: String) {
        blocked.add(videoId)
        pending.remove(videoId)?.lookup?.cancel()
    }

    private fun prune() {
        val now = System.currentTimeMillis()
        pending.entries.removeAll { (_, entry) ->
            val expired = now - entry.createdAt > PENDING_TTL_MS
            if (expired) entry.lookup.cancel()
            expired
        }
        while (pending.size >= MAX_PENDING) {
            val oldest = pending.entries.minByOrNull { it.value.createdAt } ?: break
            pending.remove(oldest.key)?.lookup?.cancel()
        }
    }

    fun isWorthSwapping(candidate: UpgradeCandidate, playing: AudioQuality?): Boolean {
        if (playing?.lossless == true) return false
        if (candidate.lossless) return true
        val offered = candidate.kbps ?: return true
        val current = playing?.bitrateKbps ?: return false
        return offered - current >= MIN_GAIN_KBPS
    }

    fun durationAgrees(candidateSec: Int?, referenceSec: Int?): Boolean {
        if (candidateSec == null || candidateSec <= 0) return true
        if (referenceSec == null || referenceSec <= 0) return true
        return abs(candidateSec - referenceSec) <= DRIFT_SEC
    }
}
