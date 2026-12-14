/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.frikimusic.R
import com.google.common.collect.ImmutableList

@UnstableApi
class FrikiMusicNotificationProvider(
    private val context: Context,
    @DrawableRes smallIconResId: Int,
) : MediaNotification.Provider {

    private val delegate = DefaultMediaNotificationProvider(
        context,
        { MusicPlaybackService.NOTIFICATION_ID },
        MusicPlaybackService.CHANNEL_ID,
        R.string.notification_channel_name,
    ).apply { setSmallIcon(smallIconResId) }

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val notification = delegate.createNotification(
            mediaSession,
            mediaButtonPreferences,
            actionFactory,
            onNotificationChangedCallback,
        )

        val originalDeleteIntent = notification.notification.deleteIntent ?: return notification
        notification.notification.deleteIntent = PendingIntent.getService(
            context,
            notification.notificationId,
            Intent(context, MusicPlaybackService::class.java).apply {
                action = MusicPlaybackService.ACTION_NOTIFICATION_DISMISSED
                putExtra(MusicPlaybackService.EXTRA_ORIGINAL_DELETE_INTENT, originalDeleteIntent)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return notification
    }

    override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
        delegate.handleCustomCommand(session, action, extras)
}
