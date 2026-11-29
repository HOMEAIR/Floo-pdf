package com.example.editor

import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.ReaderColorFilterMode
import com.example.core.sound.PhysicalSoundEngine
import com.example.core.sound.WritingSoundType
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PositionedTextLine
import com.example.reader.curl.createReaderColorFilter
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Interactive PDF Page, Zero-Quality-Drop Zoom Viewport Tile Renderer, and Modern Physics Annotation Canvas.
 * - Google Drive-style Vector Viewport Tile Rendering at zoom > 1.25x (0% quality loss even at 500% zoom!).
 * - Velocity-sensitive calligraphic ink physics + exponential smoothing + live nib cursor feedback.
 * - In-place Bangla & English PDF Text Line editing hit-boxes when TEXT_EDIT tool is active.
 * - Direct placement for WPS Stamps, Handwritten Signatures, Text Boxes, Sticky Notes, Shapes, and Eraser.
 */
@Composable
fun PdfAnnotationCanvas(
    filePath: String,
    pageBitmap: Bitmap?,
    pageIndex: Int,
    documentId: Long,
    annotations: List<AnnotationEntity>,
    positionedTextLines: List<PositionedTextLine> = emptyList(),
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
    onTapTextLineToEdit: (PositionedTextLine) -> Unit = {},
    onTapCustomTextEdit: (NormalizedPoint) -> Unit = {},
    onPlaceStampAt: (NormalizedPoint) -> Unit = {},
    onPlaceSignatureAt: (NormalizedPoint) -> Unit = {},
    onCenterTap: () -> Unit,
    pdfEngine: PdfEngine,
    soundEngine: PhysicalSoundEngine,
    modifier: Modifier = Modifier
) {
    val livePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var isDrawingLive by remember { mutableStateOf(false) }
    var liveToolOverride by remember { mutableStateOf<AnnotationToolType?>(null) }
    var liveCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var pageRectLeft by remember { mutableFloatStateOf(0f) }
    var pageRectTop by remember { mutableFloatStateOf(0f) }
    var pageRectWidth by remember { mutableFloatStateOf(1f) }
    var pageRectHeight by remember { mutableFloatStateOf(1f) }

    // Google Drive-style high-DPI zoomed viewport vector tile state
    var zoomTileBitmap by remember(filePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var zoomTileNormRect by remember(filePath, pageIndex) { mutableStateOf<RectF?>(null) }

    val colorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    // Re-render razor-sharp native PDF vector tile for the exact visible zoomed area when zoomScale > 1.25f
    LaunchedEffect(filePath, pageIndex, zoomScale, panOffset, canvasSize, pageRectWidth, pageRectHeight) {
        if (zoomScale <= 1.25f || canvasSize.width <= 0 || pageRectWidth <= 10f) {
            zoomTileBitmap = null
            zoomTileNormRect = null
            return@LaunchedEffect
        }
        delay(120L) // Crisp debounce while actively pinching/panning

        val cx = canvasSize.width * 0.5f
        val cy = canvasSize.height * 0.5f

        // Inverse of graphicsLayer (scale around center + translation panOffset)
        fun screenToUnscaled(sx: Float, sy: Float): Pair<Float, Float> {
            val ux = (sx - panOffset.x - cx) / zoomScale + cx
            val uy = (sy - panOffset.y - cy) / zoomScale + cy
            return Pair(ux, uy)
        }

        val (uLeft, uTop) = screenToUnscaled(0f, 0f)
        val (uRight, uBottom) = screenToUnscaled(canvasSize.width.toFloat(), canvasSize.height.toFloat())

        val nLeft = ((uLeft - pageRectLeft) / pageRectWidth).coerceIn(0f, 0.95f)
        val nTop = ((uTop - pageRectTop) / pageRectHeight).coerceIn(0f, 0.95f)
        val nRight = ((uRight - pageRectLeft) / pageRectWidth).coerceIn(nLeft + 0.05f, 1f)
        val nBottom = ((uBottom - pageRectTop) / pageRectHeight).coerceIn(nTop + 0.05f, 1f)

        val visibleNormRect = RectF(nLeft, nTop, nRight, nBottom)
        val tileW = ((nRight - nLeft) * pageRectWidth * zoomScale).toInt().coerceIn(512, 2048)
        val tileH = ((nBottom - nTop) * pageRectHeight * zoomScale).toInt().coerceIn(512, 2400)

        val crispTile = pdfEngine.renderZoomedViewportTile(
            filePath = filePath,
            pageIndex = pageIndex,
            normRect = visibleNormRect,
            tileWidthPx = tileW,
            tileHeightPx = tileH
        )
        if (crispTile != null) {
            zoomTileBitmap = crispTile
            zoomTileNormRect = visibleNormRect
        }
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
            val extraW = when (ann.toolType) {
                AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.16f * ann.scaleFactor
                AnnotationToolType.TEXT.name, AnnotationToolType.STICKY_NOTE.name -> 0.18f * ann.scaleFactor
                else -> 0f
            }
            val extraH = when (ann.toolType) {
                AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.08f * ann.scaleFactor
                AnnotationToolType.TEXT.name, AnnotationToolType.STICKY_NOTE.name -> 0.10f * ann.scaleFactor
                else -> 0f
            }
            val minX = pts.minOf { it.x } - hitRadiusNorm - (if (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name) extraW else 0f)
            val maxX = pts.maxOf { it.x } + hitRadiusNorm + extraW
            val minY = pts.minOf { it.y } - hitRadiusNorm - (if (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name) extraH else 0f)
            val maxY = pts.maxOf { it.y } + hitRadiusNorm + extraH
            normPt.x in minX..maxX && normPt.y in minY..maxY
        }
    }

    fun findHitTextLine(normPt: NormalizedPoint): PositionedTextLine? {
        return positionedTextLines.firstOrNull { line ->
            val padX = 0.015f
            val padY = 0.012f
            normPt.x in (line.leftNorm - padX)..(line.rightNorm + padX) &&
                normPt.y in (line.topNorm - padY)..(line.bottomNorm + padY)
        }
    }

    val readModeGestures = if (activeTool == AnnotationToolType.NONE) {
        Modifier
            .pointerInput(zoomScale, panOffset, annotations) {
                detectTapGestures(
                    onDoubleTap = {
                        val nextZoom = when {
                            zoomScale < 1.5f -> 2.25f
                            zoomScale < 3.0f -> 3.6f
                            else -> 1f
                        }
                        onZoomPanChange(nextZoom, Offset.Zero)
                        soundEngine.triggerHaptic(12L, 70)
                    },
                    onTap = { tapPos ->
                        val norm = screenToNormalizedPage(tapPos)
                        val hit = findHitAnnotation(norm, 0.038f)
                        if (hit != null && hit.toolType in listOf(
                                AnnotationToolType.STICKY_NOTE.name,
                                AnnotationToolType.TEXT.name,
                                AnnotationToolType.STAMP.name,
                                AnnotationToolType.SIGNATURE.name
                            )
                        ) {
                            onSelectAnnotation(hit)
                        } else {
                            onCenterTap()
                        }
                    }
                )
            }
            .pointerInput(zoomScale, panOffset) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (zoomScale * zoom).coerceIn(1f, 5.5f)
                    val maxPanX = (size.width * (newScale - 1f) * 0.55f).coerceAtLeast(0f)
                    val maxPanY = (size.height * (newScale - 1f) * 0.55f).coerceAtLeast(0f)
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
            positionedTextLines,
            selectedAnnotationId,
            pageIndex,
            zoomScale,
            panOffset
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerType = down.type

                if (stylusOnlyPalmRejection &&
                    pointerType != PointerType.Stylus &&
                    pointerType != PointerType.Eraser
                ) {
                    return@awaitEachGesture
                }

                val effectiveTool = if (pointerType == PointerType.Eraser) {
                    AnnotationToolType.ERASER
                } else {
                    activeTool
                }
                liveToolOverride = effectiveTool

                val startNorm = screenToNormalizedPage(down.position).copy(
                    pressure = down.pressure.coerceIn(0.35f, 1.45f)
                )

                // Handle In-Place Bangla / English PDF TEXT_EDIT tap
                if (effectiveTool == AnnotationToolType.TEXT_EDIT) {
                    down.consume()
                    soundEngine.triggerHaptic(12L, 65)
                    val hitLine = findHitTextLine(startNorm)
                    if (hitLine != null) {
                        onTapTextLineToEdit(hitLine)
                    } else {
                        onTapCustomTextEdit(startNorm)
                    }
                    return@awaitEachGesture
                }

                // Handle STAMP placement
                if (effectiveTool == AnnotationToolType.STAMP) {
                    down.consume()
                    soundEngine.triggerHaptic(16L, 80)
                    onPlaceStampAt(startNorm)
                    return@awaitEachGesture
                }

                // Handle SIGNATURE placement
                if (effectiveTool == AnnotationToolType.SIGNATURE) {
                    down.consume()
                    soundEngine.triggerHaptic(14L, 75)
                    onPlaceSignatureAt(startNorm)
                    return@awaitEachGesture
                }

                // Handle TEXT & STICKY_NOTE insertion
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

                // Handle Modern Physics Freehand & Geometric Drawing (with 2-finger pinch zoom passthrough!)
                down.consume()
                livePoints.clear()
                livePoints.add(startNorm)
                liveCursorNorm = startNorm
                isDrawingLive = true

                var lastPt = startNorm
                var lastTimeMs = down.uptimeMillis
                var smoothedPressure = 0.85f
                var cancelledForPinch = false

                while (true) {
                    val event = awaitPointerEvent()
                    val activePointers = event.changes.filter { it.pressed }
                    if (activePointers.isEmpty()) {
                        event.changes.forEach { it.consume() }
                        break
                    }

                    // If user puts 2 fingers down, smoothly switch to pinch-zoom & pan instead of drawing stray line!
                    if (activePointers.size >= 2) {
                        cancelledForPinch = true
                        isDrawingLive = false
                        livePoints.clear()
                        liveCursorNorm = null
                        val zoomDelta = event.calculateZoom()
                        val panDelta = event.calculatePan()
                        val newScale = (zoomScale * zoomDelta).coerceIn(1f, 5.5f)
                        val maxPanX = (size.width * (newScale - 1f) * 0.55f).coerceAtLeast(0f)
                        val maxPanY = (size.height * (newScale - 1f) * 0.55f).coerceAtLeast(0f)
                        val newOffset = if (newScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            Offset(
                                (panOffset.x + panDelta.x).coerceIn(-maxPanX, maxPanX),
                                (panOffset.y + panDelta.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                        onZoomPanChange(newScale, newOffset)
                        event.changes.forEach { it.consume() }
                        continue
                    }

                    if (cancelledForPinch) continue

                    val change = activePointers.first()
                    change.consume()

                    val rawNorm = screenToNormalizedPage(change.position)
                    val dtMs = (change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)
                    val dist = hypot(rawNorm.x - lastPt.x, rawNorm.y - lastPt.y)

                    // Exponential velocity-sensitive calligraphic nib physics + hardware pressure fusion
                    val velocityNormPerMs = dist / dtMs.toFloat()
                    val velocityWidthFactor = (1.28f - velocityNormPerMs * 165f).coerceIn(0.46f, 1.32f)
                    val hwPressure = if (pointerType == PointerType.Stylus) {
                        change.pressure.coerceIn(0.25f, 1.5f)
                    } else {
                        velocityWidthFactor
                    }
                    smoothedPressure = smoothedPressure * 0.65f + hwPressure * 0.35f

                    // Low-pass spatial smoothing for ultra-silky strokes
                    val smoothX = if (livePoints.size > 1) lastPt.x * 0.22f + rawNorm.x * 0.78f else rawNorm.x
                    val smoothY = if (livePoints.size > 1) lastPt.y * 0.22f + rawNorm.y * 0.78f else rawNorm.y
                    val currNorm = NormalizedPoint(smoothX, smoothY, smoothedPressure)
                    liveCursorNorm = currNorm

                    val isShape = effectiveTool in listOf(
                        AnnotationToolType.LINE,
                        AnnotationToolType.ARROW,
                        AnnotationToolType.RECTANGLE,
                        AnnotationToolType.CIRCLE,
                        AnnotationToolType.UNDERLINE
                    )

                    if (isShape) {
                        if (livePoints.size < 2) livePoints.add(currNorm) else livePoints[1] = currNorm
                    } else if (dist > 0.0020f) {
                        livePoints.add(currNorm)
                        lastPt = currNorm
                        lastTimeMs = change.uptimeMillis
                        val soundType = when (effectiveTool) {
                            AnnotationToolType.PENCIL -> WritingSoundType.PENCIL
                            AnnotationToolType.HIGHLIGHTER, AnnotationToolType.MARKER -> WritingSoundType.HIGHLIGHTER
                            else -> WritingSoundType.PEN
                        }
                        soundEngine.playWritingStrokeTick(soundType, (dist * 50f).coerceIn(0.2f, 1f))
                    }
                }

                isDrawingLive = false
                liveCursorNorm = null

                if (!cancelledForPinch && livePoints.isNotEmpty()) {
                    // Graceful calligraphy tail taper on final points
                    val taperedPoints = if (livePoints.size >= 3 &&
                        (effectiveTool == AnnotationToolType.PEN || effectiveTool == AnnotationToolType.PENCIL)
                    ) {
                        livePoints.mapIndexed { idx, pt ->
                            when (idx) {
                                0 -> pt.copy(pressure = (pt.pressure * 0.72f).coerceAtLeast(0.42f))
                                livePoints.lastIndex -> pt.copy(pressure = (pt.pressure * 0.58f).coerceAtLeast(0.38f))
                                else -> pt
                            }
                        }
                    } else if (effectiveTool == AnnotationToolType.UNDERLINE && livePoints.size >= 2) {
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
                        pointsEncoded = NormalizedPoint.encodeList(taperedPoints)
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
            .onSizeChanged { canvasSize = it }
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

            val bmpW = pageBitmap?.width?.toFloat() ?: 1440f
            val bmpH = pageBitmap?.height?.toFloat() ?: 2036f
            val scale = min(availW / bmpW, availH / bmpH) * 0.96f
            val drawW = bmpW * scale
            val drawH = bmpH * scale
            val drawLeft = (availW - drawW) * 0.5f
            val drawTop = (availH - drawH) * 0.5f

            pageRectLeft = drawLeft
            pageRectTop = drawTop
            pageRectWidth = drawW
            pageRectHeight = drawH

            // Page drop shadow & sheet background
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                setShadowLayer(18f, 0f, 6f, android.graphics.Color.argb(72, 0, 0, 0))
            }
            canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, shadowPaint)

            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                this.colorFilter = colorFilter
            }

            // 1. Base HD PDF Page Bitmap
            pageBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    canvas.drawBitmap(bmp, null, RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH), bmpPaint)
                }
            }

            // 2. Google Drive-Style Zero-Quality-Drop Zoom Vector Tile Overlay (when zoomed > 1.25x)
            val tileBmp = zoomTileBitmap
            val tileNorm = zoomTileNormRect
            if (zoomScale > 1.25f && tileBmp != null && !tileBmp.isRecycled && tileNorm != null) {
                val tileDst = RectF(
                    drawLeft + tileNorm.left * drawW,
                    drawTop + tileNorm.top * drawH,
                    drawLeft + tileNorm.right * drawW,
                    drawTop + tileNorm.bottom * drawH
                )
                canvas.drawBitmap(tileBmp, null, tileDst, bmpPaint)
            }

            // 3. Vector Annotations, Bangla/English Text Edits, Stamps, Signatures & Live Stroke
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

            // 4. Interactive Editable Text Line Dashed Overlays (when TEXT_EDIT tool is active)
            if (activeTool == AnnotationToolType.TEXT_EDIT && positionedTextLines.isNotEmpty()) {
                val lineBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(175, 234, 88, 12)
                    style = Paint.Style.STROKE
                    strokeWidth = (1.6f / zoomScale).coerceAtLeast(0.7f)
                    pathEffect = DashPathEffect(floatArrayOf(8f / zoomScale, 5f / zoomScale), 0f)
                }
                val lineFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(18, 234, 88, 12)
                    style = Paint.Style.FILL
                }
                for (line in positionedTextLines) {
                    val r = RectF(
                        line.leftNorm * drawW - 3f,
                        line.topNorm * drawH - 2f,
                        line.rightNorm * drawW + 3f,
                        line.bottomNorm * drawH + 2f
                    )
                    canvas.drawRoundRect(r, 4f, 4f, lineFillPaint)
                    canvas.drawRoundRect(r, 4f, 4f, lineBoxPaint)
                }
            }

            // 5. Live Tactile Nib Cursor Ring while Drawing
            liveCursorNorm?.let { cur ->
                if (isDrawingLive) {
                    val cx = cur.x * drawW
                    val cy = cur.y * drawH
                    val radius = ((activeStrokeWidth * (drawW / 600f) * cur.pressure) * 0.65f + 7f).coerceIn(7f, 34f)
                    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = activeColorArgb
                        alpha = 180
                        style = Paint.Style.STROKE
                        strokeWidth = 2.2f / zoomScale
                    }
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = activeColorArgb
                        alpha = 42
                        style = Paint.Style.FILL
                    }
                    canvas.drawCircle(cx, cy, radius, glowPaint)
                    canvas.drawCircle(cx, cy, radius, ringPaint)
                }
            }

            // 6. Selected Annotation Bounding Box
            if (selectedAnnotationId != null) {
                annotations.firstOrNull { it.id == selectedAnnotationId }?.let { sel ->
                    val pts = sel.getPoints()
                    if (pts.isNotEmpty()) {
                        val pad = 16f
                        val isCenteredOverlay = sel.toolType == AnnotationToolType.STAMP.name || sel.toolType == AnnotationToolType.SIGNATURE.name
                        val halfW = if (isCenteredOverlay) drawW * 0.16f * sel.scaleFactor else 0f
                        val halfH = if (isCenteredOverlay) drawW * 0.08f * sel.scaleFactor else 0f
                        val minX = pts.minOf { it.x } * drawW - pad - halfW
                        val maxX = pts.maxOf { it.x } * drawW + pad + halfW + (if (sel.toolType == AnnotationToolType.TEXT.name || sel.toolType == AnnotationToolType.STICKY_NOTE.name) drawW * 0.22f else 0f)
                        val minY = pts.minOf { it.y } * drawH - pad - halfH
                        val maxY = pts.maxOf { it.y } * drawH + pad + halfH + (if (sel.toolType == AnnotationToolType.TEXT.name || sel.toolType == AnnotationToolType.STICKY_NOTE.name) drawH * 0.08f else 0f)
                        val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.parseColor("#EA580C")
                            style = Paint.Style.STROKE
                            strokeWidth = 2.8f / zoomScale
                            pathEffect = DashPathEffect(floatArrayOf(10f, 6f), 0f)
                        }
                        canvas.drawRoundRect(minX, minY, maxX, maxY, 8f, 8f, selPaint)
                    }
                }
            }

            canvas.restore()
        }
    }
}
