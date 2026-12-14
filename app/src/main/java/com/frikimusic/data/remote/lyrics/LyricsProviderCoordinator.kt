/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

 





internal object LyricsProviderCoordinator {
    private const val TAG = "Frikimusic"
    private const val PROVIDER_TIMEOUT_MS = 20_000L
    private const val FALLBACK_SCAN_TIMEOUT_MS = 6_000L

     







    suspend fun resolve(
        providers: List<LyricsProvider>,
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): LyricsResult? {
        if (providers.isEmpty()) return null

        var synchronizedFallback: LyricsResult? = null
        var plainFallback: LyricsResult? = null

        for (provider in providers) {
            val hasFallback = synchronizedFallback != null || plainFallback != null
            if (hasFallback && !provider.id.supportsWordTiming) continue
            val timeoutMs = if (hasFallback) FALLBACK_SCAN_TIMEOUT_MS else PROVIDER_TIMEOUT_MS
            val providerResult = try {
                withTimeoutOrNull(timeoutMs) {
                    provider.getLyrics(title, artist, durationSeconds, videoId, album).getOrElse { error ->
                        LyricsLog.d(TAG, "${provider.name} falló de forma controlada: ${error.message}")
                        null
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                LyricsLog.d(TAG, "${provider.name} falló de forma controlada: ${error.message}")
                null
            }
            if (providerResult == null) {
                continue
            }
            if (!isUsable(providerResult)) continue

            if (hasWordTiming(providerResult)) {
                LyricsLog.d(TAG, "Letras palabra por palabra vía ${providerResult.source}")
                return providerResult
            }

            if (providerResult.syncedLyrics.orEmpty().any { it.text.isNotBlank() || it.words.isNotEmpty() }) {
                if (synchronizedFallback == null) synchronizedFallback = providerResult
            } else if (plainFallback == null) {
                plainFallback = providerResult
            }
        }

        val fallback = synchronizedFallback ?: plainFallback
        if (fallback != null) {
            val hasLines = fallback.syncedLyrics.orEmpty().any { it.text.isNotBlank() || it.words.isNotEmpty() }
            LyricsLog.d(TAG, if (hasLines) "Letras sincronizadas vía ${fallback.source}" else "Letras planas vía ${fallback.source}")
        } else {
            LyricsLog.w(TAG, "Todos los proveedores de letras activos fallaron o no encontraron nada para \"$title\"")
        }
        return fallback
    }

    private fun isUsable(result: LyricsResult): Boolean =
        !result.instrumental &&
            (result.syncedLyrics.orEmpty().any { it.text.isNotBlank() || it.words.isNotEmpty() } ||
                !result.plainLyrics.isNullOrBlank())

    private fun hasWordTiming(result: LyricsResult): Boolean =
        result.syncedLyrics?.any { it.words.isNotEmpty() } == true
}
