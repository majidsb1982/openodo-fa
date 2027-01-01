// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import ca.cyberengma.openodo.core.model.RecordCategory
import java.time.LocalDate
import java.time.YearMonth

internal data class MonthlyCost(
    val month: YearMonth,
    val fuelMinor: Long,
    val expenseMinor: Long,
) {
    val totalMinor: Long get() = fuelMinor + expenseMinor
    val hasData: Boolean get() = fuelMinor != 0L || expenseMinor != 0L
}

internal enum class CostBucket { FUEL, SERVICE, REPAIR, UPGRADE, OTHER }

internal data class CostShare(
    val bucket: CostBucket,
    val minor: Long,
    val fraction: Float,
    val percent: Int,
)

/** Pure data preparation for the statistics charts. */
internal object StatisticsChartData {
    fun monthly(
        months: List<YearMonth>,
        fuels: List<Pair<LocalDate, Long>>,
        expenses: List<Pair<LocalDate, Long>>,
    ): List<MonthlyCost> {
        val fuelByMonth = fuels.groupBy({ YearMonth.from(it.first) }, { it.second })
            .mapValues { (_, values) -> values.sum() }
        val expenseByMonth = expenses.groupBy({ YearMonth.from(it.first) }, { it.second })
            .mapValues { (_, values) -> values.sum() }
        return months.map { month ->
            MonthlyCost(
                month = month,
                fuelMinor = fuelByMonth[month] ?: 0L,
                expenseMinor = expenseByMonth[month] ?: 0L,
            )
        }
    }

    fun breakdown(
        fuelMinor: Long,
        expensesByCategory: Map<RecordCategory, Long>,
    ): List<CostShare> {
        val raw = buildList {
            add(CostBucket.FUEL to fuelMinor.coerceAtLeast(0L))
            add(CostBucket.SERVICE to (expensesByCategory[RecordCategory.SERVICE] ?: 0L).coerceAtLeast(0L))
            add(CostBucket.REPAIR to (expensesByCategory[RecordCategory.REPAIR] ?: 0L).coerceAtLeast(0L))
            add(CostBucket.UPGRADE to (expensesByCategory[RecordCategory.UPGRADE] ?: 0L).coerceAtLeast(0L))
            add(CostBucket.OTHER to (expensesByCategory[RecordCategory.OTHER] ?: 0L).coerceAtLeast(0L))
        }.filter { it.second > 0L }
        val total = raw.sumOf { it.second }
        if (total <= 0L) return emptyList()
        return raw.map { (bucket, minor) ->
            CostShare(
                bucket = bucket,
                minor = minor,
                fraction = minor.toFloat() / total.toFloat(),
                percent = Math.round(minor.toDouble() * 100.0 / total.toDouble()).toInt(),
            )
        }
    }
}
