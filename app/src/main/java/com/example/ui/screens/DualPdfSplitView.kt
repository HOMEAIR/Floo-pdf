package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.NormalizedPoint
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.PencilGrade
import com.example.core.database.UserSettingsState
import com.example.editor.GeometryToolShape
import com.example.editor.PdfAnnotationCanvas
import com.example.editor.RulerMeasureUnit
import com.example.pdf.engine.PositionedTextLine
import com.example.viewmodel.FolioViewModel
import com.example.viewmodel.SplitPdfPane

/**
 * Side-by-Side Dual-PDF Split-Screen Reader & Editor Stage.
 * Automatically enters Landscape mode when two PDFs are open, lets the user read,
 * zoom, pan, flip pages, draw, select text/snapshots, and copy-paste across both PDFs!
 */
@Composable
fun DualPdfSplitStage(
    viewModel: FolioViewModel,
    primaryDoc: DocumentEntity,
    primaryFilePath: String,
    primaryPageIndex: Int,
    primaryAnnotations: List<AnnotationEntity>,
    primaryPositionedTextLines: List<PositionedTextLine>,
    secondaryDoc: DocumentEntity?,
    secondaryFilePath: String?,
    secondaryPageIndex: Int,
    secondaryAnnotations: List<AnnotationEntity>,
    secondaryPositionedTextLines: List<PositionedTextLine>,
    secondaryRequiresPasswordUnlock: Boolean,
    activeSplitPane: SplitPdfPane,
    activeTool: AnnotationToolType,
    activePencilGrade: PencilGrade = PencilGrade.B2,
    activeColorArgb: Int,
    activeGradientId: String? = null,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    selectedAnnotationId: Long?,
    settings: UserSettingsState,
    autoStraightHighlightEnabled: Boolean,
    autoShapeSnapEnabled: Boolean,
    autoCleanHandwritingEnabled: Boolean,
    rulerOverlayVisible: Boolean,
    rulerAngleDeg: Float,
    geometryShape: GeometryToolShape = GeometryToolShape.RULER,
    rulerUnit: RulerMeasureUnit = RulerMeasureUnit.CM,
    rulerTransparency: Float = 0.28f,
    rulerScale: Float = 1.0f,
    onRulerAngleChange: (Float) -> Unit = {},
    onRulerScaleChange: (Float) -> Unit = {},
    onLongPressGeometryTool: () -> Unit = {},
    laserPointerEnabled: Boolean,
    selectedPdfRegionRect: RectF?,
    isTapToPasteArmed: Boolean,
    onRequestTextOrStickyDialog: (AnnotationToolType, NormalizedPoint) -> Unit,
    onTapTextLineToEdit: (PositionedTextLine, SplitPdfPane) -> Unit,
    onTapCustomTextEdit: (NormalizedPoint, SplitPdfPane) -> Unit,
    onPlaceStampAt: (NormalizedPoint, SplitPdfPane) -> Unit,
    onPlaceSignatureAt: (NormalizedPoint, SplitPdfPane) -> Unit,
    onStageCenterTap: () -> Unit,
    onOpenSplitPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("dual_pdf_split_stage"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // LEFT PANE: Primary Document
        SplitSinglePdfPane(
            pane = SplitPdfPane.PRIMARY,
            paneBadge = "1",
            isFocused = activeSplitPane == SplitPdfPane.PRIMARY,
            viewModel = viewModel,
            doc = primaryDoc,
            filePath = primaryFilePath,
            pageIndex = primaryPageIndex,
            annotations = primaryAnnotations,
            positionedTextLines = primaryPositionedTextLines,
            activeTool = activeTool,
            activePencilGrade = activePencilGrade,
            activeColorArgb = activeColorArgb,
            activeGradientId = activeGradientId,
            activeStrokeWidth = activeStrokeWidth,
            activeOpacity = activeOpacity,
            selectedAnnotationId = selectedAnnotationId,
            settings = settings,
            autoStraightHighlightEnabled = autoStraightHighlightEnabled,
            autoShapeSnapEnabled = autoShapeSnapEnabled,
            autoCleanHandwritingEnabled = autoCleanHandwritingEnabled,
            rulerOverlayVisible = rulerOverlayVisible,
            rulerAngleDeg = rulerAngleDeg,
            geometryShape = geometryShape,
            rulerUnit = rulerUnit,
            rulerTransparency = rulerTransparency,
            rulerScale = rulerScale,
            onRulerAngleChange = onRulerAngleChange,
            onRulerScaleChange = onRulerScaleChange,
            onLongPressGeometryTool = onLongPressGeometryTool,
            laserPointerEnabled = laserPointerEnabled,
            selectedPdfRegionRect = if (activeSplitPane == SplitPdfPane.PRIMARY) selectedPdfRegionRect else null,
            isTapToPasteArmed = isTapToPasteArmed,
            onFocusPane = { viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY) },
            onPageChange = { newIdx -> viewModel.setCurrentPage(newIdx, playSound = true) },
            onRequestTextOrStickyDialog = { tool, pt ->
                viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY)
                onRequestTextOrStickyDialog(tool, pt)
            },
            onTapTextLineToEdit = { line ->
                viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY)
                onTapTextLineToEdit(line, SplitPdfPane.PRIMARY)
            },
            onTapCustomTextEdit = { pt ->
                viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY)
                onTapCustomTextEdit(pt, SplitPdfPane.PRIMARY)
            },
            onPlaceStampAt = { pt ->
                viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY)
                onPlaceStampAt(pt, SplitPdfPane.PRIMARY)
            },
            onPlaceSignatureAt = { pt ->
                viewModel.setActiveSplitPane(SplitPdfPane.PRIMARY)
                onPlaceSignatureAt(pt, SplitPdfPane.PRIMARY)
            },
            onStageCenterTap = onStageCenterTap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("split_pane_primary")
        )

        // CENTER INTERACTIVE GLASSY SPLIT RAIL
        FolioGlassySurface(
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 8.dp,
            accentHighlighted = true,
            modifier = Modifier
                .width(42.dp)
                .fillMaxHeight(0.76f)
                .testTag("split_center_divider_rail")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp, horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Active Pane Indicator Pill (Left vs Right)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (activeSplitPane == SplitPdfPane.PRIMARY) "◀ 1" else "2 ▶",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.swapSplitPanes() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("split_swap_panes_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Swap Left and Right PDFs",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSplitPicker,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("split_pick_secondary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FindReplace,
                            contentDescription = "Change 2nd PDF",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.closeSplitPdfMode() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Exit Split View",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // RIGHT PANE: Secondary Document
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("split_pane_secondary")
        ) {
            when {
                secondaryDoc == null || secondaryFilePath == null -> {
                    FolioGlassySurface(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerticalSplit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Choose 2nd PDF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Button(onClick = onOpenSplitPicker) {
                                Text("Browse Library", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
                secondaryRequiresPasswordUnlock -> {
                    SecondaryPasswordGateCard(
                        title = secondaryDoc.title,
                        onUnlock = { pwd, removePerm ->
                            viewModel.unlockSecondaryDocumentWithPassword(pwd, removePerm)
                        },
                        onChangePdf = onOpenSplitPicker,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    SplitSinglePdfPane(
                        pane = SplitPdfPane.SECONDARY,
                        paneBadge = "2",
                        isFocused = activeSplitPane == SplitPdfPane.SECONDARY,
                        viewModel = viewModel,
                        doc = secondaryDoc,
                        filePath = secondaryFilePath,
                        pageIndex = secondaryPageIndex,
                        annotations = secondaryAnnotations,
                        positionedTextLines = secondaryPositionedTextLines,
                        activeTool = activeTool,
                        activePencilGrade = activePencilGrade,
                        activeColorArgb = activeColorArgb,
                        activeGradientId = activeGradientId,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        selectedAnnotationId = selectedAnnotationId,
                        settings = settings,
                        autoStraightHighlightEnabled = autoStraightHighlightEnabled,
                        autoShapeSnapEnabled = autoShapeSnapEnabled,
                        autoCleanHandwritingEnabled = autoCleanHandwritingEnabled,
                        rulerOverlayVisible = rulerOverlayVisible,
                        rulerAngleDeg = rulerAngleDeg,
                        geometryShape = geometryShape,
                        rulerUnit = rulerUnit,
                        rulerTransparency = rulerTransparency,
                        rulerScale = rulerScale,
                        onRulerAngleChange = onRulerAngleChange,
                        onRulerScaleChange = onRulerScaleChange,
                        onLongPressGeometryTool = onLongPressGeometryTool,
                        laserPointerEnabled = laserPointerEnabled,
                        selectedPdfRegionRect = if (activeSplitPane == SplitPdfPane.SECONDARY) selectedPdfRegionRect else null,
                        isTapToPasteArmed = isTapToPasteArmed,
                        onFocusPane = { viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY) },
                        onPageChange = { newIdx -> viewModel.setSecondaryPage(newIdx, playSound = true) },
                        onRequestTextOrStickyDialog = { tool, pt ->
                            viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY)
                            onRequestTextOrStickyDialog(tool, pt)
                        },
                        onTapTextLineToEdit = { line ->
                            viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY)
                            onTapTextLineToEdit(line, SplitPdfPane.SECONDARY)
                        },
                        onTapCustomTextEdit = { pt ->
                            viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY)
                            onTapCustomTextEdit(pt, SplitPdfPane.SECONDARY)
                        },
                        onPlaceStampAt = { pt ->
                            viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY)
                            onPlaceStampAt(pt, SplitPdfPane.SECONDARY)
                        },
                        onPlaceSignatureAt = { pt ->
                            viewModel.setActiveSplitPane(SplitPdfPane.SECONDARY)
                            onPlaceSignatureAt(pt, SplitPdfPane.SECONDARY)
                        },
                        onStageCenterTap = onStageCenterTap,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitSinglePdfPane(
    pane: SplitPdfPane,
    paneBadge: String,
    isFocused: Boolean,
    viewModel: FolioViewModel,
    doc: DocumentEntity,
    filePath: String,
    pageIndex: Int,
    annotations: List<AnnotationEntity>,
    positionedTextLines: List<PositionedTextLine>,
    activeTool: AnnotationToolType,
    activePencilGrade: PencilGrade = PencilGrade.B2,
    activeColorArgb: Int,
    activeGradientId: String? = null,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    selectedAnnotationId: Long?,
    settings: UserSettingsState,
    autoStraightHighlightEnabled: Boolean,
    autoShapeSnapEnabled: Boolean,
    autoCleanHandwritingEnabled: Boolean,
    rulerOverlayVisible: Boolean,
    rulerAngleDeg: Float,
    geometryShape: GeometryToolShape = GeometryToolShape.RULER,
    rulerUnit: RulerMeasureUnit = RulerMeasureUnit.CM,
    rulerTransparency: Float = 0.28f,
    rulerScale: Float = 1.0f,
    onRulerAngleChange: (Float) -> Unit = {},
    onRulerScaleChange: (Float) -> Unit = {},
    onLongPressGeometryTool: () -> Unit = {},
    laserPointerEnabled: Boolean,
    selectedPdfRegionRect: RectF?,
    isTapToPasteArmed: Boolean,
    onFocusPane: () -> Unit,
    onPageChange: (Int) -> Unit,
    onRequestTextOrStickyDialog: (AnnotationToolType, NormalizedPoint) -> Unit,
    onTapTextLineToEdit: (PositionedTextLine) -> Unit,
    onTapCustomTextEdit: (NormalizedPoint) -> Unit,
    onPlaceStampAt: (NormalizedPoint) -> Unit,
    onPlaceSignatureAt: (NormalizedPoint) -> Unit,
    onStageCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalPages = doc.pageCount.coerceAtLeast(1)
    val safePage = pageIndex.coerceIn(0, totalPages - 1)
    val isNotebookDoc = doc.category == DocumentCategory.NOTEBOOK.name
    val parsedPaperStyle = remember(doc.paperStyle, isNotebookDoc) {
        doc.paperStyle.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { NotebookPaperStyle.valueOf(raw) }.getOrNull()
        } ?: if (isNotebookDoc) NotebookPaperStyle.DOTTED_MATRIX else null
    }

    var zoomScale by remember(filePath) { mutableStateOf(1f) }
    var panOffset by remember(filePath) { mutableStateOf(Offset.Zero) }
    val pageBitmaps = remember(filePath) { mutableStateMapOf<Int, Bitmap>() }
    val pageAnnotations = remember(annotations, safePage) {
        annotations.filter { it.pageIndex == safePage }
    }

    LaunchedEffect(filePath, safePage, settings.pdfRenderQuality) {
        val offsets = intArrayOf(0, 1, -1)
        for (offset in offsets) {
            val target = safePage + offset
            if (target !in 0 until totalPages) continue
            val rendered = viewModel.pdfEngine.renderPage(
                filePath = filePath,
                pageIndex = target,
                targetWidthPx = settings.pdfRenderQuality.baseWidthPx,
                useCache = true
            )
            if (!rendered.isRecycled) {
                pageBitmaps[target] = rendered
            }
        }
    }

    val currentBmp = pageBitmaps[safePage] ?: viewModel.pdfEngine.getCachedPageSync(
        filePath = filePath,
        pageIndex = safePage,
        targetWidthPx = settings.pdfRenderQuality.baseWidthPx
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        animationSpec = tween(180),
        label = "splitPaneBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.dp else 1.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "splitPaneBorderWidth"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
    ) {
        PdfAnnotationCanvas(
            filePath = filePath,
            pageBitmap = currentBmp,
            pageIndex = safePage,
            documentId = doc.id,
            annotations = pageAnnotations,
            positionedTextLines = positionedTextLines,
            activeTool = activeTool,
            activePencilGrade = activePencilGrade,
            activeColorArgb = activeColorArgb,
            activeGradientId = activeGradientId,
            activeStrokeWidth = activeStrokeWidth,
            activeOpacity = activeOpacity,
            stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
            colorFilterMode = settings.readerFilterMode,
            zoomScale = zoomScale,
            panOffset = panOffset,
            onZoomPanChange = { s, p -> zoomScale = s; panOffset = p },
            selectedAnnotationId = if (isFocused) selectedAnnotationId else null,
            onSelectAnnotation = { annId ->
                onFocusPane()
                viewModel.selectAnnotation(annId)
            },
            onCommitAnnotation = { ann ->
                onFocusPane()
                viewModel.commitAnnotation(ann)
            },
            onUpdateAnnotation = { ann ->
                onFocusPane()
                viewModel.updateAnnotation(ann)
            },
            onUpdateAnnotationsBatch = { list ->
                onFocusPane()
                viewModel.updateAnnotationsBatch(list)
            },
            onEraseAnnotation = { id ->
                onFocusPane()
                viewModel.eraseAnnotation(id)
            },
            onPartialEraseBatch = { rem, frags ->
                onFocusPane()
                viewModel.applyPhysicalPartialEraseBatch(rem, frags)
            },
            onRequestTextOrStickyDialog = onRequestTextOrStickyDialog,
            onTapTextLineToEdit = onTapTextLineToEdit,
            onTapCustomTextEdit = onTapCustomTextEdit,
            onPlaceStampAt = onPlaceStampAt,
            onPlaceSignatureAt = onPlaceSignatureAt,
            onCenterTap = {
                onFocusPane()
                if (activeTool == AnnotationToolType.NONE) {
                    onStageCenterTap()
                }
            },
            pdfEngine = viewModel.pdfEngine,
            soundEngine = viewModel.soundEngine,
            autoStraightHighlight = autoStraightHighlightEnabled,
            autoShapeSnap = autoShapeSnapEnabled,
            autoCleanEnabled = autoCleanHandwritingEnabled,
            rulerOverlayVisible = if (isFocused) rulerOverlayVisible else false,
            rulerAngleDeg = rulerAngleDeg,
            geometryShape = geometryShape,
            rulerUnit = rulerUnit,
            rulerTransparency = rulerTransparency,
            rulerScale = rulerScale,
            onRulerAngleChange = onRulerAngleChange,
            onRulerScaleChange = onRulerScaleChange,
            onLongPressGeometryTool = onLongPressGeometryTool,
            laserPointerEnabled = if (isFocused) laserPointerEnabled else false,
            onCommitAutoCleanStroke = { ann, pts ->
                onFocusPane()
                viewModel.submitAutoCleanStroke(ann, pts)
            },
            isDoublePageSpread = false,
            isInfiniteCanvas = isNotebookDoc,
            notebookPaperStyle = parsedPaperStyle,
            onTurnNextPage = {
                onFocusPane()
                if (safePage + 1 < totalPages) onPageChange(safePage + 1)
            },
            onTurnPrevPage = {
                onFocusPane()
                if (safePage > 0) onPageChange(safePage - 1)
            },
            canTurnNext = safePage + 1 < totalPages,
            canTurnPrev = safePage > 0,
            animatePageTurnCurl = true,
            selectedRegionRectNorm = if (isFocused) selectedPdfRegionRect else null,
            onSelectedRegionChange = { rect, ids ->
                onFocusPane()
                viewModel.updateSelectedPdfRegion(rect, ids)
            },
            onMultiSelectionChanged = { list ->
                onFocusPane()
                viewModel.updateMultiSelection(list)
            },
            isTapToPasteArmed = isTapToPasteArmed,
            onPasteAtNormPoint = { pt ->
                onFocusPane()
                viewModel.pasteClipboardItemOnPage(
                    targetCenterNorm = pt,
                    targetPageOverride = safePage
                )
            },
            onPaneInteracted = onFocusPane
        )

        // Compact Top Frosted Glassy Header Pill for this Split Pane (Focus + Page Steppers)
        FolioGlassySurface(
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 6.dp,
            accentHighlighted = isFocused,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clickable { onFocusPane() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = paneBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp)
                )
                IconButton(
                    onClick = {
                        onFocusPane()
                        if (safePage > 0) onPageChange(safePage - 1)
                    },
                    enabled = safePage > 0,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowLeft,
                        contentDescription = "Previous page in pane $paneBadge",
                        tint = if (safePage > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "${safePage + 1}/$totalPages",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
                IconButton(
                    onClick = {
                        onFocusPane()
                        if (safePage + 1 < totalPages) onPageChange(safePage + 1)
                    },
                    enabled = safePage + 1 < totalPages,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = "Next page in pane $paneBadge",
                        tint = if (safePage + 1 < totalPages) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryPasswordGateCard(
    title: String,
    onUnlock: (String, Boolean) -> Unit,
    onChangePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pwd by remember { mutableStateOf("") }
    var removePermanently by remember { mutableStateOf(false) }

    FolioGlassySurface(shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 280.dp)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedTextField(
                value = pwd,
                onValueChange = { pwd = it },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = removePermanently, onCheckedChange = { removePermanently = it })
                Text("Remove lock", style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onChangePdf) { Text("Other PDF") }
                Button(onClick = { onUnlock(pwd, removePermanently) }, enabled = pwd.isNotBlank()) {
                    Text("Unlock")
                }
            }
        }
    }
}

@Composable
fun SplitPdfPickerDialog(
    allDocuments: List<DocumentEntity>,
    primaryDocumentId: Long,
    secondaryDocumentId: Long?,
    onSelectDocument: (DocumentEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(allDocuments, query, primaryDocumentId) {
        val clean = query.trim()
        allDocuments
            .filter { clean.isBlank() || it.title.contains(clean, ignoreCase = true) }
            .sortedWith(
                compareByDescending<DocumentEntity> { it.id != primaryDocumentId }
                    .thenByDescending { it.lastOpenedAt }
            )
    }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Open Side-by-Side PDF",
        subtitle = "Pick a 2nd PDF to auto-rotate Landscape",
        icon = Icons.Default.VerticalSplit,
        scrollable = false,
        footer = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Filter PDFs…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("split_picker_search_input")
        )
        LazyColumn(
            modifier = Modifier.height(280.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(filtered, key = { it.id }) { doc ->
                val isPrimary = doc.id == primaryDocumentId
                val isSecondary = doc.id == secondaryDocumentId
                Surface(
                    onClick = {
                        onSelectDocument(doc)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isSecondary -> MaterialTheme.colorScheme.primaryContainer
                        isPrimary -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("split_picker_doc_${doc.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = if (isSecondary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.pageCount}p • ${FolioViewModel.formatBytes(doc.fileSizeBytes)}" +
                                    if (isPrimary) " • Left" else if (isSecondary) " • Right" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (isSecondary) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Currently Open on Right",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
