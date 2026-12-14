/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import coil3.SingletonImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import androidx.palette.graphics.Palette
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object PlayerWidgetUpdater {

    private const val WIDGET_ARTWORK_SIZE = 768
    private const val DOMINANT_COLOR_SAMPLE_AREA = 12 * 1024
    private const val WIDGET_FALLBACK_COLOR = 0xFF121212.toInt()
    private const val MIN_RENDER_INTERVAL_MS = 1_000L

    private data class RenderState(
        val songId: String?,
        val title: String,
        val artist: String,
        val lyric: String,
        val isPlaying: Boolean,
        val progressSecond: Long,
        val durationSecond: Long,
    )

    private val updateMutex = Mutex()
    private var lastRenderState: RenderState? = null
    private var lastRenderAtMs = 0L

    suspend fun update(
        context: Context,
        song: Song?,
        isPlaying: Boolean,
        progress: Long,
        duration: Long,
        currentLyric: String?,
    ) {
        updateMutex.withLock {
            if (!shouldRender(song, isPlaying, progress, duration, currentLyric)) return@withLock

            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(FrikiMusicPlayerWidget::class.java)
            if (glanceIds.isEmpty()) return@withLock

            when {
                song == null -> {
                    WidgetArtworkCache.bitmap = null
                    WidgetArtworkCache.dominantColor = null
                    WidgetArtworkCache.songId = null
                }
                WidgetArtworkCache.songId != song.id -> {
                    val artwork = loadArtwork(context, song.thumbnailUrl.artworkAtSize(WIDGET_ARTWORK_SIZE))
                    WidgetArtworkCache.bitmap = artwork
                    WidgetArtworkCache.dominantColor = artwork?.let { bitmap ->
                        withContext(Dispatchers.Default) {
                            Palette.from(bitmap)
                                .resizeBitmapArea(DOMINANT_COLOR_SAMPLE_AREA)
                                .generate()
                                .getDominantColor(WIDGET_FALLBACK_COLOR)
                        }
                    }
                    WidgetArtworkCache.songId = song.id
                }
            }

            glanceIds.forEach { glanceId ->
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[KEY_HAS_SONG] = song != null
                    prefs[KEY_TITLE] = song?.title.orEmpty()
                    prefs[KEY_ARTIST] = song?.artist.orEmpty()
                    prefs[KEY_LYRIC] = currentLyric.orEmpty()
                    prefs[KEY_IS_PLAYING] = isPlaying
                    prefs[KEY_PROGRESS] = progress
                    prefs[KEY_DURATION] = duration
                }
                FrikiMusicPlayerWidget().update(context, glanceId)
            }
        }
    }

    private suspend fun loadArtwork(context: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(WIDGET_ARTWORK_SIZE)
            .allowHardware(false)
            .build()
        val result = try {
            SingletonImageLoader.get(context).execute(request)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        val drawable = (result as? SuccessResult)?.image?.asDrawable(context.resources)
            ?: return@withContext null
        drawableToBitmap(drawable)
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun shouldRender(
        song: Song?,
        isPlaying: Boolean,
        progress: Long,
        duration: Long,
        currentLyric: String?,
    ): Boolean {
        val state = RenderState(
            songId = song?.id,
            title = song?.title.orEmpty(),
            artist = song?.artist.orEmpty(),
            lyric = currentLyric.orEmpty(),
            isPlaying = isPlaying,
            progressSecond = progress.coerceAtLeast(0L) / 1_000L,
            durationSecond = duration.coerceAtLeast(0L) / 1_000L,
        )
        val now = System.currentTimeMillis()
        return if (state == lastRenderState && now - lastRenderAtMs < MIN_RENDER_INTERVAL_MS) {
            false
        } else {
            lastRenderState = state
            lastRenderAtMs = now
            true
        }
    }
}
