package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.converter.CompressInputItem
import com.example.converter.CompressMediaType
import com.example.converter.CompressionResult
import com.example.converter.UniversalCompressionEngine
import com.example.core.database.DocumentEntity
import com.example.viewmodel.FolioViewModel
import kotlin.math.roundToInt

/**
 * Standalone full-screen 0..100% Universal & Extreme Compressor Studio for PDF, Photo, Video, and GIF.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalCompressorScreen(
    allDocuments: List<DocumentEntity>,
    activeCategory: CompressMediaType,
    currentInput: CompressInputItem?,
    compressionPercent: Int,
    isExtremeMode: Boolean,
    grayscalePdfOptimize: Boolean,
    isCompressing: Boolean,
    compressionProgress: Float,
    lastResult: CompressionResult?,
    onSelectCategory: (CompressMediaType) -> Unit,
    onSelectLibraryPdf: (DocumentEntity) -> Unit,
    onPickExternalMedia: (CompressMediaType) -> Unit,
    onLoadSampleMedia: (CompressMediaType) -> Unit,
    onUpdatePercent: (Int) -> Unit,
    onToggleExtremeMode: (Boolean) -> Unit,
    onToggleGrayscalePdf: (Boolean) -> Unit,
    onStartCompression: (forceExtreme: Boolean) -> Unit,
    onShareResult: (CompressionResult) -> Unit,
    onSaveCompressedPdfToLibrary: (CompressionResult, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("compressor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Compress,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "0–100% Ultra Compressor",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "PDF • Photo • Video • GIF + Extreme Mode",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        UniversalCompressorStudioBody(
            allDocuments = allDocuments,
            activeCategory = activeCategory,
            currentInput = currentInput,
            compressionPercent = compressionPercent,
            isExtremeMode = isExtremeMode,
            grayscalePdfOptimize = grayscalePdfOptimize,
            isCompressing = isCompressing,
            compressionProgress = compressionProgress,
            lastResult = lastResult,
            onSelectCategory = onSelectCategory,
            onSelectLibraryPdf = onSelectLibraryPdf,
            onPickExternalMedia = onPickExternalMedia,
            onLoadSampleMedia = onLoadSampleMedia,
            onUpdatePercent = onUpdatePercent,
            onToggleExtremeMode = onToggleExtremeMode,
            onToggleGrayscalePdf = onToggleGrayscalePdf,
            onStartCompression = onStartCompression,
            onShareResult = onShareResult,
            onSaveCompressedPdfToLibrary = onSaveCompressedPdfToLibrary,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

/**
 * Reusable, clean, glassmorphic 0..100% Compressor Studio body that renders both inside
 * [UniversalCompressorScreen] and inside the Dashboard `Compress` tab.
 */
