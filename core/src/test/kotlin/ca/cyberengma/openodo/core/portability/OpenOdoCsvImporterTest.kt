// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.portability

import ca.cyberengma.openodo.core.model.ExpenseLineItem
import ca.cyberengma.openodo.core.model.ExpenseRecord
import ca.cyberengma.openodo.core.model.FuelEntry
import ca.cyberengma.openodo.core.model.FuelKind
import ca.cyberengma.openodo.core.model.PerformedBy
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.Vehicle
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.money.UnitPrice
import ca.cyberengma.openodo.core.portability.csv.CsvExport
import ca.cyberengma.openodo.core.portability.importer.OpenOdoCsvImporter
import ca.cyberengma.openodo.core.units.Metres
import ca.cyberengma.openodo.core.units.Millilitres
import java.io.StringWriter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenOdoCsvImporterTest {
    private fun sampleDomain() = PortabilityDomain(
        vehicles = listOf(Vehicle(1, "Car", "Make", "Model", 2024, null, null, ca.cyberengma.openodo.core.units.DistanceUnit.KILOMETRES, ca.cyberengma.openodo.core.units.VolumeUnit.LITRES, ca.cyberengma.openodo.core.units.EnergyUnit.KILOWATT_HOURS, "IRT", ca.cyberengma.openodo.core.model.FuelType.FUEL, null, null, false, null, 0, 0)),
        fuelEntries = listOf(
            FuelEntry(1, 1, LocalDate.of(2026, 1, 10), Metres(12_500_000), FuelKind.LIQUID, Millilitres(40_000), null, UnitPrice(50_000, "IRT"), Money(2_000_000, "IRT"), "بنزین", true, false, null, null, null, 0, 0),
            FuelEntry(2, 1, LocalDate.of(2026, 1, 20), Metres(13_000_000), FuelKind.LIQUID, Millilitres(35_000), null, null, Money(1_800_000, "IRT"), "بنزین", false, true, null, null, null, 0, 0),
        ),
        expenseRecords = listOf(
            ExpenseRecord(1, 1, RecordCategory.SERVICE, LocalDate.of(2026, 1, 11), Metres(12_600_000), null, PerformedBy.SHOP, null, null, null, null, listOf(ExpenseLineItem(7, Money(500_000, "IRT"))), 0, 0),
        ),
    )

    private fun csvFuel(): String = StringWriter().also { CsvExport.fuelEntries(sampleDomain(), it) }.toString()
    private fun csvExpense(): String = StringWriter().also { CsvExport.expenseRecords(sampleDomain(), it) }.toString()

    @Test fun `detects own fuel and expense csv formats`() {
        assertEquals(OpenOdoCsvImporter.Kind.FUEL, OpenOdoCsvImporter.detect(csvFuel()))
        assertEquals(OpenOdoCsvImporter.Kind.EXPENSE, OpenOdoCsvImporter.detect(csvExpense()))
        assertEquals(OpenOdoCsvImporter.Kind.UNKNOWN, OpenOdoCsvImporter.detect("## Vehicle\n\"Name\"\n"))
    }

    @Test fun `fuel csv round trip keeps values and flags`() {
        val parsed = OpenOdoCsvImporter.import(csvFuel())
        assertEquals(OpenOdoCsvImporter.Kind.FUEL, parsed.kind)
        assertEquals(2, parsed.fuelEntries.size)
        assertTrue(parsed.notes.isEmpty())
        val first = parsed.fuelEntries.first()
        assertEquals(LocalDate.of(2026, 1, 10), first.date)
        assertEquals(12_500_000L, first.odometer.value)
        assertEquals(40_000L, first.volume!!.value)
        assertEquals(Money(2_000_000, "IRT"), first.totalCost)
        assertTrue(first.fullTank)
        assertFalse(first.missedPreviousFillUp)
        val second = parsed.fuelEntries.last()
        assertFalse(second.fullTank)
        assertTrue(second.missedPreviousFillUp)
        assertEquals(FuelKind.LIQUID, second.kind)
    }

    @Test fun `expense csv round trip groups line items`() {
        val parsed = OpenOdoCsvImporter.import(csvExpense())
        assertEquals(OpenOdoCsvImporter.Kind.EXPENSE, parsed.kind)
        assertEquals(1, parsed.expenseRecords.size)
        val record = parsed.expenseRecords.single()
        assertEquals(LocalDate.of(2026, 1, 11), record.date)
        assertEquals(12_600_000L, record.odometer.value)
        assertEquals(PerformedBy.SHOP, record.performedBy)
        assertEquals(listOf(ExpenseLineItem(7, Money(500_000, "IRT"))), record.lineItems)
    }

    @Test fun `semicolon delimiter and old header without flags are supported`() {
        val oldHeader = "id;vehicle_id;date;odometer_m;kind;volume_ml;energy_wh;total_cost_minor;currency;fuel_label\n" +
            "1;1;2026-02-01;12000000;LIQUID;30000;;900000;IRT;بنزین\n"
        val parsed = OpenOdoCsvImporter.import(oldHeader)
        assertEquals(1, parsed.fuelEntries.size)
        val entry = parsed.fuelEntries.single()
        assertTrue(entry.fullTank)
        assertEquals(30_000L, entry.volume!!.value)
        assertNotNull(entry.date)
    }

    @Test fun `invalid rows are skipped with notes`() {
        val source = "id,vehicle_id,date,odometer_m,kind,volume_ml,energy_wh,total_cost_minor,currency,fuel_label\n" +
            "1,1,not-a-date,12000000,LIQUID,30000,,900000,IRT,Fuel\n" +
            "2,1,2026-02-01,bad,LIQUID,30000,,900000,IRT,Fuel\n" +
            "3,1,2026-02-02,12000000,LIQUID,30000,,900000,IRT,Fuel\n"
        val parsed = OpenOdoCsvImporter.import(source)
        assertEquals(1, parsed.fuelEntries.size)
        assertEquals(listOf("INVALID_DATE", "INVALID_ODOMETER"), parsed.notes.map { it.code })
    }
}
