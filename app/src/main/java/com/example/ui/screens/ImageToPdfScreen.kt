package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridView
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private val CamTeal = Color(0xFF00C99D)
private val CamTealDark = Color(0xFF009E7A)
private val CamDarkBg = Color(0xFF14181F)
private val CamBarBg = Color(0xFF0D1015)

@Composable
fun ImageToPdfScreen(
    viewModel: FolioViewModel,
    pages: List<EditableImagePage>,
    onRequestPickImages: () -> Unit,
    onRequestCameraCapture: () -> Unit,
    onBack: () -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var outputTitle by remember { mutableStateOf("CamScanner HD Scan") }
    var pageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var margin by remember { mutableStateOf(PdfMarginOption.NARROW) }
    var isLandscape by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(PdfQualityOption.HIGH) }
    var showOriginalCompare by remember { mutableStateOf(false) }
    var showManualCropPanel by remember { mutableStateOf(false) }
    var showPerspectivePanel by remember { mutableStateOf(false) }
    var showInteractiveCropScreen by remember { mutableStateOf(false) }
    var showStampPanel by remember { mutableStateOf(false) }
    var showTitleRenameField by remember { mutableStateOf(false) }

    val safeIndex = selectedIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val selectedPage = pages.getOrNull(safeIndex)

    BackHandler {
        if (showInteractiveCropScreen) {
            showInteractiveCropScreen = false
        } else {
            onBack()
        }
    }

    // If user opened the full-screen CamScanner 8-Handle Magnetic Crop Screen (matching Screenshot 5)
    if (showInteractiveCropScreen && selectedPage != null) {
        CamScannerInteractiveCropOverlay(
            page = selectedPage,
            onUpdatePage = { updated -> viewModel.updateEditableImagePage(updated) },
            onAutoCrop = { viewModel.autoDetectPagePerspectiveQuad(selectedPage) },
            onConfirmDone = { showInteractiveCropScreen = false }
        )
        return
    }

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
                    DocumentConverters.renderProcessedBitmap(selectedPage, previewMaxDim = 1200)
                }
            }
        } else null
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = CamBarBg.copy(alpha = 0.94f),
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
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showTitleRenameField = !showTitleRenameField }
                        ) {
                            Text(
                                text = outputTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename document",
                                tint = CamTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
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
                        colors = ButtonDefaults.buttonColors(containerColor = CamTealDark),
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
        },
        bottomBar = {
            // CamScanner Signature Bottom Dark Action Toolbar (matching Screenshots 3 & 4: Retake | Left | Crop | Auto Crop | Sign | Manage | ✓)
            if (selectedPage != null) {
                Surface(
                    color = CamBarBg,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CamBottomBarAction(
                            icon = Icons.Default.CameraAlt,
                            label = "Retake",
                            onClick = { viewModel.navigateToScreen(AppScreen.DOCUMENT_SCANNER) }
                        )
                        CamBottomBarAction(
                            icon = Icons.AutoMirrored.Filled.RotateLeft,
                            label = "Left",
                            onClick = {
                                showOriginalCompare = false
                                viewModel.updateEditableImagePage(
                                    selectedPage.copy(rotationDegrees = (selectedPage.rotationDegrees + 270) % 360)
                                )
                            }
                        )
                        CamBottomBarAction(
                            icon = Icons.Default.Crop,
                            label = "Crop",
                            tint = CamTeal,
                            onClick = { showInteractiveCropScreen = true }
                        )
                        CamBottomBarAction(
                            icon = Icons.Default.AutoFixHigh,
                            label = "Auto Crop",
                            tint = if (selectedPage.autoEdgeCrop) CamTeal else Color.White,
                            onClick = {
                                showOriginalCompare = false
                                viewModel.autoDetectPagePerspectiveQuad(selectedPage)
                            }
                        )
                        CamBottomBarAction(
                            icon = Icons.Default.Draw,
                            label = "Sign",
                            tint = if (showStampPanel) CamTeal else Color.White,
                            onClick = { showStampPanel = !showStampPanel }
                        )
                        CamBottomBarAction(
                            icon = Icons.Default.GridView,
                            label = "Manage",
                            tint = if (showManualCropPanel) CamTeal else Color.White,
                            onClick = { showManualCropPanel = !showManualCropPanel }
                        )

                        // CamScanner Signature Teal Checkmark Button (✓)
                        Box(
                            modifier = Modifier
                                .size(48.dp, 40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(CamTeal)
                                .clickable {
                                    viewModel.exportImagesToPdfDocument(
                                        title = outputTitle,
                                        pageSize = pageSize,
                                        margin = margin,
                                        isLandscape = isLandscape,
                                        quality = quality
                                    )
                                }
                                .testTag("camscanner_bottom_confirm_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Confirm and save PDF",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Capture & Import Action Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Button(
                        onClick = { viewModel.navigateToScreen(AppScreen.DOCUMENT_SCANNER) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CamTealDark),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("pick_gallery_images_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = CamTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import 500+ Photos", maxLines = 1, softWrap = false)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestCameraCapture,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("capture_camera_image_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quick Photo", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Empty State or CamScanner Enhance Workbench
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
                                .background(CamTeal.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = CamTeal,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "CamScanner Pro Document & Book Studio",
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
                // 1. CamScanner Dark Studio Stage (matching Screenshots 3 & 4)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(335.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CamDarkBg)
                        .border(1.dp, CamTeal.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected scanned page preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 34.dp, bottom = 38.dp, start = 12.dp, end = 12.dp)
                        )
                    }

                    // Top-Left Trash Icon + Page Status Pill (matching CamScanner Screenshot 3)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                viewModel.removeImagePage(selectedPage.id)
                                selectedIndex = (safeIndex - 1).coerceAtLeast(0)
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete page",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = "Page ${safeIndex + 1}/${pages.size} (Max ${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}) • ${if (showOriginalCompare) "Original" else "${selectedPage.filterMode.displayName} • Auto-Cropped"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Top-Right Before / After Compare Toggle
                    Surface(
                        onClick = { showOriginalCompare = !showOriginalCompare },
                        shape = RoundedCornerShape(8.dp),
                        color = if (showOriginalCompare) CamTealDark else Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .testTag("scan_compare_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
                                text = if (showOriginalCompare) "Original" else "Compare",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Bottom-Center CamScanner "< 1/2 >" Page Navigator Pill + Interactive Crop Shortcut
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.76f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowLeft,
                                    contentDescription = "Previous page",
                                    tint = if (safeIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable(enabled = safeIndex > 0) { selectedIndex = safeIndex - 1 }
                                )
                                Text(
                                    text = "${safeIndex + 1}/${pages.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowRight,
                                    contentDescription = "Next page",
                                    tint = if (safeIndex < pages.lastIndex) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable(enabled = safeIndex < pages.lastIndex) { selectedIndex = safeIndex + 1 }
                                )
                            }
                        }

                        Surface(
                            onClick = { showInteractiveCropScreen = true },
                            shape = RoundedCornerShape(16.dp),
                            color = CamTealDark.copy(alpha = 0.90f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Crop, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "8-Handle Magnetic Crop",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 2. CamScanner Visual Thumbnail Filter Cards Strip (matching Screenshots 3 & 4!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CamScanner HD Filters",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (pages.size > 1) {
                        TextButton(
                            onClick = { viewModel.applyAllEnhancementsToAllPages(selectedPage) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("apply_filter_all_pages")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, tint = CamTeal, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sync All (${pages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = CamTeal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ScannerFilterMode.entries) { filter ->
                        val isSel = selectedPage.filterMode == filter
                        val thumbBmp = previewBitmap ?: selectedPage.rawBitmap
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CamDarkBg)
                                .border(
                                    width = if (isSel) 2.2.dp else 1.dp,
                                    color = if (isSel) CamTeal else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    showOriginalCompare = false
                                    viewModel.updateEditableImagePage(selectedPage.copy(filterMode = filter))
                                }
                                .testTag("scan_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = filter.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSel) CamTeal else Color(0xFF232A34))
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter.displayName,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 3. Reorderable Multi-Page Thumbnail Strip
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
                                    .size(62.dp, 80.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) CamTeal else MaterialTheme.colorScheme.outline,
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
                                        .background(if (isSelected) CamTealDark else Color.Black.copy(alpha = 0.65f))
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

                // 4. CamScanner Pro Geometry, 8-Handle Crop, Auto-Crop, Book Split, ID A4 Merge & Stamp Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val hasCustomQuad = !selectedPage.perspectiveQuad.isFullFrame
                        FilterChip(
                            selected = showPerspectivePanel || hasCustomQuad,
                            onClick = {
                                showPerspectivePanel = !showPerspectivePanel
                            },
                            label = { Text("4-Corner Dewarp", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("toggle_perspective_quad_panel")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showInteractiveCropScreen = true },
                            label = { Text("Interactive 8-Handle Crop", maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedPage.autoEdgeCrop,
                            onClick = {
                                showOriginalCompare = false
                                val nextAuto = !selectedPage.autoEdgeCrop
                                if (nextAuto) {
                                    viewModel.autoDetectPagePerspectiveQuad(selectedPage)
                                } else {
                                    viewModel.updateEditableImagePage(
                                        selectedPage.copy(autoEdgeCrop = false, perspectiveQuad = PerspectiveQuad())
                                    )
                                }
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
                                            viewModel.updateEditableImagePage(
                                                selectedPage.copy(perspectiveQuad = PerspectiveQuad(), autoEdgeCrop = false)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Full Page", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showInteractiveCropScreen = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Full-Screen 8-Handle Magnetic Crop")
                            }
                            CropEdgeSliderRow("Top-Left X", q.tlX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(tlX = v)))
                            }
                            CropEdgeSliderRow("Top-Right X", 1f - q.trX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(trX = (1f - v).coerceIn(0.52f, 1f))))
                            }
                            CropEdgeSliderRow("Bot-Left X", q.blX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(blX = v)))
                            }
                            CropEdgeSliderRow("Bot-Right X", 1f - q.brX) { v ->
                                viewModel.updateEditableImagePage(selectedPage.copy(perspectiveQuad = q.copy(brX = (1f - v).coerceIn(0.52f, 1f))))
                            }
                            Button(
                                onClick = { viewModel.applyPerspectiveDewarpPermanently(selectedPage) },
                                enabled = !q.isFullFrame,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CamTealDark),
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

                // Expandable 4-Side Manual Crop Trim Panel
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
                                    Icon(Icons.Default.Crop, contentDescription = null, tint = CamTeal, modifier = Modifier.size(18.dp))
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
                                Icon(Icons.Default.Tune, contentDescription = null, tint = CamTeal, modifier = Modifier.size(18.dp))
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
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CamTeal.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier.testTag("camscanner_max_deblur_bw_button")
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.updateEditableImagePage(
                                            selectedPage.copy(brightness = 0f, contrast = 1f, sharpen = 0.68f, deblur = 0.90f)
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
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val chips = listOf(
                                Triple("200% Text", selectedPage.ultraSharpText, "workbench_ultra_sharp_chip") to {
                                    selectedPage.copy(ultraSharpText = !selectedPage.ultraSharpText)
                                },
                                Triple("Curve Dewarp", selectedPage.dewarpCurvedPage, "workbench_curve_dewarp_chip") to {
                                    selectedPage.copy(dewarpCurvedPage = !selectedPage.dewarpCurvedPage)
                                },
                                Triple("Acne Clean", selectedPage.acneRemover, "workbench_acne_clean_chip") to {
                                    selectedPage.copy(acneRemover = !selectedPage.acneRemover)
                                },
                                Triple("White Smooth", selectedPage.whiteSmoother, "workbench_white_smooth_chip") to {
                                    selectedPage.copy(whiteSmoother = !selectedPage.whiteSmoother)
                                },
                                Triple("True Color", selectedPage.colorAccuracy, "workbench_color_accuracy_chip") to {
                                    selectedPage.copy(colorAccuracy = !selectedPage.colorAccuracy)
                                },
                                Triple("Margin Guard", selectedPage.marginGuard, "workbench_margin_guard_chip") to {
                                    selectedPage.copy(marginGuard = !selectedPage.marginGuard)
                                }
                            )
                            items(chips) { (meta, buildUpdated) ->
                                val (label, active, tag) = meta
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        showOriginalCompare = false
                                        viewModel.updateEditableImagePage(buildUpdated())
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CamTeal.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier.testTag(tag)
                                )
                            }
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

            Spacer(modifier = Modifier.height(16.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/**
 * Full-Screen CamScanner 8-Handle Magnetic Crop Screen (matching CamScanner Screenshot 5 `Screenshot_4accb159.jpg`):
 * - Displays the raw rotated photo with the draggable 4-corner Teal Polygon (`#00C99D`),
 *   4 Circular Corner Handles, 4 Pill-Shaped Mid-Edge Handles, and a Live 2.5x Magnifier Loupe while dragging.
 * - Bottom Dark Toolbar: `Left` | `Right` | `Auto Crop` | `All` | Teal Checkmark (`✓`).
 */
@Composable
private fun CamScannerInteractiveCropOverlay(
    page: EditableImagePage,
    onUpdatePage: (EditableImagePage) -> Unit,
    onAutoCrop: () -> Unit,
    onConfirmDone: () -> Unit
) {
    val rotatedBitmap = remember(page.rawBitmap, page.rotationDegrees, page.flipHorizontal) {
        val rot = ((page.rotationDegrees % 360) + 360) % 360
        if (rot == 0 && !page.flipHorizontal) {
            page.rawBitmap
        } else {
            val m = Matrix()
            if (page.flipHorizontal) {
                m.postScale(-1f, 1f, page.rawBitmap.width / 2f, page.rawBitmap.height / 2f)
            }
            if (rot != 0) {
                m.postRotate(rot.toFloat())
            }
            Bitmap.createBitmap(page.rawBitmap, 0, 0, page.rawBitmap.width, page.rawBitmap.height, m, true)
        }
    }

    var quad by remember(page.perspectiveQuad) {
        mutableStateOf(
            if (page.perspectiveQuad.isFullFrame) {
                DocumentConverters.detectDocumentQuad(rotatedBitmap)
            } else {
                page.perspectiveQuad
            }
        )
    }
    var activeHandleIndex by remember { mutableIntStateOf(-1) }
    var activeDragNorm by remember { mutableStateOf<Offset?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CamDarkBg)
    ) {
        // Top Bar: Back Arrow + "Crop"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CamBarBg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onConfirmDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "Crop",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Interactive 8-Handle Magnetic Crop Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val imgBitmap = remember(rotatedBitmap) { rotatedBitmap.asImageBitmap() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(rotatedBitmap) {
                        var currentHandle = -1
                        detectDragGestures(
                            onDragStart = { touch ->
                                val cw = size.width.toFloat()
                                val ch = size.height.toFloat()
                                val bw = rotatedBitmap.width.toFloat()
                                val bh = rotatedBitmap.height.toFloat()
                                val scale = min(cw / bw, ch / bh)
                                val drawW = bw * scale
                                val drawH = bh * scale
                                val offX = (cw - drawW) / 2f
                                val offY = (ch - drawH) / 2f

                                fun toScreen(nx: Float, ny: Float) = Offset(offX + nx * drawW, offY + ny * drawH)

                                val handles = listOf(
                                    toScreen(quad.tlX, quad.tlY), // 0: TL
                                    toScreen(quad.trX, quad.trY), // 1: TR
                                    toScreen(quad.brX, quad.brY), // 2: BR
                                    toScreen(quad.blX, quad.blY), // 3: BL
                                    toScreen((quad.tlX + quad.trX) / 2f, (quad.tlY + quad.trY) / 2f), // 4: Top Mid
                                    toScreen((quad.trX + quad.brX) / 2f, (quad.trY + quad.brY) / 2f), // 5: Right Mid
                                    toScreen((quad.blX + quad.brX) / 2f, (quad.blY + quad.brY) / 2f), // 6: Bottom Mid
                                    toScreen((quad.tlX + quad.blX) / 2f, (quad.tlY + quad.blY) / 2f)  // 7: Left Mid
                                )
                                var bestIdx = -1
                                var bestDist = 72.dp.toPx()
                                handles.forEachIndexed { idx, pt ->
                                    val d = hypot((touch.x - pt.x).toDouble(), (touch.y - pt.y).toDouble()).toFloat()
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestIdx = idx
                                    }
                                }
                                currentHandle = bestIdx
                                activeHandleIndex = bestIdx
                            },
                            onDrag = { change, dragAmount ->
                                if (currentHandle in 0..7) {
                                    change.consume()
                                    val cw = size.width.toFloat()
                                    val ch = size.height.toFloat()
                                    val bw = rotatedBitmap.width.toFloat()
                                    val bh = rotatedBitmap.height.toFloat()
                                    val scale = min(cw / bw, ch / bh)
                                    val drawW = (bw * scale).coerceAtLeast(1f)
                                    val drawH = (bh * scale).coerceAtLeast(1f)
                                    val offX = (cw - drawW) / 2f
                                    val offY = (ch - drawH) / 2f

                                    val nx = ((change.position.x - offX) / drawW).coerceIn(0.01f, 0.99f)
                                    val ny = ((change.position.y - offY) / drawH).coerceIn(0.01f, 0.99f)
                                    val dx = dragAmount.x / drawW
                                    val dy = dragAmount.y / drawH
                                    activeDragNorm = Offset(nx, ny)

                                    quad = when (currentHandle) {
                                        0 -> quad.copy(
                                            tlX = nx.coerceIn(0.01f, quad.trX - 0.08f),
                                            tlY = ny.coerceIn(0.01f, quad.blY - 0.08f)
                                        )
                                        1 -> quad.copy(
                                            trX = nx.coerceIn(quad.tlX + 0.08f, 0.99f),
                                            trY = ny.coerceIn(0.01f, quad.brY - 0.08f)
                                        )
                                        2 -> quad.copy(
                                            brX = nx.coerceIn(quad.blX + 0.08f, 0.99f),
                                            brY = ny.coerceIn(quad.trY + 0.08f, 0.99f)
                                        )
                                        3 -> quad.copy(
                                            blX = nx.coerceIn(0.01f, quad.brX - 0.08f),
                                            blY = ny.coerceIn(quad.tlY + 0.08f, 0.99f)
                                        )
                                        4 -> quad.copy(
                                            tlY = (quad.tlY + dy).coerceIn(0.01f, quad.blY - 0.08f),
                                            trY = (quad.trY + dy).coerceIn(0.01f, quad.brY - 0.08f)
                                        )
                                        5 -> quad.copy(
                                            trX = (quad.trX + dx).coerceIn(quad.tlX + 0.08f, 0.99f),
                                            brX = (quad.brX + dx).coerceIn(quad.blX + 0.08f, 0.99f)
                                        )
                                        6 -> quad.copy(
                                            blY = (quad.blY + dy).coerceIn(quad.tlY + 0.08f, 0.99f),
                                            brY = (quad.brY + dy).coerceIn(quad.trY + 0.08f, 0.99f)
                                        )
                                        7 -> quad.copy(
                                            tlX = (quad.tlX + dx).coerceIn(0.01f, quad.trX - 0.08f),
                                            blX = (quad.blX + dx).coerceIn(0.01f, quad.brX - 0.08f)
                                        )
                                        else -> quad
                                    }
                                    onUpdatePage(page.copy(perspectiveQuad = quad, autoEdgeCrop = true))
                                }
                            },
                            onDragEnd = {
                                currentHandle = -1
                                activeHandleIndex = -1
                                activeDragNorm = null
                            },
                            onDragCancel = {
                                currentHandle = -1
                                activeHandleIndex = -1
                                activeDragNorm = null
                            }
                        )
                    }
            ) {
                val cw = size.width
                val ch = size.height
                val bw = rotatedBitmap.width.toFloat()
                val bh = rotatedBitmap.height.toFloat()
                val scale = min(cw / bw, ch / bh)
                val drawW = bw * scale
                val drawH = bh * scale
                val offX = (cw - drawW) / 2f
                val offY = (ch - drawH) / 2f

                // Draw the raw uncropped image fitted to the stage
                drawImage(
                    image = imgBitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(rotatedBitmap.width, rotatedBitmap.height),
                    dstOffset = IntOffset(offX.roundToInt(), offY.roundToInt()),
                    dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt())
                )

                val tl = Offset(offX + quad.tlX * drawW, offY + quad.tlY * drawH)
                val tr = Offset(offX + quad.trX * drawW, offY + quad.trY * drawH)
                val br = Offset(offX + quad.brX * drawW, offY + quad.brY * drawH)
                val bl = Offset(offX + quad.blX * drawW, offY + quad.blY * drawH)

                val polyPath = Path().apply {
                    moveTo(tl.x, tl.y)
                    lineTo(tr.x, tr.y)
                    lineTo(br.x, br.y)
                    lineTo(bl.x, bl.y)
                    close()
                }

                // Subtle teal tint inside the 4-corner polygon
                drawPath(path = polyPath, color = CamTeal.copy(alpha = 0.14f))
                // Crisp 2.6dp CamScanner Teal Polygon Outline
                drawPath(path = polyPath, color = CamTeal, style = Stroke(width = 2.6.dp.toPx()))

                // 4 Mid-Edge Pill Handles (matching CamScanner Screenshot 5)
                val topMid = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
                val rightMid = Offset((tr.x + br.x) / 2f, (tr.y + br.y) / 2f)
                val botMid = Offset((bl.x + br.x) / 2f, (bl.y + br.y) / 2f)
                val leftMid = Offset((tl.x + bl.x) / 2f, (tl.y + bl.y) / 2f)

                val pillLong = 24.dp.toPx()
                val pillShort = 9.dp.toPx()
                // Top & Bottom Horizontal Pills
                listOf(topMid, botMid).forEach { mp ->
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(mp.x - pillLong / 2f, mp.y - pillShort / 2f),
                        size = Size(pillLong, pillShort),
                        cornerRadius = CornerRadius(pillShort / 2f, pillShort / 2f)
                    )
                    drawRoundRect(
                        color = CamTeal,
                        topLeft = Offset(mp.x - pillLong / 2f, mp.y - pillShort / 2f),
                        size = Size(pillLong, pillShort),
                        cornerRadius = CornerRadius(pillShort / 2f, pillShort / 2f),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
                // Left & Right Vertical Pills
                listOf(leftMid, rightMid).forEach { mp ->
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(mp.x - pillShort / 2f, mp.y - pillLong / 2f),
                        size = Size(pillShort, pillLong),
                        cornerRadius = CornerRadius(pillShort / 2f, pillShort / 2f)
                    )
                    drawRoundRect(
                        color = CamTeal,
                        topLeft = Offset(mp.x - pillShort / 2f, mp.y - pillLong / 2f),
                        size = Size(pillShort, pillLong),
                        cornerRadius = CornerRadius(pillShort / 2f, pillShort / 2f),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }

                // 4 Circular Corner Handles (White circle with Teal outline & center dot)
                val cornerR = 10.dp.toPx()
                listOf(tl, tr, br, bl).forEachIndexed { idx, pt ->
                    val isDragging = activeHandleIndex == idx
                    drawCircle(
                        color = Color.White,
                        radius = if (isDragging) cornerR * 1.25f else cornerR,
                        center = pt
                    )
                    drawCircle(
                        color = CamTeal,
                        radius = if (isDragging) cornerR * 1.25f else cornerR,
                        center = pt,
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                }

                // Live 2.5x Zoom Magnifier Loupe in Top Corner while Dragging Any Handle!
                activeDragNorm?.let { normPt ->
                    val loupeSize = 104.dp.toPx()
                    val loupeX = if (normPt.x < 0.45f) cw - loupeSize - 12.dp.toPx() else 12.dp.toPx()
                    val loupeY = 12.dp.toPx()
                    val sampleR = (min(rotatedBitmap.width, rotatedBitmap.height) * 0.08f).toInt().coerceAtLeast(16)
                    val cxPx = (normPt.x * rotatedBitmap.width).toInt().coerceIn(sampleR, rotatedBitmap.width - sampleR)
                    val cyPx = (normPt.y * rotatedBitmap.height).toInt().coerceIn(sampleR, rotatedBitmap.height - sampleR)

                    drawRoundRect(
                        color = Color.Black,
                        topLeft = Offset(loupeX - 3.dp.toPx(), loupeY - 3.dp.toPx()),
                        size = Size(loupeSize + 6.dp.toPx(), loupeSize + 6.dp.toPx()),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                    drawImage(
                        image = imgBitmap,
                        srcOffset = IntOffset(cxPx - sampleR, cyPx - sampleR),
                        srcSize = IntSize(sampleR * 2, sampleR * 2),
                        dstOffset = IntOffset(loupeX.roundToInt(), loupeY.roundToInt()),
                        dstSize = IntSize(loupeSize.roundToInt(), loupeSize.roundToInt())
                    )
                    drawRoundRect(
                        color = CamTeal,
                        topLeft = Offset(loupeX, loupeY),
                        size = Size(loupeSize, loupeSize),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    // Crosshair inside magnifier loupe
                    val lcx = loupeX + loupeSize / 2f
                    val lcy = loupeY + loupeSize / 2f
                    drawLine(CamTeal, Offset(lcx - 14.dp.toPx(), lcy), Offset(lcx + 14.dp.toPx(), lcy), strokeWidth = 1.6.dp.toPx())
                    drawLine(CamTeal, Offset(lcx, lcy - 14.dp.toPx()), Offset(lcx, lcy + 14.dp.toPx()), strokeWidth = 1.6.dp.toPx())
                }
            }
        }

        // Bottom CamScanner Crop Toolbar (exact match to Screenshot 5: Left | Right | Auto Crop | All | Teal Checkmark ✓)
        Surface(
            color = CamBarBg,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CamBottomBarAction(
                    icon = Icons.AutoMirrored.Filled.RotateLeft,
                    label = "Left",
                    onClick = {
                        onUpdatePage(page.copy(rotationDegrees = (page.rotationDegrees + 270) % 360))
                    }
                )
                CamBottomBarAction(
                    icon = Icons.AutoMirrored.Filled.RotateRight,
                    label = "Right",
                    onClick = {
                        onUpdatePage(page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360))
                    }
                )
                CamBottomBarAction(
                    icon = Icons.Default.AutoFixHigh,
                    label = "Auto Crop",
                    tint = CamTeal,
                    onClick = {
                        val detected = DocumentConverters.detectDocumentQuad(rotatedBitmap)
                        quad = detected
                        onUpdatePage(page.copy(perspectiveQuad = detected, autoEdgeCrop = true))
                        onAutoCrop()
                    }
                )
                CamBottomBarAction(
                    icon = Icons.Default.CropFree,
                    label = "All",
                    onClick = {
                        val full = PerspectiveQuad(0.01f, 0.01f, 0.99f, 0.01f, 0.99f, 0.99f, 0.01f, 0.99f)
                        quad = full
                        onUpdatePage(page.copy(perspectiveQuad = PerspectiveQuad(), autoEdgeCrop = false))
                    }
                )

                // CamScanner Signature Teal Checkmark Button (✓)
                Box(
                    modifier = Modifier
                        .size(54.dp, 42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(CamTeal)
                        .clickable {
                            onUpdatePage(page.copy(perspectiveQuad = quad, autoEdgeCrop = true))
                            onConfirmDone()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Apply crop",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CamBottomBarAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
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
