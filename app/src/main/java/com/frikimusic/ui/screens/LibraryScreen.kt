package com.frikimusic.ui.screens

import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.components.LocalBottomBarInset
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.sp
import com.frikimusic.ui.components.EditorialCard
import com.frikimusic.ui.components.EditorialHeader
import com.frikimusic.ui.components.EditorialInset
import com.frikimusic.ui.components.EditorialTopBar
import com.frikimusic.ui.components.rememberEditorialStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.PlaylistSource
import com.frikimusic.data.model.OfflineAlbum
import com.frikimusic.data.model.OfflineTrack
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.DeviceAudioTrack
import com.frikimusic.ui.components.GlassIconBadge
import com.frikimusic.ui.components.LiquidGlassPanel
import com.frikimusic.ui.components.PlaylistEditorSheet
import com.frikimusic.ui.components.SongListSkeleton
import com.frikimusic.ui.components.SongItem
import com.frikimusic.ui.viewmodel.DeviceLibraryViewModel
import com.frikimusic.ui.viewmodel.LibraryViewModel
import com.frikimusic.ui.viewmodel.LocalPlaylistsViewModel
import com.frikimusic.ui.viewmodel.StorageViewModel
import com.frikimusic.ui.auth.YouTubeLoginActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private enum class LibraryDestination { LIKED, PLAYLISTS, OFFLINE, CACHE, DEVICE }
private enum class LibrarySource { FRIKIMUSIC, YOUTUBE, SPOTIFY }

@OptIn(ExperimentalMaterial3Api::class)
private val libraryTopBarColors: androidx.compose.material3.TopAppBarColors
    @Composable get() = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)

