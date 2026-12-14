/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.view.LayoutInflater
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.frikimusic.R
import com.frikimusic.canvas.CanvasNetworkAccess
import com.frikimusic.canvas.CanvasSource
import com.frikimusic.util.MemoryProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import java.util.Locale

private const val RECHECK_INTERVAL_MS = 1_000L
private const val FAILURE_WINDOW_MS = 5_000L
private const val VIDEO_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"

@UnstableApi
@Composable
fun CanvasArtworkPlayer(
    source: CanvasSource?,
    primaryUrl: String?,
    fallbackUrl: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    visible: Boolean = true,
    fadeMillis: Int = 300,
    onFirstFrame: () -> Unit = {},
) {
    val provider = source ?: return
    val context = LocalContext.current
    val owner = remember(context) { context.lifecycleOwnerOrNull() }
    val primary = primaryUrl.cleanedUrl()
    val fallback = fallbackUrl.cleanedUrl()?.takeUnless { it == primary }
    val startingUrl = primary ?: fallback ?: return

    var activeUrl by remember(startingUrl) { mutableStateOf(startingUrl) }
    var frameAvailable by remember(startingUrl) { mutableStateOf(false) }
    var failed by remember(startingUrl) { mutableStateOf(false) }
    val requestedPlayback by rememberUpdatedState(isPlaying)
    val foreground = remember(owner) {
        { owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true }
    }

    val client = remember(provider) {
        OkHttpClient.Builder()
            .addInterceptor { chain -> CanvasNetworkAccess.intercept(chain, provider) }
            .addInterceptor { chain ->
                val request = chain.request().newBuilder().header("User-Agent", VIDEO_USER_AGENT).build()
                chain.proceed(request)
            }
            .build()
    }
    val sourceFactory = remember(client, context) {
        val data = OkHttpDataSource.Factory(client)
        DefaultMediaSourceFactory(DefaultDataSource.Factory(context, data))
    }
    val renderers = remember(context) { DefaultRenderersFactory(context).setEnableDecoderFallback(true) }
    val player = remember(startingUrl, sourceFactory, renderers) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(sourceFactory)
            .setRenderersFactory(renderers)
            .apply {
                if (MemoryProfile.isLow) {
                    setLoadControl(
                        DefaultLoadControl.Builder()
                            .setBufferDurationsMs(2_000, 8_000, 1_000, 2_000)
                            .setTargetBufferBytes(6 * 1024 * 1024)
                            .build(),
                    )
                }
            }
            .build()
            .apply {
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = isPlaying
            }
    }

    LaunchedEffect(player, isPlaying, failed, owner) {
        if (!isPlaying || failed || !foreground()) player.pause() else player.keepCanvasRunning()
    }

    LaunchedEffect(player, activeUrl, primary, fallback, isPlaying, owner) {
        if (!isPlaying || primary == null || fallback == null || activeUrl != primary) return@LaunchedEffect
        var lastPosition = player.currentPosition
        var stagnantMillis = 0L
        while (isActive && activeUrl == primary && isPlaying) {
            delay(RECHECK_INTERVAL_MS)
            if (!foreground()) {
                stagnantMillis = 0L
                lastPosition = player.currentPosition
                continue
            }
            val position = player.currentPosition
            val advancing = player.playbackState == Player.STATE_READY && player.isPlaying && position != lastPosition
            stagnantMillis = if (advancing) 0L else stagnantMillis + RECHECK_INTERVAL_MS
            if (stagnantMillis >= FAILURE_WINDOW_MS) {
                activeUrl = fallback
                frameAvailable = false
                return@LaunchedEffect
            }
            lastPosition = position
        }
    }

    DisposableEffect(player, owner, client) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!failed && player.playerError == null) {
                    player.prepare()
                    if (requestedPlayback) player.keepCanvasRunning() else player.pause()
                }
                Lifecycle.Event.ON_STOP -> {
                    player.stop()
                    client.dispatcher.cancelAll()
                }
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    DisposableEffect(player, primary, fallback, owner) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                frameAvailable = false
                if (activeUrl == primary && fallback != null) {
                    activeUrl = fallback
                } else {
                    failed = true
                    player.stop()
                }
            }

            override fun onRenderedFirstFrame() {
                frameAvailable = true
                if (foreground() && requestedPlayback && !failed && player.playerError == null) {
                    player.keepCanvasRunning()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) = restoreRequestedPlayback()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = restoreRequestedPlayback()
            override fun onIsPlayingChanged(isPlaying: Boolean) = restoreRequestedPlayback()

            private fun restoreRequestedPlayback() {
                if (foreground() && requestedPlayback && !failed && player.playerError == null) {
                    player.keepCanvasRunning()
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, activeUrl, primary, fallback, owner) {
        val url = activeUrl.trim()
        frameAvailable = false
        failed = false
        player.stop()
        player.setMediaItem(MediaItem.Builder().setUri(url).setMimeType(url.mediaType(primary, fallback)).build())
        if (foreground()) {
            player.prepare()
            if (requestedPlayback) player.keepCanvasRunning() else player.pause()
        }
    }

    DisposableEffect(player, client) {
        onDispose {
            player.release()
            client.dispatcher.cancelAll()
        }
    }

    val firstFrameCallback by rememberUpdatedState(onFirstFrame)
    LaunchedEffect(frameAvailable) {
        if (frameAvailable) firstFrameCallback()
    }
    val opacity by animateFloatAsState(
        targetValue = if (frameAvailable && visible) 1f else 0f,
        animationSpec = tween(durationMillis = fadeMillis),
        label = "canvasAlpha",
    )
    AndroidView(
        modifier = modifier.alpha(opacity),
        factory = { viewContext ->
            (LayoutInflater.from(viewContext).inflate(R.layout.canvas_player_view, null) as PlayerView).apply {
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                this.resizeMode = resizeMode
                this.player = player
            }
        },
        update = { view ->
            view.resizeMode = resizeMode
            if (view.player !== player) view.player = player
        },
        onRelease = { view -> view.player = null },
    )
}

private fun String?.cleanedUrl(): String? = this?.trim()?.takeIf(String::isNotEmpty)

private fun String.mediaType(primary: String?, fallback: String?): String {
    val normalized = lowercase(Locale.ROOT)
    return when {
        normalized.contains("m3u8") -> MimeTypes.APPLICATION_M3U8
        normalized.contains("mp4") -> MimeTypes.VIDEO_MP4
        this == primary -> MimeTypes.APPLICATION_M3U8
        this == fallback -> MimeTypes.VIDEO_MP4
        else -> MimeTypes.APPLICATION_M3U8
    }
}

private tailrec fun Context.lifecycleOwnerOrNull(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.lifecycleOwnerOrNull()
    else -> null
}

@UnstableApi
private fun ExoPlayer.keepCanvasRunning() {
    if (playbackState == Player.STATE_ENDED) seekTo(0)
    if (playbackState == Player.STATE_IDLE && mediaItemCount > 0) prepare()
    play()
}
