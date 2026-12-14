/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */



package com.frikimusic.canvas

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import com.frikimusic.canvas.CanvasSource
import com.frikimusic.canvas.CanvasNetworkAccess
import com.frikimusic.canvas.matchesSongIdentity
import com.frikimusic.canvas.CanvasArtwork
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.Locale

object CanvasArtworkPlaybackCache {
    private const val DEFAULT_MAX_SIZE_MEGABYTES = 256
    private const val PERSIST_FILE = "canvas_artwork_cache.json"
    private const val PERSIST_DEBOUNCE_MS = 2_000L
    private const val CACHE_SIZE_BYTES_PER_MEGABYTE = 1024L * 1024L

    private val map = LinkedHashMap<String, CanvasCacheEntry>(DEFAULT_MAX_SIZE_MEGABYTES, 0.75f, true)
    private val cacheJobs = LinkedHashMap<String, Job>()
    private val pendingFiles = LinkedHashMap<String, Job>()
     
     
    private val cacheDownloadSlot = Semaphore(1)

    @Volatile private var maxSizeBytes = DEFAULT_MAX_SIZE_MEGABYTES.toLong() * CACHE_SIZE_BYTES_PER_MEGABYTE

    @Volatile private var cacheDirectory: File? = null

    @Volatile private var cacheFile: File? = null

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var persistJob: Job? = null

    @Synchronized
    fun init(context: Context, limitMb: Int = DEFAULT_MAX_SIZE_MEGABYTES) {
        maxSizeBytes = limitMb.toCanvasCacheLimitBytes()
        val directory = context.cacheDir.resolve("canvas_artwork")
        cacheDirectory = directory
        cacheFile = directory.resolve(PERSIST_FILE)
        loadFromDisk()
        if (maxSizeBytes == 0L) clear()
    }

    @Synchronized
    fun get(
        mediaId: String,
        preferCachedOnly: Boolean = false,
    ): CanvasArtwork? {
        if (maxSizeBytes == 0L || mediaId.isBlank()) return null
        val entry = map[mediaId] ?: return null
        val playable =
            entry.toPlayableArtwork(
                directory = cacheDirectory ?: return null,
                preferCachedOnly = preferCachedOnly,
            )
        if (playable == null) {
            map.remove(mediaId)
            schedulePersist()
            return null
        }
        map[mediaId] = entry.copy(lastAccessedAtMs = System.currentTimeMillis())
        schedulePersist()
        return playable
    }

    suspend fun put(
        mediaId: String,
        artwork: CanvasArtwork,
    ): CanvasArtwork =
        withContext(Dispatchers.IO) {
            if (maxSizeBytes == 0L || mediaId.isBlank()) return@withContext artwork
            val directory = cacheDirectory ?: return@withContext artwork
            directory.mkdirs()

            val current =
                synchronized(this@CanvasArtworkPlaybackCache) {
                    val existing = map[mediaId]
                    if (existing != null && (existing.artwork.source != artwork.source ||
                            !existing.artwork.matchesSongIdentity(artwork.name.orEmpty(), artwork.artist.orEmpty()))) {
                        remove(mediaId)
                    }
                    map[mediaId]?.toPlayableArtwork(
                        directory = directory,
                        preferCachedOnly = false,
                    )
                }
            val artworkToCache = current ?: artwork
            cacheArtworkInBackground(
                directory = directory,
                mediaId = mediaId,
                artwork = artworkToCache,
            )

            artworkToCache
        }

    suspend fun replace(
        mediaId: String,
        artwork: CanvasArtwork,
    ): CanvasArtwork =
        withContext(Dispatchers.IO) {
            if (maxSizeBytes == 0L || mediaId.isBlank()) return@withContext artwork
            val directory = cacheDirectory ?: return@withContext artwork
            directory.mkdirs()

            val now = System.currentTimeMillis()
            synchronized(this@CanvasArtworkPlaybackCache) {
                remove(mediaId)
                map[mediaId] =
                    CanvasCacheEntry(
                        mediaId = mediaId,
                        artwork = artwork,
                        regularFileName = null,
                        verticalFileName = null,
                        createdAtMs = now,
                        lastAccessedAtMs = now,
                    )
                schedulePersist()
            }
            cacheArtworkInBackground(
                directory = directory,
                mediaId = mediaId,
                artwork = artwork,
            )
            artwork
        }

