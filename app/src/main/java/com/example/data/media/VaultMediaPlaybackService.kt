package com.example.data.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class VaultMediaPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var progressTrackerJob: Job? = null

    private var currentFilePath: String? = null
    private var currentFileName: String = "Media Playing"
    private var isVideo: Boolean = false
    private var currentSpeed: Float = 1.0f

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TeleVault:PlaybackWakeLock")

        runCatching {
            mediaSession = MediaSession(this, "TeleVaultMediaSession").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() {
                        resumePlayback()
                    }
                    override fun onPause() {
                        pausePlayback()
                    }
                    override fun onSeekTo(pos: Long) {
                        seekToPosition(pos)
                    }
                    override fun onStop() {
                        stopServiceAndPlayback()
                    }
                })
                isActive = true
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val path = intent.getStringExtra(EXTRA_FILE_PATH)
                val name = intent.getStringExtra(EXTRA_FILE_NAME) ?: "Playing Media"
                val video = intent.getBooleanExtra(EXTRA_IS_VIDEO, false)
                val seekMs = intent.getLongExtra(EXTRA_SEEK_MS, 0L)
                val speed = intent.getFloatExtra(EXTRA_SPEED, 1.0f)
                startNewTrack(path, name, video, seekMs, speed)
            }
            ACTION_PAUSE -> pausePlayback()
            ACTION_RESUME -> resumePlayback()
            ACTION_SEEK -> {
                val pos = intent.getLongExtra(EXTRA_SEEK_MS, 0L)
                seekToPosition(pos)
            }
            ACTION_SET_SPEED -> {
                val speed = intent.getFloatExtra(EXTRA_SPEED, 1.0f)
                applySpeed(speed)
            }
            ACTION_REWIND_10 -> {
                val cur = mediaPlayer?.currentPosition ?: 0
                seekToPosition(maxOf(0L, (cur - 10000).toLong()))
            }
            ACTION_FORWARD_10 -> {
                val cur = mediaPlayer?.currentPosition ?: 0
                val dur = mediaPlayer?.duration ?: 0
                seekToPosition(minOf(dur.toLong(), (cur + 10000).toLong()))
            }
            ACTION_STOP -> stopServiceAndPlayback()
        }
        return START_NOT_STICKY
    }

    private fun startNewTrack(
        path: String?,
        name: String,
        video: Boolean,
        seekMs: Long,
        speed: Float
    ) {
        if (path.isNullOrBlank()) {
            stopSelf()
            return
        }

        currentFilePath = path
        currentFileName = name
        isVideo = video
        currentSpeed = speed

        val file = File(path)
        if (!file.exists()) {
            stopSelf()
            return
        }

        releasePlayer()

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                setDataSource(path)
                prepare()
                if (seekMs > 0) {
                    seekTo(seekMs.toInt())
                }
                applySpeedInternal(this, currentSpeed)
                start()
                setOnCompletionListener {
                    VaultPlaybackManager.updateProgress(duration.toLong(), duration.toLong(), false)
                    updateNotification(isPlaying = false)
                }
            }
            mediaPlayer = mp
            wakeLock?.acquire(2 * 60 * 60 * 1000L) // 2 hours safety timeout

            startForeground(NOTIFICATION_ID, buildNotification(isPlaying = true))
            startProgressTracker()
            updateMediaSessionState(PlaybackState.STATE_PLAYING, mp.currentPosition.toLong(), currentSpeed)
        }.onFailure {
            stopSelf()
        }
    }

    private fun pausePlayback() {
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                mp.pause()
                updateNotification(isPlaying = false)
                VaultPlaybackManager.updateProgress(mp.currentPosition.toLong(), mp.duration.toLong(), false)
                updateMediaSessionState(PlaybackState.STATE_PAUSED, mp.currentPosition.toLong(), currentSpeed)
            }
        }
    }

    private fun resumePlayback() {
        mediaPlayer?.let { mp ->
            if (!mp.isPlaying) {
                mp.start()
                updateNotification(isPlaying = true)
                VaultPlaybackManager.updateProgress(mp.currentPosition.toLong(), mp.duration.toLong(), true)
                updateMediaSessionState(PlaybackState.STATE_PLAYING, mp.currentPosition.toLong(), currentSpeed)
            }
        }
    }

    private fun seekToPosition(positionMs: Long) {
        mediaPlayer?.let { mp ->
            val target = positionMs.coerceIn(0L, mp.duration.toLong())
            mp.seekTo(target.toInt())
            VaultPlaybackManager.updateProgress(target, mp.duration.toLong(), mp.isPlaying)
            val state = if (mp.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            updateMediaSessionState(state, target, currentSpeed)
        }
    }

    private fun applySpeed(speed: Float) {
        currentSpeed = speed
        mediaPlayer?.let { mp ->
            applySpeedInternal(mp, speed)
        }
    }

    private fun applySpeedInternal(mp: MediaPlayer, speed: Float) {
        runCatching {
            val params = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
        }
    }

    private fun startProgressTracker() {
        progressTrackerJob?.cancel()
        progressTrackerJob = serviceScope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    runCatching {
                        val pos = mp.currentPosition.toLong()
                        val dur = maxOf(1L, mp.duration.toLong())
                        val playing = mp.isPlaying
                        VaultPlaybackManager.updateProgress(pos, dur, playing)
                    }
                }
                delay(400L)
            }
        }
    }

    private fun updateMediaSessionState(state: Int, positionMs: Long, speed: Float) {
        runCatching {
            val playbackState = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_FAST_FORWARD or
                    PlaybackState.ACTION_REWIND or
                    PlaybackState.ACTION_STOP
                )
                .setState(state, positionMs, speed)
                .build()
            mediaSession?.setPlaybackState(playbackState)
        }
    }

    private fun buildNotification(isPlaying: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rewindIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VaultMediaPlaybackService::class.java).apply { action = ACTION_REWIND_10 },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (isPlaying) ACTION_PAUSE else ACTION_RESUME
        val playPauseIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, VaultMediaPlaybackService::class.java).apply { action = playPauseAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val forwardIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, VaultMediaPlaybackService::class.java).apply { action = ACTION_FORWARD_10 },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, VaultMediaPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentFileName)
            .setContentText(if (isVideo) "Video Playback (Screen Lock & Background Active)" else "Audio Playback (Lock Screen & Background Active)")
            .setContentIntent(contentPendingIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_rew, "-10s", rewindIntent)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPauseIntent
            )
            .addAction(android.R.drawable.ic_media_ff, "+10s", forwardIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        return builder.build()
    }

    private fun updateNotification(isPlaying: Boolean) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        notificationManager?.notify(NOTIFICATION_ID, buildNotification(isPlaying))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TeleVault Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background & lock-screen video and audio playback controls"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun releasePlayer() {
        progressTrackerJob?.cancel()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun stopServiceAndPlayback() {
        releasePlayer()
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        VaultPlaybackManager.stop(this)
    }

    override fun onDestroy() {
        stopServiceAndPlayback()
        runCatching {
            mediaSession?.release()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "tele_vault_media_playback_channel"
        const val NOTIFICATION_ID = 2048

        const val ACTION_PLAY = "com.example.televault.action.PLAY"
        const val ACTION_PAUSE = "com.example.televault.action.PAUSE"
        const val ACTION_RESUME = "com.example.televault.action.RESUME"
        const val ACTION_SEEK = "com.example.televault.action.SEEK"
        const val ACTION_SET_SPEED = "com.example.televault.action.SET_SPEED"
        const val ACTION_REWIND_10 = "com.example.televault.action.REWIND_10"
        const val ACTION_FORWARD_10 = "com.example.televault.action.FORWARD_10"
        const val ACTION_STOP = "com.example.televault.action.STOP"

        const val EXTRA_FILE_ID = "extra_file_id"
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_FILE_NAME = "extra_file_name"
        const val EXTRA_IS_VIDEO = "extra_is_video"
        const val EXTRA_SEEK_MS = "extra_seek_ms"
        const val EXTRA_SPEED = "extra_speed"
    }
}
