package com.kk.labelprinter.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import com.kk.labelprinter.engine.model.ThemeMode
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Singleton Jetpack DataStore backing [AppSettings] in application storage. */
val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_settings"
)

/** Repository for immediate real-time persistence of global [AppSettings]. */
interface AppSettingsRepository {
    /** Emits current [AppSettings] immediately and on every preference update. */
    val settings: Flow<AppSettings>

    /** Persists the selected [language] immediately. */
    suspend fun setLanguage(language: AppLanguage)

    /** Persists the selected [themeMode] immediately. */
    suspend fun setThemeMode(themeMode: ThemeMode) {
        updateSettings { it.copy(themeMode = themeMode) }
    }

    /** Persists [fontSizePt] (valid range `8..72`) immediately. */
    suspend fun setDefaultFontSizePt(fontSizePt: Int)

    /** Persists [fontFamily] immediately. */
    suspend fun setDefaultFontFamily(fontFamily: FontFamilyId)

    /** Persists [enabled] flag for advanced mode immediately. */
    suspend fun setAdvancedMode(enabled: Boolean)

    /** Persists [stepPx] (valid range `1..100`) immediately. */
    suspend fun setImageNudgeStepPx(stepPx: Int)

    /** Persists [dateOrder] immediately. */
    suspend fun setDateOrder(dateOrder: DateOrder)

    /** Persists [dateSeparator] immediately. */
    suspend fun setDateSeparator(dateSeparator: DateSeparator)

    /** Persists [density] (valid range `1..5`) immediately. */
    suspend fun setPrintDensity(density: Int)

    /** Atomically transforms and persists [AppSettings]. */
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
}

/** Jetpack DataStore implementation of [AppSettingsRepository]. */
class DataStoreAppSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AppSettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toAppSettings() }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.LANGUAGE, language.tag)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.THEME_MODE, themeMode.name)
    }

    override suspend fun setDefaultFontSizePt(fontSizePt: Int) {
        require(fontSizePt in AppSettings.MIN_FONT_SIZE_PT..AppSettings.MAX_FONT_SIZE_PT) {
            "defaultFontSizePt must be in ${AppSettings.MIN_FONT_SIZE_PT}..${AppSettings.MAX_FONT_SIZE_PT}"
        }
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.DEFAULT_FONT_SIZE_PT, fontSizePt)
    }

    override suspend fun setDefaultFontFamily(fontFamily: FontFamilyId) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.DEFAULT_FONT_FAMILY, fontFamily.name)
    }

    override suspend fun setAdvancedMode(enabled: Boolean) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.ADVANCED_MODE, enabled)
    }

    override suspend fun setImageNudgeStepPx(stepPx: Int) {
        require(stepPx in AppSettings.MIN_IMAGE_NUDGE_STEP_PX..AppSettings.MAX_IMAGE_NUDGE_STEP_PX) {
            "imageNudgeStepPx must be in ${AppSettings.MIN_IMAGE_NUDGE_STEP_PX}..${AppSettings.MAX_IMAGE_NUDGE_STEP_PX}"
        }
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.IMAGE_NUDGE_STEP_PX, stepPx)
    }

    override suspend fun setDateOrder(dateOrder: DateOrder) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.DATE_ORDER, dateOrder.name)
    }

    override suspend fun setDateSeparator(dateSeparator: DateSeparator) {
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.DATE_SEPARATOR, dateSeparator.name)
    }

    override suspend fun setPrintDensity(density: Int) {
        require(density in AppSettings.MIN_PRINT_DENSITY..AppSettings.MAX_PRINT_DENSITY) {
            "printDensity must be in ${AppSettings.MIN_PRINT_DENSITY}..${AppSettings.MAX_PRINT_DENSITY}"
        }
        dataStore.writePreference(ioDispatcher, AppSettingsPreferenceKeys.PRINT_DENSITY, density)
    }

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val updated = transform(prefs.toAppSettings())
                prefs[AppSettingsPreferenceKeys.LANGUAGE] = updated.language.tag
                prefs[AppSettingsPreferenceKeys.THEME_MODE] = updated.themeMode.name
                prefs[AppSettingsPreferenceKeys.DEFAULT_FONT_SIZE_PT] = updated.defaultFontSizePt
                prefs[AppSettingsPreferenceKeys.DEFAULT_FONT_FAMILY] = updated.defaultFontFamily.name
                prefs[AppSettingsPreferenceKeys.ADVANCED_MODE] = updated.advancedMode
                prefs[AppSettingsPreferenceKeys.IMAGE_NUDGE_STEP_PX] = updated.imageNudgeStepPx
                prefs[AppSettingsPreferenceKeys.DATE_ORDER] = updated.dateOrder.name
                prefs[AppSettingsPreferenceKeys.DATE_SEPARATOR] = updated.dateSeparator.name
                prefs[AppSettingsPreferenceKeys.PRINT_DENSITY] = updated.printDensity
            }
        }
    }
}

