package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AnnotationToolType
import com.example.core.database.InkGradientPreset
import com.example.core.database.PencilGrade
import com.example.editor.AutoCleanLanguageMode
import com.example.editor.GeometryToolShape
import com.example.editor.MathNotesEvaluator
import com.example.editor.RulerMeasureUnit
import kotlin.math.roundToInt
import com.example.ui.theme.AnnotationAmberGold
import com.example.ui.theme.AnnotationCharcoal
import com.example.ui.theme.AnnotationCobalt
import com.example.ui.theme.AnnotationCoralRose
import com.example.ui.theme.AnnotationCrimson
import com.example.ui.theme.AnnotationEmerald
import com.example.ui.theme.AnnotationGraphiteAsh
import com.example.ui.theme.AnnotationHotMagenta
import com.example.ui.theme.AnnotationLimeNeon
import com.example.ui.theme.AnnotationMidnightNavy
import com.example.ui.theme.AnnotationMintAqua
import com.example.ui.theme.AnnotationOrange
import com.example.ui.theme.AnnotationSkyCyan
import com.example.ui.theme.AnnotationViolet
import com.example.ui.theme.AnnotationWhite
import com.example.ui.theme.AnnotationYellow
import com.example.ui.theme.rememberSilkyFlingBehavior

/**
 * Rich 16-color pro palette featuring Authentic Physical Graphite Ash for Pencil,
 * crystal-clear highlighter neons, executive inks, and white chalk.
 */
val PRO_ANNOTATION_PALETTE: List<Color> = listOf(
    AnnotationGraphiteAsh,
    AnnotationCharcoal,
    AnnotationMidnightNavy,
    AnnotationCobalt,
    AnnotationSkyCyan,
    AnnotationMintAqua,
    AnnotationEmerald,
    AnnotationLimeNeon,
    AnnotationYellow,
    AnnotationAmberGold,
    AnnotationOrange,
    AnnotationCoralRose,
    AnnotationCrimson,
    AnnotationHotMagenta,
    AnnotationViolet,
    AnnotationWhite
)

