package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.converter.DocumentConverters
import com.example.converter.DocumentStampOption
import com.example.converter.EditableImagePage
import com.example.converter.PdfMarginOption
import com.example.converter.PdfPageSizeOption
import com.example.converter.PdfQualityOption
import com.example.converter.PerspectiveQuad
import com.example.converter.ScannerFilterMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ImageToPdfScreen(
    viewModel: FolioViewModel,
    pages: List<EditableImagePage>,
    onRequestPickImages: () -> Unit,
    onRequestCameraCapture: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var outputTitle by remember { mutableStateOf("Scanned Document") }
    var pageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var margin by remember { mutableStateOf(PdfMarginOption.NARROW) }
    var isLandscape by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(PdfQualityOption.HIGH) }
    var showOriginalCompare by remember { mutableStateOf(false) }
    var showManualCropPanel by remember { mutableStateOf(false) }
    var showPerspectivePanel by remember { mutableStateOf(false) }
    var showStampPanel by remember { mutableStateOf(false) }

    val safeIndex = selectedIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val selectedPage = pages.getOrNull(safeIndex)

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        selectedPage?.id,
        selectedPage?.rotationDegrees,
        selectedPage?.flipHorizontal,
        selectedPage?.brightness,
        selectedPage?.contrast,
        selectedPage?.sharpen,
        selectedPage?.deblur,
        selectedPage?.autoEdgeCrop,
        selectedPage?.cropLeft,
        selectedPage?.cropTop,
        selectedPage?.cropRight,
        selectedPage?.cropBottom,
        selectedPage?.perspectiveQuad,
        selectedPage?.stampOption,
        selectedPage?.customWatermarkText,
        selectedPage?.filterMode,
        showOriginalCompare
    ) {
        previewBitmap = if (selectedPage != null) {
            withContext(Dispatchers.Default) {
                if (showOriginalCompare) {
                    selectedPage.rawBitmap
                } else {
                    DocumentConverters.renderProcessedBitmap(selectedPage, previewMaxDim = 1100)
                }
            }
        } else null
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("img_pdf_back")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "Pro Scan Studio",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.exportImagesToPdfDocument(
                                title = outputTitle,
                                pageSize = pageSize,
                                margin = margin,
                                isLandscape = isLandscape,
                                quality = quality
                            )
                        },
                        enabled = pages.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("export_images_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pages.isEmpty()) "Save PDF" else "Save (${pages.size})",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Colorful Top Capture & Import Action Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Button(
                        onClick = { viewModel.navigateToScreen(AppScreen.DOCUMENT_SCANNER) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                        modifier = Modifier.testTag("open_live_scanner_button")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Live Scanner", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestPickImages,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                        modifier = Modifier.testTag("pick_gallery_images_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color(0xFFE11D48), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import 500+ Photos", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestCameraCapture,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                        modifier = Modifier.testTag("capture_camera_image_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quick Photo", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Empty State or Live Scanner Workbench
            if (selectedPage == null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF059669).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Pro Document & Book Scanner",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { viewModel.addSampleScannedImagePage() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("add_sample_scan_button")
                        ) {
                            Text("Try Sample Scan Page", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                // Live Scanner Preview Frame with Before/After Compare Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected scanned page preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                    }

                    // Top-Left Page & Filter Badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.70f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Page ${safeIndex + 1}/${pages.size} (Max ${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}) • ${if (showOriginalCompare) "Original" else "${selectedPage.filterMode.displayName} • Deblur ${(selectedPage.deblur * 100).toInt()}%"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    // Top-Right Before / After Compare Toggle
                    Surface(
                        onClick = { showOriginalCompare = !showOriginalCompare },
                        shape = RoundedCornerShape(8.dp),
                        color = if (showOriginalCompare) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.70f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .testTag("scan_compare_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                contentDescription = "Compare before and after",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (showOriginalCompare) "Before" else "Compare",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // 7 Pro Scanner Filter Presets (with Anti-Shadow & Adaptive B&W Pro!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pro Scanner Filter", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                    if (pages.size > 1) {
                        TextButton(
                            onClick = { viewModel.applyAllEnhancementsToAllPages(selectedPage) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("apply_filter_all_pages")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync All (${pages.size})", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ScannerFilterMode.entries) { filter ->
                        val isSel = selectedPage.filterMode == filter
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(filterMode = filter))
                            },
                            label = { Text(filter.displayName, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("scan_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Reorderable Multi-Page Thumbnail Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(pages, key = { _, item -> item.id }) { idx, page ->
                        val isSelected = idx == safeIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(66.dp, 86.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedIndex = idx }
                            ) {
                                Image(
                                    bitmap = page.rawBitmap.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        viewModel.moveImagePage(idx, -1)
                                        if (idx > 0) selectedIndex = idx - 1
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Move left", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.moveImagePage(idx, 1)
                                        if (idx < pages.lastIndex) selectedIndex = idx + 1
                                    },
                                    enabled = idx < pages.lastIndex,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Move right", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // CamScanner Pro Geometry, 4-Corner Perspective, Book Split, ID A4 Merge & Stamp Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val hasCustomQuad = !selectedPage.perspectiveQuad.isFullFrame
                        FilterChip(
                            selected = showPerspectivePanel || hasCustomQuad,
                            onClick = { showPerspectivePanel = !showPerspectivePanel },
                            label = { Text("4-Corner Dewarp", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("toggle_perspective_quad_panel")
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedPage.autoEdgeCrop,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(autoEdgeCrop = !selectedPage.autoEdgeCrop))
                            },
                            label = { Text("Auto Crop", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("toggle_auto_crop_button")
                        )
                    }
                    item {
                        val hasManualCrop = selectedPage.cropLeft > 0f || selectedPage.cropRight > 0f ||
                            selectedPage.cropTop > 0f || selectedPage.cropBottom > 0f
                        FilterChip(
                            selected = showManualCropPanel || hasManualCrop,
                            onClick = { showManualCropPanel = !showManualCropPanel },
                            label = { Text("Trim Edges", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("toggle_manual_crop_panel")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.splitSelectedPageAsBookSpread(selectedPage, rightToLeft = false) },
                            label = { Text("Split Book (2P)", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("split_book_spread_button")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.mergePageWithNextAsIdCardOnA4(selectedPage) },
                            label = { Text("ID Front+Back A4", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("merge_id_card_a4_button")
                        )
                    }
                    item {
                        val hasStamp = selectedPage.stampOption != DocumentStampOption.NONE || selectedPage.customWatermarkText.isNotBlank()
                        FilterChip(
                            selected = showStampPanel || hasStamp,
                            onClick = { showStampPanel = !showStampPanel },
                            label = { Text("Stamp / Watermark", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("toggle_stamp_watermark_panel")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(rotationDegrees = (selectedPage.rotationDegrees + 270) % 360))
                            },
                            label = { Text("Left", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate left", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(rotationDegrees = (selectedPage.rotationDegrees + 90) % 360))
                            },
                            label = { Text("Right", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate right", modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("rotate_image_button")
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedPage.flipHorizontal,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(flipHorizontal = !selectedPage.flipHorizontal))
                            },
                            label = { Text("Flip", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Flip, contentDescription = "Flip horizontal", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.duplicateImagePage(selectedPage) },
                            label = { Text("Clone", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate page", modifier = Modifier.size(15.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.removeImagePage(selectedPage.id)
                                selectedIndex = (safeIndex - 1).coerceAtLeast(0)
                            },
                            label = { Text("Delete", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete page", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }

                // Expandable CamScanner 4-Corner Perspective Homography Dewarp Panel
                AnimatedVisibility(visible = showPerspectivePanel) {
                    val q = selectedPage.perspectiveQuad
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "4-Corner Magnetic Perspective Dewarp",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            showOriginalCompare = false
                                            viewModel.autoDetectPagePerspectiveQuad(selectedPage)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("auto_detect_quad_button")
                                    ) {
                                        Text("Auto Detect", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = {
                                            viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = PerspectiveQuad()))
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Full Page", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            CropEdgeSliderRow("Top-Left X", q.tlX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(tlX = v)))
                            }
                            CropEdgeSliderRow("Top-Right X", 1f - q.trX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(trX = (1f - v).coerceIn(0.55f, 1f))))
                            }
                            CropEdgeSliderRow("Bot-Left X", q.blX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(blX = v)))
                            }
                            CropEdgeSliderRow("Bot-Right X", 1f - q.brX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(brX = (1f - v).coerceIn(0.55f, 1f))))
                            }
                            Button(
                                onClick = { viewModel.applyPerspectiveDewarpPermanently(selectedPage) },
                                enabled = !q.isFullFrame,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("apply_perspective_dewarp_button")
                            ) {
                                Text("Flatten & Apply 4-Corner Dewarp")
                            }
                        }
                    }
                }

                // Expandable CamScanner Anti-Counterfeit Watermark & Official Stamp Panel
                AnimatedVisibility(visible = showStampPanel) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "CamScanner Official Stamp & Anti-Counterfeit Watermark",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DocumentStampOption.entries) { st ->
                                    FilterChip(
                                        selected = selectedPage.stampOption == st,
                                        onClick = {
                                            showOriginalCompare = false
                                            viewModel.updateEditableImagePage(selectedPage.copy(stampOption = st))
                                        },
                                        label = { Text(st.displayName, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = selectedPage.customWatermarkText,
                                onValueChange = { txt ->
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(customWatermarkText = txt))
                                },
                                label = { Text("Custom Anti-Counterfeit Watermark Text", maxLines = 1, softWrap = false) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Expandable 4-Side Manual Crop Trim Panel (ideal for trimming adjacent book pages!)
                AnimatedVisibility(visible = showManualCropPanel) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Crop, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("4-Side Precision Edge Trim", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.updateEditableImagePage(
                                            selectedPage.copy(cropLeft = 0f, cropRight = 0f, cropTop = 0f, cropBottom = 0f)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                            CropEdgeSliderRow("Left", selectedPage.cropLeft) { v ->
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(cropLeft = v))
                            }
                            CropEdgeSliderRow("Right", selectedPage.cropRight) { v ->
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(cropRight = v))
                            }
                            CropEdgeSliderRow("Top", selectedPage.cropTop) { v ->
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(cropTop = v))
                            }
                            CropEdgeSliderRow("Bottom", selectedPage.cropBottom) { v ->
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(selectedPage.copy(cropBottom = v))
                            }
                        }
                    }
                }

                // Studio Tone, Contrast, CamScanner HD Deblur & Text Sharpen Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("HD Deblur & Text Sharpness", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = selectedPage.deblur >= 0.95f && selectedPage.filterMode == ScannerFilterMode.BLACK_AND_WHITE,
                                    onClick = {
                                        showOriginalCompare = false
                                        viewModel.updateEditableImagePage(
                                            selectedPage.copy(
                                                filterMode = ScannerFilterMode.BLACK_AND_WHITE,
                                                deblur = 1.0f,
                                                sharpen = 0.88f,
                                                contrast = 1.16f,
                                                brightness = 0f
                                            )
                                        )
                                    },
                                    label = { Text("100% HD Deblur B&W", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                                    leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    modifier = Modifier.testTag("camscanner_max_deblur_bw_button")
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.updateEditableImagePage(
                                            selectedPage.copy(brightness = 0f, contrast = 1f, sharpen = 0.65f, deblur = 0.88f)
                                        )
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset adjustments", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "HD Deblur ${(selectedPage.deblur * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(96.dp)
                            )
                            Slider(
                                value = selectedPage.deblur,
                                onValueChange = {
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(deblur = it))
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f).testTag("scan_deblur_slider")
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Sharpen ${(selectedPage.sharpen * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(96.dp)
                            )
                            Slider(
                                value = selectedPage.sharpen,
                                onValueChange = {
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(sharpen = it))
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Brightness", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.width(96.dp))
                            Slider(
                                value = selectedPage.brightness,
                                onValueChange = {
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(brightness = it))
                                },
                                valueRange = -65f..65f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Contrast", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.width(96.dp))
                            Slider(
                                value = selectedPage.contrast,
                                onValueChange = {
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(contrast = it))
                                },
                                valueRange = 0.65f..1.75f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // PDF Output & Export Settings Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PDF Output Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )

                    OutlinedTextField(
                        value = outputTitle,
                        onValueChange = { outputTitle = it },
                        label = { Text("PDF File Name", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("image_pdf_title_input")
                    )

                    Text("Page Size", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PdfPageSizeOption.entries) { opt ->
                            FilterChip(
                                selected = pageSize == opt,
                                onClick = { pageSize = opt },
                                label = { Text(opt.displayName, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !isLandscape,
                            onClick = { isLandscape = false },
                            label = { Text("Portrait", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = isLandscape,
                            onClick = { isLandscape = true },
                            label = { Text("Landscape", maxLines = 1, softWrap = false) }
                        )
                    }

                    Text("Margins", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PdfMarginOption.entries) { m ->
                            FilterChip(
                                selected = margin == m,
                                onClick = { margin = m },
                                label = { Text(m.displayName, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Text("Compression & Sharpness", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PdfQualityOption.entries) { q ->
                            FilterChip(
                                selected = quality == q,
                                onClick = { quality = q },
                                label = { Text(q.displayName, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }

            // Guarantee full clearance above 3-button / gesture navigation bar
            Spacer(modifier = Modifier.height(12.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun CropEdgeSliderRow(
    label: String,
    value: Float,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label ${(value * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(78.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..0.40f,
            modifier = Modifier.weight(1f)
        )
    }
}
