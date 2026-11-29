package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CreateNotebookScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocToPdfScreen
import com.example.ui.screens.ImageToPdfScreen
import com.example.ui.screens.PdfManagementStudioScreen
import com.example.ui.screens.ReaderEditorScreen
import com.example.ui.theme.FolioTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: FolioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            viewModel.handleIncomingIntent(intent)
        }

        setContent {
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()

            FolioTheme(
                themeMode = settings.themeMode,
                followSystemDark = settings.followSystemDark
            ) {
                FolioAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}

@Composable
fun FolioAppRoot(viewModel: FolioViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val dashboardSection by viewModel.dashboardSection.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolderFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    val allDocuments by viewModel.allDocuments.collectAsStateWithLifecycle()
    val starredDocuments by viewModel.starredDocuments.collectAsStateWithLifecycle()
    val historyEntries by viewModel.readingHistory.collectAsStateWithLifecycle()

    val activeDocument by viewModel.activeDocument.collectAsStateWithLifecycle()
    val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
    val activeAnnotations by viewModel.activeAnnotations.collectAsStateWithLifecycle()
    val activeBookmarks by viewModel.activeBookmarks.collectAsStateWithLifecycle()
    val tocItems by viewModel.tocItems.collectAsStateWithLifecycle()
    val inPdfSearchResults by viewModel.inPdfSearchResults.collectAsStateWithLifecycle()
    val selectablePageText by viewModel.currentPageSelectableText.collectAsStateWithLifecycle()
    val activeMetadata by viewModel.activeMetadata.collectAsStateWithLifecycle()
    val requiresPasswordUnlock by viewModel.requiresPasswordUnlock.collectAsStateWithLifecycle()

    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val activeColorArgb by viewModel.activeColorArgb.collectAsStateWithLifecycle()
    val activeStrokeWidth by viewModel.activeStrokeWidth.collectAsStateWithLifecycle()
    val activeOpacity by viewModel.activeOpacity.collectAsStateWithLifecycle()
    val selectedAnnotationId by viewModel.selectedAnnotationId.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val isSpeakingTts by viewModel.isSpeakingTts.collectAsStateWithLifecycle()

    val imageToPdfPages by viewModel.imageToPdfPages.collectAsStateWithLifecycle()
    val docToPdfTitle by viewModel.docToPdfTitle.collectAsStateWithLifecycle()
    val docToPdfBody by viewModel.docToPdfBody.collectAsStateWithLifecycle()

    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusyProcessing.collectAsStateWithLifecycle()

    // 1. SAF PDF Document Picker
    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAndOpenPdfUri(uri)
        }
    }

    // 2. Zero-Permission Android Photo Picker for Image-to-PDF
    val pickImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImagesFromUris(uris)
        }
    }

    // 3. Camera Capture Preview Launcher for Image-to-PDF
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.addCapturedCameraBitmap(bitmap)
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

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2800L)
            viewModel.clearBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_transition"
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
                        metadataInfo = activeMetadata,
                        requiresPasswordUnlock = requiresPasswordUnlock,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        activeStrokeWidth = activeStrokeWidth,
                        activeOpacity = activeOpacity,
                        selectedAnnotationId = selectedAnnotationId,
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
            }
        }

        // Floating Status Pill Banner
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 12.dp)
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
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        }

        // Background PDF Task Processing Indicator
        if (isBusy) {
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
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}
