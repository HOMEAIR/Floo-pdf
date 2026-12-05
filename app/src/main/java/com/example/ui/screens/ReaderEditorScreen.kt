package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.RectF
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.BookmarkEntity
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.NormalizedPoint
import com.example.core.database.PdfRenderQuality
import com.example.core.database.PencilGrade
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.ReadingLayoutMode
import com.example.core.database.RefreshRateMode
import com.example.core.database.SavedSignatureEntity
import com.example.core.database.StampFrameShape
import com.example.core.database.StampPayload
import com.example.core.database.StampStyle
import com.example.core.database.StickyNotePayload
import com.example.core.database.StickyNoteShape
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import com.example.core.database.UserSettingsState
import com.example.core.display.LocalRefreshRateBooster
import com.example.editor.AutoCleanLanguageMode
import com.example.editor.FolioClipboardItem
import com.example.editor.PdfAnnotationCanvas
import com.example.editor.TransparentAssetProcessor
import com.example.editor.rubberBandResistance
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PdfMetadataInfo
import com.example.pdf.engine.PdfSearchResult
import com.example.pdf.engine.PositionedTextLine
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
import com.example.ui.theme.FolioMotion
import com.example.ui.theme.rememberSilkyFlingBehavior
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import com.example.viewmodel.SplitPdfPane
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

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
    positionedTextLines: List<PositionedTextLine>,
    savedSignatures: List<SavedSignatureEntity>,
    metadataInfo: PdfMetadataInfo?,
    requiresPasswordUnlock: Boolean,
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    selectedAnnotationId: Long?,
    hasUnsavedSessionEdits: Boolean,
    activeStampStyle: StampStyle,
    activeStampLabel: String,
    activeStampIncludeDate: Boolean,
    activeSignatureId: Long?,
    canUndo: Boolean,
    canRedo: Boolean,
    isSpeakingTts: Boolean,
    settings: UserSettingsState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val readerScope = rememberCoroutineScope()

    // Immersive HUD Chrome visibility + Persisted 4-Second Touch & Hold Full-Screen Lock System
    val isFullScreenLocked by viewModel.isFullScreenLocked.collectAsStateWithLifecycle()
    val activeCustomStampImagePath by viewModel.activeCustomStampImagePath.collectAsStateWithLifecycle()
    val customStampFiles by viewModel.customStampFiles.collectAsStateWithLifecycle()
    val activeStampFrameShape by viewModel.activeStampFrameShape.collectAsStateWithLifecycle()
    val activeStampCustomColorArgb by viewModel.activeStampCustomColorArgb.collectAsStateWithLifecycle()

    // Pro Notepad Studio States (Auto-Clean BN+EN, Auto-Straight Highlight, iPad Shape Snap, Ruler, Laser Pointer)
    val autoStraightHighlightEnabled by viewModel.autoStraightHighlightEnabled.collectAsStateWithLifecycle()
    val autoCleanHandwritingEnabled by viewModel.autoCleanHandwritingEnabled.collectAsStateWithLifecycle()
    val autoCleanLanguage by viewModel.autoCleanLanguage.collectAsStateWithLifecycle()
    val autoCleanStatusText by viewModel.autoCleanStatusText.collectAsStateWithLifecycle()
    val isAutoCleanDownloading by viewModel.isAutoCleanDownloading.collectAsStateWithLifecycle()
    val autoShapeSnapEnabled by viewModel.autoShapeSnapEnabled.collectAsStateWithLifecycle()
    val rulerOverlayVisible by viewModel.rulerOverlayVisible.collectAsStateWithLifecycle()
    val rulerAngleDeg by viewModel.rulerAngleDeg.collectAsStateWithLifecycle()
    val geometryShape by viewModel.geometryShape.collectAsStateWithLifecycle()
    val rulerUnit by viewModel.rulerUnit.collectAsStateWithLifecycle()
    val rulerTransparency by viewModel.rulerTransparency.collectAsStateWithLifecycle()
    val rulerScale by viewModel.rulerScale.collectAsStateWithLifecycle()
    val laserPointerEnabled by viewModel.laserPointerEnabled.collectAsStateWithLifecycle()
    val activePencilGrade by viewModel.activePencilGrade.collectAsStateWithLifecycle()
    val activeGradientId by viewModel.activeGradientId.collectAsStateWithLifecycle()

    // Universal PDF Region Selection & Cross-Page / Cross-Document Clipboard States
    val selectedPdfRegionRect by viewModel.selectedPdfRegionRect.collectAsStateWithLifecycle()
    val multiSelectedIds by viewModel.multiSelectedAnnotationIds.collectAsStateWithLifecycle()
    val activeClipboardItem by viewModel.activeClipboardItem.collectAsStateWithLifecycle()
    val clipboardHistory by viewModel.clipboardHistory.collectAsStateWithLifecycle()
    val isTapToPasteArmed by viewModel.isTapToPasteArmed.collectAsStateWithLifecycle()

    // Dual-PDF Side-by-Side Split-Screen States
    val allDocuments by viewModel.allDocuments.collectAsStateWithLifecycle()
    val isSplitPdfMode by viewModel.isSplitPdfMode.collectAsStateWithLifecycle()
    val activeSplitPane by viewModel.activeSplitPane.collectAsStateWithLifecycle()
    val secondaryDocument by viewModel.secondaryDocument.collectAsStateWithLifecycle()
    val secondaryAnnotations by viewModel.secondaryAnnotations.collectAsStateWithLifecycle()
    val secondaryRequiresPasswordUnlock by viewModel.secondaryRequiresPasswordUnlock.collectAsStateWithLifecycle()
    val secondaryPageIndex by viewModel.secondaryPageIndex.collectAsStateWithLifecycle()
    val secondaryPositionedTextLines by viewModel.secondaryPositionedTextLines.collectAsStateWithLifecycle()
    val rightPositionedTextLines by viewModel.rightPositionedTextLines.collectAsStateWithLifecycle()
    var showSplitPdfPicker by remember { mutableStateOf(false) }

    // Auto-rotate to Landscape whenever 2 PDFs are opened side-by-side; restore lock preference when closed
    LaunchedEffect(isSplitPdfMode) {
        val act = context as? Activity ?: return@LaunchedEffect
        if (isSplitPdfMode) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            act.requestedOrientation = when (viewModel.orientationLockMode.value) {
                1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Native Android Speech-to-Typed-Note launcher (supports বাংলা & English dictation!)
    val voiceDictationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.insertCleanTypedNoteBlock(spoken, isChecklist = false)
            }
        }
    }

    fun launchVoiceDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            val langTag = when (autoCleanLanguage) {
                AutoCleanLanguageMode.BANGLA -> "bn-BD"
                AutoCleanLanguageMode.ENGLISH -> "en-US"
                AutoCleanLanguageMode.AUTO -> Locale.getDefault().toLanguageTag()
            }
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in বাংলা or English to add clean typed note…")
        }
        runCatching { voiceDictationLauncher.launch(intent) }
            .onFailure { viewModel.showBanner("Voice dictation not available on this device.") }
    }

    var showChromeBars by remember { mutableStateOf(!isFullScreenLocked) }
    var isHoldingForFullScreen by remember { mutableStateOf(false) }
    var holdLockProgress by remember { mutableFloatStateOf(0f) }
    var holdRemainingSeconds by remember { mutableIntStateOf(4) }
    var fullScreenStatusToast by remember { mutableStateOf<String?>(null) }
    var lastFullScreenToggleAtMs by remember { mutableLongStateOf(0L) }
    var isEditorDockExpanded by remember { mutableStateOf(document?.category == DocumentCategory.NOTEBOOK.name) }
    var showStrokeSliders by remember { mutableStateOf(false) }
    var showNotepadProSheet by remember { mutableStateOf(false) }
    var showGeometryEditorDialog by remember { mutableStateOf(false) }
    // Landscape-only side preference: default = Nav Rail on Left, Pen/Pencil/Color Editor Rail on Right (1-tap swappable!)
    var landscapeEditorOnRight by remember { mutableStateOf(true) }

    val effectiveShowChrome = showChromeBars && !isFullScreenLocked

    LaunchedEffect(fullScreenStatusToast) {
        if (fullScreenStatusToast != null) {
            delay(1800L)
            fullScreenStatusToast = null
        }
    }

    fun onStageCenterTap() {
        if (System.currentTimeMillis() - lastFullScreenToggleAtMs < 650L) return
        if (isFullScreenLocked) return // Full-screen lock active: only 4-second hold unlocks!
        showChromeBars = !showChromeBars
    }

    // Exit Save Annotated Copy Prompt State
    var showExitSaveCopyDialog by remember { mutableStateOf(false) }

    fun requestExitReader() {
        if (activeTool != AnnotationToolType.NONE) {
            viewModel.setActiveTool(AnnotationToolType.NONE)
            return
        }
        if (hasUnsavedSessionEdits) {
            showExitSaveCopyDialog = true
        } else {
            onBack()
        }
    }

    BackHandler { requestExitReader() }

    // True Immersive System Bar Management: hides status/nav bars completely when locked or chrome hidden,
    // restores them cleanly on unlock or exit so they NEVER overlap PDF content!
    DisposableEffect(view, effectiveShowChrome, isFullScreenLocked) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (!effectiveShowChrome || isFullScreenLocked) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val w = (context as? Activity)?.window
            if (w != null) {
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    if (document == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading document…", maxLines = 1, softWrap = false)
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
    val secondaryFilePath = viewModel.getEffectiveSecondaryFilePath() ?: secondaryDocument?.filePath
    val focusedIsSecondary = isSplitPdfMode && activeSplitPane == SplitPdfPane.SECONDARY && secondaryDocument != null
    val resolvedDocument = if (focusedIsSecondary) secondaryDocument!! else document
    val resolvedAnnotations = if (focusedIsSecondary) secondaryAnnotations else annotations
    val resolvedPageIndex = if (focusedIsSecondary) secondaryPageIndex else currentPageIndex
    val resolvedTotalPages = resolvedDocument.pageCount.coerceAtLeast(1)

    // Zoom & Pan State (persisted across page turns so next/previous page keeps exact same zoom level)
    var zoomScale by remember(effectiveFilePath) { mutableFloatStateOf(1f) }
    var panOffset by remember(effectiveFilePath) { mutableStateOf(Offset.Zero) }

    // Sheets & Dialogs State
    var showTocBookmarksSheet by remember { mutableStateOf(false) }
    var showInPdfSearchSheet by remember { mutableStateOf(false) }
    var showReadingDisplaySheet by remember { mutableStateOf(false) }
    var showWpsToolsSheet by remember { mutableStateOf(false) }
    var showReflowReaderSheet by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    var showDocInfoDialog by remember { mutableStateOf(false) }
    var showFlattenDialog by remember { mutableStateOf(false) }
    var showClipboardHistorySheet by remember { mutableStateOf(false) }
    var showPageLinesPickerSheet by remember { mutableStateOf(false) }
    var showStampConfigDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showToolEditorSheet by remember { mutableStateOf(false) }
    var pendingTextOrStickyInsert by remember { mutableStateOf<Triple<AnnotationToolType, NormalizedPoint, Int>?>(null) }
    var pendingTextLineEdit by remember { mutableStateOf<PendingTextLineEdit?>(null) }
    var editingStickyNoteAnn by remember { mutableStateOf<AnnotationEntity?>(null) }
    var editingStampAnn by remember { mutableStateOf<AnnotationEntity?>(null) }
    var editingSignatureAnn by remember { mutableStateOf<AnnotationEntity?>(null) }
    var autoScrollActive by remember { mutableStateOf(false) }

    val pageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex }
    }
    val nextPageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex + 1 }
    }
    val prevPageAnnotations = remember(annotations, currentPageIndex) {
        annotations.filter { it.pageIndex == currentPageIndex - 1 }
    }

    val includeAnnsInBitmap = (settings.defaultReadingLayout == ReadingLayoutMode.BOOK_CURL &&
        activeTool == AnnotationToolType.NONE &&
        zoomScale <= 1.03f &&
        selectedPdfRegionRect == null &&
        !isTapToPasteArmed)

    // Strict Page-Indexed Bitmap Store: guarantees Page N NEVER displays Page N-1's bitmap ("ager page er chap")
    // while keeping current, next (+1, +2, +3), and previous (-1, -2, -3) pages pre-loaded in L1 RAM!
    val pageBitmapStore = remember(effectiveFilePath) { mutableStateMapOf<Int, Bitmap>() }

    fun resolvePageBitmapSync(pageIdx: Int): Bitmap? {
        if (pageIdx !in 0 until totalPages) return null
        pageBitmapStore[pageIdx]?.takeIf { !it.isRecycled }?.let { return it }
        val annsForPage = if (includeAnnsInBitmap) {
            when (pageIdx) {
                currentPageIndex -> pageAnnotations
                currentPageIndex + 1 -> nextPageAnnotations
                currentPageIndex - 1 -> prevPageAnnotations
                else -> annotations.filter { it.pageIndex == pageIdx }
            }
        } else {
            emptyList()
        }
        val cached = viewModel.pdfEngine.getCachedPageSync(
            filePath = effectiveFilePath,
            pageIndex = pageIdx,
            targetWidthPx = settings.pdfRenderQuality.baseWidthPx,
            annotations = annsForPage
        )
        if (cached != null && !cached.isRecycled) {
            pageBitmapStore[pageIdx] = cached
        }
        return cached
    }

    val currentBmp: Bitmap? = resolvePageBitmapSync(currentPageIndex)
    val nextBmp: Bitmap? = resolvePageBitmapSync(currentPageIndex + 1)
    val next2Bmp: Bitmap? = resolvePageBitmapSync(currentPageIndex + 2)
    val next3Bmp: Bitmap? = resolvePageBitmapSync(currentPageIndex + 3)
    val prevBmp: Bitmap? = resolvePageBitmapSync(currentPageIndex - 1)
    val prev2Bmp: Bitmap? = resolvePageBitmapSync(currentPageIndex - 2)
    val rightSpreadBmp: Bitmap? = nextBmp

    fun openToolEditorPlate(tool: AnnotationToolType) {
        if (activeTool != tool && tool != AnnotationToolType.NONE) {
            viewModel.setActiveTool(tool)
        }
        showStrokeSliders = false
        when (tool) {
            AnnotationToolType.STAMP -> showStampConfigDialog = true
            AnnotationToolType.SIGNATURE -> showSignatureDialog = true
            AnnotationToolType.TEXT_EDIT -> showPageLinesPickerSheet = true
            AnnotationToolType.NONE -> showNotepadProSheet = true
            else -> showToolEditorSheet = true
        }
    }

    // 2-Step Tool Button Click Handler:
    // - 1st click on a tool button selects the tool (keeps Style section closed)
    // - 2nd click on the ALREADY-selected tool button toggles the Style section (Size/Density & Transparency)!
    fun handleToolButtonClick(tool: AnnotationToolType) {
        if (tool == AnnotationToolType.NONE) {
            viewModel.setActiveTool(AnnotationToolType.NONE)
            showStrokeSliders = false
            return
        }
        if (activeTool == tool) {
            showStrokeSliders = !showStrokeSliders
        } else {
            viewModel.setActiveTool(tool)
            showStrokeSliders = false
            when (tool) {
                AnnotationToolType.STAMP -> showStampConfigDialog = true
                AnnotationToolType.SIGNATURE -> showSignatureDialog = true
                AnnotationToolType.TEXT_EDIT -> {
                    viewModel.showBanner("Tap any Bangla/English line on page to edit words, or tap 'Lines'.")
                }
                else -> Unit
            }
        }
    }

    // Zero-Lag Multi-Page Pre-Cache Effect: immediately renders current, next (+1, +2, +3), and previous (-1, -2) pages
    // in strict priority order so both Portrait and Landscape (1-page & 2-page spread) have next/prev pages preloaded!
    LaunchedEffect(
        effectiveFilePath,
        currentPageIndex,
        settings.pdfRenderQuality,
        includeAnnsInBitmap,
        if (includeAnnsInBitmap) annotations else 0
    ) {
        val renderW = settings.pdfRenderQuality.baseWidthPx
        val priorityOffsets = intArrayOf(0, 1, -1, 2, -2, 3, -3)
        for (offset in priorityOffsets) {
            val targetIdx = currentPageIndex + offset
            if (targetIdx !in 0 until totalPages) continue
            val annsForTarget = if (includeAnnsInBitmap) {
                when (offset) {
                    0 -> pageAnnotations
                    1 -> nextPageAnnotations
                    -1 -> prevPageAnnotations
                    else -> annotations.filter { it.pageIndex == targetIdx }
                }
            } else {
                emptyList()
            }
            val rendered = viewModel.pdfEngine.renderPage(
                filePath = effectiveFilePath,
                pageIndex = targetIdx,
                targetWidthPx = renderW,
                annotations = annsForTarget,
                useCache = true
            )
            if (!rendered.isRecycled) {
                pageBitmapStore[targetIdx] = rendered
            }
        }

        // Non-cancelling background pre-warmer keeps adjacent pages warm across rapid turns
        viewModel.pdfEngine.prewarmAdjacentPagesAsync(
            filePath = effectiveFilePath,
            centerPage = currentPageIndex,
            totalPages = totalPages,
            targetWidthPx = renderW,
            allAnnotations = annotations,
            includeAnnotations = includeAnnsInBitmap,
            onPageReady = { readyIdx, readyBmp ->
                readerScope.launch {
                    if (!readyBmp.isRecycled) {
                        pageBitmapStore[readyIdx] = readyBmp
                    }
                }
            }
        )
    }

    // Restore screen orientation on exit
    DisposableEffect(Unit) {
        onDispose {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            viewModel.stopTts()
        }
    }

    val isCurrentPageBookmarked = remember(bookmarks, currentPageIndex) {
        bookmarks.any { it.pageIndex == currentPageIndex }
    }

    val readerBgColor = when (settings.readerFilterMode) {
        ReaderColorFilterMode.NIGHT_INVERT -> Color(0xFF0E0E10)
        ReaderColorFilterMode.EYE_RELAX_TWILIGHT -> Color(0xFF141C26)
        ReaderColorFilterMode.SEPIA -> Color(0xFFE7D9BE)
        ReaderColorFilterMode.EYE_RELAX_AMBER -> Color(0xFFF0DFBA)
        ReaderColorFilterMode.CREAM -> Color(0xFFF3ECE0)
        ReaderColorFilterMode.EYE_CARE_GREEN -> Color(0xFFDCECD9)
        ReaderColorFilterMode.EYE_RELAX_MINT -> Color(0xFFDCECE7)
        ReaderColorFilterMode.NORMAL -> MaterialTheme.colorScheme.background
    }

    // Maps a spread-normalized coordinate (0..1 across left+right pages) into the target pageIndex and page-local (0..1) coordinate
    fun resolveSpreadTarget(pt: NormalizedPoint, isDoubleSpread: Boolean): Pair<Int, NormalizedPoint> {
        if (isDoubleSpread && currentPageIndex + 1 < totalPages) {
            return if (pt.x >= 0.5f) {
                (currentPageIndex + 1) to pt.copy(x = ((pt.x - 0.5f) * 2f).coerceIn(0f, 1f))
            } else {
                currentPageIndex to pt.copy(x = (pt.x * 2f).coerceIn(0f, 1f))
            }
        }
        return resolvedPageIndex to pt
    }

    // Helper: open Pro In-Place Bangla/English Text Line Editor with exact auto-sampled PDF colors (or reopen existing patch)
    fun openTextLineEditor(line: PositionedTextLine, targetPageIdx: Int = resolvedPageIndex) {
        val targetPageAnns = when {
            focusedIsSecondary -> secondaryAnnotations.filter { it.pageIndex == targetPageIdx }
            targetPageIdx == currentPageIndex -> pageAnnotations
            targetPageIdx == currentPageIndex + 1 -> nextPageAnnotations
            else -> annotations.filter { it.pageIndex == targetPageIdx }
        }
        val targetPageBmp = when {
            focusedIsSecondary -> null
            targetPageIdx == currentPageIndex -> currentBmp
            targetPageIdx == currentPageIndex + 1 -> rightSpreadBmp
            else -> resolvePageBitmapSync(targetPageIdx)
        }
        // Check if user already placed a TEXT_EDIT patch over this line -> reopen it instead of stacking duplicates!
        val existingPatch = targetPageAnns.lastOrNull { ann ->
            if (ann.toolType != AnnotationToolType.TEXT_EDIT.name) return@lastOrNull false
            val pts = ann.getPoints()
            if (pts.size < 2) return@lastOrNull false
            val cx = (line.leftNorm + line.rightNorm) * 0.5f
            val cy = (line.topNorm + line.bottomNorm) * 0.5f
            cx in (minOf(pts[0].x, pts[1].x) - 0.02f)..(maxOf(pts[0].x, pts[1].x) + 0.02f) &&
                cy in (minOf(pts[0].y, pts[1].y) - 0.015f)..(maxOf(pts[0].y, pts[1].y) + 0.015f)
        }
        if (existingPatch != null) {
            val payload = TextEditPayload.decode(existingPatch.textContent)
            val pts = existingPatch.getPoints()
            pendingTextLineEdit = PendingTextLineEdit(
                existingAnnotationId = existingPatch.id,
                leftNorm = minOf(pts[0].x, pts[1].x),
                topNorm = minOf(pts[0].y, pts[1].y),
                rightNorm = maxOf(pts[0].x, pts[1].x),
                bottomNorm = maxOf(pts[0].y, pts[1].y),
                initialText = payload.editedText,
                fontSizePt = existingPatch.strokeWidth,
                fontFamily = payload.fontFamily,
                isBold = payload.isBold,
                isItalic = payload.isItalic,
                textColorArgb = existingPatch.colorArgb,
                bgColorArgb = payload.bgColorArgb,
                highlightColorArgb = payload.highlightColorArgb,
                wordStyles = payload.wordStyles,
                originalFontHint = payload.originalFontHint.ifBlank { line.fontName },
                alignment = payload.alignment,
                isUnderline = payload.isUnderline,
                isStrikethrough = payload.isStrikethrough,
                letterSpacingEm = payload.letterSpacingEm,
                lineSpacingMult = payload.lineSpacingMult,
                offsetXNorm = payload.offsetXNorm,
                offsetYNorm = payload.offsetYNorm,
                widthExpandNorm = payload.widthExpandNorm,
                bgFeatherPad = payload.bgFeatherPad,
                targetPageIndex = targetPageIdx
            )
            return
        }

        // Note: sampleLineColorsFromBitmap returns Pair(bgColorArgb, inkColorArgb)
        val (bgArgb, inkArgb) = viewModel.pdfEngine.sampleLineColorsFromBitmap(targetPageBmp, line)
        val family = when {
            line.isBengali && line.fontName.contains("serif", ignoreCase = true) -> TextEditFontFamily.BENGALI_SERIF
            line.isBengali -> TextEditFontFamily.BENGALI_SANS
            line.fontName.contains("mono", ignoreCase = true) || line.fontName.contains("courier", ignoreCase = true) -> TextEditFontFamily.MONO
            line.fontName.contains("times", ignoreCase = true) || line.fontName.contains("serif", ignoreCase = true) -> TextEditFontFamily.ENGLISH_SERIF
            else -> TextEditFontFamily.MATCH_AUTO
        }
        pendingTextLineEdit = PendingTextLineEdit(
            leftNorm = line.leftNorm,
            topNorm = line.topNorm,
            rightNorm = line.rightNorm,
            bottomNorm = line.bottomNorm,
            initialText = line.text,
            fontSizePt = line.fontSizePt,
            fontFamily = family,
            isBold = line.isBold,
            isItalic = line.isItalic,
            textColorArgb = inkArgb,
            bgColorArgb = bgArgb,
            originalFontHint = line.fontName,
            targetPageIndex = targetPageIdx
        )
    }

    // Helper: open full Word-by-Word Rich Text Editor for ANY selected Auto-Clean TEXT line or PDF TEXT_EDIT patch!
    fun openExistingTextAnnotationEditor(ann: AnnotationEntity) {
        val pts = ann.getPoints()
        val isRichBox = ann.toolType == AnnotationToolType.TEXT.name
        val payload = if (TextEditPayload.isEncoded(ann.textContent) || ann.toolType == AnnotationToolType.TEXT_EDIT.name) {
            TextEditPayload.decode(ann.textContent)
        } else {
            TextEditPayload(
                editedText = ann.textContent,
                bgColorArgb = 0x00000000
            )
        }
        val p0 = pts.firstOrNull() ?: NormalizedPoint(0.10f, 0.20f)
        val p1 = pts.getOrNull(1) ?: NormalizedPoint((p0.x + 0.60f).coerceAtMost(0.95f), (p0.y + 0.05f).coerceAtMost(0.95f))
        pendingTextLineEdit = PendingTextLineEdit(
            existingAnnotationId = ann.id,
            leftNorm = minOf(p0.x, p1.x),
            topNorm = minOf(p0.y, p1.y),
            rightNorm = maxOf(p0.x, p1.x),
            bottomNorm = maxOf(p0.y, p1.y),
            initialText = payload.editedText,
            fontSizePt = ann.strokeWidth.coerceIn(7f, 44f),
            fontFamily = payload.fontFamily,
            isBold = payload.isBold,
            isItalic = payload.isItalic,
            textColorArgb = ann.colorArgb,
            bgColorArgb = payload.bgColorArgb,
            highlightColorArgb = payload.highlightColorArgb,
            wordStyles = payload.wordStyles,
            isRichTextBox = isRichBox,
            originalFontHint = payload.originalFontHint.ifBlank { if (isRichBox) "Typed Note Line" else "PDF Line" },
            alignment = payload.alignment,
            isUnderline = payload.isUnderline,
            isStrikethrough = payload.isStrikethrough,
            letterSpacingEm = payload.letterSpacingEm,
            lineSpacingMult = payload.lineSpacingMult,
            offsetXNorm = payload.offsetXNorm,
            offsetYNorm = payload.offsetYNorm,
            widthExpandNorm = payload.widthExpandNorm,
            bgFeatherPad = payload.bgFeatherPad,
            targetPageIndex = ann.pageIndex
        )
    }

    // Helper: place active WPS Rubber Stamp OR Uploaded Transparent PNG Stamp at tapped normalized coordinate
    fun placeActiveStamp(
        pt: NormalizedPoint,
        targetPane: SplitPdfPane = activeSplitPane,
        isDoubleSpread: Boolean = false
    ) {
        val stampOnSec = isSplitPdfMode && targetPane == SplitPdfPane.SECONDARY && secondaryDocument != null
        val targetDocId = if (stampOnSec) secondaryDocument!!.id else document.id
        val (targetPage, localPt) = if (stampOnSec) {
            secondaryPageIndex to pt
        } else {
            resolveSpreadTarget(pt, isDoubleSpread)
        }
        val customImgPath = activeCustomStampImagePath
        if (!customImgPath.isNullOrBlank()) {
            viewModel.commitAnnotation(
                AnnotationEntity(
                    documentId = targetDocId,
                    pageIndex = targetPage,
                    toolType = AnnotationToolType.STAMP.name,
                    colorArgb = 0xFF111827.toInt(),
                    strokeWidth = 3.5f,
                    opacity = 1.0f,
                    pointsEncoded = NormalizedPoint.encodeList(listOf(localPt)),
                    textContent = "${TransparentAssetProcessor.IMAGE_PREFIX}$customImgPath",
                    scaleFactor = 1.0f
                )
            )
            viewModel.soundEngine.triggerHaptic(14L, 80)
            viewModel.showBanner("Placed transparent stamp on page ${targetPage + 1}")
            return
        }

        val dateStr = if (activeStampIncludeDate) {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        } else ""
        val payload = StampPayload(
            label = activeStampLabel.ifBlank { activeStampStyle.defaultText },
            subLabel = dateStr,
            style = activeStampStyle,
            frameShape = activeStampFrameShape
        )
        val stampColor = activeStampCustomColorArgb ?: activeStampStyle.defaultColorArgb
        viewModel.commitAnnotation(
            AnnotationEntity(
                documentId = targetDocId,
                pageIndex = targetPage,
                toolType = AnnotationToolType.STAMP.name,
                colorArgb = stampColor,
                strokeWidth = 3.5f,
                opacity = 0.92f,
                pointsEncoded = NormalizedPoint.encodeList(listOf(localPt)),
                textContent = payload.encode(),
                scaleFactor = 1.0f
            )
        )
        viewModel.soundEngine.triggerHaptic(14L, 80)
        viewModel.showBanner("Stamped '${payload.label}' on page ${targetPage + 1}")
    }

    // Helper: place active Handwritten Signature at tapped normalized coordinate
    fun placeActiveSignature(
        pt: NormalizedPoint,
        targetPane: SplitPdfPane = activeSplitPane,
        isDoubleSpread: Boolean = false
    ) {
        val sig = savedSignatures.firstOrNull { it.id == activeSignatureId }
            ?: savedSignatures.firstOrNull()
        if (sig == null) {
            showSignatureDialog = true
            return
        }
        val signOnSec = isSplitPdfMode && targetPane == SplitPdfPane.SECONDARY && secondaryDocument != null
        val targetDocId = if (signOnSec) secondaryDocument!!.id else document.id
        val (targetPage, localPt) = if (signOnSec) {
            secondaryPageIndex to pt
        } else {
            resolveSpreadTarget(pt, isDoubleSpread)
        }
        viewModel.commitAnnotation(
            AnnotationEntity(
                documentId = targetDocId,
                pageIndex = targetPage,
                toolType = AnnotationToolType.SIGNATURE.name,
                colorArgb = sig.colorArgb,
                strokeWidth = sig.strokeWidth,
                opacity = 1.0f,
                pointsEncoded = NormalizedPoint.encodeList(listOf(localPt)),
                textContent = sig.strokesEncoded,
                scaleFactor = 1.0f
            )
        )
        viewModel.soundEngine.triggerHaptic(12L, 70)
        viewModel.showBanner("Placed signature '${sig.label}' on page ${targetPage + 1}")
    }

    val anyModalOpen = showTocBookmarksSheet || showInPdfSearchSheet || showReadingDisplaySheet ||
        showWpsToolsSheet || showReflowReaderSheet || showGoToPageDialog || showDocInfoDialog ||
        showFlattenDialog || showPageLinesPickerSheet || showStampConfigDialog ||
        showSignatureDialog || showToolEditorSheet || pendingTextOrStickyInsert != null || pendingTextLineEdit != null ||
        editingStickyNoteAnn != null || editingStampAnn != null || editingSignatureAnn != null ||
        showExitSaveCopyDialog || showNotepadProSheet || showGeometryEditorDialog || showSplitPdfPicker || showClipboardHistorySheet
    val latestAnyModalOpen by rememberUpdatedState(anyModalOpen)
    val latestIsLocked by rememberUpdatedState(isFullScreenLocked)
    val holdMoveSlopPx = remember(density) { with(density) { 22.dp.toPx() } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(readerBgColor)
            .pointerInput(holdMoveSlopPx) {
                val holdTotalMs = 4000L
                val indicatorDelayMs = 680L
                awaitPointerEventScope {
                    var holdJob: Job? = null
                    while (true) {
                        val firstEvent = awaitPointerEvent(PointerEventPass.Initial)
                        val pressedNow = firstEvent.changes.filter { it.pressed }
                        if (pressedNow.size != 1 || latestAnyModalOpen) continue

                        val downChange = pressedNow.first()
                        val downPos = downChange.position
                        val downTimeMs = System.currentTimeMillis()
                        var gestureCancelled = false

                        holdJob?.cancel()
                        holdJob = readerScope.launch {
                            while (true) {
                                delay(16L)
                                val elapsed = System.currentTimeMillis() - downTimeMs
                                if (elapsed >= indicatorDelayMs) {
                                    isHoldingForFullScreen = true
                                    holdLockProgress = ((elapsed - indicatorDelayMs).toFloat() /
                                        (holdTotalMs - indicatorDelayMs).toFloat()).coerceIn(0f, 1f)
                                    val remSec = (((holdTotalMs - elapsed) + 999L) / 1000L).toInt().coerceIn(1, 4)
                                    holdRemainingSeconds = remSec
                                }
                                if (elapsed >= holdTotalMs) {
                                    val nextLocked = !latestIsLocked
                                    viewModel.setFullScreenLocked(nextLocked)
                                    lastFullScreenToggleAtMs = System.currentTimeMillis()
                                    if (nextLocked) {
                                        showChromeBars = false
                                        isEditorDockExpanded = false
                                        // Keep active Pen/Pencil/Highlight tool alive so user can draw directly in Full-Screen Lock!
                                        fullScreenStatusToast = "Fullscreen Locked • Tap Tools pill or Hold 4s"
                                    } else {
                                        showChromeBars = true
                                        fullScreenStatusToast = "Fullscreen Normal"
                                    }
                                    viewModel.soundEngine.triggerHaptic(32L, 140)
                                    isHoldingForFullScreen = false
                                    holdLockProgress = 0f
                                    break
                                }
                            }
                        }

                        while (true) {
                            val nextEvent = awaitPointerEvent(PointerEventPass.Initial)
                            val currentPressed = nextEvent.changes.filter { it.pressed }
                            if (currentPressed.isEmpty()) {
                                holdJob?.cancel()
                                isHoldingForFullScreen = false
                                holdLockProgress = 0f
                                break
                            }
                            if (!gestureCancelled) {
                                if (currentPressed.size != 1 || latestAnyModalOpen) {
                                    gestureCancelled = true
                                    holdJob?.cancel()
                                    isHoldingForFullScreen = false
                                    holdLockProgress = 0f
                                } else {
                                    val pos = currentPressed.first().position
                                    val dist = hypot(pos.x - downPos.x, pos.y - downPos.y)
                                    if (dist > holdMoveSlopPx) {
                                        gestureCancelled = true
                                        holdJob?.cancel()
                                        isHoldingForFullScreen = false
                                        holdLockProgress = 0f
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        val isLandscape = maxWidth > maxHeight
        val isNotebookDoc = document.category == DocumentCategory.NOTEBOOK.name
        val isInfiniteStage = isNotebookDoc || isFullScreenLocked || !effectiveShowChrome
        val parsedPaperStyle = remember(document.paperStyle, isNotebookDoc) {
            document.paperStyle.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { com.example.core.database.NotebookPaperStyle.valueOf(raw) }.getOrNull()
            } ?: if (isNotebookDoc) com.example.core.database.NotebookPaperStyle.DOTTED_MATRIX else null
        }
        // User-selectable Landscape 1-Page vs 2-Page Spread (disabled during Dual-PDF Split Mode)
        val effectiveDoubleSpread = isLandscape &&
            !isSplitPdfMode &&
            settings.landscapeTwoPageSpread &&
            settings.defaultReadingLayout != ReadingLayoutMode.CONTINUOUS_VERTICAL &&
            settings.defaultReadingLayout != ReadingLayoutMode.SINGLE_VERTICAL

        val useInteractiveCanvas = isNotebookDoc ||
            activeTool != AnnotationToolType.NONE ||
            selectedPdfRegionRect != null ||
            isTapToPasteArmed ||
            laserPointerEnabled ||
            rulerOverlayVisible ||
            zoomScale != 1f ||
            panOffset != Offset.Zero ||
            settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_HORIZONTAL ||
            settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_VERTICAL

        // ==================== MAIN READING & EDITING STAGE ====================
        val navRailPad = if (isLandscape && effectiveShowChrome) 60.dp else 0.dp
        val editorRailPad = if (isLandscape && effectiveShowChrome && isEditorDockExpanded) 114.dp else 0.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    if (effectiveShowChrome && !isInfiniteStage) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0)
                )
                .padding(
                    start = if (isLandscape && !isInfiniteStage) (if (landscapeEditorOnRight) navRailPad else editorRailPad) else 0.dp,
                    end = if (isLandscape && !isInfiniteStage) (if (landscapeEditorOnRight) editorRailPad else navRailPad) else 0.dp,
                    top = if (!isLandscape && effectiveShowChrome && !isInfiniteStage) 60.dp else 0.dp,
                    bottom = if (!isLandscape && effectiveShowChrome && !isInfiniteStage) {
                        if (isEditorDockExpanded) 158.dp else 58.dp
                    } else 0.dp
                )
        ) {
            val pageStep = if (effectiveDoubleSpread) 2 else 1
            val canHoldSwipeTurnNext = currentPageIndex + pageStep < totalPages
            val canHoldSwipeTurnPrev = currentPageIndex > 0
            val handleHoldSwipeTurnNextPage: () -> Unit = {
                if (currentPageIndex + pageStep < totalPages) {
                    val nextIdx = (currentPageIndex + pageStep).coerceAtMost(totalPages - 1)
                    resolvePageBitmapSync(nextIdx)
                    resolvePageBitmapSync(nextIdx + 1)
                    resolvePageBitmapSync(nextIdx + 2)
                    resolvePageBitmapSync(nextIdx + 3)
                    viewModel.setCurrentPage(nextIdx, playSound = true, isFastTurn = false)
                }
            }
            val handleHoldSwipeTurnPrevPage: () -> Unit = {
                if (currentPageIndex > 0) {
                    val prevIdx = (currentPageIndex - pageStep).coerceAtLeast(0)
                    resolvePageBitmapSync(prevIdx)
                    resolvePageBitmapSync(prevIdx - 1)
                    resolvePageBitmapSync(prevIdx - 2)
                    resolvePageBitmapSync(prevIdx + 1)
                    viewModel.setCurrentPage(prevIdx, playSound = true, isFastTurn = false)
                }
            }
            val handlePagerHoldSwipeNext: () -> Unit = {
                if (currentPageIndex + 1 < totalPages) {
                    val nextIdx = (currentPageIndex + 1).coerceAtMost(totalPages - 1)
                    resolvePageBitmapSync(nextIdx)
                    resolvePageBitmapSync(nextIdx + 1)
                    viewModel.setCurrentPage(nextIdx, playSound = true, isFastTurn = false)
                }
            }
            val handlePagerHoldSwipePrev: () -> Unit = {
                if (currentPageIndex > 0) {
                    val prevIdx = (currentPageIndex - 1).coerceAtLeast(0)
                    resolvePageBitmapSync(prevIdx)
                    resolvePageBitmapSync(prevIdx - 1)
                    viewModel.setCurrentPage(prevIdx, playSound = true, isFastTurn = false)
                }
            }

            when {
                // 0. DUAL-PDF SIDE-BY-SIDE SPLIT-SCREEN MODE
                isSplitPdfMode && secondaryDocument != null -> {
                    DualPdfSplitStage(
                        viewModel = viewModel,
                        primaryDoc = document,
                        primaryFilePath = effectiveFilePath,
                        primaryPageIndex = currentPageIndex,
                        primaryAnnotations = annotations,
                        primaryPositionedTextLines = positionedTextLines,
                        secondaryDoc = secondaryDocument,
                        secondaryFilePath = secondaryFilePath,
                        secondaryPageIndex = secondaryPageIndex,
                        secondaryAnnotations = secondaryAnnotations,
                        secondaryPositionedTextLines = secondaryPositionedTextLines,
                        secondaryRequiresPasswordUnlock = secondaryRequiresPasswordUnlock,
                        activeSplitPane = activeSplitPane,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        activeGradientId = activeGradientId,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        activePencilGrade = activePencilGrade,
                        selectedAnnotationId = selectedAnnotationId,
                        settings = settings,
                        autoStraightHighlightEnabled = autoStraightHighlightEnabled,
                        autoShapeSnapEnabled = autoShapeSnapEnabled,
                        autoCleanHandwritingEnabled = autoCleanHandwritingEnabled,
                        rulerOverlayVisible = rulerOverlayVisible,
                        rulerAngleDeg = rulerAngleDeg,
                        geometryShape = geometryShape,
                        rulerUnit = rulerUnit,
                        rulerTransparency = rulerTransparency,
                        rulerScale = rulerScale,
                        onRulerAngleChange = { viewModel.setRulerAngle(it) },
                        onRulerScaleChange = { viewModel.setRulerScale(it) },
                        onLongPressGeometryTool = { showGeometryEditorDialog = true },
                        laserPointerEnabled = laserPointerEnabled,
                        selectedPdfRegionRect = selectedPdfRegionRect,
                        isTapToPasteArmed = isTapToPasteArmed,
                        onRequestTextOrStickyDialog = { tool, pt ->
                            val targetPage = if (activeSplitPane == SplitPdfPane.SECONDARY && secondaryDocument != null) {
                                secondaryPageIndex
                            } else currentPageIndex
                            pendingTextOrStickyInsert = Triple(tool, pt, targetPage)
                        },
                        onTapTextLineToEdit = { line, pane ->
                            val targetPage = if (pane == SplitPdfPane.SECONDARY) secondaryPageIndex else currentPageIndex
                            openTextLineEditor(line, targetPage)
                        },
                        onTapCustomTextEdit = { pt, pane ->
                            val targetPage = if (pane == SplitPdfPane.SECONDARY) secondaryPageIndex else currentPageIndex
                            pendingTextLineEdit = PendingTextLineEdit(
                                leftNorm = (pt.x - 0.14f).coerceIn(0.02f, 0.72f),
                                topNorm = (pt.y - 0.02f).coerceIn(0.02f, 0.92f),
                                rightNorm = (pt.x + 0.18f).coerceIn(0.25f, 0.98f),
                                bottomNorm = (pt.y + 0.03f).coerceIn(0.06f, 0.98f),
                                initialText = "",
                                fontSizePt = 13f,
                                fontFamily = TextEditFontFamily.MATCH_AUTO,
                                isBold = false,
                                isItalic = false,
                                textColorArgb = 0xFF111827.toInt(),
                                bgColorArgb = 0xFFFFFFFF.toInt(),
                                originalFontHint = "Custom Patch",
                                targetPageIndex = targetPage
                            )
                        },
                        onPlaceStampAt = { pt, pane -> placeActiveStamp(pt, pane) },
                        onPlaceSignatureAt = { pt, pane -> placeActiveSignature(pt, pane) },
                        onStageCenterTap = { onStageCenterTap() },
                        onOpenSplitPicker = { showSplitPdfPicker = true }
                    )
                }

                // 1. CONTINUOUS VERTICAL SCROLL MODE (Google Drive Style + Zero Overlap + Smooth Pinch Zoom)
                settings.defaultReadingLayout == ReadingLayoutMode.CONTINUOUS_VERTICAL &&
                    activeTool == AnnotationToolType.NONE -> {
                    ContinuousVerticalReader(
                        filePath = effectiveFilePath,
                        totalPages = totalPages,
                        currentPageIndex = currentPageIndex,
                        annotations = annotations,
                        colorFilterMode = settings.readerFilterMode,
                        renderWidthPx = settings.pdfRenderQuality.baseWidthPx,
                        zoomScale = zoomScale,
                        autoScrollActive = autoScrollActive,
                        onZoomChange = { newZ -> zoomScale = newZ.coerceIn(1f, 4.5f) },
                        pdfEngine = viewModel.pdfEngine,
                        onVisiblePageChanged = { idx -> viewModel.setCurrentPage(idx, playSound = false) },
                        onTapStage = { onStageCenterTap() }
                    )
                }

                // 2. INTERACTIVE ANNOTATION + GOOGLE DRIVE ZERO-BLUR VECTOR ZOOM CANVAS
                useInteractiveCanvas -> {
                    when {
                        settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_HORIZONTAL &&
                            activeTool == AnnotationToolType.NONE -> {
                            val pagerState = rememberPagerState(initialPage = currentPageIndex) { totalPages }
                            LaunchedEffect(currentPageIndex) {
                                if (pagerState.currentPage != currentPageIndex) {
                                    pagerState.animateScrollToPage(currentPageIndex)
                                }
                            }
                            LaunchedEffect(pagerState.currentPage) {
                                if (pagerState.currentPage != currentPageIndex) {
                                    viewModel.setCurrentPage(pagerState.currentPage, playSound = true)
                                }
                            }
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 2,
                                userScrollEnabled = zoomScale in 0.97f..1.03f && panOffset.getDistance() < 12f,
                                modifier = Modifier.fillMaxSize().clipToBounds()
                            ) { page ->
                                var bmp by remember(effectiveFilePath, page, settings.pdfRenderQuality) {
                                    mutableStateOf(resolvePageBitmapSync(page))
                                }
                                LaunchedEffect(effectiveFilePath, page, settings.pdfRenderQuality) {
                                    val rendered = viewModel.pdfEngine.renderPage(
                                        effectiveFilePath,
                                        page,
                                        targetWidthPx = settings.pdfRenderQuality.baseWidthPx
                                    )
                                    if (!rendered.isRecycled) {
                                        bmp = rendered
                                        pageBitmapStore[page] = rendered
                                    }
                                }
                                PdfAnnotationCanvas(
                                    filePath = effectiveFilePath,
                                    pageBitmap = bmp ?: pageBitmapStore[page],
                                    pageIndex = page,
                                    documentId = document.id,
                                    annotations = annotations.filter { it.pageIndex == page },
                                    positionedTextLines = if (page == currentPageIndex) positionedTextLines else emptyList(),
                                    activeTool = activeTool,
                                    activeColorArgb = activeColorArgb,
                                    activeGradientId = activeGradientId,
                                    activeStrokeWidth = activeStrokeWidth,
                                    activeOpacity = activeOpacity,
                                    activePencilGrade = activePencilGrade,
                                    stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
                                    colorFilterMode = settings.readerFilterMode,
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    onZoomPanChange = { s, p -> zoomScale = s; panOffset = p },
                                    selectedAnnotationId = selectedAnnotationId,
                                    onSelectAnnotation = { viewModel.selectAnnotation(it) },
                                    onCommitAnnotation = { viewModel.commitAnnotation(it) },
                                    onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                                    onUpdateAnnotationsBatch = { viewModel.updateAnnotationsBatch(it) },
                                    onEraseAnnotation = { viewModel.eraseAnnotation(it) },
                                    onPartialEraseBatch = { rem, frags -> viewModel.applyPhysicalPartialEraseBatch(rem, frags) },
                                    onRequestTextOrStickyDialog = { tool, pt -> pendingTextOrStickyInsert = Triple(tool, pt, page) },
                                    onTapTextLineToEdit = { line -> openTextLineEditor(line, page) },
                                    onTapCustomTextEdit = { pt ->
                                        pendingTextLineEdit = PendingTextLineEdit(
                                            leftNorm = (pt.x - 0.14f).coerceIn(0.02f, 0.72f),
                                            topNorm = (pt.y - 0.02f).coerceIn(0.02f, 0.92f),
                                            rightNorm = (pt.x + 0.18f).coerceIn(0.25f, 0.98f),
                                            bottomNorm = (pt.y + 0.03f).coerceIn(0.06f, 0.98f),
                                            initialText = "",
                                            fontSizePt = 13f,
                                            fontFamily = TextEditFontFamily.MATCH_AUTO,
                                            isBold = false,
                                            isItalic = false,
                                            textColorArgb = 0xFF111827.toInt(),
                                            bgColorArgb = 0xFFFFFFFF.toInt(),
                                            originalFontHint = "Custom Patch",
                                            targetPageIndex = page
                                        )
                                    },
                                    onPlaceStampAt = { pt -> placeActiveStamp(pt) },
                                    onPlaceSignatureAt = { pt -> placeActiveSignature(pt) },
                                    onCenterTap = { onStageCenterTap() },
                                    pdfEngine = viewModel.pdfEngine,
                                    soundEngine = viewModel.soundEngine,
                                    autoStraightHighlight = autoStraightHighlightEnabled,
                                    autoShapeSnap = autoShapeSnapEnabled,
                                    autoCleanEnabled = autoCleanHandwritingEnabled,
                                    rulerOverlayVisible = rulerOverlayVisible,
                                    rulerAngleDeg = rulerAngleDeg,
                                    geometryShape = geometryShape,
                                    rulerUnit = rulerUnit,
                                    rulerTransparency = rulerTransparency,
                                    rulerScale = rulerScale,
                                    onRulerAngleChange = { viewModel.setRulerAngle(it) },
                                    onRulerScaleChange = { viewModel.setRulerScale(it) },
                                    onLongPressGeometryTool = { showGeometryEditorDialog = true },
                                    laserPointerEnabled = laserPointerEnabled,
                                    onCommitAutoCleanStroke = { ann, pts -> viewModel.submitAutoCleanStroke(ann, pts) },
                                    isInfiniteCanvas = isNotebookDoc,
                                    notebookPaperStyle = parsedPaperStyle,
                                    onTurnNextPage = handlePagerHoldSwipeNext,
                                    onTurnPrevPage = handlePagerHoldSwipePrev,
                                    canTurnNext = currentPageIndex + 1 < totalPages,
                                    canTurnPrev = currentPageIndex > 0,
                                    animatePageTurnCurl = false,
                                    selectedRegionRectNorm = if (page == currentPageIndex) selectedPdfRegionRect else null,
                                    onSelectedRegionChange = { rect, ids -> viewModel.updateSelectedPdfRegion(rect, ids) },
                                    onMultiSelectionChanged = { list -> viewModel.updateMultiSelection(list) },
                                    isTapToPasteArmed = isTapToPasteArmed,
                                    onPasteAtNormPoint = { pt -> viewModel.pasteClipboardItemOnPage(pt) }
                                )
                            }
                        }

                        settings.defaultReadingLayout == ReadingLayoutMode.SINGLE_VERTICAL &&
                            activeTool == AnnotationToolType.NONE -> {
                            val pagerState = rememberPagerState(initialPage = currentPageIndex) { totalPages }
                            LaunchedEffect(currentPageIndex) {
                                if (pagerState.currentPage != currentPageIndex) {
                                    pagerState.animateScrollToPage(currentPageIndex)
                                }
                            }
                            LaunchedEffect(pagerState.currentPage) {
                                if (pagerState.currentPage != currentPageIndex) {
                                    viewModel.setCurrentPage(pagerState.currentPage, playSound = true)
                                }
                            }
                            VerticalPager(
                                state = pagerState,
                                beyondViewportPageCount = 2,
                                userScrollEnabled = zoomScale in 0.97f..1.03f && panOffset.getDistance() < 12f,
                                modifier = Modifier.fillMaxSize().clipToBounds()
                            ) { page ->
                                var bmp by remember(effectiveFilePath, page, settings.pdfRenderQuality) {
                                    mutableStateOf(resolvePageBitmapSync(page))
                                }
                                LaunchedEffect(effectiveFilePath, page, settings.pdfRenderQuality) {
                                    val rendered = viewModel.pdfEngine.renderPage(
                                        effectiveFilePath,
                                        page,
                                        targetWidthPx = settings.pdfRenderQuality.baseWidthPx
                                    )
                                    if (!rendered.isRecycled) {
                                        bmp = rendered
                                        pageBitmapStore[page] = rendered
                                    }
                                }
                                PdfAnnotationCanvas(
                                    filePath = effectiveFilePath,
                                    pageBitmap = bmp ?: pageBitmapStore[page],
                                    pageIndex = page,
                                    documentId = document.id,
                                    annotations = annotations.filter { it.pageIndex == page },
                                    positionedTextLines = if (page == currentPageIndex) positionedTextLines else emptyList(),
                                    activeTool = activeTool,
                                    activeColorArgb = activeColorArgb,
                                    activeGradientId = activeGradientId,
                                    activeStrokeWidth = activeStrokeWidth,
                                    activeOpacity = activeOpacity,
                                    activePencilGrade = activePencilGrade,
                                    stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
                                    colorFilterMode = settings.readerFilterMode,
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    onZoomPanChange = { s, p -> zoomScale = s; panOffset = p },
                                    selectedAnnotationId = selectedAnnotationId,
                                    onSelectAnnotation = { viewModel.selectAnnotation(it) },
                                    onCommitAnnotation = { viewModel.commitAnnotation(it) },
                                    onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                                    onUpdateAnnotationsBatch = { viewModel.updateAnnotationsBatch(it) },
                                    onEraseAnnotation = { viewModel.eraseAnnotation(it) },
                                    onPartialEraseBatch = { rem, frags -> viewModel.applyPhysicalPartialEraseBatch(rem, frags) },
                                    onRequestTextOrStickyDialog = { tool, pt -> pendingTextOrStickyInsert = Triple(tool, pt, page) },
                                    onTapTextLineToEdit = { line -> openTextLineEditor(line, page) },
                                    onPlaceStampAt = { pt -> placeActiveStamp(pt) },
                                    onPlaceSignatureAt = { pt -> placeActiveSignature(pt) },
                                    onCenterTap = { onStageCenterTap() },
                                    pdfEngine = viewModel.pdfEngine,
                                    soundEngine = viewModel.soundEngine,
                                    autoStraightHighlight = autoStraightHighlightEnabled,
                                    autoShapeSnap = autoShapeSnapEnabled,
                                    autoCleanEnabled = autoCleanHandwritingEnabled,
                                    rulerOverlayVisible = rulerOverlayVisible,
                                    rulerAngleDeg = rulerAngleDeg,
                                    geometryShape = geometryShape,
                                    rulerUnit = rulerUnit,
                                    rulerTransparency = rulerTransparency,
                                    rulerScale = rulerScale,
                                    onRulerAngleChange = { viewModel.setRulerAngle(it) },
                                    onRulerScaleChange = { viewModel.setRulerScale(it) },
                                    onLongPressGeometryTool = { showGeometryEditorDialog = true },
                                    laserPointerEnabled = laserPointerEnabled,
                                    onCommitAutoCleanStroke = { ann, pts -> viewModel.submitAutoCleanStroke(ann, pts) },
                                    isInfiniteCanvas = isNotebookDoc,
                                    notebookPaperStyle = parsedPaperStyle,
                                    onTurnNextPage = handlePagerHoldSwipeNext,
                                    onTurnPrevPage = handlePagerHoldSwipePrev,
                                    canTurnNext = currentPageIndex + 1 < totalPages,
                                    canTurnPrev = currentPageIndex > 0,
                                    animatePageTurnCurl = false,
                                    selectedRegionRectNorm = if (page == currentPageIndex) selectedPdfRegionRect else null,
                                    onSelectedRegionChange = { rect, ids -> viewModel.updateSelectedPdfRegion(rect, ids) },
                                    onMultiSelectionChanged = { list -> viewModel.updateMultiSelection(list) },
                                    isTapToPasteArmed = isTapToPasteArmed,
                                    onPasteAtNormPoint = { pt -> viewModel.pasteClipboardItemOnPage(pt) }
                                )
                            }
                        }

                        else -> {
                            val spreadPositionedTextLines = remember(
                                effectiveDoubleSpread,
                                positionedTextLines,
                                rightPositionedTextLines,
                                currentPageIndex,
                                totalPages
                            ) {
                                if (!effectiveDoubleSpread || currentPageIndex + 1 >= totalPages) {
                                    positionedTextLines
                                } else {
                                    positionedTextLines.map { line ->
                                        line.copy(
                                            leftNorm = (line.leftNorm * 0.5f).coerceIn(0f, 0.5f),
                                            rightNorm = (line.rightNorm * 0.5f).coerceIn(0f, 0.5f)
                                        )
                                    } + rightPositionedTextLines.mapIndexed { idx, line ->
                                        line.copy(
                                            id = -(idx + 1),
                                            leftNorm = (0.5f + line.leftNorm * 0.5f).coerceIn(0.5f, 1f),
                                            rightNorm = (0.5f + line.rightNorm * 0.5f).coerceIn(0.5f, 1f)
                                        )
                                    }
                                }
                            }
                            // Direct Interactive High-DPI Vector Zoom + Annotation Canvas
                            PdfAnnotationCanvas(
                                filePath = effectiveFilePath,
                                pageBitmap = currentBmp,
                                pageIndex = currentPageIndex,
                                documentId = document.id,
                                annotations = pageAnnotations,
                                positionedTextLines = spreadPositionedTextLines,
                                activeTool = activeTool,
                                activeColorArgb = activeColorArgb,
                                activeGradientId = activeGradientId,
                                activeStrokeWidth = activeStrokeWidth,
                                activeOpacity = activeOpacity,
                                activePencilGrade = activePencilGrade,
                                stylusOnlyPalmRejection = settings.stylusOnlyPalmRejection,
                                colorFilterMode = settings.readerFilterMode,
                                zoomScale = zoomScale,
                                panOffset = panOffset,
                                onZoomPanChange = { s, p -> zoomScale = s; panOffset = p },
                                selectedAnnotationId = selectedAnnotationId,
                                onSelectAnnotation = { viewModel.selectAnnotation(it) },
                                onCommitAnnotation = { viewModel.commitAnnotation(it) },
                                onUpdateAnnotation = { viewModel.updateAnnotation(it) },
                                onUpdateAnnotationsBatch = { viewModel.updateAnnotationsBatch(it) },
                                onEraseAnnotation = { viewModel.eraseAnnotation(it) },
                                onPartialEraseBatch = { rem, frags -> viewModel.applyPhysicalPartialEraseBatch(rem, frags) },
                                onRequestTextOrStickyDialog = { tool, pt ->
                                    val (tp, localPt) = resolveSpreadTarget(pt, effectiveDoubleSpread)
                                    pendingTextOrStickyInsert = Triple(tool, localPt, tp)
                                },
                                onTapTextLineToEdit = { line ->
                                    if (effectiveDoubleSpread && currentPageIndex + 1 < totalPages) {
                                        if (line.id < 0 || line.leftNorm >= 0.5f) {
                                            val localLine = line.copy(
                                                leftNorm = ((line.leftNorm - 0.5f) * 2f).coerceIn(0f, 1f),
                                                rightNorm = ((line.rightNorm - 0.5f) * 2f).coerceIn(0f, 1f)
                                            )
                                            openTextLineEditor(localLine, currentPageIndex + 1)
                                        } else {
                                            val localLine = line.copy(
                                                leftNorm = (line.leftNorm * 2f).coerceIn(0f, 1f),
                                                rightNorm = (line.rightNorm * 2f).coerceIn(0f, 1f)
                                            )
                                            openTextLineEditor(localLine, currentPageIndex)
                                        }
                                    } else {
                                        openTextLineEditor(line, currentPageIndex)
                                    }
                                },
                                onTapCustomTextEdit = { pt ->
                                    val (tp, localPt) = resolveSpreadTarget(pt, effectiveDoubleSpread)
                                    pendingTextLineEdit = PendingTextLineEdit(
                                        leftNorm = (localPt.x - 0.14f).coerceIn(0.02f, 0.72f),
                                        topNorm = (localPt.y - 0.02f).coerceIn(0.02f, 0.92f),
                                        rightNorm = (localPt.x + 0.18f).coerceIn(0.25f, 0.98f),
                                        bottomNorm = (localPt.y + 0.03f).coerceIn(0.06f, 0.98f),
                                        initialText = "",
                                        fontSizePt = 13f,
                                        fontFamily = TextEditFontFamily.MATCH_AUTO,
                                        isBold = false,
                                        isItalic = false,
                                        textColorArgb = 0xFF111827.toInt(),
                                        bgColorArgb = 0xFFFFFFFF.toInt(),
                                        originalFontHint = "Custom Patch",
                                        targetPageIndex = tp
                                    )
                                },
                                onPlaceStampAt = { pt -> placeActiveStamp(pt, isDoubleSpread = effectiveDoubleSpread) },
                                onPlaceSignatureAt = { pt -> placeActiveSignature(pt, isDoubleSpread = effectiveDoubleSpread) },
                                onCenterTap = {
                                    if (activeTool == AnnotationToolType.NONE) {
                                        onStageCenterTap()
                                    }
                                },
                                pdfEngine = viewModel.pdfEngine,
                                soundEngine = viewModel.soundEngine,
                                autoStraightHighlight = autoStraightHighlightEnabled,
                                autoShapeSnap = autoShapeSnapEnabled,
                                autoCleanEnabled = autoCleanHandwritingEnabled,
                                rulerOverlayVisible = rulerOverlayVisible,
                                rulerAngleDeg = rulerAngleDeg,
                                geometryShape = geometryShape,
                                rulerUnit = rulerUnit,
                                rulerTransparency = rulerTransparency,
                                rulerScale = rulerScale,
                                onRulerAngleChange = { viewModel.setRulerAngle(it) },
                                onRulerScaleChange = { viewModel.setRulerScale(it) },
                                onLongPressGeometryTool = { showGeometryEditorDialog = true },
                                laserPointerEnabled = laserPointerEnabled,
                                onCommitAutoCleanStroke = { ann, pts -> viewModel.submitAutoCleanStroke(ann, pts) },
                                isDoublePageSpread = effectiveDoubleSpread,
                                rightPageBitmap = rightSpreadBmp,
                                rightPageIndex = if (currentPageIndex + 1 < totalPages) currentPageIndex + 1 else -1,
                                rightAnnotations = nextPageAnnotations,
                                isInfiniteCanvas = isNotebookDoc,
                                notebookPaperStyle = parsedPaperStyle,
                                onTurnNextPage = handleHoldSwipeTurnNextPage,
                                onTurnPrevPage = handleHoldSwipeTurnPrevPage,
                                canTurnNext = canHoldSwipeTurnNext,
                                canTurnPrev = canHoldSwipeTurnPrev,
                                animatePageTurnCurl = true,
                                selectedRegionRectNorm = selectedPdfRegionRect,
                                onSelectedRegionChange = { rect, ids -> viewModel.updateSelectedPdfRegion(rect, ids) },
                                onMultiSelectionChanged = { list -> viewModel.updateMultiSelection(list) },
                                isTapToPasteArmed = isTapToPasteArmed,
                                onPasteAtNormPoint = { pt ->
                                    val rightIdx = if (currentPageIndex + 1 < totalPages) currentPageIndex + 1 else -1
                                    viewModel.pasteClipboardItemOnPage(
                                        targetCenterNorm = pt,
                                        isDoubleSpread = effectiveDoubleSpread,
                                        rightPageIndex = rightIdx
                                    )
                                }
                            )
                        }
                    }
                }

                // 3. REALISTIC 3D PHYSICAL BOOK CURL READER (Aspect-Preserved + Seamless Pinch/Double-Tap Zoom!)
                else -> {
                    val step = if (effectiveDoubleSpread) 2 else 1
                    val effectiveNextBmp = if (effectiveDoubleSpread) {
                        next2Bmp ?: nextBmp
                    } else {
                        nextBmp
                    }
                    val effectiveNextRightBmp = if (effectiveDoubleSpread) {
                        next3Bmp
                    } else {
                        null
                    }
                    val effectivePrevBmp = if (effectiveDoubleSpread) {
                        prev2Bmp ?: prevBmp
                    } else {
                        prevBmp
                    }
                    val effectivePrevRightBmp = if (effectiveDoubleSpread) {
                        prevBmp
                    } else {
                        null
                    }
                    PhysicalBookCurlView(
                        currentBitmap = currentBmp,
                        nextBitmap = effectiveNextBmp,
                        prevBitmap = effectivePrevBmp,
                        rightSpreadBitmap = rightSpreadBmp,
                        nextRightSpreadBitmap = effectiveNextRightBmp,
                        prevRightSpreadBitmap = effectivePrevRightBmp,
                        isDoublePageSpread = effectiveDoubleSpread,
                        currentPageIndex = currentPageIndex,
                        totalPages = totalPages,
                        canTurnNext = currentPageIndex + step < totalPages,
                        canTurnPrev = currentPageIndex > 0,
                        colorFilterMode = settings.readerFilterMode,
                        onTurnNext = { isFast ->
                            val nextIdx = (currentPageIndex + step).coerceAtMost(totalPages - 1)
                            // Pre-resolve target & lookahead pages synchronously into pageBitmapStore
                            resolvePageBitmapSync(nextIdx)
                            resolvePageBitmapSync(nextIdx + 1)
                            resolvePageBitmapSync(nextIdx + 2)
                            resolvePageBitmapSync(nextIdx + 3)
                            viewModel.setCurrentPage(
                                nextIdx,
                                playSound = true,
                                isFastTurn = isFast
                            )
                        },
                        onTurnPrev = { isFast ->
                            val prevIdx = (currentPageIndex - step).coerceAtLeast(0)
                            // Pre-resolve target & lookbehind pages synchronously into pageBitmapStore
                            resolvePageBitmapSync(prevIdx)
                            resolvePageBitmapSync(prevIdx - 1)
                            resolvePageBitmapSync(prevIdx - 2)
                            resolvePageBitmapSync(prevIdx + 1)
                            viewModel.setCurrentPage(
                                prevIdx,
                                playSound = true,
                                isFastTurn = isFast
                            )
                        },
                        onRequestZoom = { requestedScale, requestedOffset ->
                            zoomScale = requestedScale.coerceIn(1.15f, 5.0f)
                            panOffset = requestedOffset
                        },
                        onCenterTap = { onStageCenterTap() }
                    )
                }
            }
        }

        // Custom Brightness Dimmer Overlay
        if (settings.customBrightness < 0.99f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - settings.customBrightness).coerceIn(0f, 0.72f)))
            )
        }

        // ==================== 4-SECOND FULL-SCREEN LOCK HOLD RING (MINI TOP TRANSPARENT) ====================
        AnimatedVisibility(
            visible = isHoldingForFullScreen,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 6.dp)
                .testTag("fullscreen_hold_ring")
        ) {
            Row(
                modifier = Modifier
                    .background(Color.Transparent)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { holdLockProgress },
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                        strokeWidth = 2.4.dp,
                        strokeCap = StrokeCap.Round
                    )
                    Icon(
                        imageVector = if (isFullScreenLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = if (isFullScreenLocked) "Unlock Fullscreen" else "Lock Fullscreen",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Text(
                    text = if (isFullScreenLocked) {
                        "Exit Fullscreen · ${holdRemainingSeconds}s"
                    } else {
                        "Fullscreen · ${holdRemainingSeconds}s"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5f.sp,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = Color.Black.copy(alpha = 0.48f),
                            offset = androidx.compose.ui.geometry.Offset(0f, 1.2f),
                            blurRadius = 3f
                        )
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // ==================== BRIEF FULL-SCREEN LOCK / UNLOCK CONFIRMATION PILL ====================
        AnimatedVisibility(
            visible = fullScreenStatusToast != null && !isHoldingForFullScreen,
            enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.silkySpring()) { -it / 2 },
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 18.dp)
                .testTag("fullscreen_status_pill")
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xCC111827),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isFullScreenLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = fullScreenStatusToast ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // ==================== FULL-SCREEN LOCK FLOATING EDIT DOCK (Left/Right Side in Landscape!) ====================
        AnimatedVisibility(
            visible = isFullScreenLocked,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(
                if (isLandscape) {
                    if (landscapeEditorOnRight) Alignment.CenterEnd else Alignment.CenterStart
                } else {
                    Alignment.BottomEnd
                }
            )
        ) {
            FullScreenFloatingEditDock(
                activeTool = activeTool,
                activeColorArgb = activeColorArgb,
                activeGradientId = activeGradientId,
                activeStrokeWidth = activeStrokeWidth,
                activeOpacity = activeOpacity,
                autoCleanEnabled = autoCleanHandwritingEnabled,
                autoStraightHighlight = autoStraightHighlightEnabled,
                rulerOverlayVisible = rulerOverlayVisible,
                canUndo = canUndo,
                canRedo = canRedo,
                onSelectTool = { viewModel.setActiveTool(it) },
                onSelectColor = { viewModel.setActiveColor(it) },
                onSelectGradient = { viewModel.setActiveGradient(it) },
                onStrokeWidthChange = { viewModel.setActiveStrokeWidth(it) },
                onOpacityChange = { viewModel.setActiveOpacity(it) },
                onToggleAutoClean = { viewModel.toggleAutoCleanHandwriting() },
                onToggleAutoStraight = { viewModel.toggleAutoStraightHighlight() },
                onToggleRuler = { viewModel.toggleRulerOverlay() },
                onOpenGeometryEditor = {
                    if (!rulerOverlayVisible) viewModel.toggleRulerOverlay()
                    showGeometryEditorDialog = true
                },
                onOpenProPadSheet = { showNotepadProSheet = true },
                onUndo = { viewModel.undoAnnotation() },
                onRedo = { viewModel.redoAnnotation() },
                onExitFullScreen = {
                    viewModel.setFullScreenLocked(false)
                    showChromeBars = true
                    fullScreenStatusToast = "Fullscreen Normal"
                },
                isLandscape = isLandscape,
                onRightSide = landscapeEditorOnRight,
                onSwapSide = { landscapeEditorOnRight = !landscapeEditorOnRight }
            )
        }

        // ==================== LANDSCAPE-ONLY SIDE RAILS (NO TOP/BOTTOM BARS!) ====================
        // 1. Reader Navigation, Edit Toggle, Zoom, Bookmark, Search, TOC, Settings & Save Rail (Left or Right)
        AnimatedVisibility(
            visible = isLandscape && effectiveShowChrome,
            enter = fadeIn(tween(180)) + slideInHorizontally(FolioMotion.silkySpring()) {
                if (landscapeEditorOnRight) -it else it
            },
            exit = fadeOut(tween(150)) + slideOutHorizontally(tween(190)) {
                if (landscapeEditorOnRight) -it else it
            },
            modifier = Modifier.align(if (landscapeEditorOnRight) Alignment.CenterStart else Alignment.CenterEnd)
        ) {
            LandscapeReaderNavRail(
                onRightSide = !landscapeEditorOnRight,
                currentPageIndex = resolvedPageIndex,
                totalPages = resolvedTotalPages,
                zoomScale = zoomScale,
                activeTool = activeTool,
                isEditorDockExpanded = isEditorDockExpanded,
                isBookmarked = isCurrentPageBookmarked,
                landscapeTwoPageSpread = settings.landscapeTwoPageSpread,
                hasAnnotations = resolvedAnnotations.isNotEmpty(),
                onBack = { requestExitReader() },
                onToggleEditorDock = {
                    isEditorDockExpanded = !isEditorDockExpanded
                    if (!isEditorDockExpanded) {
                        viewModel.setActiveTool(AnnotationToolType.NONE)
                    } else if (activeTool == AnnotationToolType.NONE) {
                        viewModel.setActiveTool(AnnotationToolType.PEN)
                    }
                },
                onGoToPage = { showGoToPageDialog = true },
                onToggleSpreadOrExitEdit = {
                    if (activeTool != AnnotationToolType.NONE) {
                        viewModel.setActiveTool(AnnotationToolType.NONE)
                    } else if (isSplitPdfMode) {
                        showSplitPdfPicker = true
                    } else {
                        viewModel.updateLandscapeTwoPageSpread(!settings.landscapeTwoPageSpread)
                    }
                },
                onZoomIn = { zoomScale = (zoomScale + 0.5f).coerceAtMost(5.0f) },
                onZoomResetToggle = {
                    zoomScale = if (zoomScale > 1.15f) 1f else 2.2f
                    panOffset = Offset.Zero
                },
                onZoomOut = {
                    val nextZ = (zoomScale - 0.35f).coerceAtLeast(1f)
                    zoomScale = nextZ
                    if (nextZ <= 1.02f) panOffset = Offset.Zero
                },
                onToggleBookmark = { viewModel.toggleBookmarkOnCurrentPage() },
                onSearch = { showInPdfSearchSheet = true },
                onToc = { showTocBookmarksSheet = true },
                onDisplaySettings = { showReadingDisplaySheet = true },
                onRotateScreen = {
                    val mode = viewModel.cycleOrientationLock()
                    val act = context as? Activity
                    act?.requestedOrientation = when (mode) {
                        1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                },
                onSave = { showFlattenDialog = true },
                onMoreTools = { showWpsToolsSheet = true },
                onSwapSides = { landscapeEditorOnRight = !landscapeEditorOnRight },
                isSplitPdfMode = isSplitPdfMode,
                onToggleSplitPdf = { showSplitPdfPicker = true }
            )
        }

        // 2. Pen, Pencil, Highlighter, Marker, 16-Color Palette, Auto-Clean & Pro Pad Side Rail (Right or Left)
        AnimatedVisibility(
            visible = isLandscape && effectiveShowChrome && isEditorDockExpanded,
            enter = fadeIn(tween(180)) + slideInHorizontally(FolioMotion.silkySpring()) {
                if (landscapeEditorOnRight) it else -it
            },
            exit = fadeOut(tween(150)) + slideOutHorizontally(tween(190)) {
                if (landscapeEditorOnRight) it else -it
            },
            modifier = Modifier.align(if (landscapeEditorOnRight) Alignment.CenterEnd else Alignment.CenterStart)
        ) {
            LandscapeAnnotationSideRail(
                onRightSide = landscapeEditorOnRight,
                activeTool = activeTool,
                activeColorArgb = activeColorArgb,
                activeStrokeWidth = activeStrokeWidth,
                activeOpacity = activeOpacity,
                showStrokeSliders = showStrokeSliders,
                canUndo = canUndo,
                canRedo = canRedo,
                isNotebook = document.category == DocumentCategory.NOTEBOOK.name,
                hasAnnotations = annotations.isNotEmpty(),
                autoCleanEnabled = autoCleanHandwritingEnabled,
                autoCleanLanguage = autoCleanLanguage,
                autoStraightHighlight = autoStraightHighlightEnabled,
                activePencilGrade = activePencilGrade,
                onSelectPencilGrade = { viewModel.setActivePencilGrade(it) },
                onLongPressTool = { openToolEditorPlate(it) },
                activeGradientId = activeGradientId,
                onSelectGradient = { viewModel.setActiveGradient(it) },
                rulerOverlayVisible = rulerOverlayVisible,
                onToggleRuler = { viewModel.toggleRulerOverlay() },
                onOpenGeometryBox = {
                    if (!rulerOverlayVisible) viewModel.toggleRulerOverlay()
                    showGeometryEditorDialog = true
                },
                onSelectTool = { tool -> handleToolButtonClick(tool) },
                onToggleAutoClean = { viewModel.toggleAutoCleanHandwriting() },
                onToggleAutoStraightHighlight = { viewModel.toggleAutoStraightHighlight() },
                onOpenProPadSheet = { showNotepadProSheet = true },
                onOpenPageLinesPicker = { showPageLinesPickerSheet = true },
                onOpenStampConfig = { showStampConfigDialog = true },
                onOpenSignaturePad = { showSignatureDialog = true },
                onSelectColor = { viewModel.setActiveColor(it) },
                onStrokeWidthChange = { viewModel.setActiveStrokeWidth(it) },
                onOpacityChange = { viewModel.setActiveOpacity(it) },
                onToggleStrokeSliders = { showStrokeSliders = !showStrokeSliders },
                onUndo = { viewModel.undoAnnotation() },
                onRedo = { viewModel.redoAnnotation() },
                onAddNotebookPage = { viewModel.addPageToActiveNotebook() },
                onFlatten = { showFlattenDialog = true },
                onSwapSides = { landscapeEditorOnRight = !landscapeEditorOnRight },
                hasActiveClipboard = activeClipboardItem != null,
                onPasteClipboard = { viewModel.pasteFromSystemClipboard(context) },
                onHideToolsKeepSelection = {
                    isEditorDockExpanded = false
                    showStrokeSliders = false
                }
            )
        }

        // Compact Landscape Active Tool Edge Tab when Tools Rail is hidden via 2nd swipe while a tool stays selected!
        AnimatedVisibility(
            visible = isLandscape && effectiveShowChrome && !isEditorDockExpanded && activeTool != AnnotationToolType.NONE,
            enter = fadeIn(tween(150)) + slideInHorizontally { if (landscapeEditorOnRight) it else -it },
            exit = fadeOut(tween(120)) + slideOutHorizontally { if (landscapeEditorOnRight) it else -it },
            modifier = Modifier
                .align(if (landscapeEditorOnRight) Alignment.CenterEnd else Alignment.CenterStart)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        if (landscapeEditorOnRight) WindowInsetsSides.End else WindowInsetsSides.Start
                    )
                )
        ) {
            FolioGlassySurface(
                shape = if (landscapeEditorOnRight) {
                    RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                } else {
                    RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
                },
                shadowElevation = 12.dp,
                accentHighlighted = true,
                modifier = Modifier
                    .clickable { isEditorDockExpanded = true }
                    .pointerInput(landscapeEditorOnRight) {
                        val thresholdPx = 18.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val startX = down.position.x
                            var handled = false
                            while (!handled) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = event.changes.firstOrNull() ?: break
                                if (!ch.pressed) break
                                val dx = ch.position.x - startX
                                val inwardDx = if (landscapeEditorOnRight) -dx else dx
                                if (inwardDx > thresholdPx) {
                                    handled = true
                                    ch.consume()
                                    isEditorDockExpanded = true
                                }
                            }
                        }
                    }
                    .testTag("landscape_collapsed_active_tool_tab")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (landscapeEditorOnRight) Icons.Default.KeyboardArrowLeft else Icons.Default.KeyboardArrowRight,
                        contentDescription = "Expand Tools",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (activeTool != AnnotationToolType.ERASER) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color(activeColorArgb))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                    Text(
                        text = activeTool.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // ==================== FLOATING TOP READER BAR (PORTRAIT ONLY) ====================
        AnimatedVisibility(
            visible = !isLandscape && effectiveShowChrome,
            enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.silkySpring()) { -it },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                val topIconSize = if (isLandscape) 36.dp else 44.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                        )
                        .padding(horizontal = 6.dp, vertical = if (isLandscape) 2.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { requestExitReader() },
                            modifier = Modifier.size(topIconSize).testTag("reader_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = document.title,
                                style = if (isLandscape) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${currentPageIndex + 1}/$totalPages • ${settings.defaultReadingLayout.shortName}" +
                                    if (isLandscape) {
                                        if (activeTool != AnnotationToolType.NONE) " • Edit"
                                        else if (settings.landscapeTwoPageSpread) " • 2P"
                                        else " • 1P"
                                    } else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Clean Minimalist Header Right: Split PDF, Edit Pencil & 3-dot Menu
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 2-PDF Split View Button
                        Surface(
                            onClick = { showSplitPdfPicker = true },
                            shape = CircleShape,
                            color = if (isSplitPdfMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            contentColor = if (isSplitPdfMode) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp).testTag("portrait_split_pdf_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.VerticalSplit,
                                    contentDescription = "Open 2 PDFs Side-by-Side",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Edit Pencil Button (Left of 3-dot!)
                        Surface(
                            onClick = {
                                isEditorDockExpanded = !isEditorDockExpanded
                                if (!isEditorDockExpanded) {
                                    viewModel.setActiveTool(AnnotationToolType.NONE)
                                } else if (activeTool == AnnotationToolType.NONE) {
                                    viewModel.setActiveTool(AnnotationToolType.PEN)
                                }
                            },
                            shape = CircleShape,
                            color = if (isEditorDockExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            contentColor = if (isEditorDockExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(38.dp).testTag("toggle_editor_dock_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isEditorDockExpanded) Icons.Default.Close else Icons.Default.Edit,
                                    contentDescription = "Edit & Annotate",
                                    tint = if (isEditorDockExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // 3-Dot More Menu (Contains Bookmark, Search, Contents, Display Settings & Pro Tools)
                        IconButton(
                            onClick = { showWpsToolsSheet = true },
                            modifier = Modifier.size(topIconSize).testTag("reader_more_tools_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More Menu & Tools", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // ==================== FLOATING BOTTOM STACK (EDITOR DOCK + SCRUBBER) ====================
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            // Cross-Page / Cross-Document Universal Paste & Clipboard Bar (Works in Full-Screen Lock Mode too!)
            AnimatedVisibility(
                visible = activeClipboardItem != null,
                enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(150)) +
                    slideInVertically(FolioMotion.snappyBouncySpring()) { it },
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.95f, animationSpec = tween(120)) +
                    slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                activeClipboardItem?.let { clipItem ->
                    FolioGlassySurface(
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 10.dp,
                        accentHighlighted = true,
                        modifier = Modifier.testTag("cross_page_paste_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(5.dp).size(15.dp)
                                )
                            }
                            Text(
                                text = clipItem.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(96.dp)
                            )
                            Surface(
                                onClick = {
                                    val rightIdx = if (!isSplitPdfMode && currentPageIndex + 1 < totalPages) currentPageIndex + 1 else -1
                                    viewModel.pasteClipboardItemOnPage(
                                        isDoubleSpread = effectiveDoubleSpread,
                                        rightPageIndex = rightIdx,
                                        targetPageOverride = resolvedPageIndex
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("paste_here_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Paste", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                            Surface(
                                onClick = { viewModel.toggleTapToPasteArmed() },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isTapToPasteArmed) Color(0xFF059669) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                contentColor = if (isTapToPasteArmed) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("tap_to_place_toggle_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (isTapToPasteArmed) "Tap…" else "Place",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (clipboardHistory.isNotEmpty()) {
                                Surface(
                                    onClick = { showClipboardHistorySheet = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("clipboard_history_button")
                                ) {
                                    Text(
                                        text = "Clips (${clipboardHistory.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.clearSystemClipboard(context, alsoClearAppClips = true) },
                                modifier = Modifier.size(28.dp).testTag("clear_system_clipboard_bar_button")
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "Clear Clipboard & System Clips",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.dismissActiveClipboard() },
                                modifier = Modifier.size(28.dp).testTag("dismiss_clipboard_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Clipboard", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Selected Annotation / PDF Region Copy, Snapshot & Rich Style Bar (Works in Full-Screen Lock Mode too!)
            val selectedAnn = remember(resolvedAnnotations, selectedAnnotationId) {
                resolvedAnnotations.firstOrNull { it.id == selectedAnnotationId }
            }
            val multiSelectedAnns = remember(resolvedAnnotations, multiSelectedIds, selectedAnn, resolvedPageIndex) {
                val matched = resolvedAnnotations.filter { it.pageIndex == resolvedPageIndex && it.id in multiSelectedIds }
                if (matched.isNotEmpty()) matched else listOfNotNull(selectedAnn)
            }
            val effectiveRegionForCopy = remember(selectedPdfRegionRect, multiSelectedAnns) {
                selectedPdfRegionRect ?: run {
                    val pts = multiSelectedAnns.flatMap { it.getPoints() }
                    if (pts.isEmpty()) null else {
                        val minX = (pts.minOf { it.x } - 0.025f).coerceIn(0f, 0.96f)
                        val maxX = (pts.maxOf { it.x } + 0.025f).coerceIn(minX + 0.03f, 1f)
                        val minY = (pts.minOf { it.y } - 0.025f).coerceIn(0f, 0.96f)
                        val maxY = (pts.maxOf { it.y } + 0.025f).coerceIn(minY + 0.03f, 1f)
                        RectF(minX, minY, maxX, maxY)
                    }
                }
            }
            val isSelectedRichText = selectedAnn != null && multiSelectedAnns.size <= 1 && (
                selectedAnn.toolType == AnnotationToolType.TEXT.name ||
                    selectedAnn.toolType == AnnotationToolType.TEXT_EDIT.name
                )
            val showSelectionActionBar = selectedAnn != null || multiSelectedAnns.isNotEmpty() || selectedPdfRegionRect != null
            val spreadRightPageIdx = if (!isSplitPdfMode && currentPageIndex + 1 < totalPages) currentPageIndex + 1 else -1
            AnimatedVisibility(
                visible = showSelectionActionBar,
                enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(150)) +
                    slideInVertically(FolioMotion.snappyBouncySpring()) { it },
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.95f, animationSpec = tween(120)) +
                    slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                FolioGlassySurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 12.dp,
                    accentHighlighted = true,
                    modifier = Modifier.testTag("pdf_selection_action_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // 1. Copy Text (from selected PDF area or selected Text/Note objects)
                        val hasCopyableTextSource = selectedPdfRegionRect != null ||
                            multiSelectedAnns.any {
                                it.toolType == AnnotationToolType.TEXT.name ||
                                    it.toolType == AnnotationToolType.TEXT_EDIT.name ||
                                    it.toolType == AnnotationToolType.STICKY_NOTE.name
                            }
                        if (hasCopyableTextSource) {
                            Surface(
                                onClick = {
                                    viewModel.copySelectedTextOrRegionText(
                                        context = context,
                                        rectNorm = selectedPdfRegionRect,
                                        selectedAnnotations = multiSelectedAnns,
                                        isDoubleSpread = effectiveDoubleSpread,
                                        rightPageIndex = spreadRightPageIdx
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("selection_copy_text_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Copy", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        // 2. Copy Selected Area as Crisp Image / Snapshot
                        effectiveRegionForCopy?.let { regionRect ->
                            Surface(
                                onClick = {
                                    viewModel.copyRegionAsImage(
                                        context = context,
                                        rectNorm = regionRect,
                                        isDoubleSpread = effectiveDoubleSpread,
                                        rightPageIndex = spreadRightPageIdx
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0EA5E9),
                                contentColor = Color.White,
                                modifier = Modifier.testTag("selection_copy_image_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Snap", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        // 3. Copy Selected Writing / Strokes / Shapes / Annotations
                        if (multiSelectedAnns.isNotEmpty()) {
                            Surface(
                                onClick = {
                                    viewModel.copySelectedAnnotationsToClipboard(
                                        selectedAnnotations = multiSelectedAnns,
                                        fallbackRectNorm = selectedPdfRegionRect
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF8B5CF6),
                                contentColor = Color.White,
                                modifier = Modifier.testTag("selection_copy_ink_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (multiSelectedAnns.size > 1) "Ink (${multiSelectedAnns.size})" else "Ink",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // 4. Quick Highlight Area when selecting raw PDF text area
                        if (selectedPdfRegionRect != null && multiSelectedAnns.isEmpty()) {
                            Surface(
                                onClick = {
                                    selectedPdfRegionRect?.let {
                                        viewModel.highlightPdfRegion(
                                            rectNorm = it,
                                            isDoubleSpread = effectiveDoubleSpread,
                                            rightPageIndex = spreadRightPageIdx
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFDE047),
                                contentColor = Color(0xFF1C1917),
                                modifier = Modifier.testTag("selection_highlight_region_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Glow", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        if (isSelectedRichText && selectedAnn != null) {
                            val selPayload = remember(selectedAnn.textContent, selectedAnn.toolType) {
                                if (TextEditPayload.isEncoded(selectedAnn.textContent) || selectedAnn.toolType == AnnotationToolType.TEXT_EDIT.name) {
                                    TextEditPayload.decode(selectedAnn.textContent)
                                } else {
                                    TextEditPayload(editedText = selectedAnn.textContent, bgColorArgb = 0)
                                }
                            }
                            Surface(
                                onClick = { openExistingTextAnnotationEditor(selectedAnn) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("selected_text_edit_words_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Words", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }

                            Surface(
                                onClick = { viewModel.toggleBoldSelectedText() },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selPayload.isBold) MaterialTheme.colorScheme.primaryContainer else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("selected_text_bold_button")
                            ) {
                                Icon(
                                    Icons.Default.FormatBold,
                                    contentDescription = "Bold",
                                    tint = if (selPayload.isBold) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.inverseOnSurface,
                                    modifier = Modifier.padding(5.dp).size(17.dp)
                                )
                            }

                            Surface(
                                onClick = { viewModel.toggleItalicSelectedText() },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selPayload.isItalic) MaterialTheme.colorScheme.primaryContainer else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("selected_text_italic_button")
                            ) {
                                Icon(
                                    Icons.Default.FormatItalic,
                                    contentDescription = "Italic",
                                    tint = if (selPayload.isItalic) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.inverseOnSurface,
                                    modifier = Modifier.padding(5.dp).size(17.dp)
                                )
                            }

                            Surface(
                                onClick = { viewModel.scaleSelectedAnnotation(0.88f) },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text("A-", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                            }
                            Surface(
                                onClick = { viewModel.scaleSelectedAnnotation(1.14f) },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text("A+", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                            }

                            listOf(0xFF111827.toInt(), 0xFF1D4ED8.toInt(), 0xFFDC2626.toInt(), 0xFF059669.toInt(), 0xFF7C3AED.toInt()).forEach { col ->
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(col))
                                        .border(
                                            width = if (selectedAnn.colorArgb == col) 2.2.dp else 1.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.setSelectedTextInkColor(col) }
                                )
                            }

                            listOf(0x00000000, 0xFFFDE047.toInt(), 0xFF86EFAC.toInt(), 0xFF93C5FD.toInt(), 0xFFF9A8D4.toInt()).forEach { hl ->
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (hl == 0) Color.Transparent else Color(hl))
                                        .border(
                                            width = if (selPayload.highlightColorArgb == hl) 2.dp else 1.dp,
                                            color = Color.White.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(5.dp)
                                        )
                                        .clickable { viewModel.setSelectedTextHighlightColor(hl) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hl == 0) {
                                        Text("×", style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        } else if (selectedAnn != null || multiSelectedAnns.isNotEmpty()) {
                            if (selectedAnn != null && multiSelectedAnns.size <= 1 &&
                                selectedAnn.toolType in setOf(
                                    AnnotationToolType.STICKY_NOTE.name,
                                    AnnotationToolType.STAMP.name,
                                    AnnotationToolType.SIGNATURE.name
                                )
                            ) {
                                Surface(
                                    onClick = {
                                        when (selectedAnn.toolType) {
                                            AnnotationToolType.STICKY_NOTE.name -> editingStickyNoteAnn = selectedAnn
                                            AnnotationToolType.STAMP.name -> editingStampAnn = selectedAnn
                                            AnnotationToolType.SIGNATURE.name -> editingSignatureAnn = selectedAnn
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("selection_edit_object_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            IconButton(onClick = { viewModel.scaleSelectedAnnotation(0.85f) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Shrink", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { viewModel.scaleSelectedAnnotation(1.18f) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Enlarge", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
                            }
                        }

                        if (multiSelectedAnns.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    multiSelectedAnns.forEach { viewModel.eraseAnnotation(it.id) }
                                    viewModel.clearPdfSelection()
                                },
                                modifier = Modifier.size(30.dp).testTag("selection_delete_button")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { viewModel.clearPdfSelection() },
                            modifier = Modifier.size(28.dp).testTag("selection_clear_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Selection", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Compact Active Tool Pull Pill when Tools section is hidden via 2nd swipe-down while a tool stays selected!
            AnimatedVisibility(
                visible = !isLandscape && !isEditorDockExpanded && activeTool != AnnotationToolType.NONE && effectiveShowChrome,
                enter = fadeIn(tween(150)) + slideInVertically { it },
                exit = fadeOut(tween(120)) + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 6.dp)
            ) {
                Surface(
                    onClick = { isEditorDockExpanded = true },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .pointerInput(Unit) {
                            val thresholdPx = 18.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val startY = down.position.y
                                var handled = false
                                while (!handled) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val dy = ch.position.y - startY
                                    if (dy < -thresholdPx) {
                                        handled = true
                                        ch.consume()
                                        isEditorDockExpanded = true
                                    }
                                }
                            }
                        }
                        .testTag("portrait_collapsed_active_tool_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Show Tools",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        if (activeTool != AnnotationToolType.ERASER) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeColorArgb))
                                    .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        }
                        Text(
                            text = activeTool.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Ultra-Clean Non-Wrapping Annotation & WPS Editor Dock (PORTRAIT ONLY — Landscape uses Side Rail!)
            AnimatedVisibility(
                visible = !isLandscape && isEditorDockExpanded && effectiveShowChrome,
                enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.silkySpring()) { it },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it }
            ) {
                AnnotationEditorDock(
                    activeTool = activeTool,
                    activeColorArgb = activeColorArgb,
                    activeGradientId = activeGradientId,
                    activeStrokeWidth = activeStrokeWidth,
                    activeOpacity = activeOpacity,
                    showStrokeSliders = showStrokeSliders,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    isNotebook = document.category == DocumentCategory.NOTEBOOK.name,
                    hasAnnotations = annotations.isNotEmpty(),
                    isLandscape = isLandscape,
                    autoCleanEnabled = autoCleanHandwritingEnabled,
                    autoCleanLanguage = autoCleanLanguage,
                    autoStraightHighlight = autoStraightHighlightEnabled,
                    rulerOverlayVisible = rulerOverlayVisible,
                    activePencilGrade = activePencilGrade,
                    onSelectPencilGrade = { viewModel.setActivePencilGrade(it) },
                    onLongPressTool = { openToolEditorPlate(it) },
                    onSelectTool = { tool -> handleToolButtonClick(tool) },
                    onToggleAutoClean = { viewModel.toggleAutoCleanHandwriting() },
                    onToggleAutoStraightHighlight = { viewModel.toggleAutoStraightHighlight() },
                    onToggleRuler = { viewModel.toggleRulerOverlay() },
                    onOpenGeometryBox = {
                        if (!rulerOverlayVisible) viewModel.toggleRulerOverlay()
                        showGeometryEditorDialog = true
                    },
                    onOpenProPadSheet = { showNotepadProSheet = true },
                    onOpenPageLinesPicker = { showPageLinesPickerSheet = true },
                    onOpenStampConfig = { showStampConfigDialog = true },
                    onOpenSignaturePad = { showSignatureDialog = true },
                    onSelectColor = { viewModel.setActiveColor(it) },
                    onSelectGradient = { viewModel.setActiveGradient(it) },
                    onStrokeWidthChange = { viewModel.setActiveStrokeWidth(it) },
                    onOpacityChange = { viewModel.setActiveOpacity(it) },
                    onToggleStrokeSliders = { showStrokeSliders = !showStrokeSliders },
                    onUndo = { viewModel.undoAnnotation() },
                    onRedo = { viewModel.redoAnnotation() },
                    onAddNotebookPage = { viewModel.addPageToActiveNotebook() },
                    onPasteClipboard = { viewModel.pasteFromSystemClipboard(context) },
                    hasActiveClipboard = activeClipboardItem != null,
                    onFlatten = { showFlattenDialog = true },
                    onHideToolsKeepSelection = {
                        isEditorDockExpanded = false
                        showStrokeSliders = false
                    }
                )
            }

            // Sleek Classic-Modern Editorial Bottom Reader Utility Bar (PORTRAIT ONLY)
            AnimatedVisibility(
                visible = !isLandscape && effectiveShowChrome,
                enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.silkySpring()) { it },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it }
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(isEditorDockExpanded, activeTool) {
                            val thresholdPx = 22.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val startX = down.position.x
                                val startY = down.position.y
                                var handled = false
                                while (!handled) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val dx = ch.position.x - startX
                                    val dy = ch.position.y - startY
                                    // Swipe up on bottom bar restores Tools dock
                                    if (!isEditorDockExpanded && dy < -thresholdPx && abs(dy) > abs(dx) * 1.2f) {
                                        handled = true
                                        ch.consume()
                                        isEditorDockExpanded = true
                                    }
                                }
                            }
                        }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                                )
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Classic Digital Page Counter Capsule
                            Surface(
                                onClick = { showGoToPageDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("go_to_page_pill")
                            ) {
                                Text(
                                    text = "${currentPageIndex + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }

                            // Unified Digital Zoom Capsule ( - | 100% | + )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.border(
                                    width = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val nextZ = (zoomScale - 0.35f).coerceAtLeast(1f)
                                            zoomScale = nextZ
                                            if (nextZ <= 1.02f) panOffset = Offset.Zero
                                        },
                                        enabled = zoomScale > 1.02f,
                                        modifier = Modifier.size(30.dp).testTag("zoom_out_button")
                                    ) {
                                        Icon(
                                            Icons.Default.ZoomOut,
                                            contentDescription = "Zoom out",
                                            tint = if (zoomScale > 1.02f) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Surface(
                                        onClick = {
                                            zoomScale = if (zoomScale > 1.15f) 1f else 2.2f
                                            panOffset = Offset.Zero
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (zoomScale > 1.05f) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        contentColor = if (zoomScale > 1.05f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("zoom_reset_pill")
                                    ) {
                                        Text(
                                            text = "${(zoomScale * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            zoomScale = (zoomScale + 0.5f).coerceAtMost(5.0f)
                                        },
                                        modifier = Modifier.size(30.dp).testTag("zoom_in_button")
                                    ) {
                                        Icon(
                                            Icons.Default.ZoomIn,
                                            contentDescription = "Zoom in",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            // Right Action Cluster: Rotate + Clean Single Save Pill
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        val mode = viewModel.cycleOrientationLock()
                                        val act = context as? Activity
                                        act?.requestedOrientation = when (mode) {
                                            1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        }
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(34.dp).testTag("orientation_lock_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.ScreenRotation,
                                            contentDescription = "Rotate screen",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { if (annotations.isNotEmpty()) showFlattenDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (annotations.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    contentColor = if (annotations.isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.testTag("bottom_save_copy_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Save",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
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

    // ==================== MODALS & DIALOGS ====================

    // 1. Pro In-Place Bangla & English PDF Text Line / Word Editor Dialog
    pendingTextLineEdit?.let { editReq ->
        InPlaceTextEditDialog(
            initial = editReq,
            onSave = { result ->
                val boundsPoints = listOf(
                    NormalizedPoint(editReq.leftNorm, editReq.topNorm),
                    NormalizedPoint(editReq.rightNorm, editReq.bottomNorm)
                )
                val existingId = result.existingAnnotationId
                val existingAnn = if (existingId != null) {
                    (annotations + secondaryAnnotations).firstOrNull { it.id == existingId }
                } else null

                if (existingAnn != null) {
                    viewModel.updateAnnotation(
                        existingAnn.copy(
                            colorArgb = result.inkColorArgb,
                            strokeWidth = result.fontSizePt,
                            textContent = result.payload.encode()
                        )
                    )
                    viewModel.showBanner("Updated PDF text patch")
                } else {
                    viewModel.commitAnnotation(
                        AnnotationEntity(
                            documentId = resolvedDocument.id,
                            pageIndex = editReq.targetPageIndex ?: resolvedPageIndex,
                            toolType = AnnotationToolType.TEXT_EDIT.name,
                            colorArgb = result.inkColorArgb,
                            strokeWidth = result.fontSizePt,
                            opacity = 1.0f,
                            pointsEncoded = NormalizedPoint.encodeList(boundsPoints),
                            textContent = result.payload.encode(),
                            scaleFactor = 1.0f
                        )
                    )
                    viewModel.showBanner("Applied Bangla/English PDF text edit")
                }
                pendingTextLineEdit = null
            },
            onDeleteExisting = { annId ->
                viewModel.eraseAnnotation(annId)
                viewModel.showBanner("Removed text edit patch")
                pendingTextLineEdit = null
            },
            onDismiss = { pendingTextLineEdit = null }
        )
    }

    // 2. Pick Any Page Line (Bangla / English) Sheet
    if (showPageLinesPickerSheet) {
        PageTextLinesPickerSheet(
            lines = positionedTextLines,
            onSelectLine = { line -> openTextLineEditor(line) },
            onDismiss = { showPageLinesPickerSheet = false }
        )
    }

    // 3. WPS Rubber Stamp + Custom Uploaded Transparent Stamp Studio Dialog
    if (showStampConfigDialog) {
        StampPickerDialog(
            initialStyle = activeStampStyle,
            initialLabel = activeStampLabel,
            initialIncludeDate = activeStampIncludeDate,
            initialFrameShape = activeStampFrameShape,
            initialColorArgb = activeStampCustomColorArgb ?: activeStampStyle.defaultColorArgb,
            customStampFiles = customStampFiles,
            activeCustomStampPath = activeCustomStampImagePath,
            onApplyStampConfig = { style, label, includeDate, frameShape, colorArgb ->
                viewModel.updateActiveStampConfig(style, label, includeDate, frameShape, colorArgb)
                viewModel.setActiveColor(colorArgb)
                viewModel.setActiveTool(AnnotationToolType.STAMP)
                viewModel.showBanner("Tap anywhere on page to stamp '${label.ifBlank { style.defaultText }}'")
            },
            onSelectCustomStamp = { path ->
                viewModel.selectCustomImageStamp(path)
            },
            onSaveCustomStamp = { file, label ->
                viewModel.onCustomStampImageSaved(file, label)
            },
            onDeleteCustomStamp = { file ->
                viewModel.deleteCustomStampImage(file)
            },
            onDismiss = { showStampConfigDialog = false }
        )
    }

    // 4. Handwritten Signature Pad & Uploaded Transparent Signature Studio Dialog
    if (showSignatureDialog) {
        SignaturePadAndLibraryDialog(
            savedSignatures = savedSignatures,
            activeSignatureId = activeSignatureId,
            onSelectSignature = { sigId ->
                viewModel.selectActiveSignature(sigId)
                viewModel.showBanner("Tap anywhere on page to place signature")
            },
            onSaveNewSignature = { label, strokes, colorArgb ->
                viewModel.saveNewHandwrittenSignature(label, strokes, colorArgb)
            },
            onSaveUploadedImageSignature = { label, file ->
                viewModel.saveUploadedImageSignature(label, file)
            },
            onDeleteSignature = { viewModel.deleteSavedSignature(it) },
            onDismiss = { showSignatureDialog = false }
        )
    }

    // 5. Exit Save Annotated Copy Dialog (Save Copy / Overwrite / Keep Draft / Discard All Changes!)
    if (showExitSaveCopyDialog) {
        SaveAnnotatedCopyOnExitDialog(
            documentTitle = document.title,
            annotationCount = annotations.size,
            onSaveAsNewCopy = { copyTitle ->
                showExitSaveCopyDialog = false
                viewModel.saveAnnotatedCopyAndExit(overwriteOriginal = false, customCopyTitle = copyTitle)
            },
            onOverwriteOriginal = {
                showExitSaveCopyDialog = false
                viewModel.saveAnnotatedCopyAndExit(overwriteOriginal = true)
            },
            onKeepDraftAndExit = {
                showExitSaveCopyDialog = false
                viewModel.keepDraftAndExitReader()
            },
            onDiscardChangesAndExit = {
                showExitSaveCopyDialog = false
                viewModel.discardSessionChangesAndExit()
            },
            onStayInReader = { showExitSaveCopyDialog = false }
        )
    }

    // 6. WPS / Google Drive Pro Tools & Moved Header Actions Menu (3-Dot)
    if (showWpsToolsSheet) {
        WpsDriveToolsSheet(
            settings = settings,
            autoScrollActive = autoScrollActive,
            isBookmarked = isCurrentPageBookmarked,
            onToggleBookmark = { viewModel.toggleBookmarkOnCurrentPage() },
            onOpenSearch = { showInPdfSearchSheet = true },
            onOpenTocBookmarks = { showTocBookmarksSheet = true },
            onOpenDisplaySettings = { showReadingDisplaySheet = true },
            onToggleAutoScroll = {
                autoScrollActive = !autoScrollActive
                if (autoScrollActive && settings.defaultReadingLayout != ReadingLayoutMode.CONTINUOUS_VERTICAL) {
                    viewModel.updateReadingLayout(ReadingLayoutMode.CONTINUOUS_VERTICAL)
                }
                viewModel.showBanner(if (autoScrollActive) "Smooth Auto-Scroll ON" else "Auto-Scroll Stopped")
            },
            onToggleLandscapeSpread = { viewModel.updateLandscapeTwoPageSpread(it) },
            onSelectRenderQuality = { viewModel.updatePdfRenderQuality(it) },
            onSelectRefreshRate = { viewModel.updateRefreshRateMode(it) },
            onToggleMasterSound = { viewModel.updateMasterSound(it) },
            onExportPagePng = { viewModel.exportCurrentPageAsPng() },
            onOpenReflowView = { showReflowReaderSheet = true },
            onPasteFromClipboard = { viewModel.pasteFromSystemClipboard(context) },
            onClearSystemClipboard = { viewModel.clearSystemClipboard(context, alsoClearAppClips = true) },
            isSplitPdfMode = isSplitPdfMode,
            onToggleSplitPdf = { showSplitPdfPicker = true },
            onOpenPdfStudio = { viewModel.navigateToScreen(AppScreen.PDF_MANAGEMENT_STUDIO) },
            onPrint = { viewModel.printDocument(context, document) },
            onShare = { viewModel.shareDocument(document) },
            onShowDocInfo = { showDocInfoDialog = true },
            onDismiss = { showWpsToolsSheet = false }
        )
    }

    // 6B. Multi-Item Clipboard History & System Clipboard Cleaner Sheet
    if (showClipboardHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showClipboardHistorySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Clipboard (${clipboardHistory.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                showClipboardHistorySheet = false
                                viewModel.pasteFromSystemClipboard(context)
                            }
                        ) {
                            Text("Paste Sys", maxLines = 1, softWrap = false)
                        }
                        TextButton(
                            onClick = {
                                viewModel.clearSystemClipboard(context, alsoClearAppClips = true)
                                showClipboardHistorySheet = false
                            },
                            modifier = Modifier.testTag("clear_system_clipboard_button")
                        ) {
                            Text(
                                text = "Clear All",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (clipboardHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved clips. Use Grab to copy text, snapshots, or ink.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val listCap = (maxHeight * 0.42f).coerceIn(130.dp, 280.dp)
                        LazyColumn(
                            modifier = Modifier.heightIn(max = listCap),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        items(clipboardHistory, key = { it.id }) { clipItem ->
                            val isCurrent = activeClipboardItem?.id == clipItem.id
                            val kindLabel = when (clipItem) {
                                is FolioClipboardItem.ImageSnippetClip -> "HD Snap"
                                is FolioClipboardItem.AnnotationsClip -> "${clipItem.annotations.size} Ink"
                                is FolioClipboardItem.TextClip -> "Text"
                            }
                            Surface(
                                onClick = {
                                    viewModel.selectClipboardItem(clipItem)
                                    showClipboardHistorySheet = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = clipItem.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = kindLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val isLandscapeCfg = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                        val sheetDoubleSpread = !isSplitPdfMode &&
                                            isLandscapeCfg &&
                                            settings.landscapeTwoPageSpread &&
                                            settings.defaultReadingLayout != ReadingLayoutMode.CONTINUOUS_VERTICAL &&
                                            settings.defaultReadingLayout != ReadingLayoutMode.SINGLE_VERTICAL
                                        TextButton(
                                            onClick = {
                                                val rightIdx = if (sheetDoubleSpread && currentPageIndex + 1 < totalPages) currentPageIndex + 1 else -1
                                                viewModel.pasteClipboardItemOnPage(
                                                    overrideItem = clipItem,
                                                    isDoubleSpread = sheetDoubleSpread,
                                                    rightPageIndex = rightIdx,
                                                    targetPageOverride = resolvedPageIndex
                                                )
                                                showClipboardHistorySheet = false
                                            }
                                        ) {
                                            Text("Paste", maxLines = 1, softWrap = false)
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteClipboardItem(clipItem.id) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .testTag("delete_clip_${clipItem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete clip",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // 6C. Universal Tool Editor Bottom Plate (Long-press tray button or Portrait middle Editor button)
    if (showToolEditorSheet) {
        ToolEditorBottomPlate(
            activeTool = activeTool,
            activeColorArgb = activeColorArgb,
            activeGradientId = activeGradientId,
            activeStrokeWidth = activeStrokeWidth,
            activeOpacity = activeOpacity,
            activePencilGrade = activePencilGrade,
            autoStraightHighlight = autoStraightHighlightEnabled,
            paletteColors = PRO_ANNOTATION_PALETTE,
            onSelectColor = { viewModel.setActiveColor(it) },
            onSelectGradient = { viewModel.setActiveGradient(it) },
            onStrokeWidthChange = { viewModel.setActiveStrokeWidth(it) },
            onOpacityChange = { viewModel.setActiveOpacity(it) },
            onSelectPencilGrade = { viewModel.setActivePencilGrade(it) },
            onToggleAutoStraightHighlight = { viewModel.toggleAutoStraightHighlight() },
            onOpenProPadSheet = { showNotepadProSheet = true },
            onDismiss = { showToolEditorSheet = false }
        )
    }

    // 7. Clean Reflow Text Reader Sheet
    if (showReflowReaderSheet) {
        CleanReflowTextReaderSheet(
            pageIndex = currentPageIndex,
            pageText = selectablePageText,
            onCopyAll = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("PDF Text", selectablePageText))
                viewModel.showBanner("Copied page ${currentPageIndex + 1} text")
            },
            onDismiss = { showReflowReaderSheet = false }
        )
    }

    // 8. Text Box / Sticky Note Insert Modal Plate (with full Sticky Color, Shape & Logic-Gate Wire Binding!)
    pendingTextOrStickyInsert?.let { (toolType, point, targetPage) ->
        val targetDocId = if (isSplitPdfMode && activeSplitPane == SplitPdfPane.SECONDARY && secondaryDocument != null) {
            secondaryDocument!!.id
        } else {
            document.id
        }
        val bindableLinesForTarget = when {
            isSplitPdfMode && activeSplitPane == SplitPdfPane.SECONDARY && secondaryDocument != null -> secondaryPositionedTextLines
            targetPage == currentPageIndex + 1 -> rightPositionedTextLines
            else -> positionedTextLines
        }
        if (toolType == AnnotationToolType.STICKY_NOTE) {
            StickyNoteEditorDialog(
                initialPayload = StickyNotePayload(
                    text = "",
                    bgColorArgb = 0xFFFEF08A.toInt(),
                    textColorArgb = 0xFF1C1917.toInt(),
                    shape = StickyNoteShape.FOLDED
                ),
                initialScale = 1.0f,
                initialOpacity = 0.96f,
                isEditingExisting = false,
                pageIndexLabel = targetPage + 1,
                bindableLines = bindableLinesForTarget,
                onSave = { payload, scaleFactor, opacity ->
                    viewModel.commitAnnotation(
                        AnnotationEntity(
                            documentId = targetDocId,
                            pageIndex = targetPage,
                            toolType = AnnotationToolType.STICKY_NOTE.name,
                            colorArgb = payload.bgColorArgb,
                            strokeWidth = activeStrokeWidth,
                            opacity = opacity,
                            pointsEncoded = NormalizedPoint.encodeList(listOf(point)),
                            textContent = payload.encode(),
                            scaleFactor = scaleFactor
                        )
                    )
                    viewModel.soundEngine.triggerHaptic(12L, 70)
                    pendingTextOrStickyInsert = null
                },
                onDismiss = { pendingTextOrStickyInsert = null }
            )
        } else {
            var textInput by remember { mutableStateOf("") }
            FolioBottomModalPlate(
                onDismissRequest = { pendingTextOrStickyInsert = null },
                title = "Insert Text Box",
                subtitle = "Page ${targetPage + 1} · Place onto canvas",
                icon = Icons.Default.TextFields,
                scrollable = false,
                footer = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pendingTextOrStickyInsert = null },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancel", maxLines = 1, softWrap = false) }
                        Button(
                            onClick = {
                                if (textInput.isNotBlank()) {
                                    viewModel.commitAnnotation(
                                        AnnotationEntity(
                                            documentId = targetDocId,
                                            pageIndex = targetPage,
                                            toolType = toolType.name,
                                            colorArgb = activeColorArgb,
                                            strokeWidth = activeStrokeWidth,
                                            opacity = activeOpacity,
                                            pointsEncoded = NormalizedPoint.encodeList(listOf(point)),
                                            textContent = textInput.trim(),
                                            scaleFactor = 1.0f
                                        )
                                    )
                                }
                                pendingTextOrStickyInsert = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.3f).testTag("annotation_text_confirm")
                        ) { Text("Place", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
                    }
                }
            ) {
                FolioPlateSectionCard {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Write text box content…") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("annotation_text_input")
                    )
                }
            }
        }
    }

    // 8B. Post-Placement Sticky Note Editor
    editingStickyNoteAnn?.let { stickyAnn ->
        val decodedPayload = remember(stickyAnn.id, stickyAnn.textContent, stickyAnn.colorArgb) {
            StickyNotePayload.decode(stickyAnn.textContent, stickyAnn.colorArgb)
        }
        val bindableLinesForSticky = when {
            isSplitPdfMode && stickyAnn.documentId == secondaryDocument?.id -> secondaryPositionedTextLines
            stickyAnn.pageIndex == currentPageIndex + 1 -> rightPositionedTextLines
            else -> positionedTextLines
        }
        StickyNoteEditorDialog(
            initialPayload = decodedPayload,
            initialScale = stickyAnn.scaleFactor,
            initialOpacity = stickyAnn.opacity,
            isEditingExisting = true,
            pageIndexLabel = stickyAnn.pageIndex + 1,
            bindableLines = bindableLinesForSticky,
            onSave = { updatedPayload, scaleFactor, opacity ->
                viewModel.updateAnnotation(
                    stickyAnn.copy(
                        colorArgb = updatedPayload.bgColorArgb,
                        opacity = opacity,
                        scaleFactor = scaleFactor,
                        textContent = updatedPayload.encode()
                    )
                )
                viewModel.showBanner("Updated sticky note")
                editingStickyNoteAnn = null
            },
            onDeleteExisting = {
                viewModel.eraseAnnotation(stickyAnn.id)
                viewModel.clearPdfSelection()
                editingStickyNoteAnn = null
            },
            onDismiss = { editingStickyNoteAnn = null }
        )
    }

    // 8C. Post-Placement Stamp Editor
    editingStampAnn?.let { stampAnn ->
        StampEditorDialog(
            annotation = stampAnn,
            onSave = { updated ->
                viewModel.updateAnnotation(updated)
                viewModel.showBanner("Updated stamp")
                editingStampAnn = null
            },
            onDelete = {
                viewModel.eraseAnnotation(stampAnn.id)
                viewModel.clearPdfSelection()
                editingStampAnn = null
            },
            onDismiss = { editingStampAnn = null }
        )
    }

    // 8D. Post-Placement Signature Editor
    editingSignatureAnn?.let { sigAnn ->
        SignatureEditorDialog(
            annotation = sigAnn,
            onSave = { updated ->
                viewModel.updateAnnotation(updated)
                viewModel.showBanner("Updated signature")
                editingSignatureAnn = null
            },
            onDelete = {
                viewModel.eraseAnnotation(sigAnn.id)
                viewModel.clearPdfSelection()
                editingSignatureAnn = null
            },
            onDismiss = { editingSignatureAnn = null }
        )
    }

    // 9. Table of Contents & Bookmarks Sheet
    if (showTocBookmarksSheet) {
        TocAndBookmarksSheet(
            tocItems = tocItems,
            bookmarks = bookmarks,
            totalPages = totalPages,
            currentPageIndex = currentPageIndex,
            onJumpToPage = { page ->
                viewModel.setCurrentPage(page, playSound = true)
                showTocBookmarksSheet = false
            },
            onDeleteBookmark = { viewModel.deleteBookmark(it) },
            onDismiss = { showTocBookmarksSheet = false }
        )
    }

    // 10. Search Inside PDF Sheet
    if (showInPdfSearchSheet) {
        InPdfSearchSheet(
            searchResults = searchResults,
            onSearch = { q -> viewModel.performInPdfSearch(q) },
            onJumpToPage = { page ->
                viewModel.setCurrentPage(page, playSound = true)
                showInPdfSearchSheet = false
            },
            onDismiss = { showInPdfSearchSheet = false }
        )
    }

    // 11. Reading Mode, Landscape 1P/2P, Quality, Filter, Brightness & Sound Settings Sheet
    if (showReadingDisplaySheet) {
        ReadingDisplaySettingsSheet(
            settings = settings,
            onSelectLayout = { viewModel.updateReadingLayout(it) },
            onToggleLandscapeSpread = { viewModel.updateLandscapeTwoPageSpread(it) },
            onSelectRenderQuality = { viewModel.updatePdfRenderQuality(it) },
            onSelectRefreshRate = { viewModel.updateRefreshRateMode(it) },
            onSelectFilter = { viewModel.updateReaderFilter(it) },
            onBrightnessChange = { viewModel.updateBrightness(it) },
            onToggleMasterSound = { viewModel.updateMasterSound(it) },
            onUpdatePageTurnSound = { enabled, vol -> viewModel.updatePageTurnSound(enabled, vol) },
            onTogglePalmRejection = { viewModel.updateStylusPalmRejection(it) },
            onDismiss = { showReadingDisplaySheet = false }
        )
    }

    // 12. Go To Page Bottom Modal Plate (operates on focused Split Pane when Dual-PDF Split is active)
    if (showGoToPageDialog) {
        var pageInput by remember { mutableStateOf("${resolvedPageIndex + 1}") }
        FolioBottomModalPlate(
            onDismissRequest = { showGoToPageDialog = false },
            title = "Jump to Page",
            subtitle = "Pages 1 to $resolvedTotalPages",
            icon = Icons.Default.AutoStories,
            scrollable = false,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showGoToPageDialog = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Cancel", maxLines = 1, softWrap = false) }
                    Button(
                        onClick = {
                            val target = (pageInput.toIntOrNull() ?: 1).coerceIn(1, resolvedTotalPages) - 1
                            if (focusedIsSecondary) {
                                viewModel.setSecondaryPage(target, playSound = true)
                            } else {
                                viewModel.setCurrentPage(target, playSound = true)
                            }
                            showGoToPageDialog = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f)
                    ) { Text("Go to Page", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
                }
            }
        ) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                    singleLine = true,
                    label = { Text("Page Number (1–$resolvedTotalPages)") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // 12B. Dual-PDF Side-by-Side Picker Modal Plate
    if (showSplitPdfPicker) {
        SplitPdfPickerDialog(
            allDocuments = allDocuments,
            primaryDocumentId = document.id,
            secondaryDocumentId = secondaryDocument?.id,
            onSelectDocument = { chosenDoc ->
                viewModel.openSecondaryDocumentForSplit(chosenDoc.id)
            },
            onDismiss = { showSplitPdfPicker = false }
        )
    }

    // 13. Document Metadata Info Bottom Modal Plate
    if (showDocInfoDialog) {
        FolioBottomModalPlate(
            onDismissRequest = { showDocInfoDialog = false },
            title = "Document Properties",
            subtitle = document.folderName,
            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
            footer = {
                Button(
                    onClick = { showDocInfoDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Close", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
            }
        ) {
            FolioPlateSectionCard {
                val rows = listOf(
                    "Title" to (metadataInfo?.title ?: document.title),
                    "Author" to (metadataInfo?.author ?: "Unknown"),
                    "Pages" to "$totalPages",
                    "Size" to FolioViewModel.formatBytes(document.fileSizeBytes),
                    "Folder" to document.folderName,
                    "Encryption" to if (document.isPasswordProtected) "Yes (128-bit)" else "None"
                )
                rows.forEachIndexed { idx, (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }

    // 14. Save / Flatten Annotations Copy Bottom Modal Plate
    if (showFlattenDialog) {
        var copyName by remember(document.title) { mutableStateOf("${document.title} (Annotated)") }
        FolioBottomModalPlate(
            onDismissRequest = { showFlattenDialog = false },
            title = "Save Annotated PDF",
            subtitle = "Choose whether to export a copy or overwrite",
            icon = Icons.Default.Save,
            scrollable = false,
            footer = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            viewModel.flattenCurrentDocumentAnnotations(overwriteOriginal = false, customCopyTitle = copyName)
                            showFlattenDialog = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save as Copy", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.flattenCurrentDocumentAnnotations(overwriteOriginal = true)
                                showFlattenDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Overwrite", maxLines = 1, softWrap = false) }
                        OutlinedButton(
                            onClick = { showFlattenDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancel", maxLines = 1, softWrap = false) }
                    }
                }
            }
        ) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = copyName,
                    onValueChange = { copyName = it },
                    label = { Text("New PDF Copy Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // 15. Pro Notepad Studio Sheet (Auto-Clean BN+EN, Apple iPad Math Notes / Shape Snap / Ruler / Checklist, Samsung Align Ink / Voice-to-Text)
    if (showNotepadProSheet) {
        NotepadProToolsSheet(
            autoCleanEnabled = autoCleanHandwritingEnabled,
            autoCleanLanguage = autoCleanLanguage,
            autoCleanStatusText = autoCleanStatusText,
            isAutoCleanDownloading = isAutoCleanDownloading,
            autoStraightHighlight = autoStraightHighlightEnabled,
            autoShapeSnap = autoShapeSnapEnabled,
            rulerOverlayVisible = rulerOverlayVisible,
            rulerAngleDeg = rulerAngleDeg,
            geometryShape = geometryShape,
            rulerUnit = rulerUnit,
            laserPointerEnabled = laserPointerEnabled,
            isNotebook = document.category == DocumentCategory.NOTEBOOK.name,
            onToggleAutoClean = { viewModel.toggleAutoCleanHandwriting() },
            onSelectAutoCleanLanguage = { viewModel.setAutoCleanLanguage(it) },
            onToggleAutoStraightHighlight = { viewModel.toggleAutoStraightHighlight() },
            onToggleAutoShapeSnap = { viewModel.toggleAutoShapeSnap() },
            onToggleRuler = { viewModel.toggleRulerOverlay() },
            onSelectRulerAngle = { viewModel.setRulerAngle(it) },
            onOpenGeometryEditor = { showGeometryEditorDialog = true },
            onToggleLaserPointer = { viewModel.toggleLaserPointer() },
            onAlignHandwritingSamsung = { viewModel.alignCurrentPageHandwriting() },
            onInsertMathNotesResult = { solved -> viewModel.insertCleanTypedNoteBlock(solved, isChecklist = false) },
            onInsertChecklistBlock = { itemsText -> viewModel.insertCleanTypedNoteBlock(itemsText, isChecklist = true) },
            onLaunchVoiceDictation = { launchVoiceDictation() },
            onAddNotebookPage = { viewModel.addPageToActiveNotebook() },
            onDismiss = { showNotepadProSheet = false }
        )
    }

    // 16. Interactive 3D Geometry Box & Calibrated Ruler Editor (opened via touch & hold on Ruler/Protractor/Triangles/Compass)
    if (showGeometryEditorDialog) {
        GeometryBoxEditorDialog(
            activeShape = geometryShape,
            activeUnit = rulerUnit,
            transparency = rulerTransparency,
            scale = rulerScale,
            angleDeg = rulerAngleDeg,
            onSelectShape = { viewModel.setGeometryShape(it) },
            onSelectUnit = { viewModel.setRulerUnit(it) },
            onTransparencyChange = { viewModel.setRulerTransparency(it) },
            onScaleChange = { viewModel.setRulerScale(it) },
            onAngleChange = { viewModel.setRulerAngle(it) },
            onResetTransform = { viewModel.resetGeometryTransform() },
            onHideTool = {
                if (rulerOverlayVisible) viewModel.toggleRulerOverlay()
            },
            onDismiss = { showGeometryEditorDialog = false }
        )
    }
}

@Composable
private fun ContinuousVerticalReader(
    filePath: String,
    totalPages: Int,
    currentPageIndex: Int,
    annotations: List<AnnotationEntity>,
    colorFilterMode: ReaderColorFilterMode,
    renderWidthPx: Int,
    zoomScale: Float,
    autoScrollActive: Boolean,
    onZoomChange: (Float) -> Unit,
    pdfEngine: PdfEngine,
    onVisiblePageChanged: (Int) -> Unit,
    onTapStage: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val boostRefreshRate by rememberUpdatedState(LocalRefreshRateBooster.current)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnTapStage by rememberUpdatedState(onTapStage)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPageIndex)
    val scaleAnim = remember { Animatable(zoomScale.coerceIn(1f, 4.5f)) }
    val panXAnim = remember { Animatable(0f) }
    var lastInternalSyncScale by remember { mutableFloatStateOf(zoomScale.coerceIn(1f, 4.5f)) }
    var isPinchingNow by remember { mutableStateOf(false) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSingleTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(listState.firstVisibleItemIndex) {
        onVisiblePageChanged(listState.firstVisibleItemIndex)
    }

    // Pulse adaptive 120Hz/90Hz refresh rate smoothly whenever the user scrolls!
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            boostRefreshRate()
        }
    }

    // Smoothly spring-animate when user taps Zoom +, -, or % Reset pill
    LaunchedEffect(zoomScale) {
        if (!isPinchingNow && abs(zoomScale - lastInternalSyncScale) > 0.015f) {
            boostRefreshRate()
            val target = zoomScale.coerceIn(1f, 4.5f)
            val butterSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 320f)
            launch { scaleAnim.animateTo(target, butterSpring) }
            if (target <= 1.02f) {
                launch { panXAnim.animateTo(0f, butterSpring) }
            }
            lastInternalSyncScale = target
        }
    }

    // Ultra-smooth 60/120fps Auto-Scroll loop when activated
    LaunchedEffect(autoScrollActive) {
        while (autoScrollActive) {
            boostRefreshRate()
            listState.scrollBy(2.2f)
            delay(16L)
        }
    }

    // Google Drive-style Vertical Reader: layout-scaled cards inside BoxWithConstraints so zoomed pages NEVER overlap!
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(
                if (colorFilterMode == ReaderColorFilterMode.NORMAL) Color(0xFF1F2227)
                else Color.Transparent
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var pinching = false
                    var rawScale = scaleAnim.value
                    var rawPanX = panXAnim.value
                    var maxMove = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (pinching) event.changes.forEach { it.consume() }
                            break
                        }

                        if (pressed.size >= 2) {
                            if (!pinching) {
                                pinching = true
                                isPinchingNow = true
                                rawScale = scaleAnim.value
                                rawPanX = panXAnim.value
                            }
                            boostRefreshRate()
                            val zoomDelta = event.calculateZoom()
                            val panDelta = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)

                            val prevVisual = scaleAnim.value.coerceAtLeast(0.5f)
                            rawScale = (rawScale * zoomDelta).coerceIn(0.45f, 7.0f)
                            val visualScale = when {
                                rawScale < 1.0f -> 1.0f - rubberBandResistance(1.0f - rawScale, 0.24f)
                                rawScale > 4.5f -> 4.5f + rubberBandResistance(rawScale - 4.5f, 0.78f)
                                else -> rawScale
                            }

                            val cx = size.width * 0.5f
                            val relCx = centroid.x - cx
                            val ratio = visualScale / prevVisual
                            rawPanX = relCx - (relCx - rawPanX) * ratio + panDelta.x

                            val maxPanX = (size.width * (visualScale - 1f) * 0.52f).coerceAtLeast(0f)
                            val visualPanX = when {
                                rawPanX > maxPanX -> maxPanX + rubberBandResistance(rawPanX - maxPanX, size.width * 0.20f)
                                rawPanX < -maxPanX -> -maxPanX - rubberBandResistance(-maxPanX - rawPanX, size.width * 0.20f)
                                else -> rawPanX
                            }

                            scope.launch {
                                scaleAnim.snapTo(visualScale)
                                panXAnim.snapTo(visualPanX)
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val ch = pressed.first()
                            maxMove = kotlin.math.max(maxMove, hypot(ch.position.x - startPos.x, ch.position.y - startPos.y))
                            if (pinching) {
                                ch.consume()
                            } else if (scaleAnim.value > 1.03f) {
                                val dx = ch.position.x - ch.previousPosition.x
                                val dy = ch.position.y - ch.previousPosition.y
                                if (abs(dx) > abs(dy) * 1.15f && abs(dx) > 1.5f) {
                                    boostRefreshRate()
                                    rawPanX += dx
                                    val maxPanX = (size.width * (scaleAnim.value - 1f) * 0.52f).coerceAtLeast(0f)
                                    val visualPanX = when {
                                        rawPanX > maxPanX -> maxPanX + rubberBandResistance(rawPanX - maxPanX, size.width * 0.18f)
                                        rawPanX < -maxPanX -> -maxPanX - rubberBandResistance(-maxPanX - rawPanX, size.width * 0.18f)
                                        else -> rawPanX
                                    }
                                    scope.launch { panXAnim.snapTo(visualPanX) }
                                }
                            }
                        }
                    }

                    if (pinching) {
                        val clampedS = if (scaleAnim.value < 1.045f) 1.0f else scaleAnim.value.coerceIn(1f, 4.5f)
                        val maxPanX = (size.width * (clampedS - 1f) * 0.52f).coerceAtLeast(0f)
                        val clampedPanX = if (clampedS <= 1.02f) 0f else panXAnim.value.coerceIn(-maxPanX, maxPanX)
                        val rubberSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 340f)
                        scope.launch {
                            val j1 = launch { scaleAnim.animateTo(clampedS, rubberSpring) }
                            val j2 = launch { panXAnim.animateTo(clampedPanX, rubberSpring) }
                            j1.join()
                            j2.join()
                            isPinchingNow = false
                            lastInternalSyncScale = clampedS
                            latestOnZoomChange(clampedS)
                        }
                    } else if (scaleAnim.value > 1.03f) {
                        val maxPanX = (size.width * (scaleAnim.value - 1f) * 0.52f).coerceAtLeast(0f)
                        if (panXAnim.value !in -maxPanX..maxPanX) {
                            scope.launch {
                                panXAnim.animateTo(
                                    panXAnim.value.coerceIn(-maxPanX, maxPanX),
                                    spring(dampingRatio = 0.78f, stiffness = 340f)
                                )
                            }
                        }
                    } else if (maxMove < 20f) {
                        val now = System.currentTimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) < 265L &&
                            hypot(startPos.x - lastTapPos.x, startPos.y - lastTapPos.y) < 96f
                        if (isDoubleTap) {
                            pendingSingleTapJob?.cancel()
                            lastTapTimeMs = 0L
                            boostRefreshRate()
                            val nextS = if (scaleAnim.value < 1.6f) 2.35f else 1.0f
                            val cx = size.width * 0.5f
                            val maxPanX = (size.width * (nextS - 1f) * 0.52f).coerceAtLeast(0f)
                            val targetPanX = if (nextS <= 1.02f) 0f else ((cx - startPos.x) * (nextS - 1f)).coerceIn(-maxPanX, maxPanX)
                            val butterSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 310f)
                            scope.launch {
                                val j1 = launch { scaleAnim.animateTo(nextS, butterSpring) }
                                val j2 = launch { panXAnim.animateTo(targetPanX, butterSpring) }
                                j1.join()
                                j2.join()
                                lastInternalSyncScale = nextS
                                latestOnZoomChange(nextS)
                            }
                        } else {
                            lastTapTimeMs = now
                            lastTapPos = startPos
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = scope.launch {
                                delay(240L)
                                latestOnTapStage()
                            }
                        }
                    }
                }
            }
    ) {
        val baseCardWidth = (maxWidth - 20.dp).coerceAtLeast(180.dp)
        val zoomedCardWidth = (baseCardWidth * scaleAnim.value.coerceIn(0.85f, 4.5f)).coerceAtLeast(160.dp)

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            flingBehavior = rememberSilkyFlingBehavior(),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .testTag("google_drive_vertical_reader")
        ) {
            items(totalPages) { pageIdx ->
                var bmp by remember(filePath, pageIdx, annotations.size, renderWidthPx) {
                    mutableStateOf<Bitmap?>(null)
                }
                LaunchedEffect(filePath, pageIdx, annotations.size, renderWidthPx) {
                    val pageAnns = annotations.filter { it.pageIndex == pageIdx }
                    bmp = pdfEngine.renderPage(
                        filePath = filePath,
                        pageIndex = pageIdx,
                        targetWidthPx = renderWidthPx,
                        annotations = pageAnns,
                        useCache = pageAnns.isEmpty()
                    )
                }
                val pageAspect = bmp?.let {
                    (it.width.toFloat() / it.height.coerceAtLeast(1).toFloat()).coerceIn(0.35f, 2.8f)
                } ?: 0.707f
                // Allocate true layout height per item so zooming NEVER causes page N+1 to overlap page N
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 6.dp,
                        color = Color.White,
                        modifier = Modifier
                            .width(zoomedCardWidth)
                            .aspectRatio(pageAspect)
                            .graphicsLayer { translationX = panXAnim.value }
                            .border(
                                width = 0.75.dp,
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (bmp != null && !bmp!!.isRecycled) {
                                Image(
                                    bitmap = bmp!!.asImageBitmap(),
                                    contentDescription = "Page ${pageIdx + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Drive Style Floating Top Page Indicator Pill ("1 / 12")
        FolioGlassySurface(
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp)
                .testTag("drive_vertical_page_badge")
        ) {
            Text(
                text = "${(listState.firstVisibleItemIndex + 1).coerceIn(1, totalPages)} / $totalPages",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun AnnotationEditorDock(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeGradientId: String? = null,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    showStrokeSliders: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isNotebook: Boolean,
    hasAnnotations: Boolean,
    isLandscape: Boolean,
    autoCleanEnabled: Boolean,
    autoCleanLanguage: AutoCleanLanguageMode,
    autoStraightHighlight: Boolean,
    rulerOverlayVisible: Boolean = false,
    activePencilGrade: PencilGrade = PencilGrade.B2,
    onSelectPencilGrade: (PencilGrade) -> Unit = {},
    onSelectTool: (AnnotationToolType) -> Unit,
    onToggleAutoClean: () -> Unit,
    onToggleAutoStraightHighlight: () -> Unit,
    onToggleRuler: () -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenProPadSheet: () -> Unit,
    onOpenPageLinesPicker: () -> Unit,
    onOpenStampConfig: () -> Unit,
    onOpenSignaturePad: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectGradient: (String?) -> Unit = {},
    onStrokeWidthChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleStrokeSliders: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddNotebookPage: () -> Unit,
    onPasteClipboard: () -> Unit = {},
    hasActiveClipboard: Boolean = false,
    onFlatten: () -> Unit,
    onHideToolsKeepSelection: () -> Unit = {},
    onLongPressTool: (AnnotationToolType) -> Unit = {}
) {
    val palette = PRO_ANNOTATION_PALETTE
    var isColorPickerMode by remember { mutableStateOf(false) }

    val tools = listOf(
        Triple(AnnotationToolType.NONE, "Read", Icons.Default.AutoStories),
        Triple(AnnotationToolType.SELECT, "Grab", Icons.Default.OpenWith),
        Triple(AnnotationToolType.PENCIL, "Pencil", Icons.Default.Edit),
        Triple(AnnotationToolType.PINPOINT_PEN, "Pin", Icons.Default.Create),
        Triple(AnnotationToolType.BALLPOINT_PEN, "Ball", Icons.Default.Create),
        Triple(AnnotationToolType.GEL_PEN, "Gel", Icons.Default.Create),
        Triple(AnnotationToolType.ROLLERBALL_PEN, "Roller", Icons.Default.Create),
        Triple(AnnotationToolType.BRUSH_PEN, "Brush", Icons.Default.Brush),
        Triple(AnnotationToolType.FOUNTAIN_PEN, "Quill", Icons.Default.Create),
        Triple(AnnotationToolType.PEN, "Pen", Icons.Default.Create),
        Triple(AnnotationToolType.HIGHLIGHTER, "Glow", Icons.Default.Highlight),
        Triple(AnnotationToolType.MARKER, "Mark", Icons.Default.Brush),
        Triple(AnnotationToolType.ERASER, "Erase", Icons.Default.CleaningServices),
        Triple(AnnotationToolType.TEXT_EDIT, "Type", Icons.Default.Spellcheck),
        Triple(AnnotationToolType.STAMP, "Stamp", Icons.Default.Approval),
        Triple(AnnotationToolType.SIGNATURE, "Sign", Icons.Default.Draw),
        Triple(AnnotationToolType.UNDERLINE, "Rule", Icons.Default.FormatUnderlined),
        Triple(AnnotationToolType.LINE, "Line", Icons.Default.HorizontalRule),
        Triple(AnnotationToolType.ARROW, "Arrow", Icons.AutoMirrored.Filled.TrendingFlat),
        Triple(AnnotationToolType.RECTANGLE, "Box", Icons.Default.CropSquare),
        Triple(AnnotationToolType.CIRCLE, "Oval", Icons.Default.PanoramaFishEye),
        Triple(AnnotationToolType.TEXT, "Text", Icons.Default.TextFields),
        Triple(AnnotationToolType.STICKY_NOTE, "Note", Icons.Default.StickyNote2)
    )

    val transparencyPct = ((1f - activeOpacity.coerceIn(0.01f, 1.0f)) * 100f).toInt().coerceIn(0, 99)

    // 2-Stage Swipe-Down Collapse:
    // - 1st swipe down (when Style section is visible): hides ONLY the Style section (showStrokeSliders = false)
    // - 2nd swipe down (when Style section is already hidden): hides the Tools section while keeping activeTool selected!
    fun performTwoStageBottomCollapse() {
        if (showStrokeSliders) {
            onToggleStrokeSliders()
        } else {
            onHideToolsKeepSelection()
        }
    }

    // Modern Simple Classic-Yet-Premium Floating Digital Studio Controller
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.85.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .pointerInput(showStrokeSliders, activeTool) {
                val thresholdPx = 26.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startX = down.position.x
                    val startY = down.position.y
                    var handled = false
                    while (!handled) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = event.changes.firstOrNull() ?: break
                        if (!ch.pressed) break
                        val dx = ch.position.x - startX
                        val dy = ch.position.y - startY
                        if (dy > thresholdPx && abs(dy) > abs(dx) * 1.15f) {
                            handled = true
                            ch.consume()
                            performTwoStageBottomCollapse()
                        } else if (dy < -thresholdPx && abs(dy) > abs(dx) * 1.25f) {
                            if (!showStrokeSliders && activeTool != AnnotationToolType.NONE) {
                                handled = true
                                ch.consume()
                                onToggleStrokeSliders()
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Subtle Classic Digital Handle Pill (Swipe down or tap for 2-stage hide: Style first, then Tools)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { performTwoStageBottomCollapse() }
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(3.8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.34f))
                )
            }

            // Redmi Notes & Google Keep Switchable Pen/Instrument Tray <-> 2-Tier 7-Shade & 13-Hue Spectrum Picker!
            RedmiGoogleSwitchableStudioBar(
                activeTool = activeTool,
                activeColorArgb = activeColorArgb,
                activeGradientId = activeGradientId,
                onSelectGradient = onSelectGradient,
                rulerOverlayVisible = rulerOverlayVisible,
                onToggleRuler = onToggleRuler,
                onOpenGeometryBox = onOpenGeometryBox,
                isColorPickerMode = isColorPickerMode,
                onToggleColorPickerMode = { isColorPickerMode = !isColorPickerMode },
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                autoCleanEnabled = autoCleanEnabled,
                autoCleanShortLabel = autoCleanLanguage.shortLabel,
                onToggleAutoClean = onToggleAutoClean,
                onOpenProPadSheet = onOpenProPadSheet,
                activePencilGrade = activePencilGrade,
                onSelectPencilGrade = onSelectPencilGrade,
                activeStrokeWidth = activeStrokeWidth,
                onEraserWidthChange = onStrokeWidthChange,
                onSelectEraserForBalloon = {
                    if (activeTool != AnnotationToolType.ERASER) {
                        onSelectTool(AnnotationToolType.ERASER)
                    }
                },
                onLongPressTool = onLongPressTool
            )

            // Secondary Compact Digital Tool Pills (for PDF Text Edit, Stamps, Signatures, Shapes, Notes, Read Mode)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                flingBehavior = rememberSilkyFlingBehavior(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (activeTool == AnnotationToolType.SELECT || hasActiveClipboard) {
                    item {
                        Surface(
                            onClick = onPasteClipboard,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("dock_paste_clipboard_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "Paste",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                if (activeTool == AnnotationToolType.HIGHLIGHTER || activeTool == AnnotationToolType.UNDERLINE) {
                    item {
                        Surface(
                            onClick = onToggleAutoStraightHighlight,
                            shape = RoundedCornerShape(10.dp),
                            color = if (autoStraightHighlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            contentColor = if (autoStraightHighlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("editor_autostraight_button")
                        ) {
                            Text(
                                text = if (autoStraightHighlight) "Straight" else "Free",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else if (activeTool == AnnotationToolType.TEXT_EDIT) {
                    item {
                        Surface(
                            onClick = onOpenPageLinesPicker,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("pick_page_lines_button")
                        ) {
                            Text(
                                text = "Pick Line",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else if (activeTool == AnnotationToolType.STAMP) {
                    item {
                        Surface(
                            onClick = onOpenStampConfig,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = "Stamps",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else if (activeTool == AnnotationToolType.SIGNATURE) {
                    item {
                        Surface(
                            onClick = onOpenSignaturePad,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = "Signatures",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                items(tools, key = { it.first.name }) { (tool, label, icon) ->
                    val selected = activeTool == tool
                    val scale by rememberSpringSelectionScale(selected, 1.05f)
                    if (tool == AnnotationToolType.ERASER) {
                        var eraserBalloonActive by remember { mutableStateOf(false) }
                        var eraserBalloonWidth by remember { mutableFloatStateOf(activeStrokeWidth) }
                        val pillShape = RoundedCornerShape(11.dp)
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            animationSpec = tween(160),
                            label = "dockEraserBg"
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(160),
                            label = "dockEraserFg"
                        )
                        Box {
                            EraserBalloonSizePopup(
                                visible = eraserBalloonActive,
                                widthPt = eraserBalloonWidth,
                                offset = IntOffset(0, -145)
                            )
                            Surface(
                                shape = pillShape,
                                color = pillBg,
                                contentColor = pillFg,
                                shadowElevation = if (selected) 5.dp else 0.dp,
                                modifier = Modifier
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .border(
                                        width = if (selected) 1.dp else 0.6.dp,
                                        color = if (selected) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                        shape = pillShape
                                    )
                                    .clip(pillShape)
                                    .eraserBalloonHoldGesture(
                                        currentWidthProvider = { activeStrokeWidth },
                                        onTap = { onSelectTool(tool) },
                                        onBalloonStart = {
                                            if (activeTool != AnnotationToolType.ERASER) {
                                                onSelectTool(AnnotationToolType.ERASER)
                                            }
                                        },
                                        onBalloonWidthChanged = { onStrokeWidthChange(it) },
                                        onBalloonActiveChanged = { active, w ->
                                            eraserBalloonActive = active
                                            eraserBalloonWidth = w
                                        }
                                    )
                                    .testTag("editor_tool_${tool.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        modifier = Modifier.size(13.dp)
                                    )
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
                    } else {
                        FolioGlassyPillButton(
                            onClick = { onSelectTool(tool) },
                            onLongClick = { onLongPressTool(tool) },
                            selected = selected,
                            shape = RoundedCornerShape(11.dp),
                            unselectedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .testTag("editor_tool_${tool.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    modifier = Modifier.size(13.dp)
                                )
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
                }
            }

            // Row 3: Classic Digital Control Strip (Active Mode Pill + Style/Tune, Undo, Redo, Add Page)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = if (activeTool == AnnotationToolType.NONE) "Read Mode" else activeTool.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Right Digital Control Capsule: Size/Transparency Tune + Undo + Redo (+ Add Page for Notebook)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.border(
                        width = 0.7.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        val isEraserTool = activeTool == AnnotationToolType.ERASER
                        val maxWidthVal = if (isEraserTool) 72f else 36f
                        val eraserPct = ((activeStrokeWidth / 36f) * 100f).toInt().coerceIn(5, 200)
                        Surface(
                            onClick = onToggleStrokeSliders,
                            shape = RoundedCornerShape(9.dp),
                            color = if (showStrokeSliders) MaterialTheme.colorScheme.primary else Color.Transparent,
                            contentColor = if (showStrokeSliders) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Size & Transparency",
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isEraserTool) "$eraserPct%" else "$transparencyPct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.size(30.dp).testTag("editor_undo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Surface(
                            onClick = { onLongPressTool(activeTool) },
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("editor_middle_modal_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = "Open Tool Editor",
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Editor",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.size(30.dp).testTag("editor_redo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        if (isNotebook) {
                            IconButton(onClick = onAddNotebookPage, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add Page", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }

            // Row 4 (Expandable Digital Studio Panel): Precision Size / Density & 0%–99% Transparency with Live Preview Dot!
            AnimatedVisibility(visible = showStrokeSliders) {
                val isEraserRow = activeTool == AnnotationToolType.ERASER
                val rowMaxWidth = if (isEraserRow) 72f else 36f
                val rowEraserPct = ((activeStrokeWidth / 36f) * 100f).toInt().coerceIn(5, 200)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Size / Rubber Width Slider with Live Preview Dot
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(26.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val dotSize = (6f + (activeStrokeWidth / rowMaxWidth) * 18f).coerceIn(6f, 24f).dp
                                Box(
                                    modifier = Modifier
                                        .size(dotSize)
                                        .clip(CircleShape)
                                        .background(
                                            if (isEraserRow) {
                                                Color(0xFF38BDF8).copy(alpha = 0.72f)
                                            } else {
                                                Color(activeColorArgb).copy(alpha = activeOpacity.coerceIn(0.04f, 1.0f))
                                            }
                                        )
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                                )
                            }
                            Text(
                                text = if (isEraserRow) "Rubber" else "Size",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(44.dp)
                            )
                            Slider(
                                value = activeStrokeWidth.coerceIn(1.5f, rowMaxWidth),
                                onValueChange = onStrokeWidthChange,
                                valueRange = 1.5f..rowMaxWidth,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = if (isEraserRow) "$rowEraserPct%" else "${activeStrokeWidth.toInt()}pt",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // 0%–99% Transparency Slider + Quick Digital Presets
                        if (activeTool != AnnotationToolType.ERASER) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Transp",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(44.dp)
                                )
                                Slider(
                                    value = (1f - activeOpacity).coerceIn(0f, 0.99f),
                                    onValueChange = { transp ->
                                        onOpacityChange((1f - transp).coerceIn(0.01f, 1.0f))
                                    },
                                    valueRange = 0f..0.99f,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = "$transparencyPct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0, 10, 25, 50, 75, 95).forEach { pct ->
                                    val isSel = kotlin.math.abs(transparencyPct - pct) <= 2
                                    Surface(
                                        onClick = { onOpacityChange((1f - pct / 100f).coerceIn(0.01f, 1.0f)) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        contentColor = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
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

@Composable
private fun PasswordUnlockDialog(
    documentTitle: String,
    onUnlock: (String, Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var permanentlyRemove by remember { mutableStateOf(false) }

    FolioBottomModalPlate(
        onDismissRequest = onCancel,
        title = "Password Required",
        subtitle = documentTitle,
        icon = Icons.Default.Lock,
        scrollable = false,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel", maxLines = 1, softWrap = false) }
                Button(
                    onClick = { onUnlock(password, permanentlyRemove) },
                    enabled = password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("unlock_confirm_button")
                ) { Text("Unlock", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
            }
        }
    ) {
        FolioPlateSectionCard {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("PDF Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("unlock_password_input")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { permanentlyRemove = !permanentlyRemove }
            ) {
                Checkbox(checked = permanentlyRemove, onCheckedChange = { permanentlyRemove = it })
                Text("Remove password permanently", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TocAndBookmarksSheet(
    tocItems: List<TocItem>,
    bookmarks: List<BookmarkEntity>,
    totalPages: Int,
    currentPageIndex: Int,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sheetCap = (maxHeight * 0.72f).coerceIn(240.dp, 440.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetCap)
                    .padding(horizontal = 20.dp)
            ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Contents", maxLines = 1, softWrap = false) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Bookmarks (${bookmarks.size})", maxLines = 1, softWrap = false) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Pages ($totalPages)", maxLines = 1, softWrap = false) })
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    if (tocItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No outline chapters embedded in this PDF.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(tocItems) { item ->
                                Surface(
                                    onClick = { onJumpToPage(item.pageIndex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "  ".repeat(item.level.coerceAtMost(3)) + item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "P.${item.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (bookmarks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No bookmarks yet. Tap the ribbon icon to bookmark a page.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(bookmarks, key = { it.id }) { bm ->
                                Surface(
                                    onClick = { onJumpToPage(bm.pageIndex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (bm.noteSnippet.isNotBlank()) {
                                                Text(bm.noteSnippet, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete bookmark")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((0 until totalPages).toList()) { idx ->
                            val isCurrent = idx == currentPageIndex
                            Surface(
                                onClick = { onJumpToPage(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Page ${idx + 1}", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                                    if (isCurrent) {
                                        Text("Current", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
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
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sheetCap = (maxHeight * 0.72f).coerceIn(220.dp, 420.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetCap)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search inside PDF") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("in_pdf_search_input")
                )
                Button(
                    onClick = { onSearch(query) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("in_pdf_search_submit")
                ) {
                    Text("Find", maxLines = 1, softWrap = false)
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(searchResults) { _, res ->
                    Surface(
                        onClick = { onJumpToPage(res.pageIndex) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Page ${res.pageIndex + 1} (${res.matchCount} match${if (res.matchCount > 1) "es" else ""})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(res.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReadingDisplaySettingsSheet(
    settings: UserSettingsState,
    onSelectLayout: (ReadingLayoutMode) -> Unit,
    onToggleLandscapeSpread: (Boolean) -> Unit,
    onSelectRenderQuality: (PdfRenderQuality) -> Unit,
    onSelectRefreshRate: (RefreshRateMode) -> Unit,
    onSelectFilter: (ReaderColorFilterMode) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onToggleMasterSound: (Boolean) -> Unit,
    onUpdatePageTurnSound: (Boolean, Float) -> Unit,
    onTogglePalmRejection: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var activeSection by remember { mutableIntStateOf(0) } // 0 = All, 1 = Display, 2 = Audio
    val sectionTabs = listOf("All", "Display", "Audio & Input")

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Reader Settings",
        subtitle = "Page layout, eye comfort & sound physics",
        icon = Icons.Default.Tune,
        maxBodyHeight = 580.dp,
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
                sectionTabs.forEachIndexed { idx, label ->
                    val selected = activeSection == idx
                    Surface(
                        onClick = { activeSection = idx },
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

        if (activeSection == 0 || activeSection == 1) {
            FolioPlateSectionCard(
                title = "Page Layout & Motion",
                subtitle = "Reading flow, spread mode & refresh cadence",
                icon = Icons.Default.AutoStories
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadingLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultReadingLayout == mode,
                            onClick = { onSelectLayout(mode) },
                            label = { Text(mode.displayName, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("layout_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Landscape 2-Page Spread",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.landscapeTwoPageSpread,
                        onCheckedChange = onToggleLandscapeSpread,
                        modifier = Modifier.testTag("reader_landscape_spread_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text("PDF Sharpness Quality", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                Text("Display Refresh Rate", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            modifier = Modifier.testTag("reader_refresh_rate_${hzMode.name.lowercase()}")
                        )
                    }
                }
            }

            FolioPlateSectionCard(
                title = "Eye-Relaxation & Brightness",
                subtitle = "Page color tint and dimmer comfort",
                icon = Icons.Default.Tune
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReaderColorFilterMode.entries.forEach { f ->
                        FilterChip(
                            selected = settings.readerFilterMode == f,
                            onClick = { onSelectFilter(f) },
                            label = { Text(f.displayName, maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(f.swatchHex))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            },
                            modifier = Modifier.testTag("reader_filter_${f.name.lowercase()}")
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Brightness", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    Slider(
                        value = settings.customBrightness,
                        onValueChange = onBrightnessChange,
                        valueRange = 0.25f..1.0f,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${(settings.customBrightness * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (activeSection == 0 || activeSection == 2) {
            FolioPlateSectionCard(
                title = "Audio & Stylus Precision",
                subtitle = "Page-turn sound and palm rejection",
                icon = if (settings.masterSoundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.VolumeOff
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All App Sounds (On / Off)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                    Switch(
                        checked = settings.masterSoundEnabled,
                        onCheckedChange = onToggleMasterSound
                    )
                }

                if (settings.masterSoundEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Page-Turning Sound", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                        Switch(
                            checked = settings.pageTurnSoundEnabled,
                            onCheckedChange = { onUpdatePageTurnSound(it, settings.pageTurnVolume) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stylus-Only Palm Rejection", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    Switch(
                        checked = settings.stylusOnlyPalmRejection,
                        onCheckedChange = onTogglePalmRejection
                    )
                }
            }
        }
    }
}