@OptIn(ExperimentalMaterial3Api::class)
private val libraryLargeTopBarColors: androidx.compose.material3.TopAppBarColors
    @Composable get() = TopAppBarDefaults.largeTopAppBarColors(containerColor = Color.Transparent)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onPlaylistClick: (Playlist) -> Unit = {},
    onLocalPlaylistClick: (String) -> Unit = {},
    onSpotifyLogin: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
    localPlaylistsViewModel: LocalPlaylistsViewModel = hiltViewModel(),
    deviceLibraryViewModel: DeviceLibraryViewModel = hiltViewModel(),
) {
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val spotifySignedIn by viewModel.spotifySignedIn.collectAsStateWithLifecycle()
    val spotifyLiked by viewModel.spotifyLiked.collectAsStateWithLifecycle()
    val spotifyPlaylistsRaw by viewModel.spotifyPlaylists.collectAsStateWithLifecycle()
    val youtubeLiked by viewModel.liked.collectAsStateWithLifecycle()
    val localLiked by viewModel.localLiked.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allLocalPlaylists by localPlaylistsViewModel.playlists.collectAsStateWithLifecycle()
    val localPlaylists = allLocalPlaylists.filter { it.spotifyId == null }
    val spotifyLocalPlaylists = allLocalPlaylists.filter { it.spotifyId != null }
    val spotifyImporting by viewModel.spotifyImporting.collectAsStateWithLifecycle()
    val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
    val offlineAlbums by viewModel.offlineAlbums.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val current by viewModel.currentSong.collectAsStateWithLifecycle()
    val playing by viewModel.isPlaying.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var destination by remember { mutableStateOf<LibraryDestination?>(null) }
    var source by remember { mutableStateOf<LibrarySource?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var showDeviceSettings by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.onLoginResult()
    }
    val connectYoutube = { launcher.launch(Intent(context, YouTubeLoginActivity::class.java)) }
    val spotifyPlaylists = spotifyPlaylistsRaw.map {
        Playlist(it.id, it.name, it.images.firstOrNull()?.url.orEmpty(), it.tracks?.total ?: 0, source = PlaylistSource.SPOTIFY)
    }

    val spotifyPlaylistCount = maxOf(spotifyLocalPlaylists.size, spotifyPlaylists.size)

    val isTest = LocalAppearanceSettings.current.appLook == AppLook.TEST
    val isSurco = LocalAppearanceSettings.current.appLook == AppLook.NUEVA

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (isTest) {
                if (destination != null) {
                    TestLibrarySubBar(
                        title = when (destination) {
                            LibraryDestination.LIKED -> "Me gusta"
                            LibraryDestination.PLAYLISTS -> "Playlists"
                            LibraryDestination.OFFLINE -> "Offline"
                            LibraryDestination.CACHE -> "Caché"
                            LibraryDestination.DEVICE -> "En tu dispositivo"
                            null -> "Biblioteca"
                        },
                        onBack = { if (source != null) source = null else destination = null },
                        onSettings = if (destination == LibraryDestination.DEVICE) ({ showDeviceSettings = true }) else null,
                    )
                }
<<<<<<< HEAD
            } else if (isSurco) {
                if (destination != null) {
                    SurcoSubBar(
                        title = when (destination) {
                            LibraryDestination.LIKED -> "Me gusta"
                            LibraryDestination.PLAYLISTS -> "Playlists"
                            LibraryDestination.OFFLINE -> "Offline"
                            LibraryDestination.CACHE -> "Caché"
                            LibraryDestination.DEVICE -> "En tu dispositivo"
                            null -> "Tu biblioteca"
                        },
                        accent = accentColor,
                        onBack = { if (source != null) source = null else destination = null },
                        onSettings = if (destination == LibraryDestination.DEVICE) ({ showDeviceSettings = true }) else null,
                    )
                }
            } else if (destination == null) LargeTopAppBar(title = { Text("Tu biblioteca") }, colors = libraryLargeTopBarColors)
            else TopAppBar(
                title = { Text(when (destination) { LibraryDestination.LIKED -> "Me gusta"; LibraryDestination.PLAYLISTS -> "Playlists"; LibraryDestination.OFFLINE -> "Offline"; LibraryDestination.CACHE -> "Caché"; LibraryDestination.DEVICE -> "En tu dispositivo"; null -> "Tu biblioteca" }) },
                navigationIcon = {
                    IconButton(onClick = {

                        if (source != null) source = null else destination = null
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
                actions = {
                    if (destination == LibraryDestination.DEVICE) {
                        IconButton(onClick = { showDeviceSettings = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Ajustes de audios locales")
=======
            } else if (destination != null) {
                EditorialTopBar(
                    title = when (destination) {
                        LibraryDestination.LIKED -> "Me gusta"
                        LibraryDestination.PLAYLISTS -> "Playlists"
                        LibraryDestination.OFFLINE -> "Offline"
                        LibraryDestination.CACHE -> "Caché"
                        LibraryDestination.DEVICE -> "En tu dispositivo"
                        null -> "Biblioteca"
                    },
                    onBack = { if (source != null) source = null else destination = null },
                    actions = {
                        if (destination == LibraryDestination.DEVICE) {
                            IconButton(onClick = { showDeviceSettings = true }) {
                                Icon(Icons.Filled.Settings, contentDescription = "Ajustes de audios locales")
                            }
>>>>>>> 166ffdc (.)
                        }
                    },
                )
            }
        }
    ) { padding ->
        when {
            destination == null && isTest -> TestLibraryHome(
                padding = padding,
                accentColor = accentColor,
                signedIn = signedIn,
                spotifySignedIn = spotifySignedIn,
                localLikeCount = localLiked.size,
                youtubeLikeCount = youtubeLiked.size,
                spotifyLikeCount = spotifyLiked.size,
                playlistCount = playlists.size,
                spotifyPlaylistCount = spotifyPlaylistCount,
                localPlaylistCount = localPlaylists.size,
                offlineSongCount = offlineTracks.size,
                offlineAlbumCount = offlineAlbums.size,
                onSignIn = connectYoutube,
                onSignOut = viewModel::signOut,
                onSpotifyLogin = onSpotifyLogin,
                onSpotifySignOut = viewModel::signOutSpotify,
                onLikedClick = { destination = LibraryDestination.LIKED },
                onPlaylistsClick = { destination = LibraryDestination.PLAYLISTS },
                onOfflineClick = { destination = LibraryDestination.OFFLINE },
                onCacheClick = { destination = LibraryDestination.CACHE },
                onDeviceClick = { destination = LibraryDestination.DEVICE },
                onDeviceSettingsClick = { showDeviceSettings = true },
                deviceLibraryViewModel = deviceLibraryViewModel,
            )
            destination == null && isSurco -> SurcoLibraryHome(
                padding = padding,
                accentColor = accentColor,
                signedIn = signedIn,
                spotifySignedIn = spotifySignedIn,
                localLikeCount = localLiked.size,
                youtubeLikeCount = youtubeLiked.size,
                spotifyLikeCount = spotifyLiked.size,
                playlistCount = playlists.size,
                spotifyPlaylistCount = spotifyPlaylistCount,
                localPlaylistCount = localPlaylists.size,
                offlineSongCount = offlineTracks.size,
                offlineAlbumCount = offlineAlbums.size,
                onSignIn = connectYoutube,
                onSignOut = viewModel::signOut,
                onSpotifyLogin = onSpotifyLogin,
                onSpotifySignOut = viewModel::signOutSpotify,
                onLikedClick = { destination = LibraryDestination.LIKED },
                onPlaylistsClick = { destination = LibraryDestination.PLAYLISTS },
                onOfflineClick = { destination = LibraryDestination.OFFLINE },
                onCacheClick = { destination = LibraryDestination.CACHE },
                onDeviceClick = { destination = LibraryDestination.DEVICE },
                onDeviceSettingsClick = { showDeviceSettings = true },
                deviceLibraryViewModel = deviceLibraryViewModel,
            )
            destination == null -> LibraryHome(
                padding, accentColor, signedIn, spotifySignedIn, localLiked.size, youtubeLiked.size, playlists.size, spotifyLiked.size, spotifyPlaylistCount, offlineTracks.size, offlineAlbums.size,
                connectYoutube, viewModel::signOut, viewModel::signOutSpotify,
                onLikedClick = { destination = LibraryDestination.LIKED },
                onPlaylistsClick = { destination = LibraryDestination.PLAYLISTS },
                onOfflineClick = { destination = LibraryDestination.OFFLINE },
                onCacheClick = { destination = LibraryDestination.CACHE },
                onDeviceClick = { destination = LibraryDestination.DEVICE },
                onDeviceSettingsClick = { showDeviceSettings = true },
                deviceLibraryViewModel = deviceLibraryViewModel,
            )
            destination == LibraryDestination.DEVICE -> DeviceAudioLibrary(
                padding = padding,
                accentColor = accentColor,
                currentSong = current,
                isPlaying = playing,
                onSongClick = viewModel::playOffline,
                onAddToQueue = viewModel::addToQueue,
                onPlaylistClick = onLocalPlaylistClick,
                viewModel = deviceLibraryViewModel,
            )
            destination == LibraryDestination.OFFLINE -> OfflineLibrary(
                padding = padding,
                tracks = offlineTracks,
                albums = offlineAlbums,
                currentSong = current,
                isPlaying = playing,
                onSongClick = viewModel::playOffline,
                onAddToQueue = viewModel::addToQueue,
            )
            destination == LibraryDestination.CACHE -> CacheLibrary(
                padding = padding,
                currentSong = current,
                isPlaying = playing,
                onSongClick = viewModel::play,
                onAddToQueue = viewModel::addToQueue,
            )
            source == null && isTest -> TestSourcePicker(
                padding = padding,
                isLiked = destination == LibraryDestination.LIKED,
                localLikeCount = localLiked.size,
                youtubeLikeCount = youtubeLiked.size,
                playlistCount = playlists.size,
                spotifyLikeCount = spotifyLiked.size,
                spotifyPlaylistCount = spotifyPlaylistCount,
                localPlaylistCount = localPlaylists.size,
                signedIn = signedIn,
                spotifySignedIn = spotifySignedIn,
                onSpotifyLogin = onSpotifyLogin,
                onFriki = { source = LibrarySource.FRIKIMUSIC },
                onYoutube = { source = LibrarySource.YOUTUBE },
                onSpotify = { source = LibrarySource.SPOTIFY },
            )
            source == null && isSurco -> SurcoSourcePicker(
                padding = padding,
                accentColor = accentColor,
                isLiked = destination == LibraryDestination.LIKED,
                localLikeCount = localLiked.size,
                youtubeLikeCount = youtubeLiked.size,
                playlistCount = playlists.size,
                spotifyLikeCount = spotifyLiked.size,
                spotifyPlaylistCount = spotifyPlaylistCount,
                localPlaylistCount = localPlaylists.size,
                signedIn = signedIn,
                spotifySignedIn = spotifySignedIn,
                onSpotifyLogin = onSpotifyLogin,
                onFriki = { source = LibrarySource.FRIKIMUSIC },
                onYoutube = { source = LibrarySource.YOUTUBE },
                onSpotify = { source = LibrarySource.SPOTIFY },
            )
            source == null -> SourcePicker(
                padding, destination!!, localLiked.size, youtubeLiked.size, playlists.size, spotifyLiked.size, spotifyPlaylistCount,
                signedIn, spotifySignedIn,
                onSpotifyLogin = onSpotifyLogin,
                onSourceClick = { source = it },
                localPlaylistCount = localPlaylists.size,
            )
            else -> LibraryCollection(
                padding, destination!!, source!!, signedIn, loading,
                localLiked, youtubeLiked, spotifyLiked, playlists, spotifyPlaylists, current, playing,
                connectYoutube, viewModel::play, onPlaylistClick, viewModel::addToQueue,
                localPlaylists = localPlaylists,
                onLocalPlaylistClick = onLocalPlaylistClick,
                onCreateLocalPlaylist = { showCreatePlaylist = true },
                spotifyLocalPlaylists = spotifyLocalPlaylists,
                spotifyImporting = spotifyImporting,
            )
        }
    }

    if (showCreatePlaylist) {
        PlaylistEditorSheet(
            sheetTitle = "Nueva playlist",
            initialName = "",
            existingCoverUri = null,
            existingCoverIsVideo = false,
            confirmLabel = "Crear",
            accentColor = accentColor,
            onConfirm = { name, coverUri, coverIsVideo ->
                val created = localPlaylistsViewModel.create(name)
                if (coverUri != null) localPlaylistsViewModel.setCoverFromGallery(created.id, coverUri, coverIsVideo)
                showCreatePlaylist = false
                onLocalPlaylistClick(created.id)
            },
            onDismiss = { showCreatePlaylist = false },
        )
    }

    if (showDeviceSettings) {
        DeviceLibrarySettingsSheet(
            viewModel = deviceLibraryViewModel,
            onDismiss = { showDeviceSettings = false },
        )
    }
}

@Composable
private fun LibraryHome(
    padding: PaddingValues, accentColor: Color, signedIn: Boolean, spotifySignedIn: Boolean, localLikeCount: Int, youtubeLikeCount: Int, playlistCount: Int,
    spotifyLikeCount: Int, spotifyPlaylistCount: Int, offlineSongCount: Int, offlineAlbumCount: Int,
    onSignIn: () -> Unit, onSignOut: () -> Unit, onSpotifySignOut: () -> Unit,
    onLikedClick: () -> Unit, onPlaylistsClick: () -> Unit, onOfflineClick: () -> Unit, onCacheClick: () -> Unit,
    onDeviceClick: () -> Unit = {}, onDeviceSettingsClick: () -> Unit = {},
    deviceLibraryViewModel: DeviceLibraryViewModel,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasScanned by deviceLibraryViewModel.hasScanned.collectAsStateWithLifecycle()
    val visibleDeviceTracks by deviceLibraryViewModel.visibleTracks.collectAsStateWithLifecycle()
    val totalDeviceTracks by deviceLibraryViewModel.totalCount.collectAsStateWithLifecycle()
    val omitWhatsapp by deviceLibraryViewModel.omitWhatsappAudio.collectAsStateWithLifecycle()
    val folderConfigured by deviceLibraryViewModel.isConfigured.collectAsStateWithLifecycle()

    LaunchedEffect(folderConfigured) {
        if (folderConfigured && hasDeviceAudioPermission(context) && !hasScanned) deviceLibraryViewModel.scan()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = EditorialInset),
        verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarInset.current)
    ) {
        item {
            Column(Modifier.fillMaxWidth()) {
                EditorialHeader(
                    label = "Tu música",
                    title = "Biblioteca",
                    subtitle = listOfNotNull(if (signedIn) "YouTube Music conectado" else null, if (spotifySignedIn) "Spotify conectado" else null).joinToString(" · ").ifBlank { "Tu música y tus colecciones" },
                    inset = 0.dp,
                )
                if (signedIn || spotifySignedIn) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp)) {
                        if (signedIn) TextButton(onClick = onSignOut) { Text("Salir de YouTube") }
                        if (spotifySignedIn) TextButton(onClick = onSpotifySignOut) { Text("Salir de Spotify") }
                    }
                }
            }
        }
        item {
            val t = rememberEditorialStyle()
            Text(
                "COLECCIONES",
                style = t.label,
                color = t.faint,
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LibraryMainCard(
                    "Me gusta", "$localLikeCount FrikiMusic" + (if (signedIn) " · $youtubeLikeCount YT" else "") + (if (spotifySignedIn) " · $spotifyLikeCount Spotify" else ""),
                    Icons.Filled.Favorite, accentColor, onLikedClick, Modifier.weight(1f)
                )
                LibraryMainCard(
                    "Playlists", listOfNotNull(if (signedIn) "$playlistCount YouTube" else null, if (spotifySignedIn) "$spotifyPlaylistCount Spotify" else null).joinToString(" · ").ifBlank { "FrikiMusic y YouTube" },
                    Icons.Filled.PlaylistPlay, accentColor, onPlaylistsClick, Modifier.weight(1f)
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LibraryMainCard(
                    "Offline",
                    if (offlineSongCount == 0) "Aún no hay descargas" else "$offlineSongCount canciones · $offlineAlbumCount álbumes",
                    Icons.Filled.Download, accentColor, onOfflineClick, Modifier.weight(1f),
                )
                LibraryMainCard(
                    "Caché",
                    "Canciones escuchadas recientemente",
                    Icons.Outlined.Storage, accentColor, onCacheClick, Modifier.weight(1f),
                )
            }
        }
        item {
            DeviceLibraryCard(
                accentColor = accentColor,
                hasPermission = hasDeviceAudioPermission(context),
                folderConfigured = folderConfigured,
                hasScanned = hasScanned,
                visibleCount = visibleDeviceTracks.size,
                totalCount = totalDeviceTracks,
                omitWhatsapp = omitWhatsapp,
                onClick = onDeviceClick,
                onSettingsClick = onDeviceSettingsClick,
            )
        }
    }
}

 
private fun hasDeviceAudioPermission(context: android.content.Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
}

@Composable
private fun DeviceLibraryCard(
    accentColor: Color,
    hasPermission: Boolean,
    folderConfigured: Boolean,
    hasScanned: Boolean,
    visibleCount: Int,
    totalCount: Int,
    omitWhatsapp: Boolean,
    onClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val subtitle = when {
        !folderConfigured -> "Toca para elegir la carpeta de tu música"
        !hasPermission -> "Toca para dar acceso a tu música guardada"
        !hasScanned -> "Buscando mp3 y otros audios del dispositivo…"
        totalCount == 0 -> "No se encontraron archivos de audio"
        omitWhatsapp && totalCount != visibleCount -> "$visibleCount archivos · ${totalCount - visibleCount} notas de WhatsApp omitidas"
        else -> "$visibleCount archivos de audio en tu dispositivo"
    }
    val t = rememberEditorialStyle()
    EditorialCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("En tu dispositivo", style = t.cardTitle.copy(fontSize = 16.sp, lineHeight = 20.sp), color = t.ink)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = t.cardSub, color = t.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Filled.Settings, contentDescription = "Ajustes de audios locales", tint = t.soft)
            }
        }
    }
}

