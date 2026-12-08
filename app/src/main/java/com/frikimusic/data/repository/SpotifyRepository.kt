package com.frikimusic.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.frikimusic.spotify.Spotify
import com.frikimusic.spotify.SpotifyAuth
import com.frikimusic.spotify.models.SpotifyPlaylist
import com.frikimusic.spotify.models.SpotifyHomeFeed
import com.frikimusic.spotify.models.SpotifyTrack
import com.frikimusic.data.model.Song
import com.frikimusic.spotify.models.SpotifyUser
import com.frikimusic.spotify.models.SpotifyInternalToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

 
@Singleton
class SpotifyRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _authenticated = MutableStateFlow(hasSession())
    val authenticated: StateFlow<Boolean> = _authenticated.asStateFlow()
    private val _playlists = MutableStateFlow<List<SpotifyPlaylist>>(emptyList())
    val playlists: StateFlow<List<SpotifyPlaylist>> = _playlists.asStateFlow()
    private val _likedSongs = MutableStateFlow<List<Song>>(emptyList())
    val likedSongs: StateFlow<List<Song>> = _likedSongs.asStateFlow()
    private val _home = MutableStateFlow<SpotifyHomeFeed?>(null)
    val home: StateFlow<SpotifyHomeFeed?> = _home.asStateFlow()

    init {
        val token = prefs.getString(KEY_ACCESS, null)
        val expiry = prefs.getLong(KEY_EXPIRES, 0L)
        if (!token.isNullOrBlank() && expiry > System.currentTimeMillis() + 60_000) Spotify.accessToken = token
    }

    suspend fun connectWithCookies(spDc: String, spKey: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(spDc.isNotBlank()) { "No se encontró la sesión de Spotify" }
            prefs.edit()
                .putString(KEY_SP_DC, spDc)
                .putString(KEY_SP_KEY, spKey)
                .remove(KEY_ACCESS)
                .remove(KEY_EXPIRES)
                .apply()
            Spotify.accessToken = null
            refreshAccessToken().getOrThrow()
            runCatching { syncUserContent() }
            Unit
        }
    }

    suspend fun restoreSession(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val token = prefs.getString(KEY_ACCESS, null)
            val expiry = prefs.getLong(KEY_EXPIRES, 0L)
            if (!token.isNullOrBlank() && expiry > System.currentTimeMillis() + 60_000) {
                Spotify.accessToken = token
                _authenticated.value = true
                return@runCatching true
            }
            val spDc = prefs.getString(KEY_SP_DC, null).orEmpty()
            if (spDc.isBlank()) return@runCatching false
            refreshAccessToken().getOrThrow()
            true
        }.getOrDefault(false)
    }

    private suspend fun refreshAccessToken(): Result<Unit> = runCatching {
        val spDc = prefs.getString(KEY_SP_DC, null).orEmpty()
        val spKey = prefs.getString(KEY_SP_KEY, null).orEmpty()
        val token = SpotifyAuth.fetchAccessToken(spDc, spKey).getOrThrow()
        Spotify.accessToken = token.accessToken
        prefs.edit()
            .putString(KEY_ACCESS, token.accessToken)
            .putLong(KEY_EXPIRES, token.accessTokenExpirationTimestampMs)
            .apply()
        _authenticated.value = true
    }

    suspend fun playlistTracks(playlistId: String, limit: Int = 100, offset: Int = 0) =
        withContext(Dispatchers.IO) { Spotify.playlistTracks(playlistId, limit, offset) }

    suspend fun syncUserContent(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!_authenticated.value) check(restoreSession()) { "La sesión de Spotify no está disponible" }
            val user = Spotify.me().getOrThrow()
            prefs.edit()
                .putString(KEY_USER_ID, user.id)
                .putString(KEY_USER_NAME, user.displayName.orEmpty())
                .putString(KEY_USER_AVATAR, user.images.firstOrNull()?.url.orEmpty())
                .apply()
            val loaded = mutableListOf<SpotifyPlaylist>()
            var offset = 0
            while (true) {
                val page = Spotify.myPlaylists(limit = 50, offset = offset).getOrThrow()
                if (page.items.isEmpty()) break
                loaded += page.items
                offset += page.items.size
                if (offset >= page.total || page.items.size < 50) break
            }
            _playlists.value = loaded.map { it }
            // Las canciones que te gustan se publican por tandas para que la biblioteca
            // vaya llenándose en vez de quedarse en 0 hasta que termine todo.
            var likedFailure: Throwable? = null
            runCatching {
                val liked = mutableListOf<Song>()
                var likedOffset = 0
                while (likedOffset < 100) {
                    val page = Spotify.likedSongs(limit = 50, offset = likedOffset).getOrThrow()
                    liked += mapTracks(page.items.map { it.track })
                    _likedSongs.value = liked.distinctBy { it.id }
                    if (page.items.isEmpty() || page.items.size < 50) break
                    likedOffset += page.items.size
                }
            }.onFailure { likedFailure = it }
            // El home se carga aunque fallen los me gusta.
            runCatching { _home.value = Spotify.home(sectionItemsLimit = 10).getOrThrow() }
            val failure = likedFailure
            if (failure != null) throw failure
            Unit
        }
    }

    suspend fun search(query: String) = Spotify.search(query)
    suspend fun spotifyHome(refresh: Boolean = false): Result<SpotifyHomeFeed> = withContext(Dispatchers.IO) {
        runCatching {
            if (!_authenticated.value) check(restoreSession()) { "La sesión de Spotify no está disponible" }
            if (!refresh) _home.value?.let { return@runCatching it }
            Spotify.home(sectionItemsLimit = 10).getOrThrow().also { _home.value = it }
        }
    }

    suspend fun findArtist(name: String) = Spotify.search(name, types = listOf("artist"), limit = 10).map { it.artists?.items.orEmpty() }
    suspend fun findAlbums(name: String) = Spotify.search(name, types = listOf("album"), limit = 50).map { it.albums?.items.orEmpty() }
    suspend fun spotifyArtist(artistId: String) = Spotify.artist(artistId)
    suspend fun spotifyArtistTopTracks(artistId: String) = Spotify.artistTopTracks(artistId)
    suspend fun spotifyRelatedArtists(artistId: String) = Spotify.artistRelatedArtists(artistId)
    suspend fun spotifyRecommendations(artistId: String) = Spotify.recommendations(seedArtistIds = listOf(artistId), limit = 30)
    suspend fun spotifyAlbum(albumId: String) = Spotify.album(albumId)

    suspend fun mapTrack(track: SpotifyTrack): Song? = track.toSongOrResolve()

    /** Resuelve varias pistas a la vez (máx. 5 búsquedas simultáneas) conservando el orden. */
    suspend fun mapTracks(tracks: List<SpotifyTrack>): List<Song> = coroutineScope {
        val gate = Semaphore(5)
        tracks
            .map { track -> async { gate.withPermit { runCatching { track.toSongOrResolve() }.getOrNull() } } }
            .awaitAll()
            .filterNotNull()
    }

    private suspend fun SpotifyTrack.toSongOrResolve(): Song? {
        if (id.isBlank() || name.isBlank()) return null
        val artistName = artists.firstOrNull()?.name.orEmpty()
        val query = listOf(artistName, name).filter { it.isNotBlank() }.joinToString(" ")
        val candidates = runCatching { musicRepository.search(query).songs }.getOrDefault(emptyList())
        val best = candidates.maxByOrNull { candidate ->
            com.frikimusic.spotify.SpotifyMapper.matchScore(name, artistName, durationMs, candidate.title, candidate.artist, candidate.durationSeconds)
        }
        return best
    }

    fun logout() {
        prefs.edit().clear().apply()
        Spotify.accessToken = null
        _authenticated.value = false
        _playlists.value = emptyList()
        _likedSongs.value = emptyList()
        _home.value = null
    }

    private fun hasSession(): Boolean {
        val token = prefs.getString(KEY_ACCESS, null).orNull()
        val expiry = prefs.getLong(KEY_EXPIRES, 0L)
        return !token.isNullOrBlank() && expiry > System.currentTimeMillis() + 60_000
    }

     
    fun hasCookieSession(): Boolean = prefs.getString(KEY_SP_DC, null).orEmpty().isNotBlank()

     
    suspend fun internalToken(): Result<SpotifyInternalToken> = withContext(Dispatchers.IO) {
        val spDc = prefs.getString(KEY_SP_DC, null).orEmpty()
        val spKey = prefs.getString(KEY_SP_KEY, null).orEmpty()
        if (spDc.isBlank()) {
            Result.failure(IllegalStateException("Spotify no está conectado"))
        } else {
            SpotifyAuth.fetchAccessToken(spDc, spKey)
        }
    }

    private fun String?.orNull(): String? = this

    private companion object {
        const val PREFS = "spotify_frikimusic_session"
        const val KEY_SP_DC = "sp_dc"
        const val KEY_SP_KEY = "sp_key"
        const val KEY_ACCESS = "access_token"
        const val KEY_EXPIRES = "access_token_expires_at"
        const val KEY_USER_ID = "user_id"
        const val KEY_USER_NAME = "user_name"
        const val KEY_USER_AVATAR = "user_avatar"
    }
}
