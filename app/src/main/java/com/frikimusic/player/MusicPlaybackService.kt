/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.frikimusic.MainActivity
import com.frikimusic.R
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.repository.LastPlayedSongStore
import com.frikimusic.wallpaper.CanvasWallpaperSync
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.widget.PlayerWidgetUpdater
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @Inject lateinit var musicPlayer: MusicPlayer
    @Inject lateinit var queueManager: QueueManager
    @Inject lateinit var musicRepository: MusicRepository
    @Inject lateinit var lastPlayedSongStore: LastPlayedSongStore
    @Inject lateinit var canvasWallpaperSync: CanvasWallpaperSync
    private var resumptionInFlight = false
    private var initialNotificationShown = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createChannel()
        canvasWallpaperSync.start(serviceScope, musicPlayer.currentSong)

        val sessionActivity = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, QueueAwareForwardingPlayer(musicPlayer.player))
            .setSessionActivity(sessionActivity)
            .setCallback(sessionCallback)
            .build()

        addSession(mediaSession!!)

        musicPlayer.onPlayerReplaced = { newPlayer -> mediaSession?.player = QueueAwareForwardingPlayer(newPlayer) }

        setMediaNotificationProvider(FrikiMusicNotificationProvider(this, R.drawable.ic_notification_music))

        updateCustomLayout()

        serviceScope.launch {
            combine(
                musicPlayer.currentSong,
                queueManager.likedSongs,
                queueManager.repeatMode,
            ) { _, _, _ -> Unit }.collect { updateCustomLayout() }
        }

        serviceScope.launch {
            combine(musicPlayer.currentSong, musicPlayer.isPlaying) { song, playing -> song to playing }
                .collect { (song, playing) ->
                    PlayerWidgetUpdater.update(
                        context = this@MusicPlaybackService,
                        song = song,
                        isPlaying = playing,
                        progress = musicPlayer.progress.value,
                        duration = musicPlayer.duration.value,
                        currentLyric = null,
                    )
                }
        }

        serviceScope.launch {
            musicPlayer.isPlaying.collectLatest { playing ->
                if (!playing) return@collectLatest
                while (true) {
                    delay(15_000)
                    val song = musicPlayer.currentSong.value ?: continue
                    PlayerWidgetUpdater.update(
                        context = this@MusicPlaybackService,
                        song = song,
                        isPlaying = true,
                        progress = musicPlayer.progress.value,
                        duration = musicPlayer.duration.value,
                        currentLyric = null,
                    )
                }
            }
        }
    }

    private inner class QueueAwareForwardingPlayer(player: Player) : ForwardingSimpleBasePlayer(player) {
        override fun getState(): SimpleBasePlayer.State {
            val state = super.getState()
            return state.buildUpon()
                .setAvailableCommands(
                    state.availableCommands.buildUpon()
                        .add(Player.COMMAND_SEEK_TO_NEXT).add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS).add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build(),
                )
                .build()
        }

        override fun handleSetMediaItems(
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<*> {
            val first = mediaItems.firstOrNull()
            if (mediaItems.size == 1 && first != null && first.mediaId.startsWith(RESUME_MEDIA_ID_PREFIX)) {
                resumeLastSong(first.mediaId.removePrefix(RESUME_MEDIA_ID_PREFIX))
                return Futures.immediateVoidFuture()
            }
            return super.handleSetMediaItems(mediaItems, startIndex, startPositionMs)
        }

        override fun handlePrepare(): ListenableFuture<*> =
            if (resumptionInFlight) Futures.immediateVoidFuture() else super.handlePrepare()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> =
            if (resumptionInFlight && playWhenReady) Futures.immediateVoidFuture() else super.handleSetPlayWhenReady(playWhenReady)

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> =
            when (seekCommand) {
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                    advanceToNext()
                    Futures.immediateVoidFuture()
                }
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                    advanceToPrevious()
                    Futures.immediateVoidFuture()
                }
                else -> super.handleSeek(mediaItemIndex, positionMs, seekCommand)
            }
    }

    private fun advanceToNext() {
        queueManager.next()?.let(::playQueueSong)
    }

    private fun advanceToPrevious() {
        queueManager.previous()?.let(::playQueueSong)
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val connectionResult = super.onConnect(session, controller)
            val sessionCommands = connectionResult.availableSessionCommands.buildUpon()
                .add(SessionCommand(CUSTOM_COMMAND_TOGGLE_LIKE, Bundle.EMPTY))
                .add(SessionCommand(CUSTOM_COMMAND_TOGGLE_REPEAT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.accept(sessionCommands, connectionResult.availablePlayerCommands)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val song = musicPlayer.currentSong.value ?: lastPlayedSongStore.load()
                ?: return Futures.immediateFailedFuture(UnsupportedOperationException("No hay canción para reanudar"))
            val item = MediaItem.Builder()
                .setMediaId(RESUME_MEDIA_ID_PREFIX + song.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setArtworkUri(song.thumbnailUrl.takeIf { it.isNotBlank() }?.artworkAtSize(512)?.let(Uri::parse))
                        .setIsPlayable(true)
                        .setIsBrowsable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, 0L))
        }

        override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
            updateCustomLayout()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CUSTOM_COMMAND_TOGGLE_LIKE -> toggleLike()
                CUSTOM_COMMAND_TOGGLE_REPEAT -> queueManager.toggleRepeatMode()
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun toggleLike() {
        musicPlayer.currentSong.value?.let { song -> queueManager.toggleLike(song) }
    }

    private fun updateCustomLayout() {
        val session = mediaSession ?: return
        val song = musicPlayer.currentSong.value
        val liked = song?.let { queueManager.isLiked(it.id) } == true
        val repeatMode = queueManager.repeatMode.value

        val likeButton = CommandButton.Builder()
            .setDisplayName(if (liked) "Quitar me gusta" else "Me gusta")
            .setIconResId(if (liked) R.drawable.ic_notification_favorite else R.drawable.ic_notification_favorite_outline)
            .setSessionCommand(SessionCommand(CUSTOM_COMMAND_TOGGLE_LIKE, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .setEnabled(song != null)
            .build()

        val repeatButton = CommandButton.Builder()
            .setDisplayName(
                when (repeatMode) {
                    RepeatMode.OFF -> "Repetir"
                    RepeatMode.ALL -> "Repetir toda la cola"
                    RepeatMode.ONE -> "Repetir esta canción"
                },
            )
            .setIconResId(if (repeatMode == RepeatMode.ONE) R.drawable.ic_notification_repeat_one else R.drawable.ic_notification_repeat)
            .setSessionCommand(SessionCommand(CUSTOM_COMMAND_TOGGLE_REPEAT, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

        session.setCustomLayout(listOf(likeButton, repeatButton))
    }

    private fun resumeLastSong(songId: String) {
        val song = musicPlayer.currentSong.value?.takeIf { it.id == songId }
            ?: lastPlayedSongStore.load()?.takeIf { it.id == songId }
            ?: return
        resumptionInFlight = true
        serviceScope.launch {
            try {
                val url = runCatching { musicRepository.getAudioStreamUrl(song) }.getOrNull()
                if (url != null) {
                    queueManager.setQueue(listOf(song), 0)
                    musicPlayer.playSong(song, url)
                }
            } finally {
                resumptionInFlight = false
            }
        }
    }

    private fun playQueueSong(song: Song) {
        serviceScope.launch {
            musicRepository.getAudioStreamUrl(song)?.let { url -> musicPlayer.playSong(song, url) }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_NOTIFICATION_DISMISSED) {
            handleNotificationDismissed(intent)
            return START_NOT_STICKY
        }
        if (!initialNotificationShown) {
            initialNotificationShown = true
            runCatching { showInitialForegroundNotification() }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun handleNotificationDismissed(intent: Intent) {
        val originalDeleteIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_ORIGINAL_DELETE_INTENT, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_ORIGINAL_DELETE_INTENT)
        }
        runCatching { originalDeleteIntent?.send() }

        if (!musicPlayer.player.isPlaying) {
            stopForegroundCompat()
            stopSelf()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!musicPlayer.player.playWhenReady) {
            stopForegroundCompat()
            stopSelf()
        }
    }

    override fun onDestroy() {
        musicPlayer.onPlayerReplaced = null
        mediaSession?.let { session ->
            removeSession(session)
            session.release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Controles de música en reproducción"
                    setShowBadge(false)
                },
            )
        }
    }

    private fun showInitialForegroundNotification() {
        startForegroundCompat(
            NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_music)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Preparando reproducción")
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setOngoing(true)
                .build(),
        )
    }

    private fun startForegroundCompat(id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else startForeground(id, notification)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val CHANNEL_ID = "music_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_NOTIFICATION_DISMISSED = "com.frikimusic.action.NOTIFICATION_DISMISSED"
        const val EXTRA_ORIGINAL_DELETE_INTENT = "com.frikimusic.extra.ORIGINAL_DELETE_INTENT"
        private const val RESUME_MEDIA_ID_PREFIX = "friki_resume:"
        private const val CUSTOM_COMMAND_TOGGLE_LIKE = "com.frikimusic.command.TOGGLE_LIKE"
        private const val CUSTOM_COMMAND_TOGGLE_REPEAT = "com.frikimusic.command.TOGGLE_REPEAT"
    }
}
