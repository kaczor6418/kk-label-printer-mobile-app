package com.kk.labelprinter.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.kk.labelprinter.engine.model.AppLanguage

/** Applies and queries the active per-app language (PL / EN). */
interface AppLocaleController {
    /** Switches the application locale immediately to [language]. */
    fun applyLanguage(language: AppLanguage)

    /** Returns the currently active [AppLanguage] in the app delegate. */
    fun currentLanguage(): AppLanguage
}

/** AndroidX [AppCompatDelegate] implementation of [AppLocaleController]. */
class AndroidAppLocaleController : AppLocaleController {
    override fun applyLanguage(language: AppLanguage) {
        val targetLocales = LocaleListCompat.forLanguageTags(language.tag)
        if (AppCompatDelegate.getApplicationLocales() != targetLocales) {
            AppCompatDelegate.setApplicationLocales(targetLocales)
        }
    }

    override fun currentLanguage(): AppLanguage {
        val currentTag = AppCompatDelegate.getApplicationLocales().get(0)?.language
        return AppLanguage.entries.firstOrNull { it.tag == currentTag } ?: AppLanguage.POLISH
    }
}
