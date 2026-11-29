package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AnnotationToolType
import com.example.editor.AutoCleanLanguageMode
import com.example.ui.theme.rememberSilkyFlingBehavior

/**
 * Landscape-ONLY Vertical Reader Navigation & Controls Rail.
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
    modifier: Modifier = Modifier
) {
    val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
    val railShape = if (onRightSide) {
        RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    }

    Surface(
        shape = railShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
            .padding(vertical = 4.dp)
            .width(56.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), railShape)
            .testTag("landscape_reader_nav_rail")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
            Surface(
                onClick = onToggleEditorDock,
                shape = RoundedCornerShape(12.dp),
                color = if (isEditorDockExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isEditorDockExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(40.dp).testTag("toggle_editor_dock_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isEditorDockExpanded) Icons.Default.Close else Icons.Default.Edit,
                        contentDescription = "Edit & Annotate",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Page Number Pill (opens Go To Page)
            Surface(
                onClick = onGoToPage,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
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
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth().testTag("landscape_page_mode_pill")
            ) {
                Text(
                    text = when {
                        activeTool != AnnotationToolType.NONE -> "Edit"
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
    modifier: Modifier = Modifier
) {
    val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
    val railShape = if (onRightSide) {
        RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    }

    val tools = listOf(
        Triple(AnnotationToolType.NONE, "Read", Icons.Default.AutoStories),
        Triple(AnnotationToolType.PEN, "Pen", Icons.Default.Create),
        Triple(AnnotationToolType.PENCIL, "Pencil", Icons.Default.Edit),
        Triple(AnnotationToolType.HIGHLIGHTER, "Highlt", Icons.Default.Highlight),
        Triple(AnnotationToolType.MARKER, "Mark", Icons.Default.Brush),
        Triple(AnnotationToolType.ERASER, "Erase", Icons.Default.CleaningServices),
        Triple(AnnotationToolType.TEXT_EDIT, "Text", Icons.Default.Spellcheck),
        Triple(AnnotationToolType.STAMP, "Stamp", Icons.Default.Approval),
        Triple(AnnotationToolType.SIGNATURE, "Sign", Icons.Default.Draw),
        Triple(AnnotationToolType.UNDERLINE, "Line_", Icons.Default.FormatUnderlined),
        Triple(AnnotationToolType.LINE, "Line", Icons.Default.HorizontalRule),
        Triple(AnnotationToolType.ARROW, "Arrow", Icons.AutoMirrored.Filled.TrendingFlat),
        Triple(AnnotationToolType.RECTANGLE, "Box", Icons.Default.CropSquare),
        Triple(AnnotationToolType.CIRCLE, "Oval", Icons.Default.PanoramaFishEye),
        Triple(AnnotationToolType.TEXT, "T-Box", Icons.Default.TextFields),
        Triple(AnnotationToolType.STICKY_NOTE, "Note", Icons.Default.StickyNote2),
        Triple(AnnotationToolType.SELECT, "Move", Icons.Default.OpenWith)
    )

    Row(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Optional Compact Size & Opacity Popover sits cleanly beside the side rail (inner side!)
        val sliderPopover: @Composable () -> Unit = {
            AnimatedVisibility(
                visible = showStrokeSliders,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(120))
            ) {
                val transparencyPct = ((1f - activeOpacity.coerceIn(0.01f, 1.0f)) * 100f).toInt().coerceIn(0, 99)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .width(214.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeTool == AnnotationToolType.ERASER) "Rubber Size" else "Size / Density",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${activeStrokeWidth.toInt()}pt",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = activeStrokeWidth.coerceIn(1.5f, 36f),
                            onValueChange = onStrokeWidthChange,
                            valueRange = 1.5f..36f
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
                                listOf(0, 40, 75, 95).forEach { pct ->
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
                    }
                }
            }
        }

        if (onRightSide) sliderPopover()

        Surface(
            shape = railShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxHeight()
                .width(108.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), railShape)
                .testTag("landscape_annotation_side_rail")
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                // Column 1: Vertical Scrollable Pen / Pencil / Highlight / Marker / Shape Tools
                LazyColumn(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    flingBehavior = rememberSilkyFlingBehavior()
                ) {
                    items(tools) { (tool, label, icon) ->
                        val selected = activeTool == tool
                        Surface(
                            onClick = { onSelectTool(tool) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_tool_${tool.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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

                // Column 2: Pro Actions + 16-Color Vertical Palette + Undo/Redo/Save
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Auto-Clean BN+EN Toggle
                    Surface(
                        onClick = onToggleAutoClean,
                        shape = RoundedCornerShape(9.dp),
                        color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().testTag("editor_autoclean_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Auto-Clean",
                                tint = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (autoCleanEnabled) autoCleanLanguage.shortLabel else "Clean",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Pro Pad Studio (iPad + Samsung Tools)
                    Surface(
                        onClick = onOpenProPadSheet,
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("editor_pro_pad_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.AutoFixHigh,
                                contentDescription = "Pro Pad",
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Pro",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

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
                    }

                    // Scrollable 16-Color Vertical Swatches (Graphite Ash, Inks, Highlighters)
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        contentPadding = PaddingValues(vertical = 3.dp)
                    ) {
                        items(PRO_ANNOTATION_PALETTE) { color ->
                            val argb = color.toArgb()
                            val isSelected = activeColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.5f),
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(argb) }
                            )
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
                    IconButton(
                        onClick = onSwapSides,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = "Swap Side",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (!onRightSide) sliderPopover()
    }
}
