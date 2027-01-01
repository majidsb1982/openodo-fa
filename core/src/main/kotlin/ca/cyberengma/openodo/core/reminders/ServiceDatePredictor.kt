// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.reminders

import ca.cyberengma.openodo.core.model.RecordedOdometer
import ca.cyberengma.openodo.core.units.Metres
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class OdometerRate(val metresPerDay: Double) {
    val dailyMetres: Long get() = Math.round(metresPerDay)
    val weeklyMetres: Long get() = Math.round(metresPerDay * 7.0)
}

data class ServiceDatePrediction(
    val predictedDate: LocalDate,
    val daysUntilDue: Long,
    val rate: OdometerRate,
    val remainingDistance: Metres,
)

/**
 * Estimates when a distance-based reminder will be due from the vehicle's
 * average daily odometer rate. Returns null when history is too short.
 */
object ServiceDatePredictor {
    const val MIN_HISTORY_DAYS = 14L
    private const val MAX_PREDICTION_DAYS = 3_650L

    fun averageRate(readings: List<RecordedOdometer>): OdometerRate? {
        val dated = readings
            .filter { it.odometer.value >= 0L }
            .sortedWith(compareBy<RecordedOdometer> { it.date }.thenBy { it.odometer.value })
        if (dated.size < 2) return null
        val first = dated.first()
        val last = dated.last()
        val days = ChronoUnit.DAYS.between(first.date, last.date)
        if (days < MIN_HISTORY_DAYS) return null
        val distance = last.odometer.value - first.odometer.value
        if (distance <= 0L) return null
        return OdometerRate(distance.toDouble() / days.toDouble())
    }

    fun predict(
        nextDueOdometer: Metres?,
        currentOdometer: Metres?,
        rate: OdometerRate?,
        today: LocalDate,
    ): ServiceDatePrediction? {
        if (nextDueOdometer == null || currentOdometer == null || rate == null) return null
        if (rate.metresPerDay <= 0.0) return null
        val remaining = Metres(nextDueOdometer.value - currentOdometer.value)
        if (remaining.value <= 0L) return null
        val days = ceil(remaining.value.toDouble() / rate.metresPerDay).toLong().coerceAtLeast(1L)
        if (days > MAX_PREDICTION_DAYS) return null
        return ServiceDatePrediction(
            predictedDate = today.plusDays(days),
            daysUntilDue = days,
            rate = rate,
            remainingDistance = remaining,
        )
    }
}
