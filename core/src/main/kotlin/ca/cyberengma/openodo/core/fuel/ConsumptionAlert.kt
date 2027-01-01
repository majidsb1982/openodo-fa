// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.fuel

import ca.cyberengma.openodo.core.model.FuelEntry

data class ConsumptionAlert(
    val latestMlPer100Km: Long,
    val baselineMlPer100Km: Long,
    val percentAbove: Int,
)

/**
 * Compares the latest valid full-tank consumption span with the average of all
 * earlier valid spans. Partial fills inside a span are already summed by [SpanBuilder].
 */
object ConsumptionAlertCalculator {
    const val SPIKE_PERCENT = 25
    const val MIN_BASELINE_SPANS = 2

    fun evaluate(entries: List<FuelEntry>): ConsumptionAlert? {
        val spans = when (val result = SpanBuilder.build(entries)) {
            is SpanBuildResult.Spans -> result.values
            is SpanBuildResult.MixedCurrency -> return null
        }
        val valid = spans.filter { it.valid && (it.mlPer100km ?: 0L) > 0L }
        if (valid.size < MIN_BASELINE_SPANS + 1) return null
        val latest = valid.last().mlPer100km!!
        val baselineSpans = valid.dropLast(1)
        val baseline = baselineSpans.sumOf { it.mlPer100km!! } / baselineSpans.size
        if (baseline <= 0L) return null
        val percent = ((latest - baseline) * 100L / baseline).toInt()
        return if (percent >= SPIKE_PERCENT) ConsumptionAlert(latest, baseline, percent) else null
    }
}
