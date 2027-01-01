// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import ca.cyberengma.openodo.core.model.RecordCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatisticsChartDataTest {
    @Test
    fun `monthly costs sum fuel and expenses per month`() {
        val months = listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2))
        val fuels = listOf(LocalDate.of(2026, 1, 5) to 100L, LocalDate.of(2026, 1, 20) to 50L)
        val expenses = listOf(LocalDate.of(2026, 2, 2) to 70L, LocalDate.of(2025, 12, 30) to 999L)
        val result = StatisticsChartData.monthly(months, fuels, expenses)

        assertEquals(2, result.size)
        assertEquals(150L, result[0].totalMinor)
        assertEquals(150L, result[0].fuelMinor)
        assertEquals(70L, result[1].totalMinor)
        assertEquals(0L, result[1].fuelMinor)
    }

    @Test
    fun `breakdown keeps order, drops zero buckets and computes percent`() {
        val shares = StatisticsChartData.breakdown(
            fuelMinor = 500L,
            expensesByCategory = mapOf(
                RecordCategory.SERVICE to 300L,
                RecordCategory.REPAIR to 200L,
                RecordCategory.UPGRADE to 0L,
            ),
        )
        assertEquals(listOf(CostBucket.FUEL, CostBucket.SERVICE, CostBucket.REPAIR), shares.map { it.bucket })
        assertEquals(50, shares[0].percent)
        assertEquals(30, shares[1].percent)
        assertEquals(20, shares[2].percent)
        assertTrue(kotlin.math.abs(shares.sumOf { it.fraction.toDouble() } - 1.0) < 0.001)
    }

    @Test
    fun `breakdown is empty without cost`() {
        assertTrue(StatisticsChartData.breakdown(0L, emptyMap()).isEmpty())
    }
}
