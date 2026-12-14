/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.widget

import android.content.ComponentName
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.frikimusic.player.MusicPlaybackService
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

 









private object WidgetMediaControllerHolder {
    @Volatile
    private var controller: MediaController? = null
    private val lock = Any()

    suspend fun get(context: Context): MediaController {
        controller?.let { existing ->
            if (existing.isConnected) return existing
        }
        return withContext(Dispatchers.Main) {
            synchronized(lock) {
                controller?.let { existing -> if (existing.isConnected) return@withContext existing }
            }
            val appContext = context.applicationContext
            val token = SessionToken(appContext, ComponentName(appContext, MusicPlaybackService::class.java))
            val controllerFuture = MediaController.Builder(appContext, token).buildAsync()
            val newController = suspendCancellableCoroutine { continuation ->
                controllerFuture.addListener(
                    {
                        runCatching { controllerFuture.get() }
                            .onSuccess { continuation.resume(it) }
                            .onFailure { continuation.resumeWithException(it) }
                    },
                    MoreExecutors.directExecutor(),
                )
                continuation.invokeOnCancellation { controllerFuture.cancel(false) }
            }
            synchronized(lock) { controller = newController }
            newController
        }
    }
}

private suspend fun withMediaController(context: Context, block: (MediaController) -> Unit) {
    withContext(Dispatchers.Main) {
        val controller = WidgetMediaControllerHolder.get(context)
        runCatching { block(controller) }
    }
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withMediaController(context) { controller ->
            if (controller.isPlaying) controller.pause() else controller.play()
        }
    }
}

class NextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withMediaController(context) { controller -> controller.seekToNext() }
    }
}

class PreviousAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withMediaController(context) { controller -> controller.seekToPrevious() }
    }
}