/**
 * Collapsible Floating Full-Screen Edit Capsule:
 * Lets the user draw with Pen, Graphite Ash Pencil, Transparent Highlighter, Marker, Eraser,
 * Auto-Clean, Ruler, Colors, and Undo/Redo DIRECTLY while inside 4-Second Full-Screen Lock mode!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullScreenFloatingEditDock(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeGradientId: String? = null,
    activeStrokeWidth: Float = 4.5f,
    activeOpacity: Float = 1.0f,
    autoCleanEnabled: Boolean,
    autoStraightHighlight: Boolean,
    rulerOverlayVisible: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (AnnotationToolType) -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectGradient: (String?) -> Unit = {},
    onStrokeWidthChange: (Float) -> Unit = {},
    onOpacityChange: (Float) -> Unit = {},
    onToggleAutoClean: () -> Unit,
    onToggleAutoStraight: () -> Unit,
    onToggleRuler: () -> Unit,
    onOpenGeometryEditor: () -> Unit = {},
    onOpenProPadSheet: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExitFullScreen: () -> Unit,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    onRightSide: Boolean = true,
    onSwapSide: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    var showSliders by remember { mutableStateOf(false) }
    val transparencyPct = ((1f - activeOpacity.coerceIn(0.01f, 1.0f)) * 100f).toInt().coerceIn(0, 99)
    val activeGradientPreset = remember(activeGradientId) { InkGradientPreset.fromId(activeGradientId) }

    // 1st click on a tool button selects it; 2nd click on the already-selected tool button toggles Style section!
    fun handleFullScreenToolClick(tool: AnnotationToolType) {
        if (tool == AnnotationToolType.NONE) {
            onSelectTool(AnnotationToolType.NONE)
            showSliders = false
        } else if (activeTool == tool) {
            showSliders = !showSliders
        } else {
            onSelectTool(tool)
            showSliders = false
        }
    }

    val quickTools: List<Triple<AnnotationToolType, String, ImageVector>> = listOf(
        Triple(AnnotationToolType.NONE, "Read", Icons.Default.AutoStories),
        Triple(AnnotationToolType.SELECT, "Grab", Icons.Default.OpenWith),
        Triple(AnnotationToolType.PENCIL, "Pencil", Icons.Default.Edit),
        Triple(AnnotationToolType.PINPOINT_PEN, "Pin", Icons.Default.Create),
        Triple(AnnotationToolType.BALLPOINT_PEN, "Ball", Icons.Default.Create),
        Triple(AnnotationToolType.GEL_PEN, "Gel", Icons.Default.Create),
        Triple(AnnotationToolType.ROLLERBALL_PEN, "Roller", Icons.Default.Create),
        Triple(AnnotationToolType.PEN, "Pen", Icons.Default.Create),
        Triple(AnnotationToolType.FOUNTAIN_PEN, "Quill", Icons.Default.Create),
        Triple(AnnotationToolType.BRUSH_PEN, "Brush", Icons.Default.Brush),
        Triple(AnnotationToolType.MARKER, "Mark", Icons.Default.Brush),
        Triple(AnnotationToolType.HIGHLIGHTER, "Glow", Icons.Default.Highlight),
        Triple(AnnotationToolType.ERASER, "Erase", Icons.Default.CleaningServices),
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

    val activeIcon = quickTools.firstOrNull { it.first == activeTool }?.third ?: Icons.Default.Edit

    if (isLandscape) {
        // LANDSCAPE FULL-SCREEN MODE: Frosted Glassy vertical side capsule & Left/Right side dock
        val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
        Box(
            modifier = modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            if (!expanded) {
                FolioGlassySurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 10.dp,
                    accentHighlighted = activeTool != AnnotationToolType.NONE,
                    modifier = Modifier
                        .clickable { expanded = true }
                        .testTag("fullscreen_floating_edit_fab")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = activeIcon,
                            contentDescription = "Fullscreen Edit Tools",
                            tint = if (activeTool != AnnotationToolType.NONE) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(19.dp)
                        )
                        if (activeTool != AnnotationToolType.NONE && activeTool != AnnotationToolType.ERASER) {
                            val dotModifier = if (activeGradientPreset != null) {
                                Modifier.background(
                                    Brush.linearGradient(activeGradientPreset.colorsArgb.map { Color(it) })
                                )
                            } else {
                                Modifier.background(Color(activeColorArgb))
                            }
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .then(dotModifier)
                                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                        Text(
                            text = if (activeTool == AnnotationToolType.NONE) "Tools" else "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                val sliderPopover: @Composable () -> Unit = {
                    AnimatedVisibility(
                        visible = showSliders && activeTool != AnnotationToolType.NONE,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150)),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f, animationSpec = tween(120))
                    ) {
                        FolioGlassySurface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 12.dp,
                            accentHighlighted = true,
                            modifier = Modifier
                                .width(210.dp)
                                .testTag("fullscreen_landscape_sliders_popover")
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
                                            val sel = kotlin.math.abs(transparencyPct - pct) <= 3
                                            Surface(
                                                onClick = { onOpacityChange((1f - pct / 100f).coerceIn(0.01f, 1.0f)) },
                                                shape = RoundedCornerShape(7.dp),
                                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.pointerInput(showSliders, onRightSide, activeTool) {
                        val thresholdPx = 26.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial
                            )
                            val startX = down.position.x
                            val startY = down.position.y
                            var handled = false
                            while (!handled) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                val ch = event.changes.firstOrNull() ?: break
                                if (!ch.pressed) break
                                val dx = ch.position.x - startX
                                val dy = ch.position.y - startY
                                val outwardDx = if (onRightSide) dx else -dx
                                if (outwardDx > thresholdPx && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.15f) {
                                    handled = true
                                    ch.consume()
                                    if (showSliders) {
                                        showSliders = false
                                    } else {
                                        expanded = false
                                    }
                                }
                            }
                        }
                    }
                ) {
                    if (onRightSide) sliderPopover()
                    FolioGlassySurface(
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 14.dp,
                        accentHighlighted = activeTool != AnnotationToolType.NONE,
                        modifier = Modifier
                            .fillMaxHeight(0.92f)
                            .testTag("fullscreen_floating_edit_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                        // Column A: Vertical Tools, Auto-Clean, Ruler, Pro Pad, Undo/Redo, Swap Side, Exit & Collapse
                        LazyColumn(
                            modifier = Modifier.width(64.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = onSwapSide,
                                        modifier = Modifier.size(28.dp).testTag("fullscreen_swap_side_button")
                                    ) {
                                        Icon(
                                            Icons.Default.SwapHoriz,
                                            contentDescription = "Move to other side",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (showSliders) showSliders = false else expanded = false
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Minimize",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            items(quickTools) { (tool, label, icon) ->
                                val selected = activeTool == tool
                                Surface(
                                    onClick = { handleFullScreenToolClick(tool) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            if (activeTool != AnnotationToolType.NONE) {
                                item {
                                    Surface(
                                        onClick = { showSliders = !showSliders },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (showSliders) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (showSliders) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth().testTag("fullscreen_landscape_tune_button")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(Icons.Default.Tune, contentDescription = "Size & Transparency", modifier = Modifier.size(15.dp))
                                            Text(
                                                text = if (activeTool == AnnotationToolType.ERASER) "${activeStrokeWidth.toInt()}pt" else "$transparencyPct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Surface(
                                    onClick = onToggleAutoClean,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = "Auto-Clean", modifier = Modifier.size(15.dp))
                                        Text("Clean", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = onToggleRuler,
                                            onLongClick = onOpenGeometryEditor
                                        )
                                        .testTag("fullscreen_landscape_ruler_button")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.Straighten, contentDescription = "Ruler", modifier = Modifier.size(15.dp))
                                        Text("Ruler", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            item {
                                Surface(
                                    onClick = onOpenGeometryEditor,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("fullscreen_landscape_geometry_button")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.Architecture, contentDescription = "Geometry Box", modifier = Modifier.size(15.dp))
                                        Text("Geo Box", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            item {
                                Surface(
                                    onClick = onOpenProPadSheet,
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.AutoFixHigh, contentDescription = "Pro Pad", modifier = Modifier.size(15.dp))
                                        Text("Pad", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(28.dp)) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "Undo",
                                            tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(28.dp)) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Redo,
                                            contentDescription = "Redo",
                                            tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            item {
                                IconButton(onClick = onExitFullScreen, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        Icons.Default.LockOpen,
                                        contentDescription = "Exit Fullscreen",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Column B: Vertical Gradient Ink + 16-Color Swatch Strip (when drawing tool active)
                        if (activeTool != AnnotationToolType.NONE && activeTool != AnnotationToolType.ERASER) {
                            LazyColumn(
                                modifier = Modifier.width(30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                flingBehavior = rememberSilkyFlingBehavior()
                            ) {
                                if (activeTool == AnnotationToolType.HIGHLIGHTER || activeTool == AnnotationToolType.UNDERLINE) {
                                    item {
                                        Surface(
                                            onClick = onToggleAutoStraight,
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (autoStraightHighlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (autoStraightHighlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        ) {
                                            Text(
                                                text = if (autoStraightHighlight) "S" else "F",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                items(InkGradientPreset.entries, key = { "grad_${it.name}" }) { preset ->
                                    val isGradSel = activeGradientPreset == preset
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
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
                                            .testTag("fullscreen_gradient_${preset.name.lowercase()}")
                                    )
                                }
                                items(PRO_ANNOTATION_PALETTE) { color ->
                                    val argb = color.toArgb()
                                    val isSelected = activeGradientPreset == null && activeColorArgb == argb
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
                                            .clickable {
                                                onSelectGradient(null)
                                                onSelectColor(argb)
                                            }
                                    )
                                }
                            }
                        }
                    }
                    }
                    if (!onRightSide) sliderPopover()
                }
            }
        }
        return
    }

    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        if (!expanded) {
            // Compact unobtrusive floating ink pill in Full-Screen Lock mode
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .border(
                        width = 1.2.dp,
                        color = if (activeTool != AnnotationToolType.NONE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                    .testTag("fullscreen_floating_edit_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = activeIcon,
                        contentDescription = "Fullscreen Edit Tools",
                        tint = if (activeTool != AnnotationToolType.NONE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    if (activeTool != AnnotationToolType.NONE && activeTool != AnnotationToolType.ERASER) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(activeColorArgb))
                                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), CircleShape)
                        )
                    }
                    Text(
                        text = when {
                            autoCleanEnabled && activeTool != AnnotationToolType.NONE -> "Auto-Clean"
                            activeTool == AnnotationToolType.NONE -> "Tools"
                            else -> quickTools.firstOrNull { it.first == activeTool }?.second ?: "Edit"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(150)) + expandHorizontally(),
                exit = fadeOut(tween(120)) + shrinkHorizontally()
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .pointerInput(showSliders, activeTool) {
                            val thresholdPx = 26.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial
                                )
                                val startX = down.position.x
                                val startY = down.position.y
                                var handled = false
                                while (!handled) {
                                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val dx = ch.position.x - startX
                                    val dy = ch.position.y - startY
                                    if (dy > thresholdPx && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.15f) {
                                        handled = true
                                        ch.consume()
                                        if (showSliders) {
                                            showSliders = false
                                        } else {
                                            expanded = false
                                        }
                                    } else if (dy < -thresholdPx && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.25f) {
                                        if (!showSliders && activeTool != AnnotationToolType.NONE) {
                                            handled = true
                                            ch.consume()
                                            showSliders = true
                                        }
                                    }
                                }
                            }
                        }
                        .testTag("fullscreen_floating_edit_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Subtle swipe-down handle pill
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(32.dp)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        )
                        // Row 1: Tools + Auto-Clean + Ruler + Pro Pad + Undo/Redo + Unlock + Collapse
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            flingBehavior = rememberSilkyFlingBehavior()
                        ) {
                            items(quickTools) { (tool, label, icon) ->
                                val selected = activeTool == tool
                                Surface(
                                    onClick = { handleFullScreenToolClick(tool) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(icon, contentDescription = label, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            item {
                                Surface(
                                    onClick = onToggleAutoClean,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = "Auto-Clean", modifier = Modifier.size(14.dp))
                                        Text("Auto-Clean", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = onToggleRuler,
                                            onLongClick = onOpenGeometryEditor
                                        )
                                        .testTag("fullscreen_portrait_ruler_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Straighten, contentDescription = "Ruler", modifier = Modifier.size(14.dp))
                                        Text("Ruler", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            item {
                                Surface(
                                    onClick = onOpenGeometryEditor,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("fullscreen_portrait_geometry_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Architecture, contentDescription = "Geometry Box", modifier = Modifier.size(14.dp))
                                        Text("Geo Box", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            item {
                                Surface(
                                    onClick = onOpenProPadSheet,
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.AutoFixHigh, contentDescription = "Pro Pad", modifier = Modifier.size(14.dp))
                                        Text("Pro Pad", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            if (activeTool != AnnotationToolType.NONE) {
                                item {
                                    Surface(
                                        onClick = { showSliders = !showSliders },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (showSliders) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (showSliders) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("fullscreen_portrait_tune_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Tune, contentDescription = "Size & Transparency", modifier = Modifier.size(14.dp))
                                            Text(
                                                text = if (activeTool == AnnotationToolType.ERASER) "${activeStrokeWidth.toInt()}pt" else "Style",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                IconButton(
                                    onClick = onUndo,
                                    enabled = canUndo,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo",
                                        tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            item {
                                IconButton(
                                    onClick = onRedo,
                                    enabled = canRedo,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = "Redo",
                                        tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            item {
                                IconButton(
                                    onClick = onExitFullScreen,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.LockOpen,
                                        contentDescription = "Exit Fullscreen",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            item {
                                IconButton(
                                    onClick = { expanded = false },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Minimize Edit Pill",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        // Row 2: Expanded 16-color Swatches + Auto-Straight chip (when drawing tool selected)
                        if (activeTool != AnnotationToolType.NONE && activeTool != AnnotationToolType.ERASER) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (activeTool == AnnotationToolType.HIGHLIGHTER || activeTool == AnnotationToolType.UNDERLINE) {
                                    item {
                                        Surface(
                                            onClick = onToggleAutoStraight,
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (autoStraightHighlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (autoStraightHighlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        ) {
                                            Text(
                                                text = if (autoStraightHighlight) "Straight ON" else "Freehand",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                items(InkGradientPreset.entries, key = { "fs_grad_${it.name}" }) { preset ->
                                    val isGradSel = activeGradientPreset == preset
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Brush.horizontalGradient(preset.colorsArgb.map { Color(it) }))
                                            .border(
                                                width = if (isGradSel) 2.5.dp else 1.2.dp,
                                                color = if (isGradSel) MaterialTheme.colorScheme.primary else Color.White,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                onSelectGradient(if (isGradSel) null else preset.name)
                                            }
                                            .testTag("fullscreen_portrait_gradient_${preset.name.lowercase()}")
                                    )
                                }
                                items(PRO_ANNOTATION_PALETTE) { color ->
                                    val argb = color.toArgb()
                                    val isSelected = activeGradientPreset == null && activeColorArgb == argb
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
                                            .clickable {
                                                onSelectGradient(null)
                                                onSelectColor(argb)
                                            }
                                    )
                                }
                            }
                        }

                        // Row 3 (Expandable): Full-Screen Precision Size/Density & 0%–99% Transparency Controller
                        AnimatedVisibility(visible = showSliders && activeTool != AnnotationToolType.NONE) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Live preview dot reflecting real color, nib size & transparency
                                    Box(
                                        modifier = Modifier.size(22.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val dotDp = (6f + (activeStrokeWidth / 36f) * 14f).coerceIn(6f, 20f).dp
                                        Box(
                                            modifier = Modifier
                                                .size(dotDp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (activeTool == AnnotationToolType.ERASER) {
                                                        Color(0xFFF472B6)
                                                    } else {
                                                        Color(activeColorArgb).copy(alpha = activeOpacity.coerceIn(0.04f, 1.0f))
                                                    }
                                                )
                                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                                        )
                                    }
                                    Text(
                                        text = "${activeStrokeWidth.toInt()}pt",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.width(32.dp)
                                    )
                                    Slider(
                                        value = activeStrokeWidth.coerceIn(1.5f, 36f),
                                        onValueChange = onStrokeWidthChange,
                                        valueRange = 1.5f..36f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (activeTool != AnnotationToolType.ERASER) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Transp $transparencyPct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.width(70.dp)
                                        )
                                        Slider(
                                            value = (1f - activeOpacity).coerceIn(0f, 0.99f),
                                            onValueChange = { transp ->
                                                onOpacityChange((1f - transp).coerceIn(0.01f, 1.0f))
                                            },
                                            valueRange = 0f..0.99f,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        listOf(0, 10, 25, 50, 75, 95).forEach { pct ->
                                            val sel = kotlin.math.abs(transparencyPct - pct) <= 2
                                            Surface(
                                                onClick = { onOpacityChange((1f - pct / 100f).coerceIn(0.01f, 1.0f)) },
                                                shape = RoundedCornerShape(7.dp),
                                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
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
        }
    }
}

/**
 * Apple iPad Notes + Samsung Notes Pro Pad Tools Sheet:
 * - Auto-Clean Bangla + English Handwriting -> Clean Typed Computer Font (Line-by-Line!)
 * - Apple iPad Math Notes Live Equation Solver (supports English & বাংলা digits)
 * - Samsung Notes 1-Tap Straighten & Align Handwriting Lines
 * - Auto-Straight Highlighter, Apple Auto-Shape Snap, Interactive Calibrated Ruler, Presentation Laser Pointer
 * - Voice-to-Typed Note (বাংলা / EN dictation) & Apple Notes Interactive Checklist Composer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotepadProToolsSheet(
    autoCleanEnabled: Boolean,
    autoCleanLanguage: AutoCleanLanguageMode,
    autoCleanStatusText: String,
    isAutoCleanDownloading: Boolean,
    autoStraightHighlight: Boolean,
    autoShapeSnap: Boolean,
    rulerOverlayVisible: Boolean,
    rulerAngleDeg: Float,
    geometryShape: GeometryToolShape = GeometryToolShape.RULER,
    rulerUnit: RulerMeasureUnit = RulerMeasureUnit.CM,
    laserPointerEnabled: Boolean,
    isNotebook: Boolean,
    onToggleAutoClean: () -> Unit,
    onSelectAutoCleanLanguage: (AutoCleanLanguageMode) -> Unit,
    onToggleAutoStraightHighlight: () -> Unit,
    onToggleAutoShapeSnap: () -> Unit,
    onToggleRuler: () -> Unit,
    onSelectRulerAngle: (Float) -> Unit,
    onOpenGeometryEditor: () -> Unit = {},
    onToggleLaserPointer: () -> Unit,
    onAlignHandwritingSamsung: () -> Unit,
    onInsertMathNotesResult: (String) -> Unit,
    onInsertChecklistBlock: (String) -> Unit,
    onLaunchVoiceDictation: () -> Unit,
    onAddNotebookPage: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mathInput by remember { mutableStateOf("") }
    var checklistInput by remember { mutableStateOf("") }
    val mathAnswer = remember(mathInput) { MathNotesEvaluator.evaluateFormatted(mathInput) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Pro Notepad Studio",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            // 1. AUTO-CLEAN BANGLA + ENGLISH HANDWRITING -> TYPED COMPUTER FONT
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (autoCleanEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-Clean Handwriting → Typed Font",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoCleanEnabled,
                            onCheckedChange = { onToggleAutoClean() },
                            modifier = Modifier.testTag("sheet_autoclean_switch")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AutoCleanLanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = autoCleanLanguage == mode,
                                onClick = { onSelectAutoCleanLanguage(mode) },
                                label = {
                                    Text(
                                        text = mode.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAutoCleanDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        Text(
                            text = autoCleanStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 2. SMART DRAWING ASSISTS (Auto-Straight Highlight, iPad Auto-Shape, Calibrated Ruler, Laser Pointer)
            Text(
                text = "Smart Drawing & Precision Guides",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = autoStraightHighlight,
                        onClick = onToggleAutoStraightHighlight,
                        leadingIcon = { Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Auto-Straight Highlight", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = autoShapeSnap,
                        onClick = onToggleAutoShapeSnap,
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("iPad Auto-Shape", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = rulerOverlayVisible,
                        onClick = onToggleRuler,
                        leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Ruler Guide", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = laserPointerEnabled,
                        onClick = onToggleLaserPointer,
                        leadingIcon = { Icon(Icons.Default.Flare, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Laser Pointer", maxLines = 1, softWrap = false) }
                    )
                }
            }

            if (rulerOverlayVisible) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${geometryShape.displayName} · ${rulerUnit.shortUnit.uppercase()} · ${rulerAngleDeg.roundToInt()}°",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenGeometryEditor()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("pro_sheet_open_geometry_editor_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("3D Geometry Box", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(listOf(0f, 30f, 45f, 90f, 135f, 180f, 270f)) { deg ->
                                FilterChip(
                                    selected = kotlin.math.abs(rulerAngleDeg - deg) < 1f,
                                    onClick = { onSelectRulerAngle(deg) },
                                    label = { Text("${deg.toInt()}°", maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. SAMSUNG NOTES 1-TAP HANDWRITING STRAIGHTEN & ALIGN + VOICE DICTATION
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onAlignHandwritingSamsung()
                        onDismiss()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("samsung_align_handwriting_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Align Ink Lines", maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLaunchVoiceDictation()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("voice_dictation_note_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Voice to Text", maxLines = 1, softWrap = false)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // 4. APPLE iPAD MATH NOTES INSTANT SOLVER (Supports বাংলা ০-৯ & English)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Apple Math Notes Solver (EN & বাংলা)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = mathInput,
                        onValueChange = { mathInput = it },
                        placeholder = { Text("e.g. (25*4)+sqrt(144) or ১২৫ + ৭৫") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (mathAnswer != null) "= $mathAnswer" else "Type any formula (or handwrite ending in '=')",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (mathAnswer != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val ans = mathAnswer ?: return@Button
                                val cleanExpr = mathInput.trim().removeSuffix("=").trim()
                                onInsertMathNotesResult("$cleanExpr = $ans")
                                mathInput = ""
                                onDismiss()
                            },
                            enabled = mathAnswer != null,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Place", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 5. APPLE NOTES CHECKLIST COMPOSER (☐ To-Do List)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CheckBox, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Quick Checklist (☐ To-Do)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = checklistInput,
                        onValueChange = { checklistInput = it },
                        placeholder = { Text("Write tasks (one per line) in বাংলা or English…") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                if (checklistInput.isNotBlank()) {
                                    onInsertChecklistBlock(checklistInput)
                                    checklistInput = ""
                                    onDismiss()
                                }
                            },
                            enabled = checklistInput.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Insert Checklist", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (isNotebook) {
                OutlinedButton(
                    onClick = {
                        onAddNotebookPage()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add New Notebook Page", maxLines = 1, softWrap = false)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Interactive 3D Geometry Box & Ruler Editor Modal Plate:
 * Opens directly when touching & holding any on-page Geometry Box instrument (Ruler, Chhada/Protractor,
 * 45° / 30-60° Set Square, or Compass) so the user can pick mm/cm/m/inch units, adjust transparency,
 * switch instruments, scale size, or rotate cleanly to any angle (0°–360°).
 */
