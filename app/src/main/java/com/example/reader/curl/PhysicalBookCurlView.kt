package com.example.reader.curl

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import com.example.core.database.ReaderColorFilterMode
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Genuine 3D Developable Surface Page-Curl Reader View.
 * Implements real geometric fold bisector clipping, reflection matrix for the curled backside leaf,
 * cylindrical ridge specular highlights, cast shadows onto the revealed page, spine binding radius
 * constraints, velocity-based release physics, and automatic double-page open-book layout in landscape.
 */
@Composable
fun PhysicalBookCurlView(
    currentBitmap: Bitmap?,
    nextBitmap: Bitmap?,
    prevBitmap: Bitmap?,
    rightSpreadBitmap: Bitmap? = null,
    isDoublePageSpread: Boolean = false,
    canTurnNext: Boolean,
    canTurnPrev: Boolean,
    colorFilterMode: ReaderColorFilterMode,
    onTurnNext: (isFast: Boolean) -> Unit,
    onTurnPrev: (isFast: Boolean) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    // Curl progress & interactive finger coordinates in canvas space
    var isCurling by remember { mutableStateOf(false) }
    var isTurningForward by remember { mutableStateOf(true) }
    var anchorCornerY by remember { mutableFloatStateOf(1f) } // 0f = top corner, 1f = bottom corner
    val curlXAnim = remember { Animatable(1f) } // Normalized [-1f .. 1f], 1f = resting right edge
    val curlYAnim = remember { Animatable(1f) } // Normalized [0f .. 1f]

    val pageColorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("physical_book_curl_canvas")
            .pointerInput(canTurnNext, canTurnPrev, currentBitmap, isDoublePageSpread) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val startX = down.position.x
                    val startY = down.position.y
                    val normStartX = (startX / w).coerceIn(0f, 1f)
                    val normStartY = (startY / h).coerceIn(0f, 1f)

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    var totalDragDx = 0f
                    var totalDragDy = 0f
                    var dragStarted = false
                    var forwardDirection = normStartX >= 0.45f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }

                        val dx = change.position.x - startX
                        val dy = change.position.y - startY
                        totalDragDx = dx
                        totalDragDy = dy
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!dragStarted && hypot(dx, dy) > 14f) {
                            // Determine direction based on swipe or starting zone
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
                            val curNormX = (change.position.x / w).coerceIn(-0.85f, 0.98f)
                            val curNormY = (change.position.y / h).coerceIn(0.04f, 0.96f)
                            scope.launch {
                                if (forwardDirection) {
                                    curlXAnim.snapTo(curNormX)
                                    curlYAnim.snapTo(curNormY)
                                } else {
                                    // Pulling previous page back from left edge toward right
                                    val pullX = (curNormX * 2f - 1f).coerceIn(-0.92f, 0.96f)
                                    curlXAnim.snapTo(pullX)
                                    curlYAnim.snapTo(curNormY)
                                }
                            }
                        }
                    }

                    val velocityX = velocityTracker.calculateVelocity().x
                    val isTap = !dragStarted && hypot(totalDragDx, totalDragDy) < 20f

                    if (isTap) {
                        // Left 22% tap turns prev, Right 22% tap turns next with realistic animated curl, Center 56% toggles bars
                        when {
                            normStartX > 0.78f && canTurnNext -> {
                                scope.launch {
                                    isTurningForward = true
                                    anchorCornerY = 1f
                                    isCurling = true
                                    curlXAnim.snapTo(0.88f)
                                    curlYAnim.snapTo(0.86f)
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = 0.65f,
                                            animationSpec = tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = -0.95f,
                                        animationSpec = tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                    )
                                    isCurling = false
                                    onTurnNext(false)
                                }
                            }
                            normStartX < 0.22f && canTurnPrev -> {
                                scope.launch {
                                    isTurningForward = false
                                    anchorCornerY = 1f
                                    isCurling = true
                                    curlXAnim.snapTo(-0.85f)
                                    curlYAnim.snapTo(0.82f)
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = 0.96f,
                                            animationSpec = tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 0.98f,
                                        animationSpec = tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                    )
                                    isCurling = false
                                    onTurnPrev(false)
                                }
                            }
                            else -> onCenterTap()
                        }
                    } else if (dragStarted) {
                        val isFast = abs(velocityX) > 1350f
                        val duration = if (isFast) 190 else 310
                        if (isTurningForward) {
                            val shouldComplete = velocityX < -450f || curlXAnim.value < 0.32f
                            scope.launch {
                                if (shouldComplete) {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = if (anchorCornerY > 0.5f) 0.78f else 0.22f,
                                            animationSpec = tween(duration, easing = CubicBezierEasing(0.25f, 1f, 0.5f, 1f))
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = -0.96f,
                                        animationSpec = tween(duration, easing = CubicBezierEasing(0.25f, 1f, 0.5f, 1f))
                                    )
                                    isCurling = false
                                    onTurnNext(isFast)
                                } else {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = tween(240)
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 0.99f,
                                        animationSpec = tween(240)
                                    )
                                    isCurling = false
                                }
                            }
                        } else {
                            val shouldComplete = velocityX > 450f || curlXAnim.value > -0.15f
                            scope.launch {
                                if (shouldComplete) {
                                    launch {
                                        curlYAnim.animateTo(
                                            targetValue = anchorCornerY,
                                            animationSpec = tween(duration, easing = CubicBezierEasing(0.25f, 1f, 0.5f, 1f))
                                        )
                                    }
                                    curlXAnim.animateTo(
                                        targetValue = 0.98f,
                                        animationSpec = tween(duration, easing = CubicBezierEasing(0.25f, 1f, 0.5f, 1f))
                                    )
                                    isCurling = false
                                    onTurnPrev(isFast)
                                } else {
                                    curlXAnim.animateTo(
                                        targetValue = -0.96f,
                                        animationSpec = tween(240)
                                    )
                                    isCurling = false
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvas = drawContext.canvas.nativeCanvas
            val totalW = size.width
            val totalH = size.height

            // Outer book board & stacked page edge padding
            val padH = totalW * 0.025f
            val padV = totalH * 0.025f
            val bookLeft = padH
            val bookTop = padV
            val bookRight = totalW - padH
            val bookBottom = totalH - padV
            val bookW = (bookRight - bookLeft).coerceAtLeast(10f)
            val bookH = (bookBottom - bookTop).coerceAtLeast(10f)

            // Draw realistic stacked paper deckle edge & drop shadow under the physical book
            drawBookDeckleAndBoard(canvas, bookLeft, bookTop, bookRight, bookBottom, isDoublePageSpread)

            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = pageColorFilter
            }

            canvas.save()
            canvas.translate(bookLeft, bookTop)

            if (!isCurling) {
                // Render flat page or double-page open book spread with central spine shadow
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
                // Active 3D Page-Curl Geometry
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
    isDoubleSpread: Boolean
) {
    val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#2A2420")
        style = Paint.Style.FILL
        setShadowLayer(22f, 0f, 10f, android.graphics.Color.argb(115, 0, 0, 0))
    }
    // Outer leather cover rim
    canvas.drawRoundRect(left - 8f, top - 6f, right + 12f, bottom + 10f, 10f, 10f, boardPaint)

    // Stacked paper edge layers on right (and left if double spread)
    val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#EAE3D5")
        style = Paint.Style.FILL
    }
    canvas.drawRect(right, top + 2f, right + 7f, bottom - 2f, edgePaint)
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#CFC5B4")
        strokeWidth = 1f
    }
    canvas.drawLine(right + 2.5f, top + 2f, right + 2.5f, bottom - 2f, linePaint)
    canvas.drawLine(right + 5f, top + 2f, right + 5f, bottom - 2f, linePaint)

    if (isDoubleSpread) {
        canvas.drawRect(left - 5f, top + 2f, left, bottom - 2f, edgePaint)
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
                val dst = android.graphics.RectF(0f, 0f, halfW, h)
                canvas.drawBitmap(bmp, null, dst, paint)
            }
        }
        rightBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                val dst = android.graphics.RectF(halfW, 0f, w, h)
                canvas.drawBitmap(bmp, null, dst, paint)
            }
        }
    } else {
        leftBmp?.let { bmp ->
            if (!bmp.isRecycled) {
                val dst = android.graphics.RectF(0f, 0f, w, h)
                canvas.drawBitmap(bmp, null, dst, paint)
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
    if (isDoubleSpread) {
        // Center open-book spine crease shadow
        val centerX = w * 0.5f
        val spineWidth = w * 0.075f
        val leftSpineShader = LinearGradient(
            centerX - spineWidth, 0f, centerX, 0f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(38, 25, 20, 15),
                android.graphics.Color.argb(125, 18, 14, 10)
            ),
            floatArrayOf(0f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        val rightSpineShader = LinearGradient(
            centerX, 0f, centerX + spineWidth, 0f,
            intArrayOf(
                android.graphics.Color.argb(115, 18, 14, 10),
                android.graphics.Color.argb(32, 25, 20, 15),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.28f, 1f),
            Shader.TileMode.CLAMP
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = leftSpineShader
        canvas.drawRect(centerX - spineWidth, 0f, centerX, h, p)
        p.shader = rightSpineShader
        canvas.drawRect(centerX, 0f, centerX + spineWidth, h, p)
    } else {
        // Left spine binding crease shadow + gentle fore-edge curvature
        val spineW = w * 0.085f
        val spineShader = LinearGradient(
            0f, 0f, spineW, 0f,
            intArrayOf(
                android.graphics.Color.argb(110, 20, 16, 12),
                android.graphics.Color.argb(35, 28, 22, 18),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = spineShader }
        canvas.drawRect(0f, 0f, spineW, h, p)
    }
}

/**
 * Renders 3D page-curl geometry using the perpendicular bisector fold line between
 * the dragged touch position T and resting page corner C, clamped to the spine radius.
 */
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
    // 1. Draw the revealed underlying page across the whole book canvas first
    val paperBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#FDFBF7")
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, w, h, paperBgPaint)
    underBmp?.let { bmp ->
        if (!bmp.isRecycled) {
            val dst = android.graphics.RectF(0f, 0f, w, h)
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        }
    }
    drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)

    // 2. Resting corner C = (w, cornerY)
    val cornerY = if (anchorNormY > 0.5f) h else 0f
    val cornerX = w

    // Touch point T constrained to spine radius so the page stays attached at x = 0
    var tx = (normCurlX * w).coerceIn(-w * 0.96f, w * 0.992f)
    var ty = (normCurlY * h).coerceIn(h * 0.02f, h * 0.98f)

    // Spine anchor constraint from (0, cornerY) with radius = w
    val distFromSpineCorner = hypot(tx - 0f, ty - cornerY)
    if (distFromSpineCorner > w) {
        val scale = w / distFromSpineCorner
        tx *= scale
        ty = cornerY + (ty - cornerY) * scale
    }

    // Also constrain from opposite spine corner (0, h - cornerY) with diagonal radius
    val oppSpineY = h - cornerY
    val maxDiag = hypot(w, h)
    val distFromOppSpine = hypot(tx - 0f, ty - oppSpineY)
    if (distFromOppSpine > maxDiag) {
        val scale = maxDiag / distFromOppSpine
        tx *= scale
        ty = oppSpineY + (ty - oppSpineY) * scale
    }

    val dx = cornerX - tx
    val dy = cornerY - ty
    val distTC = hypot(dx, dy)
    if (distTC < 4f) {
        drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
        return
    }

    // Midpoint M of T and C (the fold line passes through M with normal (dx, dy))
    val mx = (cornerX + tx) * 0.5f
    val my = (cornerY + ty) * 0.5f

    // Fold line equation: dx * (x - mx) + dy * (y - my) = 0
    // Intersection of fold line with horizontal edge y = cornerY:
    val foldEdgeX = if (abs(dx) > 0.001f) {
        mx - dy * (cornerY - my) / dx
    } else {
        mx
    }

    // Intersection of fold line with vertical right edge x = w:
    val foldEdgeY = if (abs(dy) > 0.001f) {
        my - dx * (w - mx) / dy
    } else {
        if (anchorNormY > 0.5f) 0f else h
    }

    // Build the curled triangle/quad polygon in original page coordinates and the flat remaining polygon
    // Normal vector pointing toward the resting corner C is (dx/distTC, dy/distTC)
    val nx = dx / distTC
    val ny = dy / distTC

    // Clip path for the flat (uncurled) portion of topBmp: all points P where (P - M) . n <= 0
    val flatPath = buildHalfPlanePolygon(w, h, mx, my, nx, ny, keepNegativeSide = true)
    val curledOriginPath = buildHalfPlanePolygon(w, h, mx, my, nx, ny, keepNegativeSide = false)

    // 3. Draw Cast Shadow from the lifted page onto the underlying revealed page
    val shadowWidth = (distTC * 0.28f).coerceIn(18f, w * 0.26f)
    val castShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            mx, my,
            mx + nx * shadowWidth, my + ny * shadowWidth,
            intArrayOf(
                android.graphics.Color.argb(140, 15, 10, 5),
                android.graphics.Color.argb(55, 20, 15, 10),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.save()
    canvas.clipPath(curledOriginPath)
    canvas.drawRect(0f, 0f, w, h, castShadowPaint)
    canvas.restore()

    // 4. Draw the Flat Uncurled Portion of the Top Page
    canvas.save()
    canvas.clipPath(flatPath)
    drawPageContentOrSpread(canvas, topBmp, rightSpreadBmp, w, h, isDoubleSpread, bitmapPaint)
    drawSpineAndGutterShadows(canvas, w, h, isDoubleSpread)

    // Inner crease shadow just to the left of the fold line
    val creaseWidth = (distTC * 0.16f).coerceIn(12f, 65f)
    val innerCreasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            mx - nx * creaseWidth, my - ny * creaseWidth,
            mx, my,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(48, 25, 18, 12)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w, h, innerCreasePaint)
    canvas.restore()

    // 5. Draw the Reflected Curled Backside of the Turning Page
    // Reflection across the fold line passing through (mx, my) with direction tangent (-ny, nx):
    val reflectMatrix = createLineReflectionMatrix(mx, my, -ny, nx)
    val reflectedCurlPath = Path(curledOriginPath).apply {
        transform(reflectMatrix)
    }

    canvas.save()
    canvas.clipPath(reflectedCurlPath)

    // Warm cream backside paper fill
    val backsidePaperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F7F2E7")
        style = Paint.Style.FILL
    }
    canvas.drawPath(reflectedCurlPath, backsidePaperPaint)

    // Subtle translucent bleed-through of the top page reflected across the fold
    topBmp?.let { bmp ->
        if (!bmp.isRecycled) {
            canvas.save()
            canvas.concat(reflectMatrix)
            val bleedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = 38 // Subtle reverse paper fiber bleed-through
                colorFilter = bitmapPaint.colorFilter
            }
            val dst = android.graphics.RectF(0f, 0f, w, h)
            canvas.drawBitmap(bmp, null, dst, bleedPaint)
            canvas.restore()
        }
    }

    // 3D Cylindrical Shading & Specular Highlight across the curled backside leaf
    val curlSpan = (distTC * 0.5f).coerceAtLeast(16f)
    val cylinderShader = LinearGradient(
        mx, my,
        tx, ty,
        intArrayOf(
            android.graphics.Color.argb(70, 35, 25, 15),   // Fold edge shadow
            android.graphics.Color.argb(55, 255, 255, 255), // Cylindrical ridge highlight
            android.graphics.Color.argb(15, 250, 244, 232), // Mid leaf
            android.graphics.Color.argb(85, 45, 35, 25)     // Curled tip shadow
        ),
        floatArrayOf(0f, 0.22f, 0.72f, 1f),
        Shader.TileMode.CLAMP
    )
    val cylinderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = cylinderShader
    }
    canvas.drawRect(-w, -h, w * 2f, h * 2f, cylinderPaint)

    // Subtle border along the curled paper edge
    val curlBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(90, 140, 125, 110)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    canvas.drawPath(reflectedCurlPath, curlBorderPaint)
    canvas.restore()
}

