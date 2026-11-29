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
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.AppDatabase
import com.example.core.database.BookmarkEntity
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.FolioPreferences
import com.example.core.database.HistoryEntity
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.PageFitMode
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.ReadingLayoutMode
import com.example.core.database.UserSettingsState
import com.example.core.sound.PhysicalSoundEngine
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PdfMetadataInfo
import com.example.pdf.engine.PdfSearchResult
import com.example.pdf.engine.SampleLibraryGenerator
import com.example.pdf.engine.TocItem
import com.example.ui.theme.FolioThemeMode
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    val pdfEngine = PdfEngine(appContext)
    val soundEngine = PhysicalSoundEngine(appContext)

    // Navigation & Dashboard State
    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _dashboardSection = MutableStateFlow(DashboardSection.RECENT)
    val dashboardSection: StateFlow<DashboardSection> = _dashboardSection.asStateFlow()

    private val _selectedFolderFilter = MutableStateFlow<String?>(null)
    val selectedFolderFilter: StateFlow<String?> = _selectedFolderFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _isBusyProcessing = MutableStateFlow(false)
    val isBusyProcessing: StateFlow<Boolean> = _isBusyProcessing.asStateFlow()

    // Reactive Database & DataStore Flows
    val userSettings: StateFlow<UserSettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettingsState())

    val allDocuments: StateFlow<List<DocumentEntity>> = dao.observeAllDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredDocuments: StateFlow<List<DocumentEntity>> = dao.observeStarredDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val readingHistory: StateFlow<List<HistoryEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Document & Reader State
    private val _activeDocumentId = MutableStateFlow<Long?>(null)
    val activeDocumentId: StateFlow<Long?> = _activeDocumentId.asStateFlow()

    val activeDocument: StateFlow<DocumentEntity?> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeDocumentById(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeAnnotations: StateFlow<List<AnnotationEntity>> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeAnnotationsForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBookmarks: StateFlow<List<BookmarkEntity>> = _activeDocumentId
        .flatMapLatest { id -> if (id != null) dao.observeBookmarksForDocument(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentPageIndex = MutableStateFlow(0)
    val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

    // Password-Protected PDF State
    private val _requiresPasswordUnlock = MutableStateFlow(false)
    val requiresPasswordUnlock: StateFlow<Boolean> = _requiresPasswordUnlock.asStateFlow()

    private val _unlockedSessionFilePath = MutableStateFlow<String?>(null)
    val unlockedSessionFilePath: StateFlow<String?> = _unlockedSessionFilePath.asStateFlow()

    // Reader Features State (TOC, Search in PDF, Extracted Page Text, Metadata, TTS, Orientation Lock)
    private val _tocItems = MutableStateFlow<List<TocItem>>(emptyList())
    val tocItems: StateFlow<List<TocItem>> = _tocItems.asStateFlow()

    private val _inPdfSearchResults = MutableStateFlow<List<PdfSearchResult>>(emptyList())
    val inPdfSearchResults: StateFlow<List<PdfSearchResult>> = _inPdfSearchResults.asStateFlow()

    private val _currentPageSelectableText = MutableStateFlow("")
    val currentPageSelectableText: StateFlow<String> = _currentPageSelectableText.asStateFlow()

    private val _activeMetadata = MutableStateFlow<PdfMetadataInfo?>(null)
    val activeMetadata: StateFlow<PdfMetadataInfo?> = _activeMetadata.asStateFlow()

    private val _orientationLockMode = MutableStateFlow(0) // 0 = Auto, 1 = Portrait Lock, 2 = Landscape Lock
    val orientationLockMode: StateFlow<Int> = _orientationLockMode.asStateFlow()

    // Editor & Undo/Redo Stack
    private val _activeTool = MutableStateFlow(AnnotationToolType.NONE)
    val activeTool: StateFlow<AnnotationToolType> = _activeTool.asStateFlow()

    private val _activeColorArgb = MutableStateFlow(0xFFEA580C.toInt())
    val activeColorArgb: StateFlow<Int> = _activeColorArgb.asStateFlow()

    private val _activeStrokeWidth = MutableStateFlow(5.5f)
    val activeStrokeWidth: StateFlow<Float> = _activeStrokeWidth.asStateFlow()

    private val _activeOpacity = MutableStateFlow(1.0f)
    val activeOpacity: StateFlow<Float> = _activeOpacity.asStateFlow()

    private val _selectedAnnotationId = MutableStateFlow<Long?>(null)
    val selectedAnnotationId: StateFlow<Long?> = _selectedAnnotationId.asStateFlow()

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

    // Image-to-PDF Workspace State
    private val _imageToPdfPages = MutableStateFlow<List<EditableImagePage>>(emptyList())
    val imageToPdfPages: StateFlow<List<EditableImagePage>> = _imageToPdfPages.asStateFlow()

    // Document-to-PDF Workspace State
    private val _docToPdfTitle = MutableStateFlow("Editorial Manuscript")
    val docToPdfTitle: StateFlow<String> = _docToPdfTitle.asStateFlow()

    private val _docToPdfBody = MutableStateFlow(
        "# I. Introduction to the Manuscript\n\n" +
            "Import any DOC, DOCX, RTF, or TXT document from your device, or compose directly inside this studio to generate a finely typeset archival PDF.\n\n" +
            "# II. Key Capabilities\n\n" +
            "Paragraph formatting, section headings, custom margins, and running page numbers are preserved automatically across multi-page output."
    )
    val docToPdfBody: StateFlow<String> = _docToPdfBody.asStateFlow()

    init {
        // Seed initial editorial PDF books on first launch
        viewModelScope.launch {
            SampleLibraryGenerator.ensureSeeded(appContext, dao)
        }

        // Sync sound & haptic settings with PhysicalSoundEngine
        viewModelScope.launch {
            userSettings.collect { s ->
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

    fun navigateToScreen(screen: AppScreen) {
        soundEngine.triggerHaptic(8L, 45)
        if (screen != AppScreen.READER_EDITOR) {
            stopTts()
        }
        _currentScreen.value = screen
    }

    fun selectDashboardSection(section: DashboardSection) {
        soundEngine.triggerHaptic(8L, 45)
        _dashboardSection.value = section
        if (section != DashboardSection.FOLDERS) {
            _selectedFolderFilter.value = null
        }
    }

    fun selectFolderFilter(folder: String?) {
        soundEngine.triggerHaptic(8L, 45)
        _selectedFolderFilter.value = folder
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
        }
    }

    fun setCurrentPage(newPageIndex: Int, playSound: Boolean = false, isFastTurn: Boolean = false) {
        val doc = activeDocument.value ?: return
        val clamped = newPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        if (clamped == _currentPageIndex.value && !playSound) return
        _currentPageIndex.value = clamped
        _selectedAnnotationId.value = null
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
        // Set sensible default thickness/opacity for highlighter vs pen/pencil
        when (tool) {
            AnnotationToolType.HIGHLIGHTER -> {
                _activeStrokeWidth.value = 18f
                _activeOpacity.value = 0.40f
            }
            AnnotationToolType.MARKER -> {
                _activeStrokeWidth.value = 12f
                _activeOpacity.value = 0.88f
            }
            AnnotationToolType.PENCIL -> {
                _activeStrokeWidth.value = 3.5f
                _activeOpacity.value = 0.85f
            }
            AnnotationToolType.PEN -> {
                _activeStrokeWidth.value = 5.0f
                _activeOpacity.value = 1.0f
            }
            else -> {
                if (_activeOpacity.value < 0.5f) _activeOpacity.value = 1.0f
            }
        }
    }

    fun setActiveColor(colorArgb: Int) {
        soundEngine.triggerHaptic(6L, 40)
        _activeColorArgb.value = colorArgb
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
        _activeStrokeWidth.value = width.coerceIn(1.5f, 36f)
    }

    fun setActiveOpacity(opacity: Float) {
        _activeOpacity.value = opacity.coerceIn(0.15f, 1.0f)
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
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun updateAnnotation(annotation: AnnotationEntity) {
        viewModelScope.launch {
            dao.updateAnnotation(annotation)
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
            activeDocument.value?.let { doc ->
                pdfEngine.clearCacheForFile(doc.filePath)
            }
        }
    }

    fun flattenCurrentDocumentAnnotations(overwriteOriginal: Boolean) {
        val doc = activeDocument.value ?: return
        val anns = activeAnnotations.value
        if (anns.isEmpty()) {
            showBanner("No annotations to flatten.")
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
                if (overwriteOriginal) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.updateDocument(doc.copy(fileSizeBytes = outFile.length()))
                    _isBusyProcessing.value = false
                    showBanner("Flattened annotations directly into '${doc.title}'.")
                } else {
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = "${doc.title} (Flattened)",
                            filePath = outFile.absolutePath,
                            fileSizeBytes = outFile.length(),
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    _isBusyProcessing.value = false
                    openDocument(newId)
                    showBanner("Saved flattened copy '${doc.title} (Flattened)'.")
                }
            } else {
                _isBusyProcessing.value = false
                showBanner("Could not flatten annotations.")
            }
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

    fun addCapturedCameraBitmap(bitmap: Bitmap) {
        _imageToPdfPages.value = _imageToPdfPages.value + EditableImagePage(rawBitmap = bitmap)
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

    fun compressDocument(doc: DocumentEntity, qualityFactor: Float, overwriteOriginal: Boolean) {
        viewModelScope.launch {
            _isBusyProcessing.value = true
            val originalSize = File(doc.filePath).length()
            val outFile = pdfEngine.compressPdf(
                sourceFile = File(doc.filePath),
                qualityFactor = qualityFactor,
                overwriteOriginal = overwriteOriginal
            )
            _isBusyProcessing.value = false
            if (outFile != null) {
                val newSize = outFile.length()
                if (overwriteOriginal) {
                    dao.updateDocument(doc.copy(fileSizeBytes = newSize))
                    openDocument(doc.id)
                    showBanner("Compressed '${doc.title}' (${formatBytes(originalSize)} → ${formatBytes(newSize)})")
                } else {
                    val newId = dao.insertDocument(
                        doc.copy(
                            id = 0,
                            title = "${doc.title} (Compressed)",
                            filePath = outFile.absolutePath,
                            fileSizeBytes = newSize,
                            createdAt = System.currentTimeMillis(),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    )
                    openDocument(newId)
                    showBanner("Saved compressed copy (${formatBytes(newSize)})")
                }
            } else {
                showBanner("Compression failed.")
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

    fun updateReadingLayout(mode: ReadingLayoutMode) {
        soundEngine.triggerHaptic(8L, 50)
        viewModelScope.launch { preferences.setReadingLayout(mode) }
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
