/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class CanvasSettingsUseCases @Inject constructor(
    private val repository: CanvasSettingsRepository,
) {
    val policy = CanvasNetworkAccess.policy
    val spotifyConnected = repository.spotifyConnected

    suspend fun setEnabled(enabled: Boolean) = repository.setEnabled(enabled)
    suspend fun setSource(source: CanvasSource) = repository.setSource(source)
    suspend fun setWifiOnly(wifiOnly: Boolean) = repository.setWifiOnly(wifiOnly)

    suspend fun setCacheLimit(limitMb: Int) {
        require(limitMb in CACHE_LIMITS)
        repository.setCacheLimit(limitMb)
        repository.applyCacheLimit(limitMb)
    }

    suspend fun cacheBytes(): Long = repository.cacheBytes()
    suspend fun clearCache() = repository.clearCache()

    fun pendingHealth(policy: CanvasPolicy, spotifyConnected: Boolean): CanvasHealthStatus =
        healthSnapshot(HEALTH_SOURCES.associateWith { source -> availability(policy, source, spotifyConnected) })

    suspend fun checkHealth(policy: CanvasPolicy, spotifyConnected: Boolean): CanvasHealthStatus = coroutineScope {
        val results = HEALTH_SOURCES.map { source ->
            async { source to checkOne(policy, source, spotifyConnected) }
        }.awaitAll().toMap()
        healthSnapshot(results)
    }

    private suspend fun checkOne(
        policy: CanvasPolicy,
        source: CanvasSource,
        spotifyConnected: Boolean,
    ): CanvasHealth {
        val state = availability(policy, source, spotifyConnected)
        if (state != CanvasHealth.CHECKING) return state

        return try {
            val success = withTimeoutOrNull(source.healthTimeoutMs) { repository.isHealthy(source) } == true
            if (success) CanvasHealth.AVAILABLE else CanvasHealth.UNAVAILABLE
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            CanvasLog.w(failure, "Canvas provider health check failed: %s", source)
            CanvasHealth.UNAVAILABLE
        }
    }

    private fun availability(
        policy: CanvasPolicy,
        source: CanvasSource,
        spotifyConnected: Boolean,
    ): CanvasHealth = when {
        !policy.ready -> CanvasHealth.NOT_CHECKED
        !policy.configuration.source.accepts(source) -> CanvasHealth.NOT_SELECTED
        !policy.configuration.enabled -> CanvasHealth.DISABLED
        source == CanvasSource.SPOTIFY && !spotifyConnected -> CanvasHealth.NOT_CONNECTED
        !policy.connectivity.online -> CanvasHealth.OFFLINE
        policy.configuration.wifiOnly && !policy.connectivity.wifi -> CanvasHealth.WIFI_REQUIRED
        policy.configuration.lowDataMode && policy.connectivity.metered -> CanvasHealth.LOW_DATA_MODE
        else -> CanvasHealth.CHECKING
    }

    private fun healthSnapshot(states: Map<CanvasSource, CanvasHealth>) = CanvasHealthStatus(
        betterLyrics = states.getValue(CanvasSource.BETTER_LYRICS),
        appleMusic = states.getValue(CanvasSource.APPLE_MUSIC),
        tidal = states.getValue(CanvasSource.TIDAL),
        spotify = states.getValue(CanvasSource.SPOTIFY),
    )

    private val CanvasSource.healthTimeoutMs: Long
        get() = if (this == CanvasSource.SPOTIFY) SPOTIFY_HEALTH_TIMEOUT_MS else PROVIDER_HEALTH_TIMEOUT_MS

    companion object {
        val CACHE_LIMITS = listOf(0, 64, 128, 256, 512, 1024, 2048, 4096, 8192, -1)

        private val HEALTH_SOURCES = listOf(
            CanvasSource.BETTER_LYRICS,
            CanvasSource.APPLE_MUSIC,
            CanvasSource.TIDAL,
            CanvasSource.SPOTIFY,
        )
        const val PROVIDER_HEALTH_TIMEOUT_MS = 20_000L
        const val SPOTIFY_HEALTH_TIMEOUT_MS = 45_000L
    }
}
