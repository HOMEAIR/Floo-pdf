package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.PdfMarginOption
import com.example.converter.PdfPageSizeOption
import com.example.converter.PdfQualityOption
import com.example.converter.ScannerFilterMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToPdfScreen(
    viewModel: FolioViewModel,
    pages: List<EditableImagePage>,
    onRequestPickImages: () -> Unit,
    onRequestCameraCapture: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var outputTitle by remember { mutableStateOf("Scanned Document") }
    var selectedPageIndex by remember(pages.size) {
        mutableIntStateOf((pages.size - 1).coerceAtLeast(0))
    }
    var pageSizeOption by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var marginOption by remember { mutableStateOf(PdfMarginOption.SMALL) }
    var isLandscape by remember { mutableStateOf(false) }
    var qualityOption by remember { mutableStateOf(PdfQualityOption.HIGH) }

    val activePage = pages.getOrNull(selectedPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
    val previewBitmap = remember(activePage) {
        activePage?.let { DocumentConverters.processImagePage(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("img_to_pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Scan & Image to PDF",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        viewModel.exportImagesToPdfDocument(
                            title = outputTitle,
                            pageSize = pageSizeOption,
                            margin = marginOption,
                            isLandscape = isLandscape,
                            quality = qualityOption
                        )
                    },
                    enabled = pages.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("export_images_to_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save (${pages.size})", maxLines = 1, softWrap = false)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Source Capture & Import Actions (Live Batch Scanner + Gallery + System Camera)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Button(
                        onClick = { viewModel.navigateToScreen(AppScreen.DOCUMENT_SCANNER) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("open_live_scanner_button")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live Scanner", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestPickImages,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("pick_gallery_images_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Photos", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestCameraCapture,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("camera_capture_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quick Shot", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { viewModel.addSampleScannedImagePage() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_sample_scan_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+Demo", maxLines = 1, softWrap = false)
                    }
                }
            }

            if (pages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Use Live Scanner for single or batch document scans, apply crisp B&W or Magic Color filters, or import photos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (activePage != null && previewBitmap != null) {
                // Live Processed Image Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1C1917))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Processed Page Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Page ${selectedPageIndex + 1}/${pages.size} • ${activePage.filterMode.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Scanner Filter Mode Strip (B&W Scan, Magic Color, Grayscale, Lighten, Original)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Scanner Filter",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (pages.size > 1) {
                        TextButton(
                            onClick = { viewModel.applyFilterToAllImagePages(activePage.filterMode) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Apply to All", maxLines = 1, softWrap = false)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ScannerFilterMode.entries) { filter ->
                        FilterChip(
                            selected = activePage.filterMode == filter,
                            onClick = {
                                viewModel.updateEditableImagePage(activePage.copy(filterMode = filter))
                            },
                            label = { Text(filter.displayName, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("scan_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Page Reordering Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(pages, key = { _, it -> it.id }) { idx, page ->
                        val isSelected = idx == selectedPageIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(84.dp)
                                .clickable { selectedPageIndex = idx }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(74.dp, 94.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            ) {
                                Image(
                                    bitmap = page.rawBitmap.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.moveImagePage(idx, -1)
                                        selectedPageIndex = (idx - 1).coerceAtLeast(0)
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Move left", modifier = Modifier.size(12.dp))
                                }
                                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                IconButton(
                                    onClick = {
                                        viewModel.moveImagePage(idx, 1)
                                        selectedPageIndex = (idx + 1).coerceAtMost(pages.size - 1)
                                    },
                                    enabled = idx < pages.size - 1,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Default.ArrowForwardIos, contentDescription = "Move right", modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                // Image Processing Actions for Selected Page
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = activePage.autoEdgeCrop,
                            onClick = {
                                viewModel.updateEditableImagePage(
                                    activePage.copy(autoEdgeCrop = !activePage.autoEdgeCrop)
                                )
                            },
                            label = { Text("Auto Crop", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("auto_edge_crop_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activePage.removeBackground,
                            onClick = {
                                viewModel.updateEditableImagePage(
                                    activePage.copy(removeBackground = !activePage.removeBackground)
                                )
                            },
                            label = { Text("Clean Paper", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("clean_bg_chip")
                        )
                    }
                    item {
                        IconButton(
                            onClick = {
                                viewModel.updateEditableImagePage(
                                    activePage.copy(rotationDegrees = (activePage.rotationDegrees + 90) % 360)
                                )
                            }
                        ) {
                            Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90°")
                        }
                    }
                    item {
                        IconButton(
                            onClick = {
                                viewModel.removeImagePage(activePage.id)
                                selectedPageIndex = (selectedPageIndex - 1).coerceAtLeast(0)
                            }
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Remove page",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Brightness, Contrast & Manual Crop Sliders
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Brightness", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.width(84.dp))
                        Slider(
                            value = activePage.brightness,
                            onValueChange = {
                                viewModel.updateEditableImagePage(activePage.copy(brightness = it))
                            },
                            valueRange = -70f..70f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Contrast", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.width(84.dp))
                        Slider(
                            value = activePage.contrast,
                            onValueChange = {
                                viewModel.updateEditableImagePage(activePage.copy(contrast = it))
                            },
                            valueRange = 0.6f..1.8f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Crop Edge", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.width(84.dp))
                        Slider(
                            value = activePage.cropInsetFraction,
                            onValueChange = {
                                viewModel.updateEditableImagePage(activePage.copy(cropInsetFraction = it))
                            },
                            valueRange = 0f..0.22f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider()

            // PDF Output Configuration
            OutlinedTextField(
                value = outputTitle,
                onValueChange = { outputTitle = it },
                label = { Text("Output PDF Title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("image_pdf_title_input")
            )

            Text("Page Size & Orientation", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfPageSizeOption.entries) { opt ->
                    FilterChip(
                        selected = pageSizeOption == opt,
                        onClick = { pageSizeOption = opt },
                        label = { Text(opt.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

            Text("Page Margins", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfMarginOption.entries) { m ->
                    FilterChip(
                        selected = marginOption == m,
                        onClick = { marginOption = m },
                        label = { Text(m.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Text("Export PDF Quality", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfQualityOption.entries) { q ->
                    FilterChip(
                        selected = qualityOption == q,
                        onClick = { qualityOption = q },
                        label = { Text(q.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
