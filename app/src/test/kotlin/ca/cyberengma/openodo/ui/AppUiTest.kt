// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import android.Manifest
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.model.RecordType
import ca.cyberengma.openodo.data.DomainTransactionCoordinator
import ca.cyberengma.openodo.data.RoomExpenseRecordRepository
import ca.cyberengma.openodo.data.RoomFuelEntryRepository
import ca.cyberengma.openodo.data.RoomRecordTypeRepository
import ca.cyberengma.openodo.data.RoomReminderRepository
import ca.cyberengma.openodo.data.RoomVehicleRepository
import ca.cyberengma.openodo.data.local.OpenOdoDatabase
import ca.cyberengma.openodo.data.vehicle
import ca.cyberengma.openodo.ui.theme.OpenodoTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class AppUiTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var db: OpenOdoDatabase
    private lateinit var vehicles: RoomVehicleRepository
    private lateinit var recordTypes: RoomRecordTypeRepository
    private lateinit var vm: AppViewModel

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, OpenOdoDatabase::class.java).allowMainThreadQueries().build()
        vehicles = RoomVehicleRepository(db.vehicleDao())
        recordTypes = RoomRecordTypeRepository(db.recordTypeDao())
        val fuels = RoomFuelEntryRepository(db.fuelEntryDao())
        val expenses = RoomExpenseRecordRepository(db.expenseRecordDao(), db.expenseLineItemDao())
        val reminders = RoomReminderRepository(db.reminderDao())
        val coordinator = DomainTransactionCoordinator(
            db,
            db.vehicleDao(),
            db.recordTypeDao(),
            db.fuelEntryDao(),
            db.expenseRecordDao(),
            db.expenseLineItemDao(),
            db.reminderDao(),
        )
        vm = AppViewModel(vehicles, fuels, expenses, reminders, recordTypes, coordinator, context)
    }

    private fun launchApp() {
        rule.setContent {
            val mode by vm.themeMode.collectAsState()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                OpenodoTheme(darkTheme = dark) { OpenOdoApp(vm) }
            }
        }
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun seedVehicle() {
        runBlocking {
            vehicles.save(vehicle(id = 0, name = "پژو ۲۰۶", currency = "IRT"))
            recordTypes.save(RecordType(id = 0, category = RecordCategory.SERVICE, name = "تعویض روغن", isDefault = false))
        }
    }

    @Test
    fun `empty install creates a vehicle and lands on dashboard`() {
        launchApp()
        waitForText("گاراژ شما خالی است")

        rule.onNodeWithText("افزودن خودرو").performClick()
        waitForText("نام خودرو")

        rule.onAllNodes(hasSetTextAction())[0].performTextInput("پژو ۲۰۶")
        rule.onNodeWithText("ذخیره").performClick()

        waitForText("قرائت فعلی")
        rule.onNodeWithText("پژو ۲۰۶").assertExists()
    }

    @Test
    fun `fuel form shows Persian validation message for empty fields`() {
        seedVehicle()
        launchApp()
        waitForText("افزودن سوخت")

        rule.onAllNodesWithText("افزودن سوخت")[0].performClick()
        waitForText("کیلومترشمار", substring = true)

        rule.onNodeWithText("ذخیره").performClick()

        val message = "تاریخ، مسافت، مقدار، هزینه و در صورت نیاز قیمت واحد را درست وارد کنید"
        rule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(message))
        rule.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun `theme chips switch between dark and light modes`() {
        seedVehicle()
        launchApp()
        waitForText("افزودن سوخت")

        rule.onNodeWithText("تنظیمات").performClick()
        waitForText("ظاهر")

        rule.onNodeWithText("تاریک").performClick()
        assertEquals(ThemeMode.DARK, vm.themeMode.value)

        rule.onNodeWithText("روشن").performClick()
        assertEquals(ThemeMode.LIGHT, vm.themeMode.value)
    }

    @Test
    fun `reminders screen shows permission banner when notifications are denied`() {
        seedVehicle()
        launchApp()
        waitForText("یادآورها")

        rule.onNodeWithText("یادآورها").performClick()

        waitForText("اعلان‌ها را برای هشدار یادآورها فعال کنید.")
        rule.onNodeWithText("اعلان‌ها را برای هشدار یادآورها فعال کنید.").assertIsDisplayed()
    }

    @Test
    fun `reminders screen hides permission banner when notifications are granted`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        seedVehicle()
        launchApp()
        waitForText("یادآورها")

        rule.onNodeWithText("یادآورها").performClick()
        waitForText("یادآورها")

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("افزودن").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(
            0,
            rule.onAllNodesWithText("اعلان‌ها را برای هشدار یادآورها فعال کنید.").fetchSemanticsNodes().size,
        )
    }
}
