package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

object SoundFxManager {
    private const val PREFS_NAME = "at_pos_prefs"
    private const val KEY_SFX_ENABLED = "sfx_enabled"
    private const val SAMPLE_RATE = 44100

    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var cachedEnabled: Boolean? = null

    fun isEnabled(context: Context): Boolean {
        return cachedEnabled ?: context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SFX_ENABLED, true)
            .also { cachedEnabled = it }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        cachedEnabled = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SFX_ENABLED, enabled)
            .apply()
    }

    /** Crisp supermarket barcode scanner beep */
    fun playScanBeep(context: Context) {
        vibrate(context, longArrayOf(0, 35))
        if (!isEnabled(context)) return
        playSequence(
            listOf(ToneNote(freqHz = 2150.0, durationMs = 95, gain = 0.35))
        )
    }

    /** Subtle light pop when adding / incrementing cart item */
    fun playAddTick(context: Context) {
        vibrate(context, longArrayOf(0, 18))
        if (!isEnabled(context)) return
        playSequence(
            listOf(ToneNote(freqHz = 1180.0, durationMs = 42, gain = 0.22))
        )
    }

    /** Soft low tick when decrementing or clearing cart */
    fun playRemoveTick(context: Context) {
        if (!isEnabled(context)) return
        playSequence(
            listOf(ToneNote(freqHz = 520.0, durationMs = 48, gain = 0.18))
        )
    }

    /** Ascending register chime on checkout completion */
    fun playCheckoutSuccess(context: Context) {
        vibrate(context, longArrayOf(0, 40, 55, 70))
        if (!isEnabled(context)) return
        playSequence(
            listOf(
                ToneNote(freqHz = 659.25, durationMs = 85, gain = 0.26), // E5
                ToneNote(freqHz = 830.61, durationMs = 85, gain = 0.28), // G#5
                ToneNote(freqHz = 987.77, durationMs = 150, gain = 0.32) // B5
            )
        )
    }

    /** Low double-buzz when barcode not found or stock exceeded */
    fun playError(context: Context) {
        vibrate(context, longArrayOf(0, 55, 45, 55))
        if (!isEnabled(context)) return
        playSequence(
            listOf(
                ToneNote(freqHz = 260.0, durationMs = 90, gain = 0.26),
                ToneNote(freqHz = 0.0, durationMs = 35, gain = 0.0),
                ToneNote(freqHz = 195.0, durationMs = 120, gain = 0.28)
            )
        )
    }

    private data class ToneNote(
        val freqHz: Double,
        val durationMs: Int,
        val gain: Double
    )

    private fun playSequence(notes: List<ToneNote>) {
        executor.execute {
            try {
                val totalSamples = notes.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@execute
                val buffer = ShortArray(totalSamples)
                var offset = 0
                for (note in notes) {
                    val count = (SAMPLE_RATE * note.durationMs) / 1000
                    val fadeSamples = (SAMPLE_RATE * 0.006).toInt().coerceAtLeast(1)
                    for (i in 0 until count) {
                        val sample = if (note.freqHz <= 0.0) {
                            0.0
                        } else {
                            val env = when {
                                i < fadeSamples -> i.toDouble() / fadeSamples
                                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                                else -> 1.0
                            }
                            sin(2.0 * PI * note.freqHz * i / SAMPLE_RATE) * note.gain * env
                        }
                        buffer[offset + i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    offset += count
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                val totalMs = notes.sumOf { it.durationMs } + 60L
                Thread.sleep(totalMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/restricted hardware
            }
        }
    }

    private fun vibrate(context: Context, timings: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        } catch (_: Throwable) {
            // Gracefully ignore vibration errors
        }
    }
}
