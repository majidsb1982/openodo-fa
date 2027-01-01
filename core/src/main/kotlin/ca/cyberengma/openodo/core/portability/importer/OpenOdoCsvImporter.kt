// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.portability.importer

import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.portability.ImportLevel
import ca.cyberengma.openodo.core.portability.ImportNote
import ca.cyberengma.openodo.core.portability.csv.Rfc4180
import ca.cyberengma.openodo.core.units.Metres
import ca.cyberengma.openodo.core.units.Millilitres
import ca.cyberengma.openodo.core.units.WattHours
import java.io.StringReader
import java.time.LocalDate

/** Reads the app's own CSV exports (fuel and expenses) back into domain records. */
object OpenOdoCsvImporter {
    enum class Kind { FUEL, EXPENSE, UNKNOWN }

    data class Parsed(
        val kind: Kind,
        val fuelEntries: List<FuelEntry> = emptyList(),
        val expenseRecords: List<ExpenseRecord> = emptyList(),
        val notes: List<ImportNote> = emptyList(),
    )

    fun detect(source: String): Kind {
        val header = headerRow(source) ?: return Kind.UNKNOWN
        val names = header.map { it.trim().lowercase() }
        return when {
            "odometer_m" in names && "volume_ml" in names && "fuel_label" in names -> Kind.FUEL
            "odometer_m" in names && "type_id" in names && "cost_minor" in names -> Kind.EXPENSE
            else -> Kind.UNKNOWN
        }
    }

    fun import(source: String): Parsed {
        val kind = detect(source)
        if (kind == Kind.UNKNOWN) return Parsed(Kind.UNKNOWN)
        val delimiter = delimiter(source)
        val rows = Rfc4180.read(StringReader(source.trimStart('\uFEFF')), delimiter).toList()
        if (rows.isEmpty()) return Parsed(kind)
        val header = rows.first().map { it.trim().lowercase() }
        val data = rows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        return when (kind) {
            Kind.FUEL -> parseFuel(header, data)
            Kind.EXPENSE -> parseExpense(header, data)
            Kind.UNKNOWN -> Parsed(Kind.UNKNOWN)
        }
    }

    private fun headerRow(source: String): List<String>? {
        val line = source.lineSequence()
            .map { it.trim().removePrefix("\uFEFF").trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return null
        return Rfc4180.read(StringReader(line), delimiter(line)).firstOrNull()
    }

    private fun delimiter(line: String): Char =
        if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','

    private fun parseFuel(header: List<String>, rows: List<List<String>>): Parsed {
        val index = header.withIndex().associate { it.value.trim().lowercase() to it.index }
        val entries = mutableListOf<FuelEntry>()
        val notes = mutableListOf<ImportNote>()
        rows.forEachIndexed { rowIndex, row ->
            val line = rowIndex + 2
            fun cell(name: String): String = index[name]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val date = runCatching { LocalDate.parse(cell("date")) }.getOrNull()
            if (date == null) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_DATE", "date is not ISO yyyy-MM-dd"); return@forEachIndexed }
            val odometer = cell("odometer_m").toLongOrNull()
            if (odometer == null) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_ODOMETER", "odometer is not numeric"); return@forEachIndexed }
            val cost = cell("total_cost_minor").toLongOrNull()
            if (cost == null) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_COST", "cost is not numeric"); return@forEachIndexed }
            val currency = cell("currency")
            if (currency.isBlank()) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_COST", "currency is missing"); return@forEachIndexed }
            val volume = cell("volume_ml").takeIf { it.isNotEmpty() }?.let { value ->
                value.toLongOrNull() ?: run {
                    notes += ImportNote(line, ImportLevel.SKIP, "INVALID_VOLUME", "volume is not numeric")
                    return@forEachIndexed
                }
            }
            val energy = cell("energy_wh").takeIf { it.isNotEmpty() }?.toLongOrNull()
            val kind = when (cell("kind").uppercase()) { "ELECTRIC" -> FuelKind.ELECTRIC; "LIQUID" -> FuelKind.LIQUID; else -> if (energy != null && volume == null) FuelKind.ELECTRIC else FuelKind.LIQUID }
            val fullTank = when (cell("full_tank").lowercase()) { "", "1", "true" -> true; else -> false }
            val missed = when (cell("missed_previous_fill_up").lowercase()) { "1", "true" -> true; else -> false }
            entries += FuelEntry(
                id = entries.size + 1L,
                vehicleId = 1,
                date = date,
                odometer = Metres(odometer),
                kind = kind,
                volume = volume?.let(::Millilitres),
                energy = energy?.let(::WattHours),
                unitPrice = null,
                totalCost = Money(cost, currency),
                fuelLabel = cell("fuel_label").ifBlank { "Fuel" },
                fullTank = fullTank,
                missedPreviousFillUp = missed,
                stationName = null,
                receiptFileName = null,
                notes = null,
                createdAt = 0,
                updatedAt = 0,
            )
        }
        return Parsed(Kind.FUEL, fuelEntries = entries, notes = notes)
    }

    private fun parseExpense(header: List<String>, rows: List<List<String>>): Parsed {
        val index = header.withIndex().associate { it.value.trim().lowercase() to it.index }
        val notes = mutableListOf<ImportNote>()
        val grouped = LinkedHashMap<String, MutableList<Pair<Int, List<String>>>>()
        rows.forEachIndexed { rowIndex, row ->
            val line = rowIndex + 2
            val id = index["id"]?.let { row.getOrNull(it)?.trim() }.orEmpty().ifBlank { "row-$line" }
            grouped.getOrPut(id) { mutableListOf() } += line to row
        }
        val records = mutableListOf<ExpenseRecord>()
        grouped.values.forEach { group ->
            val firstLine = group.first().first
            val first = group.first().second
            fun cell(row: List<String>, name: String): String = index[name]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val date = runCatching { LocalDate.parse(cell(first, "date")) }.getOrNull()
            if (date == null) { notes += ImportNote(firstLine, ImportLevel.SKIP, "INVALID_DATE", "date is not ISO yyyy-MM-dd"); return@forEach }
            val odometer = cell(first, "odometer_m").toLongOrNull()
            if (odometer == null) { notes += ImportNote(firstLine, ImportLevel.SKIP, "INVALID_ODOMETER", "odometer is not numeric"); return@forEach }
            val performedBy = when (cell(first, "performed_by").uppercase()) { "SHOP" -> PerformedBy.SHOP; else -> PerformedBy.SELF }
            val items = mutableListOf<ExpenseLineItem>()
            group.forEach { (line, row) ->
                val typeId = cell(row, "type_id").toLongOrNull()
                val cost = cell(row, "cost_minor").toLongOrNull()
                val currency = cell(row, "currency")
                if (typeId == null) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_TYPE", "type id is not numeric"); return@forEach }
                if (cost == null || currency.isBlank()) { notes += ImportNote(line, ImportLevel.SKIP, "INVALID_COST", "cost is invalid"); return@forEach }
                items += ExpenseLineItem(typeId, Money(cost, currency))
            }
            if (items.isEmpty()) return@forEach
            records += ExpenseRecord(
                id = records.size + 1L,
                vehicleId = 1,
                category = RecordCategory.OTHER,
                date = date,
                odometer = Metres(odometer),
                description = null,
                performedBy = performedBy,
                shopName = null,
                warrantyUntil = null,
                receiptFileName = null,
                notes = null,
                lineItems = items,
                createdAt = 0,
                updatedAt = 0,
            )
        }
        return Parsed(Kind.EXPENSE, expenseRecords = records, notes = notes)
    }
}
