package com.example.lab.engine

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
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class LabSoundEffect(val minDebounceMs: Long) {
    GLASS_CLINK(75L),
    GLASS_BREAK(140L),
    LIQUID_POUR(110L),
    WATER_SPLASH(120L),
    BUBBLE_POP(65L),
    BOILING_SIMMER(380L),
    BURNER_IGNITE(180L),
    FLAME_WHOOSH(350L),
    METAL_CLANG(80L),
    PLACEMENT_THUD(70L),
    SNAP_CLICK(55L),
    LIQUID_STIR(95L),
    SWITCH_CLICK(45L),
    MECHANICAL_SLIDE(75L),
    PRESSURE_POP(150L)
}

/**
 * Procedural PCM AudioTrack acoustic synthesizer & subtle tactile haptic engine for
 * Folio's 3D Practical Physics, Chemistry & ICT Laboratory.
 * Supports stereo pan, intensity scaling, debounce spam protection, and Robolectric-safe fallback.
 */
class LabAcousticEngine(private val context: Context?) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 24000
    private val lastPlayedAtMs = ConcurrentHashMap<LabSoundEffect, Long>()

    @Volatile var muted: Boolean = false
    @Volatile var hapticsEnabled: Boolean = true
    @Volatile var masterVolume: Float = 0.78f

    fun play(
        effect: LabSoundEffect,
        intensity: Float = 0.75f,
        panX: Float = 0f // -1.0 left .. +1.0 right
    ) {
        val clampedIntensity = intensity.coerceIn(0.08f, 1.0f)
        val now = System.currentTimeMillis()
        val prev = lastPlayedAtMs[effect] ?: 0L
        if (now - prev < effect.minDebounceMs) return
        lastPlayedAtMs[effect] = now

        if (hapticsEnabled) {
            triggerHapticFor(effect, clampedIntensity)
        }
        if (muted || masterVolume <= 0.01f) return

        val vol = (masterVolume * clampedIntensity).coerceIn(0.03f, 1.0f)
        val pan = panX.coerceIn(-1f, 1f)

        scope.launch {
            try {
                val samples = synthesizeMono(effect, vol)
                if (samples.isNotEmpty()) {
                    playStereoBuffer(samples, pan)
                }
            } catch (_: Throwable) {
                // Safe no-op in headless/Robolectric environments without AudioTrack mixer
            }
        }
    }

    fun playTuningForkTone(freqHz: Double, durationMs: Int = 680) {
        if (muted || masterVolume <= 0.01f) return
        val vol = (masterVolume * 0.55f).coerceIn(0.05f, 0.85f)
        scope.launch {
            try {
                val n = (sampleRate * durationMs) / 1000
                val out = ShortArray(n)
                val attack = (sampleRate * 0.012).toInt().coerceAtLeast(1)
                for (i in 0 until n) {
                    val tSec = i.toDouble() / sampleRate
                    val env = if (i < attack) i.toFloat() / attack else exp(-3.4f * tSec.toFloat())
                    val fundamental = sin(2.0 * PI * freqHz * tSec)
                    val overtone = sin(2.0 * PI * (freqHz * 2.0) * tSec) * 0.14
                    val s = (fundamental * 0.86 + overtone) * env * vol * 16500.0
                    out[i] = s.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playStereoBuffer(out, 0f)
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesizeMono(effect: LabSoundEffect, vol: Float): ShortArray {
        return when (effect) {
            LabSoundEffect.GLASS_CLINK -> {
                val n = (sampleRate * 115) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-34.0 * t)
                    val wave = sin(2.0 * PI * 2240.0 * t) * 0.58 +
                        sin(2.0 * PI * 3680.0 * t) * 0.30 +
                        sin(2.0 * PI * 5120.0 * t) * 0.12
                    (wave * env * vol * 17000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.GLASS_BREAK -> {
                val n = (sampleRate * 360) / 1000
                var hp = 0f
                var last = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val shatterBurst = exp(-12.5 * t)
                    val crack = if (i < 420) exp(-85.0 * t) else 0.0
                    val ring1 = sin(2.0 * PI * 2890.0 * t) * exp(-18.0 * t) * 0.32
                    val ring2 = sin(2.0 * PI * 4420.0 * t) * exp(-22.0 * t) * 0.28
                    val ring3 = sin(2.0 * PI * 6150.0 * t) * exp(-26.0 * t) * 0.22
                    val noise = (Random.nextFloat() * 2f - 1f)
                    hp = 0.88f * (hp + noise - last)
                    last = noise
                    val combined = (hp * (shatterBurst * 0.55 + crack * 0.45) + ring1 + ring2 + ring3) * vol * 21000.0
                    combined.toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.LIQUID_POUR -> {
                val n = (sampleRate * 180) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * (i.toDouble() / n))
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.22f * noise + 0.78f * lp
                    val bubbleF = 440.0 + 380.0 * sin(2.0 * PI * 14.0 * t)
                    val gurgle = sin(2.0 * PI * bubbleF * t) * 0.35
                    ((lp * 0.65 + gurgle) * env * vol * 13500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.WATER_SPLASH -> {
                val n = (sampleRate * 230) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-14.0 * t)
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.34f * noise + 0.66f * lp
                    val bloop = sin(2.0 * PI * (320.0 + 480.0 * t) * t) * exp(-22.0 * t) * 0.35
                    ((lp * 0.72 + bloop) * env * vol * 17500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.BUBBLE_POP -> {
                val n = (sampleRate * 55) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-52.0 * t)
                    val f = 520.0 + 1850.0 * (i.toDouble() / n)
                    (sin(2.0 * PI * f * t) * env * vol * 15000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.BOILING_SIMMER -> {
                val n = (sampleRate * 240) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * (i.toDouble() / n))
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.25f * noise + 0.75f * lp
                    val pop = if (i % 720 < 120) sin(2.0 * PI * (720.0 + (i % 720) * 6.0) * t) * 0.4 else 0.0
                    ((lp * 0.55 + pop) * env * vol * 11000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.BURNER_IGNITE -> {
                val n = (sampleRate * 165) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val clickEnv = exp(-110.0 * t)
                    val whooshEnv = exp(-12.0 * t)
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.20f * noise + 0.80f * lp
                    val spark = sin(2.0 * PI * 3200.0 * t) * clickEnv * 0.5
                    ((lp * whooshEnv * 0.85 + spark) * vol * 17500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.FLAME_WHOOSH -> {
                val n = (sampleRate * 210) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val env = sin(PI * (i.toDouble() / n))
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.14f * noise + 0.86f * lp
                    (lp * env * vol * 9500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.METAL_CLANG -> {
                val n = (sampleRate * 175) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-20.0 * t)
                    val wave = sin(2.0 * PI * 680.0 * t) * 0.45 +
                        sin(2.0 * PI * 1420.0 * t) * 0.35 +
                        sin(2.0 * PI * 2760.0 * t) * 0.20
                    (wave * env * vol * 17500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.PLACEMENT_THUD -> {
                val n = (sampleRate * 90) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-45.0 * t)
                    val wave = sin(2.0 * PI * 135.0 * t) * 0.72 + (Random.nextFloat() * 2f - 1f) * 0.18
                    (wave * env * vol * 16500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.SNAP_CLICK -> {
                val n = (sampleRate * 48) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-72.0 * t)
                    val wave = sin(2.0 * PI * 1450.0 * t) * 0.62 + sin(2.0 * PI * 2900.0 * t) * 0.38
                    (wave * env * vol * 16000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.LIQUID_STIR -> {
                val n = (sampleRate * 135) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * (i.toDouble() / n))
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.20f * noise + 0.80f * lp
                    val swish = lp * 0.6 + sin(2.0 * PI * 1860.0 * t) * exp(-25.0 * t) * 0.18
                    (swish * env * vol * 11500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.SWITCH_CLICK -> {
                val n = (sampleRate * 36) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-95.0 * t)
                    val wave = sin(2.0 * PI * 1850.0 * t) * 0.65 + (Random.nextFloat() * 2f - 1f) * 0.35
                    (wave * env * vol * 17000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.MECHANICAL_SLIDE -> {
                val n = (sampleRate * 110) / 1000
                var lp = 0f
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-18.0 * t)
                    val noise = Random.nextFloat() * 2f - 1f
                    lp = 0.32f * noise + 0.68f * lp
                    val scrape = lp * 0.6 + sin(2.0 * PI * 540.0 * t) * 0.25
                    (scrape * env * vol * 12500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            LabSoundEffect.PRESSURE_POP -> {
                val n = (sampleRate * 120) / 1000
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = exp(-28.0 * t)
                    val f = 220.0 * exp(-18.0 * t) + 110.0
                    val pop = sin(2.0 * PI * f * t) * 0.75 + (Random.nextFloat() * 2f - 1f) * 0.25
                    (pop * env * vol * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
        }
    }

    private fun playStereoBuffer(mono: ShortArray, panX: Float) {
        val leftGain = ((1f - panX) * 0.5f + 0.35f).coerceIn(0.25f, 1.0f)
        val rightGain = ((1f + panX) * 0.5f + 0.35f).coerceIn(0.25f, 1.0f)
        val stereo = ShortArray(mono.size * 2)
        for (i in mono.indices) {
            val s = mono[i].toFloat()
            stereo[i * 2] = (s * leftGain).toInt().coerceIn(-32767, 32767).toShort()
            stereo[i * 2 + 1] = (s * rightGain).toInt().coerceIn(-32767, 32767).toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bytes = stereo.size * 2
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, bytes))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(stereo, 0, stereo.size)
            track.play()
            Thread.sleep((mono.size * 1000L / sampleRate) + 45L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerHapticFor(effect: LabSoundEffect, intensity: Float) {
        val ctx = context ?: return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            val (ms, amp) = when (effect) {
                LabSoundEffect.GLASS_BREAK -> 48L to (220 * intensity).toInt().coerceIn(80, 255)
                LabSoundEffect.SNAP_CLICK, LabSoundEffect.SWITCH_CLICK -> 12L to (95 * intensity).toInt().coerceIn(35, 160)
                LabSoundEffect.PRESSURE_POP, LabSoundEffect.BURNER_IGNITE -> 26L to (160 * intensity).toInt().coerceIn(60, 220)
                else -> 14L to (70 * intensity).toInt().coerceIn(25, 140)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                vibrator.vibrate(ms)
            }
        } catch (_: Throwable) {
        }
    }
}