@Composable
fun UniversalCompressorStudioBody(
    allDocuments: List<DocumentEntity>,
    activeCategory: CompressMediaType,
    currentInput: CompressInputItem?,
    compressionPercent: Int,
    isExtremeMode: Boolean,
    grayscalePdfOptimize: Boolean,
    isCompressing: Boolean,
    compressionProgress: Float,
    lastResult: CompressionResult?,
    onSelectCategory: (CompressMediaType) -> Unit,
    onSelectLibraryPdf: (DocumentEntity) -> Unit,
    onPickExternalMedia: (CompressMediaType) -> Unit,
    onLoadSampleMedia: (CompressMediaType) -> Unit,
    onUpdatePercent: (Int) -> Unit,
    onToggleExtremeMode: (Boolean) -> Unit,
    onToggleGrayscalePdf: (Boolean) -> Unit,
    onStartCompression: (forceExtreme: Boolean) -> Unit,
    onShareResult: (CompressionResult) -> Unit,
    onSaveCompressedPdfToLibrary: (CompressionResult, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    headerContent: (@Composable () -> Unit)? = null,
    bottomContentPadding: Dp = 24.dp
) {
    // Auto-select first available PDF when switching to PDF category if none is loaded
    LaunchedEffect(activeCategory, allDocuments.size) {
        if (activeCategory == CompressMediaType.PDF &&
            (currentInput == null || currentInput.mediaType != CompressMediaType.PDF) &&
            allDocuments.isNotEmpty()
        ) {
            onSelectLibraryPdf(allDocuments.first())
        }
    }

    val params = remember(compressionPercent, isExtremeMode) {
        UniversalCompressionEngine.resolveParameters(compressionPercent, isExtremeMode)
    }
    val categoryAccent = remember(activeCategory, isExtremeMode) {
        if (isExtremeMode) {
            Color(0xFFF97316) // Neon Flame Orange for Extreme Mode
        } else {
            when (activeCategory) {
                CompressMediaType.PDF -> Color(0xFF0EA5E9)
                CompressMediaType.PHOTO -> Color(0xFF10B981)
                CompressMediaType.VIDEO -> Color(0xFF8B5CF6)
                CompressMediaType.GIF -> Color(0xFFF59E0B)
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        headerContent?.invoke()

        // 1. Clean 4-Tab Media Category Selector (PDF | Photo | Video | GIF)
        MediaCategoryTabsRow(
            activeCategory = activeCategory,
            onSelectCategory = onSelectCategory
        )

        // 2. Source File Picker & Preview Card
        MediaSourcePickerCard(
            activeCategory = activeCategory,
            allDocuments = allDocuments,
            currentInput = currentInput,
            accentColor = categoryAccent,
            onSelectLibraryPdf = onSelectLibraryPdf,
            onPickExternalMedia = { onPickExternalMedia(activeCategory) },
            onLoadSampleMedia = { onLoadSampleMedia(activeCategory) }
        )

        // 3. 0 to 100% Continuous Range Dial, Fine Steppers & SDK Telemetry Card
        ZeroToHundredDialCard(
            activeCategory = activeCategory,
            compressionPercent = compressionPercent,
            isExtremeMode = isExtremeMode,
            grayscalePdfOptimize = grayscalePdfOptimize,
            currentInput = currentInput,
            accentColor = categoryAccent,
            tierLabel = params.tierLabel,
            technicalSpecText = when (activeCategory) {
                CompressMediaType.PDF -> "${params.pdfTargetDpi} DPI • JPEG Q${(params.pdfJpegQuality * 100).roundToInt()} • Stream Flatten"
                CompressMediaType.PHOTO -> "Scale ${(params.photoScaleFactor * 100).roundToInt()}% • Q${params.photoJpegQuality} • Metadata Strip"
                CompressMediaType.VIDEO -> "H.264 AVC • Scale ${(params.videoScaleFactor * 100).roundToInt()}% • ${params.videoTargetFps} FPS • ${(params.videoBitrateRatio * 100).roundToInt()}% Bitrate"
                CompressMediaType.GIF -> "GIF89a LZW • ${1 shl params.gifColorBits} Colors • Scale ${(params.gifScaleFactor * 100).roundToInt()}% • Step ${params.gifFrameStep}x"
            },
            onUpdatePercent = onUpdatePercent,
            onToggleExtremeMode = onToggleExtremeMode,
            onToggleGrayscalePdf = onToggleGrayscalePdf
        )

        // 4. Primary Action Row: Standard 0..100% Compress & 1-Tap EXTREME COMPRESS Button
        CompressionActionButtonsCard(
            activeCategory = activeCategory,
            effectivePercent = params.effectivePercent,
            isExtremeMode = isExtremeMode,
            hasValidInput = currentInput != null,
            isCompressing = isCompressing,
            compressionProgress = compressionProgress,
            accentColor = categoryAccent,
            onStartStandardCompress = { onStartCompression(false) },
            onStartExtremeCompress = {
                onToggleExtremeMode(true)
                onStartCompression(true)
            }
        )

        // 5. Completed Compression Output & Savings Card
        AnimatedVisibility(
            visible = lastResult != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (lastResult != null) {
                CompressionResultReportCard(
                    result = lastResult,
                    onShare = { onShareResult(lastResult) },
                    onSaveAsNewPdf = { onSaveCompressedPdfToLibrary(lastResult, false) },
                    onOverwriteOriginalPdf = { onSaveCompressedPdfToLibrary(lastResult, true) }
                )
            }
        }

        Spacer(modifier = Modifier.height(bottomContentPadding))
    }
}

@Composable
private fun MediaCategoryTabsRow(
    activeCategory: CompressMediaType,
    onSelectCategory: (CompressMediaType) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompressMediaType.entries.forEach { category ->
                val selected = category == activeCategory
                val icon = categoryIcon(category)
                val tabColor = when (category) {
                    CompressMediaType.PDF -> Color(0xFF0EA5E9)
                    CompressMediaType.PHOTO -> Color(0xFF10B981)
                    CompressMediaType.VIDEO -> Color(0xFF8B5CF6)
                    CompressMediaType.GIF -> Color(0xFFF59E0B)
                }

                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (selected) tabColor.copy(alpha = 0.18f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (selected) {
                                Modifier.border(1.5.dp, tabColor, RoundedCornerShape(13.dp))
                            } else {
                                Modifier
                            }
                        )
                        .testTag("compress_tab_${category.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = category.displayName,
                            tint = if (selected) tabColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = category.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) tabColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaSourcePickerCard(
    activeCategory: CompressMediaType,
    allDocuments: List<DocumentEntity>,
    currentInput: CompressInputItem?,
    accentColor: Color,
    onSelectLibraryPdf: (DocumentEntity) -> Unit,
    onPickExternalMedia: () -> Unit,
    onLoadSampleMedia: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Source ${activeCategory.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeCategory.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onLoadSampleMedia,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("compressor_load_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sample", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onPickExternalMedia,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("compressor_pick_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pick ${activeCategory.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Library Quick-Selector when in PDF mode
            if (activeCategory == CompressMediaType.PDF && allDocuments.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allDocuments, key = { it.id }) { doc ->
                        val isSelected = currentInput?.linkedDocumentId == doc.id ||
                            currentInput?.sourceFile?.absolutePath == doc.filePath
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectLibraryPdf(doc) },
                            label = {
                                Text(
                                    text = "${doc.title} (${FolioViewModel.formatBytes(doc.fileSizeBytes)})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.2f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("compressor_pdf_chip_${doc.id}")
                        )
                    }
                }
            }

            // Active Input Item Summary Box
            if (currentInput != null && currentInput.mediaType == activeCategory) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = currentInput.previewBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = currentInput.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = categoryIcon(activeCategory),
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentInput.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentInput.dimensionsLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = FolioViewModel.formatBytes(currentInput.originalSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            } else {
                // Empty state prompt card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                        .clickable { onPickExternalMedia() }
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = categoryIcon(activeCategory),
                            contentDescription = null,
                            tint = accentColor
                        )
                        Text(
                            text = "Tap 'Pick ${activeCategory.displayName}' or 'Sample' to load file",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroToHundredDialCard(
    activeCategory: CompressMediaType,
    compressionPercent: Int,
    isExtremeMode: Boolean,
    grayscalePdfOptimize: Boolean,
    currentInput: CompressInputItem?,
    accentColor: Color,
    tierLabel: String,
    technicalSpecText: String,
    onUpdatePercent: (Int) -> Unit,
    onToggleExtremeMode: (Boolean) -> Unit,
    onToggleGrayscalePdf: (Boolean) -> Unit
) {
    val effectivePercent = if (isExtremeMode) 100 else compressionPercent.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (effectivePercent / 100f) * 260f,
        animationSpec = tween(durationMillis = 220),
        label = "compression_arc"
    )

    val presets = listOf(0, 25, 50, 75, 90, 100)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isExtremeMode) 1.8.dp else 1.dp,
                brush = Brush.linearGradient(
                    colors = if (isExtremeMode) {
                        listOf(Color(0xFFF97316), Color(0xFFEF4444), Color(0xFFF59E0B))
                    } else {
                        listOf(accentColor.copy(alpha = 0.7f), Color(0xFF38BDF8).copy(alpha = 0.35f))
                    }
                ),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Gauge + Live Percentage Readout Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Circular 0..100% Arc Gauge
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 9.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = if (isExtremeMode) {
                                    listOf(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFF97316))
                                } else {
                                    listOf(Color(0xFF38BDF8), accentColor, Color(0xFFA855F7))
                                }
                            ),
                            startAngle = 140f,
                            sweepAngle = animatedSweep.coerceAtLeast(3f),
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${effectivePercent}%",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 23.sp
                            ),
                            color = accentColor,
                            modifier = Modifier.testTag("compressor_percent_readout")
                        )
                        Text(
                            text = if (isExtremeMode) "EXTREME" else "RATIO",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (isExtremeMode) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Tier Status & SDK Spec Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isExtremeMode) Icons.Default.Bolt else Icons.Default.Speed,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = tierLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = "0 to 100% Precision Range",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = technicalSpecText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Continuous 0..100 Slider + Fine -1% / +1% Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        onToggleExtremeMode(false)
                        onUpdatePercent((effectivePercent - 1).coerceIn(0, 100))
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("compressor_step_minus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease 1%",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Slider(
                    value = effectivePercent.toFloat(),
                    onValueChange = { raw ->
                        val next = raw.roundToInt().coerceIn(0, 100)
                        if (isExtremeMode && next < 100) {
                            onToggleExtremeMode(false)
                        }
                        onUpdatePercent(next)
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compressor_percent_slider")
                )

                Surface(
                    onClick = {
                        onToggleExtremeMode(false)
                        onUpdatePercent((effectivePercent + 1).coerceIn(0, 100))
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("compressor_step_plus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase 1%",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Quick Percentage Preset Chips (0%, 25%, 50%, 75%, 90%, 100%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = !isExtremeMode && compressionPercent == preset
                    Surface(
                        onClick = {
                            onToggleExtremeMode(false)
                            onUpdatePercent(preset)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) accentColor.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isSelected) Modifier.border(1.dp, accentColor, RoundedCornerShape(10.dp))
                                else Modifier
                            )
                            .testTag("compressor_preset_$preset")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Optional PDF Monochrome Luma Boost toggle
            if (activeCategory == CompressMediaType.PDF) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "High-Contrast Luma Text Optimization",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Strips color chroma noise for maximum PDF text clarity & smaller size",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = grayscalePdfOptimize || isExtremeMode,
                        onCheckedChange = onToggleGrayscalePdf,
                        modifier = Modifier.testTag("compressor_pdf_luma_switch")
                    )
                }
            }

            // Live Estimated Output Size Preview Bar
            if (currentInput != null && currentInput.mediaType == activeCategory) {
                val origBytes = currentInput.originalSizeBytes
                val estBytes = UniversalCompressionEngine.estimateCompressedBytes(
                    originalBytes = origBytes,
                    mediaType = activeCategory,
                    compressionPercent = compressionPercent,
                    isExtremeMode = isExtremeMode
                )
                val estSavedPct = if (origBytes > 0) {
                    (((origBytes - estBytes) * 100.0) / origBytes).roundToInt().coerceIn(0, 95)
                } else 0

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.11f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Original → Est. Output",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${FolioViewModel.formatBytes(origBytes)}  →  ~${FolioViewModel.formatBytes(estBytes)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor
                        ) {
                            Text(
                                text = "Save ~$estSavedPct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompressionActionButtonsCard(
    activeCategory: CompressMediaType,
    effectivePercent: Int,
    isExtremeMode: Boolean,
    hasValidInput: Boolean,
    isCompressing: Boolean,
    compressionProgress: Float,
    accentColor: Color,
    onStartStandardCompress: () -> Unit,
    onStartExtremeCompress: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isCompressing) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accentColor, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isExtremeMode) "Running Extreme Multi-Pass Compression..."
                            else "Compressing ${activeCategory.displayName} at $effectivePercent%...",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${(compressionProgress * 100).roundToInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { compressionProgress.coerceIn(0.02f, 1f) },
                        color = accentColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Standard 0..100% Compress Button
            Button(
                onClick = onStartStandardCompress,
                enabled = hasValidInput && !isCompressing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("start_compress_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Compress,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Compress ($effectivePercent%)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            // Dedicated 1-Tap EXTREME COMPRESS Button
            Button(
                onClick = onStartExtremeCompress,
                enabled = hasValidInput && !isCompressing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEA580C)
                ),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                modifier = Modifier
                    .weight(1.08f)
                    .testTag("extreme_compress_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Extreme Compress",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompressionResultReportCard(
    result: CompressionResult,
    onShare: () -> Unit,
    onSaveAsNewPdf: () -> Unit,
    onOverwriteOriginalPdf: () -> Unit
) {
    val emerald = Color(0xFF10B981)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, emerald.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .testTag("compression_result_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = emerald
                    )
                    Column {
                        Text(
                            text = if (result.isExtremeMode) "Extreme Compression Complete"
                            else "Compressed at ${result.appliedPercent}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${result.technicalSummary} • ${result.elapsedMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = emerald.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "-${result.savedPercentage}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = emerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Before vs After Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Original Size",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FolioViewModel.formatBytes(result.originalBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Space Saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FolioViewModel.formatBytes(result.savedBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = emerald
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "New Compressed Size",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FolioViewModel.formatBytes(result.compressedBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = emerald
                    )
                }
            }

            // Action Buttons for Output File
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (result.mediaType == CompressMediaType.PDF) {
                    Button(
                        onClick = onSaveAsNewPdf,
                        colors = ButtonDefaults.buttonColors(containerColor = emerald),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_save_open_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Open", maxLines = 1)
                    }

                    if (result.linkedDocumentId != null) {
                        OutlinedButton(
                            onClick = onOverwriteOriginalPdf,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_replace_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryAddCheck,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Replace Orig", maxLines = 1)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_share_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share ${result.mediaType.displayName}", maxLines = 1)
                }
            }
        }
    }
}

private fun categoryIcon(category: CompressMediaType): ImageVector = when (category) {
    CompressMediaType.PDF -> Icons.Default.PictureAsPdf
    CompressMediaType.PHOTO -> Icons.Default.Image
    CompressMediaType.VIDEO -> Icons.Default.Videocam
    CompressMediaType.GIF -> Icons.Default.GifBox
}
