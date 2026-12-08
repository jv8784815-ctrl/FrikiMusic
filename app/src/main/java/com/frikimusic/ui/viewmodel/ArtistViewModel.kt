package com.frikimusic.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.AlbumSource
import com.frikimusic.data.model.ArtistBiography
import com.frikimusic.data.model.ArtistHeader
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.DownloadRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.WikipediaRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private val CreditDiacriticsRegex = Regex("\\p{M}+")
private val CreditSeparatorRegex = Regex("\\s*(?:,|&|/|\\by\\b|\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*", RegexOption.IGNORE_CASE)

@HiltViewModel
class ArtistViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val wikipediaRepository: WikipediaRepository,
    private val artistPhotoRepository: ArtistPhotoRepository,
    private val downloadsRepository: DownloadRepository,
    private val musicPlayer: MusicPlayer,
    private val queueManager: QueueManager,
    private val spotifyRepository: SpotifyRepository
) : ViewModel() {

    companion object {
        const val TAG = "Frikimusic"
        private const val SNAPSHOT_TTL_MS = 10 * 60 * 1000L
        private const val SNAPSHOT_ENTRIES = 24
        private const val SPOTIFY_TIMEOUT_MS = 15_000L

        private class ArtistSnapshot(
            val songs: List<Song>,
            val featured: List<Song>,
            val albums: List<Album>,
            val biography: ArtistBiography?,
            val related: List<RelatedArtist>,
            val header: ArtistHeader? = null,
            val createdAt: Long = System.currentTimeMillis(),
        )

         
        private val snapshots = object : LinkedHashMap<String, ArtistSnapshot>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtistSnapshot>?) =
                size > SNAPSHOT_ENTRIES
        }

        private fun snapshotKey(name: String) = name.trim().lowercase()
        private fun cachedSnapshot(name: String): ArtistSnapshot? = synchronized(snapshots) {
            snapshots[snapshotKey(name)]?.takeIf { System.currentTimeMillis() - it.createdAt < SNAPSHOT_TTL_MS }
        }
        private fun storeSnapshot(name: String, snapshot: ArtistSnapshot) = synchronized(snapshots) {
            snapshots[snapshotKey(name)] = snapshot
        }
    }

    private val _artistName = MutableStateFlow("")
    val artistName: StateFlow<String> = _artistName.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _featuredSongs = MutableStateFlow<List<Song>>(emptyList())

    val featuredSongs: StateFlow<List<Song>> = _featuredSongs.asStateFlow()

    private val _biography = MutableStateFlow<ArtistBiography?>(null)
    val biography: StateFlow<ArtistBiography?> = _biography.asStateFlow()

    private val _relatedArtists = MutableStateFlow<List<RelatedArtist>>(emptyList())

    val relatedArtists: StateFlow<List<RelatedArtist>> = _relatedArtists.asStateFlow()

    private val _liveStations = MutableStateFlow<List<Song>>(emptyList())
    val liveStations: StateFlow<List<Song>> = _liveStations.asStateFlow()
    private var liveJob: Job? = null

    private val _header = MutableStateFlow<ArtistHeader?>(null)
    val header: StateFlow<ArtistHeader?> = _header.asStateFlow()

    private val _profileImage = MutableStateFlow("")
    val profileImage: StateFlow<String> = _profileImage.asStateFlow()

    val downloads: StateFlow<Map<String, DownloadTask>> = downloadsRepository.tasks

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val currentSong = musicPlayer.currentSong
    val isPlaying = musicPlayer.isPlaying
    val isLoadingPlayback = musicPlayer.isLoading
    val progress = musicPlayer.progress
    val duration = musicPlayer.duration
    val likedSongs = queueManager.likedSongs

    private var loadJob: kotlinx.coroutines.Job? = null

    init {

        viewModelScope.launch {
            artistPhotoRepository.photos.collect { photos ->
                val current = _artistName.value
                if (current.isBlank()) return@collect
                photos[current.trim().lowercase()]?.let { _profileImage.value = it }
            }
        }
    }

    fun loadArtist(name: String) {
        if (_artistName.value == name && _songs.value.isNotEmpty()) return
        _artistName.value = name
        loadJob?.cancel()

        _songs.value = emptyList()
        _albums.value = emptyList()
        _featuredSongs.value = emptyList()
        _biography.value = null
        _profileImage.value = ""
        _relatedArtists.value = emptyList()
        _header.value = null

        // Estaciones / directos del artista (independiente de la carga principal y de su caché).
        _liveStations.value = emptyList()
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            _liveStations.value = safely(emptyList<Song>()) { repository.searchLiveStations(name) }
        }

        val spotifyAuthed = spotifyRepository.authenticated.value
        if (!spotifyAuthed) {
            cachedSnapshot(name)?.let { snap ->
                _songs.value = snap.songs
                _featuredSongs.value = snap.featured
                _albums.value = snap.albums
                _biography.value = snap.biography
                _relatedArtists.value = snap.related
                _header.value = snap.header
                artistPhotoRepository.cachedPhoto(name)?.let { _profileImage.value = it }
                artistPhotoRepository.ensurePhoto(name)
                _isLoading.value = false
                return
            }
        }

        loadJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                loadArtistInParallel(name, spotifyAuthed)
            } catch (error: CancellationException) {
                throw error
            } catch (e: Exception) {
                 
                Log.e(TAG, "Error cargando artista $name", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

     
    private suspend fun <T> safely(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (e: Exception) {
        Log.w(TAG, "Petición de artista falló", e)
        fallback
    }

    private suspend fun loadArtistInParallel(name: String, spotifyAuthed: Boolean) = coroutineScope {
        // Nada espera a nada: cada fuente publica su resultado en cuanto llega.
        // (Antes la pantalla esperaba a Spotify —que resolvía las canciones una por una— y a
        // las dos primeras búsquedas antes de mostrar un solo resultado.)
        var spotifySongsApplied = false
        var spotifyAlbumsApplied = false

        val spotifyJob: Job? = if (spotifyAuthed) {
            launch {
                safely(Unit) {
                    withTimeoutOrNull(SPOTIFY_TIMEOUT_MS) {
                        loadSpotifyArtist(
                            name,
                            onSongs = { spotifySongsApplied = true; _songs.value = it },
                            onAlbums = { spotifyAlbumsApplied = true; _albums.value = it },
                        )
                    }
                }
            }
        } else null

        val mainSearch = async { safely(emptyList<Song>()) { repository.search(name).songs } }
        val pageSongs = async { safely(emptyList<Song>()) { repository.getArtistSongs(name) } }
        val ftSearch = async { safely(emptyList<Song>()) { repository.search("$name ft").songs } }
        val featSearch = async { safely(emptyList<Song>()) { repository.search("$name feat").songs } }
        val albumsJob = async { safely(emptyList<Album>()) { repository.searchArtistAlbums(name) } }
        val bioJob = async { safely<ArtistBiography?>(null) { wikipediaRepository.artistBiography(name) } }
        val relatedJob = async { safely(emptyList<RelatedArtist>()) { repository.getRelatedArtists(name) } }
        // Los datos (oyentes/suscriptores) salen rápido; la verificación llega por separado
        // y se mezcla sin importar cuál termine primero.
        var verifiedFound = false
        val headerJob = async {
            val h = safely<ArtistHeader?>(null) { repository.getArtistHeader(name) }
            _header.value = when {
                h != null -> h.copy(isVerified = h.isVerified || verifiedFound)
                verifiedFound -> ArtistHeader(isVerified = true)
                else -> null
            }
        }
        val verifiedJob = async {
            if (safely(false) { repository.isArtistVerified(name) }) {
                verifiedFound = true
                _header.value = (_header.value ?: ArtistHeader()).copy(isVerified = true)
            }
        }

        artistPhotoRepository.cachedPhoto(name)?.let { _profileImage.value = it }
        artistPhotoRepository.ensurePhoto(name)

        var collected = emptyList<Song>()

        fun publishSongs(raw: List<Song>) {
            val credited = raw
                .filter { it.artist.hasArtistCredit(name) }
                .distinctBy { it.id }
            val main = credited.filter { it.artist.isPrimaryArtist(name) }
            if (!spotifySongsApplied) {
                _songs.value = main.ifEmpty { credited }
            }
            _featuredSongs.value = if (main.isEmpty()) emptyList() else {
                credited.filterNot { it.artist.isPrimaryArtist(name) }
            }
        }

        // Publica en cuanto termina cada búsqueda (todas corren en paralelo y comparten hilo,
        // así que `collected` se modifica de forma secuencial).
        val songJobs = listOf(mainSearch, pageSongs, ftSearch, featSearch).map { job ->
            launch {
                collected = collected + job.await()
                publishSongs(collected)
            }
        }

        val albumsPublish = launch {
            val albums = albumsJob.await()
            if (!spotifyAlbumsApplied || _albums.value.isEmpty()) _albums.value = albums
        }
        val relatedPublish = launch {
            val ytRelated = relatedJob.await()
            _relatedArtists.value = (_relatedArtists.value + ytRelated).distinctBy { it.name.lowercase() }
        }
        val bioPublish = launch { _biography.value = bioJob.await() }

        songJobs.joinAll()

        if (_songs.value.isEmpty()) {
            delay(600)
            val retry = safely(emptyList<Song>()) { repository.search(name).songs } +
                safely(emptyList<Song>()) { repository.getArtistSongs(name) }
            collected = collected + retry
            publishSongs(collected)
        }

        // La carga se da por terminada (se quita el esqueleto) en cuanto hay canciones;
        // lo demás (álbumes, relacionados, bio, Spotify) sigue entrando por detrás.
        _isLoading.value = false

        spotifyJob?.join()
        albumsPublish.join()
        relatedPublish.join()
        bioPublish.join()
        headerJob.await()
        verifiedJob.await()
        val header = _header.value

        if (!spotifyAuthed && _songs.value.isNotEmpty()) {
            storeSnapshot(
                name,
                ArtistSnapshot(
                    songs = _songs.value,
                    featured = _featuredSongs.value,
                    albums = _albums.value,
                    biography = _biography.value,
                    related = _relatedArtists.value,
                    header = header,
                ),
            )
        }
    }

    private suspend fun loadSpotifyArtist(
        name: String,
        onSongs: (List<Song>) -> Unit,
        onAlbums: (List<Album>) -> Unit,
    ) = coroutineScope {
        val artist = spotifyRepository.findArtist(name).getOrNull()
            ?.minByOrNull { kotlin.math.abs(it.name.length - name.length) } ?: return@coroutineScope

        // Canciones y álbumes de Spotify en paralelo.
        val albumsDeferred = async {
            safely(emptyList<Album>()) {
                spotifyRepository.findAlbums(name).getOrNull().orEmpty()
                    .filter { album -> album.artists.any { it.id == artist.id || it.name.equals(name, ignoreCase = true) } }
                    .distinctBy { it.id }
                    .map { album ->
                        Album(
                            id = album.id,
                            title = album.name,
                            artist = album.artists.firstOrNull()?.name ?: name,
                            year = album.releaseDate?.take(4)?.toIntOrNull(),
                            thumbnailUrl = album.images.firstOrNull()?.url.orEmpty(),
                            type = album.albumType?.replaceFirstChar { it.uppercase() } ?: "Álbum",
                            source = AlbumSource.SPOTIFY,
                        )
                    }
            }
        }

        val topTracks = spotifyRepository.spotifyArtistTopTracks(artist.id).getOrNull()?.tracks.orEmpty()
        // mapTracks resuelve hasta 5 pistas a la vez (antes era una por una).
        val mappedTop = spotifyRepository.mapTracks(topTracks)
        if (mappedTop.isNotEmpty()) onSongs(mappedTop.distinctBy { it.id })

        val spotifyAlbums = albumsDeferred.await()
        if (spotifyAlbums.isNotEmpty()) onAlbums(spotifyAlbums)
    }

    fun playSong(song: Song) {
        val list = (_songs.value + _featuredSongs.value).distinctBy { it.id }
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        queueManager.setQueue(list.ifEmpty { listOf(song) }, index)

        viewModelScope.launch {
            try {
                val streamUrl = repository.getAudioStreamUrlOrNotify(song)
                if (streamUrl != null) {
                    musicPlayer.playSong(song, streamUrl)
                } else {
                    Log.e(TAG, "No se pudo obtener stream para ${song.title}")
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo desde Artist", e)
            }
        }
    }

    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    fun toggleLike(song: Song) = queueManager.toggleLike(song)

    fun togglePlayPause() {
        musicPlayer.togglePlayPause()
    }

    private var expandJob: Job? = null

    fun playAll(shuffle: Boolean = false) {
        if (shuffle) {
            playShuffledWithSimilar()
            return
        }
        val list = _songs.value
        val first = list.firstOrNull() ?: return
        queueManager.setQueue(list, 0)
        viewModelScope.launch {
            try {
                val streamUrl = repository.getAudioStreamUrlOrNotify(first)
                if (streamUrl != null) {
                    musicPlayer.playSong(first, streamUrl)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error en playAll", e)
            }
        }
    }

    private fun playShuffledWithSimilar() {
        val artist = _artistName.value
        val base = (_songs.value + _featuredSongs.value).distinctBy { it.id }.shuffled()
        val first = base.firstOrNull() ?: return
        expandJob?.cancel()
        queueManager.setQueue(base, 0, radioSeedArtist = artist)
        viewModelScope.launch {
            try {
                val streamUrl = repository.getAudioStreamUrlOrNotify(first)
                if (streamUrl != null) {
                    musicPlayer.playSong(first, streamUrl)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error en playAll", e)
            }
        }
        expandJob = viewModelScope.launch {
            val seen = HashSet<String>().apply { base.forEach { add(it.id) } }
            fun stillCurrent() = queueManager.radioSeedArtist.value == artist &&
                queueManager.queue.value.any { it.id == first.id }
            fun append(songs: List<Song>) {
                if (!stillCurrent()) return
                val fresh = songs.filter { seen.add(it.id) }.shuffled()
                if (fresh.isNotEmpty()) queueManager.appendToQueue(fresh)
            }
            try {
                coroutineScope {
                    launch {
                        val own = safely(emptyList<Song>()) { repository.getArtistSongs(artist) }
                            .filter { it.artist.hasArtistCredit(artist) }
                        append(own)
                        val albums = _albums.value.ifEmpty { safely(emptyList<Album>()) { repository.searchArtistAlbums(artist) } }
                            .filter { it.source == AlbumSource.YOUTUBE }
                        albums.chunked(4).forEach { group ->
                            val tracks = group.map { album ->
                                async { safely(emptyList<Song>()) { repository.getAlbumSongs(album.id) } }
                            }.awaitAll().flatten().filter { it.artist.hasArtistCredit(artist) }
                            append(tracks)
                        }
                    }
                    launch {
                        append(safely(emptyList<Song>()) { repository.getSimilarArtistSongs(artist) })
                    }
                    if (spotifyRepository.authenticated.value) {
                        launch {
                            val recommended = safely(emptyList<Song>()) {
                                val spotifyArtist = spotifyRepository.findArtist(artist).getOrNull()?.firstOrNull()
                                spotifyArtist?.let {
                                    spotifyRepository.mapTracks(
                                        spotifyRepository.spotifyRecommendations(it.id).getOrNull()?.tracks.orEmpty()
                                    )
                                }.orEmpty()
                            }
                            append(recommended)
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error ampliando la cola de $artist", e)
            }
        }
    }

    private val _isStartingRadio = MutableStateFlow(false)
    val isStartingRadio: StateFlow<Boolean> = _isStartingRadio.asStateFlow()

     
    fun startRadio() {
        val artist = _artistName.value
        if (artist.isBlank()) return
        viewModelScope.launch {
            _isStartingRadio.value = true
            try {
                val ytRadio = repository.getRadioSongs(artist)
                val spotifyRadio = if (spotifyRepository.authenticated.value) {
                    val spotifyArtist = spotifyRepository.findArtist(artist).getOrNull()?.firstOrNull()
                    spotifyArtist?.let {
                        spotifyRepository.mapTracks(
                            spotifyRepository.spotifyRecommendations(it.id).getOrNull()?.tracks.orEmpty()
                        )
                    }.orEmpty()
                } else emptyList()
                val radioSongs = (spotifyRadio + ytRadio).distinctBy { it.id }
                val first = radioSongs.firstOrNull() ?: _songs.value.firstOrNull() ?: return@launch
                val queue = radioSongs.ifEmpty { _songs.value }
                queueManager.setQueue(queue, queue.indexOf(first).coerceAtLeast(0), radioSeedArtist = artist)
                val streamUrl = repository.getAudioStreamUrlOrNotify(first)
                if (streamUrl != null) {
                    musicPlayer.playSong(first, streamUrl)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error iniciando radio para $artist", e)
            } finally {
                _isStartingRadio.value = false
            }
        }
    }

    fun download(song: Song) = downloadsRepository.download(song)

    private fun String.hasArtistCredit(artist: String): Boolean {
        val expected = artist.normalizeCredit()
        val credit = normalizeCredit()
        if (expected.isBlank() || credit.isBlank()) return false
        return Regex("(^|[^a-z0-9])${Regex.escape(expected)}($|[^a-z0-9])").containsMatchIn(credit)
    }

    private fun String.isPrimaryArtist(artist: String): Boolean {
        val expected = artist.normalizeCredit()
        val firstCredit = split(CreditSeparatorRegex)
            .firstOrNull().orEmpty().normalizeCredit()
        return firstCredit == expected
    }

    private fun String.normalizeCredit(): String =
        java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
            .replace(CreditDiacriticsRegex, "")
            .lowercase()
            .trim()
}