@Composable
fun GeometryBoxEditorDialog(
    activeShape: GeometryToolShape,
    activeUnit: RulerMeasureUnit,
    transparency: Float,
    scale: Float,
    angleDeg: Float,
    onSelectShape: (GeometryToolShape) -> Unit,
    onSelectUnit: (RulerMeasureUnit) -> Unit,
    onTransparencyChange: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onAngleChange: (Float) -> Unit,
    onResetTransform: () -> Unit,
    onHideTool: () -> Unit,
    onDismiss: () -> Unit
) {
    val transparencyPct = (transparency.coerceIn(0f, 0.88f) * 100f).roundToInt()

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "3D Geometry Box & Ruler",
        subtitle = "Drag body to move · Drag handles or 2 fingers to resize & rotate 0°–360°",
        icon = Icons.Default.Straighten,
        iconTint = MaterialTheme.colorScheme.primary,
        scrollable = true,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onHideTool()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("geometry_hide_tool_button")
                ) {
                    Text("Hide Tool", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("geometry_editor_done_button")
                ) {
                    Text("Use Instrument", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        // 1. Geometry Box Instruments (Ruler, Protractor/Chhada, 45° Triangle, 30-60° Triangle, Compass)
        FolioPlateSectionCard {
            Text(
                text = "Geometry Box Instruments",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                flingBehavior = rememberSilkyFlingBehavior(),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(GeometryToolShape.entries) { shape ->
                    val selected = activeShape == shape
                    Surface(
                        onClick = { onSelectShape(shape) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .width(126.dp)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .testTag("geometry_shape_${shape.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GeometryShapePreviewGraphic(
                                shape = shape,
                                selected = selected,
                                accentColor = MaterialTheme.colorScheme.primary,
                                strokeColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = shape.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = shape.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Calibrated Unit Selector (mm, cm, m, inch)
        FolioPlateSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Measurement Unit",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = activeUnit.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RulerMeasureUnit.entries.forEach { unit ->
                    val selected = activeUnit == unit
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectUnit(unit) },
                        label = {
                            Text(
                                text = unit.shortUnit.uppercase(),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("geometry_unit_${unit.name.lowercase()}")
                    )
                }
            }
        }

        // 3. Acrylic Transparency Control
        FolioPlateSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Acrylic Transparency",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$transparencyPct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = transparency.coerceIn(0f, 0.88f),
                onValueChange = { onTransparencyChange(it) },
                valueRange = 0.0f..0.85f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("geometry_transparency_slider")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(10, 28, 45, 65, 80).forEach { pct ->
                    val target = pct / 100f
                    FilterChip(
                        selected = kotlin.math.abs(transparencyPct - pct) <= 2,
                        onClick = { onTransparencyChange(target) },
                        label = { Text("$pct%", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("geometry_transparency_preset_$pct")
                    )
                }
            }
        }

        // 4. Size / Length Scale & Free 0°–360° Rotation Angle
        FolioPlateSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Size & Angle (0°–360°)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = onResetTransform,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("geometry_reset_transform_button")
                ) {
                    Text("Reset 0° · 1.0x", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tool Size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${String.format(java.util.Locale.US, "%.2f", scale)}x",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = scale.coerceIn(0.45f, 2.50f),
                onValueChange = { onScaleChange(it) },
                valueRange = 0.45f..2.50f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("geometry_scale_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Rotation Angle", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${String.format(java.util.Locale.US, "%.1f", angleDeg)}°",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = angleDeg.coerceIn(0f, 360f),
                onValueChange = { onAngleChange(it) },
                valueRange = 0f..360f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("geometry_angle_slider")
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(listOf(0f, 30f, 45f, 60f, 90f, 135f, 180f, 270f)) { deg ->
                    FilterChip(
                        selected = kotlin.math.abs(angleDeg - deg) < 1f,
                        onClick = { onAngleChange(deg) },
                        label = { Text("${deg.toInt()}°", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GeometryShapePreviewGraphic(
    shape: GeometryToolShape,
    selected: Boolean,
    accentColor: Color,
    strokeColor: Color
) {
    val fillTint = accentColor.copy(alpha = if (selected) 0.24f else 0.12f)
    val lineTint = strokeColor.copy(alpha = 0.9f)
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .width(64.dp)
            .height(34.dp)
    ) {
        val w = size.width
        val h = size.height
        when (shape) {
            GeometryToolShape.RULER -> {
                drawRoundRect(
                    color = fillTint,
                    topLeft = androidx.compose.ui.geometry.Offset(2f, h * 0.22f),
                    size = androidx.compose.ui.geometry.Size(w - 4f, h * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = lineTint,
                    topLeft = androidx.compose.ui.geometry.Offset(2f, h * 0.22f),
                    size = androidx.compose.ui.geometry.Size(w - 4f, h * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
                )
                for (i in 1..7) {
                    val tx = 6f + i * ((w - 12f) / 8f)
                    val tickH = if (i % 2 == 0) h * 0.24f else h * 0.14f
                    drawLine(
                        color = lineTint,
                        start = androidx.compose.ui.geometry.Offset(tx, h * 0.22f),
                        end = androidx.compose.ui.geometry.Offset(tx, h * 0.22f + tickH),
                        strokeWidth = 1.6f
                    )
                }
            }

            GeometryToolShape.PROTRACTOR -> {
                val r = kotlin.math.min(w * 0.44f, h * 0.78f)
                val cx = w * 0.5f
                val baseY = h * 0.86f
                drawArc(
                    color = fillTint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = androidx.compose.ui.geometry.Offset(cx - r, baseY - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)
                )
                drawArc(
                    color = lineTint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = androidx.compose.ui.geometry.Offset(cx - r, baseY - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
                )
                drawCircle(
                    color = lineTint,
                    radius = 2.4f,
                    center = androidx.compose.ui.geometry.Offset(cx, baseY)
                )
            }

            GeometryToolShape.SET_SQUARE_45 -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.18f, h * 0.88f)
                    lineTo(w * 0.82f, h * 0.88f)
                    lineTo(w * 0.18f, h * 0.12f)
                    close()
                }
                drawPath(path, color = fillTint)
                drawPath(path, color = lineTint, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f))
            }

            GeometryToolShape.SET_SQUARE_30_60 -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.26f, h * 0.90f)
                    lineTo(w * 0.62f, h * 0.90f)
                    lineTo(w * 0.26f, h * 0.08f)
                    close()
                }
                drawPath(path, color = fillTint)
                drawPath(path, color = lineTint, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f))
            }

            GeometryToolShape.COMPASS -> {
                val topX = w * 0.50f
                val topY = h * 0.18f
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY - 4f), androidx.compose.ui.geometry.Offset(topX, topY + 2f), strokeWidth = 2.8f)
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY), androidx.compose.ui.geometry.Offset(w * 0.26f, h * 0.88f), strokeWidth = 2.5f)
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY), androidx.compose.ui.geometry.Offset(w * 0.74f, h * 0.88f), strokeWidth = 2.5f)
                drawCircle(accentColor, radius = 3.2f, center = androidx.compose.ui.geometry.Offset(w * 0.74f, h * 0.88f))
            }

            GeometryToolShape.DIVIDER -> {
                val topX = w * 0.50f
                val topY = h * 0.18f
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY - 4f), androidx.compose.ui.geometry.Offset(topX, topY + 2f), strokeWidth = 2.8f)
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY), androidx.compose.ui.geometry.Offset(w * 0.26f, h * 0.88f), strokeWidth = 2.5f)
                drawLine(lineTint, androidx.compose.ui.geometry.Offset(topX, topY), androidx.compose.ui.geometry.Offset(w * 0.74f, h * 0.88f), strokeWidth = 2.5f)
                drawCircle(Color(0xFFEF4444), radius = 2.8f, center = androidx.compose.ui.geometry.Offset(w * 0.26f, h * 0.88f))
                drawCircle(Color(0xFFEF4444), radius = 2.8f, center = androidx.compose.ui.geometry.Offset(w * 0.74f, h * 0.88f))
            }
        }
    }
}

