package com.thevault.ui

import com.thevault.domain.model.Components
import com.thevault.domain.model.CopyDetails
import com.thevault.domain.model.ItemStatus
import com.thevault.domain.model.PriceGrade
import com.thevault.domain.model.PricePoint
import com.thevault.domain.model.WishPrefs
import com.thevault.ui.component.ChartReference
import com.thevault.ui.component.QuotePeriod
import com.thevault.ui.component.axisDay
import com.thevault.ui.component.chartReference
import com.thevault.ui.component.nearestIndex
import com.thevault.ui.component.niceAxis
import com.thevault.ui.component.priceChartModel
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class PriceChartTest {
    private val now = Instant.parse("2026-11-30T12:00:00Z")

    private fun point(
        daysAgo: Int,
        value: Double,
        grade: PriceGrade = PriceGrade.CIB,
    ) = PricePoint(now - daysAgo.days, grade, value)

    @Test
    fun noChartWithFewerThanTwoDays() {
        val history = listOf(point(3, 100.0), point(3, 110.0).copy(at = now - 3.days + 1.hours), point(1, 90.0, PriceGrade.LOOSE))
        assertNull(priceChartModel(history, PriceGrade.CIB, QuotePeriod.OneYear, now))
    }

    @Test
    fun keepsTheLastValueOfEachDayInsideThePeriod() {
        val history = listOf(point(400, 50.0), point(300, 100.0), point(10, 120.0), point(10, 125.0).copy(at = now - 10.days + 1.hours))
        val model = assertNotNull(priceChartModel(history, PriceGrade.CIB, QuotePeriod.OneYear, now))
        assertEquals(listOf(100.0, 125.0), model.points.map { it.value })
        assertEquals(25.0, model.deltaPercent, 0.001)
        assertEquals(100.0, model.min)
        assertEquals(125.0, model.max)
    }

    @Test
    fun captionSaysWhenTheHistoryIsShorterThanThePeriod() {
        val short = assertNotNull(priceChartModel(listOf(point(20, 80.0), point(0, 90.0)), PriceGrade.CIB, QuotePeriod.OneYear, now))
        assertEquals("depuis le 10 nov. 2026", short.caption)
        val full = assertNotNull(priceChartModel(listOf(point(360, 80.0), point(0, 90.0)), PriceGrade.CIB, QuotePeriod.OneYear, now))
        assertEquals("sur 1 an", full.caption)
    }

    @Test
    fun axisIncludesTheReference() {
        val ref = ChartReference("Payé", 60.0)
        val model =
            assertNotNull(priceChartModel(listOf(point(30, 100.0), point(0, 130.0)), PriceGrade.CIB, QuotePeriod.SixMonths, now, ref))
        assertTrue(model.low <= 60.0 && model.high >= 130.0)
    }

    @Test
    fun niceAxisUsesRoundSteps() {
        val (low, high, ticks) = niceAxis(72.0, 128.0)
        assertEquals(60.0, low)
        assertEquals(140.0, high)
        assertEquals(listOf(60.0, 80.0, 100.0, 120.0, 140.0), ticks)
        val (flatLow, flatHigh, _) = niceAxis(50.0, 50.0)
        assertTrue(flatHigh > flatLow)
    }

    @Test
    fun referenceIsTheTargetOfAWishOrThePricePaidForTheCopyGrade() {
        val wish = CopyDetails(wish = WishPrefs(maxPrice = 80.0))
        assertEquals(ChartReference("Cible", 80.0), chartReference(ItemStatus.WISHLIST, wish, 50.0, PriceGrade.CIB))
        val cib = CopyDetails(components = Components.CIB)
        assertEquals(ChartReference("Payé", 120.0), chartReference(ItemStatus.OWNED, cib, 120.0, PriceGrade.CIB))
        assertNull(chartReference(ItemStatus.OWNED, cib, 120.0, PriceGrade.LOOSE))
        assertNull(chartReference(ItemStatus.OWNED, cib, null, PriceGrade.CIB))
    }

    @Test
    fun touchPicksTheNearestDay() {
        assertEquals(0, nearestIndex(-20f, 40f, 340f, 4))
        assertEquals(1, nearestIndex(150f, 40f, 340f, 4))
        assertEquals(3, nearestIndex(500f, 40f, 340f, 4))
    }

    @Test
    fun dayLabels() {
        assertEquals("nov. 26", axisDay(LocalDate(2026, 11, 12), long = true))
        assertEquals("12 nov.", axisDay(LocalDate(2026, 11, 12), long = false))
    }
}
