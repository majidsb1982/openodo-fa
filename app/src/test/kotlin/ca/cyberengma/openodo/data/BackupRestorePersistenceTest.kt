// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.data

import androidx.room.Room
import ca.cyberengma.openodo.core.model.ExpenseLineItem
import ca.cyberengma.openodo.core.model.ExpenseRecord
import ca.cyberengma.openodo.core.model.FuelEntry
import ca.cyberengma.openodo.core.model.FuelKind
import ca.cyberengma.openodo.core.model.PerformedBy
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.RecordType
import ca.cyberengma.openodo.core.model.Reminder
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.money.UnitPrice
import ca.cyberengma.openodo.core.portability.BackupV1
import ca.cyberengma.openodo.core.portability.PortabilityDomain
import ca.cyberengma.openodo.core.units.Metres
import ca.cyberengma.openodo.core.units.Millilitres
import ca.cyberengma.openodo.data.local.OpenOdoDatabase
import java.time.LocalDate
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
class BackupRestorePersistenceTest {
    private lateinit var db: OpenOdoDatabase
    private lateinit var vehicles: RoomVehicleRepository
    private lateinit var types: RoomRecordTypeRepository
    private lateinit var fuels: RoomFuelEntryRepository
    private lateinit var expenses: RoomExpenseRecordRepository
    private lateinit var reminders: RoomReminderRepository
    private lateinit var coordinator: DomainTransactionCoordinator

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, OpenOdoDatabase::class.java).allowMainThreadQueries().build()
        vehicles = RoomVehicleRepository(db.vehicleDao())
        types = RoomRecordTypeRepository(db.recordTypeDao())
        fuels = RoomFuelEntryRepository(db.fuelEntryDao())
        expenses = RoomExpenseRecordRepository(db.expenseRecordDao(), db.expenseLineItemDao())
        reminders = RoomReminderRepository(db.reminderDao())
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

    private suspend fun snapshot(): PortabilityDomain {
        val active = vehicles.observeActive().first()
        return PortabilityDomain(
            vehicles = active + vehicles.observeArchived().first(),
            recordTypes = types.observeAll().first(),
            fuelEntries = active.flatMap { fuels.observeForVehicle(it.id).first() },
            expenseRecords = active.flatMap { expenses.observeForVehicle(it.id).first() },
            reminders = active.flatMap { reminders.observeForVehicle(it.id).first() },
        )
    }

    private fun sampleDomain() = PortabilityDomain(
        vehicles = listOf(vehicle(id = 1, name = "خودروی آزمایشی", currency = "IRT")),
        recordTypes = listOf(RecordType(id = 1, category = RecordCategory.SERVICE, name = "تعویض روغن", isDefault = true)),
        fuelEntries = listOf(
            FuelEntry(
                id = 1,
                vehicleId = 1,
                date = LocalDate.of(2026, 1, 10),
                odometer = Metres(12_500_000),
                kind = FuelKind.LIQUID,
                volume = Millilitres(40_000),
                energy = null,
                unitPrice = UnitPrice(50_000, "IRT"),
                totalCost = Money(2_000_000, "IRT"),
                fuelLabel = "بنزین",
                fullTank = true,
                missedPreviousFillUp = false,
                stationName = "پمپ",
                receiptFileName = null,
                notes = "یادداشت",
                createdAt = 3,
                updatedAt = 4,
            ),
        ),
        expenseRecords = listOf(
            ExpenseRecord(
                id = 1,
                vehicleId = 1,
                category = RecordCategory.SERVICE,
                date = LocalDate.of(2026, 1, 11),
                odometer = Metres(12_600_000),
                description = "سرویس دوره‌ای",
                performedBy = PerformedBy.SELF,
                shopName = null,
                warrantyUntil = LocalDate.of(2027, 1, 1),
                receiptFileName = null,
                notes = null,
                lineItems = listOf(ExpenseLineItem(1, Money(500_000, "IRT"))),
                createdAt = 5,
                updatedAt = 6,
            ),
        ),
        reminders = listOf(
            Reminder(
                id = 1,
                vehicleId = 1,
                typeId = 1,
                intervalDistance = Metres(5_000_000),
                intervalMonths = 6,
                anchorDate = LocalDate.of(2026, 1, 10),
                anchorOdometer = Metres(12_500_000),
                active = true,
            ),
        ),
    )

    @Test
    fun `json backup restores every vehicle record and reminder`() = runBlocking {
        coordinator.replaceAll(sampleDomain())
        val seeded = snapshot()
        val json = BackupV1.write(seeded, exportedAt = 123L, appVersion = "test")

        coordinator.replaceAll(PortabilityDomain())
        assertTrue(vehicles.observeActive().first().isEmpty())
        assertTrue(types.observeAll().first().isEmpty())
        assertTrue(fuels.observeForVehicle(1).first().isEmpty())
        assertTrue(expenses.observeForVehicle(1).first().isEmpty())
        assertTrue(reminders.observeForVehicle(1).first().isEmpty())

        val parsed = BackupV1.read(json).getOrThrow()
        coordinator.replaceAll(parsed)

        val restored = snapshot()
        assertEquals(seeded.vehicles, restored.vehicles)
        assertEquals(seeded.recordTypes, restored.recordTypes)
        assertEquals(seeded.fuelEntries, restored.fuelEntries)
        assertEquals(seeded.reminders, restored.reminders)
        assertEquals(seeded.expenseRecords.map { it.copy(id = 0) }, restored.expenseRecords.map { it.copy(id = 0) })
        assertEquals(seeded.expenseRecords.single().lineItems, restored.expenseRecords.single().lineItems)
    }
}
