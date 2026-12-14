/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.util.Log
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.AlbumSource
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchTab { ALL, SONGS, ARTISTS, ALBUMS }

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val musicPlayer: MusicPlayer,
    private val queueManager: QueueManager
) : ViewModel() {

    companion object {
        const val TAG = "Frikimusic"
        private const val SEARCH_DEBOUNCE_MS = 250L
        private const val MANUAL_SEARCH_DUPLICATE_WINDOW_MS = 1_000L
        private const val SEARCH_CACHE_TTL_MS = 60_000L
        private const val SEARCH_CACHE_ENTRIES = 24
    }

    private data class CachedSearch(
        val songs: List<Song>,
        val artists: List<RelatedArtist>,
        val live: List<Song> = emptyList(),
        val createdAtMs: Long = SystemClock.elapsedRealtime(),
    )

    private val searchCache = LinkedHashMap<String, CachedSearch>(SEARCH_CACHE_ENTRIES, 0.75f, true)
    private val searchCacheLock = Any()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _artistResults = MutableStateFlow<List<RelatedArtist>>(emptyList())
    val artistResults: StateFlow<List<RelatedArtist>> = _artistResults.asStateFlow()

    private val _liveResults = MutableStateFlow<List<Song>>(emptyList())
    val liveResults: StateFlow<List<Song>> = _liveResults.asStateFlow()

    private val _albumResults = MutableStateFlow<List<Album>>(emptyList())
    val albumResults: StateFlow<List<Album>> = _albumResults.asStateFlow()

    private val _selectedTab = MutableStateFlow(SearchTab.ALL)
    val selectedTab: StateFlow<SearchTab> = _selectedTab.asStateFlow()

    fun selectTab(tab: SearchTab) {
        _selectedTab.value = tab
    }

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var lastManualSearchQuery: String? = null
    private var lastManualSearchAtMs = 0L
    private var manualSearchJob: Job? = null
    private var visitorDataWarmupJob: Job? = null
    private var activeSearchQuery: String? = null

    val currentSong = musicPlayer.currentSong
    val isPlaying = musicPlayer.isPlaying
    val isLoadingPlayback = musicPlayer.isLoading
    val progress = musicPlayer.progress
    val duration = musicPlayer.duration
    val likedSongs = queueManager.likedSongs

    init {
        viewModelScope.launch {
            _searchQuery
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { query ->
                    val normalizedQuery = query.trim()
                    if (normalizedQuery.length < 2) return@collectLatest
                    if (isDuplicateOfManualSearch(normalizedQuery)) return@collectLatest
                    Log.d(TAG, "Debounce disparado con query: $query")
                    performSearchInternal(normalizedQuery)
                }
        }

    }

    fun onSearchQueryChange(query: String) {
        if (query.isNotBlank() && visitorDataWarmupJob == null) {
            visitorDataWarmupJob = viewModelScope.launch {
                try {
                    repository.prepareForSearch()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "No se pudo preparar la búsqueda", error)
                }
            }
        }
        val queryChanged = _searchQuery.value != query
        var hasCachedResults = false
        if (queryChanged) {
            manualSearchJob?.cancel()
            manualSearchJob = null
            activeSearchQuery = null
            _isSearching.value = false

            val cached = query.trim().takeIf { it.length >= 2 }?.let(::cachedSearch)
            if (cached != null) {
                publishSearch(cached)
                hasCachedResults = true
            } else {
                _searchResults.value = emptyList()
                _artistResults.value = emptyList()
                _albumResults.value = emptyList()
                _liveResults.value = emptyList()
            }
        }
        _searchQuery.value = query
        if (queryChanged) {
            _isSearching.value = !hasCachedResults && query.trim().length >= 2
        }
        if (query.isEmpty()) {
            lastManualSearchQuery = null
        }
    }

    fun performSearch() {
        val query = _searchQuery.value.trim()
        val normalizedQuery = query.lowercase()
        if (query.length >= 2 && activeSearchQuery != normalizedQuery) {
            lastManualSearchQuery = query
            lastManualSearchAtMs = SystemClock.elapsedRealtime()
            activeSearchQuery = normalizedQuery
            manualSearchJob?.cancel()
            manualSearchJob = viewModelScope.launch { performSearchInternal(query) }
        }
    }

    private fun isDuplicateOfManualSearch(query: String): Boolean {
        if (!query.equals(lastManualSearchQuery, ignoreCase = true)) return false

        val elapsed = SystemClock.elapsedRealtime() - lastManualSearchAtMs
        lastManualSearchQuery = null
        return elapsed in 0 until MANUAL_SEARCH_DUPLICATE_WINDOW_MS
    }

    private suspend fun performSearchInternal(query: String) = coroutineScope {
        val normalizedQuery = query.trim().lowercase()
        cachedSearch(query)?.let { cached ->
            if (isCurrentQuery(normalizedQuery)) publishSearch(cached)
            if (activeSearchQuery == normalizedQuery) activeSearchQuery = null
            if (isCurrentQuery(normalizedQuery)) _isSearching.value = false
            return@coroutineScope
        }

        _isSearching.value = true
        activeSearchQuery = normalizedQuery
        try {
            var songs = emptyList<Song>()
            var artists = emptyList<RelatedArtist>()
            var live = emptyList<Song>()

            val songsJob = launch {
                try {
                    songs = repository.search(query).songs
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "Falló la búsqueda de canciones para '$query'", error)
                }
                if (isCurrentQuery(normalizedQuery)) {
                    _searchResults.value = songs
                    _albumResults.value = albumsFrom(songs)
                }
            }

            val artistsJob = launch {
                try {
                    artists = repository.searchArtists(query)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "Falló la búsqueda de artistas para '$query'", error)
                }
                if (isCurrentQuery(normalizedQuery)) {
                    _artistResults.value = artists
                }
            }

            val liveJob = launch {
                try {
                    val link = repository.resolveVideoLink(query)
                    live = if (link != null) {
                        listOf(link)
                    } else {
                        repository.searchLiveStations(query)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "Falló la búsqueda de directos para '$query'", error)
                }
                if (isCurrentQuery(normalizedQuery)) _liveResults.value = live
            }

            joinAll(songsJob, artistsJob, liveJob)
            Log.d(TAG, "Búsqueda completada. Canciones: ${songs.size}, artistas: ${artists.size}, directos: ${live.size}")
            if (isCurrentQuery(normalizedQuery)) storeSearch(normalizedQuery, CachedSearch(songs, artists, live))
        } catch (error: CancellationException) {
            throw error
        } catch (e: Exception) {
            Log.e(TAG, "Error en búsqueda", e)
        } finally {
            if (activeSearchQuery == normalizedQuery) activeSearchQuery = null
            if (isCurrentQuery(normalizedQuery)) _isSearching.value = false
        }
    }

    private fun cachedSearch(query: String): CachedSearch? {
        val key = query.trim().lowercase()
        if (key.length < 2) return null
        return synchronized(searchCacheLock) {
            searchCache[key]?.takeIf {
                SystemClock.elapsedRealtime() - it.createdAtMs < SEARCH_CACHE_TTL_MS
            } ?: run {
                searchCache.remove(key)
                null
            }
        }
    }

    private fun storeSearch(key: String, value: CachedSearch) {
        synchronized(searchCacheLock) {
            searchCache[key] = value
            while (searchCache.size > SEARCH_CACHE_ENTRIES) {
                searchCache.remove(searchCache.entries.first().key)
            }
        }
    }

    private fun publishSearch(search: CachedSearch) {
        _searchResults.value = search.songs
        _artistResults.value = search.artists
        _albumResults.value = albumsFrom(search.songs)
        _liveResults.value = search.live
    }

    private fun isCurrentQuery(normalizedQuery: String): Boolean =
        _searchQuery.value.trim().equals(normalizedQuery, ignoreCase = true)

    private fun albumsFrom(songs: List<Song>): List<Album> = songs
        .filter { !it.album.isNullOrBlank() }
        .groupBy { it.albumId ?: it.album }
        .map { (_, songsInAlbum) ->
            val first = songsInAlbum.first()
            Album(
                id = first.albumId ?: first.album!!,
                title = first.album!!,
                artist = first.artist,
                year = null,
                thumbnailUrl = first.thumbnailUrl,
                type = "Álbum",
                source = AlbumSource.YOUTUBE,
            )
        }

    fun playSong(song: Song) {
        if (musicPlayer.currentSong.value?.id == song.id && musicPlayer.isPlaying.value) {
            Log.d(TAG, "Ya reproduciendo ${song.title}, ignorando duplicado")
            return
        }

        val results = _searchResults.value
        val index = results.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        queueManager.setQueue(results.ifEmpty { listOf(song) }, index)

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val streamUrl = repository.getAudioStreamUrlOrNotify(song)
                if (streamUrl != null) {
                    musicPlayer.playSong(song, streamUrl)
                } else {
                    Log.e(TAG, "No se pudo obtener URL de stream para ${song.title}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

     
    fun playAlbum(album: Album) {
        val albumSongs = _searchResults.value.filter { (it.albumId ?: it.album) == album.id }
        if (albumSongs.isEmpty()) return
        val first = albumSongs.first()
        queueManager.setQueue(albumSongs, 0)
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val streamUrl = repository.getAudioStreamUrlOrNotify(first)
                if (streamUrl != null) musicPlayer.playSong(first, streamUrl)
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo álbum", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun playNext() {
        val next = queueManager.next() ?: return
        viewModelScope.launch {
            val streamUrl = repository.getAudioStreamUrlOrNotify(next)
            if (streamUrl != null) musicPlayer.playSong(next, streamUrl)
        }
    }

    fun playPrevious() {
        val prev = queueManager.previous() ?: return
        viewModelScope.launch {
            val streamUrl = repository.getAudioStreamUrlOrNotify(prev)
            if (streamUrl != null) musicPlayer.playSong(prev, streamUrl)
        }
    }

    fun toggleLike(song: Song) = queueManager.toggleLike(song)
    fun isLiked(songId: String): Boolean = queueManager.isLiked(songId)
    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    fun togglePlayPause() {
        musicPlayer.togglePlayPause()
    }

     
    fun stopPlayback() {
        musicPlayer.stop()
    }

    fun seekTo(position: Long) {
        musicPlayer.seekTo(position)
    }
}