private suspend fun <T> DataStore<Preferences>.writePreference(
    ioDispatcher: CoroutineDispatcher,
    key: Preferences.Key<T>,
    value: T
) {
    withContext(ioDispatcher) {
        edit { prefs -> prefs[key] = value }
    }
}

private object AppSettingsPreferenceKeys {
    val LANGUAGE = stringPreferencesKey("language")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DEFAULT_FONT_SIZE_PT = intPreferencesKey("default_font_size_pt")
    val DEFAULT_FONT_FAMILY = stringPreferencesKey("default_font_family")
    val ADVANCED_MODE = booleanPreferencesKey("advanced_mode")
    val IMAGE_NUDGE_STEP_PX = intPreferencesKey("image_nudge_step_px")
    val DATE_ORDER = stringPreferencesKey("date_order")
    val DATE_SEPARATOR = stringPreferencesKey("date_separator")
    val PRINT_DENSITY = intPreferencesKey("print_density")
}

private fun Preferences.toAppSettings(): AppSettings {
    val languageTag = this[AppSettingsPreferenceKeys.LANGUAGE]
    val language = AppLanguage.entries.firstOrNull { it.tag == languageTag } ?: AppLanguage.POLISH

    val themeMode = enumOrDefault(
        name = this[AppSettingsPreferenceKeys.THEME_MODE],
        default = ThemeMode.LIGHT
    )

    val rawFontSize = this[AppSettingsPreferenceKeys.DEFAULT_FONT_SIZE_PT] ?: AppSettings.DEFAULT_FONT_SIZE_PT
    val fontSizePt = rawFontSize.coerceIn(AppSettings.MIN_FONT_SIZE_PT, AppSettings.MAX_FONT_SIZE_PT)

    val fontFamily = enumOrDefault(
        name = this[AppSettingsPreferenceKeys.DEFAULT_FONT_FAMILY],
        default = FontFamilyId.ATKINSON_HYPERLEGIBLE
    )

    val advancedMode = this[AppSettingsPreferenceKeys.ADVANCED_MODE] ?: false

    val rawNudgeStep = this[AppSettingsPreferenceKeys.IMAGE_NUDGE_STEP_PX] ?: AppSettings.DEFAULT_IMAGE_NUDGE_STEP_PX
    val imageNudgeStepPx = rawNudgeStep.coerceIn(
        AppSettings.MIN_IMAGE_NUDGE_STEP_PX,
        AppSettings.MAX_IMAGE_NUDGE_STEP_PX
    )

    val dateOrder = enumOrDefault(
        name = this[AppSettingsPreferenceKeys.DATE_ORDER],
        default = DateOrder.DD_MM_YYYY
    )

    val dateSeparator = enumOrDefault(
        name = this[AppSettingsPreferenceKeys.DATE_SEPARATOR],
        default = DateSeparator.HYPHEN
    )

    val rawDensity = this[AppSettingsPreferenceKeys.PRINT_DENSITY] ?: AppSettings.DEFAULT_PRINT_DENSITY
    val printDensity = rawDensity.coerceIn(AppSettings.MIN_PRINT_DENSITY, AppSettings.MAX_PRINT_DENSITY)

    return AppSettings(
        language = language,
        themeMode = themeMode,
        defaultFontSizePt = fontSizePt,
        defaultFontFamily = fontFamily,
        advancedMode = advancedMode,
        imageNudgeStepPx = imageNudgeStepPx,
        dateOrder = dateOrder,
        dateSeparator = dateSeparator,
        printDensity = printDensity
    )
}

private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    if (name == null) default else enumValues<T>().firstOrNull { it.name == name } ?: default
