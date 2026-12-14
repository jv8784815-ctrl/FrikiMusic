/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import com.frikimusic.canvas.CanvasPlaybackRequest
import com.frikimusic.canvas.CanvasSource
import com.frikimusic.canvas.CanvasVideo
import com.frikimusic.data.model.Song
import com.frikimusic.ui.viewmodel.CanvasPlaybackState
import com.frikimusic.ui.viewmodel.CanvasPlaybackViewModel
import com.frikimusic.util.MemoryProfile
import kotlinx.coroutines.delay
import java.util.Locale

private const val CANVAS_FADE_MS = 700
private const val CANVAS_STUCK_MS = 4_000L

private data class CanvasLayerSpec(
    val source: CanvasSource,
    val primary: String?,
    val fallback: String?,
) {
    val key: String = (primary?.takeIf { it.isNotBlank() } ?: fallback).orEmpty().trim()
}

private fun CanvasVideo.toSpec(preferVertical: Boolean): CanvasLayerSpec? {
    val primary: String?
    val fallback: String?
    if (preferVertical && (!animatedVertical.isNullOrBlank() || !videoUrlVertical.isNullOrBlank())) {
        primary = animatedVertical ?: videoUrlVertical
        fallback = videoUrlVertical
    } else {
        primary = animated ?: videoUrl
        fallback = videoUrl
    }
    if (primary.isNullOrBlank() && fallback.isNullOrBlank()) return null
    return CanvasLayerSpec(source, primary, fallback)
}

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
    val nextVideo by viewModel.nextVideo.collectAsStateWithLifecycle()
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

    val current = (state as? CanvasPlaybackState.Success)?.video?.toSpec(preferVertical)
    val settled = state !is CanvasPlaybackState.Loading
    val nextSpec = if (MemoryProfile.isLow) null else nextVideo?.toSpec(preferVertical)

    var shown by remember { mutableStateOf<CanvasLayerSpec?>(null) }
    var leaving by remember { mutableStateOf<CanvasLayerSpec?>(null) }
    var leavingFades by remember { mutableStateOf(false) }
    var readyKeys by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(current, settled) {
        if (!settled) return@LaunchedEffect
        val before = shown
        if (before?.key == current?.key) return@LaunchedEffect
        leaving = before
        leavingFades = current == null
        shown = current
    }

    val shownReady = shown?.key?.let { it in readyKeys } ?: false
    LaunchedEffect(leaving?.key, shown?.key, shownReady) {
        val old = leaving ?: return@LaunchedEffect
        if (shown != null && !shownReady) {
            delay(CANVAS_STUCK_MS)
            leavingFades = true
        }
        delay(CANVAS_FADE_MS + 150L)
        if (leaving?.key == old.key) leaving = null
    }

    val needed = listOfNotNull(leaving, shown, nextSpec).distinctBy { it.key }
    val order = remember { ArrayList<CanvasLayerSpec>() }
    order.removeAll { existing -> needed.none { it.key == existing.key } }
    needed.forEach { spec -> if (order.none { it.key == spec.key }) order.add(spec) }

    if (order.isEmpty()) return

    Box(modifier = modifier) {
        order.forEach { spec ->
            key(spec.key) {
                val role = when (spec.key) {
                    shown?.key -> 2
                    leaving?.key -> 1
                    else -> 0
                }
                CanvasArtworkPlayer(
                    source = spec.source,
                    primaryUrl = spec.primary,
                    fallbackUrl = spec.fallback,
                    isPlaying = isPlaying && role > 0,
                    modifier = Modifier.fillMaxSize().zIndex(role.toFloat()),
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    visible = role == 2 || (role == 1 && !leavingFades),
                    fadeMillis = CANVAS_FADE_MS,
                    onFirstFrame = { readyKeys = readyKeys + spec.key },
                )
            }
        }
        if (scrimAlpha > 0f && (shown != null || leaving != null)) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha)).zIndex(3f))
        }
    }
}
