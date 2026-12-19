package com.thevault.ui

import com.thevault.ui.screen.collection.ChartPeriod
import com.thevault.ui.screen.collection.positions
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ChartPositionsTest {
    private val today = LocalDate(2026, 12, 19)

    @Test
    fun twoRecentDaysOnlyFillTheEndOfTheMonth() {
        val xs = ChartPeriod.Month.positions(listOf(LocalDate(2026, 12, 18), today), today)
        assertEquals(29f / 30f, xs[0], 0.001f)
        assertEquals(1f, xs[1])
    }

    @Test
    fun everythingSpansTheRecordedDays() {
        val xs = ChartPeriod.All.positions(listOf(LocalDate(2026, 12, 9), LocalDate(2026, 12, 14), today), today)
        assertEquals(listOf(0f, 0.5f, 1f), xs)
    }

    @Test
    fun noDaysNoPositions() {
        assertEquals(emptyList(), ChartPeriod.Year.positions(emptyList(), today))
    }
}
