package com.example.core.database

import android.content.Context
import com.example.ui.theme.FolioThemeMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.DashboardSection

data class RestoredSessionSnapshot(
    val screen: AppScreen,
    val activeDocumentId: Long?,
    val pageIndex: Int,
    val dashboardSection: DashboardSection,
    val selectedFolder: String?,
    val isFullScreenLocked: Boolean,
    val docToPdfTitle: String,
    val docToPdfBody: String,
    val hasPriorSession: Boolean,
    val wasCleanExit: Boolean
)

/**
 * Synchronous, process-death-proof persistent session store backed by SharedPreferences.
 * Ensures that pressing Home, switching across 3-4+ heavy apps, or returning from Recents
 * restores the exact screen, PDF, page, tab, folder, fullscreen lock, and theme on Frame 0
 * with zero flash or reload.
 */
class FolioSessionCache(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "folio_persistent_session_cache",
        Context.MODE_PRIVATE
    )

    fun readSessionSnapshot(): RestoredSessionSnapshot {
        val screenName = prefs.getString(KEY_SCREEN, null)
        val rawScreen = screenName?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
            ?: AppScreen.DASHBOARD
        val docId = prefs.getLong(KEY_ACTIVE_DOC_ID, -1L).takeIf { it > 0L }
        val safeScreen = if ((rawScreen == AppScreen.READER_EDITOR || rawScreen == AppScreen.PDF_MANAGEMENT_STUDIO) && docId == null) {
            AppScreen.DASHBOARD
        } else if (rawScreen == AppScreen.WORD_STUDIO && docId == null) {
            AppScreen.DASHBOARD
        } else {
            rawScreen
        }
        val section = prefs.getString(KEY_DASHBOARD_SECTION, null)?.let {
            runCatching { DashboardSection.valueOf(it) }.getOrNull()
        } ?: DashboardSection.RECENT

        return RestoredSessionSnapshot(
            screen = safeScreen,
            activeDocumentId = docId,
            pageIndex = prefs.getInt(KEY_PAGE_INDEX, 0).coerceAtLeast(0),
            dashboardSection = section,
            selectedFolder = prefs.getString(KEY_SELECTED_FOLDER, null),
            isFullScreenLocked = prefs.getBoolean(KEY_FULLSCREEN_LOCKED, false),
            docToPdfTitle = prefs.getString(KEY_DOC_TITLE, DEFAULT_DOC_TITLE) ?: DEFAULT_DOC_TITLE,
            docToPdfBody = prefs.getString(KEY_DOC_BODY, DEFAULT_DOC_BODY) ?: DEFAULT_DOC_BODY,
            hasPriorSession = prefs.getBoolean(KEY_HAS_SESSION, false),
            wasCleanExit = prefs.getBoolean(KEY_CLEAN_EXIT, false)
        )
    }

    fun markCleanExit(clean: Boolean) {
        prefs.edit().putBoolean(KEY_CLEAN_EXIT, clean).apply()
    }

    fun readInitialSettings(): UserSettingsState {
        val theme = prefs.getString(KEY_THEME_MODE, null)?.let {
            runCatching { FolioThemeMode.valueOf(it) }.getOrNull()
        } ?: FolioThemeMode.MIDNIGHT_NEON
        val filter = prefs.getString(KEY_READER_FILTER, null)?.let {
            runCatching { ReaderColorFilterMode.valueOf(it) }.getOrNull()
        } ?: ReaderColorFilterMode.NORMAL
        val layout = prefs.getString(KEY_READING_LAYOUT, null)?.let {
            runCatching { ReadingLayoutMode.valueOf(it) }.getOrNull()
        } ?: ReadingLayoutMode.BOOK_CURL
        val quality = prefs.getString(KEY_RENDER_QUALITY, null)?.let {
            runCatching { PdfRenderQuality.valueOf(it) }.getOrNull()
        } ?: PdfRenderQuality.HIGH_HD
        val sort = prefs.getString(KEY_SORT_ORDER, null)?.let {
            runCatching { DocumentSortOrder.valueOf(it) }.getOrNull()
        } ?: DocumentSortOrder.RECENT
        val refreshRate = prefs.getString(KEY_REFRESH_RATE, null)?.let {
            runCatching { RefreshRateMode.valueOf(it) }.getOrNull()
        } ?: RefreshRateMode.AUTO_ADAPTIVE

        return UserSettingsState(
            themeMode = theme,
            followSystemDark = prefs.getBoolean(KEY_FOLLOW_SYSTEM_DARK, false),
            isGridView = prefs.getBoolean(KEY_IS_GRID_VIEW, false),
            documentSortOrder = sort,
            defaultReadingLayout = layout,
            landscapeTwoPageSpread = prefs.getBoolean(KEY_LANDSCAPE_TWO_PAGE, true),
            pdfRenderQuality = quality,
            refreshRateMode = refreshRate,
            readerFilterMode = filter,
            customBrightness = prefs.getFloat(KEY_BRIGHTNESS, 1.0f),
            masterSoundEnabled = prefs.getBoolean(KEY_MASTER_SOUND, true)
        )
    }

    fun saveSettingsMirror(settings: UserSettingsState) {
        prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_FOLLOW_SYSTEM_DARK, settings.followSystemDark)
            .putBoolean(KEY_IS_GRID_VIEW, settings.isGridView)
            .putString(KEY_SORT_ORDER, settings.documentSortOrder.name)
            .putString(KEY_READING_LAYOUT, settings.defaultReadingLayout.name)
            .putBoolean(KEY_LANDSCAPE_TWO_PAGE, settings.landscapeTwoPageSpread)
            .putString(KEY_RENDER_QUALITY, settings.pdfRenderQuality.name)
            .putString(KEY_REFRESH_RATE, settings.refreshRateMode.name)
            .putString(KEY_READER_FILTER, settings.readerFilterMode.name)
            .putFloat(KEY_BRIGHTNESS, settings.customBrightness)
            .putBoolean(KEY_MASTER_SOUND, settings.masterSoundEnabled)
            .apply()
    }

    fun saveSession(
        screen: AppScreen,
        activeDocumentId: Long?,
        pageIndex: Int,
        dashboardSection: DashboardSection,
        selectedFolder: String?,
        isFullScreenLocked: Boolean,
        docToPdfTitle: String,
        docToPdfBody: String
    ) {
        prefs.edit()
            .putBoolean(KEY_HAS_SESSION, true)
            .putBoolean(KEY_CLEAN_EXIT, false)
            .putString(KEY_SCREEN, screen.name)
            .putLong(KEY_ACTIVE_DOC_ID, activeDocumentId ?: -1L)
            .putInt(KEY_PAGE_INDEX, pageIndex.coerceAtLeast(0))
            .putString(KEY_DASHBOARD_SECTION, dashboardSection.name)
            .putString(KEY_SELECTED_FOLDER, selectedFolder)
            .putBoolean(KEY_FULLSCREEN_LOCKED, isFullScreenLocked)
            .putString(KEY_DOC_TITLE, docToPdfTitle)
            .putString(KEY_DOC_BODY, docToPdfBody)
            .putLong(KEY_LAST_SAVED_MS, System.currentTimeMillis())
            .apply()
    }

    companion object {
        private const val KEY_HAS_SESSION = "has_session"
        private const val KEY_CLEAN_EXIT = "clean_exit"
        private const val KEY_SCREEN = "last_screen"
        private const val KEY_ACTIVE_DOC_ID = "last_active_doc_id"
        private const val KEY_PAGE_INDEX = "last_page_index"
        private const val KEY_DASHBOARD_SECTION = "last_dashboard_section"
        private const val KEY_SELECTED_FOLDER = "last_selected_folder"
        private const val KEY_FULLSCREEN_LOCKED = "last_fullscreen_locked"
        private const val KEY_DOC_TITLE = "last_doc_title"
        private const val KEY_DOC_BODY = "last_doc_body"
        private const val KEY_LAST_SAVED_MS = "last_saved_ms"

        private const val KEY_THEME_MODE = "mirror_theme_mode"
        private const val KEY_FOLLOW_SYSTEM_DARK = "mirror_follow_system_dark"
        private const val KEY_IS_GRID_VIEW = "mirror_is_grid_view"
        private const val KEY_SORT_ORDER = "mirror_sort_order"
        private const val KEY_READING_LAYOUT = "mirror_reading_layout"
        private const val KEY_LANDSCAPE_TWO_PAGE = "mirror_landscape_two_page"
        private const val KEY_RENDER_QUALITY = "mirror_render_quality"
        private const val KEY_REFRESH_RATE = "mirror_refresh_rate"
        private const val KEY_READER_FILTER = "mirror_reader_filter"
        private const val KEY_BRIGHTNESS = "mirror_brightness"
        private const val KEY_MASTER_SOUND = "mirror_master_sound"

        const val DEFAULT_DOC_TITLE = "Editorial Manuscript"
        const val DEFAULT_DOC_BODY =
            "# I. Introduction to the Manuscript\n\n" +
                "Import any DOC, DOCX, RTF, or TXT document from your device, or compose directly inside this studio to generate a finely typeset archival PDF.\n\n" +
                "# II. Key Capabilities\n\n" +
                "Paragraph formatting, section headings, custom margins, and running page numbers are preserved automatically across multi-page output."
    }
}
