package com.kk.labelprinter.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import com.kk.labelprinter.engine.model.FontFamilyId
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreAppSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(file: File): Pair<DataStoreAppSettingsRepository, CoroutineScope> {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + Job())
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        return DataStoreAppSettingsRepository(dataStore) to scope
    }

    @Test
    fun `given empty datastore when reading settings then returns spec defaults`() = runTest {
        val prefsFile = File(tempFolder.root, "settings_defaults.preferences_pb")
        val (repo, scope) = createRepository(prefsFile)
        try {
            val actual = repo.settings.first()
            assertEquals(AppLanguage.POLISH, actual.language)
            assertEquals(20, actual.defaultFontSizePt)
            assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, actual.defaultFontFamily)
            assertFalse(actual.advancedMode)
            assertEquals(10, actual.imageNudgeStepPx)
            assertEquals(DateOrder.DD_MM_YYYY, actual.dateOrder)
            assertEquals(DateSeparator.HYPHEN, actual.dateSeparator)
            assertEquals(3, actual.printDensity)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `given settings updated when reopening datastore then all values persist immediately`() = runTest {
        val prefsFile = File(tempFolder.root, "settings_persist.preferences_pb")
        val (repo1, scope1) = createRepository(prefsFile)
        try {
            repo1.setLanguage(AppLanguage.ENGLISH)
            repo1.setDefaultFontSizePt(32)
            repo1.setDefaultFontFamily(FontFamilyId.MERRIWEATHER)
            repo1.setAdvancedMode(true)
            repo1.setImageNudgeStepPx(25)
            repo1.setDateOrder(DateOrder.YYYY_MM_DD)
            repo1.setDateSeparator(DateSeparator.SLASH)
            repo1.setPrintDensity(5)
        } finally {
            scope1.cancel()
        }

        val (repo2, scope2) = createRepository(prefsFile)
        try {
            val persisted = repo2.settings.first()
            assertEquals(AppLanguage.ENGLISH, persisted.language)
            assertEquals(32, persisted.defaultFontSizePt)
            assertEquals(FontFamilyId.MERRIWEATHER, persisted.defaultFontFamily)
            assertTrue(persisted.advancedMode)
            assertEquals(25, persisted.imageNudgeStepPx)
            assertEquals(DateOrder.YYYY_MM_DD, persisted.dateOrder)
            assertEquals(DateSeparator.SLASH, persisted.dateSeparator)
            assertEquals(5, persisted.printDensity)
        } finally {
            scope2.cancel()
        }
    }

    @Test
    fun `given updateSettings transform when called then updates fields atomically`() = runTest {
        val prefsFile = File(tempFolder.root, "settings_transform.preferences_pb")
        val (repo, scope) = createRepository(prefsFile)
        try {
            repo.updateSettings { current ->
                current.copy(
                    language = AppLanguage.ENGLISH,
                    defaultFontFamily = FontFamilyId.PATRICK_HAND,
                    defaultFontSizePt = 48,
                    advancedMode = true
                )
            }
            val actual = repo.settings.first()
            assertEquals(
                AppSettings(
                    language = AppLanguage.ENGLISH,
                    defaultFontFamily = FontFamilyId.PATRICK_HAND,
                    defaultFontSizePt = 48,
                    advancedMode = true
                ),
                actual
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `given out of range values when updating settings then throws IllegalArgumentException`() = runTest {
        val prefsFile = File(tempFolder.root, "settings_validation.preferences_pb")
        val (repo, scope) = createRepository(prefsFile)
        try {
            assertInvalidArgument { repo.setDefaultFontSizePt(7) }
            assertInvalidArgument { repo.setDefaultFontSizePt(73) }
            assertInvalidArgument { repo.setImageNudgeStepPx(0) }
            assertInvalidArgument { repo.setImageNudgeStepPx(101) }
            assertInvalidArgument { repo.setPrintDensity(0) }
            assertInvalidArgument { repo.setPrintDensity(6) }
        } finally {
            scope.cancel()
        }
    }

    private suspend fun assertInvalidArgument(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure
        }
    }

    @Test
    fun `given corrupted preferences in datastore when reading then safely falls back and coerces`() = runTest {
        val prefsFile = File(tempFolder.root, "settings_corrupt.preferences_pb")
        val scope = CoroutineScope(UnconfinedTestDispatcher() + Job())
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { prefsFile }
        )
        try {
            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("language")] = "fr"
                prefs[stringPreferencesKey("default_font_family")] = "UNKNOWN_FONT"
                prefs[intPreferencesKey("default_font_size_pt")] = 999
                prefs[intPreferencesKey("image_nudge_step_px")] = -5
                prefs[stringPreferencesKey("date_order")] = "INVALID_ORDER"
                prefs[stringPreferencesKey("date_separator")] = "INVALID_SEP"
                prefs[intPreferencesKey("print_density")] = 99
            }
            val repo = DataStoreAppSettingsRepository(dataStore)
            val actual = repo.settings.first()
            assertEquals(AppLanguage.POLISH, actual.language)
            assertEquals(FontFamilyId.ATKINSON_HYPERLEGIBLE, actual.defaultFontFamily)
            assertEquals(AppSettings.MAX_FONT_SIZE_PT, actual.defaultFontSizePt)
            assertEquals(AppSettings.MIN_IMAGE_NUDGE_STEP_PX, actual.imageNudgeStepPx)
            assertEquals(DateOrder.DD_MM_YYYY, actual.dateOrder)
            assertEquals(DateSeparator.HYPHEN, actual.dateSeparator)
            assertEquals(AppSettings.MAX_PRINT_DENSITY, actual.printDensity)
        } finally {
            scope.cancel()
        }
    }
}
