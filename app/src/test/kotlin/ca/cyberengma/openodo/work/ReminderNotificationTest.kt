// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.work

import android.app.NotificationManager
import android.content.Context
import ca.cyberengma.openodo.core.reminders.ReminderState
import ca.cyberengma.openodo.core.reminders.ReminderStatus
import ca.cyberengma.openodo.core.reminders.ReminderTrigger
import ca.cyberengma.openodo.core.units.DistanceUnit
import ca.cyberengma.openodo.core.units.Metres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(sdk = [35])
@RunWith(RobolectricTestRunner::class)
class ReminderNotificationTest {
    @Test
    fun `notification body uses Persian digits for days and distance`() {
        val app = RuntimeEnvironment.getApplication()
        ReminderCheckWorker.loadNumberFormat(app)
        val status = ReminderStatus(
            state = ReminderState.OVERDUE,
            nextDueDate = null,
            nextDueOdometer = null,
            remainingDays = -3,
            remainingDistance = Metres(-1_500_000),
            triggeredBy = ReminderTrigger.BOTH,
            staleOdometer = false,
        )

        val body = ReminderCheckWorker.reminderBody(status, DistanceUnit.KILOMETRES)

        assertTrue(body.contains("۳ روز تأخیر"))
        assertTrue(body.contains("۱٬۵۰۰ km تأخیر"))
        assertFalse(Regex("[0-9]").containsMatchIn(body))
    }

    @Test
    fun `notification title is Persian for overdue and due soon`() {
        assertEquals("تعویض روغن تأخیر دارد", ReminderCheckWorker.reminderTitle("تعویض روغن", overdue = true))
        assertEquals("تعویض روغن به‌زودی سررسید", ReminderCheckWorker.reminderTitle("تعویض روغن", overdue = false))
    }

    @Test
    fun `notification body falls back when no remaining values exist`() {
        val status = ReminderStatus(
            state = ReminderState.UNANCHORED,
            nextDueDate = null,
            nextDueOdometer = null,
            remainingDays = null,
            remainingDistance = null,
            triggeredBy = ReminderTrigger.NONE,
            staleOdometer = false,
        )
        assertEquals("سرویس سررسید", ReminderCheckWorker.reminderBody(status, DistanceUnit.KILOMETRES))
    }

    @Test
    fun `reminder channel is created with high importance and Persian name`() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        ReminderCheckWorker.ensureReminderChannel(manager)

        val channel = manager.getNotificationChannel(ReminderCheckWorker.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals("یادآورهای سرویس", channel.name.toString())
    }

    @Test
    fun `existing low importance reminder channel is upgraded to high`() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            android.app.NotificationChannel(
                "reminders",
                "یادآورهای سرویس",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )

        ReminderCheckWorker.ensureReminderChannel(manager)

        val channel = manager.getNotificationChannel(ReminderCheckWorker.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }
}
