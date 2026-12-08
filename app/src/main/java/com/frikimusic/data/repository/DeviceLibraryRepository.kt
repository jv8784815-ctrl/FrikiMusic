package com.frikimusic.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.media.MediaMetadataRetriever
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.frikimusic.data.audio.AudioQuality
import com.frikimusic.data.audio.AudioQualityProbe
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.highQualityArtwork
import com.frikimusic.data.remote.lyrics.LyricsMatcher
import androidx.core.content.ContextCompat
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String?,
    val durationSeconds: Int,
    val displayName: String,
    val sizeBytes: Long,
    val localUri: String,
    val albumId: Long = 0L,
    val embeddedArtworkUri: String? = null,
    val lyricsUri: String? = null,
    val resolvedArtworkUri: String? = null,
    /** Códec y nivel de calidad (bronce, plata, oro o diamante). */
    val quality: AudioQuality? = null,
) {
     
    val artUri: String?
        get() = embeddedArtworkUri
            ?: resolvedArtworkUri
            ?: albumId.takeIf { it > 0 }?.let { "content://media/external/audio/albumart/$it" }

    val isWhatsappAudio: Boolean
        get() = displayName.startsWith("AUD-", ignoreCase = true) || displayName.startsWith("AUD_", ignoreCase = true)

    fun asSong() = Song(
        id = "device-$id",
        title = title,
        artist = artist,
        durationSeconds = durationSeconds,
        thumbnailUrl = artUri.orEmpty(),
        videoId = "device-$id",
        album = album,
        localUri = localUri,
        localLyricsPath = lyricsUri,
    )
}

