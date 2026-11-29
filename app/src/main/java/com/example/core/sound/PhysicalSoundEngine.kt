package com.example.core.sound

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
import kotlin.random.Random

enum class WritingSoundType {
    PENCIL,
    PEN,
    HIGHLIGHTER,
    ERASER
}

class PhysicalSoundEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private var lastStrokeSoundTime = 0L

    var pageTurnSoundEnabled: Boolean = true
    var pageTurnVolume: Float = 0.75f

    var pencilSoundEnabled: Boolean = true
    var penSoundEnabled: Boolean = true
    var highlighterSoundEnabled: Boolean = true
    var eraserSoundEnabled: Boolean = true
    var writingVolume: Float = 0.65f
    var hapticsEnabled: Boolean = true

    fun playPageTurn(isFast: Boolean) {
        if (hapticsEnabled) {
            triggerHaptic(if (isFast) 16L else 10L, if (isFast) 90 else 55)
        }
        if (!pageTurnSoundEnabled || pageTurnVolume <= 0.01f) return

        scope.launch {
            try {
                val durationMs = if (isFast) 150 else 280
                val numSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(numSamples)

                // Band-filtered organic paper rustle synthesis
                var prev1 = 0f
                var prev2 = 0f
                val alpha = if (isFast) 0.36f else 0.22f
                val vol = pageTurnVolume.coerceIn(0f, 1f)

                for (i in 0 until numSamples) {
                    val t = i.toFloat() / numSamples
                    // Asymmetric paper-bend envelope: soft lift, crisp mid-flip snap, gentle settle
                    val env = if (isFast) {
                        sin(t * PI).toFloat() * exp(-1.8f * (t - 0.35f) * (t - 0.35f))
                    } else {
                        val lift = sin(t * PI).toFloat()
                        val flutter = 0.75f + 0.25f * sin(t * PI * 3.0).toFloat()
                        lift * flutter
                    }

                    val white = Random.nextFloat() * 2f - 1f
                    // Simple resonant paper filter
                    val filtered = alpha * white + (1f - alpha) * prev1 - 0.18f * prev2
                    prev2 = prev1
                    prev1 = filtered

                    val sample = (filtered * env * vol * 16500f).toInt().coerceIn(
                        Short.MIN_VALUE.toInt(),
                        Short.MAX_VALUE.toInt()
                    )
                    buffer[i] = sample.toShort()
                }
                playPcmBuffer(buffer)
            } catch (_: Exception) {
            }
        }
    }

    fun playWritingStrokeTick(type: WritingSoundType, speedNormalized: Float = 0.5f) {
        val now = System.currentTimeMillis()
        if (now - lastStrokeSoundTime < 65L) return
        lastStrokeSoundTime = now

        val enabled = when (type) {
            WritingSoundType.PENCIL -> pencilSoundEnabled
            WritingSoundType.PEN -> penSoundEnabled
            WritingSoundType.HIGHLIGHTER -> highlighterSoundEnabled
            WritingSoundType.ERASER -> eraserSoundEnabled
        }
        if (!enabled || writingVolume <= 0.01f) return

        scope.launch {
            try {
                val durationMs = when (type) {
                    WritingSoundType.PENCIL -> 45
                    WritingSoundType.PEN -> 35
                    WritingSoundType.HIGHLIGHTER -> 55
                    WritingSoundType.ERASER -> 65
                }
                val numSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(numSamples)
                var filterState = 0f
                val vol = (writingVolume * (0.6f + 0.4f * speedNormalized.coerceIn(0.1f, 1f))).coerceIn(0f, 1f)

                for (i in 0 until numSamples) {
                    val t = i.toFloat() / numSamples
                    val env = sin(t * PI).toFloat()
                    val noise = Random.nextFloat() * 2f - 1f

                    val shaped = when (type) {
                        WritingSoundType.PENCIL -> {
                            // Graphite grain texture: higher frequency micro-clicks + paper friction
                            filterState = 0.45f * noise + 0.55f * filterState
                            val grain = if (i % 19 == 0) noise * 0.6f else 0f
                            (filterState + grain) * 0.42f
                        }
                        WritingSoundType.PEN -> {
                            // Smooth nib glide: crisp high-mid whisper
                            filterState = 0.28f * noise + 0.72f * filterState
                            filterState * 0.28f
                        }
                        WritingSoundType.HIGHLIGHTER -> {
                            // Felt chisel marker: warm mid-frequency swoosh
                            filterState = 0.18f * noise + 0.82f * filterState
                            filterState * 0.38f
                        }
                        WritingSoundType.ERASER -> {
                            // Rubber friction: lower-frequency warm rub
                            filterState = 0.11f * noise + 0.89f * filterState
                            filterState * 0.52f
                        }
                    }

                    val sample = (shaped * env * vol * 13000f).toInt().coerceIn(
                        Short.MIN_VALUE.toInt(),
                        Short.MAX_VALUE.toInt()
                    )
                    buffer[i] = sample.toShort()
                }
                playPcmBuffer(buffer)
            } catch (_: Exception) {
            }
        }
    }

    fun triggerHaptic(durationMs: Long = 10L, amplitude: Int = 60) {
        if (!hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            durationMs,
                            amplitude.coerceIn(1, 255)
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun playPcmBuffer(buffer: ShortArray) {
        var audioTrack: AudioTrack? = null
        try {
            val byteCount = buffer.size * 2
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                .setBufferSizeInBytes(byteCount.coerceAtLeast(AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(buffer, 0, buffer.size)
            audioTrack.play()
            Thread.sleep((buffer.size * 1000L / sampleRate) + 30L)
        } catch (_: Exception) {
        } finally {
            try {
                audioTrack?.stop()
                audioTrack?.release()
            } catch (_: Exception) {
            }
        }
    }
}
