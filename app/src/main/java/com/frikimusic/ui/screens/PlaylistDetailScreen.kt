/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.PlaylistSource
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.components.SongListSkeleton
import com.frikimusic.ui.components.SongItem
import com.frikimusic.ui.viewmodel.PlaylistDetailViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    title: String,
    thumbnailUrl: String,
    source: PlaylistSource = PlaylistSource.YOUTUBE,
    onBack: () -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val current by viewModel.currentSong.collectAsStateWithLifecycle()
    val playing by viewModel.isPlaying.collectAsStateWithLifecycle()
    val cover = songs.firstOrNull()?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: thumbnailUrl

    LaunchedEffect(playlistId) { viewModel.load(playlistId, source) }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val isScrolled by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemScrollOffset > 100 || listState.firstVisibleItemIndex > 0 }
    }
    val topBarColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isScrolled) surfaceColor else Color.Transparent,
        label = "playlistTopBarColor",
    )

    Box(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                PlaylistHeader(
                    title = title,
                    songs = songs,
                    cover = cover,
                    enabled = songs.isNotEmpty(),
                    onPlay = viewModel::playInOrder,
                    onShuffle = viewModel::playRandom,
                )
            }
            if (loading) {
                item { SongListSkeleton(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), rows = 6) }
            }
            items(songs, key = { it.id }) { song ->
                SongItem(song, current?.id == song.id && playing, { viewModel.play(song) }, modifier = Modifier.animateItem(), onAddToQueue = { viewModel.addToQueue(song) })
            }
        }

        TopAppBar(
            title = { if (isScrolled) Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = if (isScrolled) MaterialTheme.colorScheme.onSurface else Color.White,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = topBarColor,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlaylistHeader(
    title: String,
    songs: List<com.frikimusic.data.model.Song>,
    cover: String,
    enabled: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val accentColor by com.frikimusic.ui.theme.rememberArtworkAccentColor(cover, fallback = MaterialTheme.colorScheme.primary)
    val animatedBackground by androidx.compose.animation.animateColorAsState(
        targetValue = accentColor,
        animationSpec = androidx.compose.animation.core.tween(650),
        label = "playlistHeroColor",
    )
    val onBackground = com.frikimusic.ui.theme.onAccentColor(animatedBackground, 0.48f)
    val totalSeconds = songs.sumOf { it.durationSeconds }
    val pillContainer = onBackground.copy(alpha = 0.14f)

    Box(modifier = Modifier.fillMaxWidth().background(animatedBackground)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.75f to Color.Transparent, 1f to surfaceColor))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 88.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = cover.artworkAtSize(768),
                contentDescription = "Portada de $title",
                modifier = Modifier
                    .size(220.dp)
                    .androidShadow()
                    .clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = onBackground,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 20.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                com.frikimusic.ui.components.MetaPill("${songs.size} canciones", onBackground, pillContainer)
                val duration = com.frikimusic.ui.components.formatTotalDuration(totalSeconds)
                if (duration.isNotEmpty()) com.frikimusic.ui.components.MetaPill(duration, onBackground, pillContainer)
            }
            com.frikimusic.ui.components.CollectionActionButtons(
                enabled = enabled,
                primaryColor = onBackground,
                onPrimaryColor = animatedBackground,
                secondaryColor = pillContainer,
                onSecondaryColor = onBackground,
                onPlay = onPlay,
                onShuffle = onShuffle,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
    }
}

private fun Modifier.androidShadow(): Modifier =
    this.shadow(elevation = 20.dp, shape = RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black)