@Singleton
class DeviceLibraryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val offlineLibrary: OfflineLibraryRepository,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val metadataScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val metadataGate = Semaphore(2)
    private val pendingMetadata = ConcurrentHashMap<Long, DeviceAudioTrack>()
    private val lyricsSyncPending = AtomicBoolean(false)
    private val lyricsSyncRunning = AtomicBoolean(false)
    private val activeMetadata = ConcurrentHashMap.newKeySet<Long>()
    private val gson = Gson()
    private val qualityCache = ConcurrentHashMap<String, AudioQuality>()
    private val imageClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val _metadataUpdates = MutableSharedFlow<DeviceAudioTrack>(extraBufferCapacity = 64)
    val metadataUpdates: SharedFlow<DeviceAudioTrack> = _metadataUpdates.asSharedFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = onInternetAvailable()

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) onInternetAvailable()
        }
    }

    init {
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
    }

    private val _omitWhatsappAudio = MutableStateFlow(preferences.getBoolean(KEY_OMIT_WHATSAPP, true))
    val omitWhatsappAudio: StateFlow<Boolean> = _omitWhatsappAudio.asStateFlow()

    fun setOmitWhatsappAudio(omit: Boolean) {
        _omitWhatsappAudio.value = omit
        preferences.edit().putBoolean(KEY_OMIT_WHATSAPP, omit).apply()
    }

     
     
    private val _folderPath = MutableStateFlow(preferences.getString(KEY_FOLDER_PATH, null))
    val folderPath: StateFlow<String?> = _folderPath.asStateFlow()

    private val _useWholeDevice = MutableStateFlow(preferences.getBoolean(KEY_USE_ALL, false))
    val useWholeDevice: StateFlow<Boolean> = _useWholeDevice.asStateFlow()

    fun isConfigured(): Boolean = _useWholeDevice.value || !_folderPath.value.isNullOrBlank()

     
    fun setFolderFromTree(treeUri: Uri): Boolean {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return false
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val path = docId.substringAfter(':', "").trim('/')
        if (path.isBlank()) {
             
            setUseWholeDevice()
            return true
        }
        _folderPath.value = path
        _useWholeDevice.value = false
        preferences.edit()
            .putString(KEY_FOLDER_PATH, path)
            .putString(KEY_TREE_URI, treeUri.toString())
            .putBoolean(KEY_USE_ALL, false)
            .apply()
        return true
    }

    fun setUseWholeDevice() {
        _useWholeDevice.value = true
        _folderPath.value = null
        preferences.edit().remove(KEY_FOLDER_PATH).remove(KEY_TREE_URI).putBoolean(KEY_USE_ALL, true).apply()
    }

    suspend fun scan(): List<DeviceAudioTrack> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val tracks = mutableListOf<DeviceAudioTrack>()
        val downloadedTracks = offlineLibrary.tracks.value.associateBy { it.localUri }
        val lyricsSidecars = readLyricsSidecars()
        val mediaLocationColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM_ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID,
            mediaLocationColumn,
        ).toTypedArray()
        val folder = _folderPath.value?.takeIf { it.isNotBlank() && !_useWholeDevice.value }
        val selectionArgs = mutableListOf<String>()
        var selection = "${MediaStore.Audio.Media.SIZE} > 0"
        if (folder != null) {
            val escaped = folder.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selection += " AND ${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ? ESCAPE '\\'"
                selectionArgs += "$escaped/%"
            } else {
                selection += " AND ${MediaStore.Audio.Media.DATA} LIKE ? ESCAPE '\\'"
                selectionArgs += "%/$escaped/%"
            }
        }
        val sortOrder = "${MediaStore.Audio.Media.DISPLAY_NAME} ASC"

        val knownFiles = mutableSetOf<String>()
        val filesProjection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            mediaLocationColumn,
        )
        val extraNames = EXTRA_EXTENSIONS.joinToString(" OR ") { "${MediaStore.Audio.Media.DISPLAY_NAME} LIKE '%.$it'" }
        val unindexedSelection = "$selection AND ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_NONE} AND ($extraNames)"
        val sources = listOf(
            Triple(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, selection, projection),
            // Formatos que Android no clasificó como audio (por ejemplo, .opus en algunos teléfonos).
            Triple(MediaStore.Files.getContentUri("external"), unindexedSelection, filesProjection),
        )
        for ((baseUri, sourceSelection, sourceProjection) in sources) runCatching {
            context.contentResolver.query(
                baseUri,
                sourceProjection,
                sourceSelection,
                selectionArgs.toTypedArray().takeIf { it.isNotEmpty() },
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumArtistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val locationCol = cursor.getColumnIndexOrThrow(mediaLocationColumn)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val uri = ContentUris.withAppendedId(baseUri, id)
                    val mediaTitle = usableMetadata(cursor.optString(titleCol))
                    val mediaArtist = usableMetadata(cursor.optString(artistCol))
                    val albumArtist = usableMetadata(cursor.optString(albumArtistCol))
                    val mediaAlbum = usableMetadata(cursor.optString(albumCol))
                    val albumId = cursor.optLong(albumIdCol)
                    val downloadedTrack = downloadedTracks[uri.toString()]
                    val embedded = readEmbeddedMetadata(uri, id)
                    val resolvedArtwork = embedded?.artworkUri
                        ?: downloadedTrack?.artworkPath?.let(::localFileUri)
                        ?: cacheAlbumArtwork(albumId)
                        ?: cachedOnlineArtwork(id)
                    val (filenameArtist, filenameTitle) = splitArtistTitle(displayName)
                    val title = mediaTitle ?: usableMetadata(embedded?.title) ?: filenameTitle
                        ?: displayName.substringBeforeLast('.')
                    val artist = mediaArtist ?: usableMetadata(embedded?.artist) ?: albumArtist
                        ?: filenameArtist ?: "Artista desconocido"
                    val location = cursor.getString(locationCol).orEmpty()
                    val relativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        location
                    } else {
                        location.substringBeforeLast('/', "")
                            .takeIf { it.isNotBlank() }
                            ?.plus('/')
                            .orEmpty()
                    }
                    knownFiles += fileKey(relativePath, displayName)
                    val sidecarUri = lyricsSidecars[sidecarKey(relativePath, displayName)]
                    val embeddedLyricsUri = EmbeddedLyricsReader.read(context, uri)
                        ?.let { lyrics -> cacheLyrics(id, lyrics) }
                    val downloadedLyricsPath = downloadedTrack?.lyricsPath
                        ?.let { File(it).takeIf(File::isFile)?.absolutePath }
                    val cachedDeviceLyricsPath = cachedLyricsFile(id)?.absolutePath

                    val durationMs = cursor.optLong(durationCol).takeIf { it > 0L } ?: embedded?.durationMs ?: 0L
                    val sizeBytes = cursor.getLong(sizeCol)
                    tracks += DeviceAudioTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = mediaAlbum ?: usableMetadata(embedded?.album),
                        durationSeconds = durationMs.div(1000L).toInt(),
                        displayName = displayName,
                        sizeBytes = sizeBytes,
                        localUri = uri.toString(),
                        albumId = albumId,
                        embeddedArtworkUri = embedded?.artworkUri,
                        lyricsUri = embeddedLyricsUri ?: downloadedLyricsPath ?: sidecarUri ?: cachedDeviceLyricsPath,
                        resolvedArtworkUri = resolvedArtwork,
                        quality = qualityFor(uri, displayName, sizeBytes, durationMs),
                    )
                }
            }
        }
        tracks += scanUnindexedFolderFiles(knownFiles, lyricsSidecars)
        tracks
    }

    private fun fileKey(relativePath: String, displayName: String): String =
        relativePath.trim('/').lowercase(Locale.ROOT) + "/" + displayName.lowercase(Locale.ROOT)

    private fun qualityFor(uri: Uri, displayName: String, sizeBytes: Long, durationMs: Long): AudioQuality? {
        val key = "$uri|$sizeBytes"
        qualityCache[key]?.let { return it }
        return AudioQualityProbe.probe(context, uri, displayName, sizeBytes, durationMs)
            ?.also { qualityCache[key] = it }
    }

    /**
     * Con una carpeta elegida, recorre sus archivos y añade los formatos (opus, flac, ogg…) que
     * Android no devolvió en su biblioteca de audio.
     */
    private fun scanUnindexedFolderFiles(known: Set<String>, lyricsSidecars: Map<String, String>): List<DeviceAudioTrack> {
        val treeUri = preferences.getString(KEY_TREE_URI, null)?.let(Uri::parse) ?: return emptyList()
        if (_useWholeDevice.value) return emptyList()
        val found = mutableListOf<DeviceAudioTrack>()
        runCatching {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val pending = ArrayDeque<String>().apply { add(rootId) }
            val visited = mutableSetOf<String>()
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            while (pending.isNotEmpty()) {
                val parentId = pending.removeLast()
                if (!visited.add(parentId)) continue
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                    while (cursor.moveToNext()) {
                        val documentId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        if (cursor.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) {
                            pending.add(documentId)
                            continue
                        }
                        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (extension !in EXTRA_EXTENSIONS) continue
                        val fullPath = documentId.substringAfter(':', "").trim('/')
                        val directory = fullPath.substringBeforeLast('/', "")
                        val relativeDirectory = directory.takeIf { it.isNotBlank() }?.plus('/') ?: ""
                        if (fileKey(relativeDirectory, name) in known) continue
                        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                        val size = cursor.getLong(sizeCol)
                        val id = -(documentUri.toString().hashCode().toLong() and 0x7FFFFFFFL) - 1L
                        val embedded = readEmbeddedMetadata(documentUri, id)
                        val (filenameArtist, filenameTitle) = splitArtistTitle(name)
                        val durationMs = embedded?.durationMs ?: 0L
                        found += DeviceAudioTrack(
                            id = id,
                            title = usableMetadata(embedded?.title) ?: filenameTitle ?: name.substringBeforeLast('.'),
                            artist = usableMetadata(embedded?.artist) ?: filenameArtist ?: "Artista desconocido",
                            album = usableMetadata(embedded?.album),
                            durationSeconds = durationMs.div(1000L).toInt(),
                            displayName = name,
                            sizeBytes = size,
                            localUri = documentUri.toString(),
                            embeddedArtworkUri = embedded?.artworkUri,
                            lyricsUri = lyricsSidecars[sidecarKey(relativeDirectory, name)],
                            resolvedArtworkUri = embedded?.artworkUri,
                            quality = qualityFor(documentUri, name, size, durationMs),
                        )
                    }
                }
            }
        }
        return found
    }

    /** Fetches missing device-song lyrics and artwork once online and keeps them in app storage. */
    fun ensureOnlineMetadata(track: DeviceAudioTrack) {
        if (queueOnlineMetadata(track)) retryPendingMetadata()
    }

    private fun queueOnlineMetadata(track: DeviceAudioTrack): Boolean {
        val withCachedFiles = track.copy(
            lyricsUri = track.lyricsUri ?: cachedLyricsFile(track.id)?.absolutePath,
            resolvedArtworkUri = track.resolvedArtworkUri ?: cachedOnlineArtwork(track.id),
        )
        if (!needsOnlineMetadata(withCachedFiles)) {
            if (withCachedFiles != track) _metadataUpdates.tryEmit(withCachedFiles)
            return false
        }
        pendingMetadata[track.id] = withCachedFiles
        return true
    }

    fun syncMissingLyrics() {
        lyricsSyncPending.set(true)
        runPendingLyricsSync()
    }

    private fun onInternetAvailable() {
        runPendingLyricsSync()
        retryPendingMetadata()
    }

    private fun runPendingLyricsSync() {
        if (!lyricsSyncPending.get() || !hasValidatedInternet()) return
        if (!isConfigured() || !hasAudioPermission()) return
        if (!lyricsSyncRunning.compareAndSet(false, true)) return
        metadataScope.launch {
            try {
                if (!lyricsSyncPending.compareAndSet(true, false)) return@launch
                scan().forEach { queueOnlineMetadata(it) }
                retryPendingMetadata()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                lyricsSyncPending.set(true)
            } finally {
                lyricsSyncRunning.set(false)
            }
        }
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun lyricsRecentlyMissed(id: Long): Boolean {
        val missedAt = preferences.getLong("$KEY_LYRICS_MISS_PREFIX$id", 0L)
        return missedAt > 0L && System.currentTimeMillis() - missedAt < LYRICS_MISS_TTL_MS
    }

    private fun markLyricsMissed(id: Long) {
        preferences.edit().putLong("$KEY_LYRICS_MISS_PREFIX$id", System.currentTimeMillis()).apply()
    }

    private fun retryPendingMetadata() {
        if (!hasValidatedInternet()) return
        pendingMetadata.values.toList().forEach { track ->
            if (!activeMetadata.add(track.id)) return@forEach
            metadataScope.launch {
                var updated = track
                try {
                    updated = metadataGate.withPermit { resolveOnlineMetadata(track) }
                    if (updated != track) _metadataUpdates.emit(updated)
                    if (needsOnlineMetadata(updated)) pendingMetadata[track.id] = updated
                    else pendingMetadata.remove(track.id)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    pendingMetadata[track.id] = updated
                } finally {
                    activeMetadata.remove(track.id)
                }
            }
        }
    }

    private suspend fun resolveOnlineMetadata(track: DeviceAudioTrack): DeviceAudioTrack {
        var updated = track

        if (updated.lyricsUri.isNullOrBlank() && !lyricsRecentlyMissed(updated.id)) {
            val lyrics = runCatching {
                lyricsRepository.getLyrics(
                    title = updated.title,
                    artist = updated.artist,
                    durationSeconds = updated.durationSeconds,
                    videoId = null,
                    album = updated.album,
                )
            }.getOrNull()
            val lines = lyrics?.toDisplayLines(updated.durationSeconds).orEmpty()
            if (lines.isNotEmpty()) {
                val path = saveDeviceLyrics(updated.id, lines)
                if (path != null) updated = updated.copy(lyricsUri = path)
            } else if (hasValidatedInternet()) {
                markLyricsMissed(updated.id)
            }
        }

        if (updated.embeddedArtworkUri.isNullOrBlank() && updated.resolvedArtworkUri.isNullOrBlank()) {
            val artwork = findOnlineArtwork(updated)
            if (artwork != null) updated = updated.copy(resolvedArtworkUri = artwork)
        }
        return updated
    }

    private suspend fun findOnlineArtwork(track: DeviceAudioTrack): String? {
        if (track.title.isBlank() || track.artist.isBlank() || track.artist.equals("Artista desconocido", true)) return null
        val candidates = runCatching { musicRepository.search("${track.artist} ${track.title}").songs }.getOrNull().orEmpty()
        val match = candidates
            .asSequence()
            .filter { it.thumbnailUrl.startsWith("https://") || it.thumbnailUrl.startsWith("http://") }
            .map { song ->
                song to LyricsMatcher.confidence(
                    requestTitle = track.title,
                    requestArtist = track.artist,
                    candidateTitle = song.title,
                    candidateArtist = song.artist,
                    requestAlbum = track.album,
                    candidateAlbum = song.album,
                    requestDurationSeconds = track.durationSeconds.takeIf { it > 0 },
                    candidateDurationSeconds = song.durationSeconds.takeIf { it > 0 },
                )
            }
            .maxByOrNull { it.second }
            ?.takeIf { it.second >= LyricsMatcher.MIN_CONFIDENCE }
            ?.first
            ?: return null
        return downloadArtwork(track.id, match.thumbnailUrl.highQualityArtwork())
    }

    private fun downloadArtwork(id: Long, url: String): String? = runCatching {
        val folder = File(context.filesDir, "offline/device-covers").apply { mkdirs() }
        val target = File(folder, "$id-online.img")
        if (target.isFile && target.length() > 0L) return@runCatching Uri.fromFile(target).toString()
        val temporary = File(folder, "$id-online.part")
        imageClient.newCall(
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
            try {
                body.byteStream().use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_COVER_BYTES) error("La portada supera el tamaño permitido")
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

    private fun saveDeviceLyrics(id: Long, lines: List<com.frikimusic.data.model.LyricsLine>): String? = runCatching {
        val directory = File(context.filesDir, "offline/lyrics").apply { mkdirs() }
        File(directory, "device-$id.lyrics.json").apply {
            val temporary = File(parentFile, "$name.part")
            temporary.writeText(gson.toJson(lines), Charsets.UTF_8)
            if (exists()) delete()
            if (!temporary.renameTo(this)) {
                temporary.copyTo(this, overwrite = true)
                temporary.delete()
            }
        }.absolutePath
    }.getOrNull()

    private fun needsOnlineMetadata(track: DeviceAudioTrack): Boolean =
        (track.lyricsUri.isNullOrBlank() && !lyricsRecentlyMissed(track.id)) ||
            (track.embeddedArtworkUri.isNullOrBlank() && track.resolvedArtworkUri.isNullOrBlank())

    private fun hasValidatedInternet(): Boolean {
        val manager = connectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun cachedOnlineArtwork(id: Long): String? =
        File(context.filesDir, "offline/device-covers/$id-online.img")
            .takeIf { it.isFile && it.length() > 0L }
            ?.let { Uri.fromFile(it).toString() }

    private fun localFileUri(path: String): String? =
        File(path).takeIf(File::isFile)?.let { Uri.fromFile(it).toString() }

    private fun cachedLyricsFile(id: Long): File? =
        File(context.filesDir, "offline/lyrics/device-$id.lyrics.json").takeIf(File::isFile)

    private fun cacheAlbumArtwork(albumId: Long): String? {
        if (albumId <= 0L) return null
        return runCatching {
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_COVER_BYTES) return@use null
                    output.write(buffer, 0, count)
                }
                output.toByteArray().takeIf { it.isNotEmpty() }?.let { cacheArtwork(albumId, it) }
            }
        }.getOrNull()
    }

    private fun readLyricsSidecars(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val locationColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.FileColumns.RELATIVE_PATH
        } else {
            MediaStore.Files.FileColumns.DATA
        }
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            locationColumn,
        )

        runCatching {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%.lrc"),
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val locationCol = cursor.getColumnIndexOrThrow(locationColumn)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    if (!name.endsWith(".lrc", ignoreCase = true)) continue
                    val location = cursor.getString(locationCol).orEmpty()
                    val relativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        location
                    } else {
                        location.substringBeforeLast('/', "")
                            .takeIf { it.isNotBlank() }
                            ?.plus('/')
                            .orEmpty()
                    }
                    val uri = ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), cursor.getLong(idCol))
                    result[sidecarKey(relativePath, name)] = uri.toString()
                }
            }
        }
        readSafLyricsSidecars(result)
        return result
    }

    private fun readSafLyricsSidecars(target: MutableMap<String, String>) {
        val treeUri = preferences.getString(KEY_TREE_URI, null)?.let(Uri::parse) ?: return
        runCatching {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val pending = ArrayDeque<String>().apply { add(rootId) }
            val visited = mutableSetOf<String>()
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )

            while (pending.isNotEmpty()) {
                val parentId = pending.removeLast()
                if (!visited.add(parentId)) continue
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext()) {
                        val documentId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        if (cursor.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) {
                            pending.add(documentId)
                        } else if (name.endsWith(".lrc", ignoreCase = true)) {
                            val fullPath = documentId.substringAfter(':', "").trim('/')
                            val directory = fullPath.substringBeforeLast('/', "")
                            val relativeDirectory = directory.takeIf { it.isNotBlank() }?.plus('/') ?: ""
                            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                            target[sidecarKey(relativeDirectory, name)] = documentUri.toString()
                        }
                    }
                }
            }
        }
    }

    private fun readEmbeddedMetadata(uri: Uri, id: Long): EmbeddedMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val artworkUri = retriever.embeddedPicture?.let { bytes -> cacheArtwork(id, bytes) }
            EmbeddedMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = duration,
                artworkUri = artworkUri,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun cacheArtwork(id: Long, bytes: ByteArray): String? = runCatching {
        val directory = File(context.filesDir, "offline/device-covers").apply { mkdirs() }
        val file = File(directory, "$id-${Integer.toHexString(bytes.contentHashCode())}.img")
        if (!file.exists()) file.writeBytes(bytes)
        Uri.fromFile(file).toString()
    }.getOrNull()

    private fun cacheLyrics(id: Long, lyrics: String): String? = runCatching {
        val directory = File(context.filesDir, "offline/device-lyrics").apply { mkdirs() }
        val file = File(directory, "$id-${lyrics.hashCode()}.txt")
        if (!file.exists()) file.writeText(lyrics, Charsets.UTF_8)
        file.absolutePath
    }.getOrNull()

    private fun splitArtistTitle(displayName: String): Pair<String?, String?> {
        val base = displayName.substringBeforeLast('.')
        val separator = base.indexOf(" - ")
        if (separator <= 0) return null to null
        val artist = base.substring(0, separator).trim().takeIf { it.isNotEmpty() }
        val title = base.substring(separator + 3).trim().takeIf { it.isNotEmpty() }
        return artist to title
    }

    private fun usableMetadata(value: String?): String? = value
        ?.trim()
        ?.takeIf {
            it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) && !it.equals("unknown", ignoreCase = true)
        }

    private fun sidecarKey(relativePath: String, displayName: String): String {
        val directory = relativePath.trim('/').lowercase(Locale.ROOT)
        val baseName = displayName.substringBeforeLast('.').lowercase(Locale.ROOT)
        return "$directory/$baseName"
    }

    private data class EmbeddedMetadata(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long?,
        val artworkUri: String?,
    )

    private companion object {
        const val PREFERENCES_NAME = "frikimusic_device_library"
        const val KEY_OMIT_WHATSAPP = "omit_whatsapp_audio"
        const val KEY_FOLDER_PATH = "device_folder_path"
        const val KEY_TREE_URI = "device_tree_uri"
        const val KEY_USE_ALL = "device_use_whole_device"
        /** Formatos que se buscan además de lo que Android ya clasifica como audio. */
        val EXTRA_EXTENSIONS = listOf("opus", "ogg", "oga", "flac", "wav", "m4a", "aac", "mka", "mp3", "weba")
        const val MAX_COVER_BYTES = 20L * 1024L * 1024L
        const val KEY_LYRICS_MISS_PREFIX = "lyrics_miss_"
        const val LYRICS_MISS_TTL_MS = 3L * 24L * 60L * 60L * 1000L
    }
}

private fun android.database.Cursor.optString(index: Int): String? =
    if (index < 0 || isNull(index)) null else getString(index)

private fun android.database.Cursor.optLong(index: Int): Long =
    if (index < 0 || isNull(index)) 0L else getLong(index)
