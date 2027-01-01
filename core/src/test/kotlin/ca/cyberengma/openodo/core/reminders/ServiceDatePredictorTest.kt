// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.reminders

import ca.cyberengma.openodo.core.model.RecordedOdometer
import ca.cyberengma.openodo.core.units.Metres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ServiceDatePredictorTest {
    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun `average rate is null for one reading`() {
        val readings = listOf(RecordedOdometer(today, Metres(10_000_000)))
        assertNull(ServiceDatePredictor.averageRate(readings))
    }

    @Test
    fun `average rate is null when history is shorter than two weeks`() {
        val readings = listOf(
            RecordedOdometer(today.minusDays(10), Metres(10_000_000)),
            RecordedOdometer(today, Metres(10_200_000)),
        )
        assertNull(ServiceDatePredictor.averageRate(readings))
    }

    @Test
    fun `average rate is null when odometer does not increase`() {
        val readings = listOf(
            RecordedOdometer(today.minusDays(30), Metres(10_200_000)),
            RecordedOdometer(today, Metres(10_200_000)),
        )
        assertNull(ServiceDatePredictor.averageRate(readings))
    }

    @Test
    fun `average rate uses earliest and latest dates`() {
        val readings = listOf(
            RecordedOdometer(today.minusDays(10), Metres(10_000_000)),
            RecordedOdometer(today.minusDays(40), Metres(9_400_000)),
            RecordedOdometer(today, Metres(10_600_000)),
        )
        val rate = ServiceDatePredictor.averageRate(readings)
        assertEquals(30_000.0, rate!!.metresPerDay, 0.001)
        assertEquals(210_000L, rate.weeklyMetres)
    }

    @Test
    fun `predicts date from remaining distance and daily rate`() {
        val rate = OdometerRate(20_000.0)
        val prediction = ServiceDatePredictor.predict(
            nextDueOdometer = Metres(100_000_000),
            currentOdometer = Metres(95_000_000),
            rate = rate,
            today = today,
        )
        assertEquals(today.plusDays(250), prediction!!.predictedDate)
        assertEquals(250L, prediction.daysUntilDue)
    }

    @Test
    fun `prediction is null when already due or without rate`() {
        val due = Metres(100_000_000)
        val current = Metres(100_000_000)
        assertNull(ServiceDatePredictor.predict(due, current, OdometerRate(10_000.0), today))
        assertNull(ServiceDatePredictor.predict(due, Metres(90_000_000), null, today))
        assertNull(ServiceDatePredictor.predict(null, Metres(90_000_000), OdometerRate(10_000.0), today))
    }
}
