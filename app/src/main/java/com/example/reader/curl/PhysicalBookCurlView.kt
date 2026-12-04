package com.example.reader.curl

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import com.example.core.database.ReaderColorFilterMode
import com.example.core.display.LocalRefreshRateBooster
import com.example.editor.rubberBandResistance
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Ultra-Smooth 120Hz 3D Physical Book Page-Curl View.
 * - Velocity-coupled spring physics with smooth low-pass paper drag tracking & full edge clearance.
 * - Zero-blink transition latch: holds the exact landed page bitmap seamlessly across both
 *   forward and backward turns so the previous page NEVER blinks or flashes back.
 * - Preserves exact PDF page aspect ratio + butter rubber-band 2-finger pinch & focal double-tap zoom.
 */
@Composable
fun PhysicalBookCurlView(
    currentBitmap: Bitmap?,
    nextBitmap: Bitmap?,
    prevBitmap: Bitmap?,
    rightSpreadBitmap: Bitmap? = null,
    nextRightSpreadBitmap: Bitmap? = null,
    prevRightSpreadBitmap: Bitmap? = null,
    isDoublePageSpread: Boolean = false,
    currentPageIndex: Int = 0,
    totalPages: Int = 1,
    canTurnNext: Boolean,
    canTurnPrev: Boolean,
    colorFilterMode: ReaderColorFilterMode,
    onTurnNext: (isFast: Boolean) -> Unit,
    onTurnPrev: (isFast: Boolean) -> Unit,
    onRequestZoom: (Float, Offset) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val boostRefreshRate by rememberUpdatedState(LocalRefreshRateBooster.current)
    val latestCurrentBitmap by rememberUpdatedState(currentBitmap)
    val latestNextBitmap by rememberUpdatedState(nextBitmap)
    val latestPrevBitmap by rememberUpdatedState(prevBitmap)
    val latestRightSpreadBitmap by rememberUpdatedState(rightSpreadBitmap)
    val latestNextRightSpreadBitmap by rememberUpdatedState(nextRightSpreadBitmap)
    val latestPrevRightSpreadBitmap by rememberUpdatedState(prevRightSpreadBitmap)
    val latestCurrentPageIndex by rememberUpdatedState(currentPageIndex)
    val latestCanTurnNext by rememberUpdatedState(canTurnNext)
    val latestCanTurnPrev by rememberUpdatedState(canTurnPrev)
    val latestIsDoubleSpread by rememberUpdatedState(isDoublePageSpread)
    val latestOnTurnNext by rememberUpdatedState(onTurnNext)
    val latestOnTurnPrev by rememberUpdatedState(onTurnPrev)
    val latestOnRequestZoom by rememberUpdatedState(onRequestZoom)
    val latestOnCenterTap by rememberUpdatedState(onCenterTap)

    var isCurling by remember { mutableStateOf(false) }
    var isTurningForward by remember { mutableStateOf(true) }
    var anchorCornerY by remember { mutableFloatStateOf(1f) }
    val curlXAnim = remember { Animatable(1f) }
    val curlYAnim = remember { Animatable(1f) }
    var curlAnimJob by remember { mutableStateOf<Job?>(null) }

    // Locked bitmaps captured at curl start so bitmaps NEVER swap/flash mid-animation
    var curlTopBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var curlUnderBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var curlRightBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var curlUnderRightBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Zero-blink & zero-ghost landing latch: holds the exact landed page and rejects stale previous-page bitmaps
    var pendingLandingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingLandingRightBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingTargetPageIndex by remember { mutableStateOf<Int?>(null) }
    var pendingOldBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(currentPageIndex, currentBitmap) {
        val targetIdx = pendingTargetPageIndex
        if (targetIdx != null &&
            currentPageIndex == targetIdx &&
            currentBitmap != null &&
            !currentBitmap.isRecycled &&
            currentBitmap !== pendingOldBitmap
        ) {
            // New page index AND verified new page bitmap are live — clear latch with ZERO ghosting or flash!
            pendingLandingBitmap = null
            pendingLandingRightBitmap = null
            pendingTargetPageIndex = null
            pendingOldBitmap = null
        }
    }

    // Butter rubber-band live pinch-in/out animatables (120Hz draw-phase graphicsLayer)
    val rubberScaleAnim = remember { Animatable(1f) }
    val rubberPanXAnim = remember { Animatable(0f) }
    val rubberPanYAnim = remember { Animatable(0f) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }

    val pageColorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    // Track computed aspect-correct book bounds for accurate pointer mapping
    var bookLeftPx by remember { mutableFloatStateOf(0f) }
    var bookTopPx by remember { mutableFloatStateOf(0f) }
    var bookWidthPx by remember { mutableFloatStateOf(1f) }
    var bookHeightPx by remember { mutableFloatStateOf(1f) }

    fun finishTurnNextSeamless(isFast: Boolean) {
        val step = if (latestIsDoubleSpread) 2 else 1
        val oldBmp = curlTopBitmap ?: latestCurrentBitmap
        val landedBmp = (curlUnderBitmap ?: latestNextBitmap)?.takeIf { !it.isRecycled }
        val landedRightBmp = if (latestIsDoubleSpread) {
            (curlUnderRightBitmap ?: latestNextRightSpreadBitmap)?.takeIf { !it.isRecycled }
        } else null
        pendingOldBitmap = oldBmp
        pendingLandingBitmap = landedBmp
        pendingLandingRightBitmap = landedRightBmp
        pendingTargetPageIndex = (latestCurrentPageIndex + step).coerceAtMost((totalPages - 1).coerceAtLeast(0))
        isCurling = false
        curlTopBitmap = null
        curlUnderBitmap = null
        curlRightBitmap = null
        curlUnderRightBitmap = null
        latestOnTurnNext(isFast)
    }

    fun finishTurnPrevSeamless(isFast: Boolean) {
        val step = if (latestIsDoubleSpread) 2 else 1
        val oldBmp = curlUnderBitmap ?: latestCurrentBitmap
        val landedBmp = (curlTopBitmap ?: latestPrevBitmap)?.takeIf { !it.isRecycled }
        val landedRightBmp = if (latestIsDoubleSpread) {
            (curlRightBitmap ?: latestPrevRightSpreadBitmap)?.takeIf { !it.isRecycled }
        } else null
        pendingOldBitmap = oldBmp
        pendingLandingBitmap = landedBmp
        pendingLandingRightBitmap = landedRightBmp
        pendingTargetPageIndex = (latestCurrentPageIndex - step).coerceAtLeast(0)
        isCurling = false
        curlTopBitmap = null
        curlUnderBitmap = null
        curlRightBitmap = null
        curlUnderRightBitmap = null
        latestOnTurnPrev(isFast)
    }

    fun cancelCurlCleanly() {
        isCurling = false
        curlTopBitmap = null
        curlUnderBitmap = null
        curlRightBitmap = null
        curlUnderRightBitmap = null
    }

    fun triggerAnimatedHoldSwipeTurn(forward: Boolean, swipeYNorm: Float) {
        if (forward && !latestCanTurnNext) return
        if (!forward && !latestCanTurnPrev) return
        pendingSingleTapJob?.cancel()
        // If an earlier hold-swipe turn is mid-flight, finish landing it immediately so rapid
        // consecutive swipes advance page -> page -> page seamlessly without dropping a turn!
        val wasMidTurn = curlAnimJob?.isActive == true && isCurling
        if (wasMidTurn) {
            curlAnimJob?.cancel()
            if (isTurningForward) {
                finishTurnNextSeamless(isFast = true)
            } else {
                finishTurnPrevSeamless(isFast = true)
            }
        } else {
            curlAnimJob?.cancel()
        }
        boostRefreshRate()

        val resolvedAnchorY = if (swipeYNorm > 0.5f) 1f else 0f
        val swipeSpringX = spring<Float>(dampingRatio = 0.94f, stiffness = 185f)
        val swipeSpringY = spring<Float>(dampingRatio = 0.92f, stiffness = 165f)

        curlAnimJob = scope.launch {
            if (wasMidTurn) {
                // Allow 1 frame for ViewModel page state & next/prev bitmaps to advance
                delay(18L)
                if (forward && !latestCanTurnNext) return@launch
                if (!forward && !latestCanTurnPrev) return@launch
            }
            val curBmp = pendingLandingBitmap ?: latestCurrentBitmap
            val curRightBmp = pendingLandingRightBitmap ?: latestRightSpreadBitmap
            isTurningForward = forward
            anchorCornerY = resolvedAnchorY

            if (forward) {
                curlTopBitmap = curBmp
                curlRightBitmap = curRightBmp
                curlUnderBitmap = latestNextBitmap
                curlUnderRightBitmap = latestNextRightSpreadBitmap
            } else {
                curlTopBitmap = latestPrevBitmap
                curlRightBitmap = latestPrevRightSpreadBitmap
                curlUnderBitmap = curBmp
                curlUnderRightBitmap = curRightBmp
            }

            rubberScaleAnim.snapTo(1f)
            rubberPanXAnim.snapTo(0f)
            rubberPanYAnim.snapTo(0f)
            if (forward) {
                curlXAnim.snapTo(0.94f)
                curlYAnim.snapTo(if (resolvedAnchorY > 0.5f) 0.88f else 0.12f)
                isCurling = true
                val jY = launch {
                    curlYAnim.animateTo(
                        targetValue = if (resolvedAnchorY > 0.5f) 0.62f else 0.38f,
                        animationSpec = swipeSpringY
                    )
                }
                curlXAnim.animateTo(
                    targetValue = -1.005f,
                    animationSpec = swipeSpringX,
                    initialVelocity = -1.95f
                )
                jY.cancel()
                finishTurnNextSeamless(isFast = false)
            } else {
                curlXAnim.snapTo(-0.96f)
                curlYAnim.snapTo(if (resolvedAnchorY > 0.5f) 0.72f else 0.28f)
                isCurling = true
                val jY = launch {
                    curlYAnim.animateTo(
                        targetValue = resolvedAnchorY,
                        animationSpec = swipeSpringY
                    )
                }
                curlXAnim.animateTo(
                    targetValue = 1.005f,
                    animationSpec = swipeSpringX,
                    initialVelocity = 1.95f
                )
                jY.cancel()
                finishTurnPrevSeamless(isFast = false)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("physical_book_curl_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val bw = bookWidthPx.coerceAtLeast(1f)
                    val bh = bookHeightPx.coerceAtLeast(1f)
                    val startX = down.position.x
                    val startY = down.position.y
                    val normStartX = ((startX - bookLeftPx) / bw).coerceIn(0f, 1f)
                    val normStartY = ((startY - bookTopPx) / bh).coerceIn(0f, 1f)

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    val firstFingerId = down.id
                    var firstDownMs = System.currentTimeMillis()
                    var anchorOriginX = startX
                    var anchorOriginY = startY
                    var maxAnchorDriftPx = 0f
                    var secondFingerId: androidx.compose.ui.input.pointer.PointerId? = null
                    var secondStartPos = Offset.Zero
                    var secondDownDelayMs = 0L
                    var holdSwipePageTurnTriggered = false
                    var usedHoldSwipeInGesture = false

                    var totalDragDx = 0f
                    var totalDragDy = 0f
                    var dragStarted = false
                    var pinchDetected = false
                    var handedOffZoom = false
                    var rawPinchScale = 1f
                    var rawPanX = 0f
                    var rawPanY = 0f
                    var forwardDirection = normStartX >= 0.45f
                    var smoothCurlX = 0.98f
                    var smoothCurlY = normStartY.coerceIn(0.06f, 0.94f)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) {
                            event.changes.forEach { it.consume() }
                            break
                        }

                        pressedChanges.firstOrNull { it.id == firstFingerId }?.let { anchorChange ->
                            val drift = hypot(anchorChange.position.x - anchorOriginX, anchorChange.position.y - anchorOriginY)
                            if (drift > maxAnchorDriftPx) maxAnchorDriftPx = drift
                        }

                        // Butter Rubber-Band 2-finger pinch-in & pinch-out + Continuous 1-Finger Hold & 2nd-Finger Multi-Swipe
                        if (pressedChanges.size >= 2) {
                            val secondChange = pressedChanges.firstOrNull { it.id != firstFingerId }
                            if (secondChange != null) {
                                if (secondFingerId == null) {
                                    secondFingerId = secondChange.id
                                    secondStartPos = secondChange.position
                                    secondDownDelayMs = (System.currentTimeMillis() - firstDownMs).coerceAtLeast(0L)
                                }
                                if (secondChange.id == secondFingerId && !holdSwipePageTurnTriggered && !pinchDetected) {
                                    val swipeDx = secondChange.position.x - secondStartPos.x
                                    val swipeDy = secondChange.position.y - secondStartPos.y
                                    val isAnchorHeld = secondDownDelayMs in 0L..8000L && maxAnchorDriftPx <= 52f && !handedOffZoom
                                    if (isAnchorHeld) {
                                        val swipeDir = com.example.editor.detectHoldOneFingerAndSecondFingerSwipeDirection(
                                            secondFingerDelayMs = secondDownDelayMs,
                                            anchorMovedPx = maxAnchorDriftPx,
                                            swipeDx = swipeDx,
                                            swipeDy = swipeDy
                                        )
                                        if (swipeDir != 0) {
                                            holdSwipePageTurnTriggered = true
                                            usedHoldSwipeInGesture = true
                                            val swipeNormY = ((secondChange.position.y - bookTopPx) / bh).coerceIn(0.12f, 0.88f)
                                            triggerAnimatedHoldSwipeTurn(
                                                forward = swipeDir > 0,
                                                swipeYNorm = swipeNormY
                                            )
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                        // Suppress premature rubber-band pinch distortion while Finger 1 is held still
                                        // and Finger 2 is initiating a horizontal page-turn swipe
                                        val isLikelyHoldSwipe =
                                            (abs(swipeDx) > 10f && abs(swipeDx) > abs(swipeDy) * 1.15f) ||
                                                (secondDownDelayMs >= 110L && abs(swipeDy) < 76f)
                                        if (isLikelyHoldSwipe) {
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                    }
                                }
                            }
                            if (holdSwipePageTurnTriggered) {
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            pinchDetected = true
                            boostRefreshRate()
                            if (isCurling) {
                                curlAnimJob?.cancel()
                                cancelCurlCleanly()
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)

                            val prevVisual = rubberScaleAnim.value.coerceAtLeast(0.5f)
                            rawPinchScale = (rawPinchScale * zoomChange).coerceIn(0.45f, 4.5f)
                            val visualScale = if (rawPinchScale < 1f) {
                                1f - rubberBandResistance(1f - rawPinchScale, 0.22f)
                            } else {
                                rawPinchScale
                            }

                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val relCx = centroid.x - cx
                            val relCy = centroid.y - cy
                            val ratio = visualScale / prevVisual
                            rawPanX = relCx - (relCx - rawPanX) * ratio + panChange.x
                            rawPanY = relCy - (relCy - rawPanY) * ratio + panChange.y

                            val visualPanX = rubberBandResistance(rawPanX, size.width * 0.18f)
                            val visualPanY = rubberBandResistance(rawPanY, size.height * 0.18f)

                            scope.launch {
                                rubberScaleAnim.snapTo(visualScale)
                                rubberPanXAnim.snapTo(visualPanX)
                                rubberPanYAnim.snapTo(visualPanY)
                            }

                            if (!handedOffZoom && rawPinchScale > 1.12f && maxAnchorDriftPx > 28f) {
                                handedOffZoom = true
                                latestOnRequestZoom(rawPinchScale.coerceIn(1.15f, 5.0f), Offset(rawPanX, rawPanY))
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        } else {
                            // Finger 2 lifted while Finger 1 remains held: reset swipe tracker so user can
                            // swipe Finger 2 again continuously without ever releasing Finger 1!
                            if (secondFingerId != null) {
                                secondFingerId = null
                                secondStartPos = Offset.Zero
                                holdSwipePageTurnTriggered = false
                                pressedChanges.firstOrNull { it.id == firstFingerId }?.let { anchor ->
                                    anchorOriginX = anchor.position.x
                                    anchorOriginY = anchor.position.y
                                    maxAnchorDriftPx = 0f
                                    firstDownMs = System.currentTimeMillis()
                                }
                            }
                        }

                        if (pinchDetected || usedHoldSwipeInGesture) {
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        val change = pressedChanges.first()
                        val dx = change.position.x - startX
                        val dy = change.position.y - startY
                        totalDragDx = dx
                        totalDragDy = dy
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!dragStarted && hypot(dx, dy) > 14f) {
                            // Ignore starting a brand-new curl if a previous turn animation is still settling
                            if (curlAnimJob?.isActive == true) {
                                continue
                            }
                            forwardDirection = if (abs(dx) > 8f) dx < 0f else normStartX >= 0.5f
                            val canProceed = (forwardDirection && latestCanTurnNext) || (!forwardDirection && latestCanTurnPrev)
                            if (canProceed) {
                                dragStarted = true
                                isTurningForward = forwardDirection
                                anchorCornerY = if (normStartY > 0.5f) 1f else 0f

                                val curBmp = pendingLandingBitmap ?: latestCurrentBitmap
                                val curRightBmp = pendingLandingRightBitmap ?: latestRightSpreadBitmap
                                if (forwardDirection) {
                                    curlTopBitmap = curBmp
                                    curlRightBitmap = curRightBmp
                                    curlUnderBitmap = latestNextBitmap
                                    curlUnderRightBitmap = latestNextRightSpreadBitmap
                                    val curNorm = ((change.position.x - bookLeftPx) / bw).coerceIn(0f, 1f)
                                    val initX = if (latestIsDoubleSpread) {
                                        (curNorm * 1.98f - 0.98f).coerceIn(0.35f, 0.99f)
                                    } else {
                                        curNorm.coerceIn(0.65f, 0.99f)
                                    }
                                    smoothCurlX = initX
                                } else {
                                    curlTopBitmap = latestPrevBitmap
                                    curlRightBitmap = latestPrevRightSpreadBitmap
                                    curlUnderBitmap = curBmp
                                    curlUnderRightBitmap = curRightBmp
                                    val curNorm = ((change.position.x - bookLeftPx) / bw).coerceIn(0f, 1f)
                                    val initX = (curNorm * 2f - 1f).coerceIn(-0.98f, -0.55f)
                                    smoothCurlX = initX
                                }
                                smoothCurlY = ((change.position.y - bookTopPx) / bh).coerceIn(0.05f, 0.95f)

                                // Snap BEFORE toggling isCurling = true so zero stale frame ever appears!
                                val snapInitX = smoothCurlX
                                val snapInitY = smoothCurlY
                                scope.launch {
                                    curlXAnim.snapTo(snapInitX)
                                    curlYAnim.snapTo(snapInitY)
                                    isCurling = true
                                }
                            }
                        }

                        if (dragStarted) {
                            change.consume()
                            boostRefreshRate()
                            val curNormX = ((change.position.x - bookLeftPx) / bw).coerceIn(-0.96f, 0.995f)
                            val curNormY = ((change.position.y - bookTopPx) / bh).coerceIn(0.03f, 0.97f)
                            val rawTargetX = if (forwardDirection && !latestIsDoubleSpread) {
                                curNormX
                            } else {
                                // Smooth full-width pull across the entire spread / backward page (-0.98 to +0.985)
                                (curNormX * 1.98f - 0.98f).coerceIn(-0.98f, 0.985f)
                            }
                            // Supple low-pass paper inertia smoothing so corner follows finger like real velvety paper
                            smoothCurlX = smoothCurlX * 0.30f + rawTargetX * 0.70f
                            smoothCurlY = smoothCurlY * 0.30f + curNormY * 0.70f

                            val targetX = smoothCurlX
                            val targetY = smoothCurlY
                            scope.launch {
                                curlXAnim.snapTo(targetX)
                                curlYAnim.snapTo(targetY)
                            }
                        }
                    }

                    if (pinchDetected) {
                        val bounceSpring = spring<Float>(dampingRatio = 0.74f, stiffness = 360f)
                        scope.launch {
                            launch { rubberScaleAnim.animateTo(1f, bounceSpring) }
                            launch { rubberPanXAnim.animateTo(0f, bounceSpring) }
                            launch { rubberPanYAnim.animateTo(0f, bounceSpring) }
                        }
                        return@awaitEachGesture
                    }
                    if (usedHoldSwipeInGesture) {
                        return@awaitEachGesture
                    }

                    val velocity = velocityTracker.calculateVelocity()
                    val velocityX = velocity.x
                    val isTap = !dragStarted && hypot(totalDragDx, totalDragDy) < 22f

                    if (isTap) {
                        val now = System.currentTimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) < 265L &&
                            hypot(down.position.x - lastTapPos.x, down.position.y - lastTapPos.y) < 92f

                        if (isDoubleTap) {
                            pendingSingleTapJob?.cancel()
                            lastTapTimeMs = 0L
                            boostRefreshRate()
                            val targetZoom = 2.45f
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val focalPan = Offset(
                                x = (cx - down.position.x) * (targetZoom - 1f),
                                y = (cy - down.position.y) * (targetZoom - 1f)
                            )
                            latestOnRequestZoom(targetZoom, focalPan)
                        } else {
                            lastTapTimeMs = now
                            lastTapPos = down.position
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = scope.launch {
                                delay(225L)
                                if (curlAnimJob?.isActive == true) return@launch
                                when {
                                    normStartX > 0.80f && latestCanTurnNext -> {
                                        boostRefreshRate()
                                        isTurningForward = true
                                        anchorCornerY = if (normStartY > 0.5f) 1f else 0f
                                        curlTopBitmap = pendingLandingBitmap ?: latestCurrentBitmap
                                        curlRightBitmap = pendingLandingRightBitmap ?: latestRightSpreadBitmap
                                        curlUnderBitmap = latestNextBitmap
                                        curlUnderRightBitmap = latestNextRightSpreadBitmap
                                        curlXAnim.snapTo(0.95f)
                                        curlYAnim.snapTo(if (anchorCornerY > 0.5f) 0.90f else 0.10f)
                                        isCurling = true

                                        val tapSpringX = spring<Float>(dampingRatio = 0.94f, stiffness = 150f)
                                        val tapSpringY = spring<Float>(dampingRatio = 0.92f, stiffness = 140f)
                                        curlAnimJob = launch {
                                            val jY = launch {
                                                curlYAnim.animateTo(
                                                    targetValue = if (anchorCornerY > 0.5f) 0.64f else 0.36f,
                                                    animationSpec = tapSpringY
                                                )
                                            }
                                            curlXAnim.animateTo(
                                                targetValue = -1.03f,
                                                animationSpec = tapSpringX,
                                                initialVelocity = -1.45f
                                            )
                                            jY.cancel()
                                            finishTurnNextSeamless(isFast = false)
                                        }
                                    }
                                    normStartX < 0.20f && latestCanTurnPrev -> {
                                        boostRefreshRate()
                                        isTurningForward = false
                                        anchorCornerY = if (normStartY > 0.5f) 1f else 0f
                                        curlTopBitmap = latestPrevBitmap
                                        curlRightBitmap = latestPrevRightSpreadBitmap
                                        curlUnderBitmap = pendingLandingBitmap ?: latestCurrentBitmap
                                        curlUnderRightBitmap = pendingLandingRightBitmap ?: latestRightSpreadBitmap
                                        curlXAnim.snapTo(-0.96f)
                                        curlYAnim.snapTo(if (anchorCornerY > 0.5f) 0.72f else 0.28f)
                                        isCurling = true

                                        val tapSpringX = spring<Float>(dampingRatio = 0.94f, stiffness = 150f)
                                        val tapSpringY = spring<Float>(dampingRatio = 0.92f, stiffness = 140f)
                                        curlAnimJob = launch {
                                            val jY = launch {
                                                curlYAnim.animateTo(
                                                    targetValue = anchorCornerY,
                                                    animationSpec = tapSpringY
                                                )
                                            }
                                            curlXAnim.animateTo(
                                                targetValue = 1.005f,
                                                animationSpec = tapSpringX,
                                                initialVelocity = 1.45f
                                            )
                                            jY.cancel()
                                            finishTurnPrevSeamless(isFast = false)
                                        }
                                    }
                                    else -> latestOnCenterTap()
                                }
                            }
                        }
                    } else if (dragStarted) {
                        val isFast = abs(velocityX) > 1150f
                        val normVelX = (velocityX / bw).coerceIn(-6.2f, 6.2f)
                        val paperCompleteSpring = spring<Float>(
                            dampingRatio = 0.93f,
                            stiffness = if (isFast) 240f else 155f
                        )
                        val paperReturnSpring = spring<Float>(
                            dampingRatio = 0.86f,
                            stiffness = 260f
                        )

                        curlAnimJob?.cancel()
                        if (isTurningForward) {
                            val shouldComplete = velocityX < -380f || curlXAnim.value < (if (latestIsDoubleSpread) 0.15f else 0.42f)
                            curlAnimJob = scope.launch {
                                boostRefreshRate()
                                if (shouldComplete) {
                                    val jY = launch {
                                        curlYAnim.animateTo(
                                            targetValue = if (anchorCornerY > 0.5f) 0.68f else 0.32f,
                                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 140f)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = -1.03f,
                                        animationSpec = paperCompleteSpring,
                                        initialVelocity = normVelX.coerceAtMost(-0.6f)
                                    )
                                    jY.cancel()
                                    finishTurnNextSeamless(isFast = isFast)
                                } else {
                                    val jY = launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = paperReturnSpring
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 1.005f,
                                        animationSpec = paperReturnSpring,
                                        initialVelocity = normVelX.coerceAtLeast(0.2f)
                                    )
                                    jY.cancel()
                                    cancelCurlCleanly()
                                }
                            }
                        } else {
                            val shouldComplete = velocityX > 380f || curlXAnim.value > -0.18f
                            curlAnimJob = scope.launch {
                                boostRefreshRate()
                                if (shouldComplete) {
                                    val jY = launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 140f)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 1.005f,
                                        animationSpec = paperCompleteSpring,
                                        initialVelocity = normVelX.coerceAtLeast(0.6f)
                                    )
                                    jY.cancel()
                                    finishTurnPrevSeamless(isFast = isFast)
                                } else {
                                    curlXAnim.animateTo(
                                        targetValue = -1.03f,
                                        animationSpec = paperReturnSpring,
                                        initialVelocity = normVelX.coerceAtMost(-0.2f)
                                    )
                                    cancelCurlCleanly()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = rubberScaleAnim.value
                    scaleY = rubberScaleAnim.value
                    translationX = rubberPanXAnim.value
                    translationY = rubberPanYAnim.value
                }
        ) {
            val canvas = drawContext.canvas.nativeCanvas
            val totalW = size.width
            val totalH = size.height

            val targetIdx = pendingTargetPageIndex
            val isNewPageBitmapReady = targetIdx != null &&
                currentPageIndex == targetIdx &&
                currentBitmap != null &&
                !currentBitmap.isRecycled &&
                currentBitmap !== pendingOldBitmap

            val restingLeftBmp = when {
                isNewPageBitmapReady -> currentBitmap
                targetIdx != null -> pendingLandingBitmap ?: currentBitmap?.takeIf { it !== pendingOldBitmap }
                else -> currentBitmap ?: pendingLandingBitmap
            }
            val restingRightBmp = when {
                isNewPageBitmapReady -> rightSpreadBitmap
                pendingLandingBitmap != null -> pendingLandingRightBitmap ?: rightSpreadBitmap
                else -> rightSpreadBitmap
            }

            // Preserve exact PDF aspect ratio inside the physical book so text is NEVER distorted or blurred!
            val refBmp = restingLeftBmp ?: curlTopBitmap ?: curlUnderBitmap
            val pageNaturalW = refBmp?.width?.toFloat()?.coerceAtLeast(1f) ?: 595f
            val pageNaturalH = refBmp?.height?.toFloat()?.coerceAtLeast(1f) ?: 842f
            val targetAspect = if (isDoublePageSpread) {
                (pageNaturalW * 2f) / pageNaturalH
            } else {
                pageNaturalW / pageNaturalH
            }

            val availW = (totalW - 36f).coerceAtLeast(100f)
            val availH = (totalH - 32f).coerceAtLeast(100f)
            val fitScale = min(availW / targetAspect, availH)
            val bookW = (fitScale * targetAspect).coerceAtLeast(80f)
            val bookH = fitScale.coerceAtLeast(80f)
            val bookLeft = (totalW - bookW) * 0.5f
            val bookTop = (totalH - bookH) * 0.5f
            val bookRight = bookLeft + bookW
            val bookBottom = bookTop + bookH

            bookLeftPx = bookLeft
            bookTopPx = bookTop
            bookWidthPx = bookW
            bookHeightPx = bookH

            // Dynamic paper stack thickness reflecting remaining pages
            val remainingRightFraction = if (totalPages <= 1) 0.5f else {
                ((totalPages - 1 - currentPageIndex).toFloat() / (totalPages - 1).coerceAtLeast(1)).coerceIn(0.15f, 1f)
            }
            val stackThicknessPx = (4f + remainingRightFraction * 7f).coerceIn(4f, 11f)

            drawBookDeckleAndBoard(
                canvas = canvas,
                left = bookLeft,
                top = bookTop,
                right = bookRight,
                bottom = bookBottom,
                isDoubleSpread = isDoublePageSpread,
                stackThicknessPx = stackThicknessPx
            )

            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                colorFilter = pageColorFilter
            }

            canvas.save()
            canvas.translate(bookLeft, bookTop)

            if (!isCurling) {
                drawPageContentOrSpread(
                    canvas = canvas,
                    leftBmp = restingLeftBmp,
                    rightBmp = restingRightBmp,
                    w = bookW,
                    h = bookH,
                    isDoubleSpread = isDoublePageSpread,
                    paint = bitmapPaint
                )
                drawSpineAndGutterShadows(canvas, bookW, bookH, isDoublePageSpread)
            } else {
                // Live fallback ensures that even if an adjacent page bitmap finishes loading
                // a few milliseconds after the curl gesture begins, it immediately renders underneath!
                val topPageBmp = (curlTopBitmap ?: if (isTurningForward) restingLeftBmp else prevBitmap)
                    ?.takeIf { !it.isRecycled }
                val spreadRightBmp = (curlRightBitmap ?: if (isTurningForward) restingRightBmp else prevRightSpreadBitmap)
                    ?.takeIf { !it.isRecycled }
                val underPageBmp = (curlUnderBitmap ?: if (isTurningForward) nextBitmap else restingLeftBmp)
                    ?.takeIf { !it.isRecycled }
                val underSpreadRightBmp = (curlUnderRightBitmap ?: if (isTurningForward) nextRightSpreadBitmap else restingRightBmp)
                    ?.takeIf { !it.isRecycled }

                render3DPageCurlGeometry(
                    canvas = canvas,
                    topBmp = topPageBmp,
                    underBmp = underPageBmp,
                    rightSpreadBmp = spreadRightBmp,
                    underRightSpreadBmp = underSpreadRightBmp,
                    isTurningForward = isTurningForward,
                    w = bookW,
                    h = bookH,
                    normCurlX = curlXAnim.value,
                    normCurlY = curlYAnim.value,
                    anchorNormY = anchorCornerY,
                    isDoubleSpread = isDoublePageSpread,
                    bitmapPaint = bitmapPaint
                )
            }

            canvas.restore()
        }
    }
}

private fun drawBookDeckleAndBoard(
    canvas: android.graphics.Canvas,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    isDoubleSpread: Boolean,
    stackThicknessPx: Float
) {
    // Deep ambient book shadow + dark leather cover board
    val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#29231F")
        style = Paint.Style.FILL
        setShadowLayer(28f, 0f, 12f, android.graphics.Color.argb(125, 0, 0, 0))
    }
    canvas.drawRoundRect(
        left - 8f,
        top - 6f,
        right + stackThicknessPx + 5f,
        bottom + 8f,
        10f,
        10f,
        boardPaint
    )

    // Layered paper deckle stack on the fore-edge
    val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#EFE9DD")
        style = Paint.Style.FILL
    }
    canvas.drawRect(right, top + 2f, right + stackThicknessPx, bottom - 2f, edgePaint)

    val pageLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#D1C7B6")
        strokeWidth = 1f
    }
    var x = right + 2.2f
    while (x < right + stackThicknessPx - 1f) {
        canvas.drawLine(x, top + 2f, x, bottom - 2f, pageLinePaint)
        x += 2.2f
    }

    if (isDoubleSpread) {
        canvas.drawRect(left - 6f, top + 2f, left, bottom - 2f, edgePaint)
        canvas.drawLine(left - 3f, top + 2f, left - 3f, bottom - 2f, pageLinePaint)
    }
}