    private fun cacheArtworkInBackground(
        directory: File,
        mediaId: String,
        artwork: CanvasArtwork,
    ) {
        synchronized(this@CanvasArtworkPlaybackCache) {
            val source = artwork.source ?: throw IOException("Canvas artwork has no provider identity")
            CanvasNetworkAccess.check(source)
            cacheJobs[mediaId]
                ?.takeIf { job -> job.isActive }
                ?.let { return }
            cacheJobs[mediaId] =
                persistScope.launch {
                    try {
                        cacheDownloadSlot.withPermit {
                            cacheArtworkVideos(
                                directory = directory,
                                mediaId = mediaId,
                                artwork = artwork,
                            )
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        CanvasLog.w(error, "Canvas background download failed")
                    } finally {
                        val completedJob = currentCoroutineContext()[Job]
                        synchronized(this@CanvasArtworkPlaybackCache) {
                            if (cacheJobs[mediaId] === completedJob) cacheJobs.remove(mediaId)
                            val abandonedFiles = pendingFiles.filterValues { it === completedJob }.keys.toList()
                            abandonedFiles.forEach { fileName ->
                                pendingFiles.remove(fileName)
                                if (map.values.none { it.regularFileName == fileName || it.verticalFileName == fileName }) {
                                    val file = directory.resolve(fileName)
                                    if (!file.delete() && file.exists()) CanvasLog.w("Failed to remove unindexed canvas video")
                                }
                            }
                        }
                    }
                }
        }
    }

    private suspend fun cacheArtworkVideos(
        directory: File,
        mediaId: String,
        artwork: CanvasArtwork,
    ) {
        val source = artwork.source ?: throw IOException("Canvas artwork has no provider identity")
        CanvasNetworkAccess.check(source)
        val current = synchronized(this@CanvasArtworkPlaybackCache) { map[mediaId] }
        val regularUrl = artwork.downloadableRegularUrl()
        val verticalUrl = artwork.downloadableVerticalUrl()
        val sharedVideo = regularUrl != null && regularUrl == verticalUrl
        val regularFileName =
            cacheCanvasVideo(
                directory = directory,
                mediaId = mediaId,
                variant = CanvasVideoVariant.Regular,
                source = source,
                url = regularUrl,
                currentFileName = current?.regularFileName ?: current?.verticalFileName.takeIf { sharedVideo },
            )
        persistEntry(
            directory = directory,
            entry =
                CanvasCacheEntry(
                    mediaId = mediaId,
                    artwork = artwork,
                    regularFileName = regularFileName,
                    verticalFileName = current?.verticalFileName,
                    createdAtMs = current?.createdAtMs ?: System.currentTimeMillis(),
                    lastAccessedAtMs = System.currentTimeMillis(),
                ),
        )
        val verticalFileName = if (sharedVideo && regularFileName != null) {
            regularFileName
        } else {
            cacheCanvasVideo(
                directory = directory,
                mediaId = mediaId,
                variant = CanvasVideoVariant.Vertical,
                source = source,
                url = verticalUrl,
                currentFileName = current?.verticalFileName,
            )
        }

        val now = System.currentTimeMillis()
        val entry =
            CanvasCacheEntry(
                mediaId = mediaId,
                artwork = artwork,
                regularFileName = regularFileName,
                verticalFileName = verticalFileName,
                createdAtMs = current?.createdAtMs ?: now,
                lastAccessedAtMs = now,
            )

        if (regularFileName == null && verticalFileName == null) {
            CanvasLog.tag(CanvasCacheLogTag).d("Canvas artwork resolved without downloadable video for %s", mediaId)
        }

        persistEntry(directory = directory, entry = entry)
    }

    @Synchronized
    fun byteSize(): Long {
        val directory = cacheDirectory ?: return 0L
        val files = directory.listFiles() ?: if (directory.exists()) {
            throw IOException("Cannot read the canvas cache directory")
        } else {
            return 0L
        }
        return files.sumOf { file ->
            if (file.isFile && (file.name.endsWith(".mp4") || file.name.endsWith(".part"))) file.length() else 0L
        }
    }

    @Synchronized
    fun clear() {
        cancelCacheJobsLocked()
        clearFilesLocked()
        map.clear()
        schedulePersist()
    }

    @Synchronized
    fun clearAndPersist(): Boolean = try {
        cancelCacheJobsLocked()
        persistJob?.cancel()
        clearFilesLocked()
        map.clear()
        writeToDisk()
    } catch (error: Exception) {
        CanvasLog.e(error, "Failed to clear canvas cache")
        false
    }

    @Synchronized
    fun cancelDownloads() {
        cancelCacheJobsLocked()
    }

    @Synchronized
    fun remove(mediaId: String) {
        cacheJobs.remove(mediaId)?.let { job ->
            job.cancel()
            CanvasPlaybackVideoTransfer.cancel(job)
        }
        val entry = map.remove(mediaId) ?: return
        val directory = cacheDirectory
        if (directory != null) {
            listOfNotNull(entry.regularFileName, entry.verticalFileName).distinct().forEach { fileName ->
                runCatching { directory.resolve(fileName).delete() }
            }
        }
        schedulePersist()
    }

    @Synchronized
    fun setMaxSize(value: Int) {
        maxSizeBytes = value.toCanvasCacheLimitBytes()
        val directory = cacheDirectory
        if (maxSizeBytes == 0L) {
            cancelCacheJobsLocked()
            clearFilesLocked()
            map.clear()
            schedulePersist()
            return
        }
        if (directory != null) {
            trimLocked(directory)
        }
        schedulePersist()
    }

    @Synchronized
    private fun loadFromDisk() {
        val file = cacheFile ?: return
        if (!file.exists()) return
        try {
            val restored = CanvasPlaybackCachePersistence.restore(file)
            map.clear()
            restored
                .filter { entry -> entry.mediaId.isNotBlank() }
                .forEach { entry -> map[entry.mediaId] = entry }
            cacheDirectory?.let(::trimLocked)
            CanvasLog.d("Canvas cache restored: ${map.size} entries from disk")
        } catch (error: Exception) {
            CanvasLog.e(error, "Failed to restore canvas cache from disk")
            runCatching { file.delete() }
        }
    }

    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob =
            persistScope.launch {
                delay(PERSIST_DEBOUNCE_MS)
                writeToDisk()
            }
    }

