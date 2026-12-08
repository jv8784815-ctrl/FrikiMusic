package com.frikimusic.ui.screens

import com.frikimusic.ui.theme.onAccentColor

import android.content.Intent
import android.content.ClipData
import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import com.frikimusic.ui.theme.rememberArtworkTint
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.ArtistHeader
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.MiniPlayer
import com.frikimusic.ui.components.PlaybackFraction
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.ScanningLoadingIndicator
import com.frikimusic.ui.components.SongListSkeleton
import com.frikimusic.ui.components.LiveBadge
import com.frikimusic.ui.components.SectionHeader
import androidx.compose.ui.draw.shadow
import com.frikimusic.ui.components.VerifiedBadge
import com.frikimusic.ui.theme.AppLook
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.ArtistViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreen(
    artistName: String,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ArtistViewModel = hiltViewModel()
) {
    if (LocalAppearanceSettings.current.appLook == AppLook.TEST) {
        TestArtistScreen(
            artistName = artistName,
            onBack = onBack,
            onSongClick = onSongClick,
            onAlbumClick = onAlbumClick,
            onArtistClick = onArtistClick,
            modifier = modifier,
            viewModel = viewModel,
        )
        return
    }
    LaunchedEffect(artistName) {
        viewModel.loadArtist(artistName)
    }

    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val featuredSongs by viewModel.featuredSongs.collectAsStateWithLifecycle()
    val relatedArtists by viewModel.relatedArtists.collectAsStateWithLifecycle()
    val biography by viewModel.biography.collectAsStateWithLifecycle()
    val artistHeader by viewModel.header.collectAsStateWithLifecycle()
    val liveStations by viewModel.liveStations.collectAsStateWithLifecycle()
    val artistProfileImage by viewModel.profileImage.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoadingPlayback by viewModel.isLoadingPlayback.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()

    val profileImage = artistProfileImage

    val latestAlbum = remember(albums) {
        albums.filter { it.year != null }.maxByOrNull { it.year!! } ?: albums.firstOrNull()
    }
    var showArtistMenu by remember { mutableStateOf(false) }

    var visibleFeaturedCount by remember(artistName) { mutableStateOf(5) }
    var topExpanded by remember(artistName) { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val artistLink = remember(artistName) {
        "https://music.youtube.com/search?q=" + java.net.URLEncoder.encode(artistName, "UTF-8")
    }

    val lazyListState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { lazyListState.firstVisibleItemScrollOffset > 100 || lazyListState.firstVisibleItemIndex > 0 }
    }

    val surfaceColor = artistBackdrop(profileImage)
    val topBarColor by animateColorAsState(
        targetValue = if (isScrolled) surfaceColor else Color.Transparent,
        label = "topBarColor"
    )

    Box(modifier = modifier.fillMaxSize().background(surfaceColor)) {
        LazyColumn(state = lazyListState, modifier = Modifier.fillMaxSize()) {
            item {
                ArtistHeroSection(
                    artistName = artistName,
                    heroImage = profileImage,
                    header = artistHeader,
                    songCount = (songs + featuredSongs).distinctBy { it.id }.size,
                    albumCount = albums.size,
                    biography = biography?.description,
                    latestAlbum = latestAlbum,
                    onPlay = { viewModel.playAll(shuffle = false) },
                    onShuffle = { viewModel.playAll(shuffle = true) },
                    onRadio = { viewModel.startRadio() },
                    onAlbumClick = onAlbumClick,
                )
            }

            if (isLoading && songs.isEmpty()) {
                item {
                    SongListSkeleton(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), rows = 6)
                }
            } else if (songs.isEmpty() && !isLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No se encontraron canciones",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            androidx.compose.material3.TextButton(onClick = { viewModel.loadArtist(artistName) }) {
                                Text("Reintentar")
                            }
                        }
                    }
                }
            } else {
                if (liveStations.isNotEmpty()) {
                    item {
                        ArtistSectionHeader(title = "En directo") { LiveBadge() }
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(items = liveStations, key = { "live-${it.id}" }) { station ->
                                LiveStationCard(
                                    station = station,
                                    active = currentSong?.id == station.id,
                                    onClick = {
                                        viewModel.playSong(station)
                                        onSongClick(station)
                                    },
                                )
                            }
                        }
                    }
                }

                item { ArtistSectionHeader(title = "Top canciones") }

                itemsIndexed(items = songs.take(if (topExpanded) 15 else 5), key = { _, it -> it.id }) { index, song ->
                    FrikiMusicSongItem(
                        rank = index + 1,
                        song = song,
                        isActive = currentSong?.id == song.id,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        onClick = {
                            viewModel.playSong(song)
                            onSongClick(song)
                        }
                        ,
                        downloadTask = downloads[song.id],
                        onDownload = { viewModel.download(song) },
                        onAddToQueue = { viewModel.addToQueue(song) }
                    )
                }

                if (songs.size > 5) {
                    item {
                        Surface(
                            onClick = { topExpanded = !topExpanded },
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (topExpanded) "Ver menos" else "Ver todo",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                if (albums.isNotEmpty()) {
                    item {
                        ArtistSectionHeader(title = "Álbumes y sencillos")
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(albums, key = { it.id }) { album ->
                                Column(
                                    modifier = Modifier.width(148.dp).clickable { onAlbumClick(album) },
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    AsyncImage(
                                        model = album.thumbnailUrl.artworkAtSize(768),
                                        contentDescription = album.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(148.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(artistFill())
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = listOfNotNull(album.type, album.year?.toString()).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (featuredSongs.isNotEmpty()) {
                    item { ArtistSectionHeader(title = "Participaciones") }

                    val visibleFeatured = featuredSongs.take(visibleFeaturedCount)
                    itemsIndexed(items = visibleFeatured, key = { _, song -> song.id }) { _, song ->
                        FrikiMusicSongItem(
                            song = song,
                            isActive = currentSong?.id == song.id,
                            isPlaying = currentSong?.id == song.id && isPlaying,
                            onClick = {
                                viewModel.playSong(song)
                                onSongClick(song)
                            },
                            downloadTask = downloads[song.id],
                            onDownload = { viewModel.download(song) },
                            onAddToQueue = { viewModel.addToQueue(song) },
                        )
                    }

                    if (featuredSongs.size > 5) {
                        item {
                            val allVisible = visibleFeaturedCount >= featuredSongs.size
                            Surface(
                                onClick = {
                                    visibleFeaturedCount = if (allVisible) 5 else (visibleFeaturedCount + 5).coerceAtMost(featuredSongs.size)
                                },
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (allVisible) "Ocultar todo" else "Ver más",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                if (relatedArtists.isNotEmpty()) {
                    item {
                        ArtistSectionHeader(title = "Artistas similares")
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(relatedArtists, key = { it.name }) { related ->
                                RelatedArtistItem(related = related, onClick = { onArtistClick(related.name) })
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(if (currentSong != null) 96.dp else 32.dp)) }
            }
        }

        TopAppBar(
            title = {
                if (isScrolled) {
                    Text(
                        text = artistName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White
                    )
                }
            },
            actions = {
                Box {
                    IconButton(onClick = { showArtistMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opciones del artista", tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White)
                    }
                    DropdownMenu(expanded = showArtistMenu, onDismissRequest = { showArtistMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Copiar enlace") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(artistLink))
                                showArtistMenu = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Compartir") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, artistLink)
                                }, "Compartir artista"))
                                showArtistMenu = false
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = topBarColor,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )

        currentSong?.let { song ->
            PlaybackFraction(viewModel.progress, viewModel.duration) { miniPlayerProgress ->
                MiniPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    isLiked = likedSongs.contains(song.id),
                    isLoading = isLoadingPlayback,
                    progress = miniPlayerProgress,
                    onPlayPause = viewModel::togglePlayPause,
                    onClick = { onSongClick(song) },
                    onToggleLike = { viewModel.toggleLike(song) },
                    onArtistClick = { onArtistClick(song.artist) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun LiveStationCard(station: Song, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(250.dp)
            .clip(shape)
            .background(colors.onSurface.copy(alpha = if (active) 0.14f else 0.07f))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            AsyncImage(
                model = station.thumbnailUrl,
                contentDescription = station.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().background(colors.onSurface.copy(alpha = 0.07f)),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))),
            )
            Box(modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) { LiveBadge() }
        }
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                station.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = colors.onSurface,
            )
            Text(
                station.artist,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Entrada escalonada: aparece con fundido y subiendo desde abajo. */
@Composable
private fun Modifier.staggeredEntrance(
    entered: Boolean,
    delayMillis: Int,
    offset: androidx.compose.ui.unit.Dp = 28.dp,
): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 560, delayMillis = delayMillis, easing = FastOutSlowInEasing),
        label = "artistEntrance",
    )
    val offsetPx = with(LocalDensity.current) { offset.toPx() }
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * offsetPx
    }
}

private fun countLabel(count: Int): String = if (count >= 10) "${count / 5 * 5}+" else "$count"

@Composable
private fun ArtistHeroSection(
    artistName: String,
    heroImage: String,
    header: ArtistHeader?,
    songCount: Int,
    albumCount: Int,
    biography: String?,
    latestAlbum: Album?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRadio: () -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    val surfaceColor = artistBackdrop(heroImage)
    val context = LocalContext.current
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val imageProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "artistHeroImage",
    )

    val heroRequest = remember(heroImage) {
        ImageRequest.Builder(context)
            .data(heroImage)
            .httpHeaders(NetworkHeaders.Builder().apply {
                this["User-Agent"] = "FrikiMusic/1.0 (artist profile image)"
            }.build())
            .allowHardware(false)
            .build()
    }

    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp.coerceIn(420.dp, 600.dp)
    val canPlay = songCount > 0

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .clipToBounds()
                .background(artistFill())
        ) {
            if (heroImage.isNotEmpty()) {
                AsyncImage(
                    model = heroRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    onError = { state -> Log.w("Frikimusic", "No se pudo cargar foto del artista: ${state.result.throwable.message}") },
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            alpha = imageProgress
                            val zoom = 1.12f - 0.12f * imageProgress
                            scaleX = zoom
                            scaleY = zoom
                        }
                )
            } else {
                Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(android.R.drawable.ic_menu_gallery),
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Degradado superior (legibilidad de los iconos) e inferior (fusión con el fondo)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.40f),
                            0.22f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.80f to surfaceColor.copy(alpha = 0.78f),
                            1f to surfaceColor,
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Nombre + insignia de verificado
                Row(
                    modifier = Modifier.staggeredEntrance(entered, delayMillis = 250),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (header?.isVerified == true) {
                        Spacer(Modifier.width(10.dp))
                        VerifiedBadge(size = 26.dp, delayMillis = 650)
                    }
                }

                header?.let { info ->
                    val parts = listOfNotNull(
                        info.monthlyListeners?.let { "$it Oyentes mensuales" },
                        info.subscribers?.let { "$it Suscriptores" },
                    )
                    if (parts.isNotEmpty()) {
                        Text(
                            text = parts.joinToString("  •  "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .staggeredEntrance(entered, delayMillis = 380),
                        )
                    }
                }

                Text(
                    text = listOfNotNull(
                        if (songCount > 0) "${countLabel(songCount)} Canciones" else null,
                        if (albumCount > 0) "${countLabel(albumCount)} Álbumes" else null,
                    ).joinToString("  •  ").ifBlank { "Artista" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .staggeredEntrance(entered, delayMillis = 440),
                )

                // Botones: shuffle · Reproducir · radio
                Row(
                    modifier = Modifier
                        .padding(top = 20.dp, bottom = 12.dp)
                        .staggeredEntrance(entered, delayMillis = 520),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledIconButton(
                        onClick = onShuffle,
                        enabled = canPlay,
                        modifier = Modifier.size(56.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.08f),
                            disabledContentColor = Color.White.copy(alpha = 0.4f),
                        ),
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = "Reproducción aleatoria", modifier = Modifier.size(24.dp))
                    }

                    Button(
                        onClick = onPlay,
                        enabled = canPlay,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                            disabledContainerColor = Color.White.copy(alpha = 0.3f),
                            disabledContentColor = Color.Black.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.height(56.dp).weight(1f),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Reproducir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }

                    FilledIconButton(
                        onClick = onRadio,
                        enabled = canPlay,
                        modifier = Modifier.size(56.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.08f),
                            disabledContentColor = Color.White.copy(alpha = 0.4f),
                        ),
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = "Modo radio", modifier = Modifier.size(24.dp))
                    }
                }
            }
        }

        // Biografía
        biography?.let { text ->
            var expanded by remember(text) { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .staggeredEntrance(entered, delayMillis = 600),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f),
                    textAlign = TextAlign.Center,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .animateContentSize()
                        .clickable { expanded = !expanded },
                )
                Text(
                    text = if (expanded) "Ver menos" else "Ver más",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clickable { expanded = !expanded },
                )
                Text(
                    text = "Información de Wikipedia",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // Último lanzamiento
        latestAlbum?.let { album ->
            Surface(
                onClick = { onAlbumClick(album) },
                shape = RoundedCornerShape(16.dp),
                color = artistFill(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 20.dp)
                    .staggeredEntrance(entered, delayMillis = 680),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = album.thumbnailUrl.artworkAtSize(384),
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(artistFill()),
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ÚLTIMO LANZAMIENTO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            maxLines = 1,
                        )
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Text(
                            text = listOfNotNull(album.type, album.year?.toString()).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FrikiMusicSongItem(
    rank: Int? = null,
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    downloadTask: DownloadTask?,
    onDownload: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isActive) artistFill() else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (rank != null) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(192),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        PlayingEqualizer(
                            color = Color.White,
                            modifier = Modifier.width(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (song.isLive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LiveBadge()
                }
            }
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                if (onAddToQueue != null) {
                    DropdownMenuItem(
                        text = {

                            Text(
                                text = "Añadir a la cola de reproducción",
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.basicMarquee()
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.AddCircleOutline, null) },
                        onClick = {
                            onAddToQueue()
                            showMenu = false
                        },
                    )
                }
                if (!song.isLive) {
                    DropdownMenuItem(
                        text = { Text(if (downloadTask?.state == DownloadState.COMPLETED) "Descargada" else "Descargar") },
                        leadingIcon = { Icon(Icons.Default.Download, null) },
                        enabled = downloadTask?.state != DownloadState.DOWNLOADING && downloadTask?.state != DownloadState.COMPLETED,
                        onClick = { onDownload(); showMenu = false },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Compartir") },
                    leadingIcon = { Icon(Icons.Default.Share, null) },
                    onClick = {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}") }, "Compartir canción"))
                        showMenu = false
                    },
                )
            }
        }
    }
}

@Composable
private fun RelatedArtistItem(related: RelatedArtist, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(96.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AsyncImage(
            model = related.thumbnailUrl.artworkAtSize(192),
            contentDescription = related.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(artistFill())
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = related.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun artistBackdrop(imageUrl: String?): Color {
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val tint by rememberArtworkTint(imageUrl, userAgent = "FrikiMusic/1.0 (artist profile image)")
    val animated by animateColorAsState(
        targetValue = if (dark) tint else surface,
        animationSpec = tween(650),
        label = "artistBackdrop",
    )
    return animated
}

@Composable
private fun artistFill(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)

@Composable
private fun ArtistSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}
