package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class RemoteSirenEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var sirenJob: Job? = null
    private var previousAlarmVolume: Int? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun startSiren() {
        if (sirenJob?.isActive == true) return
        _isPlaying.value = true
        runCatching {
            val am = context.getSystemService(AudioManager::class.java)
            if (am != null) {
                previousAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                am.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)
            }
        }
        sirenJob = scope.launch {
            val sampleRate = 24000
            val cycleMs = 900
            val count = (sampleRate * cycleMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val freq = if (progress < 0.5) {
                    680.0 + (progress * 2.0) * 640.0
                } else {
                    1320.0 - ((progress - 0.5) * 2.0) * 640.0
                }
                val t = i.toDouble() / sampleRate
                val s = (sin(2.0 * PI * freq * t) * 0.72 + sin(4.0 * PI * freq * t) * 0.22).coerceIn(-1.0, 1.0)
                pcm[i] = (s * Short.MAX_VALUE).toInt().toShort()
            }

            val track = runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build().apply {
                        write(pcm, 0, pcm.size)
                        setLoopPoints(0, pcm.size, -1)
                        play()
                    }
            }.getOrNull()

            try {
                while (isActive) {
                    pulseVibrate()
                    kotlinx.coroutines.delay(950)
                }
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
            }
        }
    }

    fun stopSiren() {
        sirenJob?.cancel()
        sirenJob = null
        _isPlaying.value = false
        runCatching {
            val prev = previousAlarmVolume
            if (prev != null) {
                val am = context.getSystemService(AudioManager::class.java)
                am?.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
                previousAlarmVolume = null
            }
        }
    }

    private fun pulseVibrate() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            val pattern = longArrayOf(0, 320, 120, 320)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }
}
