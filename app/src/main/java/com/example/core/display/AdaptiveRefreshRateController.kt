package com.example.core.display

import android.app.Activity
import android.os.Build
import android.view.Display
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.core.database.RefreshRateMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * CompositionLocal hook allowing any high-motion gesture (pinch-zoom, page curl, scroll, pen ink)
 * to pulse the display up to peak 120Hz / 90Hz in Auto Adaptive mode.
 */
val LocalRefreshRateBooster = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Adaptive 120Hz / 90Hz / 60Hz / Auto Refresh Rate Engine.
 * - Inspects native hardware Display.Modes matching current physical resolution.
 * - In AUTO_ADAPTIVE mode: boosts to peak display refresh rate (120Hz / 90Hz) on interaction
 *   and gracefully eases back down to 60Hz after 2.4s of still reading to save power.
 * - Automatically steps down to 60Hz / system default whenever the app moves to background
 *   (onPause / onStop) and restores seamlessly onResume.
 */
class AdaptiveRefreshRateController(
    private val activity: Activity,
    private val scope: CoroutineScope
) {
    private var currentMode: RefreshRateMode = RefreshRateMode.AUTO_ADAPTIVE
    private var isInForeground: Boolean = true
    private var lockPeakForActiveScreen: Boolean = false
    private var idleStepDownJob: Job? = null
    private var lastAppliedHz: Float = 0f
    private var lastIdleScheduleUptimeMs: Long = 0L

    val maxSupportedRefreshRateHz: Int
        get() {
            val modes = getCurrentResolutionModes()
            val peak = modes.maxOfOrNull { it.refreshRate } ?: getDisplayRefreshRateFallback()
            return peak.toInt().coerceAtLeast(60)
        }

    fun setUserMode(mode: RefreshRateMode) {
        currentMode = mode
        if (isInForeground) {
            applyTargetForCurrentState(boostActive = true)
        }
    }

    /**
     * Locks the hardware display to its peak 120Hz / 90Hz refresh rate continuously while the user
     * is inside the PDF Reader/Editor, Notepad, or Live Scanner, preventing any 60Hz step-down lag!
     */
    fun setScreenHighRefreshLock(locked: Boolean) {
        if (lockPeakForActiveScreen == locked) return
        lockPeakForActiveScreen = locked
        if (isInForeground) {
            applyTargetForCurrentState(boostActive = true)
        }
    }

    fun onForegroundResumed() {
        isInForeground = true
        applyTargetForCurrentState(boostActive = true)
    }

    fun onBackgroundPaused() {
        isInForeground = false
        idleStepDownJob?.cancel()
        // Adaptive background power saving: step down to 60Hz / system default while backgrounded
        applyPreferredRefreshRate(targetHz = 60f, allowAutoDefault = true)
    }

    /**
     * Called during active touch, pinch-zoom, fling scrolling, 3D book curl, or pen drawing.
     * Zero-allocation fast path: only touches window attributes if not already at peak Hz,
     * and throttles idle step-down timer rescheduling to at most once every 650ms (zero 240Hz Job churn!).
     */
    fun notifyHighMotionInteraction() {
        if (!isInForeground) return
        if (currentMode == RefreshRateMode.AUTO_ADAPTIVE) {
            val peakHz = maxSupportedRefreshRateHz.toFloat().coerceAtMost(144f)
            if (lastAppliedHz < peakHz - 2f) {
                applyPreferredRefreshRate(targetHz = peakHz, allowAutoDefault = false)
            }
            if (!lockPeakForActiveScreen) {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastIdleScheduleUptimeMs >= 650L || idleStepDownJob?.isActive != true) {
                    lastIdleScheduleUptimeMs = now
                    scheduleIdleStepDown()
                }
            }
        }
    }

    private fun applyTargetForCurrentState(boostActive: Boolean) {
        idleStepDownJob?.cancel()
        when (currentMode) {
            RefreshRateMode.AUTO_ADAPTIVE -> {
                val target = if (boostActive || lockPeakForActiveScreen) {
                    maxSupportedRefreshRateHz.toFloat().coerceAtMost(144f)
                } else {
                    60f
                }
                applyPreferredRefreshRate(targetHz = target, allowAutoDefault = false)
                if (boostActive && !lockPeakForActiveScreen) {
                    lastIdleScheduleUptimeMs = android.os.SystemClock.uptimeMillis()
                    scheduleIdleStepDown()
                }
            }
            RefreshRateMode.HZ_120 -> {
                applyPreferredRefreshRate(targetHz = maxSupportedRefreshRateHz.toFloat().coerceAtLeast(120f), allowAutoDefault = false)
            }
            RefreshRateMode.HZ_90 -> {
                applyPreferredRefreshRate(targetHz = 90f, allowAutoDefault = false)
            }
            RefreshRateMode.HZ_60 -> {
                applyPreferredRefreshRate(targetHz = 60f, allowAutoDefault = false)
            }
        }
    }

    private fun scheduleIdleStepDown() {
        if (lockPeakForActiveScreen) {
            idleStepDownJob?.cancel()
            return
        }
        idleStepDownJob?.cancel()
        idleStepDownJob = scope.launch {
            delay(4500L)
            if (isInForeground && !lockPeakForActiveScreen && currentMode == RefreshRateMode.AUTO_ADAPTIVE) {
                applyPreferredRefreshRate(targetHz = 60f, allowAutoDefault = false)
            }
        }
    }

    private fun applyPreferredRefreshRate(targetHz: Float, allowAutoDefault: Boolean) {
        val window = activity.window ?: return
        if (abs(lastAppliedHz - targetHz) < 1f && !allowAutoDefault) return

        try {
            val params = window.attributes
            if (allowAutoDefault) {
                params.preferredDisplayModeId = 0
                params.preferredRefreshRate = 0f
                lastAppliedHz = 60f
                window.attributes = params
                return
            }

            val modes = getCurrentResolutionModes()
            val bestMode = if (modes.isNotEmpty()) {
                // Prefer modes at or below targetHz closest to targetHz; if none, pick closest overall
                modes.filter { it.refreshRate <= targetHz + 2.5f }
                    .maxByOrNull { it.refreshRate }
                    ?: modes.minByOrNull { abs(it.refreshRate - targetHz) }
            } else null

            if (bestMode != null) {
                params.preferredDisplayModeId = bestMode.modeId
                params.preferredRefreshRate = bestMode.refreshRate
                lastAppliedHz = bestMode.refreshRate
            } else {
                params.preferredRefreshRate = targetHz
                lastAppliedHz = targetHz
            }
            window.attributes = params
        } catch (_: Exception) {
            // Safe fallback on headless / Robolectric / older OEM windows
        }
    }

    private fun getActiveDisplay(): Display? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager?.defaultDisplay
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getCurrentResolutionModes(): List<Display.Mode> {
        val display = getActiveDisplay() ?: return emptyList()
        return try {
            val active = display.mode
            val allModes = display.supportedModes?.toList() ?: return emptyList()
            val sameRes = allModes.filter {
                it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight
            }
            sameRes.ifEmpty { allModes }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun getDisplayRefreshRateFallback(): Float {
        return try {
            getActiveDisplay()?.refreshRate ?: 60f
        } catch (_: Exception) {
            60f
        }
    }
}