private fun drawPageContentOrSpread(
    canvas: android.graphics.Canvas,
    leftBmp: Bitmap?,
    rightBmp: Bitmap?,
    w: Float,
    h: Float,
    isDoubleSpread: Boolean,
    paint: Paint
) {
    val paperBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#FDFBF7")
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, w, h, paperBgPaint)

    if (isDoubleSpread) {
        val halfW = w * 0.5f
        leftBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, halfW, h), paint)
            }
        }
        rightBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.drawBitmap(bmp, null, RectF(halfW, 0f, w, h), paint)
            }
        }
    } else {
        leftBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
            }
        }
    }
}

private fun drawSpineAndGutterShadows(
    canvas: android.graphics.Canvas,
    w: Float,
    h: Float,
    isDoubleSpread: Boolean
) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (isDoubleSpread) {
        val centerX = w * 0.5f
        val spineWidth = w * 0.068f
        p.shader = LinearGradient(
            centerX - spineWidth, 0f, centerX, 0f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(30, 28, 22, 16),
                android.graphics.Color.argb(115, 18, 14, 10)
            ),
            floatArrayOf(0f, 0.70f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(centerX - spineWidth, 0f, centerX, h, p)

        p.shader = LinearGradient(
            centerX, 0f, centerX + spineWidth, 0f,
            intArrayOf(
                android.graphics.Color.argb(105, 18, 14, 10),
                android.graphics.Color.argb(26, 28, 22, 16),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.30f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(centerX, 0f, centerX + spineWidth, h, p)
    } else {
        val spineW = w * 0.065f
        p.shader = LinearGradient(
            0f, 0f, spineW, 0f,
            intArrayOf(
                android.graphics.Color.argb(95, 22, 18, 14),
                android.graphics.Color.argb(28, 30, 24, 18),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.36f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, spineW, h, p)
    }
}

internal fun render3DPageCurlGeometry(
    canvas: android.graphics.Canvas,
    topBmp: Bitmap?,
    underBmp: Bitmap?,
    rightSpreadBmp: Bitmap?,
    underRightSpreadBmp: Bitmap?,
    isTurningForward: Boolean,
    w: Float,
    h: Float,
    normCurlX: Float,
    normCurlY: Float,
    anchorNormY: Float,
    isDoubleSpread: Boolean,
    bitmapPaint: Paint
) {
    // 1. Underlying revealed page/spread (visible to the right of the fold crease in curledOriginPath):
    //    - When turning FORWARD: reveals the NEXT preloaded page/spread immediately as the corner lifts!
    //    - When turning BACKWARD: holds the CURRENT page/spread while the previous page unrolls from the left!
    val spineX = if (isDoubleSpread) w * 0.5f else 0f
    val paperBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#FDFBF7")
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, w, h, paperBgPaint)

    if (isDoubleSpread) {
        // Stationary left half [0..spineX] ALWAYS shows topBmp (L1) cleanly anchored at the spine
        // while the right turning page peels across! Right half bed shows revealedRightBmp (R2).
        topBmp?.takeIf { !it.isRecycled }?.let { bmp ->
            canvas.drawBitmap(bmp, null, RectF(0f, 0f, spineX, h), bitmapPaint)
        }
        val revealedRightBmp = (underRightSpreadBmp ?: if (isTurningForward) underBmp else null)
            ?.takeIf { !it.isRecycled }
        if (revealedRightBmp != null) {
            canvas.drawBitmap(revealedRightBmp, null, RectF(spineX, 0f, w, h), bitmapPaint)
        }
    } else {
        underBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), bitmapPaint)
            }
        }
    }

    // Clean full exit when turning page has completely settled onto the left half (normCurlX <= -1.005f)
    if (normCurlX <= -1.005f) {
        if (isDoubleSpread) {
            underBmp?.takeIf { !it.isRecycled }?.let { bmp ->
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, spineX, h), bitmapPaint)
            }
        }
        drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)
        return
    }
    // Clean flat laydown when page rests flat on the right side (normCurlX >= 0.998f)
    if (normCurlX >= 0.998f) {
        drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
        drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)
        return
    }

    // 2. Resting corner C = (w, cornerY) and Spine-Pinned Touch Point T
    val cornerY = if (anchorNormY > 0.5f) h else 0f
    val cornerX = w
    val pageSpanW = w - spineX

    // Map [-1, +1] smoothly across [0..w] in 2P spread, or [-pageSpanW..w] in 1P mode
    val mappedCurlX = if (isDoubleSpread) spineX + normCurlX * pageSpanW else normCurlX * w
    var tx = mappedCurlX.coerceIn(spineX - pageSpanW * 0.996f, w * 0.996f)
    var ty = (normCurlY * h).coerceIn(h * 0.015f, h * 0.985f)

    // Alternating convex projection onto BOTH spine-joint circles (spineX, cornerY) and (spineX, oppSpineY)
    // guarantees mathematically that top and bottom spine joints NEVER detach or lift upward!
    val oppSpineY = h - cornerY
    val rCorner = pageSpanW * 0.996f
    val rOpp = hypot(pageSpanW, h) * 0.996f
    repeat(4) {
        val d1 = hypot(tx - spineX, ty - cornerY)
        if (d1 > rCorner && d1 > 0.001f) {
            val s = rCorner / d1
            tx = spineX + (tx - spineX) * s
            ty = cornerY + (ty - cornerY) * s
        }
        val d2 = hypot(tx - spineX, ty - oppSpineY)
        if (d2 > rOpp && d2 > 0.001f) {
            val s = rOpp / d2
            tx = spineX + (tx - spineX) * s
            ty = oppSpineY + (ty - oppSpineY) * s
        }
    }

    val dx = cornerX - tx
    val dy = cornerY - ty
    val distTC = hypot(dx, dy)
    if (distTC < 3.5f) {
        drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
        drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)
        return
    }

    val mx = (cornerX + tx) * 0.5f
    val my = (cornerY + ty) * 0.5f
    val nx = dx / distTC
    val ny = dy / distTC

    val exitFade = ((normCurlX + 1.005f) / 0.14f).coerceIn(0f, 1f)
    val flatFade = ((0.998f - normCurlX) / 0.08f).coerceIn(0f, 1f)
    val shadowEnvelope = min(exitFade, flatFade)

    // Clip ONLY the turning leaf domain [spineX..w, 0..h] so the stationary left spine half is NEVER sheared!
    val flatPath = buildHalfPlanePolygon(spineX, 0f, w, h, mx, my, nx, ny, keepNegativeSide = true)
    val curledOriginPath = buildHalfPlanePolygon(spineX, 0f, w, h, mx, my, nx, ny, keepNegativeSide = false)

    // 3. Soft Multi-Stop Cast Shadow from Lifted Turning Leaf onto Underlying Right Page
    val liftProgress = (distTC / (pageSpanW * 1.45f)).coerceIn(0f, 1f)
    val shadowWidth = (distTC * 0.34f).coerceIn(20f, pageSpanW * 0.45f)
    val shadowAlpha = (145 * (0.45f + 0.55f * (1f - liftProgress * 0.35f)) * shadowEnvelope).toInt().coerceIn(0, 255)
    val castShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            mx, my,
            mx + nx * shadowWidth, my + ny * shadowWidth,
            intArrayOf(
                android.graphics.Color.argb(shadowAlpha, 16, 12, 8),
                android.graphics.Color.argb((shadowAlpha * 0.45f).toInt(), 20, 15, 10),
                android.graphics.Color.argb((shadowAlpha * 0.14f).toInt(), 24, 18, 12),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.save()
    canvas.clipPath(curledOriginPath)
    canvas.drawRect(spineX, 0f, w, h, castShadowPaint)
    canvas.restore()

    // 4. Flat Uncurled Portion of Turning Right Sheet + Inner Fold Crease Shadow
    canvas.save()
    canvas.clipPath(flatPath)
    val frontTurnBmp = if (isDoubleSpread) rightSpreadBmp else topBmp
    frontTurnBmp?.takeIf { !it.isRecycled }?.let { bmp ->
        canvas.drawBitmap(bmp, null, RectF(spineX, 0f, w, h), bitmapPaint)
    }

    val creaseWidth = (distTC * 0.18f).coerceIn(12f, 74f)
    val creaseAlphaHigh = (62 * shadowEnvelope).toInt().coerceIn(0, 255)
    val creaseAlphaLow = (22 * shadowEnvelope).toInt().coerceIn(0, 255)
    val innerCreasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            mx - nx * creaseWidth, my - ny * creaseWidth,
            mx, my,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(creaseAlphaLow, 25, 18, 12),
                android.graphics.Color.argb(creaseAlphaHigh, 20, 14, 10)
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(spineX, 0f, w, h, innerCreasePaint)
    canvas.restore()

    // 5. Reflected Curled Backside Leaf with True Left-Side Page Reveal (in 2P) & 3D Cylindrical Ridge
    val reflectMatrix = createLineReflectionMatrix(mx, my, -ny, nx)
    val reflectedCurlPath = Path(curledOriginPath).apply {
        transform(reflectMatrix)
    }

    // Soft ambient shadow cast by the flipped sheet onto L1 on the left side when crossing the spine
    if (isDoubleSpread && normCurlX < 0.25f) {
        val leftShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((42 * shadowEnvelope).toInt().coerceIn(0, 255), 16, 12, 8)
            setShadowLayer(18f, -6f, 4f, android.graphics.Color.argb((54 * shadowEnvelope).toInt(), 16, 12, 8))
        }
        canvas.save()
        canvas.clipRect(0f, 0f, spineX, h)
        canvas.drawPath(reflectedCurlPath, leftShadowPaint)
        canvas.restore()
    }

    canvas.save()
    canvas.clipPath(reflectedCurlPath)

    // Warm ivory/cream physical paper backside
    val backsidePaperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDoubleSpread) android.graphics.Color.parseColor("#FDFBF7") else android.graphics.Color.parseColor("#F8F3E9")
        style = Paint.Style.FILL
    }
    canvas.drawPath(reflectedCurlPath, backsidePaperPaint)

    if (isDoubleSpread) {
        // Draw the true next-left page L2 (underBmp) mirrored into [spineX..w] before reflectMatrix so
        // reflectMatrix brings it across the spine right-side-up and crisp onto [0..spineX]!
        underBmp?.takeIf { !it.isRecycled }?.let { l2Bmp ->
            canvas.save()
            canvas.concat(reflectMatrix)
            canvas.translate(w + spineX, 0f)
            canvas.scale(-1f, 1f)
            canvas.drawBitmap(l2Bmp, null, RectF(spineX, 0f, w, h), bitmapPaint)
            canvas.restore()
        }
    } else {
        // Subtle reverse-page ink bleed-through on single-page sheet back
        topBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.save()
                canvas.concat(reflectMatrix)
                val bleedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = 34
                    colorFilter = bitmapPaint.colorFilter
                }
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), bleedPaint)
                canvas.restore()
            }
        }
    }

    // 3D Cylindrical Lighting & Specular Paper Ridge Highlight
    val cylinderShader = LinearGradient(
        mx, my,
        tx, ty,
        intArrayOf(
            android.graphics.Color.argb((84 * shadowEnvelope).toInt(), 32, 24, 16),     // Fold shadow
            android.graphics.Color.argb((92 * shadowEnvelope).toInt(), 255, 255, 255),  // Specular curved ridge sheen
            android.graphics.Color.argb((18 * shadowEnvelope).toInt(), 250, 245, 235),  // Soft illuminated belly
            android.graphics.Color.argb((42 * shadowEnvelope).toInt(), 120, 105, 88),   // Outer curvature shading
            android.graphics.Color.argb((92 * shadowEnvelope).toInt(), 38, 28, 20)      // Lifted tip shadow
        ),
        floatArrayOf(0f, 0.18f, 0.52f, 0.85f, 1f),
        Shader.TileMode.CLAMP
    )
    val cylinderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = cylinderShader }
    canvas.drawRect(-w, -h, w * 2f, h * 2f, cylinderPaint)

    val curlEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb((95 * shadowEnvelope).toInt(), 130, 118, 104)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    canvas.drawPath(reflectedCurlPath, curlEdgePaint)
    canvas.restore()

    // 6. Pin the Spine Binding Joint visually over the seam so top/bottom hinge stays unmistakably bound!
    drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)
}

