package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.BookmarkEntity
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.NormalizedPoint
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.ReadingLayoutMode
import com.example.core.database.UserSettingsState
import com.example.editor.PdfAnnotationCanvas
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PdfMetadataInfo
import com.example.pdf.engine.PdfSearchResult
import com.example.pdf.engine.TocItem
import com.example.reader.curl.PhysicalBookCurlView
import com.example.ui.theme.AnnotationCharcoal
import com.example.ui.theme.AnnotationCobalt
import com.example.ui.theme.AnnotationCrimson
import com.example.ui.theme.AnnotationEmerald
import com.example.ui.theme.AnnotationOrange
import com.example.ui.theme.AnnotationViolet
import com.example.ui.theme.AnnotationWhite
import com.example.ui.theme.AnnotationYellow
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderEditorScreen(
    viewModel: FolioViewModel,
    document: DocumentEntity?,
    currentPageIndex: Int,
    annotations: List<AnnotationEntity>,
    bookmarks: List<BookmarkEntity>,
    tocItems: List<TocItem>,
    searchResults: List<PdfSearchResult>,
    selectablePageText: String,
    metadataInfo: PdfMetadataInfo?,
    requiresPasswordUnlock: Boolean,
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    selectedAnnotationId: Long?,
    canUndo: Boolean,
    canRedo: Boolean,
    isSpeakingTts: Boolean,
    settings: UserSettingsState,
    onBack: () -> Unit
) {
    BackHandler {
        if (activeTool != AnnotationToolType.NONE) {
            viewModel.setActiveTool(AnnotationToolType.NONE)
        } else {
            onBack()
        }
    }

    val context = LocalContext.current
    if (document == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading document…")
        }
        return
    }

    // Password-Protected PDF Gate
    if (requiresPasswordUnlock) {
        PasswordUnlockDialog(
            documentTitle = document.title,
            onUnlock = { pwd, removePermanently ->
                viewModel.unlockActiveDocumentWithPassword(pwd, removePermanently)
            },
            onCancel = onBack
        )
        return
    }

    val effectiveFilePath = viewModel.getEffectiveActiveFilePath() ?: document.filePath
    val totalPages = document.pageCount.coerceAtLeast(1)

    // Immersive HUD Chrome visibility
    var showChromeBars by remember { mutableStateOf(true) }
    var isEditorDockExpanded by remember { mutableStateOf(document.category == DocumentCategory.NOTEBOOK.name) }

    // Zoom & Pan State
    var zoomScale by remember(currentPageIndex) { mutableFloatStateOf(1f) }
    var panOffset by remember(currentPageIndex) { mutableStateOf(Offset.Zero) }

    // Bottom Sheets & Dialogs State
    var showTocBookmarksSheet by remember { mutableStateOf(false) }
    var showInPdfSearchSheet by remember { mutableStateOf(false) }
    var showReadingDisplaySheet by remember { mutableStateOf(false) }
    var showSelectableTextSheet by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    var showDocInfoDialog by remember { mutableStateOf(false) }
    var showFlattenDialog by remember { mutableStateOf(false) }
    var pendingTextOrStickyInsert by remember { mutableStateOf<Pair<AnnotationToolType, NormalizedPoint>?>(null) }

    // Pre-rendered Bitmaps for 3D Book Curl & Single/Double Page Readers
    var currentBmp by remember { mutableStateOf<Bitmap?>(null) }
    var nextBmp by remember { mutableStateOf<Bitmap?>(null) }
    var prevBmp by remember { mutableStateOf<Bitmap?>(null) }
    var rightSpreadBmp by remember { mutableStateOf<Bitmap?>(null) }

    val pageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex }
    }
    val nextPageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex + 1 }
    }
    val prevPageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex - 1 }
    }

    // Render active, next, and previous page bitmaps progressively
    LaunchedEffect(effectiveFilePath, currentPageIndex, annotations, settings.defaultReadingLayout) {
        val includeAnnsInBitmap = (settings.defaultReadingLayout == ReadingLayoutMode.BOOK_CURL &&
            activeTool == AnnotationToolType.NONE)
        currentBmp = viewModel.pdfEngine.renderPage(
            filePath = effectiveFilePath,
            pageIndex = currentPageIndex,
            targetWidthPx = 1280,
            annotations = if (includeAnnsInBitmap) pageAnnotations else emptyList()
        )
        if (currentPageIndex + 1 < totalPages) {
            nextBmp = viewModel.pdfEngine.renderPage(
                filePath = effectiveFilePath,
                pageIndex = currentPageIndex + 1,
                targetWidthPx = 1080,
                annotations = if (includeAnnsInBitmap) nextPageAnnotations else emptyList()
            )
            rightSpreadBmp = nextBmp
        } else {
            nextBmp = null
            rightSpreadBmp = null
        }
        if (currentPageIndex - 1 >= 0) {
            prevBmp = viewModel.pdfEngine.renderPage(
                filePath = effectiveFilePath,
                pageIndex = currentPageIndex - 1,
                targetWidthPx = 1080,
                annotations = if (includeAnnsInBitmap) prevPageAnnotations else emptyList()
            )
        } else {
            prevBmp = null
        }
    }

    val isCurrentPageBookmarked = remember(bookmarks, currentPageIndex) {
        bookmarks.any { it.pageIndex == currentPageIndex }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (settings.readerFilterMode == ReaderColorFilterMode.NIGHT_INVERT) {
                    Color(0xFF111113)
                } else {
                    MaterialTheme.colorScheme.background
                }
            )
    ) {
        val isLandscapeWindow = maxWidth > maxHeight
        val isDoubleSpreadActive = (settings.defaultReadingLayout == ReadingLayoutMode.DOUBLE_LANDSCAPE) ||
            (settings.defaultReadingLayout == ReadingLayoutMode.BOOK_CURL && isLandscapeWindow)

        // ==================== MAIN READING & EDITING VIEWPORT ====================
        when {
            // If an annotation tool is active, show the precision PdfAnnotationCanvas
            activeTool != AnnotationToolType.NONE -> {
                PdfAnnotationCanvas(
                    pageBitmap = currentBmp,
                    pageIndex = currentPageIndex,
                    documentId = document.id,
                    annotations = pageAnnotations,
                    activeTool = activeTool,
                    activeColorArgb = activeColorArgb,
                    activeStrokeWidth = activeStrokeWidth,
                    activeOpacity = activeOpacity,
                    stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
                    colorFilterMode = settings.readerFilterMode,
                    zoomScale = zoomScale,
                    panOffset = panOffset,
                    onZoomPanChange = { z, p ->
                        zoomScale = z
                        panOffset = p
                    },
                    selectedAnnotationId = selectedAnnotationId,
                    onSelectAnnotation = { viewModel.selectAnnotation(it) },
                    onCommitAnnotation = { viewModel.commitAnnotation(it) },
                    onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                    onEraseAnnotation = { viewModel.eraseAnnotation(it) },
                    onRequestTextOrStickyDialog = { tool, pt ->
                        pendingTextOrStickyInsert = Pair(tool, pt)
                    },
                    onCenterTap = { showChromeBars = !showChromeBars },
                    pdfEngine = viewModel.pdfEngine,
                    soundEngine = viewModel.soundEngine,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 1. Physical 3D Book Mode (or Double Spread Mode) with Genuine Page Curl
            (settings.defaultReadingLayout == ReadingLayoutMode.BOOK_CURL ||
                settings.defaultReadingLayout == ReadingLayoutMode.DOUBLE_LANDSCAPE) && zoomScale <= 1.02f -> {
                val step = if (isDoubleSpreadActive) 2 else 1
                PhysicalBookCurlView(
                    currentBitmap = currentBmp,
                    nextBitmap = nextBmp,
                    prevBitmap = prevBmp,
                    rightSpreadBitmap = rightSpreadBmp,
                    isDoublePageSpread = isDoubleSpreadActive,
                    canTurnNext = currentPageIndex + step <= totalPages - 1 || currentPageIndex < totalPages - 1,
                    canTurnPrev = currentPageIndex > 0,
                    colorFilterMode = settings.readerFilterMode,
                    onTurnNext = { isFast ->
                        val nextIdx = (currentPageIndex + step).coerceAtMost(totalPages - 1)
                        viewModel.setCurrentPage(nextIdx, playSound = true, isFastTurn = isFast)
                    },
                    onTurnPrev = { isFast ->
                        val prevIdx = (currentPageIndex - step).coerceAtLeast(0)
                        viewModel.setCurrentPage(prevIdx, playSound = true, isFastTurn = isFast)
                    },
                    onCenterTap = { showChromeBars = !showChromeBars },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 2. Single-Page Horizontal Mode
            settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_HORIZONTAL -> {
                val pagerState = rememberPagerState(
                    initialPage = currentPageIndex,
                    pageCount = { totalPages }
                )
                LaunchedEffect(currentPageIndex) {
                    if (pagerState.currentPage != currentPageIndex) {
                        pagerState.animateScrollToPage(currentPageIndex)
                    }
                }
                LaunchedEffect(pagerState.settledPage) {
                    if (pagerState.settledPage != currentPageIndex) {
                        viewModel.setCurrentPage(pagerState.settledPage, playSound = true, isFastTurn = false)
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = zoomScale <= 1.05f,
                    modifier = Modifier.fillMaxSize()
                ) { pageIdx ->
                    SinglePageRenderContainer(
                        filePath = effectiveFilePath,
                        pageIndex = pageIdx,
                        documentId = document.id,
                        pageAnnotations = annotations.filter { it.pageIndex == pageIdx },
                        colorFilterMode = settings.readerFilterMode,
                        zoomScale = if (pageIdx == currentPageIndex) zoomScale else 1f,
                        panOffset = if (pageIdx == currentPageIndex) panOffset else Offset.Zero,
                        onZoomPanChange = { z, p ->
                            zoomScale = z
                            panOffset = p
                        },
                        onSelectAnnotation = { viewModel.selectAnnotation(it) },
                        onCenterTap = { showChromeBars = !showChromeBars },
                        pdfEngine = viewModel.pdfEngine,
                        soundEngine = viewModel.soundEngine
                    )
                }
            }

            // 3. Single-Page Vertical Mode
            settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_VERTICAL -> {
                val pagerState = rememberPagerState(
                    initialPage = currentPageIndex,
                    pageCount = { totalPages }
                )
                LaunchedEffect(currentPageIndex) {
                    if (pagerState.currentPage != currentPageIndex) {
                        pagerState.animateScrollToPage(currentPageIndex)
                    }
                }
                LaunchedEffect(pagerState.settledPage) {
                    if (pagerState.settledPage != currentPageIndex) {
                        viewModel.setCurrentPage(pagerState.settledPage, playSound = true, isFastTurn = false)
                    }
                }
                VerticalPager(
                    state = pagerState,
                    userScrollEnabled = zoomScale <= 1.05f,
                    modifier = Modifier.fillMaxSize()
                ) { pageIdx ->
                    SinglePageRenderContainer(
                        filePath = effectiveFilePath,
                        pageIndex = pageIdx,
                        documentId = document.id,
                        pageAnnotations = annotations.filter { it.pageIndex == pageIdx },
                        colorFilterMode = settings.readerFilterMode,
                        zoomScale = if (pageIdx == currentPageIndex) zoomScale else 1f,
                        panOffset = if (pageIdx == currentPageIndex) panOffset else Offset.Zero,
                        onZoomPanChange = { z, p ->
                            zoomScale = z
                            panOffset = p
                        },
                        onSelectAnnotation = { viewModel.selectAnnotation(it) },
                        onCenterTap = { showChromeBars = !showChromeBars },
                        pdfEngine = viewModel.pdfEngine,
                        soundEngine = viewModel.soundEngine
                    )
                }
            }

            // 4. Continuous Vertical Scrolling Mode (or Zoomed-in Book Curl View)
            else -> {
                if (settings.defaultReadingLayout == ReadingLayoutMode.CONTINUOUS_VERTICAL) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 84.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(totalPages) { pageIdx ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.707f)
                            ) {
                                SinglePageRenderContainer(
                                    filePath = effectiveFilePath,
                                    pageIndex = pageIdx,
                                    documentId = document.id,
                                    pageAnnotations = annotations.filter { it.pageIndex == pageIdx },
                                    colorFilterMode = settings.readerFilterMode,
                                    zoomScale = 1f,
                                    panOffset = Offset.Zero,
                                    onZoomPanChange = { _, _ -> },
                                    onSelectAnnotation = { viewModel.selectAnnotation(it) },
                                    onCenterTap = {
                                        viewModel.setCurrentPage(pageIdx)
                                        showChromeBars = !showChromeBars
                                    },
                                    pdfEngine = viewModel.pdfEngine,
                                    soundEngine = viewModel.soundEngine
                                )
                            }
                        }
                    }
                } else {
                    // Zoomed-in view for Book Curl mode
                    PdfAnnotationCanvas(
                        pageBitmap = currentBmp,
                        pageIndex = currentPageIndex,
                        documentId = document.id,
                        annotations = pageAnnotations,
                        activeTool = AnnotationToolType.NONE,
                        activeColorArgb = activeColorArgb,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
                        colorFilterMode = settings.readerFilterMode,
                        zoomScale = zoomScale,
                        panOffset = panOffset,
                        onZoomPanChange = { z, p ->
                            zoomScale = z
                            panOffset = p
                        },
                        selectedAnnotationId = selectedAnnotationId,
                        onSelectAnnotation = { viewModel.selectAnnotation(it) },
                        onCommitAnnotation = { viewModel.commitAnnotation(it) },
                        onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                        onEraseAnnotation = { viewModel.eraseAnnotation(it) },
                        onRequestTextOrStickyDialog = { _, _ -> },
                        onCenterTap = { showChromeBars = !showChromeBars },
                        pdfEngine = viewModel.pdfEngine,
                        soundEngine = viewModel.soundEngine,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Custom Reading Brightness Dimmer Overlay
        val dimAlpha = (1f - settings.customBrightness).coerceIn(0f, 0.75f)
        if (dimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
            )
        }

        // ==================== TOP FLOATING HUD BAR ====================
        AnimatedVisibility(
            visible = showChromeBars,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = document.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Page ${currentPageIndex + 1} of $totalPages  •  ${settings.defaultReadingLayout.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Top Reader Action Icons
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Toggle Annotation Studio Mode
                        IconButton(
                            onClick = {
                                isEditorDockExpanded = !isEditorDockExpanded
                                if (isEditorDockExpanded && activeTool == AnnotationToolType.NONE) {
                                    viewModel.setActiveTool(AnnotationToolType.PEN)
                                } else if (!isEditorDockExpanded) {
                                    viewModel.setActiveTool(AnnotationToolType.NONE)
                                }
                            },
                            modifier = Modifier.testTag("toggle_annotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Annotate & Edit",
                                tint = if (activeTool != AnnotationToolType.NONE || isEditorDockExpanded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        // Bookmark Current Page
                        IconButton(
                            onClick = { viewModel.toggleBookmarkOnCurrentPage() },
                            modifier = Modifier.testTag("bookmark_page_button")
                        ) {
                            Icon(
                                imageVector = if (isCurrentPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark page",
                                tint = if (isCurrentPageBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Search inside PDF
                        IconButton(
                            onClick = { showInPdfSearchSheet = true },
                            modifier = Modifier.testTag("reader_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search in PDF")
                        }

                        // Table of Contents, Bookmarks, & Highlights Drawer
                        IconButton(
                            onClick = { showTocBookmarksSheet = true },
                            modifier = Modifier.testTag("reader_toc_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Contents & Bookmarks")
                        }

                        // Reading Layout, Brightness, & Color Filter Sheet
                        IconButton(
                            onClick = { showReadingDisplaySheet = true },
                            modifier = Modifier.testTag("reader_display_settings_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Reading Mode & Filters")
                        }
                    }
                }
            }
        }

        // ==================== SELECTED ANNOTATION FLOATING ACTION PILL ====================
        if (selectedAnnotationId != null) {
            val selectedAnn = annotations.firstOrNull { it.id == selectedAnnotationId }
            if (selectedAnn != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 68.dp)
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedAnn.textContent.ifBlank { selectedAnn.toolType },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = Modifier.width(110.dp),
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { viewModel.scaleSelectedAnnotation(0.85f) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Shrink annotation")
                        }
                        IconButton(
                            onClick = { viewModel.scaleSelectedAnnotation(1.18f) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Enlarge annotation")
                        }
                        IconButton(
                            onClick = { viewModel.eraseAnnotation(selectedAnn.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete annotation",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(
                            onClick = { viewModel.selectAnnotation(null) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Deselect")
                        }
                    }
                }
            }
        }

        // ==================== BOTTOM FLOATING EDITOR & PAGE SCRUBBER DOCK ====================
        AnimatedVisibility(
            visible = showChromeBars,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Professional Annotation Dock (when expanded)
                AnimatedVisibility(visible = isEditorDockExpanded) {
                    AnnotationEditorFloatingToolbar(
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        isNotebook = document.category == DocumentCategory.NOTEBOOK.name,
                        hasAnnotations = annotations.isNotEmpty(),
                        onSelectTool = { viewModel.setActiveTool(it) },
                        onSelectColor = { viewModel.setActiveColor(it) },
                        onStrokeWidthChange = { viewModel.setActiveStrokeWidth(it) },
                        onOpacityChange = { viewModel.setActiveOpacity(it) },
                        onUndo = { viewModel.undoAnnotation() },
                        onRedo = { viewModel.redoAnnotation() },
                        onAddNotebookPage = { viewModel.addPageToActiveNotebook() },
                        onFlattenAnnotations = { showFlattenDialog = true }
                    )
                }

                // Bottom Page Scrubber & Utility Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        // Interactive Page Slider + Go-To-Page Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                onClick = { showGoToPageDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("goto_page_button")
                            ) {
                                Text(
                                    text = "${currentPageIndex + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            if (totalPages > 1) {
                                Slider(
                                    value = currentPageIndex.toFloat(),
                                    onValueChange = {
                                        viewModel.setCurrentPage(it.toInt(), playSound = false)
                                    },
                                    valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.weight(1f).testTag("page_scrubber_slider")
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            // Zoom Reset / Toggle Pill
                            Surface(
                                onClick = {
                                    zoomScale = if (zoomScale > 1.15f) 1f else 2.0f
                                    panOffset = Offset.Zero
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${(zoomScale * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Secondary Quick Tools Strip: Select Text, TTS Read Aloud, Orientation Lock, PDF Studio, Info, Share
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { showSelectableTextSheet = true },
                                modifier = Modifier.testTag("select_copy_text_button")
                            ) {
                                Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Select Text", style = MaterialTheme.typography.labelMedium)
                            }

                            IconButton(
                                onClick = { viewModel.toggleTextToSpeech() },
                                modifier = Modifier.testTag("tts_read_aloud_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingTts) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Text to Speech",
                                    tint = if (isSpeakingTts) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = {
                                    val mode = viewModel.cycleOrientationLock()
                                    val activity = context as? Activity
                                    activity?.requestedOrientation = when (mode) {
                                        1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    }
                                },
                                modifier = Modifier.testTag("orientation_lock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = "Orientation lock",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { viewModel.navigateToScreen(AppScreen.PDF_MANAGEMENT_STUDIO) },
                                modifier = Modifier.testTag("open_pdf_studio_from_reader")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = "PDF Management Studio",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { showDocInfoDialog = true },
                                modifier = Modifier.testTag("doc_info_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Document Info",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { viewModel.shareDocument(document) },
                                modifier = Modifier.testTag("share_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share PDF",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== DIALOGS & BOTTOM SHEETS ====================

    // 1. Insert Text Box or Sticky Note Dialog
    pendingTextOrStickyInsert?.let { (toolType, normPoint) ->
        var inputText by remember { mutableStateOf("") }
        val isSticky = toolType == AnnotationToolType.STICKY_NOTE
        AlertDialog(
            onDismissRequest = { pendingTextOrStickyInsert = null },
            title = { Text(if (isSticky) "Add Sticky Note" else "Insert Page Text") },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(if (isSticky) "Write note…" else "Type text…") },
                    modifier = Modifier.fillMaxWidth().testTag("annotation_text_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            viewModel.commitAnnotation(
                                AnnotationEntity(
                                    documentId = document.id,
                                    pageIndex = currentPageIndex,
                                    toolType = toolType.name,
                                    colorArgb = activeColorArgb,
                                    strokeWidth = activeStrokeWidth.coerceAtLeast(16f),
                                    opacity = 1f,
                                    pointsEncoded = normPoint.encode(),
                                    textContent = inputText.trim()
                                )
                            )
                        }
                        pendingTextOrStickyInsert = null
                    }
                ) {
                    Text("Insert")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextOrStickyInsert = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Flatten Annotations Confirmation Dialog
    if (showFlattenDialog) {
        AlertDialog(
            onDismissRequest = { showFlattenDialog = false },
            title = { Text("Flatten Annotations to PDF") },
            text = {
                Text("Embed all drawings, highlights, shapes, and text notes permanently into the PDF pages. Choose whether to save as a new copy or overwrite the current file.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFlattenDialog = false
                        viewModel.flattenCurrentDocumentAnnotations(overwriteOriginal = false)
                    }
                ) {
                    Text("Save as New Copy")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showFlattenDialog = false
                            viewModel.flattenCurrentDocumentAnnotations(overwriteOriginal = true)
                        }
                    ) {
                        Text("Overwrite Original")
                    }
                    TextButton(onClick = { showFlattenDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    // 3. Go-to-Page Dialog
    if (showGoToPageDialog) {
        var pageInput by remember { mutableStateOf("${currentPageIndex + 1}") }
        AlertDialog(
            onDismissRequest = { showGoToPageDialog = false },
            title = { Text("Go to Page (1 – $totalPages)") },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                    singleLine = true,
                    label = { Text("Page Number") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = (pageInput.toIntOrNull() ?: 1).coerceIn(1, totalPages) - 1
                        viewModel.setCurrentPage(target, playSound = true)
                        showGoToPageDialog = false
                    }
                ) {
                    Text("Jump")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoToPageDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Document Metadata Info Dialog
    if (showDocInfoDialog) {
        AlertDialog(
            onDismissRequest = { showDocInfoDialog = false },
            title = { Text("Document Information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow("Title", metadataInfo?.title ?: document.title)
                    InfoRow("Author", metadataInfo?.author ?: "Editorial Press")
                    InfoRow("Creator", metadataInfo?.creator ?: "Folio PDF Studio")
                    InfoRow("Folder", document.folderName)
                    InfoRow("Total Pages", "${document.pageCount}")
                    InfoRow("Annotations", "${annotations.size}")
                    InfoRow("Bookmarks", "${bookmarks.size}")
                    InfoRow("File Size", FolioViewModel.formatBytes(document.fileSizeBytes))
                }
            },
            confirmButton = {
                TextButton(onClick = { showDocInfoDialog = false }) {
                    Text("Close")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDocInfoDialog = false
                        viewModel.printDocument(context, document)
                    }
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print PDF")
                }
            }
        )
    }

    // 5. Table of Contents, Bookmarks, Page Thumbnails, & Highlights Sheet
    if (showTocBookmarksSheet) {
        TocBookmarksHighlightsSheet(
            filePath = effectiveFilePath,
            totalPages = totalPages,
            currentPageIndex = currentPageIndex,
            tocItems = tocItems,
            bookmarks = bookmarks,
            annotations = annotations,
            pdfEngine = viewModel.pdfEngine,
            onJumpToPage = { pageIdx ->
                viewModel.setCurrentPage(pageIdx, playSound = true)
                showTocBookmarksSheet = false
            },
            onDeleteBookmark = { viewModel.deleteBookmark(it) },
            onDeleteAnnotation = { viewModel.eraseAnnotation(it) },
            onDismiss = { showTocBookmarksSheet = false }
        )
    }

    // 6. Full-Text In-PDF Search Sheet
    if (showInPdfSearchSheet) {
        InPdfSearchSheet(
            searchResults = searchResults,
            onSearch = { viewModel.performInPdfSearch(it) },
            onSelectResult = { pageIdx ->
                viewModel.setCurrentPage(pageIdx, playSound = true)
                showInPdfSearchSheet = false
            },
            onDismiss = { showInPdfSearchSheet = false }
        )
    }

    // 7. Selectable Page Text, Copy, Share & Quick Highlight Sheet
    if (showSelectableTextSheet) {
        SelectableTextAndHighlightSheet(
            pageNumber = currentPageIndex + 1,
            pageText = selectablePageText,
            onCopyText = { textToCopy ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Folio PDF Text", textToCopy))
                viewModel.showBanner("Copied text to clipboard")
            },
            onHighlightQuote = { quote ->
                viewModel.commitAnnotation(
                    AnnotationEntity(
                        documentId = document.id,
                        pageIndex = currentPageIndex,
                        toolType = AnnotationToolType.HIGHLIGHTER.name,
                        colorArgb = AnnotationYellow.toArgb(),
                        strokeWidth = 18f,
                        opacity = 0.42f,
                        pointsEncoded = NormalizedPoint.encodeList(
                            listOf(
                                NormalizedPoint(0.12f, 0.46f, 1f),
                                NormalizedPoint(0.86f, 0.46f, 1f)
                            )
                        ),
                        textContent = quote.take(120)
                    )
                )
                viewModel.showBanner("Added highlight to page ${currentPageIndex + 1}")
                showSelectableTextSheet = false
            },
            onDismiss = { showSelectableTextSheet = false }
        )
    }

    // 8. Reading Layout, Color Filter (Night / Sepia / Cream), Brightness & Sound Sheet
    if (showReadingDisplaySheet) {
        ReadingDisplaySettingsSheet(
            settings = settings,
            onSelectLayout = { viewModel.updateReadingLayout(it) },
            onSelectFilter = { viewModel.updateReaderFilter(it) },
            onBrightnessChange = { viewModel.updateBrightness(it) },
            onTogglePageSound = { enabled, vol -> viewModel.updatePageTurnSound(enabled, vol) },
            onDismiss = { showReadingDisplaySheet = false }
        )
    }
}

@Composable
private fun SinglePageRenderContainer(
    filePath: String,
    pageIndex: Int,
    documentId: Long,
    pageAnnotations: List<AnnotationEntity>,
    colorFilterMode: ReaderColorFilterMode,
    zoomScale: Float,
    panOffset: Offset,
    onZoomPanChange: (Float, Offset) -> Unit,
    onSelectAnnotation: (AnnotationEntity?) -> Unit,
    onCenterTap: () -> Unit,
    pdfEngine: PdfEngine,
    soundEngine: com.example.core.sound.PhysicalSoundEngine
) {
    var bmp by remember(filePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(filePath, pageIndex) {
        bmp = pdfEngine.renderPage(
            filePath = filePath,
            pageIndex = pageIndex,
            targetWidthPx = 1080
        )
    }
    PdfAnnotationCanvas(
        pageBitmap = bmp,
        pageIndex = pageIndex,
        documentId = documentId,
        annotations = pageAnnotations,
        activeTool = AnnotationToolType.NONE,
        activeColorArgb = 0xFFEA580C.toInt(),
        activeStrokeWidth = 5f,
        activeOpacity = 1f,
        stylusOnlyPalmRejection = false,
        colorFilterMode = colorFilterMode,
        zoomScale = zoomScale,
        panOffset = panOffset,
        onZoomPanChange = onZoomPanChange,
        selectedAnnotationId = null,
        onSelectAnnotation = onSelectAnnotation,
        onCommitAnnotation = {},
        onUpdateAnnotation = {},
        onEraseAnnotation = {},
        onRequestTextOrStickyDialog = { _, _ -> },
        onCenterTap = onCenterTap,
        pdfEngine = pdfEngine,
        soundEngine = soundEngine,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun AnnotationEditorFloatingToolbar(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    isNotebook: Boolean,
    hasAnnotations: Boolean,
    onSelectTool: (AnnotationToolType) -> Unit,
    onSelectColor: (Int) -> Unit,
    onStrokeWidthChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddNotebookPage: () -> Unit,
    onFlattenAnnotations: () -> Unit
) {
    val paletteColors = remember {
        listOf(
            AnnotationOrange,
            AnnotationYellow,
            AnnotationCrimson,
            AnnotationCobalt,
            AnnotationEmerald,
            AnnotationViolet,
            AnnotationCharcoal,
            AnnotationWhite
        )
    }

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline,
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: All Drawing & Annotation Tools
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tools = listOf(
                    AnnotationToolType.NONE to Icons.Default.AutoStories,
                    AnnotationToolType.PEN to Icons.Default.Edit,
                    AnnotationToolType.PENCIL to Icons.Default.Create,
                    AnnotationToolType.HIGHLIGHTER to Icons.Default.Highlight,
                    AnnotationToolType.MARKER to Icons.Default.Brush,
                    AnnotationToolType.ERASER to Icons.Default.CleaningServices,
                    AnnotationToolType.UNDERLINE to Icons.Default.FormatUnderlined,
                    AnnotationToolType.LINE to Icons.Default.HorizontalRule,
                    AnnotationToolType.ARROW to Icons.AutoMirrored.Filled.TrendingFlat,
                    AnnotationToolType.RECTANGLE to Icons.Default.CropSquare,
                    AnnotationToolType.CIRCLE to Icons.Default.PanoramaFishEye,
                    AnnotationToolType.TEXT to Icons.Default.TextFields,
                    AnnotationToolType.STICKY_NOTE to Icons.Default.StickyNote2,
                    AnnotationToolType.SELECT to Icons.Default.OpenWith
                )
                items(tools) { (tool, icon) ->
                    val selected = activeTool == tool
                    Surface(
                        onClick = { onSelectTool(tool) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.testTag("tool_${tool.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tool.displayName,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tool.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Row 2: Color Swatches + Undo / Redo + Add Page / Flatten
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    paletteColors.forEach { color ->
                        val argb = color.toArgb()
                        val isSelected = activeColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 26.dp else 22.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(argb) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier.size(34.dp).testTag("editor_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = canRedo,
                        modifier = Modifier.size(34.dp).testTag("editor_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
                    }
                    if (isNotebook) {
                        TextButton(
                            onClick = onAddNotebookPage,
                            modifier = Modifier.testTag("notebook_add_page_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("+Page", style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (hasAnnotations) {
                        TextButton(
                            onClick = onFlattenAnnotations,
                            modifier = Modifier.testTag("flatten_annotations_button")
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Flatten", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Row 3: Compact Stroke Thickness & Opacity Sliders (when a drawing tool is active)
            if (activeTool != AnnotationToolType.NONE &&
                activeTool != AnnotationToolType.ERASER &&
                activeTool != AnnotationToolType.SELECT
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Size ${activeStrokeWidth.toInt()}pt",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(58.dp)
                    )
                    Slider(
                        value = activeStrokeWidth,
                        onValueChange = onStrokeWidthChange,
                        valueRange = 2f..28f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Alpha ${(activeOpacity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(64.dp)
                    )
                    Slider(
                        value = activeOpacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.2f..1.0f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TocBookmarksHighlightsSheet(
    filePath: String,
    totalPages: Int,
    currentPageIndex: Int,
    tocItems: List<TocItem>,
    bookmarks: List<BookmarkEntity>,
    annotations: List<AnnotationEntity>,
    pdfEngine: PdfEngine,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Contents", "Thumbnails", "Bookmarks (${bookmarks.size})", "Highlights (${annotations.size})")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    )
                }
            }

            when (selectedTab) {
                // 0: Table of Contents
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(tocItems) { item ->
                            val isCurrent = item.pageIndex == currentPageIndex
                            Surface(
                                onClick = { onJumpToPage(item.pageIndex) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "P.${item.pageIndex + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // 1: Page Thumbnails Grid/List
                1 -> {
                    LazyRow(
                        contentPadding = PaddingValues(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(totalPages) { pageIdx ->
                            var thumbBmp by remember(filePath, pageIdx) { mutableStateOf<Bitmap?>(null) }
                            LaunchedEffect(filePath, pageIdx) {
                                thumbBmp = pdfEngine.renderPage(
                                    filePath = filePath,
                                    pageIndex = pageIdx,
                                    targetWidthPx = 280
                                )
                            }
                            val isCurrent = pageIdx == currentPageIndex
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(125.dp)
                                    .clickable { onJumpToPage(pageIdx) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.71f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White)
                                        .border(
                                            width = if (isCurrent) 3.dp else 1.dp,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                ) {
                                    if (thumbBmp != null && !thumbBmp!!.isRecycled) {
                                        Image(
                                            bitmap = thumbBmp!!.asImageBitmap(),
                                            contentDescription = "Page ${pageIdx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Page ${pageIdx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // 2: Bookmarks
                2 -> {
                    if (bookmarks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No bookmarked pages yet.")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(bookmarks, key = { it.id }) { bm ->
                                Surface(
                                    onClick = { onJumpToPage(bm.pageIndex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.titleSmall)
                                            if (bm.noteSnippet.isNotBlank()) {
                                                Text(
                                                    bm.noteSnippet,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove bookmark")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3: Highlights & Annotations Collection
                3 -> {
                    if (annotations.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No highlights or annotations yet.")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(annotations, key = { it.id }) { ann ->
                                Surface(
                                    onClick = { onJumpToPage(ann.pageIndex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(ann.colorArgb))
                                            )
                                            Column {
                                                Text(
                                                    text = ann.textContent.ifBlank { "${ann.toolType} Annotation" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Page ${ann.pageIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteAnnotation(ann.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete annotation")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InPdfSearchSheet(
    searchResults: List<PdfSearchResult>,
    onSearch: (String) -> Unit,
    onSelectResult: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Search Within PDF", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onSearch(it)
                },
                placeholder = { Text("Enter word or phrase…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("in_pdf_search_input")
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(searchResults) { res ->
                    Surface(
                        onClick = { onSelectResult(res.pageIndex) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Page ${res.pageIndex + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${res.matchCount} match${if (res.matchCount > 1) "es" else ""}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = res.snippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectableTextAndHighlightSheet(
    pageNumber: Int,
    pageText: String,
    onCopyText: (String) -> Unit,
    onHighlightQuote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val displayParagraphs = remember(pageText) {
        pageText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Page $pageNumber Text & Highlights", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(
                    onClick = { onCopyText(pageText.ifBlank { "Page $pageNumber" }) }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy All")
                }
            }

            SelectionContainer(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (displayParagraphs.isEmpty()) {
                        item {
                            Text(
                                text = "This page contains vector artwork or scanned graphics without embedded text layers.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        itemsIndexed(displayParagraphs) { _, line ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row {
                                        IconButton(onClick = { onHighlightQuote(line) }) {
                                            Icon(
                                                Icons.Default.Highlight,
                                                contentDescription = "Highlight sentence",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onCopyText(line) }) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = "Copy sentence"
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingDisplaySettingsSheet(
    settings: UserSettingsState,
    onSelectLayout: (ReadingLayoutMode) -> Unit,
    onSelectFilter: (ReaderColorFilterMode) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onTogglePageSound: (Boolean, Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Reading Layout & Physics", style = MaterialTheme.typography.headlineSmall)

            // 5 Reading Layouts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReadingLayoutMode.entries) { mode ->
                    FilterChip(
                        selected = settings.defaultReadingLayout == mode,
                        onClick = { onSelectLayout(mode) },
                        label = { Text(mode.displayName) },
                        modifier = Modifier.testTag("layout_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // 4 Paper Color Modes (Original, Warm Cream, Vintage Sepia, Night Ink)
            Text("Paper Tone & Night Mode", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReaderColorFilterMode.entries) { filter ->
                    FilterChip(
                        selected = settings.readerFilterMode == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.displayName) },
                        modifier = Modifier.testTag("filter_mode_${filter.name.lowercase()}")
                    )
                }
            }

            // Custom Reading Brightness
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Brightness", style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(84.dp))
                Slider(
                    value = settings.customBrightness,
                    onValueChange = onBrightnessChange,
                    valueRange = 0.25f..1.0f,
                    modifier = Modifier.weight(1f)
                )
                Text("${(settings.customBrightness * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            }

            // Realistic Page-Turning Sound Effect Toggle & Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Realistic Paper Flip Sound", style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = settings.pageTurnSoundEnabled,
                    onCheckedChange = { onTogglePageSound(it, settings.pageTurnVolume) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PasswordUnlockDialog(
    documentTitle: String,
    onUnlock: (String, Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var permanentlyRemove by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Password-Protected PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the password to open '$documentTitle'.")
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pdf_password_unlock_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { permanentlyRemove = !permanentlyRemove }
                ) {
                    Checkbox(
                        checked = permanentlyRemove,
                        onCheckedChange = { permanentlyRemove = it }
                    )
                    Text("Remove password protection permanently", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUnlock(password, permanentlyRemove) },
                modifier = Modifier.testTag("pdf_password_unlock_confirm")
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
