package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import com.frikimusic.canvas.CanvasPlaybackRequest
import com.frikimusic.data.model.Song
import com.frikimusic.ui.viewmodel.CanvasPlaybackState
import com.frikimusic.ui.viewmodel.CanvasPlaybackViewModel
import java.util.Locale

@Composable
fun PlayerCanvasLayer(
    song: Song,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    preferVertical: Boolean = false,
    scrimAlpha: Float = 0f,
    viewModel: CanvasPlaybackViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val storefront = remember {
        Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
    }

    LaunchedEffect(song.id, song.title, song.artist, storefront) {
        viewModel.setRequest(
            CanvasPlaybackRequest(
                mediaId = song.id,
                title = song.title,
                artist = song.artist,
                storefront = storefront,
                requireVertical = false,
            )
        )
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.setRequest(null) }
    }

    val success = state as? CanvasPlaybackState.Success ?: return
    val video = success.video
    val primary: String?
    val fallback: String?
    if (preferVertical && (!video.animatedVertical.isNullOrBlank() || !video.videoUrlVertical.isNullOrBlank())) {
        primary = video.animatedVertical ?: video.videoUrlVertical
        fallback = video.videoUrlVertical
    } else {
        primary = video.animated ?: video.videoUrl
        fallback = video.videoUrl
    }
    if (primary.isNullOrBlank() && fallback.isNullOrBlank()) return

    Box(modifier = modifier) {
        CanvasArtworkPlayer(
            source = video.source,
            primaryUrl = primary,
            fallbackUrl = fallback,
            isPlaying = isPlaying,
            modifier = Modifier.fillMaxSize(),
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
        )
        if (scrimAlpha > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha)))
        }
    }
}
