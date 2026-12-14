/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.frikimusic.canvas.CanvasNetworkAccess
import okhttp3.OkHttpClient

private const val VIDEO_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"

@UnstableApi
class CanvasWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = CanvasEngine()

    inner class CanvasEngine : Engine() {
        private var player: ExoPlayer? = null
        private var client: OkHttpClient? = null
        private var visible = false
        private var surfaceReady = false
        private var loadedUri: String? = null
        private var receiverRegistered = false

        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                loadCanvas(force = true)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            ContextCompat.registerReceiver(
                this@CanvasWallpaperService,
                receiver,
                IntentFilter(CanvasWallpaperController.ACTION_UPDATE),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            loadCanvas(force = false)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (player == null) loadCanvas(force = false)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            val current = player
            if (current == null) {
                if (isVisible) loadCanvas(force = false)
            } else {
                current.playWhenReady = isVisible
            }
        }

        override fun onDestroy() {
            releasePlayer()
            if (receiverRegistered) {
                runCatching { unregisterReceiver(receiver) }
                receiverRegistered = false
            }
            super.onDestroy()
        }

        private fun loadCanvas(force: Boolean) {
            if (!surfaceReady) return
            val video = CanvasWallpaperController.currentVideo(this@CanvasWallpaperService) ?: return
            if (!force && player != null && video.uri == loadedUri) return
            releasePlayer()
            runCatching {
                val factory = mediaSourceFactory(video)
                val exo = ExoPlayer.Builder(this@CanvasWallpaperService)
                    .setMediaSourceFactory(factory)
                    .setRenderersFactory(DefaultRenderersFactory(this@CanvasWallpaperService).setEnableDecoderFallback(true))
                    .build()
                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
                exo.volume = 0f
                exo.repeatMode = Player.REPEAT_MODE_ONE
                exo.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                exo.setVideoSurface(surfaceHolder.surface)
                exo.setMediaItem(
                    MediaItem.Builder()
                        .setUri(video.uri)
                        .apply { video.mimeType?.let { setMimeType(it) } }
                        .build(),
                )
                exo.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        CanvasWallpaperController.setStatus("Error al reproducir el video: ${error.errorCodeName}")
                        if (player === exo) releasePlayer()
                    }

                    override fun onRenderedFirstFrame() {
                        CanvasWallpaperController.setStatus("Reproduciendo el fondo animado")
                    }
                })
                exo.playWhenReady = visible
                exo.prepare()
                player = exo
                loadedUri = video.uri
            }.onFailure { error ->
                CanvasWallpaperController.setStatus("No se pudo iniciar el video: ${error.message.orEmpty()}")
                releasePlayer()
            }
        }

        private fun mediaSourceFactory(video: WallpaperVideo): DefaultMediaSourceFactory {
            val source = video.source
            if (source == null) return DefaultMediaSourceFactory(this@CanvasWallpaperService)
            val http = OkHttpClient.Builder()
                .addInterceptor { chain -> CanvasNetworkAccess.intercept(chain, source) }
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("User-Agent", VIDEO_USER_AGENT).build())
                }
                .build()
            client = http
            return DefaultMediaSourceFactory(
                DefaultDataSource.Factory(this@CanvasWallpaperService, OkHttpDataSource.Factory(http)),
            )
        }

        private fun releasePlayer() {
            val current = player
            player = null
            loadedUri = null
            client?.dispatcher?.cancelAll()
            client = null
            if (current == null) return
            runCatching {
                current.clearVideoSurface()
                current.release()
            }
        }
    }
}