/**
 * 13 Base Hues for the Redmi Notes Segmented Rainbow Spectrum Bar (Screenshot 1),
 * each generating 7 rich shades from deep dark ink (left) to soft pastel tint (right).
 */
val REDMI_SPECTRUM_BASE_HUES: List<Color> = listOf(
    Color(0xFFF44336), // 0: Crimson Red
    Color(0xFFFF7043), // 1: Coral Orange
    Color(0xFFFFA726), // 2: Warm Amber
    Color(0xFFFFCA28), // 3: Golden Yellow
    Color(0xFFFFEE58), // 4: Lemon Yellow
    Color(0xFF9CCC65), // 5: Fresh Lime
    Color(0xFF66BB6A), // 6: Emerald Green
    Color(0xFF26C6DA), // 7: Turquoise / Teal Cyan (highlighted in Screenshot 1!)
    Color(0xFF42A5F5), // 8: Sky Blue
    Color(0xFF5C6BC0), // 9: Indigo Cobalt
    Color(0xFF8E24AA), // 10: Royal Purple
    Color(0xFFEC407A), // 11: Rose Magenta
    Color(0xFF2B2D30)  // 12: Graphite Charcoal / Black
)

fun generateSevenShadesForHue(baseColor: Color, isNeutralIndex: Boolean): List<Color> {
    if (isNeutralIndex) {
        // 7 authentic Graphite & Charcoal shades from Pitch Ink to Soft Silver Ash
        return listOf(
            Color(0xFF111315),
            Color(0xFF232629),
            Color(0xFF3A3E44),
            Color(0xFF525760),
            Color(0xFF737982),
            Color(0xFFA2A8B0),
            Color(0xFFD5D9DF)
        )
    }
    fun mix(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red * (1f - k) + b.red * k,
            green = a.green * (1f - k) + b.green * k,
            blue = a.blue * (1f - k) + b.blue * k,
            alpha = 1f
        )
    }
    val deepBlack = Color(0xFF071418)
    val pureWhite = Color(0xFFF6FEFF)
    return listOf(
        mix(baseColor, deepBlack, 0.76f), // Shade 0: Ultra Deep
        mix(baseColor, deepBlack, 0.50f), // Shade 1: Dark Rich
        mix(baseColor, deepBlack, 0.22f), // Shade 2: Medium Deep
        baseColor,                        // Shade 3: Pure Hue (Center default)
        mix(baseColor, pureWhite, 0.32f), // Shade 4: Light Vibrant
        mix(baseColor, pureWhite, 0.58f), // Shade 5: Soft Tint
        mix(baseColor, pureWhite, 0.80f)  // Shade 6: Pastel Whisper
    )
}

