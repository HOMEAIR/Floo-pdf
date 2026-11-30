package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.DocumentEntity
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PdfReorgColorMode
import com.example.viewmodel.FolioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfManagementStudioScreen(
    viewModel: FolioViewModel,
    activeDocument: DocumentEntity?,
    allDocuments: List<DocumentEntity>,
    onOpenReader: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val doc = activeDocument ?: allDocuments.firstOrNull()
    if (doc == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No PDF selected.")
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var overwriteOriginal by remember { mutableStateOf(false) }

    val studioTabs = listOf(
        "Pages & Split",
        "Merge PDFs",
        "Watermark & Footers",
        "Password Security",
        "Quality Re-organizer"
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Text(
                                text = "PDF Studio",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenReader,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("studio_open_reader_button")
                        ) {
                            Icon(Icons.Default.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read", maxLines = 1, softWrap = false)
                        }
                    }

                    // Preserve Original vs Overwrite Toggle Banner
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (overwriteOriginal) {
                                    "Mode: Overwrite Original"
                                } else {
                                    "Mode: Save as New PDF Copy"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (overwriteOriginal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = overwriteOriginal,
                                onCheckedChange = { overwriteOriginal = it },
                                modifier = Modifier.testTag("overwrite_original_switch")
                            )
                        }
                    }

                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        studioTabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("studio_tab_$index")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            when (selectedTab) {
                // TAB 0: Rearrange, Rotate, Duplicate, Delete, Split / Extract Pages
                0 -> {
                    PagesOrganizerAndSplitTab(
                        doc = doc,
                        pdfEngine = viewModel.pdfEngine,
                        overwriteOriginal = overwriteOriginal,
                        onApplyPageTransforms = { specs, newTitle ->
                            viewModel.applyPageReorderingAndRotations(doc, specs, overwriteOriginal, newTitle)
                        },
                        onExtractSelectedPages = { indices, newTitle ->
                            viewModel.splitOrExtractPages(doc, indices, newTitle)
                        }
                    )
                }

                // TAB 1: Merge PDFs
                1 -> {
                    MergePdfsTab(
                        allDocuments = allDocuments,
                        initialDocId = doc.id,
                        onMerge = { ids, title ->
                            viewModel.mergeSelectedDocuments(ids, title)
                        }
                    )
                }

                // TAB 2: Watermark, Headers, Footers, & Page Numbers
                2 -> {
                    WatermarkAndHeaderFooterTab(
                        doc = doc,
                        overwriteOriginal = overwriteOriginal,
                        onApplyStamps = { wm, hdr, ftr, pageNums ->
                            viewModel.stampWatermarkHeadersAndPageNumbers(
                                doc = doc,
                                watermark = wm,
                                header = hdr,
                                footer = ftr,
                                includePageNumbers = pageNums,
                                overwriteOriginal = overwriteOriginal
                            )
                        }
                    )
                }

                // TAB 3: Password Protection & Decryption
                3 -> {
                    PasswordSecurityTab(
                        doc = doc,
                        overwriteOriginal = overwriteOriginal,
                        onProtect = { pwd ->
                            viewModel.protectDocumentWithPassword(doc, pwd, overwriteOriginal)
                        },
                        onRemovePassword = { pwd ->
                            viewModel.unlockActiveDocumentWithPassword(pwd, permanentlyRemove = true)
                        }
                    )
                }

                // TAB 4: PDF Quality Re-organizer, Flatten Annotations, Share & Print
                4 -> {
                    QualityReorganizerShareTab(
                        doc = doc,
                        overwriteOriginal = overwriteOriginal,
                        onLaunchUniversalCompressor = {
                            viewModel.openUniversalCompressor(
                                initialCategory = com.example.converter.CompressMediaType.PDF,
                                preselectedDoc = doc
                            )
                        },
                        onReorganize = { dpi, colorMode, quality ->
                            viewModel.reorganizeDocumentQuality(doc, dpi, colorMode, quality, overwriteOriginal)
                        },
                        onFlattenAnnotations = {
                            viewModel.flattenCurrentDocumentAnnotations(overwriteOriginal)
                        },
                        onShare = { viewModel.shareDocument(doc) },
                        onPrint = { viewModel.printDocument(context, doc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PagesOrganizerAndSplitTab(
    doc: DocumentEntity,
    pdfEngine: PdfEngine,
    overwriteOriginal: Boolean,
    onApplyPageTransforms: (List<PdfEngine.PageTransformSpec>, String) -> Unit,
    onExtractSelectedPages: (List<Int>, String) -> Unit
) {
    val pageSpecs = remember(doc.id, doc.pageCount) {
        mutableStateListOf<PdfEngine.PageTransformSpec>().apply {
            for (i in 0 until doc.pageCount) {
                add(PdfEngine.PageTransformSpec(sourcePageIndex = i, extraRotationDegrees = 0))
            }
        }
    }
    val selectedForExtraction = remember(doc.id) { mutableStateListOf<Int>() }
    var outputCopyTitle by remember(doc.title) { mutableStateOf("${doc.title} (Edited)") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Action Bar for Save Order/Rotations & Split/Extract
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onApplyPageTransforms(pageSpecs.toList(), outputCopyTitle) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("apply_page_order_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (overwriteOriginal) "Save Page Changes" else "Save Edited PDF")
            }

            if (selectedForExtraction.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val sourcePages = selectedForExtraction.mapNotNull { idx ->
                            pageSpecs.getOrNull(idx)?.sourcePageIndex
                        }
                        onExtractSelectedPages(sourcePages, "${doc.title} (Split)")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("extract_selected_pages_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Extract (${selectedForExtraction.size})")
                }
            }
        }

        if (!overwriteOriginal) {
            OutlinedTextField(
                value = outputCopyTitle,
                onValueChange = { outputCopyTitle = it },
                label = { Text("New PDF Copy Name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Visual Page Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(pageSpecs) { idx, spec ->
                var thumbBmp by remember(doc.filePath, spec.sourcePageIndex) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(doc.filePath, spec.sourcePageIndex) {
                    thumbBmp = pdfEngine.renderPage(
                        filePath = doc.filePath,
                        pageIndex = spec.sourcePageIndex,
                        targetWidthPx = 280
                    )
                }

                val isSelectedForExtract = selectedForExtraction.contains(idx)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelectedForExtract) 2.5.dp else 1.dp,
                            color = if (isSelectedForExtract) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .clickable {
                                    if (isSelectedForExtract) selectedForExtraction.remove(idx)
                                    else selectedForExtraction.add(idx)
                                }
                        ) {
                            if (thumbBmp != null && !thumbBmp!!.isRecycled) {
                                Image(
                                    bitmap = thumbBmp!!.asImageBitmap(),
                                    contentDescription = "Page ${spec.sourcePageIndex + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            rotationZ = spec.extraRotationDegrees.toFloat()
                                        }
                                )
                            }

                            Checkbox(
                                checked = isSelectedForExtract,
                                onCheckedChange = { checked ->
                                    if (checked) selectedForExtraction.add(idx)
                                    else selectedForExtraction.remove(idx)
                                },
                                modifier = Modifier.align(Alignment.TopEnd)
                            )

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1} (Orig P.${spec.sourcePageIndex + 1})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Page Action Controls: Move Left, Rotate 90°, Duplicate, Delete, Move Right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val item = pageSpecs.removeAt(idx)
                                        pageSpecs.add(idx - 1, item)
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Move page earlier", modifier = Modifier.size(13.dp))
                            }

                            IconButton(
                                onClick = {
                                    pageSpecs[idx] = spec.copy(
                                        extraRotationDegrees = (spec.extraRotationDegrees + 90) % 360
                                    )
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90°", modifier = Modifier.size(16.dp))
                            }

                            IconButton(
                                onClick = {
                                    pageSpecs.add(idx + 1, spec.copy())
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate page", modifier = Modifier.size(14.dp))
                            }

                            IconButton(
                                onClick = {
                                    if (pageSpecs.size > 1) {
                                        pageSpecs.removeAt(idx)
                                        selectedForExtraction.remove(idx)
                                    }
                                },
                                enabled = pageSpecs.size > 1,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete page",
                                    tint = if (pageSpecs.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (idx < pageSpecs.size - 1) {
                                        val item = pageSpecs.removeAt(idx)
                                        pageSpecs.add(idx + 1, item)
                                    }
                                },
                                enabled = idx < pageSpecs.size - 1,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ArrowForwardIos, contentDescription = "Move page later", modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MergePdfsTab(
    allDocuments: List<DocumentEntity>,
    initialDocId: Long,
    onMerge: (List<Long>, String) -> Unit
) {
    val selectedIds = remember {
        mutableStateListOf(initialDocId).apply {
            allDocuments.firstOrNull { it.id != initialDocId }?.let { add(it.id) }
        }
    }
    var mergedTitle by remember { mutableStateOf("Combined Folio Anthology") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = mergedTitle,
            onValueChange = { mergedTitle = it },
            label = { Text("Merged Output PDF Title") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("merge_title_input")
        )

        Text(
            text = "Select PDFs to Merge (${selectedIds.size} selected)",
            style = MaterialTheme.typography.titleMedium
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(allDocuments, key = { it.id }) { item ->
                val isSelected = selectedIds.contains(item.id)
                val orderNum = selectedIds.indexOf(item.id) + 1
                Surface(
                    onClick = {
                        if (isSelected) selectedIds.remove(item.id)
                        else selectedIds.add(item.id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = {
                                    if (isSelected) selectedIds.remove(item.id)
                                    else selectedIds.add(item.id)
                                }
                            )
                            Column {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.pageCount} pages  •  ${FolioViewModel.formatBytes(item.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isSelected) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "#$orderNum",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onMerge(selectedIds.toList(), mergedTitle) },
            enabled = selectedIds.size >= 2,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("execute_merge_button")
        ) {
            Icon(Icons.Default.MergeType, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Merge ${selectedIds.size} PDFs into One")
        }
    }
}

@Composable
private fun WatermarkAndHeaderFooterTab(
    doc: DocumentEntity,
    overwriteOriginal: Boolean,
    onApplyStamps: (String, String, String, Boolean) -> Unit
) {
    var watermarkText by remember { mutableStateOf("CONFIDENTIAL • FOLIO") }
    var headerText by remember(doc.title) { mutableStateOf(doc.title) }
    var footerText by remember { mutableStateOf("Archival Edition") }
    var includePageNumbers by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Diagonal Watermark & Running Page Stamps", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = watermarkText,
            onValueChange = { watermarkText = it },
            label = { Text("Diagonal Watermark Text (Leave blank for none)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("watermark_text_input")
        )

        OutlinedTextField(
            value = headerText,
            onValueChange = { headerText = it },
            label = { Text("Top Running Header Text") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("header_text_input")
        )

        OutlinedTextField(
            value = footerText,
            onValueChange = { footerText = it },
            label = { Text("Bottom Running Footer Text") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("footer_text_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stamp Page Numbers (Page X of ${doc.pageCount})", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = includePageNumbers,
                onCheckedChange = { includePageNumbers = it }
            )
        }

        Button(
            onClick = { onApplyStamps(watermarkText, headerText, footerText, includePageNumbers) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("apply_watermark_button")
        ) {
            Icon(Icons.Default.FormatListNumbered, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (overwriteOriginal) "Stamp onto Original PDF" else "Create Stamped PDF Copy")
        }
    }
}

@Composable
private fun PasswordSecurityTab(
    doc: DocumentEntity,
    overwriteOriginal: Boolean,
    onProtect: (String) -> Unit,
    onRemovePassword: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (doc.isPasswordProtected) {
                "Status: Password Protected (128-bit Encryption)"
            } else {
                "Status: Unencrypted Standard PDF"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("PDF Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("security_password_input")
        )

        Button(
            onClick = { onProtect(password) },
            enabled = password.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("encrypt_pdf_button")
        ) {
            Icon(Icons.Default.Lock, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (overwriteOriginal) "Encrypt Original PDF" else "Save Password-Protected Copy")
        }

        if (doc.isPasswordProtected) {
            OutlinedButton(
                onClick = { onRemovePassword(password) },
                enabled = password.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("remove_password_button")
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Authorize & Remove Password")
            }
        }
    }
}

@Composable
private fun QualityReorganizerShareTab(
    doc: DocumentEntity,
    overwriteOriginal: Boolean,
    onLaunchUniversalCompressor: () -> Unit = {},
    onReorganize: (targetDpi: Int, colorMode: PdfReorgColorMode, jpegQuality: Float) -> Unit,
    onFlattenAnnotations: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit
) {
    var targetDpi by remember { mutableIntStateOf(220) }
    var colorMode by remember { mutableStateOf(PdfReorgColorMode.ORIGINAL) }
    var jpegQuality by remember { mutableFloatStateOf(0.86f) }

    val dpiPresets = listOf(
        120 to "120 DPI (Compact)",
        150 to "150 DPI (Balanced)",
        220 to "220 DPI (Crisp HD)",
        300 to "300 DPI (Print)"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "0–100% Ultra & Extreme Compressor Studio",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Compress PDF, Photo, Video & Animated GIFs at any exact 0–100% range or 1-tap Extreme Compress.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onLaunchUniversalCompressor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("studio_launch_universal_compressor_button")
                ) {
                    Icon(Icons.Default.Compress, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open 0–100% & Extreme Compressor")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PDF Quality Re-organizer", style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                Text(
                    "Current File Size: ${FolioViewModel.formatBytes(doc.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )

                Text("Target Resolution (DPI)", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dpiPresets) { (dpi, label) ->
                        FilterChip(
                            selected = targetDpi == dpi,
                            onClick = { targetDpi = dpi },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text("Color Profile", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PdfReorgColorMode.entries) { mode ->
                        FilterChip(
                            selected = colorMode == mode,
                            onClick = { colorMode = mode },
                            label = { Text(mode.displayName, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Quality ${(jpegQuality * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                    Slider(
                        value = jpegQuality,
                        onValueChange = { jpegQuality = it },
                        valueRange = 0.45f..0.96f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = { onReorganize(targetDpi, colorMode, jpegQuality) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("compress_pdf_button")
                ) {
                    Icon(Icons.Default.Compress, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (overwriteOriginal) "Re-organize Original PDF" else "Save Re-organized Copy",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Flatten Annotations Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Flatten Vector Annotations", style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                OutlinedButton(
                    onClick = onFlattenAnnotations,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("studio_flatten_button")
                ) {
                    Icon(Icons.Default.Layers, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Flatten Annotations into PDF", maxLines = 1, softWrap = false)
                }
            }
        }

        // Native Share & Print Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onShare,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("studio_share_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share PDF", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onPrint,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("studio_print_button")
            ) {
                Icon(Icons.Default.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Print PDF", maxLines = 1, softWrap = false)
            }
        }
    }
}
