/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.content.Intent
import android.util.Log
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.R
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.ArtistHeader
import com.frikimusic.data.model.DownloadState
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.model.RelatedArtist
import com.frikimusic.data.model.Song
import com.frikimusic.ui.components.MiniPlayer
import com.frikimusic.ui.components.PlaybackFraction
import com.frikimusic.ui.components.PlayingEqualizer
import com.frikimusic.ui.components.SongListSkeleton
import com.frikimusic.ui.components.TestCover
import com.frikimusic.ui.components.TestDisplay
import com.frikimusic.ui.components.TestEdge
import com.frikimusic.ui.components.TestHairline
import com.frikimusic.ui.components.TestKey
import com.frikimusic.ui.components.TestSectionHeading
import com.frikimusic.ui.components.TestSerifItalic
import com.frikimusic.ui.components.TestType
import com.frikimusic.ui.components.VerifiedBadge
import com.frikimusic.ui.components.testInk
import com.frikimusic.ui.components.testReveal
import com.frikimusic.ui.components.testTap
import com.frikimusic.ui.components.testTwoDigits
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.viewmodel.ArtistViewModel
import kotlin.math.PI

private val TestMedallionGray = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.30f, 1.00f, 0.10f, 0f, -64f,
            0.30f, 1.00f, 0.10f, 0f, -64f,
            0.30f, 1.00f, 0.10f, 0f, -64f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private fun testCount(count: Int): String = if (count >= 10) "${count / 5 * 5}+" else "$count"

