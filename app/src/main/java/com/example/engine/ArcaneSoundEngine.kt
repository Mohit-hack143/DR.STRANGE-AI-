package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class ArcaneSoundEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 24000

    @Volatile
    var soundEffectsEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    fun playWakeChime() {
        hapticPulse(longArrayOf(0, 28, 35, 42))
        if (!soundEffectsEnabled) return
        // Shimmering mystic ascending chord: D5 -> A5 -> D6 -> F#6 harmonics
        playSynthesized(durationMs = 440) { t, progress ->
            val env = exp(-t * 5.2) * (1.0 - exp(-t * 90.0))
            val sweep = 587.33 + progress * 293.66
            val f1 = sin(2.0 * PI * 587.33 * t) * 0.34
            val f2 = sin(2.0 * PI * 880.0 * t) * (if (t > 0.05) 0.28 else 0.08)
            val f3 = sin(2.0 * PI * sweep * t) * 0.24
            val shimmer = sin(2.0 * PI * 1760.0 * t) * 0.12 * sin(2.0 * PI * 9.0 * t)
            (f1 + f2 + f3 + shimmer) * env
        }
    }

    fun playCommandExecuted() {
        hapticPulse(longArrayOf(0, 22))
        if (!soundEffectsEnabled) return
        // Crisp portal confirmation double harmonic
        playSynthesized(durationMs = 310) { t, _ ->
            val first = if (t < 0.12) {
                val e = exp(-t * 22.0) * (1.0 - exp(-t * 160.0))
                sin(2.0 * PI * 659.25 * t) * 0.45 * e
            } else 0.0
            val t2 = (t - 0.075).coerceAtLeast(0.0)
            val second = if (t >= 0.075) {
                val e = exp(-t2 * 11.0) * (1.0 - exp(-t2 * 140.0))
                (sin(2.0 * PI * 987.77 * t2) * 0.38 + sin(2.0 * PI * 1318.5 * t2) * 0.22) * e
            } else 0.0
            first + second
        }
    }

    fun playErrorTone() {
        hapticPulse(longArrayOf(0, 45, 50, 45))
        if (!soundEffectsEnabled) return
        // Subtle low arcane dissonance
        playSynthesized(durationMs = 320) { t, progress ->
            val env = exp(-t * 7.5) * (1.0 - exp(-t * 80.0))
            val f = 260.0 - progress * 75.0
            (sin(2.0 * PI * f * t) * 0.4 + sin(2.0 * PI * (f * 1.414) * t) * 0.18) * env
        }
    }

    fun playSpamBlocked() {
        hapticPulse(longArrayOf(0, 60, 40, 80))
        if (!soundEffectsEnabled) return
        // Protective crystalline shield deflection thrum
        playSynthesized(durationMs = 380) { t, progress ->
            val env = exp(-t * 6.0) * (1.0 - exp(-t * 180.0))
            val sweep = 420.0 - progress * 220.0
            val pulse = 0.7 + 0.3 * sin(2.0 * PI * 18.0 * t)
            (sin(2.0 * PI * sweep * t) * 0.42 + sin(2.0 * PI * sweep * 2.0 * t) * 0.18) * env * pulse
        }
    }

    fun playCallAnnounceChime() {
        hapticPulse(longArrayOf(0, 30, 60, 30))
        if (!soundEffectsEnabled) return
        // Celestial alert triad before reading caller name
        playSynthesized(durationMs = 460) { t, _ ->
            val note1 = exp(-t * 9.0) * sin(2.0 * PI * 523.25 * t) * 0.32
            val t2 = (t - 0.11).coerceAtLeast(0.0)
            val note2 = if (t >= 0.11) exp(-t2 * 8.5) * sin(2.0 * PI * 783.99 * t2) * 0.35 else 0.0
            val t3 = (t - 0.22).coerceAtLeast(0.0)
            val note3 = if (t >= 0.22) exp(-t3 * 7.5) * sin(2.0 * PI * 1046.5 * t3) * 0.32 else 0.0
            note1 + note2 + note3
        }
    }

    fun playOrbTap() {
        hapticPulse(longArrayOf(0, 18))
        if (!soundEffectsEnabled) return
        playSynthesized(durationMs = 130) { t, progress ->
            val env = exp(-t * 28.0) * (1.0 - exp(-t * 200.0))
            val freq = 480.0 + progress * 400.0
            sin(2.0 * PI * freq * t) * 0.36 * env
        }
    }

    private fun playSynthesized(
        durationMs: Int,
        wave: (timeSec: Double, progress: Double) -> Double
    ) {
        scope.launch {
            runCatching {
                val count = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / sampleRate
                    val progress = i.toDouble() / count.coerceAtLeast(1)
                    val sample = (wave(t, progress) * 0.72).coerceIn(-1.0, 1.0)
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(buffer.size * 2)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep((durationMs + 80).toLong())
                track.stop()
                track.release()
            }
        }
    }

    private fun hapticPulse(pattern: LongArray) {
        if (!hapticsEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }
}
