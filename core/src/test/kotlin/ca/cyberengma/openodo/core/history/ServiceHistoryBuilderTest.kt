// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.history

import ca.cyberengma.openodo.core.model.ExpenseLineItem
import ca.cyberengma.openodo.core.model.ExpenseRecord
import ca.cyberengma.openodo.core.model.FuelEntry
import ca.cyberengma.openodo.core.model.FuelKind
import ca.cyberengma.openodo.core.model.PerformedBy
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.RecordType
import ca.cyberengma.openodo.core.model.Vehicle
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.units.DistanceUnit
import ca.cyberengma.openodo.core.units.EnergyUnit
import ca.cyberengma.openodo.core.units.Metres
import ca.cyberengma.openodo.core.units.Millilitres
import ca.cyberengma.openodo.core.units.VolumeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ServiceHistoryBuilderTest {
    private val vehicle = Vehicle(
        id = 1,
        name = "خودرو تست",
        make = "Peugeot",
        model = "206",
        year = 1398,
        vin = "VIN123",
        photoFileName = null,
        distanceUnit = DistanceUnit.KILOMETRES,
        volumeUnit = VolumeUnit.LITRES,
        energyUnit = EnergyUnit.KILOWATT_HOURS,
        currency = "IRT",
        fuelType = ca.cyberengma.openodo.core.model.FuelType.FUEL,
        manualOdometer = null,
        manualOdometerAt = null,
        isArchived = false,
        notes = null,
        createdAt = 1,
        updatedAt = 1,
    )

    private fun expense(
        id: Long,
        date: LocalDate,
        odometerKm: Long,
        category: RecordCategory,
        typeId: Long,
        minor: Long,
        description: String? = null,
        shop: String? = null,
    ) = ExpenseRecord(
        id = id,
        vehicleId = 1,
        category = category,
        date = date,
        odometer = Metres(odometerKm * 1_000),
        description = description,
        performedBy = PerformedBy.SHOP,
        shopName = shop,
        warrantyUntil = null,
        receiptFileName = null,
        notes = null,
        lineItems = listOf(ExpenseLineItem(typeId, Money(minor, "IRT"))),
        createdAt = id,
        updatedAt = id,
    )

    @Test
    fun `entries are sorted by date and type names are resolved`() {
        val types = listOf(
            RecordType(1, RecordCategory.SERVICE, "تعویض روغن", true),
            RecordType(2, RecordCategory.REPAIR, "ترمز", true),
        )
        val expenses = listOf(
            expense(2, LocalDate.of(2026, 2, 1), 12_000, RecordCategory.REPAIR, 2, 300, "لنت", "تعمیرگاه الف"),
            expense(1, LocalDate.of(2026, 1, 5), 11_000, RecordCategory.SERVICE, 1, 200, null, null),
        )
        val history = ServiceHistoryBuilder.build(vehicle, emptyList(), expenses, types)

        assertEquals(listOf(1L, 2L), history.entries.map { it.date.monthValue.toLong() })
        assertEquals(listOf("تعویض روغن"), history.entries[0].typeNames)
        assertEquals(listOf("ترمز"), history.entries[1].typeNames)
        assertEquals("تعمیرگاه الف", history.entries[1].shopName)
        assertEquals(200L, history.totalsByCategory[RecordCategory.SERVICE])
        assertEquals(300L, history.totalsByCategory[RecordCategory.REPAIR])
        assertEquals(500L, history.grandTotal?.minor)
        assertNull(history.totalsByCategory[RecordCategory.UPGRADE])
    }

    @Test
    fun `current odometer uses the highest reading`() {
        val fuel = FuelEntry(
            id = 1,
            vehicleId = 1,
            date = LocalDate.of(2026, 3, 1),
            odometer = Metres(15_000_000),
            kind = FuelKind.LIQUID,
            volume = Millilitres(30_000),
            energy = null,
            unitPrice = null,
            totalCost = Money(100_000, "IRT"),
            fuelLabel = "بنزین",
            fullTank = true,
            missedPreviousFillUp = false,
            stationName = null,
            receiptFileName = null,
            notes = null,
            createdAt = 1,
            updatedAt = 1,
        )
        val history = ServiceHistoryBuilder.build(vehicle, listOf(fuel), emptyList(), emptyList())
        assertEquals(15_000_000L, history.currentOdometer?.value)
        assertTrue(history.entries.isEmpty())
        assertNull(history.grandTotal)
    }
}
