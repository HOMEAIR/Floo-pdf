package com.example.lab.engine

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Turns irregular display-frame times into equal physics steps, so the lab behaves
 * the same on 60 Hz, 120 Hz and slow devices.
 */
class FixedStepClock(
    val stepSec: Float = 1f / 120f,
    private val maxFrameSec: Float = 0.1f
) {
    private var lastNanos: Long? = null
    private var pendingSec = 0f

    /** Returns how many physics steps are due at this frame. Long stalls are capped. */
    fun stepsFor(frameNanos: Long): Int {
        val last = lastNanos
        lastNanos = frameNanos
        if (last == null) return 0
        pendingSec += ((frameNanos - last) / 1_000_000_000f).coerceIn(0f, maxFrameSec)
        val steps = (pendingSec / stepSec).toInt()
        pendingSec -= steps * stepSec
        return steps
    }
}

object LabMotion {
    /** True when this step crosses an event boundary, for events that occur [perSecond] times a second. */
    fun isEventDue(timeSec: Double, dtSec: Float, perSecond: Double): Boolean =
        ((timeSec + dtSec) * perSecond).toLong() > (timeSec * perSecond).toLong()

    /** Pendulum period including the large-swing correction (series in the amplitude). */
    fun pendulumPeriodSec(lengthM: Double, gravity: Double, angleRad: Double, omegaRad: Double): Double {
        val g = gravity.coerceAtLeast(0.01)
        val l = lengthM.coerceAtLeast(0.05)
        val cosAmplitude = (cos(angleRad) - omegaRad * omegaRad * l / (2.0 * g)).coerceIn(-0.99, 1.0)
        val a = acos(cosAmplitude)
        val a2 = a * a
        return 2.0 * PI * sqrt(l / g) * (1.0 + a2 / 16.0 + 11.0 * a2 * a2 / 3072.0)
    }
}
