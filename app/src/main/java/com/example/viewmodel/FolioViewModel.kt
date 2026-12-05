package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.converter.CompressInputItem
import com.example.converter.CompressMediaType
import com.example.converter.CompressionResult
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.PdfMarginOption
import com.example.converter.PdfPageSizeOption
import com.example.converter.PdfQualityOption
import com.example.converter.ScannerFilterMode
import com.example.converter.UniversalCompressionEngine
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
import com.example.core.database.InkGradientPreset
import com.example.core.database.NormalizedPoint
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.PageFitMode
import com.example.core.database.PdfRenderQuality
import com.example.core.database.PencilGrade
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.ReadingLayoutMode
import com.example.core.database.RefreshRateMode
import com.example.core.database.SavedSignatureEntity
import com.example.core.database.StampFrameShape
import com.example.core.database.StampStyle
import com.example.core.database.StickyNotePayload
import com.example.core.database.TextEditPayload
import com.example.core.database.UserSettingsState
import com.example.core.sound.PhysicalSoundEngine
import com.example.editor.AutoCleanHandwritingEngine
import com.example.editor.AutoCleanLanguageMode
import com.example.editor.FolioClipboardItem
import com.example.editor.FolioClipboardTransform
import com.example.editor.GeometryBoxPhysics
import com.example.editor.GeometryToolShape
import com.example.editor.RulerMeasureUnit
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
import com.example.word.WordDocEngine
import com.example.word.WordDocTemplates
import com.example.word.WordDocumentData
import com.example.word.WordParagraph
import com.example.word.WordTemplateKind
import com.example.lab.export.LabExportBridge
import com.example.lab.models.LabExperimentReport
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
    PDF_MANAGEMENT_STUDIO,
    UNIVERSAL_COMPRESSOR,
    WORD_STUDIO,
    SCIENCE_ICT_LAB
}

enum class DashboardSection(val title: String) {
    RECENT("Recent"),
    ALL_PDFS("All PDFs"),
    NOTES("Note"),
    STARRED("Starred"),
    FOLDERS("Folders"),
    COMPRESSOR("Compress"),
    SCIENCE_LAB("Sci Lab"),
    HISTORY("History")
}

enum class SplitPdfPane {
    PRIMARY,
    SECONDARY
}

