// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import ca.cyberengma.openodo.core.units.DistanceUnit
import java.math.BigDecimal
import java.math.RoundingMode

/** Pure statistics calculations used by the statistics screen. */
internal object StatisticsMath {
    /** Distance covered between the lowest and highest odometer reading. */
    fun drivenMetres(odometerMetres: List<Long>): Long =
        if (odometerMetres.size >= 2) odometerMetres.max() - odometerMetres.min() else 0L

    /** Mean fill volume in millilitres, or null when there is no fill. */
    fun averageFillMl(volumesMl: List<Long>): Long? =
        if (volumesMl.isEmpty()) null else volumesMl.sum() / volumesMl.size

    /** Cost in minor units per one distance unit, or null when no distance was driven. */
    fun perDistance(minor: Long, metres: Long, unit: DistanceUnit = DistanceUnit.KILOMETRES): Long? {
        if (metres <= 0L) return null
        val unitMetres = when (unit) {
            DistanceUnit.METRES -> BigDecimal.ONE
            DistanceUnit.KILOMETRES -> BigDecimal(1_000)
            DistanceUnit.MILES -> BigDecimal("1609.344")
        }
        return BigDecimal(minor)
            .multiply(unitMetres)
            .divide(BigDecimal(metres), 0, RoundingMode.HALF_EVEN)
            .toLong()
            .coerceAtLeast(0L)
    }

    /** Cost in minor units per day, or null for a non-positive period. */
    fun costPerDay(minor: Long, days: Long): Long? {
        if (days <= 0L) return null
        return (minor / days).coerceAtLeast(0L)
    }
}
