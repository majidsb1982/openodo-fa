// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.history

import ca.cyberengma.openodo.core.model.CurrentOdometer
import ca.cyberengma.openodo.core.model.CurrentOdometerResult
import ca.cyberengma.openodo.core.model.ExpenseRecord
import ca.cyberengma.openodo.core.model.FuelEntry
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.RecordType
import ca.cyberengma.openodo.core.model.RecordedOdometer
import ca.cyberengma.openodo.core.model.Vehicle
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.units.Metres
import java.time.LocalDate

data class ServiceHistoryEntry(
    val date: LocalDate,
    val odometer: Metres,
    val category: RecordCategory,
    val typeNames: List<String>,
    val description: String?,
    val shopName: String?,
    val total: Money,
)

data class ServiceHistory(
    val vehicle: Vehicle,
    val currentOdometer: Metres?,
    val entries: List<ServiceHistoryEntry>,
    val totalsByCategory: Map<RecordCategory, Long>,
    val grandTotal: Money?,
)

/** Pure builder for the service history PDF: chronological log plus totals. */
object ServiceHistoryBuilder {
    fun build(
        vehicle: Vehicle,
        fuelEntries: List<FuelEntry>,
        expenses: List<ExpenseRecord>,
        recordTypes: List<RecordType>,
    ): ServiceHistory {
        val names = recordTypes.associate { it.id to it.name }
        val currency = vehicle.currency
        val entries = expenses
            .sortedWith(compareBy<ExpenseRecord> { it.date }.thenBy { it.odometer.value }.thenBy { it.id })
            .map { record ->
                ServiceHistoryEntry(
                    date = record.date,
                    odometer = record.odometer,
                    category = record.category,
                    typeNames = record.lineItems.mapNotNull { names[it.typeId] }.distinct(),
                    description = record.description?.trim()?.takeIf { it.isNotEmpty() },
                    shopName = record.shopName?.trim()?.takeIf { it.isNotEmpty() },
                    total = record.totalCost,
                )
            }
        val totals = RecordCategory.entries
            .map { category -> category to entries.filter { it.category == category }.sumOf { minorIn(it.total, currency) } }
            .filter { it.second > 0L }
            .toMap()
        val grandMinor = entries.sumOf { minorIn(it.total, currency) }
        val readings = fuelEntries.map { RecordedOdometer(it.date, it.odometer) } +
            expenses.map { RecordedOdometer(it.date, it.odometer) }
        val current = when (val result = CurrentOdometer.of(vehicle, readings.filter { it.odometer.value >= 0L })) {
            is CurrentOdometerResult.Value -> result.odometer
            CurrentOdometerResult.Empty -> null
        }
        return ServiceHistory(
            vehicle = vehicle,
            currentOdometer = current,
            entries = entries,
            totalsByCategory = totals,
            grandTotal = if (entries.isEmpty()) null else Money(grandMinor, currency),
        )
    }

    private fun minorIn(money: Money, currency: String): Long =
        if (money.currency == currency || money.currency.isBlank()) money.minor else 0L
}