/**
 * Redmi Notes + Google Keep Switchable Pen/Instrument Tray <-> 2-Tier 7-Shade & 13-Hue Color Spectrum Picker:
 * - Tapping the left circular color button switches between the realistic vertical drawing instruments
 *   (Select Box, Graphite Pencil, Fountain Pen, Dynamic Pen, Brush Marker, Chisel Highlighter, Physical Eraser, Shapes)
 *   and the 2-Tier Color & 7-Shade Spectrum Picker (Screenshot 1 & Screenshot 2).
 */
@Composable
fun RedmiGoogleSwitchableStudioBar(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    isColorPickerMode: Boolean,
    onToggleColorPickerMode: () -> Unit,
    onSelectTool: (AnnotationToolType) -> Unit,
    onSelectColor: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeGradientId: String? = null,
    onSelectGradient: ((String?) -> Unit)? = null,
    rulerOverlayVisible: Boolean = false,
    onToggleRuler: (() -> Unit)? = null,
    onOpenGeometryBox: (() -> Unit)? = null,
    autoCleanEnabled: Boolean = false,
    autoCleanShortLabel: String = "Clean",
    onToggleAutoClean: (() -> Unit)? = null,
    onOpenProPadSheet: (() -> Unit)? = null,
    activePencilGrade: PencilGrade = PencilGrade.B2,
    onSelectPencilGrade: ((PencilGrade) -> Unit)? = null,
    activeStrokeWidth: Float = 16f,
    onEraserWidthChange: ((Float) -> Unit)? = null,
    onSelectEraserForBalloon: (() -> Unit)? = null,
    onLongPressTool: ((AnnotationToolType) -> Unit)? = null
) {
    // Determine which of the 13 base hues best matches activeColorArgb
    var selectedHueIndex by remember {
        mutableStateOf(12) // Default Graphite/Charcoal
    }
    var showGradientInkRow by remember { mutableStateOf(false) }
    val activeColor = Color(activeColorArgb)
    val activeGradientPreset = remember(activeGradientId) { InkGradientPreset.fromId(activeGradientId) }
    val shades = remember(selectedHueIndex) {
        generateSevenShadesForHue(
            baseColor = REDMI_SPECTRUM_BASE_HUES[selectedHueIndex],
            isNeutralIndex = selectedHueIndex == 12
        )
    }

    AnimatedContent(
        targetState = isColorPickerMode,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180))) togetherWith
                (fadeOut(tween(120)) + scaleOut(targetScale = 0.97f, animationSpec = tween(120)))
        },
        label = "studioTrayModeSwitch",
        modifier = modifier.fillMaxWidth()
    ) { colorMode ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (colorMode) {
                // =========================================================================
                // VIEW MODE 2: 2-TIER 7-SHADE + GRADIENT INK FROSTED CARD + 13-HUE BAR
                // =========================================================================
                FolioGlassySurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 6.dp,
                    accentHighlighted = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("redmi_seven_shades_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            shades.forEachIndexed { idx, shadeColor ->
                                val shadeArgb = shadeColor.toArgb()
                                val isShadeSelected = activeGradientPreset == null && activeColorArgb == shadeArgb
                                val shadeScale by rememberSpringSelectionScale(isShadeSelected, 1.18f)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .graphicsLayer { scaleX = shadeScale; scaleY = shadeScale }
                                        .clip(CircleShape)
                                        .background(
                                            if (isShadeSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            onSelectGradient?.invoke(null)
                                            onSelectColor(shadeArgb)
                                        }
                                        .testTag("redmi_shade_swatch_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isShadeSelected) 28.dp else 25.dp)
                                            .clip(CircleShape)
                                            .background(shadeColor)
                                            .border(
                                                width = if (isShadeSelected) 2.6.dp else 1.dp,
                                                color = if (isShadeSelected) Color.White else Color.Black.copy(alpha = 0.14f),
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }
                        if (onSelectGradient != null) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item(key = "grad_label") {
                                    Text(
                                        text = "Gradient",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                items(InkGradientPreset.entries, key = { it.name }) { preset ->
                                    val isGradSel = activeGradientPreset == preset
                                    Surface(
                                        onClick = { onSelectGradient(if (isGradSel) null else preset.name) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isGradSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .border(
                                                width = if (isGradSel) 1.6.dp else 0.8.dp,
                                                color = if (isGradSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .testTag("gradient_ink_${preset.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Brush.linearGradient(preset.colorsArgb.map { Color(it) }))
                                                    .border(0.8.dp, Color.White, CircleShape)
                                            )
                                            Text(
                                                text = preset.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isGradSel) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tier 2: Back-to-Pens Swatch Button + 13-Hue Segmented Rainbow Bar with Animated Square Frame
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onToggleColorPickerMode,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 5.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag("switch_to_pens_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Switch to Pens",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Color.Black.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        ) {
                            REDMI_SPECTRUM_BASE_HUES.forEachIndexed { hueIdx, hueColor ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(hueColor)
                                        .clickable {
                                            selectedHueIndex = hueIdx
                                            val newShades = generateSevenShadesForHue(
                                                baseColor = hueColor,
                                                isNeutralIndex = hueIdx == 12
                                            )
                                            onSelectColor(newShades[3].toArgb())
                                        }
                                        .testTag("redmi_hue_segment_$hueIdx")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            REDMI_SPECTRUM_BASE_HUES.forEachIndexed { hueIdx, hueColor ->
                                val isHueSel = hueIdx == selectedHueIndex
                                val hueScale by rememberSpringSelectionScale(isHueSel, 1.08f)
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isHueSel) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White,
                                            shadowElevation = 6.dp,
                                            modifier = Modifier
                                                .size(width = 32.dp, height = 38.dp)
                                                .graphicsLayer { scaleX = hueScale; scaleY = hueScale }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(hueColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // =========================================================================
                // VIEW MODE 1: ANIMATED INSTRUMENT TRAY WITH CATCHY SHORT NAMES
                // + Pencil Hardness / Density Grades (2H .. 12B) + Clean & Pro AFTER Note!
                // =========================================================================
                if (activeTool == AnnotationToolType.PENCIL && onSelectPencilGrade != null) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pencil_grade_strip"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "pencil_grade_label") {
                            Text(
                                text = "Lead",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                        }
                        items(PencilGrade.entries, key = { it.name }) { grade ->
                            val isSel = grade == activePencilGrade
                            Surface(
                                onClick = { onSelectPencilGrade(grade) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                contentColor = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .border(
                                        width = if (isSel) 1.2.dp else 0.7.dp,
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .testTag("pencil_grade_${grade.name.lowercase()}")
                            ) {
                                Text(
                                    text = grade.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (showGradientInkRow && onSelectGradient != null) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_gradient_ink_row"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "grad_clear") {
                            FilterChip(
                                selected = activeGradientPreset == null,
                                onClick = { onSelectGradient(null) },
                                label = { Text("Solid", maxLines = 1, softWrap = false) }
                            )
                        }
                        items(InkGradientPreset.entries, key = { it.name }) { preset ->
                            val isGradSel = activeGradientPreset == preset
                            Surface(
                                onClick = { onSelectGradient(if (isGradSel) null else preset.name) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isGradSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .border(
                                        width = if (isGradSel) 1.5.dp else 0.7.dp,
                                        color = if (isGradSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .testTag("tray_gradient_ink_${preset.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(preset.colorsArgb.map { Color(it) }))
                                            .border(0.8.dp, Color.White, CircleShape)
                                    )
                                    Text(
                                        text = preset.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isGradSel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleColorPickerMode,
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .border(1.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                            .testTag("toggle_color_spectrum_button")
                    ) {
                        val swatchFillModifier = if (activeGradientPreset != null) {
                            Modifier.background(Brush.linearGradient(activeGradientPreset.colorsArgb.map { Color(it) }))
                        } else {
                            Modifier.background(activeColor)
                        }
                        Box(
                            modifier = Modifier
                                .padding(3.5.dp)
                                .clip(CircleShape)
                                .then(swatchFillModifier)
                        )
                    }

                    if (onSelectGradient != null) {
                        Surface(
                            onClick = { showGradientInkRow = !showGradientInkRow },
                            shape = CircleShape,
                            color = if (activeGradientPreset != null || showGradientInkRow) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                            },
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(34.dp)
                                .border(
                                    width = if (activeGradientPreset != null) 1.8.dp else 1.dp,
                                    color = if (activeGradientPreset != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .testTag("toggle_gradient_ink_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Gradient,
                                    contentDescription = "Gradient Ink Colors",
                                    tint = if (activeGradientPreset != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val instruments: List<Triple<AnnotationToolType, String, Color>> = listOf(
                        Triple(AnnotationToolType.SELECT, "Grab", Color(0xFF2563EB)),
                        Triple(AnnotationToolType.PINPOINT_PEN, "Pin", activeColor),
                        Triple(AnnotationToolType.BALLPOINT_PEN, "Ball", activeColor),
                        Triple(AnnotationToolType.GEL_PEN, "Gel", activeColor),
                        Triple(AnnotationToolType.ROLLERBALL_PEN, "Roller", activeColor),
                        Triple(AnnotationToolType.PEN, "Pen", activeColor),
                        Triple(AnnotationToolType.FOUNTAIN_PEN, "Quill", activeColor),
                        Triple(AnnotationToolType.BRUSH_PEN, "Brush", activeColor),
                        Triple(AnnotationToolType.PENCIL, "Pencil", Color(0xFF374151)),
                        Triple(AnnotationToolType.MARKER, "Mark", activeColor),
                        Triple(AnnotationToolType.HIGHLIGHTER, "Glow", activeColor),
                        Triple(AnnotationToolType.ERASER, "Erase", Color(0xFF94A3B8)),
                        Triple(AnnotationToolType.RECTANGLE, "Shape", activeColor),
                        Triple(AnnotationToolType.STICKY_NOTE, "Note", Color(0xFFF59E0B))
                    )

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                        flingBehavior = rememberSilkyFlingBehavior()
                    ) {
                        items(instruments, key = { it.first.name }) { (tool, label, nibTint) ->
                            val isSelected = activeTool == tool ||
                                (tool == AnnotationToolType.RECTANGLE && activeTool in listOf(
                                    AnnotationToolType.RECTANGLE,
                                    AnnotationToolType.CIRCLE,
                                    AnnotationToolType.LINE,
                                    AnnotationToolType.ARROW
                                ))
                            val effectiveLabel = if (tool == AnnotationToolType.PENCIL && isSelected) {
                                activePencilGrade.code
                            } else {
                                label
                            }
                            RedmiInstrumentNibItem(
                                tool = tool,
                                label = effectiveLabel,
                                nibColor = nibTint,
                                isSelected = isSelected,
                                onClick = { onSelectTool(tool) },
                                onLongClick = { onLongPressTool?.invoke(tool) },
                                activeStrokeWidth = activeStrokeWidth,
                                onEraserWidthChange = onEraserWidthChange,
                                onSelectEraserForBalloon = onSelectEraserForBalloon
                            )
                        }
                        if (onToggleRuler != null) {
                            item(key = "tray_ruler") {
                                Surface(
                                    onClick = onToggleRuler,
                                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f),
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = if (rulerOverlayVisible) 5.dp else 1.dp,
                                    modifier = Modifier
                                        .padding(top = if (rulerOverlayVisible) 0.dp else 8.dp)
                                        .width(50.dp)
                                        .height(if (rulerOverlayVisible) 66.dp else 58.dp)
                                        .border(
                                            width = if (rulerOverlayVisible) 1.6.dp else 0.8.dp,
                                            color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                                        )
                                        .testTag("editor_ruler_button")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Straighten,
                                            contentDescription = "Ruler",
                                            tint = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Ruler",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        if (onOpenGeometryBox != null) {
                            item(key = "tray_geometry_box") {
                                Surface(
                                    onClick = onOpenGeometryBox,
                                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f),
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .width(54.dp)
                                        .height(58.dp)
                                        .border(
                                            width = 0.8.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                                        )
                                        .testTag("editor_geometry_box_button")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Architecture,
                                            contentDescription = "Geometry Box",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Geo Box",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        if (onToggleAutoClean != null) {
                            item(key = "tray_clean") {
                                Surface(
                                    onClick = onToggleAutoClean,
                                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
                                    color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f),
                                    contentColor = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = if (autoCleanEnabled) 5.dp else 1.dp,
                                    modifier = Modifier
                                        .padding(top = if (autoCleanEnabled) 0.dp else 8.dp)
                                        .width(50.dp)
                                        .height(if (autoCleanEnabled) 66.dp else 58.dp)
                                        .border(
                                            width = if (autoCleanEnabled) 1.6.dp else 0.8.dp,
                                            color = if (autoCleanEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                                        )
                                        .testTag("editor_autoclean_button")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Auto-Clean",
                                            tint = if (autoCleanEnabled) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if (autoCleanEnabled) autoCleanShortLabel else "Clean",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        if (onOpenProPadSheet != null) {
                            item(key = "tray_pro_pad") {
                                Surface(
                                    onClick = onOpenProPadSheet,
                                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .width(50.dp)
                                        .height(58.dp)
                                        .border(
                                            width = 0.8.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                                        )
                                        .testTag("editor_pro_pad_button")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoFixHigh,
                                            contentDescription = "Pro Pad",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Pro",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RedmiInstrumentNibItem(
    tool: AnnotationToolType,
    label: String,
    nibColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    activeStrokeWidth: Float = 16f,
    onEraserWidthChange: ((Float) -> Unit)? = null,
    onSelectEraserForBalloon: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val restOffsetPx = remember(density) { with(density) { 6.dp.toPx() } }
    val liftTranslationY by animateFloatAsState(
        targetValue = if (isSelected) 0f else restOffsetPx,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "nibLiftTranslationY"
    )
    val nibBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f)
        },
        animationSpec = tween(160),
        label = "nibBg"
    )
    var eraserBalloonActive by remember { mutableStateOf(false) }
    var eraserBalloonWidth by remember { mutableFloatStateOf(activeStrokeWidth) }

    val nibShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
    val gestureModifier = if (tool == AnnotationToolType.ERASER && onEraserWidthChange != null) {
        Modifier.eraserBalloonHoldGesture(
            currentWidthProvider = { activeStrokeWidth },
            onTap = onClick,
            onBalloonStart = { onSelectEraserForBalloon?.invoke() },
            onBalloonWidthChanged = { onEraserWidthChange(it) },
            onBalloonActiveChanged = { active, w ->
                eraserBalloonActive = active
                eraserBalloonWidth = w
            }
        )
    } else {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    }

    Box(
        modifier = Modifier
            .width(52.dp)
            .height(66.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (tool == AnnotationToolType.ERASER) {
            EraserBalloonSizePopup(
                visible = eraserBalloonActive,
                widthPt = eraserBalloonWidth,
                offset = IntOffset(0, -145)
            )
        }
        Surface(
            shape = nibShape,
            color = nibBg,
            shadowElevation = if (isSelected) 6.dp else 1.dp,
            modifier = Modifier
                .width(52.dp)
                .height(60.dp)
                .graphicsLayer { translationY = liftTranslationY }
                .border(
                    width = if (isSelected) 1.8.dp else 0.8.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    shape = nibShape
                )
                .clip(nibShape)
                .then(gestureModifier)
                .testTag("instrument_nib_${tool.name.lowercase()}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Illustrated vector nib graphic matching Redmi Notes & Google Keep
            androidx.compose.foundation.Canvas(
                modifier = Modifier.size(width = 28.dp, height = 34.dp)
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                when (tool) {
                    AnnotationToolType.PENCIL -> {
                        // Sharpened Graphite Pencil: dark graphite tip + wood cone + white barrel
                        val bodyPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx - w * 0.26f, h)
                            lineTo(cx - w * 0.26f, h * 0.42f)
                            lineTo(cx, h * 0.05f)
                            lineTo(cx + w * 0.26f, h * 0.42f)
                            lineTo(cx + w * 0.26f, h)
                            close()
                        }
                        drawPath(bodyPath, color = Color(0xFFE5E7EB))
                        val tipPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.05f)
                            lineTo(cx - w * 0.11f, h * 0.22f)
                            lineTo(cx + w * 0.11f, h * 0.22f)
                            close()
                        }
                        drawPath(tipPath, color = Color(0xFF1F2937))
                    }
                    AnnotationToolType.FOUNTAIN_PEN -> {
                        // Calligraphic Split-Nib Fountain Pen with vertical ink slot
                        val nibPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.04f)
                            lineTo(cx - w * 0.24f, h * 0.44f)
                            lineTo(cx - w * 0.18f, h * 0.62f)
                            lineTo(cx + w * 0.18f, h * 0.62f)
                            lineTo(cx + w * 0.24f, h * 0.44f)
                            close()
                        }
                        drawPath(nibPath, color = Color(0xFFCBD5E1))
                        // Slit & breather hole
                        drawLine(
                            color = nibColor,
                            start = androidx.compose.ui.geometry.Offset(cx, h * 0.06f),
                            end = androidx.compose.ui.geometry.Offset(cx, h * 0.38f),
                            strokeWidth = 2.2f
                        )
                        drawCircle(
                            color = nibColor,
                            radius = 2.4f,
                            center = androidx.compose.ui.geometry.Offset(cx, h * 0.40f)
                        )
                        // Barrel with colored ink indicator strip
                        drawRoundRect(
                            color = Color(0xFFF1F5F9),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.24f, h * 0.62f),
                            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.38f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                        )
                        drawRoundRect(
                            color = nibColor,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - 2.2f, h * 0.68f),
                            size = androidx.compose.ui.geometry.Size(4.4f, h * 0.26f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                        )
                    }
                    AnnotationToolType.PEN -> {
                        // Precision Dynamic Gel/Roller Pen
                        val tipPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.06f)
                            lineTo(cx - w * 0.22f, h * 0.50f)
                            lineTo(cx + w * 0.22f, h * 0.50f)
                            close()
                        }
                        drawPath(tipPath, color = nibColor)
                        drawRoundRect(
                            color = Color(0xFFF1F5F9),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.24f, h * 0.50f),
                            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.50f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                        drawCircle(
                            color = nibColor,
                            radius = 2.8f,
                            center = androidx.compose.ui.geometry.Offset(cx, h * 0.72f)
                        )
                    }
                    AnnotationToolType.MARKER -> {
                        // Soft Artist Brush Marker (Screenshot 2 blue tapered brush)
                        val brushPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.04f)
                            quadraticTo(cx - w * 0.24f, h * 0.30f, cx - w * 0.18f, h * 0.52f)
                            lineTo(cx + w * 0.18f, h * 0.52f)
                            quadraticTo(cx + w * 0.24f, h * 0.30f, cx, h * 0.04f)
                            close()
                        }
                        drawPath(brushPath, color = nibColor)
                        drawRoundRect(
                            color = Color(0xFFF1F5F9),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.25f, h * 0.52f),
                            size = androidx.compose.ui.geometry.Size(w * 0.50f, h * 0.48f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                    }
                    AnnotationToolType.HIGHLIGHTER -> {
                        // Angled Chisel Highlighter Tip (Screenshot 2 orange chisel marker)
                        val chiselPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx - w * 0.22f, h * 0.22f)
                            lineTo(cx + w * 0.22f, h * 0.08f)
                            lineTo(cx + w * 0.22f, h * 0.46f)
                            lineTo(cx - w * 0.22f, h * 0.46f)
                            close()
                        }
                        drawPath(chiselPath, color = nibColor.copy(alpha = 0.85f))
                        drawRoundRect(
                            color = Color(0xFFF1F5F9),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.30f, h * 0.46f),
                            size = androidx.compose.ui.geometry.Size(w * 0.60f, h * 0.54f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                        drawCircle(
                            color = nibColor,
                            radius = 2.6f,
                            center = androidx.compose.ui.geometry.Offset(cx, h * 0.74f)
                        )
                    }
                    AnnotationToolType.ERASER -> {
                        // Rounded White Physical Block / Glass Globe Eraser
                        drawRoundRect(
                            color = Color(0xFFE2E8F0),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.34f, h * 0.12f),
                            size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.86f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                        )
                        drawCircle(
                            color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                            radius = w * 0.18f,
                            center = androidx.compose.ui.geometry.Offset(cx, h * 0.48f)
                        )
                    }
                    AnnotationToolType.SELECT -> {
                        // Google Keep Dashed Marquee Selection Box with Blue Corner Squares
                        val left = cx - w * 0.32f
                        val top = h * 0.18f
                        val boxW = w * 0.64f
                        val boxH = h * 0.62f
                        drawRect(
                            color = Color(0xFF2563EB),
                            topLeft = androidx.compose.ui.geometry.Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(boxW, boxH),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 2.2f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                            )
                        )
                        val sq = 4.6f
                        drawRect(Color(0xFF2563EB), androidx.compose.ui.geometry.Offset(left - sq * 0.5f, top - sq * 0.5f), androidx.compose.ui.geometry.Size(sq, sq))
                        drawRect(Color(0xFF2563EB), androidx.compose.ui.geometry.Offset(left + boxW - sq * 0.5f, top - sq * 0.5f), androidx.compose.ui.geometry.Size(sq, sq))
                        drawRect(Color(0xFF2563EB), androidx.compose.ui.geometry.Offset(left - sq * 0.5f, top + boxH - sq * 0.5f), androidx.compose.ui.geometry.Size(sq, sq))
                        drawRect(Color(0xFF2563EB), androidx.compose.ui.geometry.Offset(left + boxW - sq * 0.5f, top + boxH - sq * 0.5f), androidx.compose.ui.geometry.Size(sq, sq))
                    }
                    AnnotationToolType.PINPOINT_PEN -> {
                        // Ultra-fine Micro-Needle Drafting Nib (0.25mm technical collar)
                        drawLine(
                            color = nibColor,
                            start = androidx.compose.ui.geometry.Offset(cx, h * 0.03f),
                            end = androidx.compose.ui.geometry.Offset(cx, h * 0.26f),
                            strokeWidth = 2.2f
                        )
                        drawRoundRect(
                            color = Color(0xFF94A3B8),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.14f, h * 0.26f),
                            size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.20f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                        )
                        drawRoundRect(
                            color = Color(0xFF1E293B),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.20f, h * 0.46f),
                            size = androidx.compose.ui.geometry.Size(w * 0.40f, h * 0.54f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                        drawCircle(color = nibColor, radius = 2.4f, center = androidx.compose.ui.geometry.Offset(cx, h * 0.74f))
                    }
                    AnnotationToolType.BALLPOINT_PEN -> {
                        // Sleek Metal Cone Ballpoint with Colored Grip
                        val cone = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.06f)
                            lineTo(cx - w * 0.18f, h * 0.40f)
                            lineTo(cx + w * 0.18f, h * 0.40f)
                            close()
                        }
                        drawPath(cone, color = Color(0xFFCBD5E1))
                        drawCircle(color = nibColor, radius = 2.5f, center = androidx.compose.ui.geometry.Offset(cx, h * 0.07f))
                        drawRoundRect(
                            color = nibColor,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.22f, h * 0.40f),
                            size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.60f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                    }
                    AnnotationToolType.GEL_PEN -> {
                        // Vivid Translucent Gel Ink Tube
                        val tipPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.05f)
                            lineTo(cx - w * 0.20f, h * 0.42f)
                            lineTo(cx + w * 0.20f, h * 0.42f)
                            close()
                        }
                        drawPath(tipPath, color = nibColor)
                        drawRoundRect(
                            color = Color(0xFFE0F2FE),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.24f, h * 0.42f),
                            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.58f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = nibColor.copy(alpha = 0.85f),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.11f, h * 0.48f),
                            size = androidx.compose.ui.geometry.Size(w * 0.22f, h * 0.46f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                        )
                    }
                    AnnotationToolType.ROLLERBALL_PEN -> {
                        // Fluid Wet Rollerball Nib with Chrome Band
                        val tip = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.05f)
                            lineTo(cx - w * 0.19f, h * 0.46f)
                            lineTo(cx + w * 0.19f, h * 0.46f)
                            close()
                        }
                        drawPath(tip, color = nibColor)
                        drawRoundRect(
                            color = Color(0xFF94A3B8),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.24f, h * 0.46f),
                            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.11f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                        )
                        drawRoundRect(
                            color = Color(0xFF334155),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.24f, h * 0.57f),
                            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.43f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                    }
                    AnnotationToolType.BRUSH_PEN -> {
                        // Tapered Calligraphic Brush Bristles
                        val bristles = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.02f)
                            quadraticTo(cx - w * 0.30f, h * 0.32f, cx - w * 0.18f, h * 0.52f)
                            lineTo(cx + w * 0.18f, h * 0.52f)
                            quadraticTo(cx + w * 0.30f, h * 0.32f, cx, h * 0.02f)
                            close()
                        }
                        drawPath(bristles, color = nibColor)
                        drawRoundRect(
                            color = Color(0xFFD97706),
                            topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.22f, h * 0.52f),
                            size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.48f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                        )
                    }
                    AnnotationToolType.STICKY_NOTE -> {
                        // Folded-Corner Sticky Note Icon
                        val notePath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx - w * 0.32f, h * 0.16f)
                            lineTo(cx + w * 0.32f, h * 0.16f)
                            lineTo(cx + w * 0.32f, h * 0.64f)
                            lineTo(cx + w * 0.10f, h * 0.84f)
                            lineTo(cx - w * 0.32f, h * 0.84f)
                            close()
                        }
                        drawPath(notePath, color = Color(0xFFFEF08A))
                        val foldPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx + w * 0.10f, h * 0.84f)
                            lineTo(cx + w * 0.10f, h * 0.64f)
                            lineTo(cx + w * 0.32f, h * 0.64f)
                            close()
                        }
                        drawPath(foldPath, color = Color(0xFFEAB308))
                    }
                    else -> {
                        // Smart Geometric Shape Triangle
                        val tri = androidx.compose.ui.graphics.Path().apply {
                            moveTo(cx, h * 0.16f)
                            lineTo(cx - w * 0.32f, h * 0.78f)
                            lineTo(cx + w * 0.32f, h * 0.78f)
                            close()
                        }
                        drawPath(
                            path = tri,
                            color = nibColor,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f)
                        )
                    }
                }
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
    }
}

