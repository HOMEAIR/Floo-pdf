package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.editor.AssetBrushStroke
import com.example.editor.AssetInkMode
import com.example.editor.AssetKind
import com.example.editor.AssetRefineConfig
import com.example.editor.BgRemovalMode
import com.example.editor.TransparentAssetProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

private enum class PreviewBackdrop(val label: String) {
    CHECKER("Transparent"),
    WHITE_PAPER("White PDF"),
    SEPIA_PAPER("Book Sepia"),
    DARK_CHECK("Dark Check")
}

private enum class BrushToolMode {
    NONE,
    ERASE,
    RESTORE
}

/**
 * Full-Screen Modern Transparent Background Remover & Refine Editor Studio
 * for manually uploaded PDF Stamps & Signatures.
 */
@Composable
fun TransparentAssetEditorDialog(
    imageUri: Uri,
    kind: AssetKind,
    onSavedTransparentPng: (file: File, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullSourceBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var previewSourceBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var processedPreviewBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var isLoadingSource by remember(imageUri) { mutableStateOf(true) }
    var isSavingPng by remember { mutableStateOf(false) }

    var assetLabel by remember(imageUri, kind) { mutableStateOf(kind.defaultLabel) }
    var config by remember(imageUri, kind) {
        mutableStateOf(
            AssetRefineConfig(
                bgMode = BgRemovalMode.SMART_PAPER,
                threshold = if (kind == AssetKind.SIGNATURE) 0.54f else 0.52f,
                edgeSoftness = 0.25f,
                inkBoldness = if (kind == AssetKind.SIGNATURE) 1.24f else 1.15f,
                inkMode = AssetInkMode.ORIGINAL,
                despeckleClean = true,
                autoTrimMargins = true
            )
        )
    }

    var backdrop by remember { mutableStateOf(PreviewBackdrop.CHECKER) }
    var brushMode by remember { mutableStateOf(BrushToolMode.NONE) }
    var brushRadiusNorm by remember { mutableFloatStateOf(0.045f) }
    var showCropSliders by remember { mutableStateOf(false) }

    val liveBrushPoints = remember { mutableStateListOf<Pair<Float, Float>>() }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    // 1. Decode high-res source + fast 640px preview bitmap asynchronously
    LaunchedEffect(imageUri) {
        isLoadingSource = true
        val decoded = withContext(Dispatchers.IO) {
            TransparentAssetProcessor.decodeUriForEditor(context, imageUri, maxDimPx = 1400)
        }
        fullSourceBitmap = decoded
        previewSourceBitmap = decoded?.let {
            withContext(Dispatchers.Default) {
                TransparentAssetProcessor.downscaleIfNeeded(it, 640)
            }
        }
        isLoadingSource = false
    }

    // 2. Live real-time transparent background removal preview whenever any slider/brush changes
    LaunchedEffect(previewSourceBitmap, config) {
        val src = previewSourceBitmap ?: return@LaunchedEffect
        val updated = withContext(Dispatchers.Default) {
            TransparentAssetProcessor.processTransparentAsset(
                source = src,
                config = config,
                applyAutoTrim = false
            )
        }
        processedPreviewBitmap = updated
    }

    Dialog(
        onDismissRequest = { if (!isSavingPng) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // ==================== TOP STUDIO HEADER ====================
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { if (!isSavingPng) onDismiss() },
                                modifier = Modifier.testTag("bg_studio_close_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close studio")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${kind.title} BG Remover Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (brushMode == BrushToolMode.NONE) {
                                        "Transparent PNG • Auto Halo Clean"
                                    } else if (brushMode == BrushToolMode.ERASE) {
                                        "Drag finger on image to Erase pixels"
                                    } else {
                                        "Drag finger on image to Restore ink"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (brushMode == BrushToolMode.NONE) MaterialTheme.colorScheme.primary else Color(0xFFE11D48),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (config.brushStrokes.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        config = config.copy(brushStrokes = config.brushStrokes.dropLast(1))
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo brush",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    brushMode = BrushToolMode.NONE
                                    showCropSliders = false
                                    config = AssetRefineConfig(
                                        bgMode = BgRemovalMode.SMART_PAPER,
                                        threshold = if (kind == AssetKind.SIGNATURE) 0.54f else 0.52f,
                                        edgeSoftness = 0.25f,
                                        inkBoldness = if (kind == AssetKind.SIGNATURE) 1.24f else 1.15f
                                    )
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset edits", modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Button(
                                onClick = {
                                    val fullSrc = fullSourceBitmap ?: return@Button
                                    isSavingPng = true
                                    scope.launch {
                                        val savedFile = withContext(Dispatchers.Default) {
                                            val finalPng = TransparentAssetProcessor.processTransparentAsset(
                                                source = fullSrc,
                                                config = config,
                                                applyAutoTrim = true
                                            )
                                            TransparentAssetProcessor.saveTransparentAssetPng(
                                                context = context,
                                                bitmap = finalPng,
                                                kind = kind,
                                                customName = assetLabel
                                            )
                                        }
                                        isSavingPng = false
                                        onSavedTransparentPng(savedFile, assetLabel.trim().ifBlank { kind.defaultLabel })
                                    }
                                },
                                enabled = !isLoadingSource && !isSavingPng && fullSourceBitmap != null,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("bg_studio_save_button")
                            ) {
                                if (isSavingPng) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Save PNG", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                // ==================== LIVE TRANSPARENT PREVIEW STAGE ====================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = if (brushMode != BrushToolMode.NONE) 2.dp else 1.dp,
                            color = if (brushMode != BrushToolMode.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .onSizeChanged { stageSize = it },
                    contentAlignment = Alignment.Center
                ) {
                    // Backdrop layer (Checkerboard / Paper / Sepia / Dark Night)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        when (backdrop) {
                            PreviewBackdrop.CHECKER -> {
                                val cell = 14.dp.toPx()
                                val light = Color(0xFFF3F4F6)
                                val dark = Color(0xFFD1D5DB)
                                drawRect(light)
                                var row = 0
                                var y = 0f
                                while (y < size.height) {
                                    var col = row % 2
                                    var x = col * cell
                                    while (x < size.width) {
                                        drawRect(
                                            color = dark,
                                            topLeft = Offset(x, y),
                                            size = Size(min(cell, size.width - x), min(cell, size.height - y))
                                        )
                                        x += cell * 2f
                                    }
                                    y += cell
                                    row++
                                }
                            }
                            PreviewBackdrop.WHITE_PAPER -> drawRect(Color(0xFFFFFFFF))
                            PreviewBackdrop.SEPIA_PAPER -> drawRect(Color(0xFFE7D9BE))
                            PreviewBackdrop.DARK_CHECK -> drawRect(Color(0xFF141820))
                        }
                    }

                    val bmp = processedPreviewBitmap
                    if (isLoadingSource) {
                        CircularProgressIndicator()
                    } else if (bmp != null && !bmp.isRecycled) {
                        // Compute exact fitted image rectangle inside stage so manual brush coordinates map 1:1 to pixels!
                        val stageW = stageSize.width.toFloat().coerceAtLeast(1f)
                        val stageH = stageSize.height.toFloat().coerceAtLeast(1f)
                        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                        val stageAspect = stageW / stageH
                        val fitW: Float
                        val fitH: Float
                        if (bmpAspect > stageAspect) {
                            fitW = stageW * 0.92f
                            fitH = fitW / bmpAspect
                        } else {
                            fitH = stageH * 0.92f
                            fitW = fitH * bmpAspect
                        }
                        val imgLeft = (stageW - fitW) * 0.5f
                        val imgTop = (stageH - fitH) * 0.5f

                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Transparent ${kind.title} preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                        )

                        // Interactive Manual Erase / Restore Brush Overlay
                        if (brushMode != BrushToolMode.NONE) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(brushMode, brushRadiusNorm, imgLeft, imgTop, fitW, fitH) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            liveBrushPoints.clear()
                                            fun toNorm(p: Offset): Pair<Float, Float> {
                                                val nx = ((p.x - imgLeft) / fitW.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                val ny = ((p.y - imgTop) / fitH.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                return nx to ny
                                            }
                                            liveBrushPoints.add(toNorm(down.position))
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val c = ev.changes.firstOrNull() ?: break
                                                if (!c.pressed) {
                                                    c.consume()
                                                    break
                                                }
                                                c.consume()
                                                liveBrushPoints.add(toNorm(c.position))
                                            }
                                            if (liveBrushPoints.isNotEmpty()) {
                                                val committed = AssetBrushStroke(
                                                    points = liveBrushPoints.toList(),
                                                    radiusNorm = brushRadiusNorm,
                                                    isRestore = brushMode == BrushToolMode.RESTORE
                                                )
                                                config = config.copy(brushStrokes = config.brushStrokes + committed)
                                            }
                                            liveBrushPoints.clear()
                                        }
                                    }
                            ) {
                                if (liveBrushPoints.isNotEmpty()) {
                                    val strokeColor = if (brushMode == BrushToolMode.RESTORE) {
                                        Color(0xFF10B981).copy(alpha = 0.55f)
                                    } else {
                                        Color(0xFFEF4444).copy(alpha = 0.55f)
                                    }
                                    val radiusPx = brushRadiusNorm * maxOf(fitW, fitH)
                                    if (liveBrushPoints.size == 1) {
                                        val pt = liveBrushPoints.first()
                                        drawCircle(
                                            color = strokeColor,
                                            radius = radiusPx,
                                            center = Offset(imgLeft + pt.first * fitW, imgTop + pt.second * fitH)
                                        )
                                    } else {
                                        val path = Path().apply {
                                            moveTo(imgLeft + liveBrushPoints[0].first * fitW, imgTop + liveBrushPoints[0].second * fitH)
                                            for (i in 1 until liveBrushPoints.size) {
                                                lineTo(imgLeft + liveBrushPoints[i].first * fitW, imgTop + liveBrushPoints[i].second * fitH)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = strokeColor,
                                            style = Stroke(width = radiusPx * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Unable to decode selected image",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Floating Preview Backdrop Switcher Pills (Top-Left of stage)
                    LazyRow(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(PreviewBackdrop.entries) { bgOpt ->
                            val selected = backdrop == bgOpt
                            Surface(
                                onClick = { backdrop = bgOpt },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.62f)
                            ) {
                                Text(
                                    text = bgOpt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // ==================== PRO CONTROLS & REFINE DOCK ====================
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.54f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Background Removal Engine Mode Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BgRemovalMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = config.bgMode == mode,
                                    onClick = { config = config.copy(bgMode = mode) },
                                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                    leadingIcon = if (mode == BgRemovalMode.SMART_PAPER) {
                                        { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 2. Manual Brush & Quick Transform Toolbar
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = brushMode == BrushToolMode.ERASE,
                                    onClick = {
                                        brushMode = if (brushMode == BrushToolMode.ERASE) BrushToolMode.NONE else BrushToolMode.ERASE
                                    },
                                    label = { Text("Erase Brush", maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = brushMode == BrushToolMode.RESTORE,
                                    onClick = {
                                        brushMode = if (brushMode == BrushToolMode.RESTORE) BrushToolMode.NONE else BrushToolMode.RESTORE
                                    },
                                    label = { Text("Restore", maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        config = config.copy(
                                            rotationDegrees = (config.rotationDegrees + 90) % 360,
                                            brushStrokes = emptyList()
                                        )
                                    },
                                    label = { Text("Rotate 90°", maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showCropSliders,
                                    onClick = { showCropSliders = !showCropSliders },
                                    label = { Text("Crop Edges", maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                )
                            }
                        }

                        // Brush Size Slider when Erase/Restore brush is active
                        AnimatedVisibility(visible = brushMode != BrushToolMode.NONE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Brush Size",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(86.dp)
                                )
                                Slider(
                                    value = brushRadiusNorm,
                                    onValueChange = { brushRadiusNorm = it },
                                    valueRange = 0.015f..0.12f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Optional 4-Edge Manual Crop Sliders
                        AnimatedVisibility(visible = showCropSliders) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    CompactRefineSlider(
                                        label = "Trim Left",
                                        value = config.cropLeft,
                                        range = 0f..0.45f,
                                        valueLabel = "${(config.cropLeft * 100).toInt()}%",
                                        onValueChange = { config = config.copy(cropLeft = it, brushStrokes = emptyList()) }
                                    )
                                    CompactRefineSlider(
                                        label = "Trim Right",
                                        value = 1f - config.cropRight,
                                        range = 0f..0.45f,
                                        valueLabel = "${((1f - config.cropRight) * 100).toInt()}%",
                                        onValueChange = { config = config.copy(cropRight = 1f - it, brushStrokes = emptyList()) }
                                    )
                                    CompactRefineSlider(
                                        label = "Trim Top",
                                        value = config.cropTop,
                                        range = 0f..0.45f,
                                        valueLabel = "${(config.cropTop * 100).toInt()}%",
                                        onValueChange = { config = config.copy(cropTop = it, brushStrokes = emptyList()) }
                                    )
                                    CompactRefineSlider(
                                        label = "Trim Bottom",
                                        value = 1f - config.cropBottom,
                                        range = 0f..0.45f,
                                        valueLabel = "${((1f - config.cropBottom) * 100).toInt()}%",
                                        onValueChange = { config = config.copy(cropBottom = 1f - it, brushStrokes = emptyList()) }
                                    )
                                }
                            }
                        }

                        // 3. Precision BG Removal & Ink Quality Sliders
                        if (config.bgMode != BgRemovalMode.KEEP_ORIGINAL) {
                            CompactRefineSlider(
                                label = "BG Remove",
                                value = config.threshold,
                                range = 0.08f..0.92f,
                                valueLabel = "${(config.threshold * 100).toInt()}%",
                                onValueChange = { config = config.copy(threshold = it) }
                            )
                            CompactRefineSlider(
                                label = "Edge Smooth",
                                value = config.edgeSoftness,
                                range = 0.04f..0.72f,
                                valueLabel = "${(config.edgeSoftness * 100).toInt()}%",
                                onValueChange = { config = config.copy(edgeSoftness = it) }
                            )
                        }
                        CompactRefineSlider(
                            label = "Ink Boldness",
                            value = config.inkBoldness,
                            range = 0.70f..2.10f,
                            valueLabel = "${(config.inkBoldness * 100).toInt()}%",
                            onValueChange = { config = config.copy(inkBoldness = it) }
                        )

                        // 4. Ink Color Recolor Swatches
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Ink Color Finish",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssetInkMode.entries) { inkOpt ->
                                    val selected = config.inkMode == inkOpt
                                    Surface(
                                        onClick = { config = config.copy(inkMode = inkOpt) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (inkOpt.tintArgb != null) Color(inkOpt.tintArgb)
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                            )
                                            Text(
                                                text = inkOpt.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Smart Clean & Auto-Trim Switches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Clean Noise", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                Switch(
                                    checked = config.despeckleClean,
                                    onCheckedChange = { config = config.copy(despeckleClean = it) }
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Auto-Trim", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                Switch(
                                    checked = config.autoTrimMargins,
                                    onCheckedChange = { config = config.copy(autoTrimMargins = it) }
                                )
                            }
                        }

                        // 6. Custom Name Field
                        OutlinedTextField(
                            value = assetLabel,
                            onValueChange = { assetLabel = it },
                            label = { Text("${kind.title} Name", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRefineSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(86.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(40.dp)
        )
    }
}