/**
 * Clips the rectangle [0..w] x [0..h] against the half-plane defined by point (mx, my) and unit normal (nx, ny).
 */
private fun buildHalfPlanePolygon(
    w: Float,
    h: Float,
    mx: Float,
    my: Float,
    nx: Float,
    ny: Float,
    keepNegativeSide: Boolean
): Path {
    val corners = listOf(
        PointF(0f, 0f),
        PointF(w, 0f),
        PointF(w, h),
        PointF(0f, h)
    )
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

        if (dCurr <= 0f) {
            outPts.add(curr)
        }
        if ((dCurr < 0f && dNext > 0f) || (dCurr > 0f && dNext < 0f)) {
            val t = dCurr / (dCurr - dNext)
            outPts.add(
                PointF(
                    curr.x + t * (next.x - curr.x),
                    curr.y + t * (next.y - curr.y)
                )
            )
        }
    }

    val path = Path()
    if (outPts.isNotEmpty()) {
        path.moveTo(outPts[0].x, outPts[0].y)
        for (i in 1 until outPts.size) {
            path.lineTo(outPts[i].x, outPts[i].y)
        }
        path.close()
    }
    return path
}

/**
 * Creates a 2D affine reflection matrix across the line passing through (px, py) with unit direction (ux, uy).
 */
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
        ReaderColorFilterMode.CREAM -> {
            ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        0.98f, 0f, 0f, 0f, 3f,
                        0f, 0.95f, 0f, 0f, 1f,
                        0f, 0f, 0.88f, 0f, -4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        ReaderColorFilterMode.SEPIA -> {
            ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        0.94f, 0.04f, 0f, 0f, 4f,
                        0.02f, 0.87f, 0f, 0f, -2f,
                        0f, 0.02f, 0.74f, 0f, -14f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        ReaderColorFilterMode.NIGHT_INVERT -> {
            // Warm dark obsidian invert for comfortable night reading
            ColorMatrixColorFilter(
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
}