@OptIn(ExperimentalCoroutinesApi::class)
class FolioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val dao = database.folioDao()
    val preferences = FolioPreferences(appContext)
    val sessionCache = FolioSessionCache(appContext)
    val pdfEngine = PdfEngine(appContext)
    val compressionEngine = UniversalCompressionEngine(appContext, pdfEngine)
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

    // Dual-PDF Side-by-Side Split-Screen State
    private val _isSplitPdfMode = MutableStateFlow(false)
    val isSplitPdfMode: StateFlow<Boolean> = _isSplitPdfMode.asStateFlow()

    private val _activeSplitPane = MutableStateFlow(SplitPdfPane.PRIMARY)
    val activeSplitPane: StateFlow<SplitPdfPane> = _activeSplitPane.asStateFlow()

    private val _secondaryDocumentId = MutableStateFlow<Long?>(null)
    val secondaryDocumentId: StateFlow<Long?> = _secondaryDocumentId.asStateFlow()

    val secondaryDocument: StateFlow<DocumentEntity?> = _secondaryDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeDocumentById(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val secondaryAnnotations: StateFlow<List<AnnotationEntity>> = _secondaryDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeAnnotationsForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val secondaryBookmarks: StateFlow<List<BookmarkEntity>> = _secondaryDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeBookmarksForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _secondaryPageIndex = MutableStateFlow(0)
    val secondaryPageIndex: StateFlow<Int> = _secondaryPageIndex.asStateFlow()

    private val _secondaryRequiresPasswordUnlock = MutableStateFlow(false)
    val secondaryRequiresPasswordUnlock: StateFlow<Boolean> = _secondaryRequiresPasswordUnlock.asStateFlow()

    private val _secondaryUnlockedFilePath = MutableStateFlow<String?>(null)
    val secondaryUnlockedFilePath: StateFlow<String?> = _secondaryUnlockedFilePath.asStateFlow()

    private val _secondaryPositionedTextLines = MutableStateFlow<List<PositionedTextLine>>(emptyList())
    val secondaryPositionedTextLines: StateFlow<List<PositionedTextLine>> = _secondaryPositionedTextLines.asStateFlow()

    private var secondaryPageAssistJob: Job? = null

    // Reader Features State (TOC, Search in PDF, Extracted Page Text, Positioned Lines, Metadata, TTS, Orientation Lock)
    private val _tocItems = MutableStateFlow<List<TocItem>>(emptyList())
    val tocItems: StateFlow<List<TocItem>> = _tocItems.asStateFlow()

    private val _inPdfSearchResults = MutableStateFlow<List<PdfSearchResult>>(emptyList())
    val inPdfSearchResults: StateFlow<List<PdfSearchResult>> = _inPdfSearchResults.asStateFlow()

    private val _currentPageSelectableText = MutableStateFlow("")
    val currentPageSelectableText: StateFlow<String> = _currentPageSelectableText.asStateFlow()

    private val _positionedTextLines = MutableStateFlow<List<PositionedTextLine>>(emptyList())
    val positionedTextLines: StateFlow<List<PositionedTextLine>> = _positionedTextLines.asStateFlow()

    private val _rightPositionedTextLines = MutableStateFlow<List<PositionedTextLine>>(emptyList())
    val rightPositionedTextLines: StateFlow<List<PositionedTextLine>> = _rightPositionedTextLines.asStateFlow()

    private val _activeMetadata = MutableStateFlow<PdfMetadataInfo?>(null)
    val activeMetadata: StateFlow<PdfMetadataInfo?> = _activeMetadata.asStateFlow()

    private val _orientationLockMode = MutableStateFlow(0) // 0 = Auto, 1 = Portrait Lock, 2 = Landscape Lock
    val orientationLockMode: StateFlow<Int> = _orientationLockMode.asStateFlow()

    // Editor, Independent Per-Tool Color/Nib Memory, Pro Notepad Features, Stamps & Signatures
    private val toolColors: MutableMap<AnnotationToolType, Int> = mutableMapOf(
        AnnotationToolType.PEN to 0xFF1E3A8A.toInt(),           // Midnight Navy Ink
        AnnotationToolType.PINPOINT_PEN to 0xFF0F172A.toInt(),  // Technical Micro Carbon
        AnnotationToolType.BALLPOINT_PEN to 0xFF1D4ED8.toInt(), // Classic Royal Ballpoint
        AnnotationToolType.GEL_PEN to 0xFF0284C7.toInt(),       // Rich Smooth Gel Ink
        AnnotationToolType.ROLLERBALL_PEN to 0xFF1E293B.toInt(),// Deep Liquid Roller
        AnnotationToolType.FOUNTAIN_PEN to 0xFF312E81.toInt(),  // Imperial Indigo Quill
        AnnotationToolType.BRUSH_PEN to 0xFF7C3AED.toInt(),     // Expressive Brush Ink
        AnnotationToolType.PENCIL to 0xFF555B64.toInt(),        // Authentic Physical Graphite Ash
        AnnotationToolType.HIGHLIGHTER to 0xFFFDE047.toInt(),   // Luminous Neon Yellow
        AnnotationToolType.MARKER to 0xFFEA580C.toInt(),        // Burnt Orange Marker
        AnnotationToolType.UNDERLINE to 0xFFE11D48.toInt(),     // Crimson Red
        AnnotationToolType.LINE to 0xFF2563EB.toInt(),          // Royal Blue
        AnnotationToolType.ARROW to 0xFF2563EB.toInt(),
        AnnotationToolType.RECTANGLE to 0xFF2563EB.toInt(),
        AnnotationToolType.CIRCLE to 0xFF2563EB.toInt(),
        AnnotationToolType.TEXT to 0xFF1C1E22.toInt(),
        AnnotationToolType.STICKY_NOTE to 0xFFFEF08A.toInt()
    )
    private val toolWidths: MutableMap<AnnotationToolType, Float> = mutableMapOf(
        AnnotationToolType.PEN to 4.4f,
        AnnotationToolType.PINPOINT_PEN to 1.8f,
        AnnotationToolType.BALLPOINT_PEN to 2.9f,
        AnnotationToolType.GEL_PEN to 4.2f,
        AnnotationToolType.ROLLERBALL_PEN to 3.8f,
        AnnotationToolType.FOUNTAIN_PEN to 5.4f,
        AnnotationToolType.BRUSH_PEN to 8.5f,
        AnnotationToolType.PENCIL to 3.4f,
        AnnotationToolType.HIGHLIGHTER to 20.0f,
        AnnotationToolType.MARKER to 12.0f,
        AnnotationToolType.UNDERLINE to 3.6f,
        AnnotationToolType.ERASER to 16.0f
    )
    private val toolOpacities: MutableMap<AnnotationToolType, Float> = mutableMapOf(
        AnnotationToolType.PEN to 1.0f,
        AnnotationToolType.PINPOINT_PEN to 0.96f,
        AnnotationToolType.BALLPOINT_PEN to 0.90f,
        AnnotationToolType.GEL_PEN to 1.0f,
        AnnotationToolType.ROLLERBALL_PEN to 0.98f,
        AnnotationToolType.FOUNTAIN_PEN to 1.0f,
        AnnotationToolType.BRUSH_PEN to 0.95f,
        AnnotationToolType.PENCIL to 0.86f,
        AnnotationToolType.HIGHLIGHTER to 0.90f, // 10% transparency (90% opacity under MULTIPLY so text stays sharp!)
        AnnotationToolType.MARKER to 0.84f,
        AnnotationToolType.UNDERLINE to 0.92f
    )

    private val _activeTool = MutableStateFlow(AnnotationToolType.NONE)
    val activeTool: StateFlow<AnnotationToolType> = _activeTool.asStateFlow()

    private val _activePencilGrade = MutableStateFlow(PencilGrade.B2)
    val activePencilGrade: StateFlow<PencilGrade> = _activePencilGrade.asStateFlow()

    private val _activeColorArgb = MutableStateFlow(0xFF1E3A8A.toInt())
    val activeColorArgb: StateFlow<Int> = _activeColorArgb.asStateFlow()

    private val _activeGradientId = MutableStateFlow<String?>(null)
    val activeGradientId: StateFlow<String?> = _activeGradientId.asStateFlow()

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

    private val _geometryShape = MutableStateFlow(GeometryToolShape.RULER)
    val geometryShape: StateFlow<GeometryToolShape> = _geometryShape.asStateFlow()

    private val _rulerUnit = MutableStateFlow(RulerMeasureUnit.CM)
    val rulerUnit: StateFlow<RulerMeasureUnit> = _rulerUnit.asStateFlow()

    private val _rulerTransparency = MutableStateFlow(0.28f)
    val rulerTransparency: StateFlow<Float> = _rulerTransparency.asStateFlow()

    private val _rulerScale = MutableStateFlow(1.0f)
    val rulerScale: StateFlow<Float> = _rulerScale.asStateFlow()

    private val _laserPointerEnabled = MutableStateFlow(false)
    val laserPointerEnabled: StateFlow<Boolean> = _laserPointerEnabled.asStateFlow()

    private val pendingAutoCleanStrokes = mutableListOf<TimedInkStroke>()
    private var pendingAutoCleanDocId: Long? = null
    private var pendingAutoCleanPage: Int = -1
    private var autoCleanDebounceJob: Job? = null

    private val _selectedAnnotationId = MutableStateFlow<Long?>(null)
    val selectedAnnotationId: StateFlow<Long?> = _selectedAnnotationId.asStateFlow()

    // Universal Cross-Page & Cross-Document Clipboard + PDF Region Selection
    private val _selectedPdfRegionRect = MutableStateFlow<RectF?>(null)
    val selectedPdfRegionRect: StateFlow<RectF?> = _selectedPdfRegionRect.asStateFlow()

    private val _multiSelectedAnnotationIds = MutableStateFlow<Set<Long>>(emptySet())
    val multiSelectedAnnotationIds: StateFlow<Set<Long>> = _multiSelectedAnnotationIds.asStateFlow()

    private val _clipboardHistory = MutableStateFlow<List<FolioClipboardItem>>(emptyList())
    val clipboardHistory: StateFlow<List<FolioClipboardItem>> = _clipboardHistory.asStateFlow()

    private val _activeClipboardItem = MutableStateFlow<FolioClipboardItem?>(null)
    val activeClipboardItem: StateFlow<FolioClipboardItem?> = _activeClipboardItem.asStateFlow()

    private val _isTapToPasteArmed = MutableStateFlow(false)
    val isTapToPasteArmed: StateFlow<Boolean> = _isTapToPasteArmed.asStateFlow()

    private val _hasUnsavedSessionEdits = MutableStateFlow(false)
    val hasUnsavedSessionEdits: StateFlow<Boolean> = _hasUnsavedSessionEdits.asStateFlow()

    // Session Snapshot for 1-Tap "Discard Changes" when exiting PDF or Notebook after accidental edits
    private var sessionSnapshotDocId: Long? = null
    private var sessionInitialAnnotations: List<AnnotationEntity>? = null

    // Debounced PDFBox text-extraction job so rapid page swipes & Notepad writing NEVER lag!
    private var pageAssistJob: Job? = null

    private val _activeStampStyle = MutableStateFlow(StampStyle.APPROVED)
    val activeStampStyle: StateFlow<StampStyle> = _activeStampStyle.asStateFlow()

    private val _activeStampLabel = MutableStateFlow(StampStyle.APPROVED.defaultText)
    val activeStampLabel: StateFlow<String> = _activeStampLabel.asStateFlow()

    private val _activeStampIncludeDate = MutableStateFlow(true)
    val activeStampIncludeDate: StateFlow<Boolean> = _activeStampIncludeDate.asStateFlow()

    private val _activeStampFrameShape = MutableStateFlow(StampFrameShape.RECTANGLE)
    val activeStampFrameShape: StateFlow<StampFrameShape> = _activeStampFrameShape.asStateFlow()

    private val _activeStampCustomColorArgb = MutableStateFlow<Int?>(null)
    val activeStampCustomColorArgb: StateFlow<Int?> = _activeStampCustomColorArgb.asStateFlow()

    private val _activeCustomStampImagePath = MutableStateFlow<String?>(null)
    val activeCustomStampImagePath: StateFlow<String?> = _activeCustomStampImagePath.asStateFlow()

    private val _customStampFiles = MutableStateFlow<List<File>>(
        TransparentAssetProcessor.listCustomStampFiles(appContext)
    )
    val customStampFiles: StateFlow<List<File>> = _customStampFiles.asStateFlow()

    private val _activeSignatureId = MutableStateFlow<Long?>(null)
    val activeSignatureId: StateFlow<Long?> = _activeSignatureId.asStateFlow()

    private sealed class UndoEntry {
        data class Insert(val items: List<AnnotationEntity>) : UndoEntry()
        data class Delete(val items: List<AnnotationEntity>) : UndoEntry()
        data class Update(
            val before: List<AnnotationEntity>,
            val after: List<AnnotationEntity>
        ) : UndoEntry()
        data class PartialErase(
            val removedOriginals: List<AnnotationEntity>,
            val insertedFragments: List<AnnotationEntity>
        ) : UndoEntry()
    }

    private val undoStack = ArrayDeque<UndoEntry>()
    private val redoStack = ArrayDeque<UndoEntry>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private fun invalidateCacheForAnnotationEdit(docId: Long, pageIndex: Int? = null) {
        val activeDoc = activeDocument.value
        if (activeDoc != null && activeDoc.id == docId) {
            pdfEngine.invalidateComposedPageCaches(activeDoc.filePath, pageIndex)
            _unlockedSessionFilePath.value?.let { unlockedPath ->
                pdfEngine.invalidateComposedPageCaches(unlockedPath, pageIndex)
            }
        }
        val secDoc = secondaryDocument.value
        if (secDoc != null && secDoc.id == docId) {
            pdfEngine.invalidateComposedPageCaches(secDoc.filePath, pageIndex)
            _secondaryUnlockedFilePath.value?.let { unlockedPath ->
                pdfEngine.invalidateComposedPageCaches(unlockedPath, pageIndex)
            }
        }
    }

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

        // Remove any previously seeded demo PDFs before restoring an active session
        viewModelScope.launch {
            SampleLibraryGenerator.removeSeededDemoDocuments(appContext, dao)

            // Hydrate restored active document after OS process death (e.g. after switching across 3-4+ apps)
            if (initialSession.activeDocumentId != null &&
                (initialSession.screen == AppScreen.READER_EDITOR ||
                    initialSession.screen == AppScreen.PDF_MANAGEMENT_STUDIO ||
                    initialSession.screen == AppScreen.WORD_STUDIO)
            ) {
                val doc = dao.getDocumentById(initialSession.activeDocumentId)
                if (doc != null && File(doc.filePath).exists()) {
                    if (doc.category == DocumentCategory.WORD_DOC.name || initialSession.screen == AppScreen.WORD_STUDIO) {
                        val loadedWord = withContext(Dispatchers.IO) {
                            WordDocEngine.loadWordDocJson(File(doc.filePath))
                        }
                        if (loadedWord != null) {
                            _activeWordDocId.value = doc.id
                            _activeWordDoc.value = loadedWord
                            _currentScreen.value = AppScreen.WORD_STUDIO
                        } else {
                            _currentScreen.value = AppScreen.DASHBOARD
                            persistSessionNow()
                        }
                    } else {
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
        val persistedDocId = if (_currentScreen.value == AppScreen.WORD_STUDIO) {
            _activeWordDocId.value
        } else {
            _activeDocumentId.value
        }
        sessionCache.saveSession(
            screen = _currentScreen.value,
            activeDocumentId = persistedDocId,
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
            if (_isSplitPdfMode.value) {
                _isSplitPdfMode.value = false
                _activeSplitPane.value = SplitPdfPane.PRIMARY
                _secondaryDocumentId.value = null
                _secondaryUnlockedFilePath.value = null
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
                    // Word / DOCX / DOC / TXT / RTF document opened directly in Word Studio
                    importWordFileToStudio(uri)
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
            if (doc.category == DocumentCategory.WORD_DOC.name && !openInManagementStudio) {
                openWordDocument(docId)
                return@launch
            }
            val file = File(doc.filePath)
            val isEncrypted = pdfEngine.isPdfPasswordProtected(file)

            _isSplitPdfMode.value = false
            _activeSplitPane.value = SplitPdfPane.PRIMARY
            _secondaryDocumentId.value = null
            _secondaryUnlockedFilePath.value = null
            _secondaryRequiresPasswordUnlock.value = false
            _secondaryPositionedTextLines.value = emptyList()

            val initialAnns = dao.getAllAnnotationsForDocumentSync(docId)
            undoStack.clear()
            redoStack.clear()
            _canUndo.value = false
            _canRedo.value = false
            _activeTool.value = AnnotationToolType.NONE
            _selectedAnnotationId.value = null
            _selectedPdfRegionRect.value = null
            _multiSelectedAnnotationIds.value = emptySet()
            _isTapToPasteArmed.value = false
            _hasUnsavedSessionEdits.value = false
            sessionSnapshotDocId = docId
            sessionInitialAnnotations = initialAnns
            _positionedTextLines.value = emptyList()
            _inPdfSearchResults.value = emptyList()
            _currentPageIndex.value = doc.currentPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
            _activeDocumentId.value = docId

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
        pageAssistJob?.cancel()
        pageAssistJob = viewModelScope.launch {
            // Let primary PdfRenderer page bitmap finish first so page open & swipe feel instantaneous!
            delay(180L)
            val isNotebook = activeDocument.value?.category == DocumentCategory.NOTEBOOK.name
            if (isNotebook) {
                _tocItems.value = emptyList()
                _currentPageSelectableText.value = ""
                _positionedTextLines.value = emptyList()
                _rightPositionedTextLines.value = emptyList()
                return@launch
            }
            _tocItems.value = pdfEngine.extractTableOfContents(filePath)
            _activeMetadata.value = pdfEngine.getDocumentMetadata(filePath)
            _currentPageSelectableText.value = pdfEngine.extractPageText(filePath, pageIndex)
            _positionedTextLines.value = pdfEngine.extractPositionedTextLines(filePath, pageIndex)
            val totalP = activeDocument.value?.pageCount ?: 0
            _rightPositionedTextLines.value = if (pageIndex + 1 < totalP) {
                pdfEngine.extractPositionedTextLines(filePath, pageIndex + 1)
            } else {
                emptyList()
            }
        }
    }

    fun setCurrentPage(newPageIndex: Int, playSound: Boolean = false, isFastTurn: Boolean = false) {
        val doc = activeDocument.value ?: return
        val clamped = newPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        if (clamped == _currentPageIndex.value && !playSound) return
        _currentPageIndex.value = clamped
        _selectedAnnotationId.value = null
        _selectedPdfRegionRect.value = null
        _multiSelectedAnnotationIds.value = emptySet()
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
        }
        // Debounced background text extraction (skips intermediate pages during fast swipes & skips Notebooks!)
        pageAssistJob?.cancel()
        if (doc.category != DocumentCategory.NOTEBOOK.name) {
            val path = getEffectiveActiveFilePath() ?: doc.filePath
            pageAssistJob = viewModelScope.launch {
                delay(240L)
                _currentPageSelectableText.value = pdfEngine.extractPageText(path, clamped)
                _positionedTextLines.value = pdfEngine.extractPositionedTextLines(path, clamped)
                _rightPositionedTextLines.value = if (clamped + 1 < doc.pageCount) {
                    pdfEngine.extractPositionedTextLines(path, clamped + 1)
                } else {
                    emptyList()
                }
            }
        } else {
            _positionedTextLines.value = emptyList()
            _rightPositionedTextLines.value = emptyList()
        }
    }

    // ==================== DUAL-PDF SIDE-BY-SIDE SPLIT-SCREEN ENGINE ====================

    fun getEffectiveSecondaryFilePath(): String? {
        return _secondaryUnlockedFilePath.value ?: secondaryDocument.value?.filePath
    }

    fun openSecondaryDocumentForSplit(docId: Long) {
        viewModelScope.launch {
            val doc = dao.getDocumentById(docId) ?: return@launch
            if (doc.category == DocumentCategory.WORD_DOC.name) {
                showBanner("Select a PDF or Notebook for Split View.")
                return@launch
            }
            val file = File(doc.filePath)
            val isEncrypted = pdfEngine.isPdfPasswordProtected(file)
            val safePage = doc.currentPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
            _secondaryPageIndex.value = safePage
            _secondaryDocumentId.value = docId
            _secondaryPositionedTextLines.value = emptyList()
            _isSplitPdfMode.value = true
            _activeSplitPane.value = SplitPdfPane.SECONDARY
            _selectedAnnotationId.value = null
            _selectedPdfRegionRect.value = null
            _multiSelectedAnnotationIds.value = emptySet()

            if (isEncrypted) {
                _secondaryRequiresPasswordUnlock.value = true
                _secondaryUnlockedFilePath.value = null
            } else {
                _secondaryRequiresPasswordUnlock.value = false
                _secondaryUnlockedFilePath.value = doc.filePath
                refreshSecondaryAssistants(doc.filePath, safePage, doc.category == DocumentCategory.NOTEBOOK.name)
            }

            val now = System.currentTimeMillis()
            dao.updateDocument(doc.copy(lastOpenedAt = now, isPasswordProtected = isEncrypted))
            dao.insertHistory(
                HistoryEntity(
                    documentId = doc.id,
                    documentTitle = doc.title,
                    pageIndex = safePage,
                    totalPages = doc.pageCount,
                    actionLabel = "Split View",
                    timestamp = now
                )
            )
            if (_currentScreen.value != AppScreen.READER_EDITOR) {
                _currentScreen.value = AppScreen.READER_EDITOR
                persistSessionNow()
            }
            soundEngine.triggerHaptic(14L, 70)
            showBanner("Split View: '${doc.title}' opened side-by-side")
        }
    }

    fun unlockSecondaryDocumentWithPassword(password: String, permanentlyRemove: Boolean) {
        val doc = secondaryDocument.value ?: return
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
                _secondaryRequiresPasswordUnlock.value = false
                _secondaryUnlockedFilePath.value = unlockedFile.absolutePath
                dao.updateDocument(
                    doc.copy(
                        pageCount = realPageCount,
                        isPasswordProtected = !permanentlyRemove
                    )
                )
                refreshSecondaryAssistants(unlockedFile.absolutePath, _secondaryPageIndex.value, false)
                showBanner("Unlocked '${doc.title}'")
            } else {
                showBanner("Incorrect password.")
            }
        }
    }

    private fun refreshSecondaryAssistants(filePath: String, pageIndex: Int, isNotebook: Boolean) {
        secondaryPageAssistJob?.cancel()
        if (isNotebook) {
            _secondaryPositionedTextLines.value = emptyList()
            return
        }
        secondaryPageAssistJob = viewModelScope.launch {
            delay(200L)
            _secondaryPositionedTextLines.value = pdfEngine.extractPositionedTextLines(filePath, pageIndex)
        }
    }

    fun setSecondaryPage(newPageIndex: Int, playSound: Boolean = false, isFastTurn: Boolean = false) {
        val doc = secondaryDocument.value ?: return
        val clamped = newPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        if (clamped == _secondaryPageIndex.value && !playSound) return
        _secondaryPageIndex.value = clamped
        if (_activeSplitPane.value == SplitPdfPane.SECONDARY) {
            _selectedAnnotationId.value = null
            _selectedPdfRegionRect.value = null
            _multiSelectedAnnotationIds.value = emptySet()
        }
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
        }
        val path = getEffectiveSecondaryFilePath() ?: doc.filePath
        refreshSecondaryAssistants(path, clamped, doc.category == DocumentCategory.NOTEBOOK.name)
    }

    fun setActiveSplitPane(pane: SplitPdfPane) {
        if (_activeSplitPane.value == pane) return
        _activeSplitPane.value = pane
        _selectedAnnotationId.value = null
        _selectedPdfRegionRect.value = null
        _multiSelectedAnnotationIds.value = emptySet()
        soundEngine.triggerHaptic(6L, 38)
    }

    fun swapSplitPanes() {
        val pDocId = _activeDocumentId.value ?: return
        val sDocId = _secondaryDocumentId.value ?: return
        val pPage = _currentPageIndex.value
        val sPage = _secondaryPageIndex.value
        val pPath = _unlockedSessionFilePath.value
        val sPath = _secondaryUnlockedFilePath.value
        val pLines = _positionedTextLines.value
        val sLines = _secondaryPositionedTextLines.value
        val pLock = _requiresPasswordUnlock.value
        val sLock = _secondaryRequiresPasswordUnlock.value

        _activeDocumentId.value = sDocId
        _currentPageIndex.value = sPage
        _unlockedSessionFilePath.value = sPath
        _positionedTextLines.value = sLines
        _requiresPasswordUnlock.value = sLock

        _secondaryDocumentId.value = pDocId
        _secondaryPageIndex.value = pPage
        _secondaryUnlockedFilePath.value = pPath
        _secondaryPositionedTextLines.value = pLines
        _secondaryRequiresPasswordUnlock.value = pLock

        _activeSplitPane.value = if (_activeSplitPane.value == SplitPdfPane.PRIMARY) {
            SplitPdfPane.SECONDARY
        } else {
            SplitPdfPane.PRIMARY
        }
        _selectedAnnotationId.value = null
        _selectedPdfRegionRect.value = null
        _multiSelectedAnnotationIds.value = emptySet()
        soundEngine.triggerHaptic(10L, 55)
        persistSessionNow()
        showBanner("Swapped left & right PDFs")
    }

    fun closeSplitPdfMode() {
        _activeSplitPane.value = SplitPdfPane.PRIMARY
        if (!_isSplitPdfMode.value) return
        secondaryPageAssistJob?.cancel()
        _isSplitPdfMode.value = false
        _secondaryDocumentId.value = null
        _secondaryUnlockedFilePath.value = null
        _secondaryRequiresPasswordUnlock.value = false
        _secondaryPositionedTextLines.value = emptyList()
        _selectedAnnotationId.value = null
        _selectedPdfRegionRect.value = null
        _multiSelectedAnnotationIds.value = emptySet()
        soundEngine.triggerHaptic(8L, 45)
        showBanner("Closed Split View")
    }

    private fun resolveFocusedDocAndPage(): Triple<DocumentEntity?, Int, String?> {
        val useSecondary = _isSplitPdfMode.value && _activeSplitPane.value == SplitPdfPane.SECONDARY && secondaryDocument.value != null
        return if (useSecondary) {
            Triple(secondaryDocument.value, _secondaryPageIndex.value, getEffectiveSecondaryFilePath())
        } else {
            Triple(activeDocument.value, _currentPageIndex.value, getEffectiveActiveFilePath())
        }
    }

    private fun resolveFocusedAnnotations(): List<AnnotationEntity> {
        val useSecondary = _isSplitPdfMode.value && _activeSplitPane.value == SplitPdfPane.SECONDARY && secondaryDocument.value != null
        return if (useSecondary) secondaryAnnotations.value else activeAnnotations.value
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
            dao.deleteAllBookmarksForDocument(doc.id)
            dao.deleteHistoryForDocument(doc.id)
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
            _selectedPdfRegionRect.value = null
            _multiSelectedAnnotationIds.value = emptySet()
        }
        if (tool != AnnotationToolType.SELECT && tool != AnnotationToolType.NONE) {
            _isTapToPasteArmed.value = false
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
                _activeOpacity.value = (toolOpacities[tool] ?: 0.90f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.MARKER -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 12.0f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.84f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.PENCIL -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 3.4f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.86f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.PINPOINT_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 1.8f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.96f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.BALLPOINT_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 2.9f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.90f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.GEL_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 4.2f
                _activeOpacity.value = (toolOpacities[tool] ?: 1.0f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.ROLLERBALL_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 3.8f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.98f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.FOUNTAIN_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 5.4f
                _activeOpacity.value = (toolOpacities[tool] ?: 1.0f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.BRUSH_PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 8.5f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.95f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.PEN -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 4.4f
                _activeOpacity.value = (toolOpacities[tool] ?: 1.0f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.UNDERLINE -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 3.6f
                _activeOpacity.value = (toolOpacities[tool] ?: 0.92f).coerceIn(0.01f, 1.0f)
            }
            AnnotationToolType.ERASER -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 16.0f
                _activeOpacity.value = 1.0f
            }
            else -> {
                _activeStrokeWidth.value = toolWidths[tool] ?: 4.5f
                _activeOpacity.value = (toolOpacities[tool] ?: 1.0f).coerceIn(0.01f, 1.0f)
            }
        }
    }

    fun setActivePencilGrade(grade: PencilGrade) {
        soundEngine.triggerHaptic(8L, 45)
        _activePencilGrade.value = grade
        showBanner("Pencil ${grade.code} (${grade.displayName})")
    }

    fun setActiveColor(colorArgb: Int) {
        soundEngine.triggerHaptic(6L, 40)
        _activeGradientId.value = null
        _activeColorArgb.value = colorArgb
        val currentTool = _activeTool.value
        if (currentTool != AnnotationToolType.NONE && currentTool != AnnotationToolType.ERASER) {
            toolColors[currentTool] = colorArgb
        }
        // If an annotation is currently selected, update its color live
        val selId = _selectedAnnotationId.value
        if (selId != null) {
            val existing = (activeAnnotations.value + secondaryAnnotations.value).firstOrNull { it.id == selId }
            if (existing != null) {
                val grade = if (existing.toolType == AnnotationToolType.PENCIL.name) {
                    PencilGrade.decodeFromAnnotation(existing.textContent)
                } else null
                val cleanMeta = if (existing.toolType == AnnotationToolType.PENCIL.name) {
                    InkGradientPreset.encodeAnnotationMeta(grade, null)
                } else existing.textContent
                updateAnnotation(existing.copy(colorArgb = colorArgb, textContent = cleanMeta))
            }
        }
    }

    fun setActiveGradient(gradientId: String?) {
        val preset = InkGradientPreset.fromId(gradientId)
        if (preset == null) {
            _activeGradientId.value = null
            return
        }
        soundEngine.triggerHaptic(8L, 50)
        _activeGradientId.value = preset.name
        _activeColorArgb.value = preset.primaryColorArgb
        val currentTool = _activeTool.value
        if (currentTool != AnnotationToolType.NONE && currentTool != AnnotationToolType.ERASER) {
            toolColors[currentTool] = preset.primaryColorArgb
        }
        val selId = _selectedAnnotationId.value
        if (selId != null) {
            val existing = (activeAnnotations.value + secondaryAnnotations.value).firstOrNull { it.id == selId }
            if (existing != null) {
                val grade = if (existing.toolType == AnnotationToolType.PENCIL.name) {
                    PencilGrade.decodeFromAnnotation(existing.textContent)
                } else null
                val nextMeta = InkGradientPreset.encodeAnnotationMeta(grade, preset.name)
                updateAnnotation(existing.copy(colorArgb = preset.primaryColorArgb, textContent = nextMeta))
            }
        }
        showBanner("Gradient Ink: ${preset.displayName}")
    }

    fun setActiveStrokeWidth(width: Float) {
        val currentTool = _activeTool.value
        val maxW = if (currentTool == AnnotationToolType.ERASER) 72f else 36f
        val clamped = width.coerceIn(1.5f, maxW)
        _activeStrokeWidth.value = clamped
        if (currentTool != AnnotationToolType.NONE) {
            toolWidths[currentTool] = clamped
        }
    }

    fun setActiveOpacity(opacity: Float) {
        val currentTool = _activeTool.value
        // Support full 0% to 99% transparency (alpha 0.01f..1.0f) for Highlighter, Marker, Pen, Pencil & Shapes!
        val clamped = opacity.coerceIn(0.01f, 1.0f)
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
            if (!_activeTool.value.isPenFamilyTool && _activeTool.value != AnnotationToolType.PENCIL) {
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
        showBanner(if (next) "${_geometryShape.value.displayName} ON · Hold tool for Geometry Box & units" else "Geometry Tool Hidden")
    }

    fun setRulerAngle(deg: Float) {
        _rulerAngleDeg.value = GeometryBoxPhysics.normalizeAngleDeg360(deg)
    }

    fun setGeometryShape(shape: GeometryToolShape) {
        soundEngine.triggerHaptic(10L, 55)
        _geometryShape.value = shape
        if (!_rulerOverlayVisible.value) {
            _rulerOverlayVisible.value = true
        }
        showBanner("${shape.displayName} selected")
    }

    fun setRulerUnit(unit: RulerMeasureUnit) {
        soundEngine.triggerHaptic(8L, 45)
        _rulerUnit.value = unit
        showBanner("Unit: ${unit.label}")
    }

    fun setRulerTransparency(transparency: Float) {
        _rulerTransparency.value = transparency.coerceIn(0.0f, 0.88f)
    }

    fun setRulerScale(scale: Float) {
        _rulerScale.value = scale.coerceIn(0.45f, 2.60f)
    }

    fun resetGeometryTransform() {
        soundEngine.triggerHaptic(10L, 55)
        _rulerAngleDeg.value = 0f
        _rulerScale.value = 1.0f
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

    private suspend fun ensureSessionSnapshotCaptured(docId: Long) {
        if (sessionSnapshotDocId != docId || sessionInitialAnnotations == null) {
            sessionSnapshotDocId = docId
            sessionInitialAnnotations = dao.getAllAnnotationsForDocumentSync(docId)
        }
    }

    /**
     * Auto-Clean Bangla + English Handwriting-to-Typed-Font Pipeline:
     * Saves the live stroke immediately for silky zero-latency feedback, then after a natural pause
     * converts the handwritten word/sentence into crisp computer-typed text that fills Line 1
     * completely before wrapping cleanly onto Line 2 (and supports full Drag/Move & Rich Styling!).
     */
    fun submitAutoCleanStroke(
        annotation: AnnotationEntity,
        timedPoints: List<TimedInkPoint>
    ) {
        viewModelScope.launch {
            ensureSessionSnapshotCaptured(annotation.documentId)
            val insertedId = dao.insertAnnotation(annotation)
            val saved = annotation.copy(id = insertedId)
            undoStack.addLast(UndoEntry.Insert(listOf(saved)))
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            invalidateCacheForAnnotationEdit(annotation.documentId, annotation.pageIndex)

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
                delay(1180L)
                val batch = pendingAutoCleanStrokes.toList()
                if (batch.isEmpty()) return@launch
                pendingAutoCleanStrokes.clear()

                val recognized = autoCleanEngine.recognizeStrokes(batch, _autoCleanLanguage.value)?.trim()
                if (recognized.isNullOrBlank()) {
                    return@launch
                }

                // Remove raw handwritten strokes and replace with clean computer-typed words
                val batchIds = batch.map { it.annotationId }.toSet()
                dao.deleteAnnotationsByIds(batchIds.toList())
                undoStack.removeAll { entry ->
                    entry is UndoEntry.Insert && entry.items.all { it.id in batchIds }
                }

                val writtenMinY = batch.flatMap { it.points }.minOfOrNull { it.yNorm } ?: 0.14f
                val pageTextAnns = activeAnnotations.value
                    .filter { it.pageIndex == targetPage && it.toolType == AnnotationToolType.TEXT.name && it.id !in batchIds }
                    .sortedBy { it.getPoints().firstOrNull()?.y ?: 0f }

                val lineSpacing = 0.048f
                val cleanLeftX = 0.075f
                val typedColor = if (preferredColor == 0xFFFFFFFF.toInt() || preferredColor == 0xFFFDE047.toInt()) {
                    0xFF1C1E22.toInt()
                } else {
                    preferredColor
                }

                val lastTextAnn = pageTextAnns.lastOrNull()
                val lastAnchor = lastTextAnn?.getPoints()?.firstOrNull()
                val isContinuingSameParagraph = lastTextAnn != null && lastAnchor != null &&
                    writtenMinY >= (lastAnchor.y - 0.14f) && writtenMinY <= (lastAnchor.y + 0.22f)

                if (isContinuingSameParagraph && lastTextAnn != null && lastAnchor != null) {
                    // Fill Line 1 word-by-word first; only wrap onto Line 2 when Line 1 is complete!
                    val existingPayload = if (TextEditPayload.isEncoded(lastTextAnn.textContent)) {
                        TextEditPayload.decode(lastTextAnn.textContent)
                    } else {
                        TextEditPayload(
                            editedText = lastTextAnn.textContent,
                            bgColorArgb = 0x00000000
                        )
                    }
                    val existingPlain = existingPayload.editedText.trim()
                    val combined = if (existingPlain.isBlank()) recognized else "$existingPlain $recognized"
                    val hasBengali = combined.any { it in '\u0980'..'\u09FF' }
                    val maxCharsPerLine = if (hasBengali) 36 else 44

                    if (combined.length <= maxCharsPerLine) {
                        val updatedContent = if (TextEditPayload.isEncoded(lastTextAnn.textContent)) {
                            existingPayload.copy(editedText = combined).encode()
                        } else {
                            combined
                        }
                        dao.updateAnnotation(lastTextAnn.copy(textContent = updatedContent))
                    } else {
                        // Cleanly split at word boundary so Line 1 finishes neatly and overflow flows to Line 2!
                        val splitChunks = splitTextIntoCleanLines(combined, maxCharsPerLine)
                        val firstLineText = splitChunks.firstOrNull() ?: combined
                        val updatedFirst = if (TextEditPayload.isEncoded(lastTextAnn.textContent)) {
                            existingPayload.copy(editedText = firstLineText).encode()
                        } else {
                            firstLineText
                        }
                        dao.updateAnnotation(lastTextAnn.copy(textContent = updatedFirst))

                        var nextY = (lastAnchor.y + lineSpacing).coerceAtMost(0.92f)
                        for (overflowLine in splitChunks.drop(1)) {
                            val nextAnn = AnnotationEntity(
                                documentId = targetDocId,
                                pageIndex = targetPage,
                                toolType = AnnotationToolType.TEXT.name,
                                colorArgb = lastTextAnn.colorArgb,
                                strokeWidth = lastTextAnn.strokeWidth,
                                opacity = 1.0f,
                                pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(lastAnchor.x, nextY, 1.0f))),
                                textContent = overflowLine,
                                scaleFactor = lastTextAnn.scaleFactor
                            )
                            val newId = dao.insertAnnotation(nextAnn)
                            undoStack.addLast(UndoEntry.Insert(listOf(nextAnn.copy(id = newId))))
                            nextY = (nextY + lineSpacing).coerceAtMost(0.93f)
                        }
                    }
                } else {
                    // Fresh paragraph line wherever user started writing
                    val hasBengali = recognized.any { it in '\u0980'..'\u09FF' }
                    val maxCharsPerLine = if (hasBengali) 36 else 44
                    val splitChunks = splitTextIntoCleanLines(recognized, maxCharsPerLine)
                    var targetY = writtenMinY.coerceIn(0.08f, 0.90f)
                    val insertedBlock = mutableListOf<AnnotationEntity>()
                    for (lineChunk in splitChunks) {
                        val typedAnn = AnnotationEntity(
                            documentId = targetDocId,
                            pageIndex = targetPage,
                            toolType = AnnotationToolType.TEXT.name,
                            colorArgb = typedColor,
                            strokeWidth = 14.5f,
                            opacity = 1.0f,
                            pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(cleanLeftX, targetY, 1.0f))),
                            textContent = lineChunk,
                            scaleFactor = 1.0f
                        )
                        val typedId = dao.insertAnnotation(typedAnn)
                        insertedBlock.add(typedAnn.copy(id = typedId))
                        targetY = (targetY + lineSpacing).coerceAtMost(0.93f)
                    }
                    if (insertedBlock.isNotEmpty()) {
                        undoStack.addLast(UndoEntry.Insert(insertedBlock))
                    }
                }

                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
                _hasUnsavedSessionEdits.value = true
                invalidateCacheForAnnotationEdit(targetDocId, targetPage)
                soundEngine.triggerHaptic(14L, 70)
                showBanner("Auto-Clean: $recognized")
            }
        }
    }

    private fun splitTextIntoCleanLines(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxChars) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current.clear()
                current.append(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    /**
     * Samsung Notes-style 1-Tap "Straighten & Align Handwriting" across the active page.
     */
    fun alignCurrentPageHandwriting() {
        val (doc, page, _) = resolveFocusedDocAndPage()
        if (doc == null) return
        val pageAnns = resolveFocusedAnnotations().filter { it.pageIndex == page }
        val aligned = SamsungHandwritingAligner.alignPageHandwriting(pageAnns)
        if (aligned.isEmpty()) {
            showBanner("Write with Pen or Pencil first to straighten & align lines.")
            return
        }
        val alignedIds = aligned.map { it.id }.toSet()
        val beforeList = pageAnns.filter { it.id in alignedIds }
        viewModelScope.launch {
            ensureSessionSnapshotCaptured(doc.id)
            dao.updateAnnotations(aligned)
            if (beforeList.size == aligned.size) {
                undoStack.addLast(UndoEntry.Update(before = beforeList, after = aligned))
                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
            }
            _hasUnsavedSessionEdits.value = true
            invalidateCacheForAnnotationEdit(doc.id, page)
            soundEngine.triggerHaptic(18L, 85)
            showBanner("Aligned ${aligned.size} strokes")
        }
    }

    /**
     * Inserts a clean typed note, Math Notes solved equation, voice-dictated sentence, or Apple Notes checklist
     * cleanly line-by-line onto the focused page.
     */
    fun insertCleanTypedNoteBlock(rawText: String, isChecklist: Boolean = false) {
        val (doc, page, _) = resolveFocusedDocAndPage()
        if (doc == null) return
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return

        viewModelScope.launch {
            ensureSessionSnapshotCaptured(doc.id)
            val existingTypedYs = resolveFocusedAnnotations()
                .filter { it.pageIndex == page && it.toolType == AnnotationToolType.TEXT.name }
                .mapNotNull { it.getPoints().firstOrNull()?.y }
                .sorted()
            var nextY = if (existingTypedYs.isEmpty()) 0.11f else (existingTypedYs.last() + 0.048f).coerceAtMost(0.90f)
            val inkColor = if (_activeColorArgb.value == 0xFFFFFFFF.toInt() || _activeColorArgb.value == 0xFFFDE047.toInt()) {
                0xFF1C1E22.toInt()
            } else {
                _activeColorArgb.value
            }

            val insertedList = mutableListOf<AnnotationEntity>()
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
                insertedList.add(ann.copy(id = insertedId))
                nextY = (nextY + 0.048f).coerceAtMost(0.93f)
            }
            if (insertedList.isNotEmpty()) {
                undoStack.addLast(UndoEntry.Insert(insertedList))
            }
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            invalidateCacheForAnnotationEdit(doc.id, page)
            soundEngine.triggerHaptic(12L, 65)
            showBanner(if (isChecklist) "Added checklist to page ${page + 1}" else "Added typed note to page ${page + 1}")
        }
    }

    fun selectAnnotation(annotation: AnnotationEntity?) {
        _selectedAnnotationId.value = annotation?.id
    }

    fun updateSelectedPdfRegion(rect: RectF?, selectedIds: List<Long>) {
        _selectedPdfRegionRect.value = rect
        _multiSelectedAnnotationIds.value = selectedIds.toSet()
    }

    fun updateMultiSelection(annotations: List<AnnotationEntity>) {
        _multiSelectedAnnotationIds.value = annotations.map { it.id }.toSet()
    }

    fun clearPdfSelection() {
        _selectedAnnotationId.value = null
        _selectedPdfRegionRect.value = null
        _multiSelectedAnnotationIds.value = emptySet()
    }

    private fun pushClipboardItem(item: FolioClipboardItem) {
        _activeClipboardItem.value = item
        val updated = (listOf(item) + _clipboardHistory.value.filterNot { it.id == item.id }).take(12)
        _clipboardHistory.value = updated
    }

    fun selectClipboardItem(item: FolioClipboardItem) {
        _activeClipboardItem.value = item
        _isTapToPasteArmed.value = true
        soundEngine.triggerHaptic(8L, 50)
        showBanner("Ready to paste '${item.label}' — tap any page")
    }

    fun toggleTapToPasteArmed(forced: Boolean? = null) {
        if (_activeClipboardItem.value == null) {
            _isTapToPasteArmed.value = false
            return
        }
        val next = forced ?: !_isTapToPasteArmed.value
        _isTapToPasteArmed.value = next
        soundEngine.triggerHaptic(8L, 45)
        if (next) {
            showBanner("Tap anywhere on any page to paste")
        }
    }

    fun dismissActiveClipboard() {
        _activeClipboardItem.value = null
        _isTapToPasteArmed.value = false
    }

    fun deleteClipboardItem(itemId: String) {
        val target = _clipboardHistory.value.firstOrNull { it.id == itemId }
        val remaining = _clipboardHistory.value.filterNot { it.id == itemId }
        _clipboardHistory.value = remaining
        if (_activeClipboardItem.value?.id == itemId) {
            _activeClipboardItem.value = remaining.firstOrNull()
            _isTapToPasteArmed.value = false
        }
        if (target is FolioClipboardItem.ImageSnippetClip) {
            val stillUsed = remaining.any { it is FolioClipboardItem.ImageSnippetClip && it.imagePath == target.imagePath }
            if (!stillUsed && target.imagePath.contains("clipboard_snippets")) {
                runCatching { File(target.imagePath).delete() }
            }
        }
        soundEngine.triggerHaptic(8L, 45)
        showBanner("Removed clip")
    }

    fun clearClipboardHistory() {
        val old = _clipboardHistory.value
        _clipboardHistory.value = emptyList()
        _activeClipboardItem.value = null
        _isTapToPasteArmed.value = false
        old.filterIsInstance<FolioClipboardItem.ImageSnippetClip>().forEach { clip ->
            if (clip.imagePath.contains("clipboard_snippets")) {
                runCatching { File(clip.imagePath).delete() }
            }
        }
        soundEngine.triggerHaptic(10L, 55)
        showBanner("Cleared app clips")
    }

    fun clearSystemClipboard(context: Context, alsoClearAppClips: Boolean = false) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                cm.clearPrimaryClip()
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || cm.hasPrimaryClip()) {
                cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
        if (alsoClearAppClips) {
            clearClipboardHistory()
        }
        soundEngine.triggerHaptic(10L, 60)
        showBanner("System clipboard cleared")
    }

    /**
     * Copies all PDF text AND/OR typed annotations inside [rectNorm] (or from selected text annotations)
     * into both the Android system clipboard and Folio's cross-page clipboard.
     * Supports single-page, double-page spread, and Dual-PDF split panes cleanly.
     */
    fun copySelectedTextOrRegionText(
        context: Context,
        rectNorm: RectF?,
        selectedAnnotations: List<AnnotationEntity>,
        isDoubleSpread: Boolean = false,
        rightPageIndex: Int = -1
    ) {
        val (doc, page, resolvedPath) = resolveFocusedDocAndPage()
        if (doc == null) return
        val filePath = resolvedPath ?: doc.filePath
        val spreadActive = isDoubleSpread && rightPageIndex >= 0
        viewModelScope.launch {
            val annTexts = selectedAnnotations.mapNotNull { ann ->
                when (ann.toolType) {
                    AnnotationToolType.TEXT.name, AnnotationToolType.TEXT_EDIT.name ->
                        TextEditPayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotBlank() }
                    AnnotationToolType.STICKY_NOTE.name ->
                        StickyNotePayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotBlank() }
                    else -> null
                }
            }
            val pdfRegionText = if (rectNorm != null) {
                val sl = minOf(rectNorm.left, rectNorm.right).coerceIn(0f, 1f)
                val sr = maxOf(rectNorm.left, rectNorm.right).coerceIn(0f, 1f)
                val t = minOf(rectNorm.top, rectNorm.bottom).coerceIn(0f, 1f)
                val b = maxOf(rectNorm.top, rectNorm.bottom).coerceIn(0f, 1f)
                if (!spreadActive) {
                    pdfEngine.extractTextInNormalizedRect(
                        filePath = filePath,
                        pageIndex = page,
                        leftNorm = sl,
                        topNorm = t,
                        rightNorm = sr,
                        bottomNorm = b
                    )
                } else {
                    val leftPart = if (sl < 0.495f) {
                        pdfEngine.extractTextInNormalizedRect(
                            filePath = filePath,
                            pageIndex = page,
                            leftNorm = (sl * 2f).coerceIn(0f, 0.99f),
                            topNorm = t,
                            rightNorm = (sr * 2f).coerceIn(0.01f, 1f),
                            bottomNorm = b
                        )
                    } else ""
                    val rightPart = if (sr > 0.505f) {
                        pdfEngine.extractTextInNormalizedRect(
                            filePath = filePath,
                            pageIndex = rightPageIndex,
                            leftNorm = ((sl - 0.5f) * 2f).coerceIn(0f, 0.99f),
                            topNorm = t,
                            rightNorm = ((sr - 0.5f) * 2f).coerceIn(0.01f, 1f),
                            bottomNorm = b
                        )
                    } else ""
                    listOf(leftPart, rightPart).filter { it.isNotBlank() }.joinToString("\n\n")
                }
            } else {
                ""
            }
            val combined = (listOf(pdfRegionText) + annTexts)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")
                .trim()

            if (combined.isBlank()) {
                showBanner("No text here — try Snap for scanned pages.")
                return@launch
            }
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Folio Copied Text", combined))
            val preview = combined.replace('\n', ' ').take(34)
            pushClipboardItem(
                FolioClipboardItem.TextClip(
                    id = "txt_${System.nanoTime()}",
                    label = if (combined.length > 34) "$preview…" else preview,
                    text = combined
                )
            )
            _isTapToPasteArmed.value = false
            soundEngine.triggerHaptic(12L, 70)
            showBanner("Copied text — tap Paste anywhere")
        }
    }

    /**
     * Captures the exact selected region [rectNorm] (combining HD PDF page content + annotations) as a
     * crisp PNG image snippet and places it on Folio's cross-page clipboard + Android system clipboard.
     * Accurately resolves 2-page spread halves & real page aspect ratios so snapshots never clip or squash!
     */
    fun copyRegionAsImage(
        context: Context,
        rectNorm: RectF,
        isDoubleSpread: Boolean = false,
        rightPageIndex: Int = -1
    ) {
        val (doc, page, resolvedPath) = resolveFocusedDocAndPage()
        if (doc == null) return
        val filePath = resolvedPath ?: doc.filePath
        val docAnns = resolveFocusedAnnotations()
        val spreadActive = isDoubleSpread && rightPageIndex >= 0
        val sl = minOf(rectNorm.left, rectNorm.right).coerceIn(0f, 0.99f)
        val sr = maxOf(rectNorm.left, rectNorm.right).coerceIn(sl + 0.01f, 1f)
        val t = minOf(rectNorm.top, rectNorm.bottom).coerceIn(0f, 0.99f)
        val b = maxOf(rectNorm.top, rectNorm.bottom).coerceIn(t + 0.01f, 1f)

        viewModelScope.launch(Dispatchers.IO) {
            val snapshotFile: File?
            val regionText: String
            val pageAspect: Float
            val wNorm: Float
            val hNorm = (b - t).coerceIn(0.05f, 0.88f)
            val labelPage: Int

            if (!spreadActive) {
                val pageAnns = docAnns.filter { it.pageIndex == page }
                pageAspect = pdfEngine.getPageAspectRatio(filePath, page)
                snapshotFile = pdfEngine.captureNormalizedRegionSnapshot(
                    filePath = filePath,
                    pageIndex = page,
                    leftNorm = sl,
                    topNorm = t,
                    rightNorm = sr,
                    bottomNorm = b,
                    pageAnnotations = pageAnns
                )
                regionText = pdfEngine.extractTextInNormalizedRect(
                    filePath = filePath,
                    pageIndex = page,
                    leftNorm = sl,
                    topNorm = t,
                    rightNorm = sr,
                    bottomNorm = b
                )
                wNorm = (sr - sl).coerceIn(0.10f, 0.90f)
                labelPage = page + 1
            } else if (sr <= 0.505f) {
                // Entirely on Left page of 2-page spread
                val localL = (sl * 2f).coerceIn(0f, 0.99f)
                val localR = (sr * 2f).coerceIn(localL + 0.01f, 1f)
                val pageAnns = docAnns.filter { it.pageIndex == page }
                pageAspect = pdfEngine.getPageAspectRatio(filePath, page)
                snapshotFile = pdfEngine.captureNormalizedRegionSnapshot(
                    filePath = filePath,
                    pageIndex = page,
                    leftNorm = localL,
                    topNorm = t,
                    rightNorm = localR,
                    bottomNorm = b,
                    pageAnnotations = pageAnns
                )
                regionText = pdfEngine.extractTextInNormalizedRect(
                    filePath = filePath,
                    pageIndex = page,
                    leftNorm = localL,
                    topNorm = t,
                    rightNorm = localR,
                    bottomNorm = b
                )
                wNorm = (localR - localL).coerceIn(0.10f, 0.90f)
                labelPage = page + 1
            } else if (sl >= 0.495f) {
                // Entirely on Right page of 2-page spread
                val localL = ((sl - 0.5f) * 2f).coerceIn(0f, 0.99f)
                val localR = ((sr - 0.5f) * 2f).coerceIn(localL + 0.01f, 1f)
                val pageAnns = docAnns.filter { it.pageIndex == rightPageIndex }
                pageAspect = pdfEngine.getPageAspectRatio(filePath, rightPageIndex)
                snapshotFile = pdfEngine.captureNormalizedRegionSnapshot(
                    filePath = filePath,
                    pageIndex = rightPageIndex,
                    leftNorm = localL,
                    topNorm = t,
                    rightNorm = localR,
                    bottomNorm = b,
                    pageAnnotations = pageAnns
                )
                regionText = pdfEngine.extractTextInNormalizedRect(
                    filePath = filePath,
                    pageIndex = rightPageIndex,
                    leftNorm = localL,
                    topNorm = t,
                    rightNorm = localR,
                    bottomNorm = b
                )
                wNorm = (localR - localL).coerceIn(0.10f, 0.90f)
                labelPage = rightPageIndex + 1
            } else {
                // Spans across center spine between Left & Right spread pages
                val leftAnns = docAnns.filter { it.pageIndex == page }
                val rightAnns = docAnns.filter { it.pageIndex == rightPageIndex }
                pageAspect = pdfEngine.getPageAspectRatio(filePath, page)
                snapshotFile = pdfEngine.captureDoubleSpreadRegionSnapshot(
                    filePath = filePath,
                    leftPageIndex = page,
                    rightPageIndex = rightPageIndex,
                    spreadLeftNorm = sl,
                    spreadTopNorm = t,
                    spreadRightNorm = sr,
                    spreadBottomNorm = b,
                    leftAnnotations = leftAnns,
                    rightAnnotations = rightAnns
                )
                val leftTxt = pdfEngine.extractTextInNormalizedRect(
                    filePath = filePath,
                    pageIndex = page,
                    leftNorm = (sl * 2f).coerceIn(0f, 0.99f),
                    topNorm = t,
                    rightNorm = 1f,
                    bottomNorm = b
                )
                val rightTxt = pdfEngine.extractTextInNormalizedRect(
                    filePath = filePath,
                    pageIndex = rightPageIndex,
                    leftNorm = 0f,
                    topNorm = t,
                    rightNorm = ((sr - 0.5f) * 2f).coerceIn(0.01f, 1f),
                    bottomNorm = b
                )
                regionText = listOf(leftTxt, rightTxt).filter { it.isNotBlank() }.joinToString("\n\n")
                wNorm = ((sr - sl) * 1.4f).coerceIn(0.18f, 0.88f)
                labelPage = page + 1
            }

            if (snapshotFile == null || !snapshotFile.exists()) {
                withContext(Dispatchers.Main) { showBanner("Unable to capture selected area.") }
                return@launch
            }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(snapshotFile.absolutePath, opts)
            val aspect = if (opts.outHeight > 0) {
                (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.10f, 10.0f)
            } else {
                1.0f
            }
            runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    snapshotFile
                )
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newUri(context.contentResolver, "Folio Snapshot", uri))
            }
            pushClipboardItem(
                FolioClipboardItem.ImageSnippetClip(
                    id = "img_${System.nanoTime()}",
                    label = "Snap (P.$labelPage)",
                    imagePath = snapshotFile.absolutePath,
                    widthNorm = wNorm,
                    heightNorm = hNorm,
                    aspectRatio = aspect,
                    extractedText = regionText,
                    pageAspectRatio = pageAspect
                )
            )
            _isTapToPasteArmed.value = false
            soundEngine.triggerHaptic(14L, 75)
            showBanner("Snapshot ready — tap Paste anywhere")
        }
    }

    /**
     * Copies selected handwriting strokes, shapes, stamps, text boxes, or signatures while preserving
     * exact relative coordinates and styling for cross-page/cross-document pasting.
     */
    fun copySelectedAnnotationsToClipboard(
        selectedAnnotations: List<AnnotationEntity>,
        fallbackRectNorm: RectF? = null
    ) {
        if (selectedAnnotations.isEmpty()) return
        val focusedAnns = resolveFocusedAnnotations()
        val selectedIds = selectedAnnotations.map { it.id }.toSet()
        val canonical = focusedAnns.filter { it.id in selectedIds }.ifEmpty { selectedAnnotations }
        val (normalized, wNorm, hNorm) = FolioClipboardTransform.normalizeAnnotationsForClipboard(
            annotations = canonical,
            fallbackBoundsNorm = fallbackRectNorm
        )
        val extracted = canonical.mapNotNull { ann ->
            when (ann.toolType) {
                AnnotationToolType.TEXT.name, AnnotationToolType.TEXT_EDIT.name ->
                    TextEditPayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotBlank() }
                AnnotationToolType.STICKY_NOTE.name ->
                    StickyNotePayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotBlank() }
                else -> null
            }
        }.joinToString("\n")
        val label = if (canonical.size == 1) {
            val toolName = runCatching { AnnotationToolType.valueOf(canonical.first().toolType).displayName }
                .getOrDefault("Selection")
            "$toolName Clip"
        } else {
            "${canonical.size} Items Clip"
        }
        pushClipboardItem(
            FolioClipboardItem.AnnotationsClip(
                id = "ann_${System.nanoTime()}",
                label = label,
                annotations = normalized,
                widthNorm = wNorm,
                heightNorm = hNorm,
                extractedText = extracted
            )
        )
        _isTapToPasteArmed.value = false
        soundEngine.triggerHaptic(12L, 70)
        showBanner("Copied ${canonical.size} item(s) — tap Paste anywhere")
    }

    /**
     * Converts a selected rectangular PDF area directly into crisp highlighter bands (1P & 2P spread aware).
     */
    fun highlightPdfRegion(
        rectNorm: RectF,
        isDoubleSpread: Boolean = false,
        rightPageIndex: Int = -1
    ) {
        val (doc, page, _) = resolveFocusedDocAndPage()
        if (doc == null) return
        val spreadActive = isDoubleSpread && rightPageIndex >= 0
        val sl = minOf(rectNorm.left, rectNorm.right).coerceIn(0.01f, 0.98f)
        val sr = maxOf(rectNorm.left, rectNorm.right).coerceIn(sl + 0.01f, 0.99f)
        val t = minOf(rectNorm.top, rectNorm.bottom).coerceIn(0.01f, 0.98f)
        val b = maxOf(rectNorm.top, rectNorm.bottom).coerceIn(t + 0.015f, 0.99f)
        val midY = (t + b) * 0.5f
        val strokeWidth = ((b - t) * 720f).coerceIn(14f, 44f)
        val hlColor = toolColors[AnnotationToolType.HIGHLIGHTER] ?: 0xFFFDE047.toInt()
        val hlOpacity = (toolOpacities[AnnotationToolType.HIGHLIGHTER] ?: 0.90f).coerceIn(0.01f, 1.0f)

        if (!spreadActive) {
            commitAnnotation(
                AnnotationEntity(
                    documentId = doc.id,
                    pageIndex = page,
                    toolType = AnnotationToolType.HIGHLIGHTER.name,
                    colorArgb = hlColor,
                    strokeWidth = strokeWidth,
                    opacity = hlOpacity,
                    pointsEncoded = NormalizedPoint.encodeList(
                        listOf(NormalizedPoint(sl, midY, 1.0f), NormalizedPoint(sr, midY, 1.0f))
                    ),
                    scaleFactor = 1.0f
                )
            )
        } else {
            if (sl < 0.495f) {
                val ll = (sl * 2f).coerceIn(0.01f, 0.98f)
                val lr = (sr * 2f).coerceIn(ll + 0.01f, 0.99f)
                commitAnnotation(
                    AnnotationEntity(
                        documentId = doc.id,
                        pageIndex = page,
                        toolType = AnnotationToolType.HIGHLIGHTER.name,
                        colorArgb = hlColor,
                        strokeWidth = strokeWidth,
                        opacity = hlOpacity,
                        pointsEncoded = NormalizedPoint.encodeList(
                            listOf(NormalizedPoint(ll, midY, 1.0f), NormalizedPoint(lr, midY, 1.0f))
                        ),
                        scaleFactor = 1.0f
                    )
                )
            }
            if (sr > 0.505f) {
                val rl = ((sl - 0.5f) * 2f).coerceIn(0.01f, 0.98f)
                val rr = ((sr - 0.5f) * 2f).coerceIn(rl + 0.01f, 0.99f)
                commitAnnotation(
                    AnnotationEntity(
                        documentId = doc.id,
                        pageIndex = rightPageIndex,
                        toolType = AnnotationToolType.HIGHLIGHTER.name,
                        colorArgb = hlColor,
                        strokeWidth = strokeWidth,
                        opacity = hlOpacity,
                        pointsEncoded = NormalizedPoint.encodeList(
                            listOf(NormalizedPoint(rl, midY, 1.0f), NormalizedPoint(rr, midY, 1.0f))
                        ),
                        scaleFactor = 1.0f
                    )
                )
            }
        }
        _selectedPdfRegionRect.value = null
        soundEngine.triggerHaptic(10L, 60)
        showBanner("Highlighted area")
    }

    /**
     * Pastes [overrideItem] or the active Folio clipboard item onto the focused page (or spread half),
     * matching target page aspect ratio so pasted snapshots never crop or squash, then selects the object!
     */
    fun pasteClipboardItemOnPage(
        targetCenterNorm: NormalizedPoint? = null,
        overrideItem: FolioClipboardItem? = null,
        isDoubleSpread: Boolean = false,
        rightPageIndex: Int = -1,
        targetPageOverride: Int? = null
    ) {
        val (doc, focusedPage, resolvedPath) = resolveFocusedDocAndPage()
        if (doc == null) return
        val item = overrideItem ?: _activeClipboardItem.value ?: return
        val spreadActive = isDoubleSpread && rightPageIndex >= 0
        val (targetPage, localCenter) = when {
            targetPageOverride != null ->
                targetPageOverride to (targetCenterNorm ?: NormalizedPoint(0.50f, 0.45f, 1.0f))
            spreadActive && targetCenterNorm != null && targetCenterNorm.x >= 0.5f ->
                rightPageIndex to targetCenterNorm.copy(x = ((targetCenterNorm.x - 0.5f) * 2f).coerceIn(0.03f, 0.97f))
            spreadActive && targetCenterNorm != null ->
                focusedPage to targetCenterNorm.copy(x = (targetCenterNorm.x * 2f).coerceIn(0.03f, 0.97f))
            else ->
                focusedPage to (targetCenterNorm ?: NormalizedPoint(0.50f, 0.45f, 1.0f))
        }
        val isNotebook = doc.category == DocumentCategory.NOTEBOOK.name
        val filePath = resolvedPath ?: doc.filePath

        viewModelScope.launch {
            val targetAspect = if (isNotebook) 0.707f else pdfEngine.getPageAspectRatio(filePath, targetPage)
            val toInsert: List<AnnotationEntity> = when (item) {
                is FolioClipboardItem.AnnotationsClip -> FolioClipboardTransform.buildPastedAnnotations(
                    clip = item,
                    targetDocId = doc.id,
                    targetPageIndex = targetPage,
                    targetCenterNorm = localCenter,
                    clampToPage = !isNotebook
                )
                is FolioClipboardItem.ImageSnippetClip -> listOf(
                    FolioClipboardTransform.buildPastedImageAnnotation(
                        clip = item,
                        targetDocId = doc.id,
                        targetPageIndex = targetPage,
                        targetCenterNorm = localCenter,
                        clampToPage = !isNotebook,
                        targetPageAspectRatio = targetAspect
                    )
                )
                is FolioClipboardItem.TextClip -> listOf(
                    FolioClipboardTransform.buildPastedTextAnnotation(
                        text = item.text,
                        targetDocId = doc.id,
                        targetPageIndex = targetPage,
                        targetCenterNorm = localCenter,
                        clampToPage = !isNotebook
                    )
                )
            }
            if (toInsert.isEmpty()) return@launch

            ensureSessionSnapshotCaptured(doc.id)
            val newIds = dao.insertAnnotations(toInsert)
            val inserted = toInsert.zip(newIds) { ann, id -> ann.copy(id = id) }
            undoStack.addLast(UndoEntry.Insert(inserted))
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
            invalidateCacheForAnnotationEdit(doc.id, targetPage)

            _isTapToPasteArmed.value = false
            _selectedPdfRegionRect.value = null
            _activeTool.value = AnnotationToolType.SELECT
            _multiSelectedAnnotationIds.value = inserted.map { it.id }.toSet()
            _selectedAnnotationId.value = inserted.firstOrNull()?.id
            soundEngine.triggerHaptic(14L, 75)
            showBanner("Pasted '${item.label}' — drag or resize")
        }
    }

    /**
     * Reads the Android system ClipboardManager (text or image URI) so content copied from outside Folio
     * (browsers, WhatsApp, Notes, screenshot tools) can also be pasted anywhere onto any PDF page!
     */
    fun pasteFromSystemClipboard(
        context: Context,
        targetCenterNorm: NormalizedPoint? = null
    ) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip == null || clip.itemCount == 0) {
            _activeClipboardItem.value?.let {
                pasteClipboardItemOnPage(targetCenterNorm, it)
            } ?: showBanner("Clipboard is empty. Copy text, snap, or ink first.")
            return
        }
        val firstItem = clip.getItemAt(0)
        val uri = firstItem.uri
        if (uri != null) {
            viewModelScope.launch {
                val copiedFile = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val bmp = BitmapFactory.decodeStream(input) ?: return@runCatching null
                            val dir = File(appContext.filesDir, "clipboard_snippets").apply { mkdirs() }
                            val f = File(dir, "sysclip_${System.currentTimeMillis()}.png")
                            java.io.FileOutputStream(f).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
                            }
                            bmp.recycle()
                            f
                        }
                    }.getOrNull()
                }
                if (copiedFile != null) {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(copiedFile.absolutePath, opts)
                    val aspect = if (opts.outHeight > 0) (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.2f, 5f) else 1f
                    val imgClip = FolioClipboardItem.ImageSnippetClip(
                        id = "sysimg_${System.nanoTime()}",
                        label = "Clipboard Image",
                        imagePath = copiedFile.absolutePath,
                        widthNorm = 0.45f,
                        heightNorm = (0.45f / aspect).coerceIn(0.08f, 0.65f),
                        aspectRatio = aspect
                    )
                    pushClipboardItem(imgClip)
                    pasteClipboardItemOnPage(targetCenterNorm, imgClip)
                    return@launch
                }
                val txt = firstItem.coerceToText(context)?.toString()?.trim().orEmpty()
                if (txt.isNotBlank()) {
                    val txtClip = FolioClipboardItem.TextClip(
                        id = "systxt_${System.nanoTime()}",
                        label = txt.take(32),
                        text = txt
                    )
                    pushClipboardItem(txtClip)
                    pasteClipboardItemOnPage(targetCenterNorm, txtClip)
                } else {
                    _activeClipboardItem.value?.let { pasteClipboardItemOnPage(targetCenterNorm, it) }
                        ?: showBanner("Nothing pasteable in system clipboard.")
                }
            }
            return
        }

        val text = firstItem.coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isNotBlank()) {
            val activeTxt = _activeClipboardItem.value as? FolioClipboardItem.TextClip
            if (activeTxt != null && activeTxt.text == text) {
                pasteClipboardItemOnPage(targetCenterNorm, activeTxt)
            } else {
                val txtClip = FolioClipboardItem.TextClip(
                    id = "systxt_${System.nanoTime()}",
                    label = if (text.length > 32) "${text.take(32)}…" else text,
                    text = text
                )
                pushClipboardItem(txtClip)
                pasteClipboardItemOnPage(targetCenterNorm, txtClip)
            }
        } else {
            _activeClipboardItem.value?.let {
                pasteClipboardItemOnPage(targetCenterNorm, it)
            } ?: showBanner("Clipboard is empty.")
        }
    }

    fun commitAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                ensureSessionSnapshotCaptured(annotation.documentId)
                val insertedId = dao.insertAnnotation(annotation)
                invalidateCacheForAnnotationEdit(annotation.documentId, annotation.pageIndex)
                annotation.copy(id = insertedId)
            }
            undoStack.addLast(UndoEntry.Insert(listOf(saved)))
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _hasUnsavedSessionEdits.value = true
        }
    }

    fun updateAnnotation(annotation: AnnotationEntity) {
        val cachedBefore = activeAnnotations.value.firstOrNull { it.id == annotation.id }
        viewModelScope.launch {
            val before = withContext(Dispatchers.IO) {
                ensureSessionSnapshotCaptured(annotation.documentId)
                val b = dao.getAllAnnotationsForDocumentSync(annotation.documentId)
                    .firstOrNull { it.id == annotation.id } ?: cachedBefore
                dao.updateAnnotation(annotation)
                invalidateCacheForAnnotationEdit(annotation.documentId, annotation.pageIndex)
                b
            }
            if (before != null && before != annotation) {
                undoStack.addLast(UndoEntry.Update(listOf(before), listOf(annotation)))
                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
            }
            _hasUnsavedSessionEdits.value = true
        }
    }

    fun updateAnnotationsBatch(updatedList: List<AnnotationEntity>) {
        if (updatedList.isEmpty()) return
        val docId = updatedList.first().documentId
        val targetIds = updatedList.map { it.id }.toSet()
        val cachedFallback = (activeAnnotations.value + secondaryAnnotations.value).filter { it.id in targetIds }
        viewModelScope.launch {
            val beforeList = withContext(Dispatchers.IO) {
                ensureSessionSnapshotCaptured(docId)
                val beforeById = dao.getAllAnnotationsForDocumentSync(docId).associateBy { it.id }
                val resolvedBefore = updatedList.mapNotNull { beforeById[it.id] }.ifEmpty { cachedFallback }
                dao.updateAnnotations(updatedList)
                invalidateCacheForAnnotationEdit(docId, null)
                resolvedBefore
            }
            if (beforeList.size == updatedList.size) {
                undoStack.addLast(UndoEntry.Update(before = beforeList, after = updatedList))
                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
            }
            _hasUnsavedSessionEdits.value = true
        }
    }

    fun scaleSelectedAnnotation(deltaScale: Float) {
        val targetIds = _multiSelectedAnnotationIds.value.ifEmpty { setOfNotNull(_selectedAnnotationId.value) }
        if (targetIds.isEmpty()) return
        val selectedAnns = (activeAnnotations.value + secondaryAnnotations.value)
            .filter { it.id in targetIds }
            .distinctBy { it.id }
        if (selectedAnns.isEmpty()) return

        val allPts = selectedAnns.flatMap { it.getPoints() }
        val minX = allPts.minOfOrNull { it.x } ?: 0.5f
        val maxX = allPts.maxOfOrNull { it.x } ?: 0.5f
        val minY = allPts.minOfOrNull { it.y } ?: 0.5f
        val maxY = allPts.maxOfOrNull { it.y } ?: 0.5f
        val groupW = (maxX - minX).coerceAtLeast(0.001f)
        val groupH = (maxY - minY).coerceAtLeast(0.001f)
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f

        val clampedFactor = when {
            deltaScale < 1f && (groupW * deltaScale < 0.03f && groupH * deltaScale < 0.03f) -> 1.0f
            deltaScale > 1f && (groupW * deltaScale > 2.4f || groupH * deltaScale > 2.4f) -> 1.0f
            else -> deltaScale.coerceIn(0.5f, 2.0f)
        }

        val updatedList = selectedAnns.map { existing ->
            val pts = existing.getPoints()
            val is2PtImage = existing.toolType == AnnotationToolType.STAMP.name &&
                pts.size >= 2 &&
                TransparentAssetProcessor.isImageEncoded(existing.textContent)
            val is2PtText = (existing.toolType == AnnotationToolType.TEXT.name ||
                existing.toolType == AnnotationToolType.TEXT_EDIT.name) && pts.size >= 2
            val isAnchorObject = !is2PtImage && !is2PtText && existing.toolType in setOf(
                AnnotationToolType.TEXT.name,
                AnnotationToolType.TEXT_EDIT.name,
                AnnotationToolType.STICKY_NOTE.name,
                AnnotationToolType.STAMP.name,
                AnnotationToolType.SIGNATURE.name
            )
            if (isAnchorObject && pts.size <= 1) {
                val newScale = (existing.scaleFactor * deltaScale).coerceIn(0.35f, 4.0f)
                existing.copy(scaleFactor = newScale)
            } else {
                val scaledPts = pts.map { pt ->
                    pt.copy(
                        x = cx + (pt.x - cx) * clampedFactor,
                        y = cy + (pt.y - cy) * clampedFactor
                    )
                }
                existing.copy(
                    scaleFactor = if (isAnchorObject) (existing.scaleFactor * deltaScale).coerceIn(0.35f, 4.0f) else if (is2PtText) (existing.scaleFactor * clampedFactor).coerceIn(0.65f, 2.5f) else 1.0f,
                    pointsEncoded = NormalizedPoint.encodeList(scaledPts)
                )
            }
        }
        soundEngine.triggerHaptic(8L, 45)
        updateAnnotationsBatch(updatedList)
    }

    /**
     * Quick rich-text styling helpers for any selected Auto-Clean line, Text Box, or PDF Text Patch!
     */
    private fun updateSelectedTextPayload(transform: (TextEditPayload) -> TextEditPayload) {
        val selId = _selectedAnnotationId.value ?: return
        val existing = (activeAnnotations.value + secondaryAnnotations.value).firstOrNull { it.id == selId } ?: return
        if (existing.toolType != AnnotationToolType.TEXT.name && existing.toolType != AnnotationToolType.TEXT_EDIT.name) {
            return
        }
        val currentPayload = if (TextEditPayload.isEncoded(existing.textContent) || existing.toolType == AnnotationToolType.TEXT_EDIT.name) {
            TextEditPayload.decode(existing.textContent)
        } else {
            TextEditPayload(
                editedText = existing.textContent,
                bgColorArgb = 0x00000000
            )
        }
        val nextPayload = transform(currentPayload)
        soundEngine.triggerHaptic(8L, 45)
        updateAnnotation(existing.copy(textContent = nextPayload.encode()))
    }

    fun toggleBoldSelectedText() {
        updateSelectedTextPayload { it.copy(isBold = !it.isBold) }
    }

    fun toggleItalicSelectedText() {
        updateSelectedTextPayload { it.copy(isItalic = !it.isItalic) }
    }

    fun setSelectedTextInkColor(colorArgb: Int) {
        val selId = _selectedAnnotationId.value ?: return
        val existing = (activeAnnotations.value + secondaryAnnotations.value).firstOrNull { it.id == selId } ?: return
        soundEngine.triggerHaptic(6L, 40)
        updateAnnotation(existing.copy(colorArgb = colorArgb))
    }

    fun setSelectedTextHighlightColor(highlightArgb: Int) {
        updateSelectedTextPayload { it.copy(highlightColorArgb = highlightArgb) }
    }

    fun setSelectedTextBgColor(bgArgb: Int) {
        updateSelectedTextPayload { it.copy(bgColorArgb = bgArgb) }
    }

    fun eraseAnnotation(annotationId: Long) {
        val cachedExisting = (activeAnnotations.value + secondaryAnnotations.value).firstOrNull { it.id == annotationId }
        val docId = cachedExisting?.documentId ?: resolveFocusedDocAndPage().first?.id
        viewModelScope.launch {
            docId?.let { ensureSessionSnapshotCaptured(it) }
            val existing = if (docId != null) {
                dao.getAllAnnotationsForDocumentSync(docId).firstOrNull { it.id == annotationId } ?: cachedExisting
            } else cachedExisting
            dao.deleteAnnotationById(annotationId)
            if (_selectedAnnotationId.value == annotationId) {
                _selectedAnnotationId.value = null
            }
            if (existing != null) {
                undoStack.addLast(UndoEntry.Delete(listOf(existing)))
                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
                _hasUnsavedSessionEdits.value = true
                invalidateCacheForAnnotationEdit(existing.documentId, existing.pageIndex)
            }
        }
    }

    /**
     * Commits an atomic part-by-part Physical Rubber Eraser gesture (or Marquee Split) to Room in a single
     * @Transaction batch and records a composite Undo/Redo snapshot so 1-tap Undo restores the exact pre-rub strokes.
     */
    fun applyPhysicalPartialEraseBatch(
        removedIds: List<Long>,
        replacementFragments: List<AnnotationEntity>
    ) {
        if (removedIds.isEmpty() && replacementFragments.isEmpty()) return
        val docId = replacementFragments.firstOrNull()?.documentId
            ?: resolveFocusedDocAndPage().first?.id
            ?: return
        val removedIdSet = removedIds.toSet()

        viewModelScope.launch {
            ensureSessionSnapshotCaptured(docId)
            val originalsSnapshot = dao.getAllAnnotationsForDocumentSync(docId)
                .filter { it.id in removedIdSet }
                .ifEmpty { (activeAnnotations.value + secondaryAnnotations.value).filter { it.id in removedIdSet } }
            if (_selectedAnnotationId.value in removedIdSet) {
                _selectedAnnotationId.value = null
            }
            val insertedIds = dao.applyPartialEraseTransaction(removedIds, replacementFragments)
            val insertedFragments = replacementFragments.zip(insertedIds) { frag, newId ->
                frag.copy(id = newId)
            }
            if (originalsSnapshot.isNotEmpty() || insertedFragments.isNotEmpty()) {
                undoStack.addLast(UndoEntry.PartialErase(originalsSnapshot, insertedFragments))
                redoStack.clear()
                _canUndo.value = undoStack.isNotEmpty()
                _canRedo.value = false
                _hasUnsavedSessionEdits.value = true
                invalidateCacheForAnnotationEdit(docId, null)
            }
        }
    }

    fun undoAnnotation() {
        if (undoStack.isEmpty()) return
        val entry = undoStack.removeLast()
        soundEngine.triggerHaptic(10L, 55)
        viewModelScope.launch {
            when (entry) {
                is UndoEntry.Insert -> {
                    dao.deleteAnnotationsByIds(entry.items.map { it.id })
                    if (_selectedAnnotationId.value in entry.items.map { it.id }) {
                        _selectedAnnotationId.value = null
                    }
                    redoStack.addLast(entry)
                    entry.items.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.Delete -> {
                    val restoredIds = dao.insertAnnotations(entry.items.map { it.copy(id = 0L) })
                    val restored = entry.items.zip(restoredIds) { item, id -> item.copy(id = id) }
                    redoStack.addLast(UndoEntry.Delete(restored))
                    restored.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.Update -> {
                    dao.updateAnnotations(entry.before)
                    redoStack.addLast(entry)
                    entry.before.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.PartialErase -> {
                    val restoredIds = dao.applyPartialEraseTransaction(
                        removedIds = entry.insertedFragments.map { it.id },
                        newFragments = entry.removedOriginals
                    )
                    val restoredOriginals = entry.removedOriginals.zip(restoredIds) { orig, id ->
                        orig.copy(id = id)
                    }
                    redoStack.addLast(UndoEntry.PartialErase(restoredOriginals, entry.insertedFragments))
                    restoredOriginals.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
            }
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = redoStack.isNotEmpty()
        }
    }

    fun redoAnnotation() {
        if (redoStack.isEmpty()) return
        val entry = redoStack.removeLast()
        soundEngine.triggerHaptic(10L, 55)
        viewModelScope.launch {
            when (entry) {
                is UndoEntry.Insert -> {
                    val newIds = dao.insertAnnotations(entry.items.map { it.copy(id = 0L) })
                    val reInserted = entry.items.zip(newIds) { item, id -> item.copy(id = id) }
                    undoStack.addLast(UndoEntry.Insert(reInserted))
                    reInserted.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.Delete -> {
                    dao.deleteAnnotationsByIds(entry.items.map { it.id })
                    if (_selectedAnnotationId.value in entry.items.map { it.id }) {
                        _selectedAnnotationId.value = null
                    }
                    undoStack.addLast(entry)
                    entry.items.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.Update -> {
                    dao.updateAnnotations(entry.after)
                    undoStack.addLast(entry)
                    entry.after.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
                is UndoEntry.PartialErase -> {
                    val newFragIds = dao.applyPartialEraseTransaction(
                        removedIds = entry.removedOriginals.map { it.id },
                        newFragments = entry.insertedFragments
                    )
                    val reInsertedFragments = entry.insertedFragments.zip(newFragIds) { frag, id ->
                        frag.copy(id = id)
                    }
                    undoStack.addLast(UndoEntry.PartialErase(entry.removedOriginals, reInsertedFragments))
                    entry.removedOriginals.firstOrNull()?.let { invalidateCacheForAnnotationEdit(it.documentId, null) }
                }
            }
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = redoStack.isNotEmpty()
            _hasUnsavedSessionEdits.value = true
        }
    }

    // ==================== WPS STAMPS & HANDWRITTEN SIGNATURE LIBRARY ====================

    fun updateActiveStampConfig(
        style: StampStyle,
        label: String,
        includeDate: Boolean,
        frameShape: StampFrameShape = _activeStampFrameShape.value,
        colorArgb: Int? = null
    ) {
        _activeCustomStampImagePath.value = null
        _activeStampStyle.value = style
        _activeStampLabel.value = label.ifBlank { style.defaultText }
        _activeStampIncludeDate.value = includeDate
        _activeStampFrameShape.value = frameShape
        val chosenColor = colorArgb ?: style.defaultColorArgb
        _activeStampCustomColorArgb.value = chosenColor
        _activeColorArgb.value = chosenColor
        toolColors[AnnotationToolType.STAMP] = chosenColor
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
            val outFile = withContext(Dispatchers.IO) {
                pdfEngine.flattenAnnotationsToPdf(
                    sourceFile = File(doc.filePath),
                    allAnnotations = anns,
                    overwriteOriginal = overwriteOriginal
                )
            }
            if (outFile != null) {
                _hasUnsavedSessionEdits.value = false
                if (overwriteOriginal) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
                    invalidateCacheForAnnotationEdit(doc.id, null)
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
                    openDocument(newId)
                }
            } else {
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
        _hasUnsavedSessionEdits.value = false
        sessionInitialAnnotations = null
        sessionSnapshotDocId = null
        navigateToScreen(AppScreen.DASHBOARD)
        viewModelScope.launch(Dispatchers.IO) {
            val outFile = pdfEngine.flattenAnnotationsToPdf(
                sourceFile = File(doc.filePath),
                allAnnotations = anns,
                overwriteOriginal = overwriteOriginal
            )
            if (outFile != null) {
                if (overwriteOriginal) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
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
                }
            } else {
                withContext(Dispatchers.Main) { showBanner("Could not create annotated PDF copy.") }
            }
        }
    }

    fun keepDraftAndExitReader() {
        _hasUnsavedSessionEdits.value = false
        sessionInitialAnnotations = null
        sessionSnapshotDocId = null
        navigateToScreen(AppScreen.DASHBOARD)
    }

    /**
     * Reverts ALL accidental/unwanted edits made during the current editing session back to the
     * exact pre-session snapshot and exits cleanly to Dashboard!
     */
    fun discardSessionChangesAndExit() {
        val doc = activeDocument.value ?: run {
            navigateToScreen(AppScreen.DASHBOARD)
            return
        }
        autoCleanDebounceJob?.cancel()
        pendingAutoCleanStrokes.clear()
        val snapshotToRestore = if (sessionSnapshotDocId == doc.id) sessionInitialAnnotations else null
        viewModelScope.launch {
            dao.deleteAllAnnotationsForDocument(doc.id)
            if (snapshotToRestore != null) {
                for (ann in snapshotToRestore) {
                    dao.insertAnnotation(ann.copy(id = 0))
                }
            }
            undoStack.clear()
            redoStack.clear()
            _canUndo.value = false
            _canRedo.value = false
            invalidateCacheForAnnotationEdit(doc.id, null)
            _selectedAnnotationId.value = null
            _hasUnsavedSessionEdits.value = false
            sessionInitialAnnotations = null
            sessionSnapshotDocId = null
            soundEngine.triggerHaptic(14L, 70)
            showBanner("Discarded unsaved edits")
            navigateToScreen(AppScreen.DASHBOARD)
        }
    }

    fun exportCurrentPageAsPng() {
        val doc = activeDocument.value ?: return
        val path = getEffectiveActiveFilePath() ?: doc.filePath
        val page = _currentPageIndex.value
        val pageAnns = activeAnnotations.value.filter { it.pageIndex == page }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                pdfEngine.exportAndSharePageAsPng(
                    filePath = path,
                    pageIndex = page,
                    annotations = pageAnns,
                    title = doc.title
                )
            }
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
            val success = withContext(Dispatchers.IO) {
                pdfEngine.appendNotebookPage(
                    sourceFile = File(doc.filePath),
                    paperStyle = style,
                    isLandscape = doc.isLandscape
                )
            }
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
            }
        }
    }

    // ==================== IMAGE TO PDF CONVERTER ====================

    fun addImagesFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val currentCount = _imageToPdfPages.value.size
            val remainingSlots = (DocumentConverters.MAX_SCANNER_BATCH_PAGES - currentCount).coerceAtLeast(1)
            val targetUris = uris.take(remainingSlots)
            // Adapt maxDim for massive 100..500+ batches so 500+ Full HD pages fit safely in heap
            val batchMaxDim = when {
                currentCount + targetUris.size > 250 -> 2048
                currentCount + targetUris.size > 100 -> 2400
                else -> 2800
            }
            val loaded = withContext(Dispatchers.Default) {
                val list = mutableListOf<EditableImagePage>()
                for (uri in targetUris) {
                    val bmp = DocumentConverters.loadBitmapFromUri(appContext, uri, maxDim = batchMaxDim)
                    if (bmp != null) {
                        val detectedQuad = DocumentConverters.detectDocumentQuad(bmp)
                        list.add(
                            EditableImagePage(
                                sourceUri = uri,
                                rawBitmap = bmp,
                                filterMode = ScannerFilterMode.AUTO_ENHANCE_HD,
                                autoEdgeCrop = true,
                                perspectiveQuad = detectedQuad,
                                deblur = 0.90f,
                                sharpen = 0.68f
                            )
                        )
                    }
                }
                list
            }
            _imageToPdfPages.value = _imageToPdfPages.value + loaded
            _isBusyProcessing.value = false
            if (loaded.isNotEmpty()) {
                showBanner("Auto-Cropped & Enhanced ${loaded.size} page(s) • Batch: ${_imageToPdfPages.value.size}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}")
            }
        }
    }

    fun addCapturedCameraBitmap(
        bitmap: Bitmap,
        filterMode: ScannerFilterMode = ScannerFilterMode.AUTO_ENHANCE_HD,
        autoEdgeCrop: Boolean = true,
        deblur: Float = 0.92f,
        sharpen: Float = 0.72f,
        marginGuard: Boolean = true,
        dewarpCurvedPage: Boolean = true,
        acneRemover: Boolean = true,
        whiteSmoother: Boolean = true,
        colorAccuracy: Boolean = true,
        ultraSharpText: Boolean = true
    ) {
        if (_imageToPdfPages.value.size >= DocumentConverters.MAX_SCANNER_BATCH_PAGES) {
            showBanner("Reached ${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} batch limit — ready to save Full HD PDF!")
            return
        }
        val detectedQuad = if (autoEdgeCrop) {
            DocumentConverters.detectPaperWithMarginGuard(bitmap, marginGuard = marginGuard).quad
        } else {
            com.example.converter.PerspectiveQuad()
        }
        _imageToPdfPages.value = _imageToPdfPages.value + EditableImagePage(
            rawBitmap = bitmap,
            filterMode = filterMode,
            autoEdgeCrop = autoEdgeCrop,
            perspectiveQuad = detectedQuad,
            deblur = deblur,
            sharpen = sharpen,
            marginGuard = marginGuard,
            dewarpCurvedPage = dewarpCurvedPage,
            acneRemover = acneRemover,
            whiteSmoother = whiteSmoother,
            colorAccuracy = colorAccuracy,
            ultraSharpText = ultraSharpText
        )
    }

    fun addCapturedBookSpreadPages(
        bitmap: Bitmap,
        filterMode: ScannerFilterMode = ScannerFilterMode.AUTO_ENHANCE_HD,
        rightToLeft: Boolean = false,
        deblur: Float = 0.92f,
        sharpen: Float = 0.72f,
        alreadyFocusBoxCropped: Boolean = false,
        marginGuard: Boolean = true,
        dewarpCurvedPage: Boolean = true,
        acneRemover: Boolean = true,
        whiteSmoother: Boolean = true,
        colorAccuracy: Boolean = true,
        ultraSharpText: Boolean = true
    ) {
        if (_imageToPdfPages.value.size >= DocumentConverters.MAX_SCANNER_BATCH_PAGES) {
            showBanner("Reached ${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} batch limit!")
            return
        }
        val (page1Bmp, page2Bmp) = DocumentConverters.splitBookSpreadIntoTwoPages(bitmap, rightToLeft)
        val p1 = EditableImagePage(
            id = System.nanoTime(),
            rawBitmap = page1Bmp,
            filterMode = filterMode,
            autoEdgeCrop = !alreadyFocusBoxCropped,
            perspectiveQuad = if (alreadyFocusBoxCropped) com.example.converter.PerspectiveQuad() else DocumentConverters.detectPaperWithMarginGuard(page1Bmp, marginGuard = marginGuard).quad,
            deblur = deblur,
            sharpen = sharpen,
            marginGuard = marginGuard,
            dewarpCurvedPage = dewarpCurvedPage,
            acneRemover = acneRemover,
            whiteSmoother = whiteSmoother,
            colorAccuracy = colorAccuracy,
            ultraSharpText = ultraSharpText
        )
        val p2 = EditableImagePage(
            id = System.nanoTime() + 1L,
            rawBitmap = page2Bmp,
            filterMode = filterMode,
            autoEdgeCrop = !alreadyFocusBoxCropped,
            perspectiveQuad = if (alreadyFocusBoxCropped) com.example.converter.PerspectiveQuad() else DocumentConverters.detectPaperWithMarginGuard(page2Bmp, marginGuard = marginGuard).quad,
            deblur = deblur,
            sharpen = sharpen,
            marginGuard = marginGuard,
            dewarpCurvedPage = dewarpCurvedPage,
            acneRemover = acneRemover,
            whiteSmoother = whiteSmoother,
            colorAccuracy = colorAccuracy,
            ultraSharpText = ultraSharpText
        )
        _imageToPdfPages.value = (_imageToPdfPages.value + listOf(p1, p2)).take(DocumentConverters.MAX_SCANNER_BATCH_PAGES)
    }

    fun addCapturedIdCardMergedPage(
        front: Bitmap,
        back: Bitmap,
        cardTypeLabel: String = "ID CARD • FRONT & BACK",
        filterMode: ScannerFilterMode = ScannerFilterMode.AUTO_ENHANCE_HD,
        deblur: Float = 0.90f,
        sharpen: Float = 0.70f,
        alreadyFocusBoxCropped: Boolean = false,
        marginGuard: Boolean = true,
        dewarpCurvedPage: Boolean = true,
        acneRemover: Boolean = true,
        whiteSmoother: Boolean = true,
        colorAccuracy: Boolean = true,
        ultraSharpText: Boolean = true
    ) {
        if (_imageToPdfPages.value.size >= DocumentConverters.MAX_SCANNER_BATCH_PAGES) {
            showBanner("Reached ${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} batch limit!")
            return
        }
        val frontCropped = if (alreadyFocusBoxCropped) front else DocumentConverters.warpPerspectiveQuad(front, DocumentConverters.detectPaperWithMarginGuard(front, marginGuard = marginGuard).quad, dewarpCurvedPage = dewarpCurvedPage)
        val backCropped = if (alreadyFocusBoxCropped) back else DocumentConverters.warpPerspectiveQuad(back, DocumentConverters.detectPaperWithMarginGuard(back, marginGuard = marginGuard).quad, dewarpCurvedPage = dewarpCurvedPage)
        val mergedA4 = DocumentConverters.mergeIdCardFrontAndBackOnA4(frontCropped, backCropped, cardTypeLabel)
        _imageToPdfPages.value = _imageToPdfPages.value + EditableImagePage(
            rawBitmap = mergedA4,
            filterMode = filterMode,
            autoEdgeCrop = false,
            deblur = deblur,
            sharpen = sharpen,
            marginGuard = marginGuard,
            dewarpCurvedPage = dewarpCurvedPage,
            acneRemover = acneRemover,
            whiteSmoother = whiteSmoother,
            colorAccuracy = colorAccuracy,
            ultraSharpText = ultraSharpText
        )
    }

    fun splitSelectedPageAsBookSpread(page: EditableImagePage, rightToLeft: Boolean = false) {
        val current = _imageToPdfPages.value.toMutableList()
        val idx = current.indexOfFirst { it.id == page.id }
        if (idx < 0) return
        val (leftBmp, rightBmp) = DocumentConverters.splitBookSpreadIntoTwoPages(page.rawBitmap, rightToLeft)
        val p1 = page.copy(
            id = System.nanoTime(),
            rawBitmap = leftBmp,
            perspectiveQuad = DocumentConverters.detectDocumentQuad(leftBmp)
        )
        val p2 = page.copy(
            id = System.nanoTime() + 1L,
            rawBitmap = rightBmp,
            perspectiveQuad = DocumentConverters.detectDocumentQuad(rightBmp)
        )
        current.removeAt(idx)
        current.add(idx, p2)
        current.add(idx, p1)
        _imageToPdfPages.value = current.take(DocumentConverters.MAX_SCANNER_BATCH_PAGES)
        showBanner("Book spread split into 2 pages (${if (rightToLeft) "R → L" else "L → R"})")
    }

    fun mergePageWithNextAsIdCardOnA4(frontPage: EditableImagePage) {
        val current = _imageToPdfPages.value.toMutableList()
        val idx = current.indexOfFirst { it.id == frontPage.id }
        if (idx < 0) return
        val backPage = current.getOrNull(idx + 1) ?: frontPage
        val mergedBmp = DocumentConverters.mergeIdCardFrontAndBackOnA4(
            front = frontPage.rawBitmap,
            back = backPage.rawBitmap,
            cardTypeLabel = "ID CARD • FRONT & BACK"
        )
        val mergedPage = frontPage.copy(
            id = System.nanoTime(),
            rawBitmap = mergedBmp,
            autoEdgeCrop = false,
            perspectiveQuad = com.example.converter.PerspectiveQuad()
        )
        if (backPage.id != frontPage.id && idx + 1 in current.indices) {
            current.removeAt(idx + 1)
        }
        current[idx] = mergedPage
        _imageToPdfPages.value = current
        showBanner("Combined Front + Back ID Card onto 1 A4 Sheet")
    }

    fun autoDetectPagePerspectiveQuad(page: EditableImagePage) {
        val detected = DocumentConverters.detectPaperWithMarginGuard(page.rawBitmap, marginGuard = page.marginGuard).quad
        updateEditableImagePage(page.copy(perspectiveQuad = detected, autoEdgeCrop = true))
        showBanner("Auto-Crop: Margin-safe 4-corner boundary locked")
    }

    fun applyPerspectiveDewarpPermanently(page: EditableImagePage) {
        if (page.perspectiveQuad.isFullFrame) return
        val dewarped = DocumentConverters.warpPerspectiveQuad(
            src = page.rawBitmap,
            quad = page.perspectiveQuad,
            dewarpCurvedPage = page.dewarpCurvedPage
        )
        updateEditableImagePage(
            page.copy(
                rawBitmap = dewarped,
                perspectiveQuad = com.example.converter.PerspectiveQuad()
            )
        )
        showBanner("Applied curved-page & perspective homography dewarp")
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
                deblur = source.deblur,
                autoEdgeCrop = source.autoEdgeCrop,
                stampOption = source.stampOption,
                customWatermarkText = source.customWatermarkText,
                marginGuard = source.marginGuard,
                dewarpCurvedPage = source.dewarpCurvedPage,
                acneRemover = source.acneRemover,
                whiteSmoother = source.whiteSmoother,
                colorAccuracy = source.colorAccuracy,
                ultraSharpText = source.ultraSharpText
            )
        }
        showBanner("Synced 200% sharp text, acne clean, white smooth & color balance to all ${_imageToPdfPages.value.size} pages")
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

    // ==================== 0..100% UNIVERSAL & EXTREME COMPRESSOR (PDF, PHOTO, VIDEO, GIF) ====================

    private val _compressorCategory = MutableStateFlow(CompressMediaType.PDF)
    val compressorCategory: StateFlow<CompressMediaType> = _compressorCategory.asStateFlow()

    private val _compressorInputItem = MutableStateFlow<CompressInputItem?>(null)
    val compressorInputItem: StateFlow<CompressInputItem?> = _compressorInputItem.asStateFlow()

    private val _compressorPercent = MutableStateFlow(65)
    val compressorPercent: StateFlow<Int> = _compressorPercent.asStateFlow()

    private val _compressorExtremeMode = MutableStateFlow(false)
    val compressorExtremeMode: StateFlow<Boolean> = _compressorExtremeMode.asStateFlow()

    private val _compressorGrayscalePdf = MutableStateFlow(false)
    val compressorGrayscalePdf: StateFlow<Boolean> = _compressorGrayscalePdf.asStateFlow()

    private val _isCompressingMedia = MutableStateFlow(false)
    val isCompressingMedia: StateFlow<Boolean> = _isCompressingMedia.asStateFlow()

    private val _compressionProgress = MutableStateFlow(0f)
    val compressionProgress: StateFlow<Float> = _compressionProgress.asStateFlow()

    private val _lastCompressionResult = MutableStateFlow<CompressionResult?>(null)
    val lastCompressionResult: StateFlow<CompressionResult?> = _lastCompressionResult.asStateFlow()

    fun openUniversalCompressor(
        initialCategory: CompressMediaType = CompressMediaType.PDF,
        preselectedDoc: DocumentEntity? = null
    ) {
        soundEngine.triggerHaptic(10L, 60)
        _compressorCategory.value = initialCategory
        _lastCompressionResult.value = null
        _currentScreen.value = AppScreen.UNIVERSAL_COMPRESSOR
        persistSessionNow()
        val targetDoc = preselectedDoc ?: activeDocument.value ?: allDocuments.value.firstOrNull()
        if (initialCategory == CompressMediaType.PDF && targetDoc != null) {
            selectLibraryPdfForCompression(targetDoc)
        }
    }

    fun selectCompressorCategory(category: CompressMediaType) {
        soundEngine.triggerHaptic(8L, 45)
        _compressorCategory.value = category
        _lastCompressionResult.value = null
        val current = _compressorInputItem.value
        if (current == null || current.mediaType != category) {
            if (category == CompressMediaType.PDF) {
                val doc = activeDocument.value ?: allDocuments.value.firstOrNull()
                if (doc != null) {
                    selectLibraryPdfForCompression(doc)
                } else {
                    _compressorInputItem.value = null
                }
            } else {
                _compressorInputItem.value = null
            }
        }
    }

    fun selectLibraryPdfForCompression(doc: DocumentEntity) {
        viewModelScope.launch {
            val file = File(doc.filePath)
            val inspected = compressionEngine.inspectLocalFile(
                file = file,
                mediaType = CompressMediaType.PDF,
                title = doc.title,
                linkedDocId = doc.id
            )
            if (inspected != null) {
                _compressorCategory.value = CompressMediaType.PDF
                _compressorInputItem.value = inspected
                _lastCompressionResult.value = null
            }
        }
    }

    fun loadExternalMediaForCompression(uri: Uri, forcedCategory: CompressMediaType? = null) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val item = compressionEngine.prepareInputFromUri(uri, forcedCategory)
            _isBusyProcessing.value = false
            if (item != null) {
                _compressorCategory.value = item.mediaType
                _compressorInputItem.value = item
                _lastCompressionResult.value = null
                showBanner("Loaded ${item.displayName} (${formatBytes(item.originalSizeBytes)})")
            } else {
                showBanner("Could not read selected media file.")
            }
        }
    }

    fun loadSampleMediaForCompression(category: CompressMediaType) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val sampleDir = File(appContext.cacheDir, "compressor_samples").apply { mkdirs() }
            val item = withContext(Dispatchers.IO) {
                when (category) {
                    CompressMediaType.PDF -> {
                        val existingDoc = allDocuments.value.firstOrNull()
                        if (existingDoc != null && File(existingDoc.filePath).exists()) {
                            compressionEngine.inspectLocalFile(
                                file = File(existingDoc.filePath),
                                mediaType = CompressMediaType.PDF,
                                title = existingDoc.title,
                                linkedDocId = existingDoc.id
                            )
                        } else {
                            val pdfFile = File(sampleDir, "Sample_Archival_Report.pdf")
                            SampleLibraryGenerator.createNotebookBasePdf(
                                targetFile = pdfFile,
                                title = "Sample Archival Report",
                                pageCount = 3,
                                paperStyle = NotebookPaperStyle.GRID_GRAPH,
                                isLandscape = false
                            )
                            compressionEngine.inspectLocalFile(pdfFile, CompressMediaType.PDF, "Sample Archival Report")
                        }
                    }
                    CompressMediaType.PHOTO -> {
                        val photoFile = File(sampleDir, "HighRes_Editorial_Cover.jpg")
                        val bmp = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(bmp)
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                        for (row in 0 until 24) {
                            paint.color = android.graphics.Color.rgb(
                                (20 + row * 9) % 255,
                                (70 + row * 6) % 255,
                                (165 + row * 3) % 255
                            )
                            canvas.drawRect(0f, row * 60f, 1080f, (row + 1) * 60f, paint)
                        }
                        paint.color = android.graphics.Color.WHITE
                        paint.textSize = 54f
                        canvas.drawText("Floo PDF High-Res Photo Sample", 120f, 700f, paint)
                        java.io.FileOutputStream(photoFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 99, fos)
                        }
                        compressionEngine.inspectLocalFile(photoFile, CompressMediaType.PHOTO, "HighRes Editorial Cover")
                    }
                    CompressMediaType.GIF -> {
                        val gifFile = File(sampleDir, "Animated_Pulse_Loop.gif")
                        val frames = (0 until 6).map { idx ->
                            val bmp = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
                            val c = android.graphics.Canvas(bmp)
                            c.drawColor(android.graphics.Color.rgb(18, 24, 42))
                            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.rgb(
                                    (40 + idx * 35) % 255,
                                    195,
                                    (255 - idx * 30).coerceAtLeast(40)
                                )
                            }
                            c.drawCircle(160f, 160f, 45f + idx * 16f, p)
                            bmp
                        }
                        java.io.FileOutputStream(gifFile).use { fos ->
                            com.example.converter.Gif89aLzwEncoder.encodeAnimatedGif(
                                frames = frames,
                                delayCentiseconds = 8,
                                colorBits = 7,
                                out = fos
                            )
                        }
                        compressionEngine.inspectLocalFile(gifFile, CompressMediaType.GIF, "Animated Pulse Loop")
                    }
                    CompressMediaType.VIDEO -> {
                        val videoFile = File(sampleDir, "Studio_Demo_Clip_720p.mp4")
                        if (!videoFile.exists() || videoFile.length() < 64_000L) {
                            // Build a realistic 320 KB sample MP4 stream container
                            val payload = ByteArray(320 * 1024)
                            val header = byteArrayOf(
                                0x00, 0x00, 0x00, 0x18,
                                'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
                                'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte()
                            )
                            System.arraycopy(header, 0, payload, 0, header.size)
                            for (i in header.size until payload.size) {
                                payload[i] = ((i * 31 + 17) and 0xFF).toByte()
                            }
                            videoFile.writeBytes(payload)
                        }
                        compressionEngine.inspectLocalFile(videoFile, CompressMediaType.VIDEO, "Studio Demo Clip 720p")
                    }
                }
            }
            _isBusyProcessing.value = false
            if (item != null) {
                _compressorCategory.value = category
                _compressorInputItem.value = item
                _lastCompressionResult.value = null
                showBanner("Loaded sample ${category.displayName} (${formatBytes(item.originalSizeBytes)})")
            }
        }
    }

    fun updateCompressorPercent(percent: Int) {
        _compressorPercent.value = percent.coerceIn(0, 100)
    }

    fun toggleCompressorExtremeMode(enabled: Boolean) {
        soundEngine.triggerHaptic(10L, 65)
        _compressorExtremeMode.value = enabled
        if (enabled) {
            _compressorPercent.value = 100
        }
    }

    fun toggleCompressorGrayscalePdf(enabled: Boolean) {
        _compressorGrayscalePdf.value = enabled
    }

    fun runUniversalCompression(forceExtreme: Boolean = false) {
        val current = _compressorInputItem.value
        if (current == null) {
            showBanner("Select or load a ${compressorCategory.value.displayName} file first.")
            return
        }
        val extreme = forceExtreme || _compressorExtremeMode.value
        if (forceExtreme) {
            _compressorExtremeMode.value = true
            _compressorPercent.value = 100
        }
        val targetPct = if (extreme) 100 else _compressorPercent.value.coerceIn(0, 100)
        soundEngine.triggerHaptic(12L, 75)

        viewModelScope.launch {
            _isCompressingMedia.value = true
            _compressionProgress.value = 0.05f
            val result = compressionEngine.compressMedia(
                item = current,
                compressionPercent = targetPct,
                isExtremeMode = extreme,
                preserveGrayscaleForExtremePdf = _compressorGrayscalePdf.value,
                onProgress = { progress ->
                    _compressionProgress.value = progress.coerceIn(0.05f, 1.0f)
                }
            )
            _isCompressingMedia.value = false
            _compressionProgress.value = 1.0f
            if (result != null) {
                _lastCompressionResult.value = result
                val modeName = if (result.isExtremeMode) "Extreme Compress" else "${result.appliedPercent}% Compress"
                showBanner(
                    "$modeName: ${formatBytes(result.originalBytes)} → ${formatBytes(result.compressedBytes)} (-${result.savedPercentage}%)"
                )
            } else {
                showBanner("Compression failed for ${current.displayName}.")
            }
        }
    }

    fun shareCompressedMediaResult(result: CompressionResult) {
        compressionEngine.shareCompressedResult(result)
    }

    fun saveCompressedPdfResultToLibrary(result: CompressionResult, overwriteOriginal: Boolean) {
        if (result.mediaType != CompressMediaType.PDF || !result.outputFile.exists()) return
        viewModelScope.launch {
            val docsDir = File(appContext.filesDir, "documents").apply { mkdirs() }
            val linkedId = result.linkedDocumentId
            val existingDoc = if (linkedId != null) dao.getDocumentById(linkedId) else null

            if (overwriteOriginal && existingDoc != null) {
                val targetFile = File(existingDoc.filePath)
                result.outputFile.copyTo(targetFile, overwrite = true)
                pdfEngine.clearCacheForFile(targetFile.absolutePath)
                val pages = pdfEngine.getPageCount(targetFile).coerceAtLeast(1)
                dao.updateDocument(
                    existingDoc.copy(
                        pageCount = pages,
                        fileSizeBytes = targetFile.length(),
                        lastOpenedAt = System.currentTimeMillis()
                    )
                )
                openDocument(existingDoc.id)
                showBanner("Replaced '${existingDoc.title}' (${formatBytes(targetFile.length())})")
            } else {
                val cleanName = result.title.replace(Regex("[^a-zA-Z0-9._\\- ()%]"), "_")
                val destFile = File(docsDir, "${cleanName}_${System.currentTimeMillis()}.pdf")
                result.outputFile.copyTo(destFile, overwrite = true)
                val pages = pdfEngine.getPageCount(destFile).coerceAtLeast(1)
                val newDocId = dao.insertDocument(
                    DocumentEntity(
                        title = result.title,
                        filePath = destFile.absolutePath,
                        folderName = "Compressed PDFs",
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = destFile.length(),
                        category = DocumentCategory.PDF.name,
                        coverColorHex = if (result.isExtremeMode) 0xFFEA580C else 0xFF0EA5E9
                    )
                )
                openDocument(newDocId)
                showBanner("Saved '${result.title}' to Library (${formatBytes(destFile.length())})")
            }
        }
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

    // ==================== WORD STUDIO (MICROSOFT WORD / WPS DOC EDITOR) ====================

    private val _activeWordDocId = MutableStateFlow<Long?>(null)
    val activeWordDocId: StateFlow<Long?> = _activeWordDocId.asStateFlow()

    private val _activeWordDoc = MutableStateFlow(WordDocTemplates.create(WordTemplateKind.BLANK))
    val activeWordDoc: StateFlow<WordDocumentData> = _activeWordDoc.asStateFlow()

    private val _hasUnsavedWordEdits = MutableStateFlow(false)
    val hasUnsavedWordEdits: StateFlow<Boolean> = _hasUnsavedWordEdits.asStateFlow()

    private val wordUndoStack = ArrayDeque<WordDocumentData>()
    private val wordRedoStack = ArrayDeque<WordDocumentData>()
    private val _wordCanUndo = MutableStateFlow(false)
    val wordCanUndo: StateFlow<Boolean> = _wordCanUndo.asStateFlow()
    private val _wordCanRedo = MutableStateFlow(false)
    val wordCanRedo: StateFlow<Boolean> = _wordCanRedo.asStateFlow()

    private fun refreshWordUndoFlags() {
        _wordCanUndo.value = wordUndoStack.isNotEmpty()
        _wordCanRedo.value = wordRedoStack.isNotEmpty()
    }

    fun createNewWordDocument(template: WordTemplateKind = WordTemplateKind.BLANK) {
        soundEngine.triggerHaptic(10L, 60)
        viewModelScope.launch {
            val data = WordDocTemplates.create(template)
            val docsDir = File(appContext.filesDir, "word_docs").apply { mkdirs() }
            val safeName = data.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "Document" }
            val file = File(docsDir, "${safeName}_${System.currentTimeMillis()}.foliodoc")
            withContext(Dispatchers.IO) {
                WordDocEngine.saveWordDocJson(file, data)
            }
            val stats = data.computeStats()
            val docId = dao.insertDocument(
                DocumentEntity(
                    title = data.title,
                    filePath = file.absolutePath,
                    folderName = "Word Docs",
                    pageCount = stats.estimatedPages,
                    currentPage = 0,
                    fileSizeBytes = file.length(),
                    category = DocumentCategory.WORD_DOC.name,
                    coverColorHex = template.accentHex
                )
            )
            wordUndoStack.clear()
            wordRedoStack.clear()
            refreshWordUndoFlags()
            _activeWordDocId.value = docId
            _activeWordDoc.value = data
            _hasUnsavedWordEdits.value = false
            _currentScreen.value = AppScreen.WORD_STUDIO
            persistSessionNow()
        }
    }

    fun openWordDocument(docId: Long) {
        viewModelScope.launch {
            val doc = dao.getDocumentById(docId) ?: return@launch
            val loaded = withContext(Dispatchers.IO) {
                WordDocEngine.loadWordDocJson(File(doc.filePath))
            } ?: WordDocumentData(title = doc.title)

            wordUndoStack.clear()
            wordRedoStack.clear()
            refreshWordUndoFlags()
            _activeWordDocId.value = doc.id
            _activeWordDoc.value = loaded
            _hasUnsavedWordEdits.value = false
            dao.updateDocument(doc.copy(lastOpenedAt = System.currentTimeMillis()))
            _currentScreen.value = AppScreen.WORD_STUDIO
            persistSessionNow()
        }
    }

    fun updateActiveWordDoc(data: WordDocumentData, recordUndo: Boolean = true) {
        val current = _activeWordDoc.value
        if (current == data) return
        if (recordUndo) {
            if (wordUndoStack.size >= 45) wordUndoStack.removeFirst()
            wordUndoStack.addLast(current)
            wordRedoStack.clear()
            refreshWordUndoFlags()
        }
        _activeWordDoc.value = data
        _hasUnsavedWordEdits.value = true
    }

    fun undoWordEdit() {
        if (wordUndoStack.isEmpty()) return
        soundEngine.triggerHaptic(8L, 45)
        val prev = wordUndoStack.removeLast()
        wordRedoStack.addLast(_activeWordDoc.value)
        _activeWordDoc.value = prev
        _hasUnsavedWordEdits.value = true
        refreshWordUndoFlags()
    }

    fun redoWordEdit() {
        if (wordRedoStack.isEmpty()) return
        soundEngine.triggerHaptic(8L, 45)
        val next = wordRedoStack.removeLast()
        wordUndoStack.addLast(_activeWordDoc.value)
        _activeWordDoc.value = next
        _hasUnsavedWordEdits.value = true
        refreshWordUndoFlags()
    }

    fun saveActiveWordDocument(showToast: Boolean = true) {
        viewModelScope.launch {
            val docId = _activeWordDocId.value
            val data = _activeWordDoc.value
            val docsDir = File(appContext.filesDir, "word_docs").apply { mkdirs() }
            val existing = if (docId != null) dao.getDocumentById(docId) else null
            val targetFile = if (existing != null) {
                File(existing.filePath)
            } else {
                val safeName = data.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "Document" }
                File(docsDir, "${safeName}_${System.currentTimeMillis()}.foliodoc")
            }
            val saved = withContext(Dispatchers.IO) {
                WordDocEngine.saveWordDocJson(targetFile, data)
            }
            if (saved) {
                val stats = data.computeStats()
                val now = System.currentTimeMillis()
                if (existing != null) {
                    dao.updateDocument(
                        existing.copy(
                            title = data.title.ifBlank { existing.title },
                            pageCount = stats.estimatedPages,
                            fileSizeBytes = targetFile.length(),
                            lastOpenedAt = now
                        )
                    )
                } else {
                    val newId = dao.insertDocument(
                        DocumentEntity(
                            title = data.title.ifBlank { "Untitled Document" },
                            filePath = targetFile.absolutePath,
                            folderName = "Word Docs",
                            pageCount = stats.estimatedPages,
                            currentPage = 0,
                            fileSizeBytes = targetFile.length(),
                            lastOpenedAt = now,
                            category = DocumentCategory.WORD_DOC.name,
                            coverColorHex = 0xFF2563EB
                        )
                    )
                    _activeWordDocId.value = newId
                }
                _hasUnsavedWordEdits.value = false
                persistSessionNow()
                if (showToast) showBanner("Saved '${data.title}'")
            } else if (showToast) {
                showBanner("Failed to save document.")
            }
        }
    }

    fun importWordFileToStudio(uri: Uri) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val fileName = pdfEngine.resolveDisplayName(uri) ?: "Document.docx"
            val importedData = WordDocEngine.importFromUri(appContext, uri, fileName)
            if (importedData != null) {
                val docsDir = File(appContext.filesDir, "word_docs").apply { mkdirs() }
                val safeName = importedData.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "Document" }
                val file = File(docsDir, "${safeName}_${System.currentTimeMillis()}.foliodoc")
                withContext(Dispatchers.IO) {
                    WordDocEngine.saveWordDocJson(file, importedData)
                }
                val stats = importedData.computeStats()
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = importedData.title,
                        filePath = file.absolutePath,
                        folderName = "Word Docs",
                        pageCount = stats.estimatedPages,
                        currentPage = 0,
                        fileSizeBytes = file.length(),
                        category = DocumentCategory.WORD_DOC.name,
                        coverColorHex = 0xFF2563EB
                    )
                )
                wordUndoStack.clear()
                wordRedoStack.clear()
                refreshWordUndoFlags()
                _activeWordDocId.value = docId
                _activeWordDoc.value = importedData
                _hasUnsavedWordEdits.value = false
                _isBusyProcessing.value = false
                _currentScreen.value = AppScreen.WORD_STUDIO
                persistSessionNow()
                showBanner("Opened '$fileName' in Word Studio")
            } else {
                _isBusyProcessing.value = false
                showBanner("Could not read '$fileName' as a Word/text document.")
            }
        }
    }

    fun insertPhotoIntoActiveWordDoc(uri: Uri, insertAfterIndex: Int? = null) {
        viewModelScope.launch {
            val pair = withContext(Dispatchers.IO) {
                WordDocEngine.copyImageUriToInternalWordMedia(appContext, uri)
            }
            if (pair == null) {
                showBanner("Could not load selected image.")
                return@launch
            }
            val current = _activeWordDoc.value
            val list = current.paragraphs.toMutableList()
            val idx = if (insertAfterIndex != null && insertAfterIndex in list.indices) {
                insertAfterIndex + 1
            } else {
                list.size
            }
            list.add(idx, WordParagraph(imagePath = pair.first, imageAspectRatio = pair.second))
            if (idx == list.lastIndex) {
                list.add(WordParagraph(text = ""))
            }
            updateActiveWordDoc(current.copy(paragraphs = list), recordUndo = true)
            showBanner("Inserted image into document")
        }
    }

    fun pasteClipboardIntoActiveWordDoc(context: Context, insertAfterIndex: Int? = null) {
        val clip = _activeClipboardItem.value
        val current = _activeWordDoc.value
        val list = current.paragraphs.toMutableList()
        val insertIdx = if (insertAfterIndex != null && insertAfterIndex in list.indices) {
            insertAfterIndex + 1
        } else {
            list.size
        }

        when (clip) {
            is FolioClipboardItem.ImageSnippetClip -> {
                viewModelScope.launch {
                    val copied = withContext(Dispatchers.IO) {
                        WordDocEngine.copyInternalBitmapPathToWordMedia(appContext, clip.imagePath)
                    }
                    if (copied != null) {
                        val updated = _activeWordDoc.value
                        val updatedList = updated.paragraphs.toMutableList()
                        val safeIdx = insertIdx.coerceIn(0, updatedList.size)
                        updatedList.add(safeIdx, WordParagraph(imagePath = copied.first, imageAspectRatio = copied.second))
                        updateActiveWordDoc(updated.copy(paragraphs = updatedList), recordUndo = true)
                        showBanner("Pasted copied image snippet into Word doc")
                    } else {
                        showBanner("Copied image snippet is no longer available.")
                    }
                }
                return
            }

            is FolioClipboardItem.TextClip -> {
                val lines = clip.text.replace("\r\n", "\n").split("\n").filter { it.isNotBlank() }
                if (lines.isNotEmpty()) {
                    lines.forEachIndexed { offset, line ->
                        list.add((insertIdx + offset).coerceIn(0, list.size), WordParagraph(text = line))
                    }
                    updateActiveWordDoc(current.copy(paragraphs = list), recordUndo = true)
                    showBanner("Pasted copied text into Word doc")
                    return
                }
            }

            is FolioClipboardItem.AnnotationsClip -> {
                val extractedTexts = clip.annotations.mapNotNull { ann ->
                    when (ann.toolType) {
                        AnnotationToolType.TEXT.name, AnnotationToolType.TEXT_EDIT.name ->
                            TextEditPayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotEmpty() }
                        AnnotationToolType.STICKY_NOTE.name ->
                            StickyNotePayload.extractPlainText(ann.textContent).trim().takeIf { it.isNotEmpty() }
                        else -> null
                    }
                }.ifEmpty {
                    listOfNotNull(clip.extractedText.trim().takeIf { it.isNotEmpty() })
                }
                if (extractedTexts.isNotEmpty()) {
                    extractedTexts.forEachIndexed { offset, txt ->
                        list.add((insertIdx + offset).coerceIn(0, list.size), WordParagraph(text = txt))
                    }
                    updateActiveWordDoc(current.copy(paragraphs = list), recordUndo = true)
                    showBanner("Pasted copied content into Word doc")
                    return
                }
            }

            null -> {}
        }

        // Fallback to Android system clipboard text
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val sysText = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        if (!sysText.isNullOrBlank()) {
            val lines = sysText.replace("\r\n", "\n").split("\n").filter { it.isNotBlank() }
            lines.forEachIndexed { offset, line ->
                list.add((insertIdx + offset).coerceIn(0, list.size), WordParagraph(text = line))
            }
            updateActiveWordDoc(current.copy(paragraphs = list), recordUndo = true)
            showBanner("Pasted clipboard text into Word doc")
        } else {
            showBanner("Clipboard is empty — copy text or an area from a PDF first.")
        }
    }

    fun exportActiveWordDocToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val data = _activeWordDoc.value
            val ok = withContext(Dispatchers.IO) {
                try {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        WordDocEngine.exportToDocxStream(data, out)
                        true
                    } ?: false
                } catch (_: Exception) {
                    false
                }
            }
            _isBusyProcessing.value = false
            showBanner(if (ok) "Saved '${data.title}.docx'" else "Failed to export .docx file.")
        }
    }

    fun shareActiveWordDocAsDocx() {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val data = _activeWordDoc.value
            val exportDir = File(appContext.cacheDir, "word_exports").apply { mkdirs() }
            val safeName = data.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "Document" }
            val outFile = File(exportDir, "$safeName.docx")
            val ok = withContext(Dispatchers.IO) {
                WordDocEngine.exportToDocxFile(data, outFile)
            }
            _isBusyProcessing.value = false
            if (ok) {
                WordDocEngine.shareDocxFile(appContext, outFile, data.title)
            } else {
                showBanner("Could not export .docx for sharing.")
            }
        }
    }

    fun exportActiveWordToPdf(openInReader: Boolean = true) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val data = _activeWordDoc.value
            val outDir = File(appContext.filesDir, "folios").apply { mkdirs() }
            val safeName = data.title.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "Document" }
            val outFile = File(outDir, "${safeName}_word_${System.currentTimeMillis()}.pdf")
            val created = WordDocEngine.exportToPdfFile(appContext, data, outFile)
            if (created != null) {
                val pages = pdfEngine.getPageCount(created).coerceAtLeast(1)
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = "${data.title} (PDF)",
                        filePath = created.absolutePath,
                        folderName = "Word Exports",
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = created.length(),
                        category = DocumentCategory.DOC_PDF.name,
                        coverColorHex = 0xFF2563EB
                    )
                )
                _isBusyProcessing.value = false
                if (openInReader) {
                    openDocument(docId)
                }
                showBanner("Exported '${data.title}' to $pages-page PDF")
            } else {
                _isBusyProcessing.value = false
                showBanner("PDF export failed.")
            }
        }
    }

    fun printActiveWordDoc(activityContext: Context) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val data = _activeWordDoc.value
            val outDir = File(appContext.cacheDir, "word_print").apply { mkdirs() }
            val outFile = File(outDir, "print_${System.currentTimeMillis()}.pdf")
            val created = WordDocEngine.exportToPdfFile(appContext, data, outFile)
            _isBusyProcessing.value = false
            if (created != null) {
                pdfEngine.printPdfDocument(activityContext, created, data.title)
            } else {
                showBanner("Unable to prepare print preview.")
            }
        }
    }

    fun clearReadingHistory() {
        viewModelScope.launch {
            dao.clearAllHistory()
            showBanner("Cleared reading history")
        }
    }

    // ==================== SCIENCE & ICT PRACTICAL LAB EXPORT BRIDGE ====================

    fun exportLabReportToPdf(report: LabExperimentReport, openInReader: Boolean = true) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = LabExportBridge.generateLabReportPdf(appContext, report)
            if (outFile != null && outFile.exists()) {
                val pages = withContext(Dispatchers.IO) {
                    pdfEngine.getPageCount(outFile).coerceAtLeast(1)
                }
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = report.title,
                        filePath = outFile.absolutePath,
                        folderName = "Science & ICT Lab",
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        category = DocumentCategory.PDF.name,
                        coverColorHex = report.discipline.accentHex
                    )
                )
                _isBusyProcessing.value = false
                if (openInReader) {
                    openDocument(docId)
                }
                showBanner("Exported '${report.title}' to PDF ($pages p)")
            } else {
                _isBusyProcessing.value = false
                showBanner("Unable to export Lab PDF.")
            }
        }
    }

    fun createStudyNoteFromLabReport(report: LabExperimentReport) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val outFile = LabExportBridge.generateLabReportPdf(appContext, report)
            if (outFile != null && outFile.exists()) {
                val pages = withContext(Dispatchers.IO) {
                    pdfEngine.getPageCount(outFile).coerceAtLeast(1)
                }
                val docId = dao.insertDocument(
                    DocumentEntity(
                        title = "${report.title} (Note)",
                        filePath = outFile.absolutePath,
                        folderName = "Lab Notebooks",
                        pageCount = pages,
                        currentPage = 0,
                        fileSizeBytes = outFile.length(),
                        category = DocumentCategory.NOTEBOOK.name,
                        paperStyle = NotebookPaperStyle.GRID_GRAPH.name,
                        coverColorHex = report.discipline.accentHex
                    )
                )
                _isBusyProcessing.value = false
                openDocument(docId)
                setActiveTool(AnnotationToolType.PEN)
                showBanner("Created Study Note '${report.title}'")
            } else {
                _isBusyProcessing.value = false
                showBanner("Unable to create Lab Study Note.")
            }
        }
    }

    fun appendLabReportToExistingNote(report: LabExperimentReport, targetNote: DocumentEntity) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val noteFile = File(targetNote.filePath)
            val success = LabExportBridge.appendReportToExistingPdf(appContext, noteFile, report)
            if (success) {
                pdfEngine.clearCacheForFile(noteFile.absolutePath)
                val newPageCount = withContext(Dispatchers.IO) {
                    pdfEngine.getPageCount(noteFile).coerceAtLeast(targetNote.pageCount)
                }
                val updated = targetNote.copy(
                    pageCount = newPageCount,
                    currentPage = (newPageCount - 1).coerceAtLeast(0),
                    fileSizeBytes = noteFile.length(),
                    lastOpenedAt = System.currentTimeMillis()
                )
                dao.updateDocument(updated)
                _isBusyProcessing.value = false
                openDocument(updated.id)
                setActiveTool(AnnotationToolType.PEN)
                showBanner("Attached Lab Report to '${targetNote.title}'")
            } else {
                _isBusyProcessing.value = false
                showBanner("Could not append report to '${targetNote.title}'.")
            }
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
