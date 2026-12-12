package com.example.audio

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
import kotlin.math.sin

class FeedbackManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var vibrationEnabled: Boolean = true

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun onTurnStart() {
        if (soundEnabled) playNotes(listOf(660.0 to 90, 880.0 to 130))
        if (vibrationEnabled) vibratePattern(longArrayOf(0, 60, 40, 80))
    }

    fun onVotingStart() {
        if (soundEnabled) playNotes(listOf(523.25 to 100, 659.25 to 100, 783.99 to 150))
        if (vibrationEnabled) vibratePattern(longArrayOf(0, 90, 50, 90))
    }

    fun onReveal() {
        if (soundEnabled) playNotes(listOf(392.0 to 110, 587.33 to 180))
        if (vibrationEnabled) vibrateSingle(70)
    }

    fun onRoundWin(crewWon: Boolean) {
        if (soundEnabled) {
            val notes = if (crewWon) {
                listOf(523.25 to 100, 659.25 to 100, 783.99 to 100, 1046.5 to 220)
            } else {
                listOf(311.13 to 130, 277.18 to 130, 220.0 to 250)
            }
            playNotes(notes)
        }
        if (vibrationEnabled) vibratePattern(longArrayOf(0, 80, 50, 120))
    }

    fun onTap() {
        if (vibrationEnabled) vibrateSingle(25)
    }

    private fun vibrateSingle(durationMs: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(durationMs)
        }
    }

    private fun vibratePattern(pattern: LongArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(pattern, -1)
        }
    }

    private fun playNotes(notes: List<Pair<Double, Int>>) {
        scope.launch {
            try {
                val sampleRate = 22050
                val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
                if (totalSamples <= 0) return@launch
                val pcm = ShortArray(totalSamples)
                var offset = 0
                for ((freq, durationMs) in notes) {
                    val count = (sampleRate * durationMs) / 1000
                    for (i in 0 until count) {
                        val env = when {
                            i < 200 -> i / 200.0
                            i > count - 300 -> (count - i).coerceAtLeast(0) / 300.0
                            else -> 1.0
                        }
                        val sample = sin(2.0 * PI * freq * i / sampleRate) * 0.25 * env
                        pcm[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
                    }
                    offset += count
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
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val totalMs = notes.sumOf { it.second }.toLong() + 120L
                kotlinx.coroutines.delay(totalMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Ignore audio playback errors on restricted devices
            }
        }
    }
}
