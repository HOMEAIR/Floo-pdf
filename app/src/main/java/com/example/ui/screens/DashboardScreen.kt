package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.R
import com.example.converter.CompressMediaType
import com.example.core.database.DocumentCategory
import com.example.ui.screens.lab.ScienceIctLabWorkspace
import com.example.core.database.DocumentEntity
import com.example.core.database.DocumentSortOrder
import com.example.core.database.HistoryEntity
import com.example.core.database.PdfRenderQuality
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.RefreshRateMode
import com.example.core.database.UserSettingsState
import com.example.core.display.LocalRefreshRateBooster
import com.example.pdf.engine.PdfEngine
import com.example.ui.theme.FolioThemeMode
import com.example.ui.theme.rememberSilkyFlingBehavior
import com.example.ui.theme.smoothPressScale
import com.example.viewmodel.AppScreen
import com.example.viewmodel.DashboardSection
import com.example.viewmodel.FolioViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: FolioViewModel,
    documents: List<DocumentEntity>,
    starredDocuments: List<DocumentEntity>,
    historyEntries: List<HistoryEntity>,
    currentSection: DashboardSection,
    selectedFolder: String?,
    searchQuery: String,
    settings: UserSettingsState,
    onRequestOpenPdfPicker: () -> Unit,
    onRequestPickCompressorMedia: (CompressMediaType) -> Unit = {},
    onRequestImportWordDoc: () -> Unit = {}
) {
    val context = LocalContext.current
    var isSearchExpanded by remember { mutableStateOf(false) }
    var showThemeSettingsSheet by remember { mutableStateOf(false) }
    var showWordStudioLauncherSheet by remember { mutableStateOf(false) }
    var documentToRename by remember { mutableStateOf<DocumentEntity?>(null) }

    val compressorCategory by viewModel.compressorCategory.collectAsState()
    val compressorInputItem by viewModel.compressorInputItem.collectAsState()
    val compressorPercent by viewModel.compressorPercent.collectAsState()
    val compressorExtremeMode by viewModel.compressorExtremeMode.collectAsState()
    val compressorGrayscalePdf by viewModel.compressorGrayscalePdf.collectAsState()
    val isCompressingMedia by viewModel.isCompressingMedia.collectAsState()
    val compressionProgress by viewModel.compressionProgress.collectAsState()
    val lastCompressionResult by viewModel.lastCompressionResult.collectAsState()

    val filteredDocuments = remember(
        documents,
        starredDocuments,
        currentSection,
        selectedFolder,
        searchQuery,
        settings.documentSortOrder
    ) {
        val base = when (currentSection) {
            DashboardSection.RECENT -> documents.sortedByDescending { it.lastOpenedAt }.take(600)
            DashboardSection.ALL_PDFS -> documents.filter { it.category != DocumentCategory.WORD_DOC.name }
            DashboardSection.NOTES -> documents.filter { it.category == DocumentCategory.NOTEBOOK.name }
            DashboardSection.STARRED -> starredDocuments
            DashboardSection.FOLDERS -> {
                if (selectedFolder == null) documents
                else documents.filter { it.folderName.equals(selectedFolder, ignoreCase = true) }
            }
            DashboardSection.COMPRESSOR -> documents
            DashboardSection.SCIENCE_LAB -> documents
            DashboardSection.HISTORY -> documents
        }
        val searched = if (searchQuery.isBlank()) {
            base
        } else {
            base.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.folderName.contains(searchQuery, ignoreCase = true)
            }
        }
        when (settings.documentSortOrder) {
            DocumentSortOrder.RECENT -> searched.sortedByDescending { it.lastOpenedAt }
            DocumentSortOrder.NAME_ASC -> searched.sortedBy { it.title.lowercase(Locale.getDefault()) }
            DocumentSortOrder.SIZE_DESC -> searched.sortedByDescending { it.fileSizeBytes }
            DocumentSortOrder.PROGRESS_DESC -> searched.sortedByDescending { it.readingProgress }
        }
    }

    val allFolders = remember(documents) {
        documents.map { it.folderName }.distinct().sorted()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 700.dp
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bottomScrollPadding = if (isExpandedScreen) 18.dp else navBarBottom + 108.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent
        ) { _ ->
            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                if (isExpandedScreen) {
                    DashboardNavigationRail(
                        currentSection = currentSection,
                        onSelectSection = { viewModel.selectDashboardSection(it) }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Classic Premium Editorial Top Header (cleanly respects statusBars)
                    DashboardTopBar(
                        currentSectionTitle = if (currentSection == DashboardSection.FOLDERS && selectedFolder != null) {
                            selectedFolder
                        } else {
                            "Folio"
                        },
                        documentCount = documents.size,
                        isGridView = settings.isGridView,
                        masterSoundEnabled = settings.masterSoundEnabled,
                        isSearchExpanded = isSearchExpanded,
                        searchQuery = searchQuery,
                        onToggleSearch = {
                            isSearchExpanded = !isSearchExpanded
                            if (!isSearchExpanded) viewModel.setSearchQuery("")
                        },
                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                        onToggleGridView = { viewModel.toggleGridListView() },
                        onToggleMasterSound = { viewModel.updateMasterSound(!settings.masterSoundEnabled) },
                        onOpenThemeSheet = { showThemeSettingsSheet = true }
                    )

                    // Everything below the slim top Header scrolls smoothly upward with the library!
                    val latestDoc = documents.firstOrNull()
                    val scrollableSubHeader: @Composable () -> Unit = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Colorful Classic Studio Action Strip
                            StudioQuickActionsRow(
                                onOpenPdf = onRequestOpenPdfPicker,
                                onOpenWordStudio = { showWordStudioLauncherSheet = true },
                                onOpenScienceLab = { viewModel.navigateToScreen(AppScreen.SCIENCE_ICT_LAB) },
                                onOpenScanner = { viewModel.navigateToScreen(AppScreen.DOCUMENT_SCANNER) },
                                onCreateNotebook = { viewModel.navigateToScreen(AppScreen.CREATE_NOTEBOOK) },
                                onImageToPdf = { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) },
                                onDocToPdf = { viewModel.navigateToScreen(AppScreen.DOC_TO_PDF) },
                                onOpenCompressor = { viewModel.openUniversalCompressor() },
                                onPdfTools = {
                                    documents.firstOrNull { it.category != DocumentCategory.WORD_DOC.name }?.let { firstDoc ->
                                        viewModel.openDocument(firstDoc.id, openInManagementStudio = true)
                                    } ?: onRequestOpenPdfPicker()
                                }
                            )

                            // Continue Reading Spotlight Card (clean, classic focal hero on Recent/All when not searching)
                            if (latestDoc != null &&
                                searchQuery.isBlank() &&
                                (currentSection == DashboardSection.RECENT || currentSection == DashboardSection.ALL_PDFS)
                            ) {
                                ContinueReadingSpotlightCard(
                                    doc = latestDoc,
                                    pdfEngine = viewModel.pdfEngine,
                                    onResume = { viewModel.openDocument(latestDoc.id) }
                                )
                            }

                            // Quick "+ New Notebook" banner when browsing the dedicated Note tab
                            if (currentSection == DashboardSection.NOTES) {
                                Surface(
                                    onClick = { viewModel.navigateToScreen(AppScreen.CREATE_NOTEBOOK) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 6.dp)
                                        .testTag("notes_tab_create_notebook_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.EditNote,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Notepad & Notebooks",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Create ruled, grid, dotted or Cornell study notebooks",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "New Notebook",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            // Google Drive-style Sort Row (Recent / Name A–Z / Largest / Progress)
                            if (currentSection != DashboardSection.HISTORY &&
                                currentSection != DashboardSection.COMPRESSOR &&
                                currentSection != DashboardSection.SCIENCE_LAB
                            ) {
                                DocumentSortBar(
                                    currentSort = settings.documentSortOrder,
                                    onSelectSort = { viewModel.updateDocumentSortOrder(it) }
                                )
                            }

                            // Folders filter bar when inside Folders tab
                            if (currentSection == DashboardSection.FOLDERS) {
                                FoldersSectionBar(
                                    folders = allFolders,
                                    selectedFolder = selectedFolder,
                                    onSelectFolder = { viewModel.selectFolderFilter(it) }
                                )
                            }
                        }
                    }

                    // Section Content (Header sub-sections scroll seamlessly with items!)
                    when (currentSection) {
                        DashboardSection.COMPRESSOR -> {
                            UniversalCompressorStudioBody(
                                allDocuments = documents,
                                activeCategory = compressorCategory,
                                currentInput = compressorInputItem,
                                compressionPercent = compressorPercent,
                                isExtremeMode = compressorExtremeMode,
                                grayscalePdfOptimize = compressorGrayscalePdf,
                                isCompressing = isCompressingMedia,
                                compressionProgress = compressionProgress,
                                lastResult = lastCompressionResult,
                                onSelectCategory = { viewModel.selectCompressorCategory(it) },
                                onSelectLibraryPdf = { viewModel.selectLibraryPdfForCompression(it) },
                                onPickExternalMedia = { onRequestPickCompressorMedia(it) },
                                onLoadSampleMedia = { viewModel.loadSampleMediaForCompression(it) },
                                onUpdatePercent = { viewModel.updateCompressorPercent(it) },
                                onToggleExtremeMode = { viewModel.toggleCompressorExtremeMode(it) },
                                onToggleGrayscalePdf = { viewModel.toggleCompressorGrayscalePdf(it) },
                                onStartCompression = { forceExtreme -> viewModel.runUniversalCompression(forceExtreme) },
                                onShareResult = { viewModel.shareCompressedMediaResult(it) },
                                onSaveCompressedPdfToLibrary = { res, overwrite ->
                                    viewModel.saveCompressedPdfResultToLibrary(res, overwrite)
                                },
                                modifier = Modifier.fillMaxSize(),
                                bottomContentPadding = bottomScrollPadding
                            )
                        }
                        DashboardSection.SCIENCE_LAB -> {
                            ScienceIctLabWorkspace(
                                allDocuments = documents,
                                onExportReportPdf = { report ->
                                    viewModel.exportLabReportToPdf(report, openInReader = true)
                                },
                                onCreateNoteFromReport = { report ->
                                    viewModel.createStudyNoteFromLabReport(report)
                                },
                                onAppendReportToNote = { report, targetNote ->
                                    viewModel.appendLabReportToExistingNote(report, targetNote)
                                },
                                modifier = Modifier.fillMaxSize(),
                                bottomContentPadding = bottomScrollPadding
                            )
                        }
                        DashboardSection.HISTORY -> {
                            HistorySectionView(
                                historyEntries = historyEntries,
                                headerContent = scrollableSubHeader,
                                onOpenDocId = { docId -> viewModel.openDocument(docId) },
                                onClearHistory = { viewModel.clearReadingHistory() },
                                bottomContentPadding = bottomScrollPadding
                            )
                        }
                        else -> {
                            DocumentCollectionView(
                                documents = filteredDocuments,
                                isGridView = settings.isGridView,
                                isExpandedScreen = isExpandedScreen,
                                pdfEngine = viewModel.pdfEngine,
                                headerContent = scrollableSubHeader,
                                onOpenDoc = { viewModel.openDocument(it.id) },
                                onOpenStudioTools = { viewModel.openDocument(it.id, openInManagementStudio = true) },
                                onToggleStar = { viewModel.toggleStarDocument(it) },
                                onRename = { documentToRename = it },
                                onShare = { viewModel.shareDocument(it) },
                                onPrint = { viewModel.printDocument(context, it) },
                                onDelete = { viewModel.deleteDocument(it) },
                                onOpenPdfPicker = onRequestOpenPdfPicker,
                                bottomContentPadding = bottomScrollPadding
                            )
                        }
                    }
                }
            }
        }

        if (!isExpandedScreen) {
            DashboardBottomBar(
                currentSection = currentSection,
                onSelectSection = { viewModel.selectDashboardSection(it) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Rename & Move Folder Bottom Modal Plate
    documentToRename?.let { doc ->
        var newTitle by remember(doc) { mutableStateOf(doc.title) }
        var newFolder by remember(doc) { mutableStateOf(doc.folderName) }

        FolioBottomModalPlate(
            onDismissRequest = { documentToRename = null },
            title = "Rename & Move",
            subtitle = "Update document title and library folder",
            icon = Icons.Outlined.Folder,
            scrollable = false,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { documentToRename = null },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    androidx.compose.material3.Button(
                        onClick = {
                            viewModel.renameDocument(doc, newTitle, newFolder)
                            documentToRename = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).testTag("rename_confirm_button")
                    ) {
                        Text("Save Changes", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
        ) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rename_title_input")
                )
                OutlinedTextField(
                    value = newFolder,
                    onValueChange = { newFolder = it },
                    label = { Text("Folder") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rename_folder_input")
                )
            }
        }
    }

    // Theme, Reading, Quality & Acoustic Physics Sheet
    if (showThemeSettingsSheet) {
        ThemeAndSoundSettingsSheet(
            settings = settings,
            onSelectTheme = { viewModel.updateThemeMode(it) },
            onSelectBookTheme = { viewModel.updateReaderFilter(it) },
            onToggleSystemDark = { viewModel.updateFollowSystemDark(it) },
            onToggleMasterSound = { viewModel.updateMasterSound(it) },
            onToggleLandscapeSpread = { viewModel.updateLandscapeTwoPageSpread(it) },
            onSelectRenderQuality = { viewModel.updatePdfRenderQuality(it) },
            onSelectRefreshRate = { viewModel.updateRefreshRateMode(it) },
            onUpdatePageTurnSound = { enabled, vol -> viewModel.updatePageTurnSound(enabled, vol) },
            onUpdateWritingSounds = { pencil, pen, hi, er, vol ->
                viewModel.updateWritingSounds(pencil, pen, hi, er, vol)
            },
            onToggleHaptics = { viewModel.updateHaptics(it) },
            onTogglePalmRejection = { viewModel.updateStylusPalmRejection(it) },
            onDismiss = { showThemeSettingsSheet = false }
        )
    }

    // Word Studio Hub Modal (accessible via Quick Actions "Word Studio" strip)
    if (showWordStudioLauncherSheet) {
        val wordDocsList = remember(documents) {
            documents.filter { it.category == DocumentCategory.WORD_DOC.name }
                .sortedByDescending { it.lastOpenedAt }
        }
        FolioBottomModalPlate(
            onDismissRequest = { showWordStudioLauncherSheet = false },
            title = "Word Studio & Reader",
            subtitle = "Create, view, edit & export .DOCX / PDF",
            icon = Icons.Default.Description,
            scrollable = false,
            maxBodyHeight = 560.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
            ) {
                WordDocsDashboardTab(
                    wordDocuments = wordDocsList,
                    headerContent = {},
                    onCreateFromTemplate = { tpl ->
                        showWordStudioLauncherSheet = false
                        viewModel.createNewWordDocument(tpl)
                    },
                    onImportExternalWordDoc = {
                        showWordStudioLauncherSheet = false
                        onRequestImportWordDoc()
                    },
                    onOpenWordDoc = { doc ->
                        showWordStudioLauncherSheet = false
                        viewModel.openWordDocument(doc.id)
                    },
                    onToggleStar = { viewModel.toggleStarDocument(it) },
                    onRenameDoc = { documentToRename = it },
                    onDeleteDoc = { viewModel.deleteDocument(it) },
                    bottomContentPadding = 16.dp
                )
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    currentSectionTitle: String,
    documentCount: Int,
    isGridView: Boolean,
    masterSoundEnabled: Boolean,
    isSearchExpanded: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleGridView: () -> Unit,
    onToggleMasterSound: () -> Unit,
    onOpenThemeSheet: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Official 1:1 Folio PDF App Logo Emblem
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(12.dp),
                                ambientColor = Color(0xFF00F0FF),
                                spotColor = Color(0xFF2563EB)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF00F0FF).copy(alpha = 0.85f),
                                        Color(0xFFA855F7).copy(alpha = 0.65f)
                                    )
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_folio_logo_main),
                            contentDescription = "Folio PDF logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = currentSectionTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier.minimumInteractiveComponentSize().size(38.dp).testTag("search_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search documents",
                                tint = if (isSearchExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleMasterSound,
                            modifier = Modifier.minimumInteractiveComponentSize().size(38.dp).testTag("dashboard_sound_toggle")
                        ) {
                            Icon(
                                imageVector = if (masterSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = if (masterSoundEnabled) "Mute sounds" else "Enable sounds",
                                tint = if (masterSoundEnabled) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleGridView,
                            modifier = Modifier.minimumInteractiveComponentSize().size(38.dp).testTag("layout_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Default.GridView,
                                contentDescription = if (isGridView) "Switch to List View" else "Switch to Grid View",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Surface(
                            onClick = onOpenThemeSheet,
                            shape = RoundedCornerShape(13.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("theme_settings_button")
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isSearchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search titles or folders…", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("dashboard_search_input")
                )
            }
        }
    }
}

@Composable
private fun ContinueReadingSpotlightCard(
    doc: DocumentEntity,
    pdfEngine: PdfEngine,
    onResume: () -> Unit
) {
    val isWordDoc = doc.category == DocumentCategory.WORD_DOC.name
    val targetPage = doc.currentPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
    var coverBitmap by remember(doc.filePath, targetPage, doc.lastOpenedAt, isWordDoc) {
        mutableStateOf(
            if (!doc.isPasswordProtected && !isWordDoc) pdfEngine.getCachedPageSync(doc.filePath, targetPage, 220) else null
        )
    }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(doc.filePath, targetPage, doc.lastOpenedAt, doc.isPasswordProtected, isWordDoc) {
        if (!doc.isPasswordProtected && !isWordDoc && coverBitmap == null) {
            coverBitmap = pdfEngine.renderPage(
                filePath = doc.filePath,
                pageIndex = targetPage,
                targetWidthPx = 220
            )
        }
    }

    Surface(
        onClick = onResume,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .smoothPressScale(interactionSource)
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF00F0FF).copy(alpha = 0.65f),
                        Color(0xFF3B82F6).copy(alpha = 0.55f),
                        Color(0xFFA855F7).copy(alpha = 0.50f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("continue_reading_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF00F0FF).copy(alpha = 0.12f),
                            Color(0xFF2563EB).copy(alpha = 0.08f),
                            Color(0xFFA855F7).copy(alpha = 0.10f)
                        )
                    )
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Mini Book Cover Thumbnail
            Box(
                modifier = Modifier
                    .size(48.dp, 64.dp)
                    .shadow(4.dp, RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                    .background(Color(0xFFFDFBF7)),
                contentAlignment = Alignment.Center
            ) {
                if (coverBitmap != null && !coverBitmap!!.isRecycled) {
                    Image(
                        bitmap = coverBitmap!!.asImageBitmap(),
                        contentDescription = doc.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (isWordDoc) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF2563EB).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "W",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF2563EB)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.AutoStories,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "CONTINUE READING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { doc.readingProgress.coerceIn(0.03f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "${doc.currentPage + 1}/${doc.pageCount}P",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioQuickActionsRow(
    onOpenPdf: () -> Unit,
    onOpenWordStudio: () -> Unit,
    onOpenScienceLab: () -> Unit,
    onOpenScanner: () -> Unit,
    onCreateNotebook: () -> Unit,
    onImageToPdf: () -> Unit,
    onDocToPdf: () -> Unit,
    onOpenCompressor: () -> Unit,
    onPdfTools: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        flingBehavior = rememberSilkyFlingBehavior(),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            QuickActionChip(
                label = "Open PDF",
                icon = Icons.Default.PictureAsPdf,
                accentColor = Color(0xFFEA580C),
                isPrimary = true,
                onClick = onOpenPdf,
                testTag = "action_open_pdf"
            )
        }
        item {
            QuickActionChip(
                label = "Science Lab",
                icon = Icons.Default.Science,
                accentColor = Color(0xFF0EA5E9),
                isPrimary = false,
                onClick = onOpenScienceLab,
                testTag = "action_science_lab"
            )
        }
        item {
            QuickActionChip(
                label = "Word Studio",
                icon = Icons.Default.Description,
                accentColor = Color(0xFF2563EB),
                isPrimary = false,
                onClick = onOpenWordStudio,
                testTag = "action_word_studio"
            )
        }
        item {
            QuickActionChip(
                label = "0–100% Compress",
                icon = Icons.Default.Compress,
                accentColor = Color(0xFF0EA5E9),
                isPrimary = false,
                onClick = onOpenCompressor,
                testTag = "action_universal_compressor"
            )
        }
        item {
            QuickActionChip(
                label = "Scan PDF",
                icon = Icons.Default.DocumentScanner,
                accentColor = Color(0xFF059669),
                isPrimary = false,
                onClick = onOpenScanner,
                testTag = "action_scan_pdf"
            )
        }
        item {
            QuickActionChip(
                label = "Notebook",
                icon = Icons.Default.EditNote,
                accentColor = Color(0xFF4F46E5),
                isPrimary = false,
                onClick = onCreateNotebook,
                testTag = "action_create_notebook"
            )
        }
        item {
            QuickActionChip(
                label = "Img → PDF",
                icon = Icons.Default.Image,
                accentColor = Color(0xFFE11D48),
                isPrimary = false,
                onClick = onImageToPdf,
                testTag = "action_image_to_pdf"
            )
        }
        item {
            QuickActionChip(
                label = "Doc → PDF",
                icon = Icons.AutoMirrored.Filled.Article,
                accentColor = Color(0xFFD97706),
                isPrimary = false,
                onClick = onDocToPdf,
                testTag = "action_doc_to_pdf"
            )
        }
        item {
            QuickActionChip(
                label = "PDF Studio",
                icon = Icons.Default.Build,
                accentColor = Color(0xFF0D9488),
                isPrimary = false,
                onClick = onPdfTools,
                testTag = "action_pdf_studio"
            )
        }
    }
}

@Composable
private fun DocumentSortBar(
    currentSort: DocumentSortOrder,
    onSelectSort: (DocumentSortOrder) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        flingBehavior = rememberSilkyFlingBehavior(),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(DocumentSortOrder.entries) { order ->
            FilterChip(
                selected = currentSort == order,
                onClick = { onSelectSort(order) },
                label = { Text(order.displayName, maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isPrimary: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (isPrimary) accentColor else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    val fg = if (isPrimary) Color.White else MaterialTheme.colorScheme.onSurface
    val borderBrush = if (isPrimary) {
        Brush.horizontalGradient(listOf(Color(0xFFFFA94D), accentColor, Color(0xFFFF5E3A)))
    } else {
        Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.65f), Color(0xFF3B82F6).copy(alpha = 0.38f)))
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        tonalElevation = 0.dp,
        modifier = Modifier
            .smoothPressScale(interactionSource)
            .minimumInteractiveComponentSize()
            .border(1.1.dp, borderBrush, RoundedCornerShape(14.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isPrimary) Color.White.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isPrimary) Color.White else accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FoldersSectionBar(
    folders: List<String>,
    selectedFolder: String?,
    onSelectFolder: (String?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedFolder == null,
                onClick = { onSelectFolder(null) },
                label = { Text("All Folders") },
                leadingIcon = {
                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
        items(folders) { folder ->
            FilterChip(
                selected = selectedFolder.equals(folder, ignoreCase = true),
                onClick = { onSelectFolder(folder) },
                label = { Text(folder) },
                leadingIcon = {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
private fun DocumentCollectionView(
    documents: List<DocumentEntity>,
    isGridView: Boolean,
    isExpandedScreen: Boolean,
    pdfEngine: PdfEngine,
    headerContent: @Composable () -> Unit,
    onOpenDoc: (DocumentEntity) -> Unit,
    onOpenStudioTools: (DocumentEntity) -> Unit,
    onToggleStar: (DocumentEntity) -> Unit,
    onRename: (DocumentEntity) -> Unit,
    onShare: (DocumentEntity) -> Unit,
    onPrint: (DocumentEntity) -> Unit,
    onDelete: (DocumentEntity) -> Unit,
    onOpenPdfPicker: () -> Unit,
    bottomContentPadding: Dp = 18.dp
) {
    val boostRefreshRate = LocalRefreshRateBooster.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) boostRefreshRate()
        }

        val minCellWidth = if (isExpandedScreen) 195.dp else 156.dp
        val columnCount = ((maxWidth - 36.dp) / minCellWidth).toInt().coerceAtLeast(2)
        val gridRows = remember(documents, columnCount, isGridView) {
            if (isGridView) documents.chunked(columnCount) else emptyList()
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 2.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(if (isGridView) 16.dp else 10.dp),
            flingBehavior = rememberSilkyFlingBehavior(),
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (isGridView) "documents_grid" else "documents_list")
        ) {
            // Scrollable sub-header (Quick Actions, Continue Reading, Sort & Category tabs)
            item(key = "dashboard_scrollable_subheader") {
                headerContent()
            }

            if (documents.isEmpty()) {
                item(key = "dashboard_empty_library") {
                    EmptyLibraryView(onOpenPdfPicker = onOpenPdfPicker)
                }
            } else if (isGridView) {
                items(
                    items = gridRows,
                    key = { rowDocs -> "row_${rowDocs.joinToString("_") { it.id.toString() }}" }
                ) { rowDocs ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .animateItem(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        rowDocs.forEach { doc ->
                            Box(modifier = Modifier.weight(1f)) {
                                DocumentBookCoverGridItem(
                                    doc = doc,
                                    pdfEngine = pdfEngine,
                                    onOpen = { onOpenDoc(doc) },
                                    onOpenStudioTools = { onOpenStudioTools(doc) },
                                    onToggleStar = { onToggleStar(doc) },
                                    onRename = { onRename(doc) },
                                    onShare = { onShare(doc) },
                                    onPrint = { onPrint(doc) },
                                    onDelete = { onDelete(doc) }
                                )
                            }
                        }
                        repeat(columnCount - rowDocs.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(documents, key = { it.id }) { doc ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .animateItem()
                    ) {
                        DocumentRowListItem(
                            doc = doc,
                            pdfEngine = pdfEngine,
                            onOpen = { onOpenDoc(doc) },
                            onOpenStudioTools = { onOpenStudioTools(doc) },
                            onToggleStar = { onToggleStar(doc) },
                            onRename = { onRename(doc) },
                            onShare = { onShare(doc) },
                            onPrint = { onPrint(doc) },
                            onDelete = { onDelete(doc) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentBookCoverGridItem(
    doc: DocumentEntity,
    pdfEngine: PdfEngine,
    onOpen: () -> Unit,
    onOpenStudioTools: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit
) {
    val isWordDoc = doc.category == DocumentCategory.WORD_DOC.name
    val thumbWidth = com.example.core.performance.SilentPerformanceBoosterEngine.optimalCoverThumbnailWidthPx
    var coverBitmap by remember(doc.filePath, doc.lastOpenedAt, isWordDoc) {
        mutableStateOf(
            if (!doc.isPasswordProtected && !isWordDoc) pdfEngine.getCachedPageSync(doc.filePath, 0, thumbWidth) else null
        )
    }
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(doc.filePath, doc.lastOpenedAt, doc.isPasswordProtected, isWordDoc) {
        if (!doc.isPasswordProtected && !isWordDoc && coverBitmap == null) {
            coverBitmap = pdfEngine.renderPage(
                filePath = doc.filePath,
                pageIndex = 0,
                targetWidthPx = thumbWidth
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("doc_grid_item_${doc.id}")
    ) {
        // Tactile Physical Book Cover Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .shadow(6.dp, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
                .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
                .background(Color(0xFFFDFBF7))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)
                )
        ) {
            if (coverBitmap != null && !coverBitmap!!.isRecycled) {
                Image(
                    bitmap = coverBitmap!!.asImageBitmap(),
                    contentDescription = doc.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isWordDoc) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1D4ED8).copy(alpha = 0.14f), Color(0xFF38BDF8).copy(alpha = 0.12f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2563EB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "W",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "WORD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB)
                        )
                    }
                }
            } else {
                // Password-protected or loading state cover
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(doc.coverColorHex).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.AutoStories,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            // Physical Left Spine Crease Overlay
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(12.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Page Count Pill Badge (Bottom Left)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "${doc.currentPage + 1}/${doc.pageCount}P",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            // Star Favorite Button (Top Right)
            IconButton(
                onClick = onToggleStar,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(38.dp)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
            ) {
                Icon(
                    imageVector = if (doc.isStarred) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (doc.isStarred) Color(0xFFFACC15) else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Bottom Reading Progress Bar
            LinearProgressIndicator(
                progress = { doc.readingProgress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Black.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .align(Alignment.BottomCenter)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Document Title + Context Menu Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatShortTime(doc.lastOpenedAt)}  •  ${(doc.readingProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp).testTag("doc_menu_${doc.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Document options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DocumentContextMenu(
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onOpen = onOpen,
                    onOpenStudioTools = onOpenStudioTools,
                    onRename = onRename,
                    onShare = onShare,
                    onPrint = onPrint,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun DocumentRowListItem(
    doc: DocumentEntity,
    pdfEngine: PdfEngine,
    onOpen: () -> Unit,
    onOpenStudioTools: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit
) {
    val isWordDoc = doc.category == DocumentCategory.WORD_DOC.name
    var coverBitmap by remember(doc.filePath, doc.lastOpenedAt, isWordDoc) {
        mutableStateOf(
            if (!doc.isPasswordProtected && !isWordDoc) pdfEngine.getCachedPageSync(doc.filePath, 0, 220) else null
        )
    }
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(doc.filePath, doc.lastOpenedAt, doc.isPasswordProtected, isWordDoc) {
        if (!doc.isPasswordProtected && !isWordDoc && coverBitmap == null) {
            coverBitmap = pdfEngine.renderPage(
                filePath = doc.filePath,
                pageIndex = 0,
                targetWidthPx = 220
            )
        }
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.74f),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.42f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        Color(0xFFA855F7).copy(alpha = 0.38f)
                    )
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("doc_list_item_${doc.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 11.dp, bottom = 11.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mini Book Cover Thumbnail
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFDFBF7))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (coverBitmap != null && !coverBitmap!!.isRecycled) {
                    Image(
                        bitmap = coverBitmap!!.asImageBitmap(),
                        contentDescription = doc.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (isWordDoc) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF2563EB).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "W",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF2563EB)
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${doc.folderName} • ${doc.currentPage + 1}/${doc.pageCount}P • ${formatShortTime(doc.lastOpenedAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { doc.readingProgress.coerceIn(0.03f, 1f) },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(3.5.dp)
                        .clip(CircleShape)
                )
            }

            // Vertically stacked Star & Menu buttons keep 48dp extra horizontal space so full PDF titles never clip
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onToggleStar,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (doc.isStarred) Icons.Default.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (doc.isStarred) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(36.dp).testTag("doc_list_menu_${doc.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DocumentContextMenu(
                        expanded = showMenu,
                        onDismiss = { showMenu = false },
                        onOpen = onOpen,
                        onOpenStudioTools = onOpenStudioTools,
                        onRename = onRename,
                        onShare = onShare,
                        onPrint = onPrint,
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenStudioTools: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("Read & Annotate") },
            leadingIcon = { Icon(Icons.Default.AutoStories, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpen()
            }
        )
        DropdownMenuItem(
            text = { Text("PDF Management Studio") },
            leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenStudioTools()
            }
        )
        DropdownMenuItem(
            text = { Text("Rename & Folder") },
            leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
            onClick = {
                onDismiss()
                onRename()
            }
        )
        DropdownMenuItem(
            text = { Text("Share PDF") },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = {
                onDismiss()
                onShare()
            }
        )
        DropdownMenuItem(
            text = { Text("Print PDF") },
            leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
            onClick = {
                onDismiss()
                onPrint()
            }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}

@Composable
private fun HistorySectionView(
    historyEntries: List<HistoryEntity>,
    headerContent: @Composable () -> Unit,
    onOpenDocId: (Long) -> Unit,
    onClearHistory: () -> Unit,
    bottomContentPadding: Dp = 18.dp
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 2.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        flingBehavior = rememberSilkyFlingBehavior(),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "history_scrollable_subheader") {
            headerContent()
        }

        if (historyEntries.isNotEmpty()) {
            item(key = "history_count_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${historyEntries.size} recent sessions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onClearHistory) {
                        Text("Clear History")
                    }
                }
            }
        }

        items(historyEntries, key = { it.id }) { item ->
            Surface(
                onClick = { onOpenDocId(item.documentId) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.74f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.38f),
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                Color(0xFFA855F7).copy(alpha = 0.32f)
                            )
                        ),
                        shape = RoundedCornerShape(14.dp)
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
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = item.documentTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.actionLabel}  •  Page ${item.pageIndex + 1} of ${item.totalPages}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = formatShortTime(item.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

@Composable
private fun EmptyLibraryView(onOpenPdfPicker: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_editorial_shelf_1795933551615),
            contentDescription = "Editorial Library",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "No Documents Found",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))
        QuickActionChip(
            label = "Open PDF Document",
            icon = Icons.Default.Add,
            isPrimary = true,
            onClick = onOpenPdfPicker,
            testTag = "empty_open_pdf_button"
        )
    }
}

@Composable
private fun DashboardBottomBar(
    currentSection: DashboardSection,
    onSelectSection: (DashboardSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val sections = DashboardSection.entries
    val count = sections.size
    val targetIdx = sections.indexOf(currentSection).coerceAtLeast(0)
    val wheelAnim = remember { Animatable(targetIdx.toFloat()) }
    val dialScope = rememberCoroutineScope()

    LaunchedEffect(targetIdx) {
        val currentMod = ((wheelAnim.value % count) + count) % count
        var delta = targetIdx.toFloat() - currentMod
        if (delta > count / 2f) delta -= count
        if (delta < -count / 2f) delta += count
        wheelAnim.animateTo(
            targetValue = wheelAnim.value + delta,
            animationSpec = spring(
                dampingRatio = 0.74f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.45f
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    val density = LocalDensity.current
    val archRisePx = with(density) { 26.dp.toPx() }
    val rimStrokePx = with(density) { 1.6.dp.toPx() }
    val curveDropPerUnitSqPx = with(density) { 2.35.dp.toPx() }
    val hubLiftPx = with(density) { 5.dp.toPx() }
    val stageHeightDp = 92.dp
    val itemSlotWidthDp = 54.dp

    val curvyDialerShape = remember(archRisePx) {
        GenericShape { size, _ ->
            moveTo(0f, archRisePx)
            cubicTo(
                size.width * 0.24f, archRisePx * 0.72f,
                size.width * 0.34f, 0f,
                size.width * 0.50f, 0f
            )
            cubicTo(
                size.width * 0.66f, 0f,
                size.width * 0.76f, archRisePx * 0.72f,
                size.width, archRisePx
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(curvyDialerShape)
            .background(
                if (isDark) {
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1F2633).copy(alpha = 0.94f),
                            Color(0xFF12161F).copy(alpha = 0.96f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.94f),
                            surfaceColor.copy(alpha = 0.92f),
                            surfaceVariantColor.copy(alpha = 0.90f)
                        )
                    )
                }
            )
    ) {
        // Curvy Dialer Rim Glow + Subtle Rotary Tick Marks & Center Hub Ring
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val rimPath = Path().apply {
                moveTo(0f, archRisePx)
                cubicTo(w * 0.24f, archRisePx * 0.72f, w * 0.34f, 0f, w * 0.50f, 0f)
                cubicTo(w * 0.66f, 0f, w * 0.76f, archRisePx * 0.72f, w, archRisePx)
            }
            drawPath(
                path = rimPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF00F0FF).copy(alpha = 0.58f),
                        primaryColor.copy(alpha = 0.85f),
                        Color(0xFFA855F7).copy(alpha = 0.82f),
                        Color(0xFFEC4899).copy(alpha = 0.58f)
                    )
                ),
                style = Stroke(width = rimStrokePx, cap = StrokeCap.Round)
            )

            // Rotary Dialer Radial Tick Arcs around outer dial curve
            val tickCount = 24
            for (t in 0..tickCount) {
                val frac = (t.toFloat() / tickCount) * 2f - 1f // -1..1
                val tx = w * 0.5f + frac * (w * 0.45f)
                val curveY = (frac * frac) * archRisePx * 0.94f
                val isMajor = t % 4 == 0
                val tickLen = if (isMajor) 6.dp.toPx() else 3.5.dp.toPx()
                drawLine(
                    color = (if (isMajor) primaryColor else outlineColor).copy(alpha = if (isMajor) 0.26f else 0.14f),
                    start = Offset(tx, curveY + 4.dp.toPx()),
                    end = Offset(tx, curveY + 4.dp.toPx() + tickLen),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Soft Halo Ring behind the Middle Selected Dial Hub
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, 34.dp.toPx()),
                    radius = 44.dp.toPx()
                ),
                radius = 44.dp.toPx(),
                center = Offset(w * 0.5f, 34.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeightDp)
                    .pointerInput(count) {
                        var accumulatedPx = 0f
                        val stepPx = (size.width.toFloat() / 7.2f).coerceAtLeast(36f)
                        detectHorizontalDragGestures(
                            onDragStart = { accumulatedPx = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                accumulatedPx += dragAmount
                                val stepDelta = -dragAmount / stepPx
                                dialScope.launch {
                                    wheelAnim.snapTo(wheelAnim.value + stepDelta)
                                }
                            },
                            onDragEnd = {
                                val snappedIdx = (((wheelAnim.value.roundToInt() % count) + count) % count)
                                val targetSection = sections[snappedIdx]
                                if (targetSection != currentSection) {
                                    onSelectSection(targetSection)
                                } else {
                                    dialScope.launch {
                                        val nearest = wheelAnim.value.roundToInt().toFloat()
                                        wheelAnim.animateTo(
                                            targetValue = nearest,
                                            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                dialScope.launch {
                                    wheelAnim.animateTo(
                                        targetValue = targetIdx.toFloat(),
                                        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        )
                    }
            ) {
                val totalW = with(density) { maxWidth.toPx() }
                val slotItemWPx = with(density) { itemSlotWidthDp.toPx() }
                val maxHalfSpreadPx = (totalW * 0.5f - slotItemWPx * 0.52f).coerceAtLeast(90f)
                val slotStepPx = maxHalfSpreadPx / 3.05f
                val currentWheelPos = wheelAnim.value

                sections.forEachIndexed { idx, section ->
                    var slotOffset = ((idx - currentWheelPos) % count + count) % count
                    if (slotOffset > count / 2f) slotOffset -= count
                    val absOffset = abs(slotOffset)
                    val isCenterFocus = absOffset < 0.42f
                    val selected = currentSection == section

                    val icon = when (section) {
                        DashboardSection.RECENT -> if (selected) Icons.Default.AutoStories else Icons.Outlined.PictureAsPdf
                        DashboardSection.ALL_PDFS -> if (selected) Icons.Default.PictureAsPdf else Icons.Outlined.PictureAsPdf
                        DashboardSection.NOTES -> Icons.Default.EditNote
                        DashboardSection.STARRED -> if (selected) Icons.Default.Star else Icons.Outlined.StarBorder
                        DashboardSection.FOLDERS -> if (selected) Icons.Default.Folder else Icons.Outlined.Folder
                        DashboardSection.COMPRESSOR -> Icons.Default.Compress
                        DashboardSection.SCIENCE_LAB -> Icons.Default.Science
                        DashboardSection.HISTORY -> if (selected) Icons.Default.History else Icons.Outlined.History
                    }
                    val shortLabel = when (section) {
                        DashboardSection.ALL_PDFS -> "PDFs"
                        DashboardSection.COMPRESSOR -> "Shrink"
                        else -> section.title
                    }

                    val centerXPx = totalW * 0.5f + slotOffset * slotStepPx
                    val arcDropPx = (slotOffset * slotOffset) * curveDropPerUnitSqPx - if (isCenterFocus) hubLiftPx else 0f
                    val topBasePx = with(density) { 10.dp.toPx() }
                    val itemScale = if (isCenterFocus) 1.10f else (1.0f - 0.055f * absOffset).coerceIn(0.80f, 1.0f)
                    val tiltDeg = slotOffset * 4.5f
                    val alphaVal = (1.0f - 0.12f * absOffset).coerceIn(0.55f, 1.0f)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .zIndex(10f - absOffset)
                            .offset {
                                IntOffset(
                                    x = (centerXPx - slotItemWPx * 0.5f).roundToInt(),
                                    y = (topBasePx + arcDropPx).roundToInt()
                                )
                            }
                            .width(itemSlotWidthDp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                                rotationZ = tiltDeg
                                alpha = alphaVal
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectSection(section) }
                            .padding(vertical = 2.dp)
                            .testTag("nav_tab_${section.name.lowercase()}")
                    ) {
                        if (isCenterFocus || selected) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = CircleShape,
                                        ambientColor = primaryColor.copy(alpha = 0.4f),
                                        spotColor = primaryColor.copy(alpha = 0.45f)
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(primaryColor, secondaryColor.copy(alpha = 0.92f))
                                        )
                                    )
                                    .border(
                                        width = 1.4.dp,
                                        brush = Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.85f),
                                                tertiaryColor.copy(alpha = 0.45f)
                                            )
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = section.title,
                                    tint = onPrimaryColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDark) {
                                            Color(0xFF283142).copy(alpha = 0.62f)
                                        } else {
                                            primaryContainerColor.copy(alpha = 0.36f)
                                        }
                                    )
                                    .border(
                                        width = 0.7.dp,
                                        color = outlineColor.copy(alpha = 0.22f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = section.title,
                                    tint = onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isCenterFocus || selected) 10.5.sp else 9.sp
                            ),
                            fontWeight = if (isCenterFocus || selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCenterFocus || selected) primaryColor else onSurfaceVariantColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardNavigationRail(
    currentSection: DashboardSection,
    onSelectSection: (DashboardSection) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        modifier = Modifier.fillMaxHeight()
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        DashboardSection.entries.forEach { section ->
            val selected = currentSection == section
            val icon = when (section) {
                DashboardSection.RECENT -> Icons.Default.AutoStories
                DashboardSection.ALL_PDFS -> Icons.Default.PictureAsPdf
                DashboardSection.NOTES -> Icons.Default.EditNote
                DashboardSection.STARRED -> Icons.Default.Star
                DashboardSection.FOLDERS -> Icons.Default.Folder
                DashboardSection.COMPRESSOR -> Icons.Default.Compress
                DashboardSection.SCIENCE_LAB -> Icons.Default.Science
                DashboardSection.HISTORY -> Icons.Default.History
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = { Icon(icon, contentDescription = section.title) },
                label = { Text(section.title) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeAndSoundSettingsSheet(
    settings: UserSettingsState,
    onSelectTheme: (FolioThemeMode) -> Unit,
    onSelectBookTheme: (ReaderColorFilterMode) -> Unit,
    onToggleSystemDark: (Boolean) -> Unit,
    onToggleMasterSound: (Boolean) -> Unit,
    onToggleLandscapeSpread: (Boolean) -> Unit,
    onSelectRenderQuality: (PdfRenderQuality) -> Unit,
    onSelectRefreshRate: (RefreshRateMode) -> Unit,
    onUpdatePageTurnSound: (Boolean, Float) -> Unit,
    onUpdateWritingSounds: (Boolean, Boolean, Boolean, Boolean, Float) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePalmRejection: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = All, 1 = Theme, 2 = Display, 3 = Sound
    val tabLabels = listOf("All", "Theme", "Display", "Audio")

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Folio Settings",
        subtitle = "Appearance, reading display & acoustics",
        icon = Icons.Default.Settings,
        maxBodyHeight = 590.dp,
        footer = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    ) {
        // Segmented Classic-Premium Settings Section Filter
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // SECTION 1: APP THEME & EYE RELAXATION
        if (activeTab == 0 || activeTab == 1) {
            FolioPlateSectionCard(
                title = "App Theme & Eye Comfort",
                subtitle = "Curated editorial & low-glare studio palettes",
                icon = Icons.Default.Palette
            ) {
                FolioThemeMode.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { mode ->
                            val isSelected = !settings.followSystemDark && settings.themeMode == mode
                            Surface(
                                onClick = {
                                    onToggleSystemDark(false)
                                    onSelectTheme(mode)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = mode.previewBg,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (isSelected) 2.2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_swatch_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(mode.previewAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (mode.isDark) Color.White else Color(0xFF1C1917),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Follow System Appearance",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = "Sync light/dark mode automatically with Android",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = settings.followSystemDark,
                        onCheckedChange = onToggleSystemDark
                    )
                }
            }

            FolioPlateSectionCard(
                title = "Book & Paper Tint",
                subtitle = "Comfortable page contrast for long sessions",
                icon = Icons.Default.AutoStories
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderColorFilterMode.entries.forEach { filter ->
                        val isSelected = settings.readerFilterMode == filter
                        val isDarkBook = filter == ReaderColorFilterMode.NIGHT_INVERT ||
                            filter == ReaderColorFilterMode.EYE_RELAX_TWILIGHT
                        Surface(
                            onClick = { onSelectBookTheme(filter) },
                            shape = RoundedCornerShape(13.dp),
                            color = Color(filter.swatchHex),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 2.2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.testTag("book_theme_swatch_${filter.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color(filter.swatchHex))
                                        .border(1.dp, if (isDarkBook) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.25f), CircleShape)
                                )
                                Text(
                                    text = filter.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isDarkBook) Color.White else Color(0xFF1C1917),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECTION 2: READING QUALITY & DISPLAY MOTION
        if (activeTab == 0 || activeTab == 2) {
            FolioPlateSectionCard(
                title = "Reading Display & Refresh Rate",
                subtitle = "Page spread, raster clarity & frame cadence",
                icon = Icons.Default.Tune
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Landscape 2-Page Spread",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = "Open book spreads side-by-side when rotated",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = settings.landscapeTwoPageSpread,
                        onCheckedChange = onToggleLandscapeSpread,
                        modifier = Modifier.testTag("settings_landscape_spread_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "PDF Sharpness Quality",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PdfRenderQuality.entries.forEach { q ->
                        FilterChip(
                            selected = settings.pdfRenderQuality == q,
                            onClick = { onSelectRenderQuality(q) },
                            label = { Text(q.displayName, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Text(
                    text = "Adaptive Display Refresh Rate",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RefreshRateMode.entries.forEach { hzMode ->
                        FilterChip(
                            selected = settings.refreshRateMode == hzMode,
                            onClick = { onSelectRefreshRate(hzMode) },
                            label = { Text(hzMode.displayName, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("settings_refresh_rate_${hzMode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // SECTION 3: ACOUSTIC PHYSICS, AUDIO & INPUT
        if (activeTab == 0 || activeTab == 3) {
            FolioPlateSectionCard(
                title = "Sound & Tactile Input",
                subtitle = "Paper acoustics, writing physics & stylus precision",
                icon = if (settings.masterSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (settings.masterSoundEnabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (settings.masterSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (settings.masterSoundEnabled) "All App Sounds: ON" else "All App Sounds: OFF",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Master toggle for paper & nib acoustics",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = settings.masterSoundEnabled,
                            onCheckedChange = onToggleMasterSound,
                            modifier = Modifier.testTag("master_sound_switch")
                        )
                    }
                }

                if (settings.masterSoundEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Physical Page-Turn Sound", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                        Switch(
                            checked = settings.pageTurnSoundEnabled,
                            onCheckedChange = { onUpdatePageTurnSound(it, settings.pageTurnVolume) }
                        )
                    }

                    if (settings.pageTurnSoundEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Volume", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            Slider(
                                value = settings.pageTurnVolume,
                                onValueChange = { onUpdatePageTurnSound(true, it) },
                                valueRange = 0.05f..1.0f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text(
                        text = "Writing Sound Effects",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = settings.pencilSoundEnabled,
                            onClick = {
                                onUpdateWritingSounds(
                                    !settings.pencilSoundEnabled,
                                    settings.penSoundEnabled,
                                    settings.highlighterSoundEnabled,
                                    settings.eraserSoundEnabled,
                                    settings.writingVolume
                                )
                            },
                            label = { Text("Pencil", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = settings.penSoundEnabled,
                            onClick = {
                                onUpdateWritingSounds(
                                    settings.pencilSoundEnabled,
                                    !settings.penSoundEnabled,
                                    settings.highlighterSoundEnabled,
                                    settings.eraserSoundEnabled,
                                    settings.writingVolume
                                )
                            },
                            label = { Text("Pen", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = settings.highlighterSoundEnabled,
                            onClick = {
                                onUpdateWritingSounds(
                                    settings.pencilSoundEnabled,
                                    settings.penSoundEnabled,
                                    !settings.highlighterSoundEnabled,
                                    settings.eraserSoundEnabled,
                                    settings.writingVolume
                                )
                            },
                            label = { Text("Marker", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = settings.eraserSoundEnabled,
                            onClick = {
                                onUpdateWritingSounds(
                                    settings.pencilSoundEnabled,
                                    settings.penSoundEnabled,
                                    settings.highlighterSoundEnabled,
                                    !settings.eraserSoundEnabled,
                                    settings.writingVolume
                                )
                            },
                            label = { Text("Eraser", maxLines = 1, softWrap = false) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Tactile Haptic Feedback", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    }
                    Switch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onToggleHaptics
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Stylus Palm Rejection", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    }
                    Switch(
                        checked = settings.stylusOnlyPalmRejection,
                        onCheckedChange = onTogglePalmRejection
                    )
                }
            }
        }
    }
}

private fun formatShortTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3600_000L -> "${diff / 60_000L}m ago"
        diff < 86400_000L -> "${diff / 3600_000L}h ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestamp))
    }
}
