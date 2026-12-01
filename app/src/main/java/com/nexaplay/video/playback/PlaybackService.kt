package com.nexaplay.video.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.nexaplay.video.PlayerActivity
import com.nexaplay.video.R

class PlaybackService : Service() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession = MediaSession(this, "NexaPlayerSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { activeController?.togglePlayPause(true) }
                override fun onPause() { activeController?.togglePlayPause(false) }
                override fun onSkipToNext() { activeController?.playNext() }
                override fun onSkipToPrevious() { activeController?.playPrevious() }
                override fun onStop() {
                    activeController?.pausePlayback()
                    stopForegroundCompat()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> activeController?.togglePlayPause(null)
            ACTION_NEXT -> activeController?.playNext()
            ACTION_PREV -> activeController?.playPrevious()
            ACTION_STOP -> {
                activeController?.pausePlayback()
                stopForegroundCompat()
                return START_NOT_STICKY
            }
        }
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: activeTitle
        val playing = intent?.getBooleanExtra(EXTRA_PLAYING, activePlaying) ?: activePlaying
        activeTitle = title
        activePlaying = playing
        updateSessionAndNotification(title, playing)
        return START_NOT_STICKY
    }

    private fun updateSessionAndNotification(title: String, isPlaying: Boolean) {
        val session = mediaSession ?: return
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .build()
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP
                )
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    1.0f
                )
                .build()
        )

        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, PlayerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prevPending = PendingIntent.getService(
            this, 11, Intent(this, PlaybackService::class.java).setAction(ACTION_PREV),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val playPausePending = PendingIntent.getService(
            this, 12, Intent(this, PlaybackService::class.java).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nextPending = PendingIntent.getService(
            this, 13, Intent(this, PlaybackService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPending = PendingIntent.getService(
            this, 14, Intent(this, PlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notif = builder
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(title)
            .setContentText(if (isPlaying) "Playing in background" else "Paused")
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .addAction(Notification.Action.Builder(R.drawable.ic_prev, "Previous", prevPending).build())
            .addAction(
                Notification.Action.Builder(
                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    if (isPlaying) "Pause" else "Play",
                    playPausePending
                ).build()
            )
            .addAction(Notification.Action.Builder(R.drawable.ic_next, "Next", nextPending).build())
            .addAction(Notification.Action.Builder(R.drawable.ic_delete, "Stop", stopPending).build())
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()

        startForeground(NOTIF_ID, notif)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Background Playback", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Controls for active video playback in background"
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "nexa_bg_playback"
        private const val NOTIF_ID = 4041
        private const val ACTION_PLAY_PAUSE = "com.nexaplay.video.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.nexaplay.video.ACTION_NEXT"
        private const val ACTION_PREV = "com.nexaplay.video.ACTION_PREV"
        private const val ACTION_STOP = "com.nexaplay.video.ACTION_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PLAYING = "extra_playing"

        @Volatile
        var activeController: NexaPlayerController? = null
        private var activeTitle: String = "Nexa Player"
        private var activePlaying: Boolean = false

        fun startOrUpdate(context: Context, title: String, isPlaying: Boolean) {
            val intent = Intent(context, PlaybackService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PLAYING, isPlaying)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
