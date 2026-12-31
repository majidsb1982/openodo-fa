// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ca.cyberengma.openodo.MainActivity
import ca.cyberengma.openodo.core.model.FuelEntry
import ca.cyberengma.openodo.core.model.ExpenseRecord
import ca.cyberengma.openodo.core.model.Vehicle
import ca.cyberengma.openodo.core.reminders.DueReminders
import ca.cyberengma.openodo.core.reminders.ReminderState
import ca.cyberengma.openodo.core.reminders.ReminderStatus
import ca.cyberengma.openodo.core.units.DistanceUnit
import ca.cyberengma.openodo.data.ExpenseRecordRepository
import ca.cyberengma.openodo.data.FuelEntryRepository
import ca.cyberengma.openodo.data.RecordTypeRepository
import ca.cyberengma.openodo.data.ReminderRepository
import ca.cyberengma.openodo.data.VehicleRepository
import ca.cyberengma.openodo.ui.VehicleValueFormatter
import ca.cyberengma.openodo.ui.util.Jalali
import ca.cyberengma.openodo.ui.util.NumberFormatPrefs
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerEntryPoint {
    fun vehicles(): VehicleRepository
    fun reminders(): ReminderRepository
    fun fuels(): FuelEntryRepository
    fun expenses(): ExpenseRecordRepository
    fun recordTypes(): RecordTypeRepository
}

class ReminderCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val notifications = NotificationManagerCompat.from(app)
        if (!notifications.areNotificationsEnabled()) return Result.success()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        loadNumberFormat(app)
        val entry = EntryPointAccessors.fromApplication(app, WorkerEntryPoint::class.java)
        val today = LocalDate.now()
        val vehicles = entry.vehicles().observeActive().first()
        val typeNames = entry.recordTypes().observeAll().first().associate { it.id to it.name }

        vehicles.forEach { vehicle ->
            val reminders = entry.reminders().observeForVehicle(vehicle.id).first()
            val fuels = entry.fuels().observeForVehicle(vehicle.id).first()
            val expenses = entry.expenses().observeForVehicle(vehicle.id).first()
            DueReminders.of(vehicle, reminders, fuels, expenses, today).forEach { due ->
                val typeName = typeNames[due.reminder.typeId] ?: "سرویس"
                post(notifications, vehicle, typeName, due.reminder.id, due.status)
            }
        }
        return Result.success()
    }

    private fun post(
        notifications: NotificationManagerCompat,
        vehicle: Vehicle,
        typeName: String,
        reminderId: Long,
        status: ReminderStatus,
    ) {
        val overdue = status.state == ReminderState.OVERDUE
        val text = reminderBody(status, vehicle.distanceUnit)
        val title = reminderTitle(typeName, overdue)
        val icon = ca.cyberengma.openodo.R.drawable.ic_stat_reminder

        ensureReminderChannel(notificationManager())
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${vehicle.name} — $text"))
            .setAutoCancel(true)
            .setContentIntent(contentIntent())
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (overdue) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { notifications.notify(reminderId.toInt(), notification) }
    }

    private fun notificationManager(): NotificationManager =
        applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun contentIntent(): PendingIntent {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        internal const val CHANNEL_ID = "reminders_v2"
        private const val LEGACY_CHANNEL_ID = "reminders"

        /** Loads the same number format preferences the app uses, so background text matches the UI. */
        internal fun loadNumberFormat(context: Context) {
            val prefs = context.getSharedPreferences("openodo", Context.MODE_PRIVATE)
            VehicleValueFormatter.prefs = NumberFormatPrefs(
                usePersianDigits = prefs.getBoolean("num_persian_digits", true),
                thousandsSeparator = prefs.getString("num_thousands", "٬") ?: "٬",
                decimalSeparator = prefs.getString("num_decimal", "٫") ?: "٫",
            )
        }

        internal fun reminderTitle(typeName: String, overdue: Boolean): String =
            if (overdue) "$typeName تأخیر دارد" else "$typeName به‌زودی سررسید"

        internal fun reminderBody(status: ReminderStatus, unit: DistanceUnit): String {
            val parts = mutableListOf<String>()
            status.remainingDays?.let { days ->
                val count = Jalali.toPersianDigits((if (days < 0) -days else days).toString())
                parts += if (days < 0) "$count روز تأخیر" else "$count روز مانده"
            }
            status.remainingDistance?.let { distance ->
                val formatted = VehicleValueFormatter.formatDistance(distance, unit, Locale.getDefault())
                val symbol = when (unit) {
                    DistanceUnit.METRES -> "m"
                    DistanceUnit.KILOMETRES -> "km"
                    DistanceUnit.MILES -> "mi"
                }
                parts += if (distance.value < 0) "$formatted $symbol تأخیر" else "$formatted $symbol مانده"
            }
            return parts.joinToString(" • ").ifBlank { "سرویس سررسید" }
        }

        internal fun ensureReminderChannel(manager: NotificationManager) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(CHANNEL_ID, "یادآورهای سرویس", NotificationManager.IMPORTANCE_HIGH)
                manager.createNotificationChannel(channel)
                // Older versions created this channel with default importance. Android never raises the
                // importance of an existing channel, so notifications now use the new high channel and
                // the legacy one is removed to avoid a duplicate entry in system settings.
                if (manager.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
                    manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
                }
            }
        }
    }
}