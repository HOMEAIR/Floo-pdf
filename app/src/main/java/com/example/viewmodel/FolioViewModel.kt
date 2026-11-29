package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.PdfMarginOption
import com.example.converter.PdfPageSizeOption
import com.example.converter.PdfQualityOption
import com.example.converter.ScannerFilterMode
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.AppDatabase
import com.example.core.database.BookmarkEntity
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.DocumentSortOrder
import com.example.core.database.FolioPreferences
import com.example.core.database.FolioSessionCache
import com.example.core.database.HistoryEntity
import com.example.core.database.NormalizedPoint
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.PageFitMode
import com.example.core.database.PdfRenderQuality
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.ReadingLayoutMode
import com.example.core.database.RefreshRateMode
import com.example.core.database.SavedSignatureEntity
import com.example.core.database.StampStyle
import com.example.core.database.UserSettingsState
import com.example.core.sound.PhysicalSoundEngine
import com.example.editor.AutoCleanHandwritingEngine
import com.example.editor.AutoCleanLanguageMode
import com.example.editor.SamsungHandwritingAligner
import com.example.editor.TimedInkPoint
import com.example.editor.TimedInkStroke
import com.example.editor.TransparentAssetProcessor
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PdfMetadataInfo
import com.example.pdf.engine.PdfReorgColorMode
import com.example.pdf.engine.PdfSearchResult
import com.example.pdf.engine.PositionedTextLine
import com.example.pdf.engine.SampleLibraryGenerator
import com.example.pdf.engine.TocItem
import com.example.ui.theme.FolioThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class AppScreen {
    DASHBOARD,
    READER_EDITOR,
    CREATE_NOTEBOOK,
    IMAGE_TO_PDF,
    DOCUMENT_SCANNER,
    DOC_TO_PDF,
    PDF_MANAGEMENT_STUDIO
}

enum class DashboardSection(val title: String) {
    RECENT("Recent"),
    ALL_PDFS("All PDFs"),
    STARRED("Starred"),
    FOLDERS("Folders"),
    HISTORY("History")
}

