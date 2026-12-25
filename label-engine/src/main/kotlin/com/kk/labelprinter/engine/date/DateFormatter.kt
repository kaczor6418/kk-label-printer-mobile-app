package com.kk.labelprinter.engine.date

import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import java.time.LocalDate

/** Locale-independent date formatter matching user settings (Sections 4.1 & 5.2). */
object DateFormatter {
    private const val DAY_MONTH_DIGITS: Int = 2
    private const val YEAR_DIGITS: Int = 4
    private const val ZERO_PAD_CHAR: Char = '0'

    fun format(date: LocalDate, settings: AppSettings): String =
        format(date = date, order = settings.dateOrder, separator = settings.dateSeparator)

    fun format(
        date: LocalDate,
        order: DateOrder = DateOrder.DD_MM_YYYY,
        separator: DateSeparator = DateSeparator.HYPHEN
    ): String {
        val day = date.dayOfMonth.toString().padStart(DAY_MONTH_DIGITS, ZERO_PAD_CHAR)
        val month = date.monthValue.toString().padStart(DAY_MONTH_DIGITS, ZERO_PAD_CHAR)
        val year = date.year.toString().padStart(YEAR_DIGITS, ZERO_PAD_CHAR)
        val sep = separator.symbol

        return when (order) {
            DateOrder.DD_MM_YYYY -> "$day$sep$month$sep$year"
            DateOrder.YYYY_MM_DD -> "$year$sep$month$sep$day"
            DateOrder.MM_DD_YYYY -> "$month$sep$day$sep$year"
        }
    }
}
