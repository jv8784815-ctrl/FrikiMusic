/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class CacheSizeOption(val bytes: Long) {
    MB_128(128L * 1024 * 1024),
    MB_256(256L * 1024 * 1024),
    MB_512(512L * 1024 * 1024),
    GB_1(1024L * 1024 * 1024),
    GB_2(2L * 1024 * 1024 * 1024),
    GB_4(4L * 1024 * 1024 * 1024),
    UNLIMITED(Long.MAX_VALUE);

    val label: String
        get() = when (this) {
            MB_128 -> "128 MB"
            MB_256 -> "256 MB"
            MB_512 -> "512 MB"
            GB_1 -> "1 GB"
            GB_2 -> "2 GB"
            GB_4 -> "4 GB"
            UNLIMITED -> "Ilimitado"
        }

    companion object {

        fun fromBytes(bytes: Long): CacheSizeOption =
            entries.firstOrNull { it.bytes == bytes }
                ?: entries.minByOrNull { kotlin.math.abs(it.bytes - bytes) } ?: GB_1
    }
}

@Singleton
class StorageSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun songCacheMaxBytes(): Long = preferences.getLong(KEY_SONG_CACHE_MAX, DEFAULT_SONG_CACHE_BYTES)

    fun setSongCacheMaxBytes(bytes: Long) {
        preferences.edit().putLong(KEY_SONG_CACHE_MAX, bytes).apply()
    }

    fun imageCacheMaxBytes(): Long = preferences.getLong(KEY_IMAGE_CACHE_MAX, DEFAULT_IMAGE_CACHE_BYTES)

    fun setImageCacheMaxBytes(bytes: Long) {
        preferences.edit().putLong(KEY_IMAGE_CACHE_MAX, bytes).apply()
    }

    fun smartCutterEnabled(): Boolean = preferences.getBoolean(KEY_SMART_CUTTER, false)

    fun setSmartCutterEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SMART_CUTTER, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "storage_settings"
        private const val KEY_SONG_CACHE_MAX = "song_cache_max_bytes"
        private const val KEY_IMAGE_CACHE_MAX = "image_cache_max_bytes"
        private const val KEY_SMART_CUTTER = "smart_cutter_enabled"

        const val DEFAULT_SONG_CACHE_BYTES = 1024L * 1024 * 1024

        const val DEFAULT_IMAGE_CACHE_BYTES = 512L * 1024 * 1024

        fun readImageCacheMaxBytes(context: Context): Long =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_IMAGE_CACHE_MAX, DEFAULT_IMAGE_CACHE_BYTES)
    }
}