private fun buildHalfPlanePolygon(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    mx: Float,
    my: Float,
    nx: Float,
    ny: Float,
    keepNegativeSide: Boolean
): Path {
    val corners = listOf(PointF(left, top), PointF(right, top), PointF(right, bottom), PointF(left, bottom))
    fun signedDist(p: PointF): Float {
        val d = (p.x - mx) * nx + (p.y - my) * ny
        return if (keepNegativeSide) d else -d
    }

    val outPts = mutableListOf<PointF>()
    for (i in corners.indices) {
        val curr = corners[i]
        val next = corners[(i + 1) % corners.size]
        val dCurr = signedDist(curr)
        val dNext = signedDist(next)
        if (dCurr <= 0f) outPts.add(curr)
        if ((dCurr < 0f && dNext > 0f) || (dCurr > 0f && dNext < 0f)) {
            val t = dCurr / (dCurr - dNext)
            outPts.add(PointF(curr.x + t * (next.x - curr.x), curr.y + t * (next.y - curr.y)))
        }
    }

    val path = Path()
    if (outPts.isNotEmpty()) {
        path.moveTo(outPts[0].x, outPts[0].y)
        for (i in 1 until outPts.size) path.lineTo(outPts[i].x, outPts[i].y)
        path.close()
    }
    return path
}

