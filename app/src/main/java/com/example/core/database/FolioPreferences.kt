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

enum class ReadingLayoutMode(val displayName: String) {
    BOOK_CURL("Physical 3D Book"),
    SINGLE_HORIZONTAL("Single Horizontal"),
    SINGLE_VERTICAL("Single Vertical"),
    DOUBLE_LANDSCAPE("Double Spread"),
    CONTINUOUS_VERTICAL("Continuous Scroll")
}

enum class ReaderColorFilterMode(val displayName: String) {
    NORMAL("Original Paper"),
    CREAM("Warm Cream"),
    SEPIA("Vintage Sepia"),
    NIGHT_INVERT("Night Ink")
}

enum class PageFitMode(val displayName: String) {
    FIT_PAGE("Fit Whole Page"),
    FIT_WIDTH("Fit Width")
}

data class UserSettingsState(
    val themeMode: FolioThemeMode = FolioThemeMode.PREMIUM_ORANGE_LIGHT,
    val followSystemDark: Boolean = false,
    val isGridView: Boolean = true,
    val defaultReadingLayout: ReadingLayoutMode = ReadingLayoutMode.BOOK_CURL,
    val readerFilterMode: ReaderColorFilterMode = ReaderColorFilterMode.NORMAL,
    val pageFitMode: PageFitMode = PageFitMode.FIT_PAGE,
    val customBrightness: Float = 1.0f,
    val pageTurnSoundEnabled: Boolean = true,
    val pageTurnVolume: Float = 0.78f,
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
        val READING_LAYOUT = stringPreferencesKey("reading_layout")
        val READER_FILTER = stringPreferencesKey("reader_filter")
        val PAGE_FIT = stringPreferencesKey("page_fit")
        val BRIGHTNESS = floatPreferencesKey("brightness")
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

        UserSettingsState(
            themeMode = theme,
            followSystemDark = prefs[Keys.FOLLOW_SYSTEM_DARK] ?: false,
            isGridView = prefs[Keys.IS_GRID_VIEW] ?: true,
            defaultReadingLayout = layout,
            readerFilterMode = filter,
            pageFitMode = fit,
            customBrightness = prefs[Keys.BRIGHTNESS] ?: 1.0f,
            pageTurnSoundEnabled = prefs[Keys.PAGE_TURN_SOUND] ?: true,
            pageTurnVolume = prefs[Keys.PAGE_TURN_VOL] ?: 0.78f,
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

    suspend fun setReadingLayout(mode: ReadingLayoutMode) {
        context.dataStore.edit { it[Keys.READING_LAYOUT] = mode.name }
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
