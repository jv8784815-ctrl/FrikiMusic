/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.wallpaper

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.frikimusic.canvas.CanvasSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class WallpaperVideo(
    val uri: String,
    val mimeType: String?,
    val source: CanvasSource?,
)

object CanvasWallpaperController {
    private const val PREFS = "canvas_wallpaper"
    private const val KEY_URI = "video_uri"
    private const val KEY_MIME = "video_mime"
    private const val KEY_SOURCE = "video_source"
    private const val KEY_ENABLED = "enabled"
    private const val FILE_PREFIX = "wallpaper_"
    const val ACTION_UPDATE = "com.frikimusic.UPDATE_CANVAS_WALLPAPER"

    private val enabledState = MutableStateFlow(false)
    private val statusState = MutableStateFlow("")
    private var initialized = false

    val status: StateFlow<String> = statusState.asStateFlow()

    fun setStatus(text: String) {
        statusState.value = text
    }

    @Synchronized
    fun enabled(context: Context): StateFlow<Boolean> {
        if (!initialized) {
            enabledState.value = prefs(context).getBoolean(KEY_ENABLED, false)
            initialized = true
        }
        return enabledState.asStateFlow()
    }

    @Synchronized
    fun setEnabled(context: Context, value: Boolean) {
        initialized = true
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
        enabledState.value = value
    }

    fun updateLocal(context: Context, source: File): Boolean {
        if (!source.isFile || source.length() <= 0L) return false
        val directory = context.filesDir
        val destination = File(directory, FILE_PREFIX + source.name)
        if (!destination.isFile || destination.length() != source.length()) {
            val temporary = File(directory, destination.name + ".tmp")
            source.copyTo(temporary, overwrite = true)
            if (!temporary.renameTo(destination)) {
                temporary.delete()
                return false
            }
        }
        directory.listFiles { file -> file.name.startsWith(FILE_PREFIX) && file.name != destination.name }
            ?.forEach { it.delete() }
        publish(context, "file://" + destination.absolutePath, "video/mp4", null)
        return true
    }

    fun updateRemote(context: Context, url: String, mimeType: String?, source: CanvasSource) {
        context.filesDir.listFiles { file -> file.name.startsWith(FILE_PREFIX) }?.forEach { it.delete() }
        publish(context, url, mimeType, source)
    }

    private fun publish(context: Context, uri: String, mimeType: String?, source: CanvasSource?) {
        val preferences = prefs(context)
        val unchanged = preferences.getString(KEY_URI, null) == uri
        preferences.edit()
            .putString(KEY_URI, uri)
            .putString(KEY_MIME, mimeType)
            .putString(KEY_SOURCE, source?.name)
            .apply()
        if (!unchanged) {
            context.sendBroadcast(Intent(ACTION_UPDATE).setPackage(context.packageName))
        }
    }

    fun currentVideo(context: Context): WallpaperVideo? {
        val preferences = prefs(context)
        val uri = preferences.getString(KEY_URI, null)?.takeIf { it.isNotBlank() } ?: return null
        if (uri.startsWith("file://") && !File(uri.removePrefix("file://")).isFile) return null
        val source = preferences.getString(KEY_SOURCE, null)
            ?.let { name -> CanvasSource.entries.firstOrNull { it.name == name } }
        return WallpaperVideo(uri, preferences.getString(KEY_MIME, null), source)
    }

    fun hasVideo(context: Context): Boolean = currentVideo(context) != null

    fun isActive(context: Context): Boolean = runCatching {
        WallpaperManager.getInstance(context).wallpaperInfo?.component?.className ==
            CanvasWallpaperService::class.java.name
    }.getOrDefault(false)

    fun activate(context: Context): Boolean {
        val component = ComponentName(context, CanvasWallpaperService::class.java)
        val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(direct)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(
                    Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
