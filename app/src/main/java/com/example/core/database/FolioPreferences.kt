package com.example.core.database

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.FolioThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "folio_user_preferences")

enum class ReadingLayoutMode(val displayName: String, val shortName: String) {
    BOOK_CURL("Physical 3D Book", "3D Book"),
    SINGLE_HORIZONTAL("Single Horizontal", "Horizontal"),
    SINGLE_VERTICAL("Single Vertical", "Vertical"),
    DOUBLE_LANDSCAPE("Double Spread", "2-Page Spread"),
    CONTINUOUS_VERTICAL("Continuous Scroll", "Continuous")
}

enum class ReaderColorFilterMode(val displayName: String, val swatchHex: Long) {
    NORMAL("Original", 0xFFFFFFFF),
    CREAM("Warm Cream", 0xFFF5EFE2),
    EYE_RELAX_AMBER("Amber Relax", 0xFFF4E2BE),
    EYE_CARE_GREEN("Sage Eye-Care", 0xFFDCECD9),
    EYE_RELAX_MINT("Mint Calm", 0xFFDFEFEA),
    SEPIA("Vintage Sepia", 0xFFE7D9BE),
    EYE_RELAX_TWILIGHT("Twilight Dim", 0xFF1A2330),
    NIGHT_INVERT("Night Dark", 0xFF101014)
}

enum class PageFitMode(val displayName: String) {
    FIT_PAGE("Fit Page"),
    FIT_WIDTH("Fit Width")
}

enum class PdfRenderQuality(val displayName: String, val baseWidthPx: Int) {
    STANDARD("Standard HD (1600px)", 1600),
    HIGH_HD("Ultra Crisp (2160px)", 2160),
    ULTRA_4K("Archival 4K (2880px)", 2880)
}