@OptIn(ExperimentalCoroutinesApi::class)
class FolioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val dao = database.folioDao()
    val preferences = FolioPreferences(appContext)
    val sessionCache = FolioSessionCache(appContext)
    val pdfEngine = PdfEngine(appContext)
    val soundEngine = PhysicalSoundEngine(appContext)

    // Synchronous Frame-0 Session & Settings Snapshot (survives Home, Recents, 3-4+ apps, & OS process death!)
    private val initialSession = sessionCache.readSessionSnapshot()
    private val initialSettingsSnapshot = sessionCache.readInitialSettings()

    /** Skip launch splash when restoring directly into an active PDF or tool screen (Recents is handled in MainActivity). */
    val shouldSkipLaunchSplash: Boolean =
        initialSession.hasPriorSession && initialSession.screen != AppScreen.DASHBOARD

    // Navigation & Dashboard State (pre-populated synchronously from persistent cache)
    private val _currentScreen = MutableStateFlow(initialSession.screen)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _dashboardSection = MutableStateFlow(initialSession.dashboardSection)
    val dashboardSection: StateFlow<DashboardSection> = _dashboardSection.asStateFlow()

    private val _selectedFolderFilter = MutableStateFlow(initialSession.selectedFolder)
    val selectedFolderFilter: StateFlow<String?> = _selectedFolderFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isFullScreenLocked = MutableStateFlow(initialSession.isFullScreenLocked)
    val isFullScreenLocked: StateFlow<Boolean> = _isFullScreenLocked.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _isBusyProcessing = MutableStateFlow(false)
    val isBusyProcessing: StateFlow<Boolean> = _isBusyProcessing.asStateFlow()

    // Reactive Database & DataStore Flows — SharingStarted.Eagerly prevents ANY reload/flash when returning from Recents!
    val userSettings: StateFlow<UserSettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialSettingsSnapshot)

    val allDocuments: StateFlow<List<DocumentEntity>> = dao.observeAllDocuments()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val starredDocuments: StateFlow<List<DocumentEntity>> = dao.observeStarredDocuments()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val readingHistory: StateFlow<List<HistoryEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savedSignatures: StateFlow<List<SavedSignatureEntity>> = dao.observeSavedSignatures()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Active Document & Reader State
    private val _activeDocumentId = MutableStateFlow(initialSession.activeDocumentId)
    val activeDocumentId: StateFlow<Long?> = _activeDocumentId.asStateFlow()

    val activeDocument: StateFlow<DocumentEntity?> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeDocumentById(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activeAnnotations: StateFlow<List<AnnotationEntity>> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeAnnotationsForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeBookmarks: StateFlow<List<BookmarkEntity>> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeBookmarksForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _currentPageIndex = MutableStateFlow(initialSession.pageIndex)
    val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

    // Password-Protected PDF State
    private val _requiresPasswordUnlock = MutableStateFlow(false)
    val requiresPasswordUnlock: StateFlow<Boolean> = _requiresPasswordUnlock.asStateFlow()

    private val _unlockedSessionFilePath = MutableStateFlow<String?>(null)
    val unlockedSessionFilePath: StateFlow<String?> = _unlockedSessionFilePath.asStateFlow()

    // Reader Features State (TOC, Search in PDF, Extracted Page Text, Positioned Lines, Metadata, TTS, Orientation Lock)
    private val _tocItems = MutableStateFlow<List<TocItem>>(emptyList())
    val tocItems: StateFlow<List<TocItem>> = _tocItems.asStateFlow()

    private val _inPdfSearchResults = MutableStateFlow<List<PdfSearchResult>>(emptyList())
    val inPdfSearchResults: StateFlow<List<PdfSearchResult>> = _inPdfSearchResults.asStateFlow()

    private val _currentPageSelectableText = MutableStateFlow("")
    val currentPageSelectableText: StateFlow<String> = _currentPageSelectableText.asStateFlow()

    private val _positionedTextLines = MutableStateFlow<List<PositionedTextLine>>(emptyList())
    val positionedTextLines: StateFlow<List<PositionedTextLine>> = _positionedTextLines.asStateFlow()

    private val _activeMetadata = MutableStateFlow<PdfMetadataInfo?>(null)
    val activeMetadata: StateFlow<PdfMetadataInfo?> = _activeMetadata.asStateFlow()

    private val _orientationLockMode = MutableStateFlow(0) // 0 = Auto, 1 = Portrait Lock, 2 = Landscape Lock
    val orientationLockMode: StateFlow<Int> = _orientationLockMode.asStateFlow()

    // Editor, Independent Per-Tool Color/Nib Memory, Pro Notepad Features, Stamps & Signatures
    private val toolColors: MutableMap<AnnotationToolType, Int> = mutableMapOf(
        AnnotationToolType.PEN to 0xFF1E3A8A.toInt(),         // Midnight Navy Ink
        AnnotationToolType.PENCIL to 0xFF555B64.toInt(),      // Authentic Physical Graphite Ash
        AnnotationToolType.HIGHLIGHTER to 0xFFFDE047.toInt(), // Luminous Neon Yellow
        AnnotationToolType.MARKER to 0xFFEA580C.toInt(),      // Burnt Orange Marker
        AnnotationToolType.UNDERLINE to 0xFFE11D48.toInt(),   // Crimson Red
        AnnotationToolType.LINE to 0xFF2563EB.toInt(),        // Royal Blue
        AnnotationToolType.ARROW to 0xFF2563EB.toInt(),
        AnnotationToolType.RECTANGLE to 0xFF2563EB.toInt(),
        AnnotationToolType.CIRCLE to 0xFF2563EB.toInt(),
        AnnotationToolType.TEXT to 0xFF1C1E22.toInt(),
        AnnotationToolType.STICKY_NOTE to 0xFFF59E0B.toInt()
    )
    private val toolWidths: MutableMap<AnnotationToolType, Float> = mutableMapOf(
        AnnotationToolType.PEN to 4.4f,
        AnnotationToolType.PENCIL to 3.4f,
        AnnotationToolType.HIGHLIGHTER to 20.0f,
        AnnotationToolType.MARKER to 12.0f,
        AnnotationToolType.UNDERLINE to 3.6f
    )
    private val toolOpacities: MutableMap<AnnotationToolType, Float> = mutableMapOf(
        AnnotationToolType.PEN to 1.0f,
        AnnotationToolType.PENCIL to 0.86f,
        AnnotationToolType.HIGHLIGHTER to 0.26f, // Crystal-transparent so text stays 100% readable!
        AnnotationToolType.MARKER to 0.84f,
        AnnotationToolType.UNDERLINE to 0.92f
    )

    private val _activeTool = MutableStateFlow(AnnotationToolType.NONE)
    val activeTool: StateFlow<AnnotationToolType> = _activeTool.asStateFlow()

    private val _activeColorArgb = MutableStateFlow(0xFF1E3A8A.toInt())
    val activeColorArgb: StateFlow<Int> = _activeColorArgb.asStateFlow()

    private val _activeStrokeWidth = MutableStateFlow(4.4f)
    val activeStrokeWidth: StateFlow<Float> = _activeStrokeWidth.asStateFlow()

    private val _activeOpacity = MutableStateFlow(1.0f)
    val activeOpacity: StateFlow<Float> = _activeOpacity.asStateFlow()

    // Apple iPad Notes + Samsung Notes Pro Feature States
    private val autoCleanEngine = AutoCleanHandwritingEngine()
    val autoCleanStatusText: StateFlow<String> = autoCleanEngine.statusText
    val isAutoCleanDownloading: StateFlow<Boolean> = autoCleanEngine.isDownloadingModels

    private val _autoStraightHighlightEnabled = MutableStateFlow(true)
    val autoStraightHighlightEnabled: StateFlow<Boolean> = _autoStraightHighlightEnabled.asStateFlow()

    private val _autoCleanHandwritingEnabled = MutableStateFlow(false)
    val autoCleanHandwritingEnabled: StateFlow<Boolean> = _autoCleanHandwritingEnabled.asStateFlow()

    private val _autoCleanLanguage = MutableStateFlow(AutoCleanLanguageMode.AUTO)
    val autoCleanLanguage: StateFlow<AutoCleanLanguageMode> = _autoCleanLanguage.asStateFlow()

    private val _autoShapeSnapEnabled = MutableStateFlow(false)
    val autoShapeSnapEnabled: StateFlow<Boolean> = _autoShapeSnapEnabled.asStateFlow()

    private val _rulerOverlayVisible = MutableStateFlow(false)
    val rulerOverlayVisible: StateFlow<Boolean> = _rulerOverlayVisible.asStateFlow()

    private val _rulerAngleDeg = MutableStateFlow(0f)
    val rulerAngleDeg: StateFlow<Float> = _rulerAngleDeg.asStateFlow()

    private val _laserPointerEnabled = MutableStateFlow(false)
    val laserPointerEnabled: StateFlow<Boolean> = _laserPointerEnabled.asStateFlow()

    private val pendingAutoCleanStrokes = mutableListOf<TimedInkStroke>()
    private var pendingAutoCleanDocId: Long? = null
    private var pendingAutoCleanPage: Int = -1
    private var autoCleanDebounceJob: Job? = null

    private val _selectedAnnotationId = MutableStateFlow<Long?>(null)
    val selectedAnnotationId: StateFlow<Long?> = _selectedAnnotationId.asStateFlow()

    private val _hasUnsavedSessionEdits = MutableStateFlow(false)
    val hasUnsavedSessionEdits: StateFlow<Boolean> = _hasUnsavedSessionEdits.asStateFlow()

    private val _activeStampStyle = MutableStateFlow(StampStyle.APPROVED)
    val activeStampStyle: StateFlow<StampStyle> = _activeStampStyle.asStateFlow()

    private val _activeStampLabel = MutableStateFlow(StampStyle.APPROVED.defaultText)
    val activeStampLabel: StateFlow<String> = _activeStampLabel.asStateFlow()

    private val _activeStampIncludeDate = MutableStateFlow(true)
    val activeStampIncludeDate: StateFlow<Boolean> = _activeStampIncludeDate.asStateFlow()

    private val _activeCustomStampImagePath = MutableStateFlow<String?>(null)
    val activeCustomStampImagePath: StateFlow<String?> = _activeCustomStampImagePath.asStateFlow()

    private val _customStampFiles = MutableStateFlow<List<File>>(
        TransparentAssetProcessor.listCustomStampFiles(appContext)
    )
    val customStampFiles: StateFlow<List<File>> = _customStampFiles.asStateFlow()

    private val _activeSignatureId = MutableStateFlow<Long?>(null)
    val activeSignatureId: StateFlow<Long?> = _activeSignatureId.asStateFlow()

    private val undoStack = ArrayDeque<AnnotationEntity>()
    private val redoStack = ArrayDeque<AnnotationEntity>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // Text-to-Speech (TTS) Engine
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private val _isSpeakingTts = MutableStateFlow(false)
    val isSpeakingTts: StateFlow<Boolean> = _isSpeakingTts.asStateFlow()

    // Image-to-PDF & Scanner Workspace State
    private val _imageToPdfPages = MutableStateFlow<List<EditableImagePage>>(emptyList())
    val imageToPdfPages: StateFlow<List<EditableImagePage>> = _imageToPdfPages.asStateFlow()

    // Document-to-PDF Workspace State (restored synchronously from persistent session cache)
    private val _docToPdfTitle = MutableStateFlow(initialSession.docToPdfTitle)
    val docToPdfTitle: StateFlow<String> = _docToPdfTitle.asStateFlow()

    private val _docToPdfBody = MutableStateFlow(initialSession.docToPdfBody)
    val docToPdfBody: StateFlow<String> = _docToPdfBody.asStateFlow()

    init {
        // Mark session active so background process kill resumes cleanly without splash
        sessionCache.markCleanExit(false)

        // Seed initial editorial PDF books on first launch
        viewModelScope.launch {
            SampleLibraryGenerator.ensureSeeded(appContext, dao)
        }

        // Hydrate restored active document after OS process death (e.g. after switching across 3-4+ apps)
        if (initialSession.activeDocumentId != null &&
            (initialSession.screen == AppScreen.READER_EDITOR || initialSession.screen == AppScreen.PDF_MANAGEMENT_STUDIO)
        ) {
            viewModelScope.launch {
                val doc = dao.getDocumentById(initialSession.activeDocumentId)
                if (doc != null && File(doc.filePath).exists()) {
                    val isEncrypted = pdfEngine.isPdfPasswordProtected(File(doc.filePath))
                    val safePage = initialSession.pageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                    _currentPageIndex.value = safePage
                    if (isEncrypted) {
                        _requiresPasswordUnlock.value = true
                        _unlockedSessionFilePath.value = null
                    } else {
                        _requiresPasswordUnlock.value = false
                        _unlockedSessionFilePath.value = doc.filePath
                        refreshActiveDocumentAssistants(doc.filePath, safePage)
                    }
                } else {
                    _activeDocumentId.value = null
                    _currentScreen.value = AppScreen.DASHBOARD
                    persistSessionNow()
                }
            }
        }

        // Sync sound, haptics & instant Frame-0 settings mirror
        viewModelScope.launch {
            userSettings.collect { s ->
                sessionCache.saveSettingsMirror(s)
                soundEngine.masterSoundEnabled = s.masterSoundEnabled
                soundEngine.pageTurnSoundEnabled = s.pageTurnSoundEnabled
                soundEngine.pageTurnVolume = s.pageTurnVolume
                soundEngine.pencilSoundEnabled = s.pencilSoundEnabled
                soundEngine.penSoundEnabled = s.penSoundEnabled
                soundEngine.highlighterSoundEnabled = s.highlighterSoundEnabled
                soundEngine.eraserSoundEnabled = s.eraserSoundEnabled
                soundEngine.writingVolume = s.writingVolume
                soundEngine.hapticsEnabled = s.hapticsEnabled
            }
        }

        // Initialize Android TextToSpeech
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    isTtsReady = true
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoCleanDebounceJob?.cancel()
        autoCleanEngine.close()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }

    fun showBanner(message: String) {
        _statusBannerMessage.value = message
    }

    fun clearBanner() {
        _statusBannerMessage.value = null
    }

    fun persistSessionNow() {
        sessionCache.saveSession(
            screen = _currentScreen.value,
            activeDocumentId = _activeDocumentId.value,
            pageIndex = _currentPageIndex.value,
            dashboardSection = _dashboardSection.value,
            selectedFolder = _selectedFolderFilter.value,
            isFullScreenLocked = _isFullScreenLocked.value,
            docToPdfTitle = _docToPdfTitle.value,
            docToPdfBody = _docToPdfBody.value
        )
    }

    fun markCleanExitToLauncher() {
        persistSessionNow()
        sessionCache.markCleanExit(true)
    }

    fun setFullScreenLocked(locked: Boolean) {
        _isFullScreenLocked.value = locked
        persistSessionNow()
    }

    fun navigateToScreen(screen: AppScreen) {
        soundEngine.triggerHaptic(8L, 45)
        if (screen != AppScreen.READER_EDITOR) {
            stopTts()
            if (_isFullScreenLocked.value) {
                _isFullScreenLocked.value = false
            }
        }
        _currentScreen.value = screen
        persistSessionNow()
    }

    fun selectDashboardSection(section: DashboardSection) {
        soundEngine.triggerHaptic(8L, 45)
        _dashboardSection.value = section
        if (section != DashboardSection.FOLDERS) {
            _selectedFolderFilter.value = null
        }
        persistSessionNow()
    }

    fun selectFolderFilter(folder: String?) {
        soundEngine.triggerHaptic(8L, 45)
        _selectedFolderFilter.value = folder
        persistSessionNow()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ==================== UNIVERSAL DOCUMENT OPENER & INTENT HANDLER ====================

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return

        when (action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val mime = intent.type ?: appContext.contentResolver.getType(uri) ?: ""
                val name = pdfEngine.resolveDisplayName(uri) ?: "Document.pdf"
                if (mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)) {
                    importAndOpenPdfUri(uri)
                } else {
                    // Word / TXT / RTF document opened via Folio PDF
                    importExternalDocumentForConversion(uri)
                }
            }
            Intent.ACTION_SEND -> {
                val mime = intent.type ?: ""
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)

                when {
                    mime.contains("pdf", ignoreCase = true) && streamUri != null -> {
                        importAndOpenPdfUri(streamUri)
                    }
                    mime.startsWith("image/") && streamUri != null -> {
                        addImagesFromUris(listOf(streamUri))
                        _currentScreen.value = AppScreen.IMAGE_TO_PDF
                    }
                    !sharedText.isNullOrBlank() -> {
                        _docToPdfTitle.value = "Shared Document"
                        _docToPdfBody.value = sharedText
                        _currentScreen.value = AppScreen.DOC_TO_PDF
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                } ?: emptyList()

                if (uris.isNotEmpty()) {
                    val mime = intent.type ?: ""
                    if (mime.startsWith("image/")) {
                        addImagesFromUris(uris)
                        _currentScreen.value = AppScreen.IMAGE_TO_PDF
                    } else {
                        importAndOpenPdfUri(uris.first())
                    }
                }
            }
        }
    }

    fun importAndOpenPdfUri(uri: Uri, folderName: String = "Imported") {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val imported = pdfEngine.importExternalUriToInternalFile(uri)
            if (imported != null) {
                val (file, title) = imported
                val isEncrypted = pdfEngine.isPdfPasswordProtected(file)
                val pages = if (isEncrypted) 1 else pdfEngine.getPageCount(file)
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = title,
                        filePath = file.absolutePath,
                        folderName = folderName,
                        pageCount = pages,
                        currentPage = 0,
                        lastOpenedAt = System.currentTimeMillis(),
                        fileSizeBytes = file.length(),
                        isPasswordProtected = isEncrypted,
                        category = DocumentCategory.PDF.name,
                        coverColorHex = 0xFFEA580C
                    )
                )
                _isBusyProcessing.value = false
                openDocument(docId)
            } else {
                _isBusyProcessing.value = false
                showBanner("Unable to open selected document.")
            }
        }
    }

    fun openDocument(docId: Long,openInManagementStudio: Boolean = false) {
        viewModelScope.launch {
            val doc = dao.getDocumentById(docId) ?: return@launch
            val file = File(doc.filePath)
            val isEncrypted = pdfEngine.isPdfPasswordProtected(file)

            _activeDocumentId.value = docId
            _currentPageIndex.value = doc.currentPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
            _activeTool.value = AnnotationToolType.NONE
            _selectedAnnotationId.value = null
            _hasUnsavedSessionEdits.value = false
            _positionedTextLines.value = emptyList()
            _inPdfSearchResults.value = emptyList()
            undoStack.clear()
            redoStack.clear()
            _canUndo.value = false
            _canRedo.value = false

            val now = System.currentTimeMillis()
            dao.updateDocument(doc.copy(lastOpenedAt = now, isPasswordProtected = isEncrypted))
            dao.insertHistory(
                HistoryEntity(
                    documentId = doc.id,
                    documentTitle = doc.title,
                    pageIndex = _currentPageIndex.value,
                    totalPages = doc.pageCount,
                    actionLabel = if (openInManagementStudio) "Managed" else "Opened",
                    timestamp = now
                )
            )

            if (isEncrypted) {
                _requiresPasswordUnlock.value = true
                _unlockedSessionFilePath.value = null
            } else {
                _requiresPasswordUnlock.value = false
                _unlockedSessionFilePath.value = doc.filePath
                refreshActiveDocumentAssistants(doc.filePath, _currentPageIndex.value)
            }

            _currentScreen.value = if (openInManagementStudio) {
                AppScreen.PDF_MANAGEMENT_STUDIO
            } else {
                AppScreen.READER_EDITOR
            }
            persistSessionNow()
        }
    }

    fun unlockActiveDocumentWithPassword(password: String, permanentlyRemove: Boolean) {
        val doc = activeDocument.value ?: return
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val unlockedFile = pdfEngine.unlockPdfToTempOrInPlace(
                file = File(doc.filePath),
                password = password,
                overwriteInPlace = permanentlyRemove
            )
            _isBusyProcessing.value = false
            if (unlockedFile != null) {
                val realPageCount = pdfEngine.getPageCount(unlockedFile)
                _requiresPasswordUnlock.value = false
                _unlockedSessionFilePath.value = unlockedFile.absolutePath
                dao.updateDocument(
                    doc.copy(
                        pageCount = realPageCount,
                        isPasswordProtected = !permanentlyRemove
                    )
                )
                refreshActiveDocumentAssistants(unlockedFile.absolutePath, _currentPageIndex.value)
                showBanner(if (permanentlyRemove) "Password removed permanently." else "Document unlocked.")
            } else {
                showBanner("Incorrect password. Please try again.")
            }
        }
    }

    fun getEffectiveActiveFilePath(): String? {
        return _unlockedSessionFilePath.value ?: activeDocument.value?.filePath
    }

    private fun refreshActiveDocumentAssistants(filePath: String, pageIndex: Int) {
        viewModelScope.launch {
            _tocItems.value = pdfEngine.extractTableOfContents(filePath)
            _activeMetadata.value = pdfEngine.getDocumentMetadata(filePath)
            _currentPageSelectableText.value = pdfEngine.extractPageText(filePath, pageIndex)
            _positionedTextLines.value = pdfEngine.extractPositionedTextLines(filePath, pageIndex)
        }
    }

    fun setCurrentPage(newPageIndex: Int, playSound: Boolean = false, isFastTurn: Boolean = false) {
        val doc = activeDocument.value ?: return
        val clamped = newPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        if (clamped == _currentPageIndex.value && !playSound) return
        _currentPageIndex.value = clamped
        _selectedAnnotationId.value = null
        persistSessionNow()
        if (playSound) {
            soundEngine.playPageTurn(isFastTurn)
        }
        viewModelScope.launch {
            dao.updateDocument(
                doc.copy(
                    currentPage = clamped,
                    lastOpenedAt = System.currentTimeMillis()
                )
            )
            val path = getEffectiveActiveFilePath() ?: doc.filePath
            _currentPageSelectableText.value = pdfEngine.extractPageText(path, clamped)
            _positionedTextLines.value = pdfEngine.extractPositionedTextLines(path, clamped)
        }
    }

    // ==================== BOOKMARKS, SEARCH, TTS, & DOCUMENT ACTIONS ====================

    fun toggleStarDocument(doc: DocumentEntity) {
        soundEngine.triggerHaptic(10L, 60)
        viewModelScope.launch {
            dao.updateDocument(doc.copy(isStarred = !doc.isStarred))
        }
    }

    fun renameDocument(doc: DocumentEntity, newTitle: String, newFolder: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            dao.updateDocument(
                doc.copy(
                    title = newTitle.trim(),
                    folderName = newFolder.trim().ifBlank { "Library" }
                )
            )
            showBanner("Updated '${newTitle.trim()}'")
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            dao.deleteAllAnnotationsForDocument(doc.id)
            dao.deleteDocumentById(doc.id)
            runCatching { File(doc.filePath).delete() }
            if (_activeDocumentId.value == doc.id) {
                _activeDocumentId.value = null
                _currentScreen.value = AppScreen.DASHBOARD
            }
            showBanner("Deleted '${doc.title}'")
        }
    }

    fun toggleBookmarkOnCurrentPage(customLabel: String = "") {
        val doc = activeDocument.value ?: return
        val page = _currentPageIndex.value
        val existing = activeBookmarks.value.firstOrNull { it.pageIndex == page }
        soundEngine.triggerHaptic(12L, 70)
        viewModelScope.launch {
            if (existing != null && customLabel.isBlank()) {
                dao.deleteBookmarkById(existing.id)
                showBanner("Removed bookmark from page ${page + 1}")
            } else {
                val snippet = _currentPageSelectableText.value.lines().firstOrNull { it.isNotBlank() }?.take(60) ?: ""
                dao.insertBookmark(
                    BookmarkEntity(
                        id = existing?.id ?: 0L,
                        documentId = doc.id,
                        pageIndex = page,
                        title = customLabel.ifBlank { "Page ${page + 1} — ${doc.title}" },
                        noteSnippet = snippet
                    )
                )
                showBanner("Bookmarked page ${page + 1}")
            }
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            dao.deleteBookmarkById(bookmarkId)
        }
    }

    fun performInPdfSearch(query: String) {
        val path = getEffectiveActiveFilePath() ?: return
        viewModelScope.launch {
            _inPdfSearchResults.value = pdfEngine.searchInPdf(path, query)
        }
    }

    fun toggleTextToSpeech() {
        if (_isSpeakingTts.value) {
            stopTts()
            return
        }
        val textToRead = _currentPageSelectableText.value.ifBlank {
            "Page ${_currentPageIndex.value + 1} of ${activeDocument.value?.title ?: "Document"}."
        }
        if (isTtsReady && tts != null) {
            _isSpeakingTts.value = true
            tts?.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "folio_page_${_currentPageIndex.value}")
            showBanner("Reading page ${_currentPageIndex.value + 1} aloud…")
        } else {
            showBanner("Text-to-Speech engine initializing…")
        }
    }

    fun stopTts() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeakingTts.value = false
    }

    fun cycleOrientationLock(): Int {
        val next = (_orientationLockMode.value + 1) % 3
        _orientationLockMode.value = next
        val label = when (next) {
            1 -> "Orientation Locked: Portrait"
            2 -> "Orientation Locked: Landscape Open-Book"
            else -> "Orientation: Auto-Rotate"
        }
        showBanner(label)
        return next
    }

    // ==================== ANNOTATION EDITOR & UNDO / REDO ====================

    fun setActiveTool(tool: AnnotationToolType) {
        soundEngine.triggerHaptic(8L, 50)
        _activeTool.value = tool
        if (tool != AnnotationToolType.SELECT) {
            _selectedAnnotationId.value = null
        }
        // Disable laser pointer when picking an ink/annotation tool
        if (tool != AnnotationToolType.NONE && _laserPointerEnabled.value) {
            _laserPointerEnabled.value = false
        }
        // Independent per-tool color, nib size, and opacity memory (Pen != Pencil Graphite Ash!)
        toolColors[tool]?.let { _activeColorArgb.value = it }
        when (tool) {
            AnnotationToolType.HIGHLIGHTER -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 20.0f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.26f).coerceIn(0.14f, 0.34f)
            }
            AnnotationToolType.MARKER -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 12.0f
                _activeOpacity.value = toolOpacities[tool] ?: 0.84f
            }
            AnnotationToolType.PENCIL -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 3.4f
                _activeOpacity.value = toolOpacities[tool] ?: 0.86f
            }
            AnnotationToolType.PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 4.4f
                _activeOpacity.value = toolOpacities[tool] ?: 1.0f
            }
            AnnotationToolType.UNDERLINE -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 3.6f
                _activeOpacity.value = toolOpacities[tool] ?: 0.92f
            }
            else -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 4.5f
                _activeOpacity.value = toolOpacities[tool] ?: 1.0f
            }
        }
    }

    fun setActiveColor(colorArgb: Int) {
        soundEngine.triggerHaptic(6L, 40)
        _activeColorArgb.value = colorArgb
        val currentTool = _activeTool.value
        if (currentTool != AnnotationToolType.NONE && currentTool != AnnotationToolType.ERASER) {
            toolColors[currentTool] = colorArgb
        }
        // If an annotation is currently selected, update its color live
        val selId = _selectedAnnotationId.value
        if (selId != null) {
            val existing = activeAnnotations.value.firstOrNull { it.id == selId }
            if (existing != null) {
                updateAnnotation(existing.copy(colorArgb = colorArgb))
            }
        }
    }

    fun setActiveStrokeWidth(width: Float) {
        val clamped = width.coerceIn(1.5f, 36f)
        _activeStrokeWidth.value = clamped
        val currentTool = _activeTool.value
        if (currentTool != AnnotationToolType.NONE) {
            toolWidths[currentTool] = clamped
        }
    }

    fun setActiveOpacity(opacity: Float) {
        val currentTool = _activeTool.value
        val clamped = if (currentTool == AnnotationToolType.HIGHLIGHTER) {
            opacity.coerceIn(0.14f, 0.34f)
        } else {
            opacity.coerceIn(0.15f, 1.0f)
        }
        _activeOpacity.value = clamped
        if (currentTool != AnnotationToolType.NONE) {
            toolOpacities[currentTool] = clamped
        }
    }

    fun toggleAutoStraightHighlight() {
        soundEngine.triggerHaptic(8L, 45)
        val next = !_autoStraightHighlightEnabled.value
        _autoStraightHighlightEnabled.value = next
        showBanner(if (next) "Auto-Straight Highlight ON" else "Freehand Highlight ON")
    }

    fun toggleAutoCleanHandwriting() {
        soundEngine.triggerHaptic(10L, 60)
        val next = !_autoCleanHandwritingEnabled.value
        _autoCleanHandwritingEnabled.value = next
        if (next) {
            if (_activeTool.value != AnnotationToolType.PEN && _activeTool.value != AnnotationToolType.PENCIL) {
                setActiveTool(AnnotationToolType.PEN)
            }
            showBanner("Auto-Clean ON (${_autoCleanLanguage.value.shortLabel}) — Write anywhere to auto-type!")
            viewModelScope.launch {
                autoCleanEngine.ensureModelsReady(_autoCleanLanguage.value)
            }
        } else {
            autoCleanDebounceJob?.cancel()
            pendingAutoCleanStrokes.clear()
            showBanner("Auto-Clean OFF")
        }
    }

    fun setAutoCleanLanguage(mode: AutoCleanLanguageMode) {
        soundEngine.triggerHaptic(8L, 45)
        _autoCleanLanguage.value = mode
        if (_autoCleanHandwritingEnabled.value) {
            viewModelScope.launch {
                autoCleanEngine.ensureModelsReady(mode)
            }
        }
        showBanner("Auto-Clean Language: ${mode.displayName}")
    }

    fun toggleAutoShapeSnap() {
        soundEngine.triggerHaptic(8L, 45)
        val next = !_autoShapeSnapEnabled.value
        _autoShapeSnapEnabled.value = next
        showBanner(if (next) "iPad Auto-Shape Snap ON" else "Auto-Shape Snap OFF")
    }

    fun toggleRulerOverlay() {
        soundEngine.triggerHaptic(8L, 45)
        val next = !_rulerOverlayVisible.value
        _rulerOverlayVisible.value = next
        showBanner(if (next) "Interactive Ruler ON (Drag ruler or draw along edge)" else "Ruler Hidden")
    }

    fun setRulerAngle(deg: Float) {
        _rulerAngleDeg.value = ((deg % 180f) + 180f) % 180f
    }

    fun toggleLaserPointer() {
        soundEngine.triggerHaptic(8L, 45)
        val next = !_laserPointerEnabled.value
        _laserPointerEnabled.value = next
        if (next) {
            showBanner("Presentation Laser Pointer ON")
        } else {
            showBanner("Laser Pointer OFF")
        }
    }

    /**
     * Auto-Clean Bangla + English Handwriting-to-Typed-Font Pipeline:
     * Saves the live stroke immediately for silky zero-latency feedback, then after a natural 1.05s pause
     * converts the handwritten word/sentence into crisp computer-typed text aligned line-by-line!
     */
    fun submitAutoCleanStroke(
        annotation: AnnotationEntity,
        timedPoints: List<TimedInkPoint>
    ) {
        viewModelScope.launch {
            val insertedId = dao.insertAnnotation(annotation)
            val saved = annotation.copy(id = insertedId)
            undoStack.addLast(saved)
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }

            if (pendingAutoCleanDocId != annotation.documentId || pendingAutoCleanPage != annotation.pageIndex) {
                pendingAutoCleanStrokes.clear()
                pendingAutoCleanDocId = annotation.documentId
                pendingAutoCleanPage = annotation.pageIndex
            }
            pendingAutoCleanStrokes.add(TimedInkStroke(insertedId, timedPoints))

            autoCleanDebounceJob?.cancel()
            val targetDocId = annotation.documentId
            val targetPage = annotation.pageIndex
            val preferredColor = annotation.colorArgb
            autoCleanDebounceJob = viewModelScope.launch {
                delay(1050L)
                val batch = pendingAutoCleanStrokes.toList()
                if (batch.isEmpty()) return@launch
                pendingAutoCleanStrokes.clear()

                val recognized = autoCleanEngine.recognizeStrokes(batch, _autoCleanLanguage.value)
                if (recognized.isNullOrBlank()) {
                    return@launch
                }

                // Remove raw handwritten strokes and replace with clean computer-typed line
                val batchIds = batch.map { it.annotationId }.toSet()
                for (id in batchIds) {
                    dao.deleteAnnotationById(id)
                }
                undoStack.removeAll { it.id in batchIds }

                // Compute clean line-by-line placement (consistent margin & neat vertical rhythm)
                val writtenMinY = batch.flatMap { it.points }.minOfOrNull { it.yNorm } ?: 0.14f
                val existingTypedLines = activeAnnotations.value
                    .filter { it.pageIndex == targetPage && it.toolType == AnnotationToolType.TEXT.name }
                    .mapNotNull { ann -> ann.getPoints().firstOrNull()?.y }
                    .sorted()

                val lineSpacing = 0.048f
                val targetY = when {
                    existingTypedLines.isEmpty() -> writtenMinY.coerceIn(0.08f, 0.88f)
                    else -> {
                        val lastLineY = existingTypedLines.last()
                        // If user wrote anywhere close below/across the active block, stack cleanly line-by-line!
                        if (writtenMinY >= lastLineY - 0.08f && writtenMinY <= lastLineY + 0.18f) {
                            (lastLineY + lineSpacing).coerceAtMost(0.92f)
                        } else {
                            // User intentionally started a fresh paragraph further down or up on the page
                            writtenMinY.coerceIn(0.08f, 0.90f)
                        }
                    }
                }
                val cleanLeftX = 0.075f
                val typedColor = if (preferredColor == 0xFFFFFFFF.toInt() || preferredColor == 0xFFFDE047.toInt()) {
                    0xFF1C1E22.toInt()
                } else {
                    preferredColor
                }

                val typedAnn = AnnotationEntity(
                    documentId = targetDocId,
                    pageIndex = targetPage,
                    toolType = AnnotationToolType.TEXT.name,
                    colorArgb = typedColor,
                    strokeWidth = 14.5f,
                    opacity = 1.0f,
                    pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(cleanLeftX, targetY, 1.0f))),
                    textContent = recognized,
                    scaleFactor = 1.0f
                )
                val typedId = dao.insertAnnotation(typedAnn)
                undoStack.addLast(typedAnn.copy(id = typedId))
                _canUndo.value = undoStack.isNotEmpty()
                _hasUnsavedSessionEdits.value = true
                activeDocument.value?.let { doc ->
                    pdfEngine.clearCacheForFile(doc.filePath)
                }
                soundEngine.triggerHaptic(14L, 70)
                showBanner("Auto-Clean: $recognized")
            }
        }
    }

    /**
     * Samsung Notes-style 1-Tap "Straighten & Align Handwriting" across the active page.
     */
    fun alignCurrentPageHandwriting() {
        val doc = activeDocument.value ?: return
        val page = _currentPageIndex.value
        val pageAnns = activeAnnotations.value.filter { it.pageIndex == page }
        val aligned = SamsungHandwritingAligner.alignPageHandwriting(pageAnns)
        if (aligned.isEmpty()) {
            showBanner("Write with Pen or Pencil first to straighten & align lines.")
            return
        }
        viewModelScope.launch {
            for (ann in aligned) {
                dao.updateAnnotation(ann)
            }
            _hasUnsavedSessionEdits.value = true
            pdfEngine.clearCacheForFile(doc.filePath)
            soundEngine.triggerHaptic(18L, 85)
            showBanner("Aligned ${aligned.size} handwriting strokes neatly!")
        }
    }

    /**
     * Inserts a clean typed note, Math Notes solved equation, voice-dictated sentence, or Apple Notes checklist
     * cleanly line-by-line onto the current page.
     */
    fun insertCleanTypedNoteBlock(rawText: String, isChecklist: Boolean = false) {
        val doc = activeDocument.value ?: return
        val page = _currentPageIndex.value
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return

        viewModelScope.launch {
            val existingTypedYs = activeAnnotations.value
                .filter { it.pageIndex == page && it.toolType == AnnotationToolType.TEXT.name }
                .mapNotNull { it.getPoints().firstOrNull()?.y }
                .sorted()
            var nextY = if (existingTypedYs.isEmpty()) 0.11f else (existingTypedYs.last() + 0.048f).coerceAtMost(0.90f)
            val inkColor = if (_activeColorArgb.value == 0xFFFFFFFF.toInt() || _activeColorArgb.value == 0xFFFDE047.toInt()) {
                0xFF1C1E22.toInt()
            } else {
                _activeColorArgb.value
            }

            for (line in lines) {
                val formatted = if (isChecklist && !line.startsWith("☐") && !line.startsWith("☑")) {
                    "☐  $line"
                } else {
                    line
                }
                val ann = AnnotationEntity(
                    documentId = doc.id,
                    pageIndex = page,
                    toolType = AnnotationToolType.TEXT.name,
                    colorArgb = inkColor,
                    strokeWidth = 14.5f,
                    opacity = 1.0f,
                    pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(0.075f, nextY, 1.0f))),
                    textContent = formatted,
                    scaleFactor = 1.0f
                )
                val insertedId = dao.insertAnnotation(ann)
                undoStack.addLast(ann.copy(id = insertedId))
                nextY = (nextY + 0.048f).coerceAtMost(0.93f)
            }
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            pdfEngine.clearCacheForFile(doc.filePath)
            soundEngine.triggerHaptic(12L, 65)
            showBanner(if (isChecklist) "Added checklist to page ${page + 1}" else "Added typed note to page ${page + 1}")
        }
    }

    fun selectAnnotation(annotation: AnnotationEntity?) {
        _selectedAnnotationId.value = annotation?.id
    }

    fun commitAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch {
            val insertedId = dao.insertAnnotation(annotation)
            val saved = annotation.copy(id = insertedId)
            undoStack.addLast(saved)
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun updateAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch {
            dao.updateAnnotation(annotation)
            _hasUnsavedSessionEdits.value = true
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun scaleSelectedAnnotation(deltaScale: Float) {
        val selId = _selectedAnnotationId.value ?: return
        val existing = activeAnnotations.value.firstOrNull { it.id == selId } ?: return
        val newScale = (existing.scaleFactor * deltaScale).coerceIn(0.4f, 3.0f)
        updateAnnotation(existing.copy(scaleFactor = newScale))
    }

    fun eraseAnnotation(annotationId: Long) {
        val existing = activeAnnotations.value.firstOrNull { it.id == annotationId }
        viewModelScope.launch {
            dao.deleteAnnotationById(annotationId)
            if (_selectedAnnotationId.value == annotationId) {
                _selectedAnnotationId.value = null
            }
            if (existing != null) {
                redoStack.addLast(existing)
                _canRedo.value = true
                _hasUnsavedSessionEdits.value = true
            }
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun undoAnnotation() {
        if (undoStack.isEmpty()) return
        val last = undoStack.removeLast()
        soundEngine.triggerHaptic(10L, 55)
        viewModelScope.launch {
            dao.deleteAnnotationById(last.id)
            redoStack.addLast(last)
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = redoStack.isNotEmpty()
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun redoAnnotation() {
        if (redoStack.isEmpty()) return
        val restored = redoStack.removeLast()
        soundEngine.triggerHaptic(10L, 55)
        viewModelScope.launch {
            val newId = dao.insertAnnotation(restored.copy(id = 0))
            undoStack.addLast(restored.copy(id = newId))
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = redoStack.isNotEmpty()
            _hasUnsavedSessionEdits.value = true
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    // ==================== WPS STAMPS & HANDWRITTEN SIGNATURE LIBRARY ====================

    fun updateActiveStampConfig(style: StampStyle, label: String, includeDate: Boolean) {
        _activeCustomStampImagePath.value = null
        _activeStampStyle.value = style
        _activeStampLabel.value = label.ifBlank { style.defaultText }
        _activeStampIncludeDate.value = includeDate
        _activeColorArgb.value = style.defaultColorArgb
    }

    fun selectCustomImageStamp(imagePath: String) {
        _activeCustomStampImagePath.value = imagePath
        _activeTool.value = AnnotationToolType.STAMP
        soundEngine.triggerHaptic(8L, 50)
        showBanner("Transparent stamp ready. Tap page to place.")
    }

    fun onCustomStampImageSaved(file: File, label: String) {
        _customStampFiles.value = TransparentAssetProcessor.listCustomStampFiles(appContext)
        _activeCustomStampImagePath.value = file.absolutePath
        _activeTool.value = AnnotationToolType.STAMP
        soundEngine.triggerHaptic(12L, 65)
        showBanner("Saved transparent stamp '$label'. Tap page to place.")
    }

    fun deleteCustomStampImage(file: File) {
        val path = file.absolutePath
        TransparentAssetProcessor.deleteCustomAssetFile(path)
        pdfEngine.evictOverlayBitmap(path)
        if (_activeCustomStampImagePath.value == path) {
            _activeCustomStampImagePath.value = null
        }
        _customStampFiles.value = TransparentAssetProcessor.listCustomStampFiles(appContext)
    }

    fun saveUploadedImageSignature(label: String, imageFile: File) {
        viewModelScope.launch {
            val cleanLabel = label.trim().ifBlank { "Uploaded Signature" }
            val encoded = "${TransparentAssetProcessor.IMAGE_PREFIX}${imageFile.absolutePath}"
            val id = dao.insertSavedSignature(
                SavedSignatureEntity(
                    label = cleanLabel,
                    strokesEncoded = encoded,
                    colorArgb = 0xFF111827.toInt(),
                    strokeWidth = 4.5f
                )
            )
            _activeSignatureId.value = id
            _activeTool.value = AnnotationToolType.SIGNATURE
            soundEngine.triggerHaptic(12L, 65)
            showBanner("Saved transparent signature '$cleanLabel'. Tap page to place.")
        }
    }

    fun saveNewHandwrittenSignature(
        label: String,
        strokes: List<List<NormalizedPoint>>,
        colorArgb: Int,
        strokeWidth: Float = 4.5f
    ) {
        val nonEmpty = strokes.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return
        viewModelScope.launch {
            val encoded = NormalizedPoint.encodeMultiStrokes(nonEmpty)
            val id = dao.insertSavedSignature(
                SavedSignatureEntity(
                    label = label.trim().ifBlank { "My Signature" },
                    strokesEncoded = encoded,
                    colorArgb = colorArgb,
                    strokeWidth = strokeWidth
                )
            )
            _activeSignatureId.value = id
            _activeTool.value = AnnotationToolType.SIGNATURE
            showBanner("Saved signature '${label.trim().ifBlank { "My Signature" }}'. Tap page to place.")
        }
    }

    fun selectActiveSignature(signatureId: Long) {
        _activeSignatureId.value = signatureId
        _activeTool.value = AnnotationToolType.SIGNATURE
        soundEngine.triggerHaptic(8L, 50)
    }

    fun deleteSavedSignature(signatureId: Long) {
        val existing = savedSignatures.value.firstOrNull { it.id == signatureId }
        viewModelScope.launch {
            dao.deleteSavedSignature(signatureId)
            if (existing != null && TransparentAssetProcessor.isImageEncoded(existing.strokesEncoded)) {
                val path = TransparentAssetProcessor.extractImagePath(existing.strokesEncoded)
                TransparentAssetProcessor.deleteCustomAssetFile(path)
                pdfEngine.evictOverlayBitmap(path)
            }
            if (_activeSignatureId.value == signatureId) {
                _activeSignatureId.value = null
            }
        }
    }

    // ==================== EXIT SAVE ANNOTATED COPY & FLATTENING ====================

    fun flattenCurrentDocumentAnnotations(overwriteOriginal: Boolean, customCopyTitle: String? = null) {
        val doc = activeDocument.value ?: return
        val anns = activeAnnotations.value
        if (anns.isEmpty()) {
            showBanner("No annotations to save.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = pdfEngine.flattenAnnotationsToPdf(
                sourceFile = File(doc.filePath),
                allAnnotations = anns,
                overwriteOriginal = overwriteOriginal
            )
            if (outFile != null) {
                _hasUnsavedSessionEdits.value = false
                if (overwriteOriginal) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
                    _isBusyProcessing.value = false
                    showBanner("Saved annotations directly into '${doc.title}'.")
                } else {
                    val copyTitle = customCopyTitle?.trim()?.takeIf { it.isNotBlank() }
                        ?: "${doc.title} (Annotated)"
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = copyTitle,
                            filePath = outFile.absolutePath,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    _isBusyProcessing.value = false
                    openDocument(newId)
                    showBanner("Saved annotated copy '$copyTitle'.")
                }
            } else {
                _isBusyProcessing.value = false
                showBanner("Could not save annotated PDF.")
            }
        }
    }

    fun saveAnnotatedCopyAndExit(overwriteOriginal: Boolean, customCopyTitle: String? = null) {
        val doc = activeDocument.value ?: run {
            navigateToScreen(AppScreen.DASHBOARD)
            return
        }
        val anns = activeAnnotations.value
        if (anns.isEmpty()) {
            _hasUnsavedSessionEdits.value = false
            navigateToScreen(AppScreen.DASHBOARD)
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = pdfEngine.flattenAnnotationsToPdf(
                sourceFile = File(doc.filePath),
                allAnnotations = anns,
                overwriteOriginal = overwriteOriginal
            )
            _isBusyProcessing.value = false
            _hasUnsavedSessionEdits.value = false
            if (outFile != null) {
                if (overwriteOriginal) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
                    showBanner("Saved changes into '${doc.title}'")
                } else {
                    val copyTitle = customCopyTitle?.trim()?.takeIf { it.isNotBlank() }
                        ?: "${doc.title} (Annotated)"
                    dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = copyTitle,
                            filePath = outFile.absolutePath,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    showBanner("Saved new PDF copy '$copyTitle'")
                }
            } else {
                showBanner("Could not create annotated PDF copy.")
            }
            navigateToScreen(AppScreen.DASHBOARD)
        }
    }

    fun keepDraftAndExitReader() {
        _hasUnsavedSessionEdits.value = false
        navigateToScreen(AppScreen.DASHBOARD)
    }

    fun exportCurrentPageAsPng() {
        val doc = activeDocument.value ?: return
        val path = getEffectiveActiveFilePath() ?: doc.filePath
        val page = _currentPageIndex.value
        val pageAnns = activeAnnotations.value.filter { it.pageIndex == page }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val ok = pdfEngine.exportAndSharePageAsPng(
                filePath = path,
                pageIndex = page,
                annotations = pageAnns,
                title = doc.title
            )
            _isBusyProcessing.value = false
            if (!ok) showBanner("Unable to export page image.")
        }
    }

    // ==================== DIGITAL NOTEBOOK STUDIO ====================

    fun createNewDigitalNotebook(
        title: String,
        folderName: String,
        paperStyle: NotebookPaperStyle,
        pageSizeOption: PdfPageSizeOption,
        isLandscape: Boolean,
        initialPageCount: Int,
        coverColorHex: Long
    ) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val docsDir = File(appContext.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = title.trim().ifBlank { "Studio Notebook" }
            val fileName = "${cleanTitle.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")}_${System.currentTimeMillis() % 10000}.pdf"
            val targetFile = File(docsDir, fileName)

            withContext(Dispatchers.IO) {
                SampleLibraryGenerator.createNotebookBasePdf(
                    targetFile = targetFile,
                    title = cleanTitle,
                    pageCount = initialPageCount.coerceIn(1, 100),
                    paperStyle = paperStyle,
                    isLandscape = isLandscape,
                    pageSize = pageSizeOption.rect
                )
            }

            val docId = dao.insertDocument(
                DocumentEntity(
                    title = cleanTitle,
                    filePath = targetFile.absolutePath,
                    folderName = folderName.ifBlank { "Notebooks" },
                    pageCount = initialPageCount.coerceIn(1, 100),
                    currentPage = 0,
                    fileSizeBytes = targetFile.length(),
                    category = DocumentCategory.NOTEBOOK.name,
                    paperStyle = paperStyle.name,
                    isLandscape = isLandscape,
                    coverColorHex = coverColorHex
                )
            )
            _isBusyProcessing.value = false
            openDocument(docId)
            setActiveTool(AnnotationToolType.PEN)
            showBanner("Created notebook '$cleanTitle'")
        }
    }

    fun addPageToActiveNotebook() {
        val doc = activeDocument.value ?: return
        val style = runCatching { NotebookPaperStyle.valueOf(doc.paperStyle) }
            .getOrDefault(NotebookPaperStyle.CREAM_PAPER)
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val success = pdfEngine.appendNotebookPage(
                sourceFile = File(doc.filePath),
                paperStyle = style,
                isLandscape = doc.isLandscape
            )
            _isBusyProcessing.value = false
            if (success) {
                val newCount = doc.pageCount + 1
                dao.updateDocument(
                    doc.copy(
                        pageCount = newCount,
                        currentPage = newCount - 1,
                        fileSizeBytes = File(doc.filePath).length()
                    )
                )
                _currentPageIndex.value = newCount - 1
                showBanner("Added page $newCount to notebook")
            }
        }
    }

    // ==================== IMAGE TO PDF CONVERTER ====================

    fun addImagesFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val loaded = mutableListOf<EditableImagePage>()
            for (uri in uris) {
                val bmp = DocumentConverters.loadBitmapFromUri(appContext, uri)
                if (bmp != null) {
                    loaded.add(EditableImagePage(sourceUri = uri, rawBitmap = bmp))
                }
            }
            _imageToPdfPages.value = _imageToPdfPages.value + loaded
            _isBusyProcessing.value = false
        }
    }

    fun addCapturedCameraBitmap(
        bitmap: Bitmap,
        filterMode: ScannerFilterMode = ScannerFilterMode.ORIGINAL,
        autoEdgeCrop: Boolean = false
    ) {
        _imageToPdfPages.value = _imageToPdfPages.value + EditableImagePage(
            rawBitmap = bitmap,
            filterMode = filterMode,
            autoEdgeCrop = autoEdgeCrop
        )
    }

    fun applyFilterToAllImagePages(filterMode: ScannerFilterMode) {
        _imageToPdfPages.value = _imageToPdfPages.value.map { it.copy(filterMode = filterMode) }
        showBanner("Applied ${filterMode.displayName} to all ${_imageToPdfPages.value.size} pages")
    }

    fun applyAllEnhancementsToAllPages(source: EditableImagePage) {
        _imageToPdfPages.value = _imageToPdfPages.value.map {
            it.copy(
                filterMode = source.filterMode,
                brightness = source.brightness,
                contrast = source.contrast,
                sharpen = source.sharpen,
                autoEdgeCrop = source.autoEdgeCrop
            )
        }
        showBanner("Synced filter & lighting to all ${_imageToPdfPages.value.size} pages")
    }

    fun duplicateImagePage(page: EditableImagePage) {
        val current = _imageToPdfPages.value.toMutableList()
        val idx = current.indexOfFirst { it.id == page.id }
        val clone = page.copy(id = System.nanoTime())
        if (idx >= 0) {
            current.add(idx + 1, clone)
        } else {
            current.add(clone)
        }
        _imageToPdfPages.value = current
        showBanner("Duplicated page")
    }

    fun addSampleScannedImagePage() {
        val nextNum = _imageToPdfPages.value.size + 1
        val bmp = DocumentConverters.createSampleScannedPageBitmap(nextNum)
        _imageToPdfPages.value = _imageToPdfPages.value + EditableImagePage(rawBitmap = bmp)
    }

    fun updateEditableImagePage(updated: EditableImagePage) {
        _imageToPdfPages.value = _imageToPdfPages.value.map {
            if (it.id == updated.id) updated else it
        }
    }

    fun moveImagePage(index: Int, direction: Int) {
        val current = _imageToPdfPages.value.toMutableList()
        val target = index + direction
        if (index in current.indices && target in current.indices) {
            val item = current.removeAt(index)
            current.add(target, item)
            _imageToPdfPages.value = current
        }
    }

    fun removeImagePage(id: Long) {
        _imageToPdfPages.value = _imageToPdfPages.value.filterNot { it.id == id }
    }

    fun exportImagesToPdfDocument(
        title: String,
        pageSize: PdfPageSizeOption,
        margin: PdfMarginOption,
        isLandscape: Boolean,
        quality: PdfQualityOption
    ) {
        val pages = _imageToPdfPages.value
        if (pages.isEmpty()) {
            showBanner("Add at least one image first.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val cleanTitle = title.trim().ifBlank { "Image Scan PDF" }
            val outFile = DocumentConverters.convertImagesToPdf(
                context = appContext,
                pages = pages,
                outputTitle = cleanTitle,
                pageSizeOption = pageSize,
                marginOption = margin,
                isLandscape = isLandscape,
                qualityOption = quality
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = cleanTitle,
                        filePath = outFile.absolutePath,
                        folderName = "Scans & Images",
                        pageCount = pages.size,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        category = DocumentCategory.IMAGE_PDF.name,
                        coverColorHex = 0xFFD95D1E
                    )
                )
                _imageToPdfPages.value = emptyList()
                openDocument(docId)
                showBanner("Created '$cleanTitle' (${pages.size} pages)")
            } else {
                showBanner("Failed to convert images to PDF.")
            }
        }
    }

    // ==================== DOCUMENT TO PDF CONVERTER ====================

    fun updateDocToPdfTitle(title: String) {
        _docToPdfTitle.value = title
    }

    fun updateDocToPdfBody(body: String) {
        _docToPdfBody.value = body
    }

    fun importExternalDocumentForConversion(uri: Uri) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val fileName = pdfEngine.resolveDisplayName(uri) ?: "Document.txt"
            val extracted = DocumentConverters.extractTextFromDocumentUri(appContext, uri, fileName)
            _isBusyProcessing.value = false
            if (extracted.isNotBlank()) {
                _docToPdfTitle.value = fileName.substringBeforeLast(".")
                _docToPdfBody.value = extracted
                _currentScreen.value = AppScreen.DOC_TO_PDF
                showBanner("Loaded '$fileName' for PDF conversion")
            } else {
                showBanner("Could not extract readable text from '$fileName'")
            }
        }
    }

    fun convertDocumentTextToPdf(
        title: String,
        author: String,
        body: String,
        fontStyle: DocumentConverters.DocFontStyle,
        fontSizePt: Float,
        pageSize: PdfPageSizeOption,
        includePageNumbers: Boolean
    ) {
        if (body.isBlank()) {
            showBanner("Document content cannot be empty.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val cleanTitle = title.trim().ifBlank { "Converted Manuscript" }
            val outFile = DocumentConverters.convertDocumentTextToPdf(
                context = appContext,
                title = cleanTitle,
                author = author.trim().ifBlank { "Folio Author" },
                bodyText = body,
                fontStyle = fontStyle,
                fontSizePt = fontSizePt,
                pageSizeOption = pageSize,
                includePageNumbers = includePageNumbers
            )
            if (outFile != null) {
                val pageCount = pdfEngine.getPageCount(outFile)
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = cleanTitle,
                        filePath = outFile.absolutePath,
                        folderName = "Converted Docs",
                        pageCount = pageCount,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        category = DocumentCategory.DOC_PDF.name,
                        coverColorHex = 0xFF2563EB
                    )
                )
                _isBusyProcessing.value = false
                openDocument(docId)
                showBanner("Converted '$cleanTitle' ($pageCount pages)")
            } else {
                _isBusyProcessing.value = false
                showBanner("Conversion failed.")
            }
        }
    }

    // ==================== ADVANCED PDF MANAGEMENT STUDIO ====================

    fun applyPageReorderingAndRotations(
        doc: DocumentEntity,
        specs: List<PdfEngine.PageTransformSpec>,
        overwriteOriginal: Boolean,
        newTitle: String
    ) {
        if (specs.isEmpty()) {
            showBanner("Document must retain at least 1 page.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = pdfEngine.applyPageTransforms(
                sourceFile = File(doc.filePath),
                pageSpecs = specs,
                overwriteOriginal = overwriteOriginal,
                newTitleIfCopy = newTitle.ifBlank { "${doc.title} (Edited)" }
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                val pages = pdfEngine.getPageCount(outFile)
                if (overwriteOriginal) {
                    dao.updateDocument(
                        doc.copy(
                            pageCount = pages,
                            currentPage = 0,
                            fileSizeBytes = outFile.length()
                        )
                    )
                    openDocument(doc.id)
                    showBanner("Updated '${doc.title}' ($pages pages)")
                } else {
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = newTitle.ifBlank { "${doc.title} (Edited)" },
                            filePath = outFile.absolutePath,
                            pageCount = pages,
                            currentPage = 0,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    openDocument(newId)
                    showBanner("Saved '$newTitle' ($pages pages)")
                }
            }
        }
    }

    fun mergeSelectedDocuments(docIds: List<Long>, mergedTitle: String) {
        if (docIds.size < 2) {
            showBanner("Select at least 2 PDF documents to merge.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val files = docIds.mapNotNull { id ->
                dao.getDocumentById(id)?.filePath?.let { File(it) }?.takeIf { it.exists() }
            }
            val cleanTitle = mergedTitle.trim().ifBlank { "Merged Anthology" }
            val outFile = pdfEngine.mergePdfs(files, cleanTitle)
            if (outFile != null) {
                val pages = pdfEngine.getPageCount(outFile)
                val newId = dao.insertDocument(
                    DocumentEntity(
                        title = cleanTitle,
                        filePath = outFile.absolutePath,
                        folderName = "Merged PDFs",
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        category = DocumentCategory.PDF.name,
                        coverColorHex = 0xFFEA580C
                    )
                )
                _isBusyProcessing.value = false
                openDocument(newId)
                showBanner("Merged ${files.size} PDFs into '$cleanTitle' ($pages pages)")
            } else {
                _isBusyProcessing.value = false
                showBanner("Failed to merge selected PDFs.")
            }
        }
    }

    fun splitOrExtractPages(doc: DocumentEntity, selectedPages: List<Int>, outputTitle: String) {
        if (selectedPages.isEmpty()) {
            showBanner("Select at least 1 page to extract.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val cleanTitle = outputTitle.trim().ifBlank { "${doc.title} (Extracted)" }
            val outFile = pdfEngine.extractPagesToNewPdf(
                sourceFile = File(doc.filePath),
                selectedPageIndices = selectedPages.sorted(),
                outputTitle = cleanTitle
            )
            if (outFile != null) {
                val pages = pdfEngine.getPageCount(outFile)
                val newId = dao.insertDocument(
                    doc.copy(
                        id = 0,
                        title = cleanTitle,
                        filePath = outFile.absolutePath,
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        createdAt = System.currentTimeMillis(),
                        lastOpenedAt = System.currentTimeMillis()
                    )
                )
                _isBusyProcessing.value = false
                openDocument(newId)
                showBanner("Extracted $pages pages to '$cleanTitle'")
            } else {
                _isBusyProcessing.value = false
                showBanner("Failed to extract pages.")
            }
        }
    }

    fun stampWatermarkHeadersAndPageNumbers(
        doc: DocumentEntity,
        watermark: String,
        header: String,
        footer: String,
        includePageNumbers: Boolean,
        overwriteOriginal: Boolean
    ) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = pdfEngine.stampWatermarkAndHeaderFooter(
                sourceFile = File(doc.filePath),
                watermarkText = watermark.trim(),
                headerText = header.trim(),
                footerText = footer.trim(),
                includePageNumbers = includePageNumbers,
                overwriteOriginal = overwriteOriginal
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                if (overwriteOriginal) {
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
                    openDocument(doc.id)
                    showBanner("Applied watermark & numbering to '${doc.title}'")
                } else {
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = "${doc.title} (Stamped)",
                            filePath = outFile.absolutePath,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    openDocument(newId)
                    showBanner("Created stamped PDF '${doc.title} (Stamped)'")
                }
            } else {
                showBanner("Could not stamp PDF.")
            }
        }
    }

    fun reorganizeDocumentQuality(
        doc: DocumentEntity,
        targetDpi: Int,
        colorMode: PdfReorgColorMode,
        jpegQuality: Float,
        overwriteOriginal: Boolean
    ) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val originalSize = File(doc.filePath).length()
            val outFile = pdfEngine.reorganizePdfQuality(
                sourceFile = File(doc.filePath),
                targetDpi = targetDpi,
                colorMode = colorMode,
                jpegQuality = jpegQuality,
                overwriteOriginal = overwriteOriginal
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                val newSize = outFile.length()
                if (overwriteOriginal) {
                    dao.updateDocument(doc.copy(fileSizeBytes = newSize))
                    openDocument(doc.id)
                    showBanner("Reorganized '${doc.title}' (${targetDpi} DPI • ${formatBytes(originalSize)} → ${formatBytes(newSize)})")
                } else {
                    val suffix = when (colorMode) {
                        PdfReorgColorMode.BLACK_AND_WHITE -> "B&W ${targetDpi}DPI"
                        PdfReorgColorMode.GRAYSCALE -> "Gray ${targetDpi}DPI"
                        PdfReorgColorMode.ORIGINAL -> "${targetDpi}DPI"
                    }
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = "${doc.title} ($suffix)",
                            filePath = outFile.absolutePath,
                            fileSizeBytes = newSize,
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    openDocument(newId)
                    showBanner("Saved $suffix copy (${formatBytes(newSize)})")
                }
            } else {
                showBanner("Quality reorganization failed.")
            }
        }
    }

    fun protectDocumentWithPassword(doc: DocumentEntity, password: String, overwriteOriginal: Boolean) {
        if (password.isBlank()) {
            showBanner("Enter a non-empty password.")
            return
        }
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = pdfEngine.protectPdfWithPassword(
                sourceFile = File(doc.filePath),
                userPassword = password,
                overwriteOriginal = overwriteOriginal
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                if (overwriteOriginal) {
                    dao.updateDocument(
                        doc.copy(
                            isPasswordProtected = true,
                            fileSizeBytes = outFile.length()
                        )
                    )
                    showBanner("Encrypted '${doc.title}' with 128-bit password protection.")
                } else {
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = "${doc.title} (Protected)",
                            filePath = outFile.absolutePath,
                            isPasswordProtected = true,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    openDocument(newId)
                    showBanner("Saved password-protected PDF '${doc.title} (Protected)'")
                }
            } else {
                showBanner("Failed to encrypt PDF.")
            }
        }
    }

    fun shareDocument(doc: DocumentEntity) {
        pdfEngine.sharePdfDocument(File(doc.filePath), doc.title)
    }

    fun printDocument(activityContext: Context, doc: DocumentEntity) {
        pdfEngine.printPdfDocument(activityContext, File(doc.filePath), doc.title)
    }

    // ==================== PREFERENCES MUTATIONS ====================

    fun updateThemeMode(mode: FolioThemeMode) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun updateFollowSystemDark(follow: Boolean) {
        viewModelScope.launch { preferences.setFollowSystemDark(follow) }
    }

    fun toggleGridListView() {
        soundEngine.triggerHaptic(8L, 45)
        viewModelScope.launch { preferences.setGridView(!userSettings.value.isGridView) }
    }

    fun updateDocumentSortOrder(order: DocumentSortOrder) {
        soundEngine.triggerHaptic(8L, 45)
        viewModelScope.launch { preferences.setDocumentSortOrder(order) }
    }

    fun updateReadingLayout(mode: ReadingLayoutMode) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setReadingLayout(mode) }
    }

    fun updateLandscapeTwoPageSpread(enabled: Boolean) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setLandscapeTwoPageSpread(enabled) }
        showBanner(if (enabled) "Landscape: 2-Page Spread" else "Landscape: 1-Page Full Width")
    }

    fun updatePdfRenderQuality(quality: PdfRenderQuality) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setPdfRenderQuality(quality) }
        showBanner("Render Quality: ${quality.displayName}")
    }

    fun updateRefreshRateMode(mode: RefreshRateMode) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setRefreshRateMode(mode) }
        showBanner("Display Refresh Rate: ${mode.displayName}")
    }

    fun updateReaderFilter(mode: ReaderColorFilterMode) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setReaderFilter(mode) }
    }

    fun updatePageFitMode(mode: PageFitMode) {
        viewModelScope.launch { preferences.setPageFitMode(mode) }
    }

    fun updateBrightness(brightness: Float) {
        viewModelScope.launch { preferences.setBrightness(brightness) }
    }

    fun updateMasterSound(enabled: Boolean) {
        soundEngine.masterSoundEnabled = enabled
        soundEngine.triggerHaptic(10L, 55)
        viewModelScope.launch { preferences.setMasterSoundEnabled(enabled) }
        showBanner(if (enabled) "App Sounds: ON" else "App Sounds: MUTED")
    }

    fun updatePageTurnSound(enabled: Boolean, volume: Float) {
        viewModelScope.launch { preferences.setPageTurnSound(enabled, volume) }
    }

    fun updateWritingSounds(
        pencil: Boolean,
        pen: Boolean,
        highlighter: Boolean,
        eraser: Boolean,
        volume: Float
    ) {
        viewModelScope.launch {
            preferences.setWritingSounds(pencil, pen, highlighter, eraser, volume)
        }
    }

    fun updateHaptics(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
    }

    fun updateStylusPalmRejection(enabled: Boolean) {
        viewModelScope.launch { preferences.setStylusPalmRejection(enabled) }
    }

    fun clearReadingHistory() {
        viewModelScope.launch {
            dao.clearAllHistory()
            showBanner("Cleared reading history")
        }
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            return String.format(Locale.US, "%.2f MB", mb)
        }
    }
}