@Composable
private fun OfflineLibrary(
    padding: PaddingValues,
    tracks: List<OfflineTrack>,
    albums: List<OfflineAlbum>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedAlbum by remember { mutableStateOf<OfflineAlbum?>(null) }
    selectedAlbum?.let { album ->
        OfflineAlbumTracks(
            album = album,
            padding = padding,
            currentSong = currentSong,
            isPlaying = isPlaying,
            onBack = { selectedAlbum = null },
            onSongClick = onSongClick,
            onAddToQueue = onAddToQueue,
        )
        return
    }
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Álbumes (${albums.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Canciones (${tracks.size})") },
            )
        }
        if (tracks.isEmpty()) {
            EmptyCollection(
                padding = PaddingValues(),
                title = "No hay descargas todavía",
                message = "Las canciones y los álbumes que descargues aparecerán aquí con su portada y letra sincronizada.",
                action = null,
                actionLabel = "",
                icon = Icons.Filled.Download,
            )
        } else if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + LocalBottomBarInset.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(albums, key = { it.title + it.artist }) { album ->
                    OfflineAlbumCard(album, onClick = { selectedAlbum = album })
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tracks, key = { it.id }) { track ->
                    val song = track.asSong()
                    SongItem(
                        song = song,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        onClick = { onSongClick(song) },
                        onAddToQueue = { onAddToQueue(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineAlbumCard(album: OfflineAlbum, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = album.artworkPath,
                contentDescription = album.title,
                modifier = Modifier.size(76.dp),
            )
            Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
                Text(album.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(album.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text("${album.songCount} canciones descargadas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun OfflineAlbumTracks(
    album: OfflineAlbum,
    padding: PaddingValues,
    currentSong: Song?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a álbumes") }
            Column(modifier = Modifier.weight(1f)) {
                Text(album.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${album.songCount} canciones descargadas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarInset.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(album.tracks, key = { it.id }) { track ->
                val song = track.asSong()
                SongItem(
                    song = song,
                    isPlaying = currentSong?.id == song.id && isPlaying,
                    onClick = { onSongClick(song) },
                    onAddToQueue = { onAddToQueue(song) },
                )
            }
        }
    }
}

@Composable
private fun LibraryMainCard(title: String, subtitle: String, icon: ImageVector, accentColor: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = rememberEditorialStyle()
    EditorialCard(modifier = modifier, onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            Column {
                Text(title, style = t.cardTitle.copy(fontSize = 16.sp, lineHeight = 20.sp), color = t.ink)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = t.cardSub, color = t.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SourcePicker(
    padding: PaddingValues, destination: LibraryDestination, localLikeCount: Int, youtubeLikeCount: Int,
    playlistCount: Int, spotifyLikeCount: Int, spotifyPlaylistCount: Int, signedIn: Boolean, spotifySignedIn: Boolean,
    onSpotifyLogin: () -> Unit, onSourceClick: (LibrarySource) -> Unit,
    localPlaylistCount: Int = 0,
) {
    val isLiked = destination == LibraryDestination.LIKED
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (isLiked) "Elige dónde ver tus canciones favoritas" else "Elige una colección", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SourceCard("FrikiMusic", if (isLiked) "$localLikeCount canciones guardadas en esta app" else if (localPlaylistCount > 0) "$localPlaylistCount playlists creadas en la app" else "Crea tu primera playlist", Icons.Filled.Favorite) { onSourceClick(LibrarySource.FRIKIMUSIC) }
        SourceCard(
            "YouTube",
            when { !signedIn -> "Conecta tu cuenta para ver tu biblioteca"; isLiked -> "$youtubeLikeCount canciones que te gustan"; else -> "$playlistCount playlists de tu cuenta" },
            Icons.Filled.Cloud
        ) { onSourceClick(LibrarySource.YOUTUBE) }
        SourceCard(
            "Spotify",
            when { !spotifySignedIn -> "Inicia sesión con Spotify para ver tu biblioteca"; isLiked -> "$spotifyLikeCount canciones que te gustan"; else -> "$spotifyPlaylistCount playlists de tu cuenta" },
            Icons.Filled.MusicNote
        ) { if (spotifySignedIn) onSourceClick(LibrarySource.SPOTIFY) else onSpotifyLogin() }
    }
}

@Composable
private fun SourceCard(name: String, description: String, icon: ImageVector, onClick: () -> Unit) {
    val t = rememberEditorialStyle()
    EditorialCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(name, style = t.title, color = t.ink)
                Spacer(Modifier.height(2.dp))
                Text(description, style = t.cardSub, color = t.soft)
            }
        }
    }
}

@Composable
private fun LibraryCollection(
    padding: PaddingValues, destination: LibraryDestination, source: LibrarySource,
    signedIn: Boolean, loading: Boolean,
    localLiked: List<Song>, youtubeLiked: List<Song>, spotifyLiked: List<Song>, playlists: List<Playlist>, spotifyPlaylists: List<Playlist>,
    currentSong: Song?, isPlaying: Boolean,
    onConnectYoutube: () -> Unit,
    onSongClick: (Song) -> Unit, onPlaylistClick: (Playlist) -> Unit, onAddToQueue: (Song) -> Unit,
    localPlaylists: List<LocalPlaylist> = emptyList(),
    onLocalPlaylistClick: (String) -> Unit = {},
    onCreateLocalPlaylist: () -> Unit = {},
    spotifyLocalPlaylists: List<LocalPlaylist> = emptyList(),
    spotifyImporting: Boolean = false,
) {
    val isLiked = destination == LibraryDestination.LIKED
    val isLocal = source == LibrarySource.FRIKIMUSIC
    val isSpotify = source == LibrarySource.SPOTIFY
    val songs = when (source) { LibrarySource.FRIKIMUSIC -> localLiked; LibrarySource.YOUTUBE -> youtubeLiked; LibrarySource.SPOTIFY -> spotifyLiked }
    val activePlaylists = if (isSpotify) spotifyPlaylists else playlists
    if (source == LibrarySource.YOUTUBE && !signedIn) {
        EmptyCollection(padding, "Conecta YouTube", "Inicia sesión para ver tus ${if (isLiked) "canciones que te gustan" else "playlists"} de YouTube.", onConnectYoutube, "Conectar YouTube", icon = Icons.Filled.Cloud)
        return
    }
    if (source == LibrarySource.SPOTIFY && songs.isEmpty() && activePlaylists.isEmpty() && loading) {
        SongListSkeleton(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp))
        return
    }
    if (isLiked && songs.isEmpty()) {
        EmptyCollection(padding, if (isLocal) "Aún no hay me gusta" else "No hay canciones que mostrar", if (isLocal) "Toca el corazón en el reproductor para guardar una canción aquí." else "Tus canciones que te gustan aparecerán aquí.", null, "", icon = Icons.Filled.Favorite)
        return
    }
    if (!isLiked && isLocal) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current)
        ) {
            item {
                Surface(
                    onClick = onCreateLocalPlaylist,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Nueva playlist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (localPlaylists.isEmpty()) {
                item {
                    Text(
                        "Todavía no creaste ninguna playlist en FrikiMusic.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else {
                items(localPlaylists, key = { "local-playlist-${it.id}" }) { playlist ->
                    LocalPlaylistRow(playlist, onClick = { onLocalPlaylistClick(playlist.id) })
                }
            }
        }
        return
    }
    if (!isLiked && isSpotify && spotifyLocalPlaylists.isNotEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current)
        ) {
            item {
                Column {
                    Text("Playlists · SPOTIFY", style = MaterialTheme.typography.titleMedium)
                    if (spotifyImporting) {
                        Text(
                            "Sincronizando con Spotify…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(spotifyLocalPlaylists, key = { "spotify-local-playlist-${it.id}" }) { playlist ->
                LocalPlaylistRow(playlist, onClick = { onLocalPlaylistClick(playlist.id) })
            }
        }
        return
    }
    if (!isLiked && activePlaylists.isEmpty()) {
        EmptyCollection(padding, "No hay playlists que mostrar", "Tus playlists aparecerán aquí.", null, "", icon = Icons.Filled.PlaylistPlay)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current)
    ) {
        item { Text(if (isLiked) "Me gusta · ${source.name}" else "Playlists · ${source.name}", style = MaterialTheme.typography.titleMedium) }
        if (isLiked) items(songs, key = { "like-${source.name}-${it.id}" }) { song -> SongItem(song, currentSong?.id == song.id && isPlaying, { onSongClick(song) }, modifier = Modifier.animateItem(), onAddToQueue = { onAddToQueue(song) }) }
        else items(activePlaylists, key = { "playlist-${source.name}-${it.id}" }) { playlist -> PlaylistRow(playlist, onClick = { onPlaylistClick(playlist) }) }
    }
}

@Composable
private fun LocalPlaylistRow(playlist: LocalPlaylist, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            when {
                playlist.coverUri != null && !playlist.coverIsVideo -> AsyncImage(model = playlist.coverUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                playlist.coverUri != null -> Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                playlist.songs.isNotEmpty() -> AsyncImage(model = playlist.songs.first().thumbnailUrl.artworkAtSize(256), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else -> Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text("${playlist.songs.size} canciones", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CacheLibrary(
    padding: PaddingValues,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    viewModel: StorageViewModel = hiltViewModel(),
) {
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val songCacheMax by viewModel.songCacheMax.collectAsStateWithLifecycle()
    val songs by viewModel.recentlyCachedSongs.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

    if (songs.isEmpty()) {
        EmptyCollection(
            padding = padding,
            title = "Todavía no hay nada en caché",
            message = "Las canciones que reproduces se guardan aquí temporalmente para no tener que volver a bajar el stream.",
            action = null,
            actionLabel = "",
            icon = Icons.Outlined.Storage,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Caché de reproducción", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${formatCacheBytes(usage.songCacheUsedBytes)} de ${songCacheMax.label} usados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showClearConfirm = true }) { Text("Vaciar") }
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
        items(songs, key = { "cache-${it.id}" }) { song ->
            SongItem(song, currentSong?.id == song.id && isPlaying, { onSongClick(song) }, modifier = Modifier.animateItem(), onAddToQueue = { onAddToQueue(song) })
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Vaciar caché") },
            text = { Text("Se borran los archivos de audio guardados temporalmente. Las canciones descargadas en Offline no se ven afectadas.") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearSongCache(); showClearConfirm = false }) { Text("Vaciar") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

private fun formatCacheBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
}

@Composable
private fun DeviceAudioLibrary(
    padding: PaddingValues,
    accentColor: Color,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlaylistClick: (String) -> Unit,
    viewModel: DeviceLibraryViewModel,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? Activity
    val tracks by viewModel.visibleTracks.collectAsStateWithLifecycle()
    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()
    val whatsappCount by viewModel.whatsappCount.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val hasScanned by viewModel.hasScanned.collectAsStateWithLifecycle()
    val omitWhatsapp by viewModel.omitWhatsappAudio.collectAsStateWithLifecycle()
    val folderConfigured by viewModel.isConfigured.collectAsStateWithLifecycle()
    var hasPermission by remember { mutableStateOf(hasDeviceAudioPermission(context)) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setFolder(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) {
            viewModel.scan()
        } else if (activity != null) {
            permanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(activity, requiredAudioPermission())
        }
    }

    LaunchedEffect(hasPermission, folderConfigured) {
        if (folderConfigured && hasPermission && !hasScanned) viewModel.scan()
    }

    when {
        !folderConfigured -> EmptyCollection(
            padding = padding,
            title = "Elige tu carpeta de música",
            message = "Dinos de qué carpeta de tu dispositivo quieres que FrikiMusic saque las canciones.",
            action = { folderLauncher.launch(null) },
            actionLabel = "Elegir carpeta",
            icon = Icons.Filled.PhoneAndroid,
        )
        !hasPermission -> EmptyCollection(
            padding = padding,
            title = "Accede a tu música guardada",
            message = "FrikiMusic necesita permiso para leer los mp3 y demás audios que ya tienes en el dispositivo.",
            action = {
                if (permanentlyDenied) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(android.net.Uri.fromParts("package", context.packageName, null))
                    )
                } else {
                    permissionLauncher.launch(requiredAudioPermission())
                }
            },
            actionLabel = if (permanentlyDenied) "Abrir ajustes" else "Dar acceso",
            icon = Icons.Filled.PhoneAndroid,
        )
        loading && !hasScanned -> SongListSkeleton(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp))
        tracks.isEmpty() && totalCount == 0 -> EmptyCollection(
            padding = padding,
            title = "No encontramos archivos de audio",
            message = "Cuando tengas mp3 u otros audios guardados en el dispositivo van a aparecer aquí.",
            action = null,
            actionLabel = "",
            icon = Icons.Filled.PhoneAndroid,
        )
        tracks.isEmpty() -> EmptyCollection(
            padding = padding,
            title = "Todo lo que hay son notas de voz",
            message = "Encontramos $totalCount archivo(s), pero son notas de voz de WhatsApp y las estás omitiendo. Puedes cambiarlo en el ajuste de arriba.",
            action = null,
            actionLabel = "",
            icon = Icons.Filled.Chat,
        )
        else -> DeviceMusicContent(
            padding = padding,
            accentColor = accentColor,
            tracks = tracks,
            currentSong = currentSong,
            isPlaying = isPlaying,
            whatsappNote = if (omitWhatsapp && whatsappCount > 0) "$whatsappCount notas de WhatsApp omitidas" else null,
            onAddToQueue = onAddToQueue,
            onPlaylistClick = onPlaylistClick,
            viewModel = viewModel,
            bottomInset = LocalBottomBarInset.current,
        )
    }
}

private fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceLibrarySettingsSheet(
    viewModel: DeviceLibraryViewModel,
    onDismiss: () -> Unit,
) {
    val omitWhatsapp by viewModel.omitWhatsappAudio.collectAsStateWithLifecycle()
    val whatsappCount by viewModel.whatsappCount.collectAsStateWithLifecycle()
    val folderPath by viewModel.folderPath.collectAsStateWithLifecycle()
    val wholeDevice by viewModel.useWholeDevice.collectAsStateWithLifecycle()
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setFolder(uri)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Ajustes de audios locales", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Controla qué archivos de tu dispositivo aparecen en la biblioteca de FrikiMusic.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Carpeta de música", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            wholeDevice -> "Todo el dispositivo"
                            !folderPath.isNullOrBlank() -> folderPath.orEmpty()
                            else -> "Sin elegir"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { folderLauncher.launch(null) }) { Text("Cambiar") }
            }
            if (!wholeDevice) {
                TextButton(onClick = { viewModel.useWholeDevice() }) { Text("Usar todo el dispositivo") }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Omitir notas de voz de WhatsApp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (whatsappCount > 0) "Archivos que empiezan con \"AUD-\" · $whatsappCount encontrados" else "Archivos que empiezan con \"AUD-\" (ej. AUD-20240101-WA0001)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = omitWhatsapp, onCheckedChange = { viewModel.setOmitWhatsappAudio(it) })
            }
        }
    }
}

@Composable
private fun PlaylistRow(playlist: Playlist, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(playlist.thumbnailUrl, null, Modifier.size(56.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(playlist.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (playlist.songCount == 0 && playlist.source == PlaylistSource.SPOTIFY) "Playlist de Spotify" else "${playlist.songCount} canciones", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EmptyCollection(
    padding: PaddingValues,
    title: String,
    message: String,
    action: (() -> Unit)?,
    actionLabel: String,
    icon: ImageVector = Icons.Filled.MusicNote,
) {
    Column(
        Modifier.fillMaxSize().padding(padding).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); TextButton(onClick = action) { Text(actionLabel) } }
    }
}
