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
    private var idleStepDownJob: Job? = null
    private var lastAppliedHz: Float = 0f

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
     * In AUTO_ADAPTIVE mode, immediately boosts to peak 120Hz/90Hz and schedules a smooth
     * battery-saving step-down to 60Hz after 2.4s of idle reading.
     */
    fun notifyHighMotionInteraction() {
        if (!isInForeground) return
        if (currentMode == RefreshRateMode.AUTO_ADAPTIVE) {
            val peakHz = maxSupportedRefreshRateHz.toFloat().coerceAtMost(120f)
            if (lastAppliedHz < peakHz - 2f) {
                applyPreferredRefreshRate(targetHz = peakHz, allowAutoDefault = false)
            }
            scheduleIdleStepDown()
        }
    }

    private fun applyTargetForCurrentState(boostActive: Boolean) {
        idleStepDownJob?.cancel()
        when (currentMode) {
            RefreshRateMode.AUTO_ADAPTIVE -> {
                val target = if (boostActive) {
                    maxSupportedRefreshRateHz.toFloat().coerceAtMost(120f)
                } else {
                    60f
                }
                applyPreferredRefreshRate(targetHz = target, allowAutoDefault = false)
                if (boostActive) scheduleIdleStepDown()
            }
            RefreshRateMode.HZ_120 -> {
                applyPreferredRefreshRate(targetHz = 120f, allowAutoDefault = false)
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
        idleStepDownJob?.cancel()
        idleStepDownJob = scope.launch {
            delay(2400L)
            if (isInForeground && currentMode == RefreshRateMode.AUTO_ADAPTIVE) {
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
