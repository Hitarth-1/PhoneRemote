package com.example.phoneremote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder

class HidService : Service() {

    companion object {
        private const val CHANNEL_ID = "phone_remote_hid"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_DEVICE_NAME = "device_name"
        private const val ACTION_DISCONNECT = "com.example.phoneremote.ACTION_DISCONNECT"

        @Volatile
        private var appInForeground = false

        @Volatile
        private var serviceStarted = false

        @Volatile
        private var pendingStop = false

        fun setAppInForeground(inForeground: Boolean) {
            appInForeground = inForeground
        }

        fun markPendingStopForTest() {
            pendingStop = true
        }

        fun start(context: Context, deviceName: String) {
            pendingStop = false
            // On Android 12+, calling startForegroundService from background throws ForegroundServiceStartNotAllowedException.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !appInForeground && !serviceStarted) {
                return
            }
            val intent = Intent(context, HidService::class.java).apply {
                putExtra(EXTRA_DEVICE_NAME, deviceName)
            }
            HidCodec.safeRun {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            pendingStop = true
            if (!serviceStarted) return
            HidCodec.safeRun {
                context.stopService(Intent(context, HidService::class.java))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        serviceStarted = true
        createNotificationChannel()
        val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME) ?: "PC"
        val notification = buildNotification(deviceName)

        // Always enter foreground first to satisfy Android's startForegroundService contract before any stopSelf().
        var foregroundOk = false
        HidCodec.safeRun {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundOk = true
        }

        if (intent?.action == ACTION_DISCONNECT) {
            Hid.getInstance(applicationContext).disconnect()
            stopSelfSafely()
            return START_NOT_STICKY
        }

        if (pendingStop || !foregroundOk) {
            stopSelfSafely()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    override fun onDestroy() {
        serviceStarted = false
        super.onDestroy()
    }

    private fun stopSelfSafely() {
        serviceStarted = false
        HidCodec.safeRun {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            HidCodec.safeRun {
                val manager = getSystemService(NotificationManager::class.java)
                if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "Bluetooth Remote Connection",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Keeps the Bluetooth HID remote connection active"
                        setShowBadge(false)
                    }
                    manager?.createNotificationChannel(channel)
                }
            }
        }
    }

    private fun buildNotification(deviceName: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, HidService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPending = PendingIntent.getService(
            this,
            1,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Phone Remote active")
            .setContentText("Connected to $deviceName")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setContentIntent(openPending)

        HidCodec.safeRun {
            val icon = Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel)
            builder.addAction(
                Notification.Action.Builder(
                    icon,
                    "Disconnect",
                    disconnectPending
                ).build()
            )
        }

        return builder.build()
    }
}
