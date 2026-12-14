/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.primaryArtistName
import com.frikimusic.data.remote.HomeSection
import com.frikimusic.data.social.FrikiSocialRepository
import com.frikimusic.data.social.SocialPerson
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.GeminiApiSettingsRepository
import com.frikimusic.data.repository.AiDjMemoryStore
import com.frikimusic.data.repository.AiDjRepository
import com.frikimusic.data.repository.ListeningHistoryRepository
import com.frikimusic.data.repository.LocalPlaylistRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.PlayHistoryRepository
import com.frikimusic.data.repository.QuickPicksRepository
import com.frikimusic.data.repository.UserProfileRepository
import com.frikimusic.data.repository.YouTubeSyncRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.spotify.models.SpotifyHomeFeed
import com.frikimusic.spotify.models.SpotifyHomeFeedItem
import com.frikimusic.player.AiDjNarrator
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class HomeArtist(val name: String, val thumbnailUrl: String)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val artistPhotoRepository: ArtistPhotoRepository,
    private val youtubeSync: YouTubeSyncRepository,
    private val localHistory: ListeningHistoryRepository,
    private val musicPlayer: MusicPlayer,
    private val queueManager: QueueManager,
    private val spotifyRepository: SpotifyRepository,
    private val quickPicksRepository: QuickPicksRepository,
    private val localPlaylistRepository: LocalPlaylistRepository,
    private val playHistoryRepository: PlayHistoryRepository,
    private val geminiApiSettingsRepository: GeminiApiSettingsRepository,
    private val aiDjRepository: AiDjRepository,
    private val aiDjMemoryStore: AiDjMemoryStore,
    private val aiDjNarrator: AiDjNarrator,
    private val social: FrikiSocialRepository,
    userProfileRepository: UserProfileRepository,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val friendsListening: StateFlow<List<SocialPerson>> = social.session
        .flatMapLatest { session ->
            if (session == null) flowOf(emptyList())
            else flow {
                while (true) {
                    emit(
                        runCatching { social.listFriends() }
                            .getOrDefault(emptyList())
                            .filter { it.isPlaying && !it.title.isNullOrBlank() && !it.videoId.isNullOrBlank() },
                    )
                    delay(20_000L)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val userName: StateFlow<String?> = userProfileRepository.userName

    companion object {
        const val TAG = "Frikimusic"

         
         
         
        private const val FORGOTTEN_MIN_PLAYS = 2
        private const val AI_DJ_SEED_POOL = 14
        private const val AI_DJ_SEED_COUNT = 3
        private const val AI_DJ_RECENT_WINDOW = 25
        private const val AI_DJ_QUEUE_SIZE = 50
        private val FORGOTTEN_QUIET_WINDOW_MILLIS = TimeUnit.DAYS.toMillis(14)
    }

    private val _recentSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSongs: StateFlow<List<Song>> = _recentSongs.asStateFlow()
    private val _artists = MutableStateFlow<List<HomeArtist>>(emptyList())
    val artists: StateFlow<List<HomeArtist>> = _artists.asStateFlow()
    private val _moodSongs = MutableStateFlow<List<Song>>(emptyList())
    val moodSongs: StateFlow<List<Song>> = _moodSongs.asStateFlow()
    private val _selectedMood = MutableStateFlow<String?>(null)
    val selectedMood: StateFlow<String?> = _selectedMood.asStateFlow()
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    val spotifyAuthenticated: StateFlow<Boolean> = spotifyRepository.authenticated
    val spotifyHome: StateFlow<SpotifyHomeFeed?> = spotifyRepository.home
    private val _guestHomeSections = MutableStateFlow<List<HomeSection>>(emptyList())
    val guestHomeSections: StateFlow<List<HomeSection>> = _guestHomeSections.asStateFlow()
    private val _quickPicks = MutableStateFlow<List<Song>>(emptyList())
    val quickPicks: StateFlow<List<Song>> = _quickPicks.asStateFlow()
    private val _isLoadingQuickPicks = MutableStateFlow(false)
    val isLoadingQuickPicks: StateFlow<Boolean> = _isLoadingQuickPicks.asStateFlow()

     
     
     
    val localPlaylists: StateFlow<List<LocalPlaylist>> = localPlaylistRepository.playlists
        .map { list -> list.filterNot { it.isDevice } }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), localPlaylistRepository.playlists.value.filterNot { it.isDevice })

    private val _forgottenFavorites = MutableStateFlow<List<Song>>(emptyList())
    val forgottenFavorites: StateFlow<List<Song>> = _forgottenFavorites.asStateFlow()

    private val _similarRecommendations = MutableStateFlow<List<Song>>(emptyList())
    val similarRecommendations: StateFlow<List<Song>> = _similarRecommendations.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val currentSong = musicPlayer.currentSong
    val isPlaying = musicPlayer.isPlaying

    private var homeLoadJob: Job? = null
    private var homeLoadGeneration = 0L
    private var moodLoadJob: Job? = null
    private var forgottenFavoritesJob: Job? = null

    init {
        loadHome()
        viewModelScope.launch {
            spotifyRepository.authenticated.collect { authenticated ->
                if (authenticated) {
                    loadSpotifyHome()
                    refreshSpotifyArtistPhotos()
                }
            }
        }
        viewModelScope.launch {
            localHistory.recent.collect { local ->
                publishHistory((local + _recentSongs.value).distinctBy { it.id })
            }
        }
        viewModelScope.launch {
            artistPhotoRepository.photos.collect { photos ->
                _artists.value = _artists.value.map { artist ->
                    photos[artist.name.trim().lowercase()]?.let { artist.copy(thumbnailUrl = it) } ?: artist
                }
            }
        }
        viewModelScope.launch {
            playHistoryRepository.events.collect { computeForgottenFavorites(it) }
        }
    }

     
    fun refresh() {
        startHomeLoad(forceRefresh = true)
    }

    private fun startHomeLoad(forceRefresh: Boolean) {
        val generation = ++homeLoadGeneration
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            if (forceRefresh) _isRefreshing.value = true
            try {
                loadHomeContent(forceRefresh)
            } finally {
                if (generation == homeLoadGeneration) _isRefreshing.value = false
            }
        }
    }

    private suspend fun loadHomeContent(forceRefresh: Boolean = false) {
         
         
         
        coroutineScope {
            launch { loadHistorySuspend() }
            launch { maybeLoadGuestHomeSectionsSuspend(forceRefresh) }
        }
        loadQuickPicksSuspend(forceRefresh)
    }

    private fun refreshSpotifyArtistPhotos() {
        viewModelScope.launch {
            _artists.value.forEach { homeArtist ->
                val spotifyArtist = spotifyRepository.findArtist(homeArtist.name).getOrNull()?.firstOrNull()
                val image = spotifyArtist?.images?.firstOrNull()?.url
                if (!image.isNullOrBlank()) {
                    _artists.value = _artists.value.map {
                        if (it.name.equals(homeArtist.name, ignoreCase = true)) it.copy(thumbnailUrl = image) else it
                    }
                }
            }
        }
    }

    private suspend fun maybeLoadGuestHomeSectionsSuspend(forceRefresh: Boolean = false) {
        try {
            _guestHomeSections.value = if (youtubeSync.isSignedIn()) {
                youtubeSync.getHomeSections(forceRefresh).ifEmpty { youtubeSync.getGuestHomeSections(forceRefresh) }
            } else {
                youtubeSync.getGuestHomeSections(forceRefresh)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron cargar las secciones dinámicas de YouTube Music", error)
        }
    }

    private val _isStartingRadio = MutableStateFlow(false)
    val isStartingRadio: StateFlow<Boolean> = _isStartingRadio.asStateFlow()

    val aiDjEnabled: StateFlow<Boolean> = geminiApiSettingsRepository.aiDjEnabled

    private val _isStartingAiDj = MutableStateFlow(false)
    val isStartingAiDj: StateFlow<Boolean> = _isStartingAiDj.asStateFlow()

    private val _aiDjError = MutableStateFlow<String?>(null)
    val aiDjError: StateFlow<String?> = _aiDjError.asStateFlow()

    fun dismissAiDjError() {
        _aiDjError.value = null
    }

    fun startAiDjMode() {
        if (_isStartingAiDj.value) return
        viewModelScope.launch {
            _isStartingAiDj.value = true
            _aiDjError.value = null
            try {
                val seeds = pickAiDjSeeds()
                val seed = seeds.firstOrNull()
                if (seed == null) {
                    _aiDjError.value = "Todavía no hay suficiente historial para armar el Modo DJ"
                    return@launch
                }

                val introJob = launch {
                    aiDjRepository.generateIntro()
                        .onSuccess { text -> aiDjNarrator.speak(text) }
                        .onFailure { Log.w(TAG, "No se pudo generar la intro del DJ", it) }
                }

                val relatedLists = seeds.map { candidate ->
                    async {
                        try {
                            youtubeSync.getRelatedQueue(candidate.videoId)
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            emptyList()
                        }
                    }
                }.awaitAll()
                val queue = buildAiDjQueue(seeds, relatedLists)
                queueManager.setQueue(queue, 0)
                seeds.forEach { aiDjMemoryStore.recordSeed(it.id) }

                introJob.join()
                repository.getAudioStreamUrlOrNotify(seed)?.let { musicPlayer.playSong(seed, it) }
            } catch (cancellation: CancellationException) {
                aiDjNarrator.stop()
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo iniciar el Modo DJ", error)
                _aiDjError.value = error.message ?: "No se pudo iniciar el Modo DJ"
            } finally {
                _isStartingAiDj.value = false
            }
        }
    }

    private fun pickAiDjSeeds(): List<Song> {
        val events = playHistoryRepository.events.value
        if (events.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val recentSeeds = aiDjMemoryStore.recentSeedIds().toSet()
        val justHeard = events.take(AI_DJ_RECENT_WINDOW).map { it.songId }.toSet()

        val ranked = events.groupBy { it.songId }
            .map { (_, plays) ->
                val weight = plays.sumOf { play ->
                    val completion = if (play.durationSeconds > 0) {
                        (play.listenedSeconds.toDouble() / play.durationSeconds).coerceIn(0.0, 1.0)
                    } else {
                        0.5
                    }
                    val ageDays = (now - play.playedAtMillis).coerceAtLeast(0L).toDouble() / TimeUnit.DAYS.toMillis(1)
                    (0.25 + completion) * Math.pow(0.5, ageDays / 14.0)
                }
                plays.first() to weight
            }
            .sortedByDescending { it.second }
            .take(AI_DJ_SEED_POOL)

        val fresh = ranked.filter { it.first.songId !in recentSeeds }
        val pool = (if (fresh.size >= AI_DJ_SEED_COUNT) fresh else ranked).toMutableList()
        val startersPool = pool.filter { it.first.songId !in justHeard }.ifEmpty { pool }.toMutableList()

        val chosen = mutableListOf<Pair<PlayEvent, Double>>()
        val usedArtists = mutableSetOf<String>()
        fun drawFrom(source: MutableList<Pair<PlayEvent, Double>>) {
            val candidates = source.filter { it.first.artist.primaryArtistName().lowercase() !in usedArtists }
                .ifEmpty { source }
            if (candidates.isEmpty()) return
            val total = candidates.sumOf { Math.pow(it.second, 1.5) }
            var target = Math.random() * total
            val picked = candidates.firstOrNull { candidate ->
                target -= Math.pow(candidate.second, 1.5)
                target <= 0.0
            } ?: candidates.last()
            chosen += picked
            usedArtists += picked.first.artist.primaryArtistName().lowercase()
            source.remove(picked)
            pool.remove(picked)
            startersPool.remove(picked)
        }
        drawFrom(startersPool)
        while (chosen.size < AI_DJ_SEED_COUNT && pool.isNotEmpty()) drawFrom(pool)
        return chosen.map { it.first.toSong() }
    }

    private fun buildAiDjQueue(seeds: List<Song>, relatedLists: List<List<Song>>): List<Song> {
        val justHeard = playHistoryRepository.events.value.take(AI_DJ_RECENT_WINDOW).map { it.songId }.toSet()
        val avoidedArtists = aiDjRepository.skippedArtists().map { it.lowercase() }.toSet()
        fun isFresh(song: Song) =
            song.id !in justHeard && song.artist.primaryArtistName().lowercase() !in avoidedArtists

        val iterators = relatedLists
            .map { list -> list.filter(::isFresh).ifEmpty { list } }
            .map { it.iterator() }
        val result = LinkedHashMap<String, Song>()
        result[seeds.first().id] = seeds.first()
        var round = 0
        while (result.size < AI_DJ_QUEUE_SIZE && iterators.any { it.hasNext() }) {
            iterators.forEach { iterator ->
                if (iterator.hasNext() && result.size < AI_DJ_QUEUE_SIZE) {
                    val next = iterator.next()
                    result.putIfAbsent(next.id, next)
                }
            }
            if (round == 1) seeds.drop(1).forEach { result.putIfAbsent(it.id, it) }
            round++
        }
        return result.values.toList()
    }

     
    fun startRadio(song: Song) {
        viewModelScope.launch {
            _isStartingRadio.value = true
            try {
                val related = youtubeSync.getRelatedQueue(song.videoId)
                val queue = (listOf(song) + related).distinctBy { it.id }
                queueManager.setQueue(queue, 0)
                repository.getAudioStreamUrlOrNotify(song)?.let { musicPlayer.playSong(song, it) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo iniciar la radio para ${song.title}", error)
            } finally {
                _isStartingRadio.value = false
            }
        }
    }

    private fun loadSpotifyHome() {
        viewModelScope.launch {
            try {
                spotifyRepository.spotifyHome(refresh = true).getOrThrow()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo cargar Home de Spotify", error)
            }
        }
    }

    fun playSpotifyItem(item: SpotifyHomeFeedItem) {
        viewModelScope.launch {
            try {
                when (item) {
                    is SpotifyHomeFeedItem.Artist -> Unit
                    is SpotifyHomeFeedItem.Playlist -> {
                        val tracks = spotifyRepository.mapTracks(
                            spotifyRepository.playlistTracks(item.id, 50, 0).getOrThrow().items.mapNotNull { it.track }
                        )
                        playMappedSpotify(tracks)
                    }
                    is SpotifyHomeFeedItem.Album -> {
                        val album = spotifyRepository.spotifyAlbum(item.id).getOrThrow()
                        val tracks = spotifyRepository.mapTracks(album.tracks?.items.orEmpty())
                        playMappedSpotify(tracks)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo reproducir contenido de Spotify", e)
            }
        }
    }

    private suspend fun playMappedSpotify(tracks: List<Song>) {
        val list = tracks.distinctBy { it.id }
        val first = list.firstOrNull() ?: return
        queueManager.setQueue(list, 0)
        repository.getAudioStreamUrlOrNotify(first)?.let { musicPlayer.playSong(first, it) }
    }

    fun loadHome() {
        startHomeLoad(forceRefresh = false)
    }

    private suspend fun loadHistorySuspend() {
        _isLoading.value = true
        try {
            publishHistory(localHistory.recent.value)
            if (youtubeSync.isSignedIn()) {
                youtubeSync.getHistorySongs().takeIf { it.isNotEmpty() }?.let { ytSongs ->
                     
                     
                     
                     
                    publishHistory((ytSongs + localHistory.recent.value).distinctBy { it.id })
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudo cargar el historial de Inicio", error)
        } finally {
            _isLoading.value = false
        }
    }

    fun loadQuickPicks() {
        viewModelScope.launch { loadQuickPicksSuspend() }
    }

    private suspend fun loadQuickPicksSuspend(forceRefresh: Boolean = false) {
        _isLoadingQuickPicks.value = true
        try {
            _quickPicks.value = quickPicksRepository.loadQuickPicks(forceRefresh = forceRefresh)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron cargar los Quick Picks", error)
            _quickPicks.value = emptyList()
        } finally {
            _isLoadingQuickPicks.value = false
        }
         
         
         
        loadSimilarRecommendations(forceRefresh)
    }

     
    private fun computeForgottenFavorites(events: List<PlayEvent>) {
        val recentIds = _recentSongs.value.map { it.id }.toSet()
        forgottenFavoritesJob?.cancel()
        forgottenFavoritesJob = viewModelScope.launch(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            _forgottenFavorites.value = events
                .groupBy { it.songId }
                .mapNotNull { (songId, plays) ->
                    val lastPlayed = plays.maxOf { it.playedAtMillis }
                    if (plays.size < FORGOTTEN_MIN_PLAYS) return@mapNotNull null
                    if (now - lastPlayed < FORGOTTEN_QUIET_WINDOW_MILLIS) return@mapNotNull null
                    if (songId in recentIds) return@mapNotNull null
                    val latest = plays.maxBy { it.playedAtMillis }
                    Triple(latest.toSong(), plays.size, lastPlayed)
                }
                .sortedWith(compareByDescending<Triple<Song, Int, Long>> { it.second }.thenByDescending { it.third })
                .map { it.first }
                .take(14)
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

     
    private suspend fun loadSimilarRecommendations(forceRefresh: Boolean = false) {
        val seed = _forgottenFavorites.value.firstOrNull()
            ?: _recentSongs.value.firstOrNull()
            ?: _quickPicks.value.firstOrNull()
            ?: return
        try {
            _similarRecommendations.value = youtubeSync.getRelatedQueue(seed.videoId, forceRefresh)
                .filterNot { it.id == seed.id }
                .distinctBy { it.id }
                .take(16)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron cargar recomendaciones similares", error)
        }
    }

     
    fun clearMood() {
        moodLoadJob?.cancel()
        _selectedMood.value = null
        _moodSongs.value = emptyList()
        _isLoading.value = false
    }

    fun selectMood(mood: String) {
        if (_selectedMood.value == mood && _moodSongs.value.isNotEmpty()) return
        _selectedMood.value = mood
        moodLoadJob?.cancel()
        moodLoadJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                _moodSongs.value = repository.search(moodQuery(mood)).songs.distinctBy { it.id }.take(16)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo cargar la sección $mood", error)
                _moodSongs.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun playSong(song: Song) {
        if (musicPlayer.currentSong.value?.id == song.id && musicPlayer.isPlaying.value) return
        val source = when {
            _moodSongs.value.any { it.id == song.id } -> _moodSongs.value
            _quickPicks.value.any { it.id == song.id } -> _quickPicks.value
            _forgottenFavorites.value.any { it.id == song.id } -> _forgottenFavorites.value
            _similarRecommendations.value.any { it.id == song.id } -> _similarRecommendations.value
            _guestHomeSections.value.any { section -> section.songs.any { it.id == song.id } } ->
                _guestHomeSections.value.flatMap { it.songs }.distinctBy { it.id }
            else -> _recentSongs.value
        }.ifEmpty { listOf(song) }
        queueManager.setQueue(source, source.indexOfFirst { it.id == song.id }.coerceAtLeast(0))
        viewModelScope.launch { repository.getAudioStreamUrlOrNotify(song)?.let { musicPlayer.playSong(song, it) } }
    }

    fun playLocalPlaylist(playlist: LocalPlaylist) {
        val songs = playlist.songs
        val first = songs.firstOrNull() ?: return
        queueManager.setQueue(songs, 0)
        viewModelScope.launch { repository.getAudioStreamUrlOrNotify(first)?.let { musicPlayer.playSong(first, it) } }
    }

    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    private fun publishHistory(songs: List<Song>) {
        val distinct = songs.distinctBy { it.id }.take(30)
        _recentSongs.value = distinct

        val grouped = distinct.groupBy { it.artist.trim().primaryArtistName() }
            .filterKeys { it.isNotBlank() && it != "YouTube Music" }
            .map { (name, plays) ->
                val cached = artistPhotoRepository.cachedPhoto(name)
                HomeArtist(name, cached ?: plays.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl.orEmpty())
            }
            .take(12)
        _artists.value = grouped
        grouped.forEach { artistPhotoRepository.ensurePhoto(it.name) }

        computeForgottenFavorites(playHistoryRepository.events.value)
    }

    private fun moodQuery(mood: String): String = when (mood) {
        "Relajarse" -> "relax music"
        "Trayecto" -> "commute music"
        "Dormir" -> "sleep music"
        "Energía" -> "energetic music"
        "Concentrarse" -> "focus music"
        "Romance" -> "romantic music"
        "Fiesta" -> "party music"
         
        "Pop" -> "pop music"
        "Rock" -> "rock music"
        "Hip hop" -> "hip hop music"
        "Reggaetón" -> "reggaeton music"
        "Electrónica" -> "electronic music"
        "Latina" -> "latin music"
        "Indie" -> "indie music"
        "Jazz" -> "jazz music"
        "Clásica" -> "classical music"
        "R&B" -> "r&b music"
        "Salsa" -> "salsa music"
        "Baladas" -> "baladas románticas"
        else -> "feel good music"
    }
}
