/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CanvasSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val spotifyCanvas: SpotifyCanvasRepository,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val connectivityManager = context.getSystemService<ConnectivityManager>()
    private val state = MutableStateFlow(readConfiguration())

    val spotifyConnected = spotifyCanvas.connected

    val configuration: Flow<CanvasConfiguration> = state

    val connectivity: Flow<CanvasConnectivity> = callbackFlow {
        val manager = connectivityManager
        if (manager == null) {
            trySend(CanvasConnectivity())
            close()
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentConnectivity())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.toCanvasConnectivity())
            }

            override fun onLost(network: Network) {
                trySend(CanvasConnectivity())
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        trySend(currentConnectivity())
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    fun currentConnectivity(): CanvasConnectivity {
        val manager = connectivityManager ?: return CanvasConnectivity()
        val network = manager.activeNetwork ?: return CanvasConnectivity()
        return manager.getNetworkCapabilities(network)?.toCanvasConnectivity() ?: CanvasConnectivity()
    }

    suspend fun setEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply()
        state.value = state.value.copy(enabled = enabled)
    }

    suspend fun setSource(source: CanvasSource) {
        preferences.edit().putString(KEY_SOURCE, source.name).apply()
        state.value = state.value.copy(source = source)
    }

    suspend fun setWifiOnly(wifiOnly: Boolean) {
        preferences.edit().putBoolean(KEY_WIFI_ONLY, wifiOnly).apply()
        state.value = state.value.copy(wifiOnly = wifiOnly)
    }

    suspend fun setCacheLimit(limitMb: Int) {
        preferences.edit().putInt(KEY_CACHE_LIMIT, limitMb).apply()
        state.value = state.value.copy(cacheLimitMb = limitMb.coerceAtLeast(-1))
    }

    suspend fun initializeCache() = withContext(Dispatchers.IO) {
        CanvasArtworkPlaybackCache.init(context, configuration.first().cacheLimitMb)
    }

    suspend fun applyCacheLimit(limitMb: Int) = withContext(Dispatchers.IO) {
        CanvasArtworkPlaybackCache.setMaxSize(limitMb)
    }

    fun cancelDownloads() = CanvasArtworkPlaybackCache.cancelDownloads()

    suspend fun cacheBytes(): Long = withContext(Dispatchers.IO) {
        CanvasArtworkPlaybackCache.byteSize()
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        if (!CanvasArtworkPlaybackCache.clearAndPersist()) throw IOException("Canvas cache could not be cleared")
    }

    suspend fun isHealthy(source: CanvasSource): Boolean = withContext(Dispatchers.IO) {
        when (source) {
            CanvasSource.BETTER_LYRICS -> BetterLyricsCanvas.isHealthy()
            CanvasSource.APPLE_MUSIC -> AppleMusicProvider.isHealthy()
            CanvasSource.TIDAL -> TidalCanvasProvider.isHealthy()
            CanvasSource.SPOTIFY -> spotifyCanvas.isHealthy()
            CanvasSource.ALL -> error("Health checks require one provider")
        }
    }

    private fun readConfiguration(): CanvasConfiguration = CanvasConfiguration(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        source = CanvasSource.fromPreference(preferences.getString(KEY_SOURCE, null)),
        wifiOnly = preferences.getBoolean(KEY_WIFI_ONLY, false),
        cacheLimitMb = preferences.getInt(KEY_CACHE_LIMIT, 256).coerceAtLeast(-1),
        lowDataMode = false,
    )

    private companion object {
        const val PREFERENCES = "canvas_settings"
        const val KEY_ENABLED = "canvas_enabled"
        const val KEY_SOURCE = "canvas_source"
        const val KEY_WIFI_ONLY = "canvas_wifi_only"
        const val KEY_CACHE_LIMIT = "canvas_cache_limit_mb"
    }
}

private fun NetworkCapabilities.toCanvasConnectivity(): CanvasConnectivity = CanvasConnectivity(
    online = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
    wifi = hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
    metered = !hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
        hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
)
