// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.fuel.ConsumptionAlert
import ca.cyberengma.openodo.core.fuel.ConsumptionAlertCalculator
import ca.cyberengma.openodo.core.fuel.Economy
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.reminders.DueCalculator
import ca.cyberengma.openodo.core.reminders.ServiceDatePredictor
import ca.cyberengma.openodo.core.units.*
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun DashboardScreen(
    state: ShellState,
    viewModel: AppViewModel,
    modifier: Modifier,
    onFuel: () -> Unit,
    onExpense: () -> Unit,
    onReminder: () -> Unit,
    onEditReminder: (Long) -> Unit,
    onVehicles: () -> Unit,
    onBackup: () -> Unit,
) {
    val v = state.vehicles.firstOrNull { it.id == state.activeVehicleId }
    ScreenHeader(
        v?.name ?: "داشبورد",
        modifier,
        eyebrow = "داشبورد",
        info = SectionInfo(
            "داشبورد",
            "این بخش خلاصهٔ خودروی فعال را نشان می‌دهد: قرائت فعلی کیلومترشمار، میان‌برهای ثبت سریع سوخت و هزینه، یادآورهای نزدیک و آخرین سوخت‌گیری‌ها. برای ثبت سریع از دکمه‌های پایین استفاده کنید و برای دیدن همهٔ سوابق به بخش «سوابق» بروید.",
        ),
    ) {
        if (v == null) {
            Column(Modifier.padding(16.dp)) { EmptyState("اولین خودرو را تنظیم کنید", "خودرویار گزارش شما را روی همین دستگاه نگه می‌دارد.", "رفتن به خودروها", onVehicles) }
            return@ScreenHeader
        }
        val fuels = viewModel.fuelEntries(v.id).collectAsState(initial = emptyList()).value
        val expenses = viewModel.expenseRecords(v.id).collectAsState(initial = emptyList()).value
        val reminders = viewModel.reminders(v.id).collectAsState(initial = emptyList()).value
        val types = viewModel.recordTypes().collectAsState(initial = emptyList()).value
        val typeNames = remember(types) { types.associate { it.id to it.name } }
        val currentOdometer = remember(v, fuels, expenses) { currentOdometer(v, fuels, expenses) }
        val odometerRate = remember(fuels, expenses) { ServiceDatePredictor.averageRate(odometerReadings(fuels, expenses)) }
        val today = remember { LocalDate.now() }
        val reminderStatuses = remember(reminders, currentOdometer, today) {
            reminders.take(3).map { it to DueCalculator.evaluate(it, currentOdometer, today) }
        }
        val recentFuels = remember(fuels) { fuels.take(3) }
        val consumptionAlert = remember(fuels) { ConsumptionAlertCalculator.evaluate(fuels) }
        val lastBackupAt by viewModel.lastBackupAt.collectAsState()
        val backupDismissedAt by viewModel.backupReminderDismissedAt.collectAsState()
        val hasData = fuels.isNotEmpty() || expenses.isNotEmpty() || reminders.isNotEmpty()
        val showBackupReminder = shouldShowBackupReminder(lastBackupAt, backupDismissedAt, System.currentTimeMillis(), hasData)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "dashboard-hero") { HeroCard(v, currentOdometer) }
            item(key = "dashboard-actions") { QuickActions(onFuel, onExpense, onReminder) }
            if (showBackupReminder) item(key = "dashboard-backup-reminder") { BackupReminderCard(onBackup = onBackup, onDismiss = { viewModel.dismissBackupReminder() }) }
            if (consumptionAlert != null) item(key = "dashboard-consumption-alert") { ConsumptionAlertBadge(consumptionAlert) }
            item(key = "dashboard-reminders-title") { Text("یادآورهای فعال", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (reminders.isEmpty()) item(key = "dashboard-reminders-empty") { EmptyState("هنوز یادآوری نیست", "یک بازه سرویس اضافه کنید تا به‌موقع باشید.", "افزودن یادآور", onReminder) }
            items(reminderStatuses, key = { "reminder-${it.first.id}" }) { (reminder, status) ->
                ReminderCard(reminder, status, typeNames[reminder.typeId] ?: "سرویس", v, currentOdometer, viewModel, { onEditReminder(reminder.id) }, odometerRate)
            }
            item(key = "dashboard-fuel-title") { Text("سوخت اخیر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (fuels.isEmpty()) item(key = "dashboard-fuel-empty") { EmptyState("سابقه سوخت نیست", "اولین سوخت‌گیری یا شارژ را ثبت کنید.", "افزودن سوخت", onFuel) }
            items(recentFuels, key = { "fuel-${it.id}" }) { fuel -> RecentFuelRow(fuel, v) }
        }
    }
}

@Composable
private fun ConsumptionAlertBadge(alert: ConsumptionAlert) {
    val latest = VehicleValueFormatter.formatDecimal(Economy.litresPer100Km(alert.latestMlPer100Km, 1), 1)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("مصرف سوخت اخیر بالا رفته", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    "${faDigits(alert.percentAbove.toLong())}٪ بیشتر از میانگین قبلی • مصرف اخیر $latest لیتر در ۱۰۰ کیلومتر",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

@Composable
private fun HeroCard(v: Vehicle, currentOdometer: Metres?) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("قرائت فعلی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), fontWeight = FontWeight.Bold)
            Text(currentOdometer?.let { VehicleValueFormatter.formatDistance(it, v.distanceUnit, Locale.getDefault()) } ?: "—", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
            Text(distanceLabel(v.distanceUnit), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
        }
    }
}

internal fun odometerReadings(fuels: List<FuelEntry>, expenses: List<ExpenseRecord>): List<RecordedOdometer> =
    (fuels.map { RecordedOdometer(it.date, it.odometer) } + expenses.map { RecordedOdometer(it.date, it.odometer) })
        .filter { it.odometer.value >= 0 }

internal fun currentOdometer(vehicle: Vehicle, fuels: List<FuelEntry>, expenses: List<ExpenseRecord>): Metres? {
    val readings = odometerReadings(fuels, expenses)
    return when (val result = CurrentOdometer.of(vehicle, readings)) {
        is CurrentOdometerResult.Value -> result.odometer
        CurrentOdometerResult.Empty -> null
    }
}

@Composable
private fun QuickActions(onFuel: () -> Unit, onExpense: () -> Unit, onReminder: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionTile(Icons.Filled.LocalGasStation, "افزودن سوخت", onFuel, Modifier.weight(1f))
        ActionTile(Icons.Filled.Build, "هزینه", onExpense, Modifier.weight(1f))
        ActionTile(Icons.Filled.Alarm, "یادآور", onReminder, Modifier.weight(1f))
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    Card(
        onClick = onClick,
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
