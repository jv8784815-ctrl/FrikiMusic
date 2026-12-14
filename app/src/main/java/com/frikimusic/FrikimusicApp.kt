/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import com.frikimusic.canvas.StartCanvasPolicyUseCase
import com.frikimusic.data.repository.DeviceLibraryRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.StorageSettingsStore
import com.frikimusic.player.DiscordPresenceManager
import com.frikimusic.util.MemoryProfile
import com.frikimusic.ytplayback.YTPlayback
import com.frikimusic.ytplayback.YtEngineSession
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class FrikimusicApp : Application(), SingletonImageLoader.Factory {

    @Inject lateinit var discordPresenceManagerProvider: Provider<DiscordPresenceManager>
    @Inject lateinit var startCanvasPolicy: StartCanvasPolicyUseCase
    @Inject lateinit var deviceLibraryProvider: Provider<DeviceLibraryRepository>
    @Inject lateinit var musicRepositoryProvider: Provider<MusicRepository>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        com.frikimusic.util.CrashReporter.install(this)
        com.frikimusic.util.CrashReporter.recoverFromUncleanSocialExit(this)
        super.onCreate()
        MemoryProfile.init(this)
         
         
        if (getSharedPreferences(DISCORD_PREFERENCES, MODE_PRIVATE)
                .getBoolean(DISCORD_ENABLED_KEY, false)
        ) {
            discordPresenceManagerProvider.get()
        }
        startCanvasPolicy.start(applicationScope)
        YtEngineSession.initialize(this)
        applicationScope.launch {
            runCatching { musicRepositoryProvider.get().prepareForSearch() }
        }
        applicationScope.launch {
            delay(8_000L)
            deviceLibraryProvider.get().syncMissingLyrics()
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        MemoryProfile.init(this)
        val maxBytes = StorageSettingsStore.readImageCacheMaxBytes(this)
        return ImageLoader.Builder(context)
            .apply {
                 
                 
                if (MemoryProfile.isLow) {
                    memoryCache {
                        MemoryCache.Builder()
                            .maxSizeBytes(MemoryProfile.imageMemoryCacheBytes())
                            .build()
                    }
                }
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve(IMAGE_CACHE_DIR_NAME).toOkioPath())
                    .maxSizeBytes(maxBytes)
                    .build()
            }
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
         
         
         
        if (level == 15 || level >= 40) {
            YTPlayback.releaseMemory()
        }
    }

    companion object {

        const val IMAGE_CACHE_DIR_NAME = "image_cache"

        private const val DISCORD_PREFERENCES = "discord_presence"
        private const val DISCORD_ENABLED_KEY = "presence_enabled"
    }
}