enum class DocumentSortOrder(val displayName: String) {
    RECENT("Recent"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Largest"),
    PROGRESS_DESC("Progress")
}

enum class RefreshRateMode(val displayName: String, val shortLabel: String) {
    AUTO_ADAPTIVE("Auto Adaptive", "Auto"),
    HZ_120("120Hz Ultra", "120Hz"),
    HZ_90("90Hz Smooth", "90Hz"),
    HZ_60("60Hz Battery", "60Hz")
}

data class UserSettingsState(
    val themeMode: FolioThemeMode = FolioThemeMode.PREMIUM_ORANGE_LIGHT,
    val followSystemDark: Boolean = false,
    val isGridView: Boolean = true,
    val documentSortOrder: DocumentSortOrder = DocumentSortOrder.RECENT,
    val defaultReadingLayout: ReadingLayoutMode = ReadingLayoutMode.BOOK_CURL,
    val landscapeTwoPageSpread: Boolean = true,
    val pdfRenderQuality: PdfRenderQuality = PdfRenderQuality.HIGH_HD,
    val refreshRateMode: RefreshRateMode = RefreshRateMode.AUTO_ADAPTIVE,
    val readerFilterMode: ReaderColorFilterMode = ReaderColorFilterMode.NORMAL,
    val pageFitMode: PageFitMode = PageFitMode.FIT_PAGE,
    val customBrightness: Float = 1.0f,
    val masterSoundEnabled: Boolean = true,
    val pageTurnSoundEnabled: Boolean = true,
    val pageTurnVolume: Float = 0.80f,
    val pencilSoundEnabled: Boolean = true,
    val penSoundEnabled: Boolean = true,
    val highlighterSoundEnabled: Boolean = true,
    val eraserSoundEnabled: Boolean = true,
    val writingVolume: Float = 0.68f,
    val hapticsEnabled: Boolean = true,
    val stylusOnlyPalmRejection: Boolean = false
)

class FolioPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FOLLOW_SYSTEM_DARK = booleanPreferencesKey("follow_system_dark")
        val IS_GRID_VIEW = booleanPreferencesKey("is_grid_view")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val READING_LAYOUT = stringPreferencesKey("reading_layout")
        val LANDSCAPE_TWO_PAGE = booleanPreferencesKey("landscape_two_page")
        val RENDER_QUALITY = stringPreferencesKey("render_quality")
        val REFRESH_RATE_MODE = stringPreferencesKey("refresh_rate_mode")
        val READER_FILTER = stringPreferencesKey("reader_filter")
        val PAGE_FIT = stringPreferencesKey("page_fit")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val MASTER_SOUND = booleanPreferencesKey("master_sound")
        val PAGE_TURN_SOUND = booleanPreferencesKey("page_turn_sound")
        val PAGE_TURN_VOL = floatPreferencesKey("page_turn_vol")
        val PENCIL_SOUND = booleanPreferencesKey("pencil_sound")
        val PEN_SOUND = booleanPreferencesKey("pen_sound")
        val HIGHLIGHTER_SOUND = booleanPreferencesKey("highlighter_sound")
        val ERASER_SOUND = booleanPreferencesKey("eraser_sound")
        val WRITING_VOL = floatPreferencesKey("writing_vol")
        val HAPTICS = booleanPreferencesKey("haptics")
        val STYLUS_PALM_REJECTION = booleanPreferencesKey("stylus_palm_rejection")
    }

    val settingsFlow: Flow<UserSettingsState> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { FolioThemeMode.valueOf(it) }.getOrNull()
        } ?: FolioThemeMode.PREMIUM_ORANGE_LIGHT

        val layout = prefs[Keys.READING_LAYOUT]?.let {
            runCatching { ReadingLayoutMode.valueOf(it) }.getOrNull()
        } ?: ReadingLayoutMode.BOOK_CURL

        val filter = prefs[Keys.READER_FILTER]?.let {
            runCatching { ReaderColorFilterMode.valueOf(it) }.getOrNull()
        } ?: ReaderColorFilterMode.NORMAL

        val fit = prefs[Keys.PAGE_FIT]?.let {
            runCatching { PageFitMode.valueOf(it) }.getOrNull()
        } ?: PageFitMode.FIT_PAGE

        val quality = prefs[Keys.RENDER_QUALITY]?.let {
            runCatching { PdfRenderQuality.valueOf(it) }.getOrNull()
        } ?: PdfRenderQuality.HIGH_HD

        val refreshRate = prefs[Keys.REFRESH_RATE_MODE]?.let {
            runCatching { RefreshRateMode.valueOf(it) }.getOrNull()
        } ?: RefreshRateMode.AUTO_ADAPTIVE

        val sort = prefs[Keys.SORT_ORDER]?.let {
            runCatching { DocumentSortOrder.valueOf(it) }.getOrNull()
        } ?: DocumentSortOrder.RECENT

        UserSettingsState(
            themeMode = theme,
            followSystemDark = prefs[Keys.FOLLOW_SYSTEM_DARK] ?: false,
            isGridView = prefs[Keys.IS_GRID_VIEW] ?: true,
            documentSortOrder = sort,
            defaultReadingLayout = layout,
            landscapeTwoPageSpread = prefs[Keys.LANDSCAPE_TWO_PAGE] ?: true,
            pdfRenderQuality = quality,
            refreshRateMode = refreshRate,
            readerFilterMode = filter,
            pageFitMode = fit,
            customBrightness = prefs[Keys.BRIGHTNESS] ?: 1.0f,
            masterSoundEnabled = prefs[Keys.MASTER_SOUND] ?: true,
            pageTurnSoundEnabled = prefs[Keys.PAGE_TURN_SOUND] ?: true,
            pageTurnVolume = prefs[Keys.PAGE_TURN_VOL] ?: 0.80f,
            pencilSoundEnabled = prefs[Keys.PENCIL_SOUND] ?: true,
            penSoundEnabled = prefs[Keys.PEN_SOUND] ?: true,
            highlighterSoundEnabled = prefs[Keys.HIGHLIGHTER_SOUND] ?: true,
            eraserSoundEnabled = prefs[Keys.ERASER_SOUND] ?: true,
            writingVolume = prefs[Keys.WRITING_VOL] ?: 0.68f,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            stylusOnlyPalmRejection = prefs[Keys.STYLUS_PALM_REJECTION] ?: false
        )
    }

    suspend fun setThemeMode(mode: FolioThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFollowSystemDark(follow: Boolean) {
        context.dataStore.edit { it[Keys.FOLLOW_SYSTEM_DARK] = follow }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.dataStore.edit { it[Keys.IS_GRID_VIEW] = isGrid }
    }

    suspend fun setDocumentSortOrder(order: DocumentSortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setReadingLayout(mode: ReadingLayoutMode) {
        context.dataStore.edit { it[Keys.READING_LAYOUT] = mode.name }
    }

    suspend fun setLandscapeTwoPageSpread(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LANDSCAPE_TWO_PAGE] = enabled }
    }

    suspend fun setPdfRenderQuality(quality: PdfRenderQuality) {
        context.dataStore.edit { it[Keys.RENDER_QUALITY] = quality.name }
    }

    suspend fun setRefreshRateMode(mode: RefreshRateMode) {
        context.dataStore.edit { it[Keys.REFRESH_RATE_MODE] = mode.name }
    }

    suspend fun setReaderFilter(mode: ReaderColorFilterMode) {
        context.dataStore.edit { it[Keys.READER_FILTER] = mode.name }
    }

    suspend fun setPageFitMode(mode: PageFitMode) {
        context.dataStore.edit { it[Keys.PAGE_FIT] = mode.name }
    }

    suspend fun setBrightness(value: Float) {
        context.dataStore.edit { it[Keys.BRIGHTNESS] = value.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setMasterSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MASTER_SOUND] = enabled }
    }

    suspend fun setPageTurnSound(enabled: Boolean, volume: Float) {
        context.dataStore.edit {
            it[Keys.PAGE_TURN_SOUND] = enabled
            it[Keys.PAGE_TURN_VOL] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setWritingSounds(
        pencil: Boolean,
        pen: Boolean,
        highlighter: Boolean,
        eraser: Boolean,
        volume: Float
    ) {
        context.dataStore.edit {
            it[Keys.PENCIL_SOUND] = pencil
            it[Keys.PEN_SOUND] = pen
            it[Keys.HIGHLIGHTER_SOUND] = highlighter
            it[Keys.ERASER_SOUND] = eraser
            it[Keys.WRITING_VOL] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setStylusPalmRejection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STYLUS_PALM_REJECTION] = enabled }
    }
}
