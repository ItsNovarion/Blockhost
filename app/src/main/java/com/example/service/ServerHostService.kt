package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.BlockHostApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ServerHostService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                serviceScope.launch {
                    val app = application as BlockHostApplication
                    app.container.repository.stopAllServers()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_SYNC_STATUS -> {
                val activeCount = intent.getIntExtra(EXTRA_ACTIVE_COUNT, 0)
                val frpcActive = intent.getBooleanExtra(EXTRA_FRPC_ACTIVE, false)
                if (activeCount <= 0 && !frpcActive) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val notification = buildNotification(activeCount, frpcActive)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(activeServers: Int, frpcActive: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ServerHostService::class.java).apply { action = ACTION_STOP_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val frpcText = if (frpcActive) " • FRPC aktiv" else ""
        val contentText = when (activeServers) {
            0 -> "FRPC Reverse-Proxy überwacht Tunnel"
            1 -> "1 lokaler Gameserver aktiv$frpcText"
            else -> "$activeServers lokale Gameserver aktiv$frpcText"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("BlockHost Host-Dienst")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Alle stoppen", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "blockhost_server_service"
        const val NOTIFICATION_ID = 4201
        const val ACTION_SYNC_STATUS = "com.example.action.SYNC_STATUS"
        const val ACTION_STOP_ALL = "com.example.action.STOP_ALL"
        const val EXTRA_ACTIVE_COUNT = "extra_active_count"
        const val EXTRA_FRPC_ACTIVE = "extra_frpc_active"

        fun sync(context: Context, activeServers: Int, frpcActive: Boolean) {
            val intent = Intent(context, ServerHostService::class.java).apply {
                action = ACTION_SYNC_STATUS
                putExtra(EXTRA_ACTIVE_COUNT, activeServers)
                putExtra(EXTRA_FRPC_ACTIVE, frpcActive)
            }
            try {
                if (activeServers > 0 || frpcActive) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } else {
                    context.stopService(intent)
                }
            } catch (_: Exception) {
                // Gracefully skip if background FGS start restrictions apply
            }
        }
    }
}
