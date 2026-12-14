/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.net.Uri
import com.frikimusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

 















object CustomArtworkStore {
    private const val PREFS_NAME = "custom_artwork"
    private const val FOLDER_NAME = "custom_artwork"

    @Volatile
    private var initialized = false

    private val cache = mutableMapOf<String, String>()

    private val _artwork = MutableStateFlow<Map<String, String>>(emptyMap())

     
    val artwork: StateFlow<Map<String, String>> = _artwork.asStateFlow()

    @Synchronized
    private fun ensureInit(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.all.forEach { (songId, value) ->
            (value as? String)
                ?.takeIf { it.isNotBlank() && File(it).exists() }
                ?.let { cache[songId] = it }
        }
        _artwork.value = cache.toMap()
        initialized = true
    }

     
    fun pathFor(context: Context, songId: String): String? {
        ensureInit(context)
        return cache[songId]
    }

     
    fun resolve(context: Context, song: Song): String =
        pathFor(context, song.id) ?: song.thumbnailUrl

    fun hasCustomArtwork(context: Context, songId: String): Boolean = pathFor(context, songId) != null

    fun isAnimatedPath(path: String?): Boolean {
        val extension = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return extension == "gif" || extension == "webp"
    }

     





    suspend fun setCustomArtwork(context: Context, songId: String, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val app = context.applicationContext
                ensureInit(app)
                val folder = File(app.filesDir, FOLDER_NAME).apply { mkdirs() }
                val mimeType = app.contentResolver.getType(sourceUri).orEmpty()
                deleteFilesFor(folder, songId)

                val path = if (mimeType.startsWith("video")) {
                    val target = File(folder, "$songId.gif")
                    if (!VideoArtworkConverter.convert(app, sourceUri, target)) return@withContext null
                    target.absolutePath
                } else {
                    val extension = resolveExtension(mimeType)
                    val target = File(folder, "$songId.$extension")
                    val temporary = File(folder, "$songId.part")
                    app.contentResolver.openInputStream(sourceUri)?.use { input ->
                        temporary.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@withContext null
                    if (!temporary.renameTo(target)) {
                        temporary.copyTo(target, overwrite = true)
                        temporary.delete()
                    }
                    target.absolutePath
                }

                cache[songId] = path
                app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(songId, path).apply()
                _artwork.value = cache.toMap()
                path
            }.getOrNull()
        }

     
    fun clearCustomArtwork(context: Context, songId: String) {
        val app = context.applicationContext
        ensureInit(app)
        deleteFilesFor(File(app.filesDir, FOLDER_NAME), songId)
        cache.remove(songId)
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(songId).apply()
        _artwork.value = cache.toMap()
    }

    private fun deleteFilesFor(folder: File, songId: String) {
        folder.listFiles { file -> file.nameWithoutExtension == songId }?.forEach { it.delete() }
    }

    private fun resolveExtension(mimeType: String): String {
        return when {
            mimeType.contains("gif") -> "gif"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("png") -> "png"
            else -> "jpg"
        }
    }
}
