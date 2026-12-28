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
import androidx.core.content.ContextCompat
import com.example.DrStrangeApp
import com.example.LostModeActivity
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RemoteGuardService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webServer: RemoteControlWebServer? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_LOST -> {
                val msg = intent.getStringExtra(EXTRA_MESSAGE).orEmpty()
                val name = intent.getStringExtra(EXTRA_ADMIN_NAME).orEmpty()
                val phone = intent.getStringExtra(EXTRA_ADMIN_PHONE).orEmpty()
                val ring = intent.getBooleanExtra(EXTRA_RING, true)
                activateLostMode(msg, name, phone, ring)
                return START_STICKY
            }
            ACTION_CLEAR_LOST -> {
                clearLostMode()
                return START_STICKY
            }
        }

        val notif = buildServerNotification("Starting local Admin portal...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        serviceScope.launch {
            val app = application as DrStrangeApp
            val settings = app.repository.settings.first()
            val port = settings.remoteServerPort
            val ip = RemoteGuardStateBus.findLocalIpv4()
            val url = "http://$ip:$port"

            if (webServer == null) {
                webServer = RemoteControlWebServer(
                    context = this@RemoteGuardService,
                    port = port,
                    onLostModeRequested = { msg, name, phone, ring ->
                        activateLostMode(msg, name, phone, ring)
                    },
                    onLostModeCleared = { clearLostMode() }
                )
            }
            val started = webServer?.start() == true
            if (started) {
                RemoteGuardStateBus.update {
                    it.copy(
                        isServerRunning = true,
                        localIp = ip,
                        port = port,
                        serverUrl = url,
                        lastError = null,
                        adminName = settings.adminName,
                        adminPhone = settings.adminPhone,
                        lostMessage = settings.lostRecoveryMessage
                    )
                }
                RemoteGuardStateBus.addLog("SERVER_ONLINE", "Admin portal live at $url", "LOCAL")
                updateNotification("Admin PC/Phone portal active: $url")
            } else {
                RemoteGuardStateBus.update { it.copy(isServerRunning = false) }
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun activateLostMode(
        message: String,
        adminName: String,
        adminPhone: String,
        ringSiren: Boolean
    ) {
        val app = application as DrStrangeApp
        RemoteGuardStateBus.update {
            it.copy(
                isLostModeActive = true,
                lostMessage = message.ifBlank { it.lostMessage },
                adminName = adminName.ifBlank { it.adminName },
                adminPhone = adminPhone.ifBlank { it.adminPhone },
                isSirenPlaying = ringSiren || it.isSirenPlaying
            )
        }
        if (ringSiren) app.sirenEngine.startSiren()
        postFullScreenLostPopup(
            message = RemoteGuardStateBus.state.value.lostMessage,
            adminName = RemoteGuardStateBus.state.value.adminName,
            adminPhone = RemoteGuardStateBus.state.value.adminPhone
        )
    }

    private fun clearLostMode() {
        val app = application as DrStrangeApp
        app.sirenEngine.stopSiren()
        RemoteGuardStateBus.update { it.copy(isLostModeActive = false, isSirenPlaying = false) }
        getSystemService(NotificationManager::class.java)?.cancel(LOST_NOTIF_ID)
    }

    private fun postFullScreenLostPopup(message: String, adminName: String, adminPhone: String) {
        val fullIntent = Intent(this, LostModeActivity::class.java).apply {
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_ADMIN_NAME, adminName)
            putExtra(EXTRA_ADMIN_PHONE, adminPhone)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            901,
            fullIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, LOST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drstrange_foreground)
            .setContentTitle("LOST PHONE • TALK TO ADMIN")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(LOST_NOTIF_ID, notif)
        runCatching { startActivity(fullIntent) }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java) ?: return
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Remote Admin Portal",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps DR.Strange Ai remote control portal reachable over your local network."
                }
            )
            mgr.createNotificationChannel(
                NotificationChannel(
                    LOST_CHANNEL_ID,
                    "Lost Mode Admin Alert",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Displays full-screen Talk to Admin popup when Lost Mode is triggered."
                }
            )
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildServerNotification(text))
    }

    private fun buildServerNotification(text: String): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            401,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPi = PendingIntent.getService(
            this,
            402,
            Intent(this, RemoteGuardService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drstrange_foreground)
            .setContentTitle("DR.Strange Ai • Remote Guard")
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    override fun onDestroy() {
        webServer?.stop()
        webServer = null
        RemoteGuardStateBus.update { it.copy(isServerRunning = false, serverUrl = "") }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "sanctum_remote_guard"
        const val LOST_CHANNEL_ID = "sanctum_lost_mode_alert"
        const val NOTIFICATION_ID = 4301
        const val LOST_NOTIF_ID = 4302

        const val ACTION_STOP = "com.example.action.STOP_REMOTE_GUARD"
        const val ACTION_TRIGGER_LOST = "com.example.action.TRIGGER_LOST_MODE"
        const val ACTION_CLEAR_LOST = "com.example.action.CLEAR_LOST_MODE"

        const val EXTRA_MESSAGE = "lost_message"
        const val EXTRA_ADMIN_NAME = "admin_name"
        const val EXTRA_ADMIN_PHONE = "admin_phone"
        const val EXTRA_RING = "ring_siren"

        fun startServer(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RemoteGuardService::class.java))
        }

        fun stopServer(context: Context) {
            context.startService(Intent(context, RemoteGuardService::class.java).setAction(ACTION_STOP))
        }

        fun triggerLostMode(context: Context, message: String, adminName: String, adminPhone: String, ringSiren: Boolean) {
            val intent = Intent(context, RemoteGuardService::class.java).apply {
                action = ACTION_TRIGGER_LOST
                putExtra(EXTRA_MESSAGE, message)
                putExtra(EXTRA_ADMIN_NAME, adminName)
                putExtra(EXTRA_ADMIN_PHONE, adminPhone)
                putExtra(EXTRA_RING, ringSiren)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun clearLostMode(context: Context) {
            val intent = Intent(context, RemoteGuardService::class.java).apply {
                action = ACTION_CLEAR_LOST
            }
            runCatching { context.startService(intent) }
        }
    }
}
