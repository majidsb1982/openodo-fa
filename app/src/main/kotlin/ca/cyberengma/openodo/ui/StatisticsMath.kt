// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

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

    /** Cost in minor units per 1000 metres, or null when no distance was driven. */
    fun perDistance(minor: Long, metres: Long): Long? {
        if (metres <= 0L) return null
        return BigDecimal(minor)
            .multiply(BigDecimal(1000))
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
