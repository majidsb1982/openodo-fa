// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsMathTest {
    @Test
    fun `driven metres needs at least two readings`() {
        assertEquals(0L, StatisticsMath.drivenMetres(emptyList()))
        assertEquals(0L, StatisticsMath.drivenMetres(listOf(5_000L)))
        assertEquals(70_000L, StatisticsMath.drivenMetres(listOf(120_000L, 50_000L, 80_000L)))
    }

    @Test
    fun `average fill handles empty and multiple volumes`() {
        assertNull(StatisticsMath.averageFillMl(emptyList()))
        assertEquals(40_000L, StatisticsMath.averageFillMl(listOf(30_000L, 50_000L)))
    }

    @Test
    fun `per distance cost is exact and null without distance`() {
        assertEquals(3_333L, StatisticsMath.perDistance(10_000L, 3_000L))
        assertEquals(0L, StatisticsMath.perDistance(-500L, 3_000L))
        assertNull(StatisticsMath.perDistance(10_000L, 0L))
        assertNull(StatisticsMath.perDistance(10_000L, -5L))
    }

    @Test
    fun `per distance cost scales with the selected unit`() {
        val miles = ca.cyberengma.openodo.core.units.DistanceUnit.MILES
        assertEquals(10L, StatisticsMath.perDistance(10_000L, 1_609_344L, miles))
        assertEquals(10L, StatisticsMath.perDistance(10_000L, 1_000L, ca.cyberengma.openodo.core.units.DistanceUnit.METRES))
    }

    @Test
    fun `daily cost divides whole minor units and handles bad periods`() {
        assertEquals(333L, StatisticsMath.costPerDay(1_000L, 3L))
        assertNull(StatisticsMath.costPerDay(1_000L, 0L))
        assertNull(StatisticsMath.costPerDay(1_000L, -2L))
    }
}
