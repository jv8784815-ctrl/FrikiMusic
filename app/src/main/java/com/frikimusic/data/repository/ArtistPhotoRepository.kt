/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtistPhotoRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val musicRepository: MusicRepository,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val photoDirectory = File(context.filesDir, "artist-photos")
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(2))
    private val mutex = Mutex()
    private val inFlight = mutableMapOf<String, Deferred<String?>>()
    private val pendingPhotoNames = ConcurrentHashMap<String, String>()
    private val cacheLock = Any()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val cache = loadCache()
    private val _photos = MutableStateFlow(cache.toMap())
    val photos: StateFlow<Map<String, String>> = _photos.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = retryPendingPhotos()

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) retryPendingPhotos()
        }
    }

    init {
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
    }

    fun cachedPhoto(name: String): String? {
        val key = normalize(name)
        val value = synchronized(cacheLock) { cache[key] } ?: return null
        val file = value.localFileOrNull()
        if (file?.isFile == true) return value

        val photos = synchronized(cacheLock) {
            cache.remove(key)
            cache.toMap()
        }
        preferences.edit().remove(key).apply()
        _photos.value = photos
        return null
    }

    fun ensurePhoto(name: String) {
        val key = normalize(name)
        if (key.isBlank() || cachedPhoto(name) != null) return
        pendingPhotoNames[key] = name
        if (!hasValidatedInternet()) return
        scope.launch {
            val deferred = mutex.withLock {
                inFlight[key] ?: scope.async { resolvePhoto(name, key) }.also { inFlight[key] = it }
            }
            val photo = try {
                deferred.await()
            } finally {
                mutex.withLock { inFlight.remove(key, deferred) }
            }
            photo?.takeIf(String::isNotBlank)?.let {
                pendingPhotoNames.remove(key)
                storePhoto(key, it)
            }
        }
    }

    private fun retryPendingPhotos() {
        if (!hasValidatedInternet()) return
        pendingPhotoNames.values.toList().forEach(::ensurePhoto)
    }

    private fun hasValidatedInternet(): Boolean {
        val manager = connectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun loadCache(): LinkedHashMap<String, String> {
        val valid = LinkedHashMap<String, String>()
        val staleKeys = mutableListOf<String>()
        preferences.all.forEach { (key, rawValue) ->
            val value = rawValue as? String
            val file = value?.localFileOrNull()
            if (value != null && file?.isFile == true) {
                valid[key] = Uri.fromFile(file).toString()
            } else {
                staleKeys += key
            }
        }
        if (staleKeys.isNotEmpty()) {
            preferences.edit().apply { staleKeys.forEach(::remove) }.apply()
        }
        return valid
    }

    private suspend fun resolvePhoto(name: String, key: String): String? {
        return try {
            val imageUrl = musicRepository.artistProfileImage(name)
                ?.trim()
                ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?: return null
            downloadPhoto(key, imageUrl)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadPhoto(key: String, url: String): String? = runCatching {
        photoDirectory.mkdirs()
        val baseName = key.toByteArray(Charsets.UTF_8).sha256()
        client.newCall(
            Request.Builder()
                .url(url)
                .header("User-Agent", "FrikiMusic/1.0")
                .header("Accept", "image/*")
                .build()
        ).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body ?: return@use null
            val contentType = body.contentType()
            if (contentType != null && contentType.type != "image") return@use null

            val extension = when (contentType?.subtype?.lowercase()) {
                "jpeg", "jpg" -> "jpg"
                "png" -> "png"
                "webp" -> "webp"
                "gif" -> "gif"
                "avif" -> "avif"
                else -> "img"
            }
            val target = File(photoDirectory, "$baseName.$extension")
            val temporary = File(photoDirectory, "$baseName.part")
            try {
                body.byteStream().use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_PHOTO_BYTES) error("La foto de artista supera el tamaño permitido")
                            output.write(buffer, 0, count)
                        }
                    }
                }
                if (temporary.length() == 0L) return@use null
                if (target.exists()) target.delete()
                if (!temporary.renameTo(target)) {
                    temporary.copyTo(target, overwrite = true)
                    temporary.delete()
                }
                Uri.fromFile(target).toString()
            } finally {
                temporary.delete()
            }
        }
    }.getOrNull()

    private fun storePhoto(key: String, value: String) {
        val photos = synchronized(cacheLock) {
            cache[key] = value
            cache.toMap()
        }
        preferences.edit().putString(key, value).apply()
        _photos.value = photos
    }

    private fun normalize(name: String) = name.trim().lowercase()

    private fun String.localFileOrNull(): File? {
        val uri = Uri.parse(this)
        return when (uri.scheme) {
            "file" -> uri.path?.let(::File)
            null -> File(this)
            else -> null
        }
    }

    private fun ByteArray.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(this)
        .joinToString("") { byte -> "%02x".format(byte) }

    private companion object {
        const val PREFS_NAME = "artist_photo_cache_youtube_music"
        const val MAX_PHOTO_BYTES = 20L * 1024L * 1024L
    }
}
