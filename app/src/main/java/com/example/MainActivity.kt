package com.example

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.display.AdaptiveRefreshRateController
import com.example.core.display.LocalRefreshRateBooster
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.screens.CreateNotebookScreen
import com.example.ui.screens.DashboardNeonBackdrop
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocToPdfScreen
import com.example.ui.screens.DocumentScannerScreen
import com.example.ui.screens.FolioVideoSplashOverlay
import com.example.ui.screens.ImageToPdfScreen
import com.example.ui.screens.PdfManagementStudioScreen
import com.example.ui.screens.ReaderEditorScreen
import com.example.ui.screens.WordStudioScreen
import com.example.ui.screens.lab.ScienceIctLabRoute
import com.example.ui.theme.FolioMotion
import com.example.ui.theme.FolioTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: FolioViewModel by viewModels()
    private lateinit var refreshRateController: AdaptiveRefreshRateController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Immediately dismiss Android 12+ system splash into our video splash overlay with zero blank screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                splashScreen.setOnExitAnimationListener { splashView ->
                    splashView.remove()
                }
            }
        }
        enableEdgeToEdge()
        com.example.core.performance.SilentPerformanceBoosterEngine.init(applicationContext)
        refreshRateController = AdaptiveRefreshRateController(this, lifecycleScope)

        if (savedInstanceState == null) {
            viewModel.handleIncomingIntent(intent)
        }

        val isExternalOpenIntent = intent?.action == Intent.ACTION_VIEW ||
            intent?.action == Intent.ACTION_SEND ||
            intent?.action == Intent.ACTION_SEND_MULTIPLE

        // Play the video splash animation on every fresh app launch / re-entry after closing
        // (skip only on screen rotation configuration change or external PDF open intent)
        val shouldPlayBookSplash = savedInstanceState == null && !isExternalOpenIntent

        setContent {
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()
            val activeScreen by viewModel.currentScreen.collectAsStateWithLifecycle()

            LaunchedEffect(settings.refreshRateMode) {
                refreshRateController.setUserMode(settings.refreshRateMode)
            }

            LaunchedEffect(activeScreen) {
                val lock120Hz = activeScreen == AppScreen.READER_EDITOR ||
                    activeScreen == AppScreen.CREATE_NOTEBOOK ||
                    activeScreen == AppScreen.DOCUMENT_SCANNER ||
                    activeScreen == AppScreen.IMAGE_TO_PDF
                refreshRateController.setScreenHighRefreshLock(lock120Hz)
            }

            CompositionLocalProvider(
                LocalRefreshRateBooster provides { refreshRateController.notifyHighMotionInteraction() }
            ) {
                FolioTheme(
                    themeMode = settings.themeMode,
                    followSystemDark = settings.followSystemDark
                ) {
                    FolioAppRoot(
                        viewModel = viewModel,
                        showSplashOnStart = shouldPlayBookSplash,
                        onSmoothExitApp = {
                            viewModel.markCleanExitToLauncher()
                            moveTaskToBack(true)
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::refreshRateController.isInitialized) {
            refreshRateController.onForegroundResumed()
        }
    }

    override fun onPause() {
        viewModel.persistSessionNow()
        if (::refreshRateController.isInitialized) {
            refreshRateController.onBackgroundPaused()
        }
        super.onPause()
    }

    override fun onStop() {
        viewModel.persistSessionNow()
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.core.performance.SilentPerformanceBoosterEngine.runSilentStorageAndCacheMaintenance(
                applicationContext,
                aggressive = false
            )
        }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}

@Composable
fun FolioAppRoot(
    viewModel: FolioViewModel,
    showSplashOnStart: Boolean = false,
    onSmoothExitApp: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    FolioAppUpdateController()
    var showLaunchBookSplash by rememberSaveable { mutableStateOf(showSplashOnStart) }
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val dashboardSection by viewModel.dashboardSection.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolderFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    val allDocuments by viewModel.allDocuments.collectAsStateWithLifecycle()
    val starredDocuments by viewModel.starredDocuments.collectAsStateWithLifecycle()
    val historyEntries by viewModel.readingHistory.collectAsStateWithLifecycle()
    val savedSignatures by viewModel.savedSignatures.collectAsStateWithLifecycle()

    val activeDocument by viewModel.activeDocument.collectAsStateWithLifecycle()
    val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
    val activeAnnotations by viewModel.activeAnnotations.collectAsStateWithLifecycle()
    val activeBookmarks by viewModel.activeBookmarks.collectAsStateWithLifecycle()
    val tocItems by viewModel.tocItems.collectAsStateWithLifecycle()
    val inPdfSearchResults by viewModel.inPdfSearchResults.collectAsStateWithLifecycle()
    val selectablePageText by viewModel.currentPageSelectableText.collectAsStateWithLifecycle()
    val positionedTextLines by viewModel.positionedTextLines.collectAsStateWithLifecycle()
    val activeMetadata by viewModel.activeMetadata.collectAsStateWithLifecycle()
    val requiresPasswordUnlock by viewModel.requiresPasswordUnlock.collectAsStateWithLifecycle()

    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val activeColorArgb by viewModel.activeColorArgb.collectAsStateWithLifecycle()
    val activeStrokeWidth by viewModel.activeStrokeWidth.collectAsStateWithLifecycle()
    val activeOpacity by viewModel.activeOpacity.collectAsStateWithLifecycle()
    val selectedAnnotationId by viewModel.selectedAnnotationId.collectAsStateWithLifecycle()
    val hasUnsavedSessionEdits by viewModel.hasUnsavedSessionEdits.collectAsStateWithLifecycle()
    val activeStampStyle by viewModel.activeStampStyle.collectAsStateWithLifecycle()
    val activeStampLabel by viewModel.activeStampLabel.collectAsStateWithLifecycle()
    val activeStampIncludeDate by viewModel.activeStampIncludeDate.collectAsStateWithLifecycle()
    val activeSignatureId by viewModel.activeSignatureId.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val isSpeakingTts by viewModel.isSpeakingTts.collectAsStateWithLifecycle()

    val imageToPdfPages by viewModel.imageToPdfPages.collectAsStateWithLifecycle()
    val docToPdfTitle by viewModel.docToPdfTitle.collectAsStateWithLifecycle()
    val docToPdfBody by viewModel.docToPdfBody.collectAsStateWithLifecycle()

    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusyProcessing.collectAsStateWithLifecycle()

    val compressorCategory by viewModel.compressorCategory.collectAsStateWithLifecycle()
    val compressorInputItem by viewModel.compressorInputItem.collectAsStateWithLifecycle()
    val compressorPercent by viewModel.compressorPercent.collectAsStateWithLifecycle()
    val compressorExtremeMode by viewModel.compressorExtremeMode.collectAsStateWithLifecycle()
    val compressorGrayscalePdf by viewModel.compressorGrayscalePdf.collectAsStateWithLifecycle()
    val isCompressingMedia by viewModel.isCompressingMedia.collectAsStateWithLifecycle()
    val compressionProgress by viewModel.compressionProgress.collectAsStateWithLifecycle()
    val lastCompressionResult by viewModel.lastCompressionResult.collectAsStateWithLifecycle()

    // Double-Tap Back to Close Physics (without fading root alpha to 0f so OS never snapshots a blank white frame)
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var showDoubleTapExitPill by remember { mutableStateOf(false) }

    LaunchedEffect(showDoubleTapExitPill) {
        if (showDoubleTapExitPill) {
            delay(2200L)
            showDoubleTapExitPill = false
        }
    }

    // Smooth Double-Tap Back to Close App on Dashboard
    BackHandler(enabled = currentScreen == AppScreen.DASHBOARD) {
        if (searchQuery.isNotEmpty()) {
            viewModel.setSearchQuery("")
            return@BackHandler
        }
        if (selectedFolder != null) {
            viewModel.selectFolderFilter(null)
            return@BackHandler
        }
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs <= 2200L) {
            showDoubleTapExitPill = false
            viewModel.soundEngine.triggerHaptic(12L, 65)
            onSmoothExitApp()
        } else {
            lastBackPressMs = now
            showDoubleTapExitPill = true
            viewModel.soundEngine.triggerHaptic(8L, 45)
        }
    }

    // 1. SAF PDF Document Picker
    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAndOpenPdfUri(uri)
        }
    }

    // 2. Zero-Permission Android Photo Picker for Image-to-PDF & Scanner (500+ Batch Capacity)
    val maxPhotoPickerItems = remember {
        val targetMax = com.example.converter.DocumentConverters.MAX_SCANNER_BATCH_PAGES
        val osMax = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { android.provider.MediaStore.getPickImagesMaxLimit() }.getOrDefault(targetMax)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            android.os.ext.SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2
        ) {
            runCatching { android.provider.MediaStore.getPickImagesMaxLimit() }.getOrDefault(targetMax)
        } else {
            targetMax
        }
        minOf(targetMax, osMax).coerceAtLeast(2)
    }
    val pickImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxPhotoPickerItems)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImagesFromUris(uris)
            if (currentScreen == AppScreen.DOCUMENT_SCANNER) {
                viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF)
            }
        }
    }

    // 3. System Camera Capture Preview Fallback Launcher
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.addCapturedCameraBitmap(bitmap)
            if (currentScreen == AppScreen.DOCUMENT_SCANNER) {
                viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF)
            }
        }
    }

    // 4. SAF Document Picker for DOC / DOCX / RTF / TXT to PDF
    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExternalDocumentForConversion(uri)
        }
    }

    // 4b. SAF Word Studio Importer & Exporter (.docx / .doc / .rtf / .txt)
    val importWordStudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importWordFileToStudio(uri)
        }
    }

    val saveDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportActiveWordDocToUri(uri)
        }
    }

    var pendingWordPhotoAfterIndex by remember { mutableStateOf<Int?>(null) }
    val pickWordPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.insertPhotoIntoActiveWordDoc(uri, pendingWordPhotoAfterIndex)
        }
    }

    // 5. Zero-Permission Media & Document Pickers for 0..100% Universal Compressor
    val pickCompressorPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadExternalMediaForCompression(uri, com.example.converter.CompressMediaType.PHOTO)
        }
    }

    val pickCompressorVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadExternalMediaForCompression(uri, com.example.converter.CompressMediaType.VIDEO)
        }
    }

    val pickCompressorDocOrGifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadExternalMediaForCompression(uri, compressorCategory)
        }
    }

    val triggerCompressorPicker: (com.example.converter.CompressMediaType) -> Unit = { type ->
        when (type) {
            com.example.converter.CompressMediaType.PDF ->
                pickCompressorDocOrGifLauncher.launch(arrayOf("application/pdf"))
            com.example.converter.CompressMediaType.PHOTO ->
                pickCompressorPhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            com.example.converter.CompressMediaType.VIDEO ->
                pickCompressorVideoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            com.example.converter.CompressMediaType.GIF ->
                pickCompressorDocOrGifLauncher.launch(arrayOf("image/gif", "image/*"))
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2600L)
            viewModel.clearBanner()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Shared animated cosmic neon background + top/bottom neon wave lines across Dashboard and all other tabs/screens (excluded in Reading Mode)
        if (currentScreen != AppScreen.READER_EDITOR) {
            DashboardNeonBackdrop(
                themeMode = settings.themeMode,
                showProminentBookArt = currentScreen == AppScreen.DASHBOARD
            )
        }

        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                val isOpeningChild = targetState != AppScreen.DASHBOARD
                FolioMotion.screenOpenCloseTransition(isOpeningChild = isOpeningChild)
            },
            label = "ultra_smooth_screen_transition"
        ) { screen ->
            when (screen) {
                AppScreen.DASHBOARD -> {
                    DashboardScreen(
                        viewModel = viewModel,
                        documents = allDocuments,
                        starredDocuments = starredDocuments,
                        historyEntries = historyEntries,
                        currentSection = dashboardSection,
                        selectedFolder = selectedFolder,
                        searchQuery = searchQuery,
                        settings = settings,
                        onRequestOpenPdfPicker = {
                            openPdfLauncher.launch(arrayOf("application/pdf"))
                        },
                        onRequestPickCompressorMedia = triggerCompressorPicker,
                        onRequestImportWordDoc = {
                            importWordStudioLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/msword",
                                    "application/rtf",
                                    "text/rtf",
                                    "text/plain"
                                )
                            )
                        }
                    )
                }

                AppScreen.READER_EDITOR -> {
                    ReaderEditorScreen(
                        viewModel = viewModel,
                        document = activeDocument,
                        currentPageIndex = currentPageIndex,
                        annotations = activeAnnotations,
                        bookmarks = activeBookmarks,
                        tocItems = tocItems,
                        searchResults = inPdfSearchResults,
                        selectablePageText = selectablePageText,
                        positionedTextLines = positionedTextLines,
                        savedSignatures = savedSignatures,
                        metadataInfo = activeMetadata,
                        requiresPasswordUnlock = requiresPasswordUnlock,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        selectedAnnotationId = selectedAnnotationId,
                        hasUnsavedSessionEdits = hasUnsavedSessionEdits,
                        activeStampStyle = activeStampStyle,
                        activeStampLabel = activeStampLabel,
                        activeStampIncludeDate = activeStampIncludeDate,
                        activeSignatureId = activeSignatureId,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        isSpeakingTts = isSpeakingTts,
                        settings = settings,
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.CREATE_NOTEBOOK -> {
                    CreateNotebookScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.DOCUMENT_SCANNER -> {
                    DocumentScannerScreen(
                        viewModel = viewModel,
                        capturedPages = imageToPdfPages,
                        onRequestPickImages = {
                            pickImagesLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRequestSystemCamera = {
                            cameraCaptureLauncher.launch(null)
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.IMAGE_TO_PDF -> {
                    ImageToPdfScreen(
                        viewModel = viewModel,
                        pages = imageToPdfPages,
                        onRequestPickImages = {
                            pickImagesLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRequestCameraCapture = {
                            cameraCaptureLauncher.launch(null)
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.DOC_TO_PDF -> {
                    DocToPdfScreen(
                        viewModel = viewModel,
                        title = docToPdfTitle,
                        bodyText = docToPdfBody,
                        onRequestImportDocFile = {
                            importDocLauncher.launch(
                                arrayOf(
                                    "text/plain",
                                    "application/rtf",
                                    "text/rtf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.PDF_MANAGEMENT_STUDIO -> {
                    PdfManagementStudioScreen(
                        viewModel = viewModel,
                        activeDocument = activeDocument,
                        allDocuments = allDocuments,
                        onOpenReader = { viewModel.navigateToScreen(AppScreen.READER_EDITOR) },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.UNIVERSAL_COMPRESSOR -> {
                    com.example.ui.screens.UniversalCompressorScreen(
                        allDocuments = allDocuments,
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
                        onPickExternalMedia = triggerCompressorPicker,
                        onLoadSampleMedia = { viewModel.loadSampleMediaForCompression(it) },
                        onUpdatePercent = { viewModel.updateCompressorPercent(it) },
                        onToggleExtremeMode = { viewModel.toggleCompressorExtremeMode(it) },
                        onToggleGrayscalePdf = { viewModel.toggleCompressorGrayscalePdf(it) },
                        onStartCompression = { forceExtreme -> viewModel.runUniversalCompression(forceExtreme) },
                        onShareResult = { viewModel.shareCompressedMediaResult(it) },
                        onSaveCompressedPdfToLibrary = { res, overwrite ->
                            viewModel.saveCompressedPdfResultToLibrary(res, overwrite)
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.WORD_STUDIO -> {
                    WordStudioScreen(
                        viewModel = viewModel,
                        onRequestSaveDocx = { suggestedName ->
                            saveDocxLauncher.launch(suggestedName)
                        },
                        onRequestImportWordDoc = {
                            importWordStudioLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/msword",
                                    "application/rtf",
                                    "text/rtf",
                                    "text/plain"
                                )
                            )
                        },
                        onRequestPickWordPhoto = { afterIdx ->
                            pendingWordPhotoAfterIndex = afterIdx
                            pickWordPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }

                AppScreen.SCIENCE_ICT_LAB -> {
                    ScienceIctLabRoute(
                        allDocuments = allDocuments,
                        onExportReportPdf = { report ->
                            viewModel.exportLabReportToPdf(report, openInReader = true)
                        },
                        onCreateNoteFromReport = { report ->
                            viewModel.createStudyNoteFromLabReport(report)
                        },
                        onAppendReportToNote = { report, targetNote ->
                            viewModel.appendLabReportToExistingNote(report, targetNote)
                        },
                        onBack = { viewModel.navigateToScreen(AppScreen.DASHBOARD) }
                    )
                }
            }
        }

        // Ultra-Smooth Floating Status Pill Banner
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.silkySpring()) { -it } + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it } + scaleOut(targetScale = 0.94f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 8.dp,
                modifier = Modifier.clickable { viewModel.clearBanner() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusBanner ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Ultra-Smooth Double-Tap Back to Close Pill
        AnimatedVisibility(
            visible = showDoubleTapExitPill,
            enter = fadeIn(tween(180)) + slideInVertically(FolioMotion.snappyBouncySpring()) { it } + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it } + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 86.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xEE18181B),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tap back again to close Folio",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Background PDF Task Processing Indicator
        AnimatedVisibility(
            visible = isBusy,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Processing PDF…",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Fast-forwarded silent video launch splash overlay (zero blank flash on any screen)
        if (showLaunchBookSplash) {
            FolioVideoSplashOverlay(
                onFinished = {
                    showLaunchBookSplash = false
                }
            )
        }
    }
}
