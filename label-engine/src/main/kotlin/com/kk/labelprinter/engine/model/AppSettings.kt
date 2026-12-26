package com.kk.labelprinter.engine.model

/** Supported UI languages persisted in DataStore (Section 4.1). */
enum class AppLanguage(val tag: String) {
    POLISH("pl"),
    ENGLISH("en")
}

/** Supported Material 3 color theme modes persisted in DataStore. */
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

/** Built-in OFL font families available for label printing (Section 4.1). */
enum class FontFamilyId(val displayName: String) {
    ATKINSON_HYPERLEGIBLE("Atkinson Hyperlegible"),
    ROBOTO("Roboto"),
    NUNITO("Nunito"),
    MERRIWEATHER("Merriweather"),
    PATRICK_HAND("Patrick Hand")
}

/** Date component ordering used when inserting today's date onto a label (Section 4.1). */
enum class DateOrder {
    DD_MM_YYYY,
    YYYY_MM_DD,
    MM_DD_YYYY
}

/** Separator inserted between formatted date components (Section 4.1). */
enum class DateSeparator(val symbol: String) {
    HYPHEN("-"),
    DOT("."),
    SLASH("/"),
    SPACE(" ")
}

/** Global application preferences persisted in Jetpack DataStore (Section 4.1). */
data class AppSettings(
    val language: AppLanguage = AppLanguage.POLISH,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultFontSizePt: Int = DEFAULT_FONT_SIZE_PT,
    val defaultFontFamily: FontFamilyId = FontFamilyId.ATKINSON_HYPERLEGIBLE,
    val advancedMode: Boolean = false,
    val imageNudgeStepPx: Int = DEFAULT_IMAGE_NUDGE_STEP_PX,
    val dateOrder: DateOrder = DateOrder.DD_MM_YYYY,
    val dateSeparator: DateSeparator = DateSeparator.HYPHEN,
    val printDensity: Int = DEFAULT_PRINT_DENSITY
) {
    init {
        require(defaultFontSizePt in MIN_FONT_SIZE_PT..MAX_FONT_SIZE_PT) {
            "defaultFontSizePt must be in $MIN_FONT_SIZE_PT..$MAX_FONT_SIZE_PT, was $defaultFontSizePt"
        }
        require(imageNudgeStepPx in MIN_IMAGE_NUDGE_STEP_PX..MAX_IMAGE_NUDGE_STEP_PX) {
            "imageNudgeStepPx must be in $MIN_IMAGE_NUDGE_STEP_PX..$MAX_IMAGE_NUDGE_STEP_PX, was $imageNudgeStepPx"
        }
        require(printDensity in MIN_PRINT_DENSITY..MAX_PRINT_DENSITY) {
            "printDensity must be in $MIN_PRINT_DENSITY..$MAX_PRINT_DENSITY, was $printDensity"
        }
    }

    companion object {
        const val MIN_FONT_SIZE_PT: Int = 8
        const val MAX_FONT_SIZE_PT: Int = 72
        const val DEFAULT_FONT_SIZE_PT: Int = 20

        const val MIN_IMAGE_NUDGE_STEP_PX: Int = 1
        const val MAX_IMAGE_NUDGE_STEP_PX: Int = 100
        const val DEFAULT_IMAGE_NUDGE_STEP_PX: Int = 10

        const val MIN_PRINT_DENSITY: Int = 1
        const val MAX_PRINT_DENSITY: Int = 5
        const val DEFAULT_PRINT_DENSITY: Int = 3
    }
}
