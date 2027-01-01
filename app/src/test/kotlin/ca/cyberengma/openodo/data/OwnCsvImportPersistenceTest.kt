// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.data

import androidx.room.Room
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.RecordType
import ca.cyberengma.openodo.core.portability.PortabilityDomain
import ca.cyberengma.openodo.core.portability.csv.CsvExport
import ca.cyberengma.openodo.core.portability.importer.OpenOdoCsvImporter
import ca.cyberengma.openodo.data.local.OpenOdoDatabase
import java.io.StringWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(sdk = [35])
@RunWith(RobolectricTestRunner::class)
class OwnCsvImportPersistenceTest {
    private lateinit var db: OpenOdoDatabase
    private lateinit var vehicleRepo: RoomVehicleRepository
    private lateinit var typeRepo: RoomRecordTypeRepository
    private lateinit var fuelRepo: RoomFuelEntryRepository
    private lateinit var expenseRepo: RoomExpenseRecordRepository
    private lateinit var coordinator: DomainTransactionCoordinator

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, OpenOdoDatabase::class.java).allowMainThreadQueries().build()
        vehicleRepo = RoomVehicleRepository(db.vehicleDao())
        typeRepo = RoomRecordTypeRepository(db.recordTypeDao())
        fuelRepo = RoomFuelEntryRepository(db.fuelEntryDao())
        expenseRepo = RoomExpenseRecordRepository(db.expenseRecordDao(), db.expenseLineItemDao())
        coordinator = DomainTransactionCoordinator(
            db,
            db.vehicleDao(),
            db.recordTypeDao(),
            db.fuelEntryDao(),
            db.expenseRecordDao(),
            db.expenseLineItemDao(),
            db.reminderDao(),
        )
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun `own fuel csv imports once and skips duplicates`() = runBlocking {
        val vehicleId = vehicleRepo.save(vehicle())
        val typeId = typeRepo.save(RecordType(category = RecordCategory.SERVICE, name = "Oil", isDefault = true))
        val source = PortabilityDomain(
            vehicles = listOf(vehicle(id = 1)),
            recordTypes = listOf(RecordType(id = typeId, category = RecordCategory.SERVICE, name = "Oil", isDefault = true)),
            fuelEntries = listOf(
                fuelEntry(id = 1, vehicleId = 1, date = "2026-01-10", odometer = 12_500_000, volume = 40_000, cost = 2_000_000),
                fuelEntry(id = 2, vehicleId = 1, date = "2026-01-20", odometer = 13_000_000, volume = 35_000, cost = 1_800_000),
            ),
        )
        val csv = StringWriter().also { CsvExport.fuelEntries(source, it) }.toString()
        val parsed = OpenOdoCsvImporter.import(csv)

        val first = coordinator.importOwnCsv(vehicleId, parsed)
        assertEquals(2, first.imported)
        assertEquals(0, first.duplicates)
        assertEquals(2, fuelRepo.observeForVehicle(vehicleId).first().size)

        val second = coordinator.importOwnCsv(vehicleId, parsed)
        assertEquals(0, second.imported)
        assertEquals(2, second.duplicates)
        assertEquals(2, fuelRepo.observeForVehicle(vehicleId).first().size)
    }

    @Test
    fun `own expense csv imports with valid types and skips duplicate records`() = runBlocking {
        val vehicleId = vehicleRepo.save(vehicle())
        val typeId = typeRepo.save(RecordType(category = RecordCategory.SERVICE, name = "Oil", isDefault = true))
        val source = PortabilityDomain(
            vehicles = listOf(vehicle(id = 1)),
            recordTypes = listOf(RecordType(id = typeId, category = RecordCategory.SERVICE, name = "Oil", isDefault = true)),
            expenseRecords = listOf(
                ca.cyberengma.openodo.core.model.ExpenseRecord(
                    id = 1,
                    vehicleId = 1,
                    category = RecordCategory.SERVICE,
                    date = java.time.LocalDate.of(2026, 1, 11),
                    odometer = ca.cyberengma.openodo.core.units.Metres(12_600_000),
                    description = null,
                    performedBy = ca.cyberengma.openodo.core.model.PerformedBy.SHOP,
                    shopName = null,
                    warrantyUntil = null,
                    receiptFileName = null,
                    notes = null,
                    lineItems = listOf(ca.cyberengma.openodo.core.model.ExpenseLineItem(typeId, ca.cyberengma.openodo.core.money.Money(500_000, "CAD"))),
                    createdAt = 0,
                    updatedAt = 0,
                ),
            ),
        )
        val csv = StringWriter().also { CsvExport.expenseRecords(source, it) }.toString()
        val parsed = OpenOdoCsvImporter.import(csv)

        val first = coordinator.importOwnCsv(vehicleId, parsed)
        assertEquals(1, first.imported)
        val records = expenseRepo.observeForVehicle(vehicleId).first()
        assertEquals(1, records.size)
        assertEquals(RecordCategory.SERVICE, records.single().category)
        assertEquals(typeId, records.single().lineItems.single().typeId)

        val second = coordinator.importOwnCsv(vehicleId, parsed)
        assertEquals(0, second.imported)
        assertEquals(1, second.duplicates)
        assertEquals(1, expenseRepo.observeForVehicle(vehicleId).first().size)
    }

    @Test
    fun `own csv with unknown record type is skipped safely`() = runBlocking {
        val vehicleId = vehicleRepo.save(vehicle())
        val csv = "id,vehicle_id,type_id,date,odometer_m,cost_minor,currency,performed_by\n" +
            "1,1,999,2026-01-11,12600000,500000,CAD,SHOP\n"
        val parsed = OpenOdoCsvImporter.import(csv)
        val summary = coordinator.importOwnCsv(vehicleId, parsed)
        assertEquals(0, summary.imported)
        assertTrue(summary.skipped > 0)
        assertTrue(expenseRepo.observeForVehicle(vehicleId).first().isEmpty())
    }

    private fun fuelEntry(id: Long, vehicleId: Long, date: String, odometer: Long, volume: Long, cost: Long) =
        ca.cyberengma.openodo.core.model.FuelEntry(
            id = id,
            vehicleId = vehicleId,
            date = java.time.LocalDate.parse(date),
            odometer = ca.cyberengma.openodo.core.units.Metres(odometer),
            kind = ca.cyberengma.openodo.core.model.FuelKind.LIQUID,
            volume = ca.cyberengma.openodo.core.units.Millilitres(volume),
            energy = null,
            unitPrice = null,
            totalCost = ca.cyberengma.openodo.core.money.Money(cost, "CAD"),
            fuelLabel = "Fuel",
            fullTank = true,
            missedPreviousFillUp = false,
            stationName = null,
            receiptFileName = null,
            notes = null,
            createdAt = 0,
            updatedAt = 0,
        )
}
