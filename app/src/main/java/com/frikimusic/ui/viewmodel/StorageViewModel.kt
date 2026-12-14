/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.frikimusic.FrikimusicApp
import com.frikimusic.data.model.OfflineTrack
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.CacheSizeOption
import com.frikimusic.data.repository.DownloadRepository
import com.frikimusic.data.repository.OfflineLibraryRepository
import com.frikimusic.data.repository.PlayHistoryRepository
import com.frikimusic.data.repository.StorageSettingsStore
import com.frikimusic.player.MusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class StorageUsage(
    val songCacheUsedBytes: Long = 0L,
    val imageCacheUsedBytes: Long = 0L,
    val downloadsUsedBytes: Long = 0L,
)

@HiltViewModel
class StorageViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicPlayer: MusicPlayer,
    private val downloadRepository: DownloadRepository,
    private val offlineLibraryRepository: OfflineLibraryRepository,
    private val storageSettingsStore: StorageSettingsStore,
    private val playHistory: PlayHistoryRepository,
) : ViewModel() {

    private val _usage = MutableStateFlow(StorageUsage())
    val usage: StateFlow<StorageUsage> = _usage.asStateFlow()

     





    val recentlyCachedSongs: StateFlow<List<Song>> = playHistory.events
        .map { events -> events.distinctBy { it.songId }.take(MAX_RECENTLY_CACHED).map { it.toSong() } }
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList())

    private val _smartCutterEnabled = MutableStateFlow(storageSettingsStore.smartCutterEnabled())
    val smartCutterEnabled: StateFlow<Boolean> = _smartCutterEnabled.asStateFlow()

    private val _songCacheMax = MutableStateFlow(CacheSizeOption.fromBytes(storageSettingsStore.songCacheMaxBytes()))
    val songCacheMax: StateFlow<CacheSizeOption> = _songCacheMax.asStateFlow()

    private val _imageCacheMax = MutableStateFlow(CacheSizeOption.fromBytes(storageSettingsStore.imageCacheMaxBytes()))
    val imageCacheMax: StateFlow<CacheSizeOption> = _imageCacheMax.asStateFlow()

    val downloadFolderLabel: StateFlow<String> = downloadRepository.downloadFolder
        .map(downloadRepository::downloadFolderLabel)
        .stateIn(viewModelScope, SharingStarted.Eagerly, downloadRepository.downloadFolderLabel(downloadRepository.downloadFolder.value))

    val hasCustomDownloadFolder: StateFlow<Boolean> = downloadRepository.downloadFolder
        .map { !it.isNullOrBlank() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, !downloadRepository.downloadFolder.value.isNullOrBlank())

    fun setDownloadFolder(uri: Uri): Boolean = downloadRepository.setDownloadFolder(uri)

    fun resetDownloadFolder() = downloadRepository.resetDownloadFolder()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        refresh()
        performSmartCutIfNeeded()
    }

    fun refresh() {
        viewModelScope.launch {
            _usage.value = withContext(Dispatchers.IO) {
                StorageUsage(
                    songCacheUsedBytes = dirSizeBytes(musicPlayer.songCacheDirectory()),
                    imageCacheUsedBytes = dirSizeBytes(File(context.cacheDir, FrikimusicApp.IMAGE_CACHE_DIR_NAME)),
                    downloadsUsedBytes = downloadsSizeBytes(),
                )
            }
        }
    }

    fun setSmartCutterEnabled(enabled: Boolean) {
        _smartCutterEnabled.value = enabled
        storageSettingsStore.setSmartCutterEnabled(enabled)
        if (enabled) performSmartCutIfNeeded()
    }

    fun setSongCacheMax(option: CacheSizeOption) {
        _songCacheMax.value = option
        storageSettingsStore.setSongCacheMaxBytes(option.bytes)
        viewModelScope.launch(Dispatchers.IO) {
            musicPlayer.applySongCacheMaxBytes()
            refresh()
        }
    }

    fun setImageCacheMax(option: CacheSizeOption) {
        _imageCacheMax.value = option
        storageSettingsStore.setImageCacheMaxBytes(option.bytes)

    }

    fun clearSongCache() {
        _busy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            musicPlayer.clearSongCache()
            refresh()
            withContext(Dispatchers.Main) { _busy.value = false }
        }
    }

    fun clearImageCache() {
        _busy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { SingletonImageLoader.get(context).diskCache?.clear() }
            refresh()
            withContext(Dispatchers.Main) { _busy.value = false }
        }
    }

    fun clearDownloads() {
        _busy.value = true
        viewModelScope.launch {
            downloadRepository.deleteAll()
            refresh()
            _busy.value = false
        }
    }

    private fun performSmartCutIfNeeded() {
        if (!storageSettingsStore.smartCutterEnabled()) return
        viewModelScope.launch(Dispatchers.IO) {
            val freeBytes = runCatching { StatFs(context.cacheDir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
            if (freeBytes < LOW_SPACE_THRESHOLD_BYTES) {
                musicPlayer.clearSongCache()
                runCatching { SingletonImageLoader.get(context).diskCache?.clear() }
                refresh()
            }
        }
    }

    private fun downloadsSizeBytes(): Long {
        val audioBytes = offlineLibraryRepository.tracks.value.sumOf { trackAudioBytes(it) }
        val extrasBytes = dirSizeBytes(File(context.filesDir, "offline"))
        return audioBytes + extrasBytes
    }

    private fun trackAudioBytes(track: OfflineTrack): Long = runCatching {
        val uri = Uri.parse(track.localUri)
        if (uri.scheme == "content") {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        } else {
            uri.path?.let { File(it).length() } ?: 0L
        }
    }.getOrDefault(0L)

    private fun dirSizeBytes(dir: File): Long =
        if (!dir.exists()) 0L else runCatching {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)

    private companion object {

        const val LOW_SPACE_THRESHOLD_BYTES = 500L * 1024 * 1024
        const val MAX_RECENTLY_CACHED = 60
    }
}

private fun PlayEvent.toSong(): Song = Song(
    id = songId,
    title = title,
    artist = artist,
    durationSeconds = durationSeconds,
    thumbnailUrl = thumbnailUrl,
    videoId = songId,
    album = album,
)
