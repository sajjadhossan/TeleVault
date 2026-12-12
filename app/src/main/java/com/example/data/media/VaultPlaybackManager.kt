package com.example.data.media

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.VaultFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackInfo(
    val file: VaultFile,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val speed: Float = 1.0f,
    val isVideo: Boolean = false,
    val backgroundPlaybackEnabled: Boolean = true,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerSecondsRemaining: Int? = null
)

/**
 * Singleton state hub coordinating playback between UI Composables,
 * MainActivity PiP, and the background VaultMediaPlaybackService.
 */
object VaultPlaybackManager {

    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private val _playbackState = MutableStateFlow<PlaybackInfo?>(null)
    val playbackState: StateFlow<PlaybackInfo?> = _playbackState.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var sleepTimerJob: Job? = null

    fun setInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun startPlayback(
        context: Context,
        file: VaultFile,
        isVideo: Boolean = false,
        initialPositionMs: Long = 0L
    ) {
        val current = _playbackState.value
        val speed = current?.speed ?: 1.0f
        val bg = current?.backgroundPlaybackEnabled ?: true

        _playbackState.value = PlaybackInfo(
            file = file,
            isPlaying = true,
            positionMs = initialPositionMs,
            durationMs = 1L,
            speed = speed,
            isVideo = isVideo,
            backgroundPlaybackEnabled = bg
        )

        // Launch foreground service to hold partial wake-lock & media notification
        val intent = Intent(context, VaultMediaPlaybackService::class.java).apply {
            action = VaultMediaPlaybackService.ACTION_PLAY
            putExtra(VaultMediaPlaybackService.EXTRA_FILE_ID, file.id)
            putExtra(VaultMediaPlaybackService.EXTRA_FILE_PATH, file.localPath)
            putExtra(VaultMediaPlaybackService.EXTRA_FILE_NAME, file.name)
            putExtra(VaultMediaPlaybackService.EXTRA_IS_VIDEO, isVideo)
            putExtra(VaultMediaPlaybackService.EXTRA_SEEK_MS, initialPositionMs)
            putExtra(VaultMediaPlaybackService.EXTRA_SPEED, speed)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun togglePlayPause(context: Context) {
        val current = _playbackState.value ?: return
        val newPlaying = !current.isPlaying
        _playbackState.value = current.copy(isPlaying = newPlaying)

        val intent = Intent(context, VaultMediaPlaybackService::class.java).apply {
            action = if (newPlaying) VaultMediaPlaybackService.ACTION_RESUME else VaultMediaPlaybackService.ACTION_PAUSE
        }
        context.startService(intent)
    }

    fun seekTo(context: Context, positionMs: Long) {
        val current = _playbackState.value ?: return
        _playbackState.value = current.copy(positionMs = positionMs)

        val intent = Intent(context, VaultMediaPlaybackService::class.java).apply {
            action = VaultMediaPlaybackService.ACTION_SEEK
            putExtra(VaultMediaPlaybackService.EXTRA_SEEK_MS, positionMs)
        }
        context.startService(intent)
    }

    fun skip10Seconds(context: Context, forward: Boolean) {
        val current = _playbackState.value ?: return
        val delta = if (forward) 10000L else -10000L
        val target = (current.positionMs + delta).coerceIn(0L, current.durationMs)
        seekTo(context, target)
    }

    fun setSpeed(context: Context, speed: Float) {
        val current = _playbackState.value ?: return
        _playbackState.value = current.copy(speed = speed)

        val intent = Intent(context, VaultMediaPlaybackService::class.java).apply {
            action = VaultMediaPlaybackService.ACTION_SET_SPEED
            putExtra(VaultMediaPlaybackService.EXTRA_SPEED, speed)
        }
        context.startService(intent)
    }

    fun toggleBackgroundPlayback(enabled: Boolean) {
        val current = _playbackState.value ?: return
        _playbackState.value = current.copy(backgroundPlaybackEnabled = enabled)
    }

    fun setSleepTimer(minutes: Int?, context: Context? = null) {
        sleepTimerJob?.cancel()
        val current = _playbackState.value ?: return

        if (minutes == null || minutes <= 0) {
            _playbackState.value = current.copy(
                sleepTimerMinutes = null,
                sleepTimerSecondsRemaining = null
            )
            return
        }

        var remainingSec = minutes * 60
        _playbackState.value = current.copy(
            sleepTimerMinutes = minutes,
            sleepTimerSecondsRemaining = remainingSec
        )

        sleepTimerJob = scope.launch {
            while (isActive && remainingSec > 0) {
                delay(1000L)
                remainingSec--
                _playbackState.value = _playbackState.value?.copy(
                    sleepTimerSecondsRemaining = remainingSec
                )
            }
            // Timer expired -> pause playback
            context?.let { stop(it) } ?: run {
                _playbackState.value = _playbackState.value?.copy(
                    isPlaying = false,
                    sleepTimerMinutes = null,
                    sleepTimerSecondsRemaining = null
                )
            }
        }
    }

    fun updateProgress(positionMs: Long, durationMs: Long, isPlaying: Boolean) {
        val current = _playbackState.value ?: return
        _playbackState.value = current.copy(
            positionMs = positionMs,
            durationMs = maxOf(1L, durationMs),
            isPlaying = isPlaying
        )
    }

    fun stop(context: Context) {
        sleepTimerJob?.cancel()
        _playbackState.value = null

        val intent = Intent(context, VaultMediaPlaybackService::class.java).apply {
            action = VaultMediaPlaybackService.ACTION_STOP
        }
        context.startService(intent)
    }
}