    private suspend fun persistEntry(
        directory: File,
        entry: CanvasCacheEntry,
    ) {
        val job = currentCoroutineContext()[Job]
        synchronized(this@CanvasArtworkPlaybackCache) {
            if (job?.isActive != true || cacheJobs[entry.mediaId] !== job) return
            CanvasNetworkAccess.check(entry.artwork.source)
            map[entry.mediaId] = entry
            entry.regularFileName?.let { pendingFiles.remove(it) }
            entry.verticalFileName?.let { pendingFiles.remove(it) }
            trimLocked(directory)
            schedulePersist()
        }
    }

    @Synchronized
    private fun writeToDisk(): Boolean {
        val file = cacheFile ?: return true
        val entries = synchronized(this@CanvasArtworkPlaybackCache) {
            map.values.toList()
        }
        return CanvasPlaybackCachePersistence.persist(file, entries)
    }

    private suspend fun cacheCanvasVideo(
        directory: File,
        mediaId: String,
        variant: CanvasVideoVariant,
        source: CanvasSource,
        url: String?,
        currentFileName: String?,
    ): String? {
        currentFileName
            ?.takeIf { fileName ->
                directory
                    .resolve(fileName)
                    .takeIf(File::isUsableFile)
                    ?.takeIf(File::isValidCanvasVideo) != null
            }?.let { return it }
        if (url.isNullOrBlank()) return null
        val fileName = canvasFileName(mediaId, variant, url)
        val target = directory.resolve(fileName)
        if (target.isUsableFile()) {
            if (target.isValidCanvasVideo()) return fileName
            runCatching { target.delete() }
        }

        val partial = directory.resolve("$fileName.${java.util.UUID.randomUUID()}.part")
        return try {
            CanvasPlaybackVideoTransfer.saveVideo(
                url = url,
                partialFile = partial,
                source = source,
                maxBytes = maxSizeBytes,
            )
            if (partial.length() <= 0L) throw IOException("Downloaded empty canvas video")
            if (!partial.isValidCanvasVideo()) throw IOException("Downloaded canvas is not a valid video")
            val job = currentCoroutineContext()[Job]
            synchronized(this@CanvasArtworkPlaybackCache) {
                if (job?.isActive != true || cacheJobs[mediaId] !== job) throw CancellationException("Canvas download superseded")
                CanvasNetworkAccess.check(source)
                if (partial.length() > maxSizeBytes) throw IOException("Canvas exceeds the cache limit")
                if (target.exists() && !target.delete()) throw IOException("Failed to replace existing canvas video")
                if (!partial.renameTo(target)) throw IOException("Failed to commit canvas video")
                pendingFiles[fileName] = job
            }
            fileName
        } catch (error: Exception) {
            if (!partial.delete() && partial.exists()) CanvasLog.w("Failed to remove partial canvas download")
            if (error is CancellationException) throw error
            CanvasLog.w(error, "Failed to cache canvas video")
            currentFileName
                ?.takeIf { fileName ->
                    directory
                        .resolve(fileName)
                        .takeIf(File::isUsableFile)
                        ?.takeIf(File::isValidCanvasVideo) != null
                }
        }
    }

