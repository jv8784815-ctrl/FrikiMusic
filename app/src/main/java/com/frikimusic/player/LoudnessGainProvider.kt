/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoudnessGainProvider @Inject constructor(
    private val repository: LoudnessRepository,
) {

    fun cachedGainDb(videoId: String): Double? = repository.get(videoId)

    suspend fun resolveGainDb(videoId: String, streamUrl: String): Double = withContext(Dispatchers.IO) {
        val measuredLufs = LoudnessAnalyzer.measureIntegratedLufs(streamUrl) ?: return@withContext 0.0
        val gainDb = (TARGET_LUFS - measuredLufs).coerceIn(-MAX_ADJUST_DB, MAX_ADJUST_DB)
        repository.put(videoId, gainDb)
        gainDb
    }

    companion object {

        const val TARGET_LUFS = -14.0

        const val MAX_ADJUST_DB = 12.0
    }
}
