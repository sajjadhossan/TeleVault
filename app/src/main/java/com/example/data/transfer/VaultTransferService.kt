package com.example.data.transfer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.TransferState
import com.example.data.model.TransferType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Android Foreground Service with foregroundServiceType="dataSync" (Play Store & Android 14+ compliant).
 * Shows persistent notification progress for active uploads and downloads so users can leave the app
 * while large files transfer seamlessly in the background.
 */
class VaultTransferService : Service() {

    companion object {
        const val CHANNEL_ID = "vault_transfers_channel"
        const val NOTIFICATION_ID = 40401
        const val ACTION_START = "com.example.televault.action.START_TRANSFER_SERVICE"
        const val ACTION_STOP = "com.example.televault.action.STOP_TRANSFER_SERVICE"
        const val ACTION_CANCEL_TASK = "com.example.televault.action.CANCEL_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun start(context: Context) {
            val intent = Intent(context, VaultTransferService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, VaultTransferService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CANCEL_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (taskId != null) {
                    TransferManager.getInstance(applicationContext).cancelTransfer(taskId)
                }
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildInitialNotification())
                observeTransfers()
            }
        }
        return START_STICKY
    }

    private fun observeTransfers() {
        serviceScope.launch {
            TransferManager.getInstance(applicationContext).activeTransfers.collectLatest { tasks ->
                val active = tasks.filter { it.state == TransferState.RUNNING || it.state == TransferState.QUEUED }
                if (active.isEmpty()) {
                    // All finished; dismiss foreground after a short grace period
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val running = active.firstOrNull { it.state == TransferState.RUNNING } ?: active.first()
                    updateNotification(running, active.size)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TeleVault File Transfers",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress for Telegram background uploads and downloads"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildInitialNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TeleVault Transfer Manager")
            .setContentText("Initializing background transfer queue…")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(currentTask: com.example.data.model.TransferTask, totalRemaining: Int) {
        val actionText = if (currentTask.transferType == TransferType.UPLOAD) "Uploading" else "Downloading"
        val progressInt = (currentTask.progress * 100).toInt().coerceIn(0, 100)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = PendingIntent.getService(
            this,
            currentTask.id.hashCode(),
            Intent(this, VaultTransferService::class.java).apply {
                action = ACTION_CANCEL_TASK
                putExtra(EXTRA_TASK_ID, currentTask.id)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val icon = if (currentTask.transferType == TransferType.UPLOAD) {
            android.R.drawable.stat_sys_upload
        } else {
            android.R.drawable.stat_sys_download
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("$actionText: ${currentTask.fileName}")
            .setContentText("$progressInt% • $totalRemaining file(s) remaining in queue")
            .setSmallIcon(icon)
            .setProgress(100, progressInt, false)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
