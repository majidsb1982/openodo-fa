// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.fuel

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionAlertTest {
    private val d = LocalDate.of(2026, 1, 1)

    /** Builds one full-tank span per value; each span covers 100 km and consumes value ml/100km. */
    private fun history(consumptionsMl: List<Long>, partial: Boolean = false) = buildList {
        var odo = 10_000L
        var id = 1L
        add(fuel(id++, d, odo, volumeMl = 40_000, fullTank = true))
        consumptionsMl.forEachIndexed { index, mlPer100km ->
            if (partial) {
                val halfOdo = odo + 50
                val endOdo = odo + 100
                add(fuel(id++, d.plusDays(index * 2L + 1), halfOdo, volumeMl = mlPer100km / 2, fullTank = false))
                add(fuel(id++, d.plusDays(index * 2L + 1), endOdo, volumeMl = mlPer100km / 2, fullTank = true))
                odo = endOdo
            } else {
                odo += 100
                add(fuel(id++, d.plusDays(index + 1L), odo, volumeMl = mlPer100km, fullTank = true))
            }
        }
    }

    @Test fun `no alert with too little history`() {
        assertNull(ConsumptionAlertCalculator.evaluate(history(listOf(9_000))))
        assertNull(ConsumptionAlertCalculator.evaluate(emptyList()))
    }

    @Test fun `stable consumption has no alert`() {
        assertNull(ConsumptionAlertCalculator.evaluate(history(listOf(9_000, 10_000, 9_500))))
    }

    @Test fun `latest spike above baseline returns alert`() {
        val alert = ConsumptionAlertCalculator.evaluate(history(listOf(9_000, 10_000, 13_000)))!!
        assertEquals(13_000L, alert.latestMlPer100Km)
        assertEquals(9_500L, alert.baselineMlPer100Km)
        assertEquals(36, alert.percentAbove)
    }

    @Test fun `small rise below threshold has no alert`() {
        assertNull(ConsumptionAlertCalculator.evaluate(history(listOf(10_000, 10_000, 11_000))))
    }

    @Test fun `partial fills are handled safely and spike still detected`() {
        val alert = ConsumptionAlertCalculator.evaluate(history(listOf(9_000, 10_000, 13_000), partial = true))!!
        assertEquals(36, alert.percentAbove)
    }
}
