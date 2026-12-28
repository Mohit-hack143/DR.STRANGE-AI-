package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.DrStrangeApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.CallLogEntity
import com.example.data.local.SanctumSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

class WakeWordForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentSettings = SanctumSettings()
    private var isVerifyingSpeech = false
    private var phoneReceiverRegistered = false

    private val phoneStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
            if (state == TelephonyManager.EXTRA_STATE_RINGING && currentSettings.callerAnnouncerEnabled) {
                @Suppress("DEPRECATION")
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
                val app = application as DrStrangeApp
                val resolvedName = if (incomingNumber.isNotBlank()) {
                    app.deviceController.lookupContactNameByNumber(incomingNumber) ?: incomingNumber
                } else {
                    "Unknown Caller"
                }
                scope.launch {
                    app.soundEngine.playCallAnnounceChime()
                    delay(260)
                    app.speechEngine.speak("Incoming call from $resolvedName", force = true)
                    if (incomingNumber.isNotBlank()) {
                        app.repository.logCall(
                            CallLogEntity(
                                phoneNumber = incomingNumber,
                                callerName = resolvedName,
                                disposition = "ANNOUNCED",
                                reason = "Lock-screen caller announcer"
                            )
                        )
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val app = application as DrStrangeApp
        scope.launch {
            app.repository.settings.collect { settings ->
                currentSettings = settings
                updateWakeLock(settings.keepCpuAwakeWhenLocked && settings.lockScreenListenEnabled)
                updateNotification()
            }
        }
        registerPhoneFallbackReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_NOW -> {
                openPortalOverLockScreen("manual_trigger")
                return START_STICKY
            }
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            WakeWordStateBus.updateStatus {
                it.copy(isRunning = false, lastError = "Microphone permission required for wake word service.")
            }
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        WakeWordStateBus.updateStatus { it.copy(isRunning = true, lastError = null) }
        startVadLoop()
        return START_STICKY
    }

    private fun updateWakeLock(keepAwake: Boolean) {
        if (keepAwake) {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DRStrangeAi::WakePortalLock")
                wakeLock?.setReferenceCounted(false)
            }
            runCatching { wakeLock?.acquire(60 * 60 * 1000L) }
        } else {
            runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startVadLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            while (isActive) {
                if (isVerifyingSpeech) {
                    delay(200)
                    continue
                }
                val recorder = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                }.getOrNull()

                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    WakeWordStateBus.updateStatus {
                        it.copy(lastError = "AudioRecord unavailable. Retry when mic is free.")
                    }
                    recorder?.release()
                    delay(1500)
                    continue
                }

                val buffer = ShortArray(minBuf / 2)
                var speechTriggered = false
                try {
                    recorder.startRecording()
                    var consecutiveHotFrames = 0
                    while (isActive && !isVerifyingSpeech) {
                        val read = recorder.read(buffer, 0, buffer.size)
                        if (read > 0) {
                            var sum = 0.0
                            for (i in 0 until read) {
                                val norm = buffer[i] / 32768.0
                                sum += norm * norm
                            }
                            val rms = sqrt(sum / read).toFloat()
                            val level = (rms * 6.5f).coerceIn(0f, 1f)
                            WakeWordStateBus.updateStatus { it.copy(liveMicLevel = level, lastError = null) }

                            // Threshold mapped from sensitivity (higher sensitivity = lower trigger threshold)
                            val threshold = 0.42f - (currentSettings.wakeSensitivity * 0.28f)
                            if (level >= threshold) {
                                consecutiveHotFrames++
                                if (consecutiveHotFrames >= 3) {
                                    speechTriggered = true
                                    break
                                }
                            } else {
                                consecutiveHotFrames = (consecutiveHotFrames - 1).coerceAtLeast(0)
                            }
                        } else {
                            delay(50)
                        }
                    }
                } catch (_: Throwable) {
                    // Gracefully recover if mic is temporarily claimed by another app/call
                } finally {
                    runCatching { recorder.stop() }
                    runCatching { recorder.release() }
                }

                if (speechTriggered && isActive) {
                    verifyWakeWordOnce()
                    delay(1200)
                } else {
                    delay(150)
                }
            }
        }
    }

    private fun verifyWakeWordOnce() {
        val app = application as DrStrangeApp
        isVerifyingSpeech = true
        mainHandler.post {
            app.speechEngine.startListening(
                preferOffline = currentSettings.preferOfflineSpeech,
                onReady = {},
                onRmsChanged = { rms ->
                    WakeWordStateBus.updateStatus { it.copy(liveMicLevel = rms) }
                },
                onPartial = { partial ->
                    if (matchesWakeWord(partial, currentSettings.wakeWord)) {
                        handleWakeMatched(partial)
                    }
                },
                onResult = { text ->
                    if (matchesWakeWord(text, currentSettings.wakeWord)) {
                        handleWakeMatched(text)
                    }
                    isVerifyingSpeech = false
                },
                onError = {
                    isVerifyingSpeech = false
                }
            )
        }
    }

    private fun handleWakeMatched(heard: String) {
        val app = application as DrStrangeApp
        app.speechEngine.stopListening()
        isVerifyingSpeech = false
        WakeWordStateBus.emitWakeDetected(heard)
        app.soundEngine.playWakeChime()

        // Check if the user spoke a command right after the wake word!
        val lower = heard.lowercase(Locale.getDefault())
        val wakeLower = currentSettings.wakeWord.lowercase(Locale.getDefault())
        val afterWake = lower.substringAfter(wakeLower, "").trim()

        if (afterWake.length >= 3) {
            scope.launch {
                val res = app.commandEngine.processCommand(afterWake, source = "WAKE")
                app.soundEngine.playCommandExecuted()
                app.speechEngine.speak(res.spokenReply)
            }
        } else {
            openPortalOverLockScreen(heard)
        }
    }

    private fun openPortalOverLockScreen(matched: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_WAKE_LAUNCH
            putExtra(EXTRA_MATCHED_PHRASE, matched)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(intent) }
    }

    private fun registerPhoneFallbackReceiver() {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState || phoneReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            ContextCompat.registerReceiver(
                this,
                phoneStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            phoneReceiverRegistered = true
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_wake_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_wake_desc)
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        mgr.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val triggerIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, WakeWordForegroundService::class.java).setAction(ACTION_TRIGGER_NOW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, WakeWordForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val lockNote = if (currentSettings.lockScreenListenEnabled) "Lock-screen active" else "Background active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drstrange_foreground)
            .setContentTitle("DR.Strange Ai • Local Guard")
            .setContentText("Listening for \"${currentSettings.wakeWord}\" • $lockNote")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notification_action_trigger), triggerIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        if (phoneReceiverRegistered) {
            runCatching { unregisterReceiver(phoneStateReceiver) }
            phoneReceiverRegistered = false
        }
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        WakeWordStateBus.updateStatus { it.copy(isRunning = false, liveMicLevel = 0f) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "sanctum_wake_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_STOP = "com.example.action.STOP_WAKE_SERVICE"
        const val ACTION_TRIGGER_NOW = "com.example.action.TRIGGER_PORTAL"
        const val ACTION_WAKE_LAUNCH = "com.example.action.WAKE_LAUNCH"
        const val EXTRA_MATCHED_PHRASE = "matched_phrase"

        fun matchesWakeWord(transcript: String, configuredWakeWord: String): Boolean {
            val clean = transcript.lowercase(Locale.getDefault())
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val target = configuredWakeWord.lowercase(Locale.getDefault())
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (clean.isBlank()) return false
            if (target.isNotBlank() && clean.contains(target)) return true

            // Built-in phonetic aliases for Hinglish / Indian English pronunciation of "DR.Strange"
            val aliases = if (target.contains("strange")) {
                listOf("hey strange", "doctor strange", "dr strange", "hey strenge", "strenj", "strange ai")
            } else {
                emptyList()
            }
            return aliases.any { clean.contains(it) }
        }

        fun start(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
