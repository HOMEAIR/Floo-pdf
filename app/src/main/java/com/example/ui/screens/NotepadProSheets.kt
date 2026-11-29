package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AnnotationToolType
import com.example.editor.AutoCleanLanguageMode
import com.example.editor.MathNotesEvaluator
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
@Composable
fun FullScreenFloatingEditDock(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float = 4.5f,
    activeOpacity: Float = 1.0f,
    autoCleanEnabled: Boolean,
    autoStraightHighlight: Boolean,
    rulerOverlayVisible: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (AnnotationToolType) -> Unit,
    onSelectColor: (Int) -> Unit,
    onStrokeWidthChange: (Float) -> Unit = {},
    onOpacityChange: (Float) -> Unit = {},
    onToggleAutoClean: () -> Unit,
    onToggleAutoStraight: () -> Unit,
    onToggleRuler: () -> Unit,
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
        Triple(AnnotationToolType.PEN, "Pen", Icons.Default.Create),
        Triple(AnnotationToolType.PENCIL, "Pencil", Icons.Default.Edit),
        Triple(AnnotationToolType.HIGHLIGHTER, "Highlight", Icons.Default.Highlight),
        Triple(AnnotationToolType.MARKER, "Marker", Icons.Default.Brush),
        Triple(AnnotationToolType.ERASER, "Eraser", Icons.Default.CleaningServices)
    )

    val activeIcon = quickTools.firstOrNull { it.first == activeTool }?.third ?: Icons.Default.Edit

    if (isLandscape) {
        // LANDSCAPE FULL-SCREEN MODE: Sleek vertical side capsule & Left/Right side dock (NEVER at bottom!)
        val sideInset = if (onRightSide) WindowInsetsSides.End else WindowInsetsSides.Start
        Box(
            modifier = modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(sideInset + WindowInsetsSides.Vertical))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            if (!expanded) {
                Surface(
                    onClick = { expanded = true },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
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
                            shape = RoundedCornerShape(22.dp)
                        )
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
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeColorArgb))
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
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(120))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .width(208.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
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
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxHeight(0.92f)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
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
                                    onClick = onToggleRuler,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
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

                        // Column B: Vertical 16-Color Swatch Strip (when drawing tool active)
                        if (activeTool != AnnotationToolType.NONE && activeTool != AnnotationToolType.ERASER) {
                            LazyColumn(
                                modifier = Modifier.width(30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)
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
                                    onClick = onToggleRuler,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (rulerOverlayVisible) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rulerOverlayVisible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
                                        listOf(0, 25, 50, 75, 95, 99).forEach { pct ->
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
    laserPointerEnabled: Boolean,
    isNotebook: Boolean,
    onToggleAutoClean: () -> Unit,
    onSelectAutoCleanLanguage: (AutoCleanLanguageMode) -> Unit,
    onToggleAutoStraightHighlight: () -> Unit,
    onToggleAutoShapeSnap: () -> Unit,
    onToggleRuler: () -> Unit,
    onSelectRulerAngle: (Float) -> Unit,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ruler Angle:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    listOf(0f, 30f, 45f, 90f, 135f).forEach { deg ->
                        FilterChip(
                            selected = kotlin.math.abs(rulerAngleDeg - deg) < 1f,
                            onClick = { onSelectRulerAngle(deg) },
                            label = { Text("${deg.toInt()}°", maxLines = 1, softWrap = false) }
                        )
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
