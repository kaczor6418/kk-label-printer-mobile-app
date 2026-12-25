package com.kk.labelprinter.engine.date

import com.kk.labelprinter.engine.model.AppSettings
import com.kk.labelprinter.engine.model.DateOrder
import com.kk.labelprinter.engine.model.DateSeparator
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DateFormatterTest {
    @Test
    fun `given default settings when formatting dec 25 2026 then returns 25-12-2026`() {
        val date = LocalDate.of(2026, 12, 25)
        val settings = AppSettings()

        assertEquals("25-12-2026", DateFormatter.format(date, settings))
    }

    @Test
    fun `given single digit day and month when formatting across all orders and separators then pads with zeros`() {
        val date = LocalDate.of(2026, 1, 5)
        val cases = listOf(
            Triple(DateOrder.DD_MM_YYYY, DateSeparator.HYPHEN, "05-01-2026"),
            Triple(DateOrder.DD_MM_YYYY, DateSeparator.DOT, "05.01.2026"),
            Triple(DateOrder.DD_MM_YYYY, DateSeparator.SLASH, "05/01/2026"),
            Triple(DateOrder.DD_MM_YYYY, DateSeparator.SPACE, "05 01 2026"),
            Triple(DateOrder.YYYY_MM_DD, DateSeparator.HYPHEN, "2026-01-05"),
            Triple(DateOrder.YYYY_MM_DD, DateSeparator.DOT, "2026.01.05"),
            Triple(DateOrder.YYYY_MM_DD, DateSeparator.SLASH, "2026/01/05"),
            Triple(DateOrder.YYYY_MM_DD, DateSeparator.SPACE, "2026 01 05"),
            Triple(DateOrder.MM_DD_YYYY, DateSeparator.HYPHEN, "01-05-2026"),
            Triple(DateOrder.MM_DD_YYYY, DateSeparator.DOT, "01.05.2026"),
            Triple(DateOrder.MM_DD_YYYY, DateSeparator.SLASH, "01/05/2026"),
            Triple(DateOrder.MM_DD_YYYY, DateSeparator.SPACE, "01 05 2026")
        )

        for ((order, separator, expected) in cases) {
            val actual = DateFormatter.format(date, order, separator)
            assertEquals("order=$order separator=$separator", expected, actual)
        }
    }

    @Test
    fun `given custom settings when formatting then honors configured date order and separator`() {
        val date = LocalDate.of(2026, 7, 19)
        val settings = AppSettings(
            dateOrder = DateOrder.YYYY_MM_DD,
            dateSeparator = DateSeparator.DOT
        )

        assertEquals("2026.07.19", DateFormatter.format(date, settings))
    }
}
