/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.content.Intent
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.frikimusic.R
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.DownloadFormat
import com.frikimusic.data.model.DownloadSelectionRequest
import com.frikimusic.ui.feedback.AppFeedback
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.model.OfflineTrack
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.data.remote.FlacDownloaderService
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val offlineLibrary: OfflineLibraryRepository,
    private val flacDownloader: FlacDownloaderService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().readTimeout(90, TimeUnit.SECONDS).build()
    private val gson = Gson()
    private val downloadSlots = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val _tasks = MutableStateFlow<Map<String, DownloadTask>>(
        offlineLibrary.tracks.value.associate { track ->
            val song = track.asSong()
            song.id to DownloadTask(
                song = song,
                state = DownloadState.COMPLETED,
                progress = 1f,
                localUri = track.localUri,
                format = track.downloadFormat,
            )
        }
    )
    val tasks: StateFlow<Map<String, DownloadTask>> = _tasks.asStateFlow()
    private val _pendingSelection = MutableStateFlow<DownloadSelectionRequest?>(null)
    val pendingSelection: StateFlow<DownloadSelectionRequest?> = _pendingSelection.asStateFlow()
    private val selectionIds = AtomicLong()

    private val locationPreferences = context.getSharedPreferences("download_location", Context.MODE_PRIVATE)
    private val _downloadFolder = MutableStateFlow(locationPreferences.getString(KEY_TREE_URI, null))
    val downloadFolder: StateFlow<String?> = _downloadFolder.asStateFlow()

    fun downloadFolderLabel(treeUri: String?): String {
        if (treeUri.isNullOrBlank()) return DEFAULT_FOLDER_LABEL
        val docId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUri)) }.getOrNull()
            ?: return DEFAULT_FOLDER_LABEL
        val volume = docId.substringBefore(':')
        val path = docId.substringAfter(':', "").trim('/')
        val root = if (volume.equals("primary", ignoreCase = true)) "Almacenamiento interno" else "Tarjeta SD ($volume)"
        return if (path.isBlank()) root else "$root/$path"
    }

    fun setDownloadFolder(treeUri: Uri): Boolean {
        val granted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
        if (!granted) return false
        val previous = _downloadFolder.value
        locationPreferences.edit().putString(KEY_TREE_URI, treeUri.toString()).apply()
        _downloadFolder.value = treeUri.toString()
        if (previous != null && previous != treeUri.toString()) releaseTreePermission(previous)
        return true
    }

    fun resetDownloadFolder() {
        val previous = _downloadFolder.value
        locationPreferences.edit().remove(KEY_TREE_URI).apply()
        _downloadFolder.value = null
        if (previous != null) releaseTreePermission(previous)
    }

    private fun releaseTreePermission(treeUri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    init {
        createDownloadsChannel()
         
         
        scope.launch {
            offlineLibrary.tracks.collect { tracks ->
                val ids = tracks.mapTo(HashSet()) { it.id }
                _tasks.value = _tasks.value.filterNot { (id, task) ->
                    task.state == DownloadState.COMPLETED && id !in ids
                }
            }
        }
    }

    private fun createDownloadsChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(DOWNLOADS_CHANNEL_ID, "Descargas", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Progreso de descarga de canciones"
                    setShowBadge(false)
                },
            )
        }
    }

    private fun downloadNotificationId(songId: String): Int =
        DOWNLOAD_NOTIFICATION_BASE + (songId.hashCode() and 0xFFFF)

    private fun notifyDownloadProgress(song: Song, percent: Int) {
        val notification = NotificationCompat.Builder(context, DOWNLOADS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle("Descargando ${song.title}")
            .setContentText("$percent%")
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(downloadNotificationId(song.id), notification) }
    }

    private fun notifyDownloadFinished(song: Song, success: Boolean) {
        val id = downloadNotificationId(song.id)
        if (!success) {
            val notification = NotificationCompat.Builder(context, DOWNLOADS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_music)
                .setContentTitle(song.title)
                .setContentText("No se pudo descargar")
                .setOngoing(false)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
            return
        }
        val notification = NotificationCompat.Builder(context, DOWNLOADS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle(song.title)
            .setContentText("Descarga completa")
            .setOngoing(false)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    fun download(song: Song, album: Album? = null, announce: Boolean = true) {
        val current = _tasks.value[song.id]
        when (current?.state) {
            DownloadState.QUEUED, DownloadState.DOWNLOADING -> {
                if (announce) AppFeedback.show("Ya se está descargando: ${song.title}")
                return
            }
            DownloadState.COMPLETED -> {
                if (announce) AppFeedback.show("Ya está descargada: ${song.title}")
                return
            }
            else -> Unit
        }
        if (announce) {
            _pendingSelection.value = DownloadSelectionRequest(selectionIds.incrementAndGet(), listOf(song), album)
        } else {
            startDownloads(listOf(song), album, DownloadFormat.OPUS, announceSingle = false)
        }
    }

    fun downloadAll(songs: List<Song>, album: Album? = null) {
        val pending = songs.distinctBy { it.id }.filter { song ->
            _tasks.value[song.id]?.state !in setOf(DownloadState.QUEUED, DownloadState.DOWNLOADING, DownloadState.COMPLETED)
        }
        if (pending.isEmpty()) {
            if (songs.isNotEmpty()) AppFeedback.show("Todo está ya descargado o en descarga")
            return
        }
        _pendingSelection.value = DownloadSelectionRequest(selectionIds.incrementAndGet(), pending, album)
    }

    fun dismissDownloadSelection() {
        _pendingSelection.value = null
    }

    fun confirmDownloadSelection(format: DownloadFormat) {
        val request = _pendingSelection.value ?: return
        _pendingSelection.value = null
        val pending = request.songs.distinctBy { it.id }.filter { song ->
            _tasks.value[song.id]?.state !in setOf(DownloadState.QUEUED, DownloadState.DOWNLOADING, DownloadState.COMPLETED)
        }
        if (pending.isEmpty()) {
            AppFeedback.show("Todo está ya descargado o en descarga")
            return
        }
        startDownloads(pending, request.album, format, announceSingle = true)
    }

    private fun startDownloads(
        songs: List<Song>,
        album: Album?,
        format: DownloadFormat,
        announceSingle: Boolean,
    ) {
        songs.forEach { song ->
            update(song.id, DownloadTask(song, DownloadState.QUEUED, format = format))
        }
        if (announceSingle || songs.size > 1) {
            AppFeedback.show(
                if (songs.size == 1) "Descargando: ${songs.first().title}"
                else "Descargando ${songs.size} canciones"
            )
        }
        scope.launch {
            songs.map { song ->
                async {
                    downloadSlots.withPermit {
                        downloadNow(song, album, format, announce = announceSingle && songs.size == 1)
                    }
                }
            }.awaitAll()
            if (songs.size == 1) return@launch
             
            val failed = songs.filter { _tasks.value[it.id]?.state == DownloadState.FAILED }
            if (failed.isEmpty()) {
                AppFeedback.show(
                    if (songs.size == 1) "Descargada: ${songs.first().title}"
                    else "${songs.size} canciones descargadas"
                )
            } else {
                AppFeedback.error(
                    text = "No se pudieron descargar ${failed.size} de ${songs.size} canciones",
                    actionLabel = "Reintentar",
                ) { downloadAll(failed, album) }
            }
        }
    }

    private suspend fun downloadNow(song: Song, album: Album?, format: DownloadFormat, announce: Boolean = true) {
        var lastNotifiedPercent = -1
        try {
            update(song.id, DownloadTask(song, DownloadState.DOWNLOADING, format = format))
            notifyDownloadProgress(song, 0)
            val source = when (format) {
                DownloadFormat.OPUS -> {
                    val streamUrl = musicRepository.getAudioStreamUrl(
                        song,
                        preferLocal = false,
                        qualityOverride = AudioQuality.MAXIMUM,
                        forDownload = true,
                    ) ?: error("No se encontró una fuente de audio")
                    val mimeType = opusMimeType(streamUrl)
                    DownloadSource(streamUrl, mimeType)
                }
                DownloadFormat.LOSSLESS -> {
                    val lossless = flacDownloader.resolve(song)
                    DownloadSource(lossless.url, "audio/flac")
                }
            }
            client.newCall(Request.Builder().url(source.url).build()).execute().use { response ->
                if (!response.isSuccessful) error("La descarga respondió ${response.code}")
                val body = response.body ?: error("Respuesta de audio vacía")
                val responseMimeType = body.contentType()?.let { "${it.type}/${it.subtype}" }
                    ?.takeIf { it.startsWith("audio/") }
                    ?: source.mimeType
                val fileType = if (format == DownloadFormat.LOSSLESS) {
                    DownloadFileType("audio/flac", "flac")
                } else {
                    DownloadFileType(responseMimeType, extensionForMime(responseMimeType))
                }
                val target = createTarget(song, album, fileType.extension, fileType.mimeType)
                try {
                    target.stream.use { output ->
                        body.byteStream().use { input ->
                            val total = body.contentLength()
                            val buffer = ByteArray(64 * 1024)
                            var written = 0L
                            var read: Int
                            while (input.read(buffer).also { read = it } >= 0) {
                                output.write(buffer, 0, read)
                                written += read
                                val progress = if (total > 0) written.toFloat() / total else 0f
                                val percent = (progress * 100).toInt().coerceIn(0, 99)
                                if (percent != lastNotifiedPercent) {
                                    lastNotifiedPercent = percent
                                    update(
                                        song.id,
                                        DownloadTask(
                                            song = song,
                                            state = DownloadState.DOWNLOADING,
                                            progress = progress,
                                            bytesDownloaded = written,
                                            totalBytes = total,
                                            format = format,
                                        ),
                                    )
                                    notifyDownloadProgress(song, percent)
                                }
                            }
                        }
                    }
                    target.publish()
                } catch (error: Exception) {
                    target.discard()
                    throw error
                }

                update(
                    song.id,
                    DownloadTask(
                        song = song,
                        state = DownloadState.DOWNLOADING,
                        progress = 0.96f,
                        localUri = target.uri.toString(),
                        format = format,
                    ),
                )

                val artworkUrl = album?.thumbnailUrl?.takeIf(String::isNotBlank) ?: song.thumbnailUrl
                val artworkPath = runCatching { saveArtwork(artworkUrl, song.id) }.getOrNull()
                val lyricsPath = runCatching { saveSyncedLyrics(song) }.getOrNull()
                offlineLibrary.save(
                    OfflineTrack(
                        id = song.id,
                        title = song.title,
                        artist = song.artist,
                        album = album?.title ?: song.album,
                        albumId = album?.id ?: song.albumId,
                        durationSeconds = song.durationSeconds,
                        localUri = target.uri.toString(),
                        artworkPath = artworkPath,
                        lyricsPath = lyricsPath,
                        videoId = song.videoId,
                        downloadFormat = format,
                    )
                )
                update(
                    song.id,
                    DownloadTask(
                        song = song,
                        state = DownloadState.COMPLETED,
                        progress = 1f,
                        localUri = target.uri.toString(),
                        format = format,
                    ),
                )
                notifyDownloadFinished(song, success = true)
                if (announce) AppFeedback.show("Descargada: ${song.title}")
            }
        } catch (error: Exception) {
            update(
                song.id,
                DownloadTask(
                    song = song,
                    state = DownloadState.FAILED,
                    error = error.message ?: "No se pudo descargar",
                    format = format,
                ),
            )
            notifyDownloadFinished(song, success = false)
            if (announce) {
                val detail = error.message?.takeIf(String::isNotBlank)
                val message = when {
                    format == DownloadFormat.LOSSLESS && detail != null -> "No se pudo descargar en FLAC: $detail"
                    else -> "No se pudo descargar: ${song.title}"
                }
                AppFeedback.error(message, actionLabel = "Reintentar") {
                    download(song, album)
                }
            }
        }
    }

    private fun saveArtwork(url: String, id: String): String? {
        if (url.isBlank()) return null
        val folder = File(context.filesDir, "offline/covers").apply { mkdirs() }
        val image = File(folder, "$id.jpg")
        val temporary = File(folder, "$id.part")
        val sourceUri = Uri.parse(url)
        val localStream = when (sourceUri.scheme) {
            "file", "content" -> runCatching { context.contentResolver.openInputStream(sourceUri) }.getOrNull()
            else -> null
        }
        if (localStream != null) {
            localStream.use { input -> temporary.outputStream().use { input.copyTo(it) } }
        } else {
            client.newCall(Request.Builder().url(url.highQualityArtwork()).header("User-Agent", "FrikiMusic/1.0").build()).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.byteStream()?.use { input -> temporary.outputStream().use { input.copyTo(it) } } ?: return null
            }
        }
        if (!temporary.isFile || temporary.length() == 0L) return null
        if (!temporary.renameTo(image)) {
            temporary.copyTo(image, overwrite = true)
            temporary.delete()
        }
        return image.absolutePath
    }

    private suspend fun saveSyncedLyrics(song: Song): String? {
        val result = lyricsRepository.getLyrics(
            title = song.title,
            artist = song.artist,
            durationSeconds = song.durationSeconds,
            videoId = song.videoId,
            album = song.album,
        ) ?: return null
        val lines = result.toDisplayLines(song.durationSeconds)
        if (lines.isEmpty()) return null
        val folder = File(context.filesDir, "offline/lyrics").apply { mkdirs() }
        val file = File(folder, "${song.id}.lyrics.json")
        file.writeText(gson.toJson(lines), Charsets.UTF_8)
        return file.absolutePath
    }

    private fun update(id: String, task: DownloadTask) {
        _tasks.value = _tasks.value.toMutableMap().apply { put(id, task) }
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        offlineLibrary.tracks.value.forEach { track -> deleteTrackFiles(track) }
        offlineLibrary.clear()
        _tasks.value = emptyMap()
    }

    private fun deleteTrackFiles(track: OfflineTrack) {
        runCatching {
            val uri = Uri.parse(track.localUri)
            if (uri.scheme == "content") {
                if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } else {
                    context.contentResolver.delete(uri, null, null)
                }
            } else {
                uri.path?.let { File(it).delete() }
            }
        }
        track.artworkPath?.let { path -> runCatching { File(path).delete() } }
        track.lyricsPath?.let { path -> runCatching { File(path).delete() } }
    }

    private fun createTarget(song: Song, album: Album?, extension: String, mimeType: String): DownloadTarget {
        val displayName = "${safeName(song.title).trim().ifBlank { "Audio" }}.$extension"
        val albumTitle = album?.title ?: song.album.orEmpty()
        createTreeTarget(displayName, mimeType)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.TITLE, song.title)
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.ALBUM, albumTitle)
                put(MediaStore.Audio.Media.DURATION, song.durationSeconds * 1_000)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/FrikiMusic")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = requireNotNull(context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values))
            val stream = requireNotNull(context.contentResolver.openOutputStream(uri))
            return MediaStoreTarget(context, uri, stream)
        }
        val folder = File(requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)), "FrikiMusic").apply { mkdirs() }
        var file = File(folder, displayName)
        var copy = 1
        while (file.exists()) {
            file = File(folder, "${displayName.removeSuffix(".$extension")} ($copy).$extension")
            copy++
        }
        return FileTarget(file, file.outputStream())
    }

    private fun createTreeTarget(displayName: String, mimeType: String): DownloadTarget? {
        val tree = _downloadFolder.value?.let(Uri::parse) ?: return null
        val hasPermission = context.contentResolver.persistedUriPermissions.any {
            it.uri == tree && it.isWritePermission
        }
        if (!hasPermission) {
            resetDownloadFolder()
            AppFeedback.show("Se perdió el acceso a la carpeta de descargas, se usará la carpeta predeterminada")
            return null
        }
        return runCatching {
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val document = requireNotNull(
                DocumentsContract.createDocument(context.contentResolver, parent, mimeType, displayName)
            )
            val stream = requireNotNull(context.contentResolver.openOutputStream(document))
            DocumentTarget(context, document, stream)
        }.getOrNull()
    }

    private fun safeName(value: String): String = value.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(70)

    private fun opusMimeType(streamUrl: String): String =
        streamUrl.toHttpUrlOrNull()?.queryParameter("mime")?.substringBefore(';')
            ?.takeIf { it.startsWith("audio/") }
            ?: "audio/webm"

    private fun extensionForMime(mimeType: String): String = when {
        mimeType.contains("webm", ignoreCase = true) -> "webm"
        mimeType.contains("opus", ignoreCase = true) -> "opus"
        mimeType.contains("ogg", ignoreCase = true) -> "ogg"
        mimeType.contains("mpeg", ignoreCase = true) -> "mp3"
        else -> "m4a"
    }

    private companion object {
        const val DOWNLOADS_CHANNEL_ID = "song_downloads"
        const val DOWNLOAD_NOTIFICATION_BASE = 2_000_000
        const val MAX_CONCURRENT_DOWNLOADS = 2
        const val KEY_TREE_URI = "tree_uri"
        const val DEFAULT_FOLDER_LABEL = "Música/FrikiMusic"
    }

    private data class DownloadSource(val url: String, val mimeType: String)
    private data class DownloadFileType(val mimeType: String, val extension: String)

    private interface DownloadTarget {
        val uri: Uri
        val stream: OutputStream
        fun publish()
        fun discard()
    }

    private class MediaStoreTarget(private val context: Context, override val uri: Uri, override val stream: OutputStream) : DownloadTarget {
        override fun publish() { context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null) }
        override fun discard() { context.contentResolver.delete(uri, null, null) }
    }

    private class DocumentTarget(private val context: Context, override val uri: Uri, override val stream: OutputStream) : DownloadTarget {
        override fun publish() = Unit
        override fun discard() { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } }
    }

    private class FileTarget(private val file: File, override val stream: OutputStream) : DownloadTarget {
        override val uri: Uri = Uri.fromFile(file)
        override fun publish() = Unit
        override fun discard() { file.delete() }
    }
}
