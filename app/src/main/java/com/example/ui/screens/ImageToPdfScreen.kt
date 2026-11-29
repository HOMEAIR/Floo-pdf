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
import androidx.compose.ui.unit.dp
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.PdfMarginOption
import com.example.converter.PdfPageSizeOption
import com.example.converter.PdfQualityOption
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

    var outputTitle by remember { mutableStateOf("Optical Scan Portfolio") }
    var selectedPageIndex by remember(pages.size) {
        mutableIntStateOf((pages.size - 1).coerceAtLeast(0))
    }
    var pageSizeOption by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var marginOption by remember { mutableStateOf(PdfMarginOption.SMALL) }
    var isLandscape by remember { mutableStateOf(false) }
    var qualityOption by remember { mutableStateOf(PdfQualityOption.BALANCED) }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("img_to_pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Image to PDF Studio",
                        style = MaterialTheme.typography.headlineSmall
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
                    modifier = Modifier.testTag("export_images_to_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF (${pages.size})")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Source Capture & Import Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRequestPickImages,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("pick_gallery_images_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Photos")
                }

                OutlinedButton(
                    onClick = onRequestCameraCapture,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("camera_capture_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera")
                }

                OutlinedButton(
                    onClick = { viewModel.addSampleScannedImagePage() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_sample_scan_button")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+Sample")
                }
            }

            if (pages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Import JPG, PNG, or WebP images, use the Camera, or tap '+Sample' to test automatic edge detection and background removal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (activePage != null && previewBitmap != null) {
                // Live Processed Image Preview + Optical Controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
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
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Page ${selectedPageIndex + 1} of ${pages.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activePage.autoEdgeCrop,
                        onClick = {
                            viewModel.updateEditableImagePage(
                                activePage.copy(autoEdgeCrop = !activePage.autoEdgeCrop)
                            )
                        },
                        label = { Text("Auto Edge Crop") },
                        leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("auto_edge_crop_chip")
                    )

                    FilterChip(
                        selected = activePage.removeBackground,
                        onClick = {
                            viewModel.updateEditableImagePage(
                                activePage.copy(removeBackground = !activePage.removeBackground)
                            )
                        },
                        label = { Text("Clean Background") },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("clean_bg_chip")
                    )

                    IconButton(
                        onClick = {
                            viewModel.updateEditableImagePage(
                                activePage.copy(rotationDegrees = (activePage.rotationDegrees + 90) % 360)
                            )
                        }
                    ) {
                        Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90°")
                    }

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

                // Brightness, Contrast & Manual Crop Sliders
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Brightness", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(80.dp))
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
                        Text("Contrast", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(80.dp))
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
                        Text("Crop Border", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(80.dp))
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

            Text("Page Size & Orientation", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfPageSizeOption.entries) { opt ->
                    FilterChip(
                        selected = pageSizeOption == opt,
                        onClick = { pageSizeOption = opt },
                        label = { Text(opt.displayName) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isLandscape,
                    onClick = { isLandscape = false },
                    label = { Text("Portrait") }
                )
                FilterChip(
                    selected = isLandscape,
                    onClick = { isLandscape = true },
                    label = { Text("Landscape") }
                )
            }

            Text("Page Margins", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfMarginOption.entries) { m ->
                    FilterChip(
                        selected = marginOption == m,
                        onClick = { marginOption = m },
                        label = { Text(m.displayName) }
                    )
                }
            }

            Text("Compression & PDF Quality", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfQualityOption.entries) { q ->
                    FilterChip(
                        selected = qualityOption == q,
                        onClick = { qualityOption = q },
                        label = { Text(q.displayName) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
