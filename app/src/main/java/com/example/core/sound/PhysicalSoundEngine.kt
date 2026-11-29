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
    private val sampleRate = 24000
    private var lastStrokeSoundTime = 0L

    var masterSoundEnabled: Boolean = true
    var pageTurnSoundEnabled: Boolean = true
    var pageTurnVolume: Float = 0.80f

    var pencilSoundEnabled: Boolean = true
    var penSoundEnabled: Boolean = true
    var highlighterSoundEnabled: Boolean = true
    var eraserSoundEnabled: Boolean = true
    var writingVolume: Float = 0.68f
    var hapticsEnabled: Boolean = true

    /**
     * Synthesizes a multi-stage realistic paper leaf flip:
     * Stage 1: Soft finger-edge paper lift whisper
     * Stage 2: Air-resistance curved-sheet whoosh with paper-fiber resonance
     * Stage 3: Gentle paper-on-paper settle thump against the opposite stack
     */
    fun playPageTurn(isFast: Boolean) {
        if (hapticsEnabled) {
            triggerHaptic(if (isFast) 16L else 10L, if (isFast) 88 else 52)
        }
        if (!masterSoundEnabled || !pageTurnSoundEnabled || pageTurnVolume <= 0.01f) return

        scope.launch {
            try {
                val durationMs = if (isFast) 175 else 340
                val numSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(numSamples)

                var lp1 = 0f
                var lp2 = 0f
                var hpPrev = 0f
                var lastNoise = 0f
                val vol = pageTurnVolume.coerceIn(0f, 1f)

                for (i in 0 until numSamples) {
                    val t = i.toFloat() / numSamples

                    // Multi-stage realistic paper flip envelope
                    val liftEnv = exp(-48f * (t - 0.14f) * (t - 0.14f)) * 0.45f
                    val sweepPeak = if (isFast) 0.42f else 0.52f
                    val sweepWidth = if (isFast) 18f else 11f
                    val sweepEnv = exp(-sweepWidth * (t - sweepPeak) * (t - sweepPeak))
                    val settleEnv = exp(-85f * (t - 0.86f) * (t - 0.86f)) * 0.35f
                    val flutter = 0.84f + 0.16f * sin(t * PI * (if (isFast) 5.0 else 3.5)).toFloat()

                    val noise = Random.nextFloat() * 2f - 1f

                    // Dynamic cutoff shifts higher during mid-flip whoosh, warmer at settle
                    val alpha = if (isFast) {
                        (0.18f + 0.28f * sweepEnv).coerceIn(0.10f, 0.48f)
                    } else {
                        (0.12f + 0.18f * sweepEnv).coerceIn(0.08f, 0.34f)
                    }

                    // Band-pass paper texture filter (high-pass removes rumble, 2-pole low-pass shapes paper sheen)
                    val hp = 0.86f * (hpPrev + noise - lastNoise)
                    lastNoise = noise
                    hpPrev = hp

                    lp1 = alpha * hp + (1f - alpha) * lp1
                    lp2 = alpha * lp1 + (1f - alpha) * lp2

                    // Subtle low warm thud when leaf settles onto opposite stack
                    val settleThud = sin(2.0 * PI * 115.0 * (i.toDouble() / sampleRate)).toFloat() * settleEnv * 0.25f

                    val combined = ((lp2 * (liftEnv + sweepEnv * flutter + settleEnv * 0.6f)) + settleThud) * vol * 19500f
                    buffer[i] = combined.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playPcmBuffer(buffer)
            } catch (_: Exception) {
            }
        }
    }

    fun playCameraShutterClick() {
        if (hapticsEnabled) triggerHaptic(18L, 95)
        if (!masterSoundEnabled) return
        scope.launch {
            try {
                val durationMs = 55
                val numSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toFloat() / numSamples
                    val env = exp(-28f * t)
                    val click = (Random.nextFloat() * 2f - 1f) * 0.65f +
                        sin(2.0 * PI * 1400.0 * i / sampleRate).toFloat() * 0.35f
                    buffer[i] = (click * env * 15000f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playPcmBuffer(buffer)
            } catch (_: Exception) {
            }
        }
    }

    fun playWritingStrokeTick(type: WritingSoundType, speedNormalized: Float = 0.5f) {
        val now = System.currentTimeMillis()
        if (now - lastStrokeSoundTime < 60L) return
        lastStrokeSoundTime = now

        if (!masterSoundEnabled) return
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
                            filterState = 0.45f * noise + 0.55f * filterState
                            val grain = if (i % 19 == 0) noise * 0.6f else 0f
                            (filterState + grain) * 0.42f
                        }
                        WritingSoundType.PEN -> {
                            filterState = 0.28f * noise + 0.72f * filterState
                            filterState * 0.28f
                        }
                        WritingSoundType.HIGHLIGHTER -> {
                            filterState = 0.18f * noise + 0.82f * filterState
                            filterState * 0.38f
                        }
                        WritingSoundType.ERASER -> {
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

    /**
     * Synthesizes a realistic physical rubber-on-paper rubbing sound ("rubber diye khata moshar sound"):
     * combines warm low-mid elastic rubber grip resonance, soft paper-fiber friction whisper,
     * and subtle speed-reactive micro-haptic pulses when actively rubbing off ink/graphite.
     */
    fun playPhysicalRubberEraseTick(speedNormalized: Float = 0.6f, rubbingInk: Boolean = true) {
        val now = System.currentTimeMillis()
        if (now - lastStrokeSoundTime < 48L) return
        lastStrokeSoundTime = now

        val clampedSpeed = speedNormalized.coerceIn(0.15f, 1.0f)
        if (hapticsEnabled && rubbingInk) {
            triggerHaptic(
                durationMs = 6L,
                amplitude = (24 + (clampedSpeed * 34f).toInt()).coerceIn(20, 64)
            )
        }

        if (!masterSoundEnabled || !eraserSoundEnabled || writingVolume <= 0.01f) return

        scope.launch {
            try {
                val durationMs = 58
                val numSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(numSamples)

                var lp1 = 0f
                var lp2 = 0f
                var hpPrev = 0f
                var lastNoise = 0f
                val inkBoost = if (rubbingInk) 1.0f else 0.58f
                val vol = (writingVolume * inkBoost * (0.55f + 0.45f * clampedSpeed)).coerceIn(0f, 1f)
                val rubberGripFreq = 210.0 + clampedSpeed * 195.0

                for (i in 0 until numSamples) {
                    val t = i.toFloat() / numSamples
                    // Soft attack/decay rub envelope
                    val env = sin(t * PI).toFloat()
                    val noise = Random.nextFloat() * 2f - 1f

                    // Band-passed paper-grain friction (warm muted sweep)
                    val hp = 0.80f * (hpPrev + noise - lastNoise)
                    lastNoise = noise
                    hpPrev = hp

                    val alpha = (0.09f + 0.12f * clampedSpeed).coerceIn(0.08f, 0.24f)
                    lp1 = alpha * hp + (1f - alpha) * lp1
                    lp2 = alpha * lp1 + (1f - alpha) * lp2

                    // Elastic rubber-against-paper grip thrum (soft damped resonance)
                    val gripWave = sin(2.0 * PI * rubberGripFreq * (i.toDouble() / sampleRate)).toFloat()
                    val rubberBody = lp2 * 0.78f + (gripWave * (0.28f + 0.35f * lp1) * (if (rubbingInk) 0.34f else 0.18f))

                    val sample = (rubberBody * env * vol * 16500f).toInt().coerceIn(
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
                .setBufferSizeInBytes(
                    byteCount.coerceAtLeast(
                        AudioTrack.getMinBufferSize(
                            sampleRate,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT
                        )
                    )
                )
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
