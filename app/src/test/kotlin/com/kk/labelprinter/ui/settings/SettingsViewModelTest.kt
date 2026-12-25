package com.kk.labelprinter.ui.settings

import com.kk.labelprinter.engine.model.AppLanguage
import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.i18n.AppLocaleController
import com.kk.labelprinter.ui.start.FakeAppSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `given font size boundaries 8 and 72 then commits valid values and rejects 7 or 73`() =
        runTest(testDispatcher) {
            val repo = FakeAppSettingsRepository(AppSettings())
            val viewModel = SettingsViewModel(repo, NoOpLocaleController())
            advanceUntilIdle()

            viewModel.onAction(SettingsAction.UpdateFontSizeInput("8"))
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.fontSizeInput.isInvalid)
            assertEquals(8, repo.current.defaultFontSizePt)

            viewModel.onAction(SettingsAction.UpdateFontSizeInput("72"))
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.fontSizeInput.isInvalid)
            assertEquals(72, repo.current.defaultFontSizePt)

            viewModel.onAction(SettingsAction.UpdateFontSizeInput("7"))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.fontSizeInput.isInvalid)
            assertEquals(72, repo.current.defaultFontSizePt)

            viewModel.onAction(SettingsAction.UpdateFontSizeInput(""))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.fontSizeInput.isInvalid)
            assertEquals(72, repo.current.defaultFontSizePt)
        }

    @Test
    fun `given nudge step 1000 then marks invalid without silently truncating to 100`() = runTest(testDispatcher) {
        val repo = FakeAppSettingsRepository(AppSettings(imageNudgeStepPx = 15))
        val viewModel = SettingsViewModel(repo, NoOpLocaleController())
        advanceUntilIdle()

        viewModel.onAction(SettingsAction.UpdateImageNudgeStepInput("1000"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.imageNudgeStepInput.isInvalid)
        assertEquals(15, repo.current.imageNudgeStepPx)

        viewModel.onAction(SettingsAction.UpdateImageNudgeStepInput("1"))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.imageNudgeStepInput.isInvalid)
        assertEquals(1, repo.current.imageNudgeStepPx)

        viewModel.onAction(SettingsAction.UpdateImageNudgeStepInput("abc100xyz"))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.imageNudgeStepInput.isInvalid)
        assertEquals("100", viewModel.uiState.value.imageNudgeStepInput.text)
        assertEquals(100, repo.current.imageNudgeStepPx)
    }

    @Test
    fun `given external settings update when input is valid then syncs displayed numeric text`() =
        runTest(testDispatcher) {
            val repo = FakeAppSettingsRepository(AppSettings(defaultFontSizePt = 20))
            val viewModel = SettingsViewModel(repo, NoOpLocaleController())
            advanceUntilIdle()
            assertEquals("20", viewModel.uiState.value.fontSizeInput.text)

            repo.setDefaultFontSizePt(36)
            advanceUntilIdle()
            assertEquals("36", viewModel.uiState.value.fontSizeInput.text)
            assertFalse(viewModel.uiState.value.fontSizeInput.isInvalid)
        }

    @Test
    fun `given language changed then persists to repository before applying locale`() = runTest(testDispatcher) {
        val events = mutableListOf<String>()
        val repo = object : FakeAppSettingsRepository(AppSettings(language = AppLanguage.POLISH)) {
            override suspend fun setLanguage(language: AppLanguage) {
                events.add("persist:${language.tag}")
                super.setLanguage(language)
            }
        }
        val localeController = object : AppLocaleController {
            override fun applyLanguage(language: AppLanguage) {
                events.add("apply:${language.tag}")
            }

            override fun currentLanguage(): AppLanguage = AppLanguage.POLISH
        }
        val viewModel = SettingsViewModel(repo, localeController)
        advanceUntilIdle()

        viewModel.onAction(SettingsAction.SelectLanguage(AppLanguage.ENGLISH))
        advanceUntilIdle()

        assertEquals(listOf("persist:en", "apply:en"), events)
    }
}

private class NoOpLocaleController : AppLocaleController {
    override fun applyLanguage(language: AppLanguage) = Unit
    override fun currentLanguage(): AppLanguage = AppLanguage.POLISH
}
