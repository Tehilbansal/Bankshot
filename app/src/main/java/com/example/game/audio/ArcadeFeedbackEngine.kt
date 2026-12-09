package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.model.PhysicsEvent
import com.example.game.model.PhysicsEventType
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Self-contained offline arcade synthesizer + haptic controller.
 * Generates crisp procedural PCM sound effects in memory (zero external media files needed)
 * and respects sound/haptics settings toggles cleanly.
 */
class ArcadeFeedbackEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun handleEvent(event: PhysicsEvent) {
        when (event.type) {
            PhysicsEventType.LAUNCH -> {
                playSweep(startHz = 210.0, endHz = 560.0, durationMs = 95, volume = 0.25f)
                vibrate(18L, 110)
            }
            PhysicsEventType.RAIL_BOUNCE -> {
                val pitch = 300.0 + (event.comboCount.coerceAtMost(8) * 35.0)
                playTone(freqHz = pitch, durationMs = 55, volume = 0.22f)
                vibrate(10L, 70)
            }
            PhysicsEventType.WALL_BOUNCE -> {
                val pitch = 370.0 + (event.comboCount.coerceAtMost(8) * 42.0)
                playTone(freqHz = pitch, durationMs = 65, volume = 0.26f)
                vibrate(14L, 95)
            }
            PhysicsEventType.BUMPER_HIT -> {
                val pitch = 440.0 + (event.comboCount.coerceAtMost(8) * 55.0)
                playSweep(startHz = pitch, endHz = pitch * 1.25, durationMs = 85, volume = 0.30f)
                vibrate(22L, 150)
            }
            PhysicsEventType.BOOST_BUMPER_HIT -> {
                val pitch = 520.0 + (event.comboCount.coerceAtMost(8) * 65.0)
                playSweep(startHz = pitch, endHz = pitch * 1.65, durationMs = 130, volume = 0.34f)
                vibrate(32L, 210)
            }
            PhysicsEventType.TARGET_COLLECTED -> {
                val base = 640.0 + (event.comboCount.coerceAtMost(8) * 75.0)
                playChord(listOf(base, base * 1.25, base * 1.5), durationMs = 150, volume = 0.30f)
                vibrate(24L, 175)
            }
            PhysicsEventType.EXIT_UNLOCKED -> {
                playChord(listOf(523.25, 659.25, 783.99, 1046.5), durationMs = 240, volume = 0.32f)
                vibrate(42L, 210)
            }
            PhysicsEventType.LEVEL_CLEARED -> {
                playChord(listOf(523.25, 659.25, 783.99, 1046.5, 1318.5), durationMs = 340, volume = 0.34f)
                vibrate(55L, 230)
            }
            PhysicsEventType.LEVEL_FAILED -> {
                playSweep(startHz = 310.0, endHz = 130.0, durationMs = 240, volume = 0.28f)
                vibrate(65L, 180)
            }
        }
    }

    fun playAimTick() {
        vibrate(6L, 50)
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
                v.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Ignore haptic failures on devices without vibration support
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, volume: Float) {
        if (!soundEnabled) return
        playPcm(durationMs) { t, dur ->
            val env = exp(-5.0 * t / dur)
            sin(2.0 * PI * freqHz * t) * env * volume
        }
    }

    private fun playSweep(startHz: Double, endHz: Double, durationMs: Int, volume: Float) {
        if (!soundEnabled) return
        playPcm(durationMs) { t, dur ->
            val frac = (t / dur).coerceIn(0.0, 1.0)
            val instFreq = startHz + (endHz - startHz) * frac * 0.5
            val env = exp(-4.2 * frac)
            sin(2.0 * PI * instFreq * t) * env * volume
        }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int, volume: Float) {
        if (!soundEnabled || freqs.isEmpty()) return
        val inv = 1.0 / freqs.size
        playPcm(durationMs) { t, dur ->
            val env = exp(-3.5 * t / dur)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t)
            }
            sum * inv * env * volume
        }
    }

    private fun playPcm(durationMs: Int, sampleAt: (Double, Double) -> Double) {
        audioExecutor.execute {
            if (!soundEnabled) return@execute
            try {
                val sampleRate = 22050
                val sampleCount = ((sampleRate * durationMs) / 1000).coerceAtLeast(256)
                val durSec = durationMs / 1000.0
                val buffer = ShortArray(sampleCount)
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / sampleRate
                    val v = sampleAt(t, durSec).coerceIn(-0.95, 0.95)
                    buffer[i] = (v * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 25L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Gracefully ignore audio errors on headless/muted environments
            }
        }
    }

    fun release() {
        audioExecutor.shutdownNow()
    }
}