private fun createLineReflectionMatrix(px: Float, py: Float, ux: Float, uy: Float): Matrix {
    val angleDeg = Math.toDegrees(atan2(uy.toDouble(), ux.toDouble())).toFloat()
    val m = Matrix()
    m.postTranslate(-px, -py)
    m.postRotate(-angleDeg)
    m.postScale(1f, -1f)
    m.postRotate(angleDeg)
    m.postTranslate(px, py)
    return m
}

fun createReaderColorFilter(mode: ReaderColorFilterMode): ColorMatrixColorFilter? {
    return when (mode) {
        ReaderColorFilterMode.NORMAL -> null
        ReaderColorFilterMode.CREAM -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.98f, 0f, 0f, 0f, 3f,
                    0f, 0.95f, 0f, 0f, 1f,
                    0f, 0f, 0.88f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.EYE_RELAX_AMBER -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.96f, 0.02f, 0f, 0f, 4f,
                    0.01f, 0.89f, 0f, 0f, 0f,
                    0f, 0f, 0.72f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.SEPIA -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.94f, 0.04f, 0f, 0f, 4f,
                    0.02f, 0.87f, 0f, 0f, -2f,
                    0f, 0.02f, 0.74f, 0f, -14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.EYE_CARE_GREEN -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.82f, 0f, 0f, 0f, -6f,
                    0f, 0.94f, 0f, 0f, 4f,
                    0f, 0f, 0.84f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.EYE_RELAX_MINT -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.85f, 0f, 0f, 0f, -2f,
                    0f, 0.94f, 0f, 0f, 3f,
                    0f, 0f, 0.91f, 0f, 2f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.EYE_RELAX_TWILIGHT -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -0.78f, 0f, 0f, 0f, 224f,
                    0f, -0.76f, 0f, 0f, 226f,
                    0f, 0f, -0.72f, 0f, 232f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReaderColorFilterMode.NIGHT_INVERT -> ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 238f,
                    0f, -0.87f, 0f, 0f, 234f,
                    0f, 0f, -0.85f, 0f, 228f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}
