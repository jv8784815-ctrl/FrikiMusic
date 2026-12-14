/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.wallpaper

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import com.frikimusic.canvas.CanvasArtworkPlaybackCache
import com.frikimusic.canvas.CanvasPlaybackRequest
import com.frikimusic.canvas.CanvasPlaybackUseCase
import com.frikimusic.canvas.CanvasVideo
import com.frikimusic.data.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private data class RemoteCandidate(val url: String, val mimeType: String)

@Singleton
class CanvasWallpaperSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val useCase: CanvasPlaybackUseCase,
) {
    private var job: Job? = null

    fun start(scope: CoroutineScope, currentSong: Flow<Song?>) {
        job?.cancel()
        job = scope.launch {
            combine(
                CanvasWallpaperController.enabled(context),
                currentSong.distinctUntilChangedBy { it?.id },
            ) { enabled, song -> if (enabled) song else null }
                .distinctUntilChanged()
                .collectLatest { song ->
                    if (song == null) {
                        CanvasWallpaperController.setStatus("")
                    } else {
                        sync(song)
                    }
                }
        }
    }

    private suspend fun sync(song: Song) {
        val status = CanvasWallpaperController::setStatus
        status("Buscando la portada animada…")
        val storefront = Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
        val request = CanvasPlaybackRequest(
            mediaId = song.id,
            title = song.title,
            artist = song.artist,
            storefront = storefront,
            requireVertical = false,
        )
        val video = try {
            useCase.load(request, useCase.policy.value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            status("No se pudo consultar: ${error.message.orEmpty()}")
            return
        }
        if (video == null) {
            status("Esta canción no tiene portada animada")
            return
        }

        cachedVideo(song.id)?.let { file ->
            if (publishLocal(file)) {
                status("Listo, usando archivo local")
                return
            }
        }

        val downloadable = video.downloadableCandidate()
        if (downloadable != null) {
            status("Descargando el video…")
            repeat(WAIT_ATTEMPTS) {
                val file = cachedVideo(song.id)
                if (file != null && publishLocal(file)) {
                    status("Listo, usando archivo local")
                    return
                }
                delay(WAIT_INTERVAL_MS)
            }
        }

        val remote = downloadable ?: video.streamCandidate()
        if (remote == null) {
            status("La portada no trae un video usable")
            return
        }
        CanvasWallpaperController.updateRemote(context, remote.url, remote.mimeType, video.source)
        status("Listo, en streaming")
    }

    private suspend fun publishLocal(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            CanvasWallpaperController.updateLocal(context, file)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun cachedVideo(mediaId: String): File? {
        val cached = CanvasArtworkPlaybackCache.get(mediaId, preferCachedOnly = true) ?: return null
        val uri = cached.videoUrlVertical ?: cached.videoUrl ?: return null
        val path = Uri.parse(uri).path ?: return null
        return File(path).takeIf { it.isFile && it.length() > 0L }
    }

    private fun CanvasVideo.downloadableCandidate(): RemoteCandidate? =
        listOf(videoUrlVertical, videoUrl, animatedVertical, animated)
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .firstOrNull { it.isHttp() && !it.lowercase(Locale.ROOT).contains("m3u8") }
            ?.let { RemoteCandidate(it, MimeTypes.VIDEO_MP4) }

    private fun CanvasVideo.streamCandidate(): RemoteCandidate? {
        val url = listOf(animatedVertical, videoUrlVertical, animated, videoUrl)
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .firstOrNull { it.isHttp() }
            ?: return null
        val normalized = url.lowercase(Locale.ROOT)
        val mime = when {
            normalized.contains("m3u8") -> MimeTypes.APPLICATION_M3U8
            normalized.contains("mp4") -> MimeTypes.VIDEO_MP4
            else -> MimeTypes.APPLICATION_M3U8
        }
        return RemoteCandidate(url, mime)
    }

    private fun String.isHttp(): Boolean = startsWith("http://") || startsWith("https://")

    private companion object {
        const val WAIT_ATTEMPTS = 8
        const val WAIT_INTERVAL_MS = 1_500L
    }
}
