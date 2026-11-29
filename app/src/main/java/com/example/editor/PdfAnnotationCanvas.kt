package com.example.editor

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.ReaderColorFilterMode
import com.example.core.sound.PhysicalSoundEngine
import com.example.core.sound.WritingSoundType
import com.example.pdf.engine.PdfEngine
import com.example.reader.curl.createReaderColorFilter
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Interactive PDF Page & Vector Annotation Canvas.
 * Supports pressure-sensitive freehand drawing (Pencil, Fountain Pen, Highlighter, Marker),
 * geometric shapes (Line, Arrow, Rectangle, Circle, Underline), Text Insertion, Sticky Notes,
 * Spatial Eraser, Move/Resize Selection tool, S Pen / USI Stylus & Palm Rejection,
 * plus Pinch-to-Zoom and Double-Tap Zoom when in Read/Pan mode.
 */
@Composable
fun PdfAnnotationCanvas(
    pageBitmap: Bitmap?,
    pageIndex: Int,
    documentId: Long,
    annotations: List<AnnotationEntity>,
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    stylusOnlyPalmRejection: Boolean,
    colorFilterMode: ReaderColorFilterMode,
    zoomScale: Float,
    panOffset: Offset,
    onZoomPanChange: (Float, Offset) -> Unit,
    selectedAnnotationId: Long?,
    onSelectAnnotation: (AnnotationEntity?) -> Unit,
    onCommitAnnotation: (AnnotationEntity) -> Unit,
    onUpdateAnnotation: (AnnotationEntity) -> Unit,
    onEraseAnnotation: (Long) -> Unit,
    onRequestTextOrStickyDialog: (AnnotationToolType, NormalizedPoint) -> Unit,
    onCenterTap: () -> Unit,
    pdfEngine: PdfEngine,
    soundEngine: PhysicalSoundEngine,
    modifier: Modifier = Modifier
) {
    val livePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var isDrawingLive by remember { mutableStateOf(false) }
    var liveToolOverride by remember { mutableStateOf<AnnotationToolType?>(null) }

    // Page frame rect computed during draw so pointer coordinates map 1:1 to normalized [0..1] page space
    var pageRectLeft by remember { mutableFloatStateOf(0f) }
    var pageRectTop by remember { mutableFloatStateOf(0f) }
    var pageRectWidth by remember { mutableFloatStateOf(1f) }
    var pageRectHeight by remember { mutableFloatStateOf(1f) }

    val colorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    fun screenToNormalizedPage(pos: Offset): NormalizedPoint {
        val nx = ((pos.x - pageRectLeft) / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f)
        val ny = ((pos.y - pageRectTop) / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f)
        return NormalizedPoint(nx, ny, 1.0f)
    }

    fun findHitAnnotation(normPt: NormalizedPoint, hitRadiusNorm: Float = 0.045f): AnnotationEntity? {
        return annotations.asReversed().firstOrNull { ann ->
            val pts = ann.getPoints()
            if (pts.isEmpty()) return@firstOrNull false
            val minX = pts.minOf { it.x } - hitRadiusNorm
            val maxX = pts.maxOf { it.x } + hitRadiusNorm + (if (ann.textContent.isNotEmpty()) 0.16f else 0f)
            val minY = pts.minOf { it.y } - hitRadiusNorm
            val maxY = pts.maxOf { it.y } + hitRadiusNorm + (if (ann.textContent.isNotEmpty()) 0.10f else 0f)
            normPt.x in minX..maxX && normPt.y in minY..maxY
        }
    }

    val readModeGestures = if (activeTool == AnnotationToolType.NONE) {
        Modifier
            .pointerInput(zoomScale, panOffset) {
                detectTapGestures(
                    onDoubleTap = {
                        val nextZoom = if (zoomScale > 1.25f) 1f else 2.2f
                        onZoomPanChange(nextZoom, Offset.Zero)
                        soundEngine.triggerHaptic(12L, 70)
                    },
                    onTap = { tapPos ->
                        // Check if user tapped a sticky note or annotation first
                        val norm = screenToNormalizedPage(tapPos)
                        val hit = findHitAnnotation(norm, 0.038f)
                        if (hit != null && (hit.toolType == AnnotationToolType.STICKY_NOTE.name || hit.toolType == AnnotationToolType.TEXT.name)) {
                            onSelectAnnotation(hit)
                        } else {
                            onCenterTap()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (zoomScale * zoom).coerceIn(1f, 4.5f)
                    val maxPanX = (size.width * (newScale - 1f) * 0.5f).coerceAtLeast(0f)
                    val maxPanY = (size.height * (newScale - 1f) * 0.5f).coerceAtLeast(0f)
                    val newOffset = if (newScale <= 1.02f) {
                        Offset.Zero
                    } else {
                        Offset(
                            (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                            (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                        )
                    }
                    onZoomPanChange(newScale, newOffset)
                }
            }
    } else {
        Modifier.pointerInput(
            activeTool,
            activeColorArgb,
            activeStrokeWidth,
            activeOpacity,
            stylusOnlyPalmRejection,
            annotations,
            selectedAnnotationId,
            pageIndex
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerType = down.type

                // Palm Rejection: if stylus-only mode is enabled, ignore touch pointers that aren't Stylus/Eraser
                if (stylusOnlyPalmRejection &&
                    pointerType != PointerType.Stylus &&
                    pointerType != PointerType.Eraser
                ) {
                    return@awaitEachGesture
                }

                // Hardware S Pen / USI tail eraser support
                val effectiveTool = if (pointerType == PointerType.Eraser) {
                    AnnotationToolType.ERASER
                } else {
                    activeTool
                }
                liveToolOverride = effectiveTool

                val startNorm = screenToNormalizedPage(down.position).copy(
                    pressure = down.pressure.coerceIn(0.2f, 1.5f)
                )

                // Handle single-tap insertion tools (TEXT and STICKY_NOTE)
                if (effectiveTool == AnnotationToolType.TEXT || effectiveTool == AnnotationToolType.STICKY_NOTE) {
                    down.consume()
                    soundEngine.triggerHaptic(12L, 65)
                    onRequestTextOrStickyDialog(effectiveTool, startNorm)
                    return@awaitEachGesture
                }

                // Handle SELECT / Move tool
                if (effectiveTool == AnnotationToolType.SELECT) {
                    val hit = findHitAnnotation(startNorm)
                    onSelectAnnotation(hit)
                    if (hit == null) return@awaitEachGesture
                    down.consume()
                    var prevNorm = startNorm
                    var currentMovingAnn: AnnotationEntity = hit
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        val currNorm = screenToNormalizedPage(change.position)
                        val dnx = currNorm.x - prevNorm.x
                        val dny = currNorm.y - prevNorm.y
                        prevNorm = currNorm
                        val shiftedPts = currentMovingAnn.getPoints().map { pt ->
                            pt.copy(
                                x = (pt.x + dnx).coerceIn(0.01f, 0.99f),
                                y = (pt.y + dny).coerceIn(0.01f, 0.99f)
                            )
                        }
                        currentMovingAnn = currentMovingAnn.copy(
                            pointsEncoded = NormalizedPoint.encodeList(shiftedPts)
                        )
                        onUpdateAnnotation(currentMovingAnn)
                    }
                    return@awaitEachGesture
                }

                // Handle ERASER tool
                if (effectiveTool == AnnotationToolType.ERASER) {
                    down.consume()
                    findHitAnnotation(startNorm, 0.048f)?.let { hit ->
                        onEraseAnnotation(hit.id)
                        soundEngine.playWritingStrokeTick(WritingSoundType.ERASER, 0.7f)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        val currNorm = screenToNormalizedPage(change.position)
                        findHitAnnotation(currNorm, 0.048f)?.let { hit ->
                            onEraseAnnotation(hit.id)
                        }
                        soundEngine.playWritingStrokeTick(WritingSoundType.ERASER, 0.8f)
                    }
                    return@awaitEachGesture
                }

                // Handle Freehand & Geometric Drawing tools
                down.consume()
                livePoints.clear()
                livePoints.add(startNorm)
                isDrawingLive = true

                var lastPt = startNorm
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    val currNorm = screenToNormalizedPage(change.position).copy(
                        pressure = change.pressure.coerceIn(0.25f, 1.5f)
                    )
                    val dist = hypot(currNorm.x - lastPt.x, currNorm.y - lastPt.y)

                    val isShape = effectiveTool in listOf(
                        AnnotationToolType.LINE,
                        AnnotationToolType.ARROW,
                        AnnotationToolType.RECTANGLE,
                        AnnotationToolType.CIRCLE,
                        AnnotationToolType.UNDERLINE
                    )

                    if (isShape) {
                        if (livePoints.size < 2) {
                            livePoints.add(currNorm)
                        } else {
                            livePoints[1] = currNorm
                        }
                    } else if (dist > 0.0025f) {
                        livePoints.add(currNorm)
                        lastPt = currNorm
                        val soundType = when (effectiveTool) {
                            AnnotationToolType.PENCIL -> WritingSoundType.PENCIL
                            AnnotationToolType.HIGHLIGHTER, AnnotationToolType.MARKER -> WritingSoundType.HIGHLIGHTER
                            else -> WritingSoundType.PEN
                        }
                        soundEngine.playWritingStrokeTick(soundType, (dist * 45f).coerceIn(0.2f, 1f))
                    }
                }

                isDrawingLive = false
                if (livePoints.isNotEmpty()) {
                    val finalPoints = if (effectiveTool == AnnotationToolType.UNDERLINE && livePoints.size >= 2) {
                        // Lock underline to a crisp horizontal baseline
                        val first = livePoints.first()
                        val last = livePoints.last()
                        listOf(first, last.copy(y = first.y))
                    } else {
                        livePoints.toList()
                    }

                    val newAnnotation = AnnotationEntity(
                        documentId = documentId,
                        pageIndex = pageIndex,
                        toolType = effectiveTool.name,
                        colorArgb = activeColorArgb,
                        strokeWidth = activeStrokeWidth,
                        opacity = if (effectiveTool == AnnotationToolType.HIGHLIGHTER) {
                            activeOpacity.coerceAtMost(0.45f)
                        } else {
                            activeOpacity
                        },
                        pointsEncoded = NormalizedPoint.encodeList(finalPoints)
                    )
                    onCommitAnnotation(newAnnotation)
                }
                livePoints.clear()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("pdf_annotation_canvas")
            .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = panOffset.x
                translationY = panOffset.y
            }
            .then(readModeGestures)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvas = drawContext.canvas.nativeCanvas
            val availW = size.width
            val availH = size.height

            val bmpW = pageBitmap?.width?.toFloat() ?: 1080f
            val bmpH = pageBitmap?.height?.toFloat() ?: 1527f
            val scale = min(availW / bmpW, availH / bmpH) * 0.96f
            val drawW = bmpW * scale
            val drawH = bmpH * scale
            val drawLeft = (availW - drawW) * 0.5f
            val drawTop = (availH - drawH) * 0.5f

            pageRectLeft = drawLeft
            pageRectTop = drawTop
            pageRectWidth = drawW
            pageRectHeight = drawH

            // Page drop shadow & paper sheet
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                setShadowLayer(18f, 0f, 6f, android.graphics.Color.argb(75, 0, 0, 0))
            }
            canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, shadowPaint)

            pageBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        this.colorFilter = colorFilter
                    }
                    val dst = android.graphics.RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
                    canvas.drawBitmap(bmp, null, dst, bmpPaint)
                }
            }

            // Render saved annotations and live active stroke inside page coordinate space
            canvas.save()
            canvas.translate(drawLeft, drawTop)

            val allToDraw = if (isDrawingLive && livePoints.isNotEmpty()) {
                val effTool = liveToolOverride ?: activeTool
                val previewAnn = AnnotationEntity(
                    id = -1L,
                    documentId = documentId,
                    pageIndex = pageIndex,
                    toolType = effTool.name,
                    colorArgb = activeColorArgb,
                    strokeWidth = activeStrokeWidth,
                    opacity = if (effTool == AnnotationToolType.HIGHLIGHTER) {
                        activeOpacity.coerceAtMost(0.45f)
                    } else {
                        activeOpacity
                    },
                    pointsEncoded = NormalizedPoint.encodeList(livePoints)
                )
                annotations + previewAnn
            } else {
                annotations
            }

            pdfEngine.drawAnnotationsOnAndroidCanvas(
                canvas = canvas,
                width = drawW,
                height = drawH,
                annotations = allToDraw
            )

            // Draw selection bounding box if an annotation is selected
            if (selectedAnnotationId != null) {
                annotations.firstOrNull { it.id == selectedAnnotationId }?.let { sel ->
                    val pts = sel.getPoints()
                    if (pts.isNotEmpty()) {
                        val pad = 16f
                        val minX = pts.minOf { it.x } * drawW - pad
                        val maxX = pts.maxOf { it.x } * drawW + pad + (if (sel.textContent.isNotEmpty()) drawW * 0.2f else 0f)
                        val minY = pts.minOf { it.y } * drawH - pad
                        val maxY = pts.maxOf { it.y } * drawH + pad + (if (sel.textContent.isNotEmpty()) drawH * 0.08f else 0f)
                        val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.parseColor("#EA580C")
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                        }
                        canvas.drawRoundRect(minX, minY, maxX, maxY, 8f, 8f, selPaint)
                    }
                }
            }

            canvas.restore()
        }
    }
}
