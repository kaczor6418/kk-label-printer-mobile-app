package com.kk.labelprinter.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ApplicationProvider
import com.kk.labelprinter.MainActivity
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.AppLanguage
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AppLocaleControllerTest {

    private val controller = AndroidAppLocaleController()

    @After
    fun tearDown() {
        controller.applyLanguage(AppLanguage.POLISH)
    }

    @Test
    fun `given language switch when applied then updates AppCompatDelegate application locales`() {
        Robolectric.buildActivity(MainActivity::class.java).setup()

        controller.applyLanguage(AppLanguage.ENGLISH)
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        assertEquals(AppLanguage.ENGLISH, controller.currentLanguage())

        controller.applyLanguage(AppLanguage.POLISH)
        assertEquals("pl", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        assertEquals(AppLanguage.POLISH, controller.currentLanguage())
    }

    @Config(sdk = [26])
    @Test
    fun `given api 26 when switching language then updates AppCompatDelegate application locales`() {
        Robolectric.buildActivity(MainActivity::class.java).setup()

        controller.applyLanguage(AppLanguage.ENGLISH)
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        assertEquals(AppLanguage.ENGLISH, controller.currentLanguage())

        controller.applyLanguage(AppLanguage.POLISH)
        assertEquals("pl", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        assertEquals(AppLanguage.POLISH, controller.currentLanguage())
    }

    @Test
    fun `given polish and english locales when resolving strings then returns expected translations`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        val plContext = baseContext.createLocalizedContext(Locale("pl"))
        val enContext = baseContext.createLocalizedContext(Locale("en"))

        assertEquals("Ustawienia", plContext.getString(R.string.title_settings))
        assertEquals("Settings", enContext.getString(R.string.title_settings))

        assertEquals("Galeria", plContext.getString(R.string.title_gallery))
        assertEquals("Gallery", enContext.getString(R.string.title_gallery))

        assertEquals("Usuń datę", plContext.getString(R.string.action_remove_date))
        assertEquals("Remove date", enContext.getString(R.string.action_remove_date))

        assertEquals("Wydrukuj", plContext.getString(R.string.action_print_submit))
        assertEquals("Print", enContext.getString(R.string.action_print_submit))

        assertEquals("Polski", plContext.getString(R.string.language_polish))
        assertEquals("English", enContext.getString(R.string.language_english))
    }

    private fun Context.createLocalizedContext(locale: Locale): Context {
        val config = Configuration(resources.configuration)
        config.setLocale(locale)
        return createConfigurationContext(config)
    }
}
