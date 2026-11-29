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
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Upgraded 3D Physical Book Page-Curl View.
 * - Preserves exact PDF page aspect ratio so text is NEVER stretched or blurred.
 * - Smooth developable-surface conical/cylindrical curl physics with specular ridge sheen,
 *   multi-stop ambient occlusion shadows, realistic leather board, and dynamic deckle stack.
 * - Seamlessly supports 2-finger pinch-to-zoom AND double-tap zoom right out of 3D Book Mode!
 */
@Composable
fun PhysicalBookCurlView(
    currentBitmap: Bitmap?,
    nextBitmap: Bitmap?,
    prevBitmap: Bitmap?,
    rightSpreadBitmap: Bitmap? = null,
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

    var isCurling by remember { mutableStateOf(false) }
    var isTurningForward by remember { mutableStateOf(true) }
    var anchorCornerY by remember { mutableFloatStateOf(1f) }
    val curlXAnim = remember { Animatable(1f) }
    val curlYAnim = remember { Animatable(1f) }

    // Butter rubber-band live pinch-in/out animatables (120Hz draw-phase graphicsLayer)
    val rubberScaleAnim = remember { Animatable(1f) }
    val rubberPanXAnim = remember { Animatable(0f) }
    val rubberPanYAnim = remember { Animatable(0f) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSingleTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val pageColorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    // Track computed aspect-correct book bounds for accurate pointer mapping
    var bookLeftPx by remember { mutableFloatStateOf(0f) }
    var bookTopPx by remember { mutableFloatStateOf(0f) }
    var bookWidthPx by remember { mutableFloatStateOf(1f) }
    var bookHeightPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("physical_book_curl_canvas")
            .pointerInput(canTurnNext, canTurnPrev, currentBitmap, isDoublePageSpread) {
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

                    var totalDragDx = 0f
                    var totalDragDy = 0f
                    var dragStarted = false
                    var pinchDetected = false
                    var handedOffZoom = false
                    var rawPinchScale = 1f
                    var rawPanX = 0f
                    var rawPanY = 0f
                    var forwardDirection = normStartX >= 0.45f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) {
                            event.changes.forEach { it.consume() }
                            break
                        }

                        // Butter Rubber-Band 2-finger pinch-in & pinch-out right in 3D Book Mode!
                        if (pressedChanges.size >= 2) {
                            pinchDetected = true
                            boostRefreshRate()
                            if (isCurling) {
                                isCurling = false
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)

                            val prevVisual = rubberScaleAnim.value.coerceAtLeast(0.5f)
                            rawPinchScale = (rawPinchScale * zoomChange).coerceIn(0.45f, 3.0f)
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

                            if (!handedOffZoom && rawPinchScale > 1.12f) {
                                handedOffZoom = true
                                onRequestZoom(rawPinchScale.coerceIn(1.15f, 5.0f), Offset(rawPanX, rawPanY))
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (pinchDetected) continue

                        val change = pressedChanges.first()
                        val dx = change.position.x - startX
                        val dy = change.position.y - startY
                        totalDragDx = dx
                        totalDragDy = dy
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!dragStarted && hypot(dx, dy) > 16f) {
                            forwardDirection = if (abs(dx) > 10f) dx < 0f else normStartX >= 0.5f
                            if ((forwardDirection && canTurnNext) || (!forwardDirection && canTurnPrev)) {
                                dragStarted = true
                                isCurling = true
                                isTurningForward = forwardDirection
                                anchorCornerY = if (normStartY > 0.5f) 1f else 0f
                            }
                        }

                        if (dragStarted) {
                            change.consume()
                            boostRefreshRate()
                            val curNormX = ((change.position.x - bookLeftPx) / bw).coerceIn(-0.88f, 0.99f)
                            val curNormY = ((change.position.y - bookTopPx) / bh).coerceIn(0.03f, 0.97f)
                            scope.launch {
                                if (forwardDirection) {
                                    curlXAnim.snapTo(curNormX)
                                    curlYAnim.snapTo(curNormY)
                                } else {
                                    val pullX = (curNormX * 2f - 1f).coerceIn(-0.92f, 0.97f)
                                    curlXAnim.snapTo(pullX)
                                    curlYAnim.snapTo(curNormY)
                                }
                            }
                        }
                    }

                    if (pinchDetected) {
                        // Silky rubber spring bounce-back when released after pinch-in or subtle pinch-out
                        val bounceSpring = spring<Float>(dampingRatio = 0.74f, stiffness = 360f)
                        scope.launch {
                            launch { rubberScaleAnim.animateTo(1f, bounceSpring) }
                            launch { rubberPanXAnim.animateTo(0f, bounceSpring) }
                            launch { rubberPanYAnim.animateTo(0f, bounceSpring) }
                        }
                        return@awaitEachGesture
                    }

                    val velocityX = velocityTracker.calculateVelocity().x
                    val isTap = !dragStarted && hypot(totalDragDx, totalDragDy) < 22f

                    if (isTap) {
                        val now = System.currentTimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) < 270L &&
                            hypot(down.position.x - lastTapPos.x, down.position.y - lastTapPos.y) < 90f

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
                            onRequestZoom(targetZoom, focalPan)
                        } else {
                            lastTapTimeMs = now
                            lastTapPos = down.position
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = scope.launch {
                                delay(230L)
                                when {
                                    normStartX > 0.80f && canTurnNext -> {
                                        boostRefreshRate()
                                        isTurningForward = true
                                        anchorCornerY = if (normStartY > 0.5f) 1f else 0f
                                        isCurling = true
                                        curlXAnim.snapTo(0.92f)
                                        curlYAnim.snapTo(if (anchorCornerY > 0.5f) 0.88f else 0.12f)
                                        launch {
                                            curlYAnim.animateTo(
                                                targetValue = if (anchorCornerY > 0.5f) 0.62f else 0.38f,
                                                animationSpec = tween(360, easing = CubicBezierEasing(0.18f, 0.95f, 0.28f, 1f))
                                            )
                                        }
                                        curlXAnim.animateTo(
                                            targetValue = -0.98f,
                                            animationSpec = tween(360, easing = CubicBezierEasing(0.18f, 0.95f, 0.28f, 1f))
                                        )
                                        isCurling = false
                                        onTurnNext(false)
                                    }
                                    normStartX < 0.20f && canTurnPrev -> {
                                        isTurningForward = false
                                        anchorCornerY = if (normStartY > 0.5f) 1f else 0f
                                        isCurling = true
                                        curlXAnim.snapTo(-0.88f)
                                        curlYAnim.snapTo(if (anchorCornerY > 0.5f) 0.78f else 0.22f)
                                        launch {
                                            curlYAnim.animateTo(
                                                targetValue = anchorCornerY,
                                                animationSpec = tween(360, easing = CubicBezierEasing(0.18f, 0.95f, 0.28f, 1f))
                                            )
                                        }
                                        curlXAnim.animateTo(
                                            targetValue = 0.99f,
                                            animationSpec = tween(360, easing = CubicBezierEasing(0.18f, 0.95f, 0.28f, 1f))
                                        )
                                        isCurling = false
                                        onTurnPrev(false)
                                    }
                                    else -> onCenterTap()
                                }
                            }
                        }
                    } else if (dragStarted) {
                        val isFast = abs(velocityX) > 1250f
                        val duration = if (isFast) 195 else 330
                        val curveEasing = CubicBezierEasing(0.16f, 0.96f, 0.30f, 1f)
                        if (isTurningForward) {
                            val shouldComplete = velocityX < -420f || curlXAnim.value < 0.38f
                            scope.launch {
                                if (shouldComplete) {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = if (anchorCornerY > 0.5f) 0.72f else 0.28f,
                                            animationSpec = tween(duration, easing = curveEasing)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = -0.98f,
                                        animationSpec = tween(duration, easing = curveEasing)
                                    )
                                    isCurling = false
                                    onTurnNext(isFast)
                                } else {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = tween(260, easing = curveEasing)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 0.995f,
                                        animationSpec = tween(260, easing = curveEasing)
                                    )
                                    isCurling = false
                                }
                            }
                        } else {
                            val shouldComplete = velocityX > 420f || curlXAnim.value > -0.15f
                            scope.launch {
                                if (shouldComplete) {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = tween(duration, easing = curveEasing)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 0.99f,
                                        animationSpec = tween(duration, easing = curveEasing)
                                    )
                                    isCurling = false
                                    onTurnPrev(isFast)
                                } else {
                                    curlXAnim.animateTo(
                                        targetValue = -0.98f,
                                        animationSpec = tween(260, easing = curveEasing)
                                    )
                                    isCurling = false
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

            // Preserve exact PDF aspect ratio inside the physical book so text is NEVER distorted or blurred!
            val pageNaturalW = currentBitmap?.width?.toFloat()?.coerceAtLeast(1f) ?: 595f
            val pageNaturalH = currentBitmap?.height?.toFloat()?.coerceAtLeast(1f) ?: 842f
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
                    leftBmp = currentBitmap,
                    rightBmp = rightSpreadBitmap,
                    w = bookW,
                    h = bookH,
                    isDoubleSpread = isDoublePageSpread,
                    paint = bitmapPaint
                )
                drawSpineAndGutterShadows(canvas, bookW, bookH, isDoublePageSpread)
            } else {
                val topPageBmp = if (isTurningForward) currentBitmap else prevBitmap
                val underPageBmp = if (isTurningForward) nextBitmap else currentBitmap

                render3DPageCurlGeometry(
                    canvas = canvas,
                    topBmp = topPageBmp,
                    underBmp = underPageBmp,
                    rightSpreadBmp = rightSpreadBitmap,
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

private fun render3DPageCurlGeometry(
    canvas: android.graphics.Canvas,
    topBmp: Bitmap?,
    underBmp: Bitmap?,
    rightSpreadBmp: Bitmap?,
    w: Float,
    h: Float,
    normCurlX: Float,
    normCurlY: Float,
    anchorNormY: Float,
    isDoubleSpread: Boolean,
    bitmapPaint: Paint
) {
    // 1. Underlying revealed page
    val paperBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#FDFBF7")
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, w, h, paperBgPaint)
    underBmp?.let { bmp ->
        if (!bmp.isRecycled) {
            if (isDoubleSpread) {
                val halfW = w * 0.5f
                topBmp?.let { lb ->
                    if (!lb.isRecycled) canvas.drawBitmap(lb, null, RectF(0f, 0f, halfW, h), bitmapPaint)
                }
                canvas.drawBitmap(bmp, null, RectF(halfW, 0f, w, h), bitmapPaint)
            } else {
                canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), bitmapPaint)
            }
        }
    }
    drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)

    // 2. Resting corner C = (w, cornerY) and Spine-Constrained Touch Point T
    val cornerY = if (anchorNormY > 0.5f) h else 0f
    val cornerX = w
    val spineX = if (isDoubleSpread) w * 0.5f else 0f
    val pageSpanW = w - spineX

    var tx = (normCurlX * w).coerceIn(spineX - pageSpanW * 0.96f, w * 0.992f)
    var ty = (normCurlY * h).coerceIn(h * 0.02f, h * 0.98f)

    // Spine binding radius constraint so the page never tears away from the spine
    val distFromSpine = hypot(tx - spineX, ty - cornerY)
    if (distFromSpine > pageSpanW) {
        val s = pageSpanW / distFromSpine
        tx = spineX + (tx - spineX) * s
        ty = cornerY + (ty - cornerY) * s
    }

    val oppSpineY = h - cornerY
    val maxDiag = hypot(pageSpanW, h)
    val distFromOpp = hypot(tx - spineX, ty - oppSpineY)
    if (distFromOpp > maxDiag) {
        val s = maxDiag / distFromOpp
        tx = spineX + (tx - spineX) * s
        ty = oppSpineY + (ty - oppSpineY) * s
    }

    val dx = cornerX - tx
    val dy = cornerY - ty
    val distTC = hypot(dx, dy)
    if (distTC < 4f) {
        drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
        return
    }

    val mx = (cornerX + tx) * 0.5f
    val my = (cornerY + ty) * 0.5f
    val nx = dx / distTC
    val ny = dy / distTC

    val flatPath = buildHalfPlanePolygon(w, h, mx, my, nx, ny, keepNegativeSide = true)
    val curledOriginPath = buildHalfPlanePolygon(w, h, mx, my, nx, ny, keepNegativeSide = false)

    // 3. Soft Multi-Stop Cast Shadow from the Lifted Leaf onto the Underlying Page
    val liftProgress = (distTC / (w * 1.4f)).coerceIn(0f, 1f)
    val shadowWidth = (distTC * 0.34f).coerceIn(24f, w * 0.34f)
    val shadowAlpha = (145 * (0.45f + 0.55f * (1f - liftProgress * 0.35f))).toInt()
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
    canvas.drawRect(0f, 0f, w, h, castShadowPaint)
    canvas.restore()

    // 4. Flat Uncurled Portion of Top Page + Inner Fold Crease Shadow
    canvas.save()
    canvas.clipPath(flatPath)
    drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
    drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)

    val creaseWidth = (distTC * 0.18f).coerceIn(14f, 74f)
    val innerCreasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            mx - nx * creaseWidth, my - ny * creaseWidth,
            mx, my,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(22, 25, 18, 12),
                android.graphics.Color.argb(62, 20, 14, 10)
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w, h, innerCreasePaint)
    canvas.restore()

    // 5. Reflected Curled Backside Leaf with 3D Cylindrical Ridge Specular Sheen
    val reflectMatrix = createLineReflectionMatrix(mx, my, -ny, nx)
    val reflectedCurlPath = Path(curledOriginPath).apply {
        transform(reflectMatrix)
    }

    canvas.save()
    canvas.clipPath(reflectedCurlPath)

    // Warm ivory/cream physical paper backside
    val backsidePaperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F8F3E9")
        style = Paint.Style.FILL
    }
    canvas.drawPath(reflectedCurlPath, backsidePaperPaint)

    // Subtle reverse-page ink bleed-through
    val turningBmp = if (isDoubleSpread) rightSpreadBmp ?: topBmp else topBmp
    turningBmp?.let { bmp ->
        if (!bmp.isRecycled) {
            canvas.save()
            canvas.concat(reflectMatrix)
            val bleedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = 34
                colorFilter = bitmapPaint.colorFilter
            }
            val dst = if (isDoubleSpread) RectF(w * 0.5f, 0f, w, h) else RectF(0f, 0f, w, h)
            canvas.drawBitmap(bmp, null, dst, bleedPaint)
            canvas.restore()
        }
    }

    // 3D Cylindrical Lighting & Specular Paper Ridge Highlight
    val cylinderShader = LinearGradient(
        mx, my,
        tx, ty,
        intArrayOf(
            android.graphics.Color.argb(82, 32, 24, 16),     // Fold shadow
            android.graphics.Color.argb(85, 255, 255, 255),  // Specular curved ridge sheen
            android.graphics.Color.argb(18, 250, 245, 235),  // Soft illuminated belly
            android.graphics.Color.argb(40, 120, 105, 88),   // Outer curvature shading
            android.graphics.Color.argb(95, 38, 28, 20)      // Lifted tip shadow
        ),
        floatArrayOf(0f, 0.18f, 0.52f, 0.85f, 1f),
        Shader.TileMode.CLAMP
    )
    val cylinderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = cylinderShader }
    canvas.drawRect(-w, -h, w * 2f, h * 2f, cylinderPaint)

    val curlEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(95, 130, 118, 104)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    canvas.drawPath(reflectedCurlPath, curlEdgePaint)
    canvas.restore()
}

private fun buildHalfPlanePolygon(
    w: Float,
    h: Float,
    mx: Float,
    my: Float,
    nx: Float,
    ny: Float,
    keepNegativeSide: Boolean
): Path {
    val corners = listOf(PointF(0f, 0f), PointF(w, 0f), PointF(w, h), PointF(0f, h))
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