@Composable
internal fun TestArtistScreen(
    artistName: String,
    onBack: () -> Unit,
    onSongClick: (com.frikimusic.data.model.Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (String) -> Unit,
    modifier: Modifier,
    viewModel: ArtistViewModel,
) {
    LaunchedEffect(artistName) { viewModel.loadArtist(artistName) }

    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val featuredSongs by viewModel.featuredSongs.collectAsStateWithLifecycle()
    val relatedArtists by viewModel.relatedArtists.collectAsStateWithLifecycle()
    val biography by viewModel.biography.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val liveStations by viewModel.liveStations.collectAsStateWithLifecycle()
    val profileImage by viewModel.profileImage.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoadingPlayback by viewModel.isLoadingPlayback.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()

    val ink = testInk()
    val background = MaterialTheme.colorScheme.background
    val latestAlbum = remember(albums) {
        albums.filter { it.year != null }.maxByOrNull { it.year!! } ?: albums.firstOrNull()
    }
    val sampled by rememberArtworkAccentColor(latestAlbum?.thumbnailUrl.orEmpty(), MaterialTheme.colorScheme.primary)
    val animatedSampled by animateColorAsState(sampled, tween(700), label = "testArtistAccent")
    val accent = lerp(ink, animatedSampled, 0.35f)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }
    var visibleFeatured by remember(artistName) { mutableStateOf(5) }
    var bioExpanded by remember(artistName) { mutableStateOf(false) }
    val artistLink = remember(artistName) {
        "https://music.youtube.com/search?q=" + java.net.URLEncoder.encode(artistName, "UTF-8")
    }

    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 }
    }
    val barAlpha by animateFloatAsState(if (scrolled) 1f else 0f, tween(260), label = "testArtistBar")

    val allSongs = remember(songs, featuredSongs) { (songs + featuredSongs).distinctBy { it.id } }
    val canPlay = allSongs.isNotEmpty()
    val heroRequest = remember(profileImage) {
        if (profileImage.isBlank()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(profileImage)
                .httpHeaders(
                    NetworkHeaders.Builder().apply {
                        this["User-Agent"] = "FrikiMusic/1.0 (artist profile image)"
                    }.build(),
                )
                .allowHardware(false)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        ) {
            var no = 0

            item(key = "t_a_hero") {
                TestArtistHero(
                    artistName = artistName,
                    photo = heroRequest,
                    header = header,
                    songCount = allSongs.size,
                    albumCount = albums.size,
                    canPlay = canPlay,
                    accent = accent,
                    onPlay = { viewModel.playAll(shuffle = false) },
                    onShuffle = { viewModel.playAll(shuffle = true) },
                    onRadio = { viewModel.startRadio() },
                )
            }

            val bio = biography?.description
            if (!bio.isNullOrBlank()) {
                val n = ++no
                item(key = "t_a_bio") {
                    Column(Modifier.padding(top = 48.dp)) {
                        TestSectionHeading(number = n, title = "Semblanza", accent = accent, kicker = "Wikipedia")
                        Spacer(Modifier.height(18.dp))
                        Column(
                            modifier = Modifier
                                .padding(horizontal = TestEdge)
                                .testReveal(),
                        ) {
                            Text(
                                text = "“",
                                style = TextStyle(
                                    fontFamily = TestDisplay,
                                    fontWeight = FontWeight.W300,
                                    fontSize = 64.sp,
                                    lineHeight = 44.sp,
                                ),
                                color = accent,
                            )
                            Text(
                                text = bio,
                                style = TestType.aside.copy(fontSize = 17.sp, lineHeight = 27.sp),
                                color = ink.copy(alpha = 0.82f),
                                maxLines = if (bioExpanded) Int.MAX_VALUE else 6,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .animateContentSize()
                                    .testTap { bioExpanded = !bioExpanded },
                            )
                            Text(
                                text = if (bioExpanded) "VER MENOS" else "LEER MÁS",
                                style = TestType.labelLarge,
                                color = accent,
                                modifier = Modifier
                                    .testTap { bioExpanded = !bioExpanded }
                                    .padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                    }
                }
            }

            if (isLoading && songs.isEmpty()) {
                item(key = "t_a_loading") {
                    SongListSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        rows = 5,
                    )
                }
            } else if (songs.isEmpty() && !isLoading) {
                item(key = "t_a_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No se encontraron canciones",
                            style = TestType.aside.copy(fontSize = 18.sp),
                            color = ink.copy(alpha = 0.6f),
                        )
                        TextButton(onClick = { viewModel.loadArtist(artistName) }) {
                            Text("REINTENTAR", style = TestType.labelLarge, color = accent)
                        }
                    }
                }
            } else {
                if (liveStations.isNotEmpty()) {
                    val n = ++no
                    item(key = "t_a_live_head") {
                        TestSectionHeading(
                            number = n,
                            title = "En directo",
                            accent = accent,
                            modifier = Modifier.padding(top = 48.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(liveStations, key = { _, station -> "t_a_live_${station.id}" }) { index, station ->
                        TestArtistSongRow(
                            rank = index + 1,
                            song = station,
                            active = currentSong?.id == station.id,
                            playing = currentSong?.id == station.id && isPlaying,
                            accent = accent,
                            downloadTask = null,
                            onClick = {
                                viewModel.playSong(station)
                                onSongClick(station)
                            },
                            onQueue = { viewModel.addToQueue(station) },
                            onDownload = null,
                        )
                    }
                }

                val n = ++no
                item(key = "t_a_top_head") {
                    TestSectionHeading(
                        number = n,
                        title = "Top canciones",
                        accent = accent,
                        kicker = "Lo más escuchado",
                        modifier = Modifier.padding(top = 48.dp, bottom = 6.dp),
                    )
                }
                itemsIndexed(songs.take(5), key = { _, song -> "t_a_top_${song.id}" }) { index, song ->
                    TestArtistSongRow(
                        rank = index + 1,
                        song = song,
                        active = currentSong?.id == song.id,
                        playing = currentSong?.id == song.id && isPlaying,
                        accent = accent,
                        downloadTask = downloads[song.id],
                        onClick = {
                            viewModel.playSong(song)
                            onSongClick(song)
                        },
                        onQueue = { viewModel.addToQueue(song) },
                        onDownload = { viewModel.download(song) },
                    )
                }

                if (albums.isNotEmpty()) {
                    val na = ++no
                    item(key = "t_a_albums") {
                        Column(Modifier.padding(top = 48.dp)) {
                            TestSectionHeading(
                                number = na,
                                title = "Álbumes y sencillos",
                                accent = accent,
                                kicker = albums.size.toString(),
                            )
                            Spacer(Modifier.height(22.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = TestEdge),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                itemsIndexed(albums, key = { _, album -> "t_a_album_${album.id}" }) { _, album ->
                                    Column(
                                        modifier = Modifier
                                            .width(148.dp)
                                            .testTap { onAlbumClick(album) },
                                    ) {
                                        TestCover(
                                            url = album.thumbnailUrl,
                                            modifier = Modifier.size(148.dp),
                                            corner = 2.dp,
                                            pixels = 512,
                                            description = album.title,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = album.title,
                                            style = TestType.cardTitle,
                                            color = ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = listOfNotNull(album.type, album.year?.toString())
                                                .joinToString(" · ")
                                                .uppercase(),
                                            style = TestType.label,
                                            color = ink.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (featuredSongs.isNotEmpty()) {
                    val nf = ++no
                    item(key = "t_a_feat_head") {
                        TestSectionHeading(
                            number = nf,
                            title = "Participaciones",
                            accent = accent,
                            kicker = "FT",
                            modifier = Modifier.padding(top = 48.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(
                        featuredSongs.take(visibleFeatured),
                        key = { _, song -> "t_a_feat_${song.id}" },
                    ) { index, song ->
                        TestArtistSongRow(
                            rank = index + 1,
                            song = song,
                            active = currentSong?.id == song.id,
                            playing = currentSong?.id == song.id && isPlaying,
                            accent = accent,
                            downloadTask = downloads[song.id],
                            onClick = {
                                viewModel.playSong(song)
                                onSongClick(song)
                            },
                            onQueue = { viewModel.addToQueue(song) },
                            onDownload = { viewModel.download(song) },
                        )
                    }
                    if (featuredSongs.size > 5) {
                        item(key = "t_a_feat_more") {
                            val allVisible = visibleFeatured >= featuredSongs.size
                            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (allVisible) "OCULTAR" else "VER MÁS",
                                    style = TestType.labelLarge,
                                    color = accent,
                                    modifier = Modifier
                                        .testTap {
                                            visibleFeatured = if (allVisible) 5 else (visibleFeatured + 5).coerceAtMost(featuredSongs.size)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }

                if (relatedArtists.isNotEmpty()) {
                    val nr = ++no
                    item(key = "t_a_related") {
                        Column(Modifier.padding(top = 48.dp)) {
                            TestSectionHeading(
                                number = nr,
                                title = "Artistas afines",
                                accent = accent,
                                kicker = "Si te gusta este sonido",
                            )
                            Spacer(Modifier.height(22.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = TestEdge),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(relatedArtists, key = { _, related -> "t_a_rel_${related.name}" }) { index, related ->
                                    TestRelatedPortrait(
                                        related = related,
                                        index = index,
                                        onClick = { onArtistClick(related.name) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "t_a_end") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 56.dp)
                            .testReveal(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.width(28.dp).height(0.75.dp).background(accent))
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Todo vuelve a empezar.",
                            style = TestType.aside,
                            color = ink.copy(alpha = 0.5f),
                        )
                    }
                }
                item(key = "t_a_bottom") {
                    Spacer(Modifier.height(if (currentSong != null) 120.dp else 48.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(background.copy(alpha = 0.94f * barAlpha))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TestKey(onClick = onBack, size = 38.dp, description = "Volver") {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
            }
            Text(
                text = artistName,
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W500,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                ),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .graphicsLayer { alpha = barAlpha },
            )
            Box {
                TestKey(onClick = { menuOpen = true }, size = 38.dp, description = "Opciones del artista") {
                    Icon(Icons.Default.MoreVert, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Copiar enlace") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                        onClick = {
                            clipboard.setText(AnnotatedString(artistLink))
                            menuOpen = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Compartir") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, artistLink)
                                    },
                                    "Compartir artista",
                                ),
                            )
                            menuOpen = false
                        },
                    )
                }
            }
        }

        if (barAlpha > 0.01f) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 54.dp)
                    .graphicsLayer { alpha = barAlpha },
            ) {
                TestHairline(alpha = 0.12f)
            }
        }

        currentSong?.let { song ->
            PlaybackFraction(viewModel.progress, viewModel.duration) { fraction ->
                MiniPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    isLiked = likedSongs.contains(song.id),
                    isLoading = isLoadingPlayback,
                    progress = fraction,
                    onPlayPause = viewModel::togglePlayPause,
                    onClick = { onSongClick(song) },
                    onToggleLike = { viewModel.toggleLike(song) },
                    onArtistClick = { onArtistClick(song.artist) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun TestArtistHero(
    artistName: String,
    photo: ImageRequest?,
    header: ArtistHeader?,
    songCount: Int,
    albumCount: Int,
    canPlay: Boolean,
    accent: Color,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRadio: () -> Unit,
) {
    val ink = testInk()
    val onInk = MaterialTheme.colorScheme.background
    val bottomText = listOfNotNull(
        if (songCount > 0) "${testCount(songCount)} CANCIONES" else null,
        if (albumCount > 0) "${testCount(albumCount)} ÁLBUMES" else null,
    ).joinToString(" · ").ifBlank { "ARTISTA" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestMedallion(
            photo = photo,
            initial = artistName.firstOrNull()?.uppercase().orEmpty(),
            topText = artistName.uppercase(),
            bottomText = bottomText,
        )
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier
                .padding(horizontal = TestEdge)
                .testReveal(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = artistName,
                style = TestType.masthead.copy(fontSize = 46.sp, lineHeight = 48.sp),
                color = ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (header?.isVerified == true) {
                Spacer(Modifier.width(10.dp))
                VerifiedBadge(size = 22.dp, color = ink, checkColor = onInk)
            }
        }
        val listeners = header?.monthlyListeners
        val subscribers = header?.subscribers
        if (listeners != null || subscribers != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = listOfNotNull(
                    listeners?.let { "$it OYENTES" },
                    subscribers?.let { "$it SUSCRIPTORES" },
                ).joinToString("  ·  "),
                style = TestType.label,
                color = ink.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = TestEdge),
            )
        }
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TestEdge)
                .testReveal(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TestKey(onClick = onShuffle, size = 52.dp, description = "Reproducción aleatoria") {
                Icon(Icons.Default.Shuffle, contentDescription = null, tint = ink.copy(alpha = if (canPlay) 1f else 0.4f), modifier = Modifier.size(21.dp))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (canPlay) ink else ink.copy(alpha = 0.3f))
                    .testTap { if (canPlay) onPlay() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = onInk, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = "REPRODUCIR", style = TestType.labelLarge.copy(letterSpacing = 0.22.em), color = onInk)
            }
            TestKey(onClick = onRadio, size = 52.dp, description = "Iniciar radio") {
                Icon(Icons.Outlined.Radio, contentDescription = null, tint = ink.copy(alpha = if (canPlay) 1f else 0.4f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

private fun DrawScope.ringText(
    measurer: TextMeasurer,
    text: String,
    baseStyle: TextStyle,
    fontPx: Float,
    center: Offset,
    radius: Float,
    centerAngle: Float,
    maxSweep: Float,
    color: Color,
) {
    fun layouts(px: Float) = text.map { measurer.measure(it.toString(), baseStyle.copy(fontSize = px.toSp())) }
    var px = fontPx
    var glyphs = layouts(px)
    val gapFor = { size: Float -> size * 0.16f }
    fun sweep(list: List<androidx.compose.ui.text.TextLayoutResult>, size: Float): Float =
        list.sumOf { ((it.size.width + gapFor(size)) / radius).toDouble() }.toFloat() * (180f / PI.toFloat())
    val total = sweep(glyphs, px)
    if (total > maxSweep) {
        px *= maxSweep / total
        glyphs = layouts(px)
    }
    var angle = centerAngle - sweep(glyphs, px) / 2f
    glyphs.forEach { glyph ->
        val width = glyph.size.width.toFloat()
        val advance = (width + gapFor(px)) / radius * (180f / PI.toFloat())
        val mid = angle + advance / 2f
        rotate(mid, pivot = center) {
            drawText(
                textLayoutResult = glyph,
                color = color,
                topLeft = Offset(center.x - width / 2f, center.y - radius - glyph.firstBaseline),
            )
        }
        angle += advance
    }
}

@Composable
private fun TestMedallion(
    photo: ImageRequest?,
    initial: String,
    topText: String,
    bottomText: String,
) {
    val ink = testInk()
    val background = MaterialTheme.colorScheme.background
    val measurer = rememberTextMeasurer()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val sweep by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(1_500, easing = FastOutSlowInEasing),
        label = "testMedallionSweep",
    )
    val reveal by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(1_100, delayMillis = 350, easing = FastOutSlowInEasing),
        label = "testMedallionReveal",
    )
    val textStyle = TextStyle(
        fontFamily = TestDisplay,
        fontWeight = FontWeight.W500,
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val side = (maxWidth - 36.dp).coerceAtMost(360.dp)
        Box(modifier = Modifier.size(side)) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(side * 0.58f)
                    .graphicsLayer {
                        alpha = reveal
                        val zoom = 1.12f - 0.12f * reveal
                        scaleX = zoom
                        scaleY = zoom
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) {
                    AsyncImage(
                        model = photo,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        colorFilter = TestMedallionGray,
                        onError = { state -> Log.w("Frikimusic", "No se pudo cargar foto del artista: ${state.result.throwable.message}") },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = initial,
                        style = TextStyle(
                            fontFamily = TestSerifItalic,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.W400,
                            fontSize = 96.sp,
                        ),
                        color = ink.copy(alpha = 0.7f),
                    )
                }
                Canvas(Modifier.fillMaxSize()) {
                    val step = 3.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = background.copy(alpha = 0.26f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                        y += step
                    }
                    drawRect(
                        Brush.radialGradient(
                            0.52f to Color.Transparent,
                            1f to background.copy(alpha = 0.96f),
                            center = center,
                            radius = size.minDimension * 0.58f,
                        ),
                    )
                }
            }
            Image(
                painter = painterResource(R.drawable.test_laurel),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ink),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = side * 0.92f * 0.018f)
                    .size(side * 0.92f)
                    .graphicsLayer {
                        alpha = reveal
                        val zoom = 0.9f + 0.1f * reveal
                        scaleX = zoom
                        scaleY = zoom
                    },
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f - 2.dp.toPx()
                val outer = r
                val inner = r * 0.885f
                drawArc(
                    color = ink.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = Offset(c.x - outer, c.y - outer),
                    size = Size(outer * 2f, outer * 2f),
                    style = Stroke(width = 1.3.dp.toPx()),
                )
                drawArc(
                    color = ink.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = Offset(c.x - inner, c.y - inner),
                    size = Size(inner * 2f, inner * 2f),
                    style = Stroke(width = 2.6.dp.toPx()),
                )
                if (reveal > 0.02f) {
                    val textColor = ink.copy(alpha = reveal)
                    val band = outer - inner
                    ringText(
                        measurer = measurer,
                        text = topText,
                        baseStyle = textStyle,
                        fontPx = band * 0.78f,
                        center = c,
                        radius = inner + band * 0.2f,
                        centerAngle = 48f,
                        maxSweep = 104f,
                        color = textColor,
                    )
                    ringText(
                        measurer = measurer,
                        text = bottomText,
                        baseStyle = textStyle,
                        fontPx = band * 0.78f,
                        center = c,
                        radius = inner + band * 0.2f,
                        centerAngle = 228f,
                        maxSweep = 104f,
                        color = textColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun TestArtistSongRow(
    rank: Int,
    song: Song,
    active: Boolean,
    playing: Boolean,
    accent: Color,
    downloadTask: DownloadTask?,
    onClick: () -> Unit,
    onQueue: () -> Unit,
    onDownload: (() -> Unit)?,
) {
    val ink = testInk()
    var menu by remember { mutableStateOf(false) }
    val downloaded = downloadTask?.state == DownloadState.COMPLETED
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onLongClick = { menu = true }, onClick = onClick)
                .padding(start = TestEdge, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W300,
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                ),
                color = if (active) accent else ink.copy(alpha = 0.4f),
                modifier = Modifier.width(40.dp),
                maxLines = 1,
            )
            TestCover(
                url = song.thumbnailUrl,
                modifier = Modifier.size(50.dp),
                corner = 2.dp,
                pixels = 192,
                description = song.title,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = TestType.title,
                    color = if (active) accent else ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (downloaded) "DESCARGADA" else song.artist,
                    style = if (downloaded) TestType.label else TestType.aside,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active && playing) {
                PlayingEqualizer(color = accent, modifier = Modifier.padding(horizontal = 6.dp).width(14.dp))
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Más opciones",
                        tint = ink.copy(alpha = 0.55f),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Añadir a la cola") },
                        leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                        onClick = { menu = false; onQueue() },
                    )
                    if (onDownload != null) {
                        DropdownMenuItem(
                            text = { Text(if (downloaded) "Descargada" else "Descargar") },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = { menu = false; if (!downloaded) onDownload() },
                        )
                    }
                }
            }
        }
        TestHairline(modifier = Modifier.padding(start = TestEdge + 54.dp, end = TestEdge), alpha = 0.08f)
    }
}

@Composable
private fun TestRelatedPortrait(
    related: RelatedArtist,
    index: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(116.dp)
            .height(156.dp)
            .testTap(onClick = onClick),
    ) {
        TestCover(
            url = related.thumbnailUrl,
            modifier = Modifier.fillMaxSize(),
            corner = 2.dp,
            pixels = 384,
            grayscale = true,
            description = related.name,
        )
        Text(
            text = testTwoDigits(index + 1),
            style = TestType.mono.copy(fontSize = 9.sp),
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
        Text(
            text = related.name.uppercase(),
            style = TestType.label.copy(letterSpacing = 0.14.em),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .padding(start = 9.dp, end = 9.dp, top = 28.dp, bottom = 9.dp),
        )
    }
}
