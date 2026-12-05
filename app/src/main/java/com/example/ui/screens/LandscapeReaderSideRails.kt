package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AnnotationToolType
import com.example.core.database.InkGradientPreset
import com.example.core.database.PencilGrade
import com.example.editor.AutoCleanLanguageMode
import com.example.ui.theme.rememberSilkyFlingBehavior
import kotlin.math.abs

/**
 * Landscape-ONLY Vertical Reader Navigation & Controls Rail on a frosted Glassy Plate.
 * Replaces TopBar & BottomBar in Landscape Reading Tab so the PDF canvas gets 100% full vertical height!
 */
@Composable
fun LandscapeReaderNavRail(
    onRightSide: Boolean,
    currentPageIndex: Int,
    totalPages: Int,
    zoomScale: Float,
    activeTool: AnnotationToolType,
    isEditorDockExpanded: Boolean,
    isBookmarked: Boolean,
    landscapeTwoPageSpread: Boolean,
    hasAnnotations: Boolean,
    onBack: () -> Unit,
    onToggleEditorDock: () -> Unit,
    onGoToPage: () -> Unit,
    onToggleSpreadOrExitEdit: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomResetToggle: () -> Unit,
    onZoomOut: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSearch: () -> Unit,
    onToc: () -> Unit,
    onDisplaySettings: () -> Unit,
    onRotateScreen: () -> Unit,
    onSave: () -> Unit,
    onMoreTools: () -> Unit,
    onSwapSides: () -> Unit,
    isSplitPdfMode: Boolean = false,
    onToggleSplitPdf: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
    val railShape = if (onRightSide) {
        RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
    } else {
        RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
    }

    FolioGlassySurface(
        shape = railShape,
        shadowElevation = 12.dp,
        accentHighlighted = isEditorDockExpanded || isSplitPdfMode,
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
            .padding(vertical = 4.dp)
            .width(58.dp)
            .testTag("landscape_reader_nav_rail")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 7.dp, horizontal = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Back
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).testTag("reader_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Prominent Edit Studio Toggle (opens/closes Pen/Pencil/Color Side Rail)
            val editScale by rememberSpringSelectionScale(isEditorDockExpanded, 1.06f)
            FolioGlassyPillButton(
                onClick = onToggleEditorDock,
                selected = isEditorDockExpanded,
                shape = RoundedCornerShape(13.dp),
                unselectedColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                unselectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer { scaleX = editScale; scaleY = editScale }
                    .testTag("toggle_editor_dock_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isEditorDockExpanded) Icons.Default.Close else Icons.Default.Edit,
                        contentDescription = "Edit & Annotate",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Dual-PDF Side-by-Side Split View Toggle
            val splitScale by rememberSpringSelectionScale(isSplitPdfMode, 1.06f)
            FolioGlassyPillButton(
                onClick = onToggleSplitPdf,
                selected = isSplitPdfMode,
                shape = RoundedCornerShape(12.dp),
                selectedColor = MaterialTheme.colorScheme.tertiary,
                selectedContentColor = MaterialTheme.colorScheme.onTertiary,
                unselectedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
                unselectedContentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(38.dp)
                    .graphicsLayer { scaleX = splitScale; scaleY = splitScale }
                    .testTag("landscape_split_pdf_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.VerticalSplit,
                        contentDescription = if (isSplitPdfMode) "Manage Split PDF" else "Open 2nd PDF Split",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Page Number Pill (opens Go To Page)
            Surface(
                onClick = onGoToPage,
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().testTag("go_to_page_pill")
            ) {
                Text(
                    text = "${currentPageIndex + 1}/$totalPages",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp)
                )
            }

            // Landscape 2P / 1P / Edit Mode Toggle
            Surface(
                onClick = onToggleSpreadOrExitEdit,
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.80f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth().testTag("landscape_page_mode_pill")
            ) {
                Text(
                    text = when {
                        activeTool != AnnotationToolType.NONE -> "Edit"
                        isSplitPdfMode -> "Split"
                        landscapeTwoPageSpread -> "2P"
                        else -> "1P"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            // Compact Zoom Controls (+ / % / -)
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.size(34.dp).testTag("zoom_in_button")
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }
            Surface(
                onClick = onZoomResetToggle,
                shape = RoundedCornerShape(7.dp),
                color = if (zoomScale > 1.05f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (zoomScale > 1.05f) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().testTag("zoom_reset_pill")
            ) {
                Text(
                    text = "${(zoomScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            IconButton(
                onClick = onZoomOut,
                enabled = zoomScale > 1.02f,
                modifier = Modifier.size(34.dp).testTag("zoom_out_button")
            ) {
                Icon(
                    Icons.Default.ZoomOut,
                    contentDescription = "Zoom out",
                    tint = if (zoomScale > 1.02f) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            // Reader Tabs & Utilities (Bookmark, Search, TOC, Display, Rotate, Save, More, Swap Left/Right)
            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(36.dp).testTag("toggle_bookmark_button")
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onSearch,
                modifier = Modifier.size(36.dp).testTag("reader_search_button")
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search in PDF", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onToc,
                modifier = Modifier.size(36.dp).testTag("reader_toc_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "TOC & Bookmarks", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onDisplaySettings,
                modifier = Modifier.size(36.dp).testTag("reader_display_settings_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = "Display Settings", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onRotateScreen,
                modifier = Modifier.size(36.dp).testTag("orientation_lock_button")
            ) {
                Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate screen", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onSave,
                enabled = hasAnnotations,
                modifier = Modifier.size(36.dp).testTag("bottom_save_copy_button")
            ) {
                Icon(
                    Icons.Default.Save,
                    contentDescription = "Save Copy",
                    tint = if (hasAnnotations) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onMoreTools,
                modifier = Modifier.size(36.dp).testTag("reader_more_tools_button")
            ) {
                Icon(Icons.Default.MoreVert, contentDescription = "Pro Tools", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            }

            // 1-Tap Swap Side Rail (Left <-> Right)
            IconButton(
                onClick = onSwapSides,
                modifier = Modifier.size(36.dp).testTag("landscape_swap_rails_button")
            ) {
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = "Swap Left/Right Side Panels",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/**
 * Landscape-ONLY Vertical Pen, Pencil, Highlighter, Color & Pro Pad Side Rail.
 * Docks cleanly on the Right (or Left when swapped!) with zero top/bottom obstruction.
 */
@Composable
fun LandscapeAnnotationSideRail(
    onRightSide: Boolean,
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    showStrokeSliders: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isNotebook: Boolean,
    hasAnnotations: Boolean,
    autoCleanEnabled: Boolean,
    autoCleanLanguage: AutoCleanLanguageMode,
    autoStraightHighlight: Boolean,
    onSelectTool: (AnnotationToolType) -> Unit,
    onToggleAutoClean: () -> Unit,
    onToggleAutoStraightHighlight: () -> Unit,
    onOpenProPadSheet: () -> Unit,
    onOpenPageLinesPicker: () -> Unit,
    onOpenStampConfig: () -> Unit,
    onOpenSignaturePad: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onStrokeWidthChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleStrokeSliders: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddNotebookPage: () -> Unit,
    onFlatten: () -> Unit,
    onSwapSides: () -> Unit,
    hasActiveClipboard: Boolean = false,
    onPasteClipboard: () -> Unit = {},
    onHideToolsKeepSelection: () -> Unit = {},
    activePencilGrade: PencilGrade = PencilGrade.B2,
    onSelectPencilGrade: (PencilGrade) -> Unit = {},
    onLongPressTool: (AnnotationToolType) -> Unit = {},
    activeGradientId: String? = null,
    onSelectGradient: (String?) -> Unit = {},
    rulerOverlayVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeGradientPreset = remember(activeGradientId) { InkGradientPreset.fromId(activeGradientId) }
    val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
    val railShape = if (onRightSide) {
        RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
    } else {
        RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
    }

    val tools = listOf(
        Triple(AnnotationToolType.NONE, "Read", Icons.Default.AutoStories),
        Triple(AnnotationToolType.SELECT, "Grab", Icons.Default.OpenWith),
        Triple(AnnotationToolType.PENCIL, "Pencil", Icons.Default.Edit),
        Triple(AnnotationToolType.PEN, "Pen", Icons.Default.Create),
        Triple(AnnotationToolType.HIGHLIGHTER, "Glow", Icons.Default.Highlight),
        Triple(AnnotationToolType.ERASER, "Erase", Icons.Default.CleaningServices),
        Triple(AnnotationToolType.PINPOINT_PEN, "Pin", Icons.Default.Create),
        Triple(AnnotationToolType.BALLPOINT_PEN, "Ball", Icons.Default.Create),
        Triple(AnnotationToolType.GEL_PEN, "Gel", Icons.Default.Create),
        Triple(AnnotationToolType.ROLLERBALL_PEN, "Roller", Icons.Default.Create),
        Triple(AnnotationToolType.FOUNTAIN_PEN, "Quill", Icons.Default.Create),
        Triple(AnnotationToolType.BRUSH_PEN, "Brush", Icons.Default.Brush),
        Triple(AnnotationToolType.MARKER, "Mark", Icons.Default.Brush),
        Triple(AnnotationToolType.TEXT_EDIT, "Type", Icons.Default.Spellcheck),
        Triple(AnnotationToolType.STAMP, "Stamp", Icons.Default.Approval),
        Triple(AnnotationToolType.SIGNATURE, "Sign", Icons.Default.Draw),
        Triple(AnnotationToolType.UNDERLINE, "Rule", Icons.Default.FormatUnderlined),
        Triple(AnnotationToolType.LINE, "Line", Icons.Default.HorizontalRule),
        Triple(AnnotationToolType.ARROW, "Arrow", Icons.AutoMirrored.Filled.TrendingFlat),
        Triple(AnnotationToolType.RECTANGLE, "Box", Icons.Default.CropSquare),
        Triple(AnnotationToolType.CIRCLE, "Oval", Icons.Default.PanoramaFishEye),
        Triple(AnnotationToolType.TEXT, "Text", Icons.Default.TextFields),
        Triple(AnnotationToolType.STICKY_NOTE, "Note", Icons.Default.StickyNote2)
    )

    // 2-Stage Landscape Gesture:
    // 1st outward/down swipe -> hides Style popover (showStrokeSliders = false)
    // 2nd outward/down swipe -> hides Tools side rail while keeping activeTool selected!
    fun performTwoStageLandscapeCollapse() {
        if (showStrokeSliders) {
            onToggleStrokeSliders()
        } else {
            onHideToolsKeepSelection()
        }
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
            .padding(vertical = 4.dp)
            .pointerInput(showStrokeSliders, onRightSide, activeTool) {
                val thresholdPx = 28.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startX = down.position.x
                    val startY = down.position.y
                    var handled = false
                    while (!handled) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = event.changes.firstOrNull() ?: break
                        if (!ch.pressed) break
                        val dx = ch.position.x - startX
                        val dy = ch.position.y - startY
                        val outwardDx = if (onRightSide) dx else -dx
                        // Outward swipe toward screen edge hides Style first, then hides Tools rail keeping tool active
                        if (outwardDx > thresholdPx && abs(dx) > abs(dy) * 1.15f) {
                            handled = true
                            ch.consume()
                            performTwoStageLandscapeCollapse()
                        } else if (outwardDx < -thresholdPx && abs(dx) > abs(dy) * 1.25f) {
                            // Inward swipe opens Style popover when a tool is active
                            if (!showStrokeSliders && activeTool != AnnotationToolType.NONE) {
                                handled = true
                                ch.consume()
                                onToggleStrokeSliders()
                            }
                        }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Optional Compact Size & Opacity Popover sits cleanly beside the side rail (inner side!)
        val sliderPopover: @Composable () -> Unit = {
            AnimatedVisibility(
                visible = showStrokeSliders,
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.92f, animationSpec = tween(160)),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f, animationSpec = tween(120))
            ) {
                val transparencyPct = ((1f - activeOpacity.coerceIn(0.01f, 1.0f)) * 100f).toInt().coerceIn(0, 99)
                FolioGlassySurface(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 12.dp,
                    accentHighlighted = true,
                    modifier = Modifier
                        .width(216.dp)
                        .pointerInput(showStrokeSliders, onRightSide) {
                            val thresholdPx = 24.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val startX = down.position.x
                                val startY = down.position.y
                                var handled = false
                                while (!handled) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val dx = ch.position.x - startX
                                    val dy = ch.position.y - startY
                                    // Swipe down on the Style popover hides the Style section
                                    if (dy > thresholdPx && abs(dy) > abs(dx) * 1.15f) {
                                        handled = true
                                        ch.consume()
                                        onToggleStrokeSliders()
                                    }
                                }
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Top Drag Handle Pill on Style Popover (Swipe down or tap to hide Style section)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleStrokeSliders() }
                                .padding(bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(3.5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            )
                        }
                        val isEraser = activeTool == AnnotationToolType.ERASER
                        val maxStrokeVal = if (isEraser) 72f else 36f
                        val eraserPct = ((activeStrokeWidth / 36f) * 100f).toInt().coerceIn(5, 200)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEraser) "Rubber Size" else "Size / Density",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = if (isEraser) "$eraserPct%" else "${activeStrokeWidth.toInt()}pt",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = activeStrokeWidth.coerceIn(1.5f, maxStrokeVal),
                            onValueChange = onStrokeWidthChange,
                            valueRange = 1.5f..maxStrokeVal
                        )
                        if (activeTool != AnnotationToolType.ERASER) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Transparency",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "$transparencyPct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = (1f - activeOpacity).coerceIn(0f, 0.99f),
                                onValueChange = { transp ->
                                    onOpacityChange((1f - transp).coerceIn(0.01f, 1.0f))
                                },
                                valueRange = 0f..0.99f
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(0, 10, 40, 75, 95).forEach { pct ->
                                    val selected = kotlin.math.abs(transparencyPct - pct) <= 3
                                    Surface(
                                        onClick = { onOpacityChange((1f - pct / 100f).coerceIn(0.01f, 1.0f)) },
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (activeTool == AnnotationToolType.PENCIL) {
                            Text(
                                text = "Lead Density (${activePencilGrade.displayName})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                            PencilGrade.entries.chunked(4).forEach { rowGrades ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    rowGrades.forEach { grade ->
                                        val gSel = grade == activePencilGrade
                                        Surface(
                                            onClick = { onSelectPencilGrade(grade) },
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (gSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (gSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = grade.code,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (onRightSide) sliderPopover()

        FolioGlassySurface(
            shape = railShape,
            shadowElevation = 14.dp,
            accentHighlighted = activeTool != AnnotationToolType.NONE,
            modifier = Modifier
                .fillMaxHeight()
                .width(114.dp)
                .testTag("landscape_annotation_side_rail")
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                // Column 1: Vertical Scrollable Tools -> Note -> Clean & Pro at the END!
                LazyColumn(
                    modifier = Modifier
                        .weight(1.16f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 7.dp, horizontal = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    flingBehavior = rememberSilkyFlingBehavior()
                ) {
                    items(tools, key = { it.first.name }) { (tool, label, icon) ->
                        val selected = activeTool == tool
                        val scale by rememberSpringSelectionScale(selected, 1.05f)
                        val displayLabel = if (tool == AnnotationToolType.PENCIL && selected) {
                            activePencilGrade.code
                        } else {
                            label
                        }
                        if (tool == AnnotationToolType.ERASER) {
                            var eraserBalloonActive by remember { mutableStateOf(false) }
                            var eraserBalloonWidth by remember { mutableFloatStateOf(activeStrokeWidth) }
                            val pillShape = RoundedCornerShape(11.dp)
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                                animationSpec = tween(160),
                                label = "landscapeEraserBg"
                            )
                            val pillFg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(160),
                                label = "landscapeEraserFg"
                            )
                            Box(modifier = Modifier.fillMaxWidth()) {
                                EraserBalloonSizePopup(
                                    visible = eraserBalloonActive,
                                    widthPt = eraserBalloonWidth,
                                    offset = IntOffset(if (onRightSide) -185 else 185, -20)
                                )
                                Surface(
                                    shape = pillShape,
                                    color = pillBg,
                                    contentColor = pillFg,
                                    shadowElevation = if (selected) 5.dp else 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { scaleX = scale; scaleY = scale }
                                        .border(
                                            width = if (selected) 1.dp else 0.6.dp,
                                            color = if (selected) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                            shape = pillShape
                                        )
                                        .clip(pillShape)
                                        .eraserBalloonHoldGesture(
                                            currentWidthProvider = { activeStrokeWidth },
                                            onTap = { onSelectTool(tool) },
                                            onBalloonStart = {
                                                if (activeTool != AnnotationToolType.ERASER) {
                                                    onSelectTool(AnnotationToolType.ERASER)
                                                }
                                            },
                                            onBalloonWidthChanged = { onStrokeWidthChange(it) },
                                            onBalloonActiveChanged = { active, w ->
                                                eraserBalloonActive = active
                                                eraserBalloonWidth = w
                                            }
                                        )
                                        .testTag("editor_tool_${tool.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = displayLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        } else {
                            FolioGlassyPillButton(
                                onClick = { onSelectTool(tool) },
                                onLongClick = { onLongPressTool(tool) },
                                selected = selected,
                                shape = RoundedCornerShape(11.dp),
                                unselectedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .testTag("editor_tool_${tool.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = displayLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Ruler & Geometry Box controls in landscape pen tray
                    item(key = "pen_tray_ruler") {
                        FolioGlassyPillButton(
                            onClick = onToggleRuler,
                            onLongClick = onOpenGeometryBox,
                            selected = rulerOverlayVisible,
                            shape = RoundedCornerShape(11.dp),
                            unselectedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("landscape_ruler_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Straighten,
                                    contentDescription = "Ruler",
                                    tint = if (rulerOverlayVisible) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Ruler",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    item(key = "pen_tray_geometry_box") {
                        Surface(
                            onClick = onOpenGeometryBox,
                            shape = RoundedCornerShape(11.dp),
                            color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("landscape_geometry_box_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Architecture,
                                    contentDescription = "Geometry Box",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "GeoBox",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Auto-Clean BN+EN Toggle AFTER Note at end of pen tray
                    item(key = "pen_tray_clean") {
                        Surface(
                            onClick = onToggleAutoClean,
                            shape = RoundedCornerShape(11.dp),
                            color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            contentColor = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_autoclean_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "Auto-Clean",
                                    tint = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (autoCleanEnabled) autoCleanLanguage.shortLabel else "Clean",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Pro Pad Studio AFTER Clean at end of pen tray
                    item(key = "pen_tray_pro") {
                        Surface(
                            onClick = onOpenProPadSheet,
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_pro_pad_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoFixHigh,
                                    contentDescription = "Pro Pad",
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Pro",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                VerticalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                // Column 2: Contextual Chip + 16-Color Vertical Palette + Tune/Undo/Redo/Save
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {

                    // Contextual Quick Chip (Auto-Straight for Highlight, Lines/Stamp/Sign)
                    if (activeTool == AnnotationToolType.HIGHLIGHTER || activeTool == AnnotationToolType.UNDERLINE) {
                        Surface(
                            onClick = onToggleAutoStraightHighlight,
                            shape = RoundedCornerShape(8.dp),
                            color = if (autoStraightHighlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (autoStraightHighlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().testTag("editor_autostraight_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Straighten, contentDescription = "Auto-Straight", modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (autoStraightHighlight) "Str ON" else "Free",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else if (activeTool == AnnotationToolType.TEXT_EDIT) {
                        Surface(
                            onClick = onOpenPageLinesPicker,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("pick_page_lines_button")
                        ) {
                            Text(
                                text = "Lines",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    } else if (activeTool == AnnotationToolType.STAMP) {
                        Surface(
                            onClick = onOpenStampConfig,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pick",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    } else if (activeTool == AnnotationToolType.SIGNATURE) {
                        Surface(
                            onClick = onOpenSignaturePad,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pad",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    } else if (activeTool == AnnotationToolType.PENCIL) {
                        val allGrades = PencilGrade.entries
                        val nextGrade = allGrades[(allGrades.indexOf(activePencilGrade) + 1) % allGrades.size]
                        Surface(
                            onClick = { onSelectPencilGrade(nextGrade) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("landscape_pencil_grade_cycle")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Lead",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = activePencilGrade.code,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else if (activeTool == AnnotationToolType.SELECT || hasActiveClipboard) {
                        Surface(
                            onClick = onPasteClipboard,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("landscape_paste_clip_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste", modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Paste",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Scrollable 16-Color Vertical Swatches inside a Frosted Inner Glass Tray
                    FolioGlassySurface(
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 2.dp,
                        borderWidth = 0.8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxHeight().fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(vertical = 6.dp),
                            flingBehavior = rememberSilkyFlingBehavior()
                        ) {
                            items(InkGradientPreset.entries, key = { "grad_${it.name}" }) { preset ->
                                val isGradSel = activeGradientPreset == preset
                                val gradScale by rememberSpringSelectionScale(isGradSel, 1.18f)
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { scaleX = gradScale; scaleY = gradScale }
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(preset.colorsArgb.map { Color(it) }))
                                        .border(
                                            width = if (isGradSel) 2.5.dp else 1.2.dp,
                                            color = if (isGradSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onSelectGradient(if (isGradSel) null else preset.name)
                                        }
                                        .testTag("landscape_gradient_${preset.name.lowercase()}")
                                )
                            }
                            items(PRO_ANNOTATION_PALETTE, key = { it.toArgb() }) { color ->
                                val argb = color.toArgb()
                                val isSelected = activeGradientPreset == null && activeColorArgb == argb
                                val swatchScale by rememberSpringSelectionScale(isSelected, 1.18f)
                                val borderCol by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                                    animationSpec = tween(150),
                                    label = "landscapeSwatchBorder"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { scaleX = swatchScale; scaleY = swatchScale }
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = borderCol,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onSelectGradient(null)
                                            onSelectColor(argb)
                                        }
                                )
                            }
                        }
                    }

                    // Bottom Compact Controls: Size/Opacity Tune, Undo, Redo, Add Page, Save, Swap Side
                    IconButton(
                        onClick = onToggleStrokeSliders,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = "Size & Opacity",
                            tint = if (showStrokeSliders) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.size(26.dp).testTag("editor_undo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.size(26.dp).testTag("editor_redo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    if (isNotebook) {
                        IconButton(onClick = onAddNotebookPage, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Add Page", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        }
                    }
                    Surface(
                        onClick = { if (hasAnnotations) onFlatten() },
                        shape = RoundedCornerShape(9.dp),
                        color = if (hasAnnotations) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (hasAnnotations) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("editor_flatten_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Save Copy",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onSwapSides,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.SwapHoriz,
                                contentDescription = "Swap Side",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { performTwoStageLandscapeCollapse() },
                            modifier = Modifier.size(24.dp).testTag("landscape_hide_tools_keep_tool_button")
                        ) {
                            Icon(
                                imageVector = if (showStrokeSliders) {
                                    Icons.Default.KeyboardArrowDown
                                } else if (onRightSide) {
                                    Icons.Default.KeyboardArrowRight
                                } else {
                                    Icons.Default.KeyboardArrowLeft
                                },
                                contentDescription = "Hide Style or Tools",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!onRightSide) sliderPopover()
    }
}