    private fun trimLocked(directory: File) {
        val activeFiles =
            map.values
                .flatMap { entry ->
                    listOfNotNull(entry.regularFileName, entry.verticalFileName)
                }.toSet()
        directory
            .listFiles()
            ?.filter { file -> file.isFile && file.name.endsWith(".mp4") && file.name !in activeFiles && file.name !in pendingFiles }
            ?.forEach { file -> runCatching { file.delete() } }
        trimToByteLimitLocked(directory)
    }

    private fun trimToByteLimitLocked(directory: File) {
        val limitBytes = maxSizeBytes
        if (limitBytes == Long.MAX_VALUE) return
        var totalBytes = map.values.sumOf { entry -> entry.byteSize(directory) }
        val iterator = map.entries.iterator()
        while (totalBytes > limitBytes && iterator.hasNext()) {
            val entry = iterator.next().value
            val entryBytes = entry.byteSize(directory)
            iterator.remove()
            listOfNotNull(entry.regularFileName, entry.verticalFileName).distinct().forEach { fileName ->
                runCatching { directory.resolve(fileName).delete() }
            }
            totalBytes -= entryBytes
        }
    }

    private fun clearFilesLocked() {
        val directory = cacheDirectory ?: return
        val files = directory.listFiles() ?: if (directory.exists()) {
            throw IOException("Cannot read the canvas cache directory")
        } else {
            return
        }
        var failed = false
        files.filter { it.isFile && (it.name.endsWith(".mp4") || it.name.endsWith(".part")) }
            .forEach { if (!it.delete() && it.exists()) failed = true }
        if (failed) throw IOException("Some canvas cache files could not be deleted")
    }

    private fun cancelCacheJobsLocked() {
        cacheJobs.values.forEach { job -> job.cancel() }
        CanvasPlaybackVideoTransfer.cancelAll()
        cacheJobs.clear()
    }

    private fun canvasFileName(
        mediaId: String,
        variant: CanvasVideoVariant,
        url: String,
    ): String {
        val digest =
            MessageDigest
                .getInstance("SHA-256")
                .digest("$mediaId|${variant.filePrefix}|$url".toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        return "${variant.filePrefix}-$digest.mp4"
    }

    private fun CanvasArtwork.downloadableRegularUrl(): String? = videoUrl.takeIfDownloadableVideo() ?: animated.takeIfDownloadableVideo()

    private fun CanvasArtwork.downloadableVerticalUrl(): String? =
        videoUrlVertical.takeIfDownloadableVideo() ?: animatedVertical.takeIfDownloadableVideo()

    private fun String?.takeIfDownloadableVideo(): String? =
        this
            ?.trim()
            ?.takeIf { value ->
                val normalized = value.lowercase(Locale.ROOT)
                value.isNotBlank() &&
                    !normalized.contains(".m3u8") &&
                    !normalized.contains("application/x-mpegurl") &&
                    (normalized.startsWith("http://") || normalized.startsWith("https://"))
            }

}

private fun String?.takeIfNotBlank(): String? = this?.takeIf { it.isNotBlank() }

private fun Int.toCanvasCacheLimitBytes(): Long =
    when {
        this < 0 -> {
            Long.MAX_VALUE
        }

        this == 0 -> {
            0L
        }

        else -> {
            toLong()
                .coerceAtMost(Long.MAX_VALUE / 1_024L / 1_024L)
                .coerceAtLeast(0L) * 1_024L * 1_024L
        }
    }

private const val CanvasCacheLogTag = "CanvasCache"
