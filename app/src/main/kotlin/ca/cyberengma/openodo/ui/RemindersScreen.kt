// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.reminders.DueCalculator
import ca.cyberengma.openodo.core.reminders.ReminderPresets
import ca.cyberengma.openodo.core.reminders.ReminderState
import ca.cyberengma.openodo.core.reminders.ReminderStatus
import ca.cyberengma.openodo.core.reminders.OdometerRate
import ca.cyberengma.openodo.core.reminders.ServiceDatePredictor
import ca.cyberengma.openodo.core.units.*
import ca.cyberengma.openodo.core.validation.ValidationResult
import ca.cyberengma.openodo.core.validation.Validators
import kotlinx.coroutines.launch
import java.time.LocalDate
import ca.cyberengma.openodo.ui.util.Jalali
import ca.cyberengma.openodo.ui.util.NumberFormatPrefs
import java.util.Locale

// ---------- Reminders ----------

@Composable
internal fun RemindersScreen(state: ShellState, vm: AppViewModel, modifier: Modifier, open: Boolean, clear: () -> Unit) {
    val v = state.vehicles.firstOrNull { it.id == state.activeVehicleId }
    var form by remember { mutableStateOf(open) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val context = LocalContext.current
    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var notificationsGranted by remember { mutableStateOf(hasNotificationPermission()) }
    var permissionRequested by remember { mutableStateOf(false) }
    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notificationsGranted = hasNotificationPermission()
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
        permissionRequested = true
    }
    LaunchedEffect(open) { if (open) { form = true; clear() } }
    if (v != null && (form || editing != null)) {
        ReminderForm(v, vm, { vm.saveReminder(it); form = false; editing = null }, { form = false; editing = null }, modifier, editing)
        return
    }
    val rs = if (v == null) emptyList<Reminder>() else vm.reminders(v.id).collectAsState(initial = emptyList()).value
    val fuels = if (v == null) emptyList() else vm.fuelEntries(v.id).collectAsState(initial = emptyList()).value
    val expenses = if (v == null) emptyList() else vm.expenseRecords(v.id).collectAsState(initial = emptyList()).value
    val currentOdometer = remember(v, fuels, expenses) { v?.let { currentOdometer(it, fuels, expenses) } }
    val odometerRate = remember(fuels, expenses) { ServiceDatePredictor.averageRate(odometerReadings(fuels, expenses)) }
    val types = vm.recordTypes().collectAsState(initial = emptyList()).value
    val typeNames = remember(types) { types.associate { it.id to it.name } }
    var filter by remember { mutableStateOf<ReminderState?>(null) }
    val today = remember { LocalDate.now() }
    val statuses = remember(rs, currentOdometer, today) { rs.map { it to DueCalculator.evaluate(it, currentOdometer, today) } }
    val filtered = remember(statuses, filter) { if (filter == null) statuses else statuses.filter { it.second.state == filter } }
    ScreenHeader(
        "یادآورها",
        modifier,
        info = SectionInfo(
            "یادآورها",
            "یادآور به شما می‌گوید هر چند ماه یا هر چند کیلومتر یک سرویس لازم است. هر یادآور به یک نوع سرویس وصل می‌شود و بر اساس آخرین سرویس یا لنگر محاسبه می‌شود. وضعیت‌ها: تأخیر، به‌زودی، به‌موقع، غیرفعال و بدون لنگر. برای دریافت اعلان، اجازهٔ اعلان‌ها را فعال کنید.",
        ),
        actions = {
            TextButton(onClick = { form = true }) { Icon(Icons.Filled.Add, contentDescription = "افزودن یادآور"); Spacer(Modifier.width(4.dp)); Text("افزودن") }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                item {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (permissionRequested) "اعلان‌ها خاموش است. آن‌ها را در تنظیمات برنامه روشن کنید." else "اعلان‌ها را برای هشدار یادآورها فعال کنید.",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = {
                                if (permissionRequested) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                } else {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }) { Text(if (permissionRequested) "تنظیمات" else "فعال‌سازی") }
                        }
                    }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(filter == null, { filter = null }, label = { Text("همه (${rs.size})") })
                    listOf(ReminderState.OVERDUE, ReminderState.DUE_SOON, ReminderState.OK, ReminderState.INACTIVE, ReminderState.UNANCHORED).forEach { st ->
                        FilterChip(filter == st, { filter = st }, label = { Text("${when (st) {
                            ReminderState.OVERDUE -> "تأخیر"
                            ReminderState.DUE_SOON -> "به‌زودی"
                            ReminderState.OK -> "به‌موقع"
                            ReminderState.INACTIVE -> "غیرفعال"
                            ReminderState.UNANCHORED -> "بدون لنگر"
                        }} (${statuses.count { it.second.state == st }})") })
                    }
                }
            }
            item { Text("هر کدام زودتر برسد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (filtered.isEmpty()) item { EmptyState("یادآوری نیست", "یک بازه سرویس مرتبط با نوع سرویس اضافه کنید.", "افزودن یادآور") { form = true } }
            if (v != null) items(filtered, key = { it.first.id }) { (r, s) -> ReminderCard(r, s, typeNames[r.typeId] ?: "سرویس", v, currentOdometer, vm, { editing = r }, odometerRate) }
        }
    }
}

@Composable
internal fun ReminderForm(v: Vehicle, vm: AppViewModel, save: (Reminder) -> Unit, cancel: () -> Unit, modifier: Modifier, initial: Reminder? = null) {
    val locale = Locale.getDefault()
    val presetNames = remember { ReminderPresets.typeNames() }
    val types = vm.recordTypes().collectAsState(initial = emptyList()).value.filter { it.category == RecordCategory.SERVICE || it.name in presetNames }
    var type by remember(initial?.id) { mutableStateOf(initial?.typeId ?: 0) }
    var typeInitialized by remember(initial?.id) { mutableStateOf(false) }
    var months by remember(initial) { mutableStateOf(initial?.intervalMonths?.let { faDigitsPlain(it.toLong()) } ?: "") }
    var distance by remember(initial, v.distanceUnit) { mutableStateOf(initial?.intervalDistance?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(types, initial?.id) {
        if (!typeInitialized && types.isNotEmpty()) {
            type = initial?.typeId?.takeIf { id -> types.any { it.id == id } } ?: types.first().id
            typeInitialized = true
        }
    }
    val dirty = type != (initial?.typeId ?: 0) || months != (initial?.intervalMonths?.let { faDigitsPlain(it.toLong()) } ?: "") || distance != (initial?.intervalDistance?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") || active != (initial?.active ?: true)
    val requestCancel = rememberDiscardRequest(dirty, cancel)

    ScreenHeader(if (initial == null) "افزودن یادآور" else "ویرایش یادآور", modifier) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (initial == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("قالب سند و مدرک", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReminderPresets.all.forEach { preset ->
                                val presetType = types.firstOrNull { it.name == preset.typeName }
                                FilterChip(
                                    selected = presetType != null && type == presetType.id,
                                    onClick = {
                                        if (presetType != null) {
                                            type = presetType.id
                                            months = faDigitsPlain(preset.defaultIntervalMonths.toLong())
                                        }
                                    },
                                    label = { Text(preset.label) },
                                )
                            }
                        }
                    }
                }
            }
            item { Text("نوع سرویس", style = MaterialTheme.typography.titleSmall) }
            item { RecordTypeDropdown(types, type) { type = it } }
            item { TextField(months, { months = it }, Modifier.fillMaxWidth(), label = { Text("فاصله ماهانه") }, placeholder = { Text("مثال: ۶") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true) }
            item { TextField(distance, { distance = it }, Modifier.fillMaxWidth(), label = { Text("فاصله مسافت (${distanceLabel(v.distanceUnit)})") }, placeholder = { Text("مثال: ۵۰۰۰") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) }
            item {
                Row(Modifier.toggleable(value = active, role = Role.Switch, onValueChange = { active = it }), verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = active, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Text("یادآور فعال")
                }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = requestCancel, Modifier.weight(1f)) { Text("انصراف") }
                    Button(onClick = {
                        val m = NumberFormatPrefs().toWesternDigits(months.trim()).toIntOrNull()
                        val d = distance.takeIf { it.isNotBlank() }?.let { VehicleValueFormatter.parseDistance(it, v.distanceUnit, locale) }
                        val candidate = Reminder(id = initial?.id ?: 0, vehicleId = v.id, typeId = type, intervalDistance = d, intervalMonths = m, anchorDate = initial?.anchorDate, anchorOdometer = initial?.anchorOdometer, active = active)
                        when (val validation = Validators.reminder(candidate)) {
                            is ValidationResult.Error -> error = validationErrorText(validation)
                            else -> if (type == 0L) error = "نوع سرویس را انتخاب کنید" else save(candidate)
                        }
                    }, Modifier.weight(1f)) { Text("ذخیره") }
                }
            }
        }
    }
}

@Composable
internal fun ReminderCard(r: Reminder, s: ReminderStatus, name: String, v: Vehicle, currentOdometer: Metres?, vm: AppViewModel, onEdit: () -> Unit, odometerRate: OdometerRate? = null) {
    val overdue = s.state == ReminderState.OVERDUE
    val dueSoon = s.state == ReminderState.DUE_SOON
    val accent = when { overdue -> MaterialTheme.colorScheme.error; dueSoon -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.primary }
    val locale = Locale.getDefault()
    val intervalParts = buildList {
        r.intervalDistance?.let { add("${VehicleValueFormatter.formatDistance(it, v.distanceUnit, locale)} ${distanceSymbol(v.distanceUnit)}") }
        r.intervalMonths?.let { add("${faDigits(it.toLong())} ماه") }
    }
    val intervalText = if (intervalParts.isEmpty()) "بدون بازه" else "هر ${intervalParts.joinToString(" یا ")}"
    val remainingDays = s.remainingDays
    val remainingDistance = s.remainingDistance
    val nextDueDate = s.nextDueDate
    val nextDueOdometer = s.nextDueOdometer
    val intervalDistance = r.intervalDistance
    val prediction = if (r.intervalDistance != null) {
        ServiceDatePredictor.predict(nextDueOdometer, currentOdometer, odometerRate, LocalDate.now())
    } else {
        null
    }
    val remaining = when {
        remainingDays != null && remainingDays < 0 -> "${faDigits(-remainingDays)} روز تأخیر"
        remainingDistance != null && remainingDistance.value < 0 -> "${VehicleValueFormatter.formatDistance(Metres(-remainingDistance.value), v.distanceUnit, locale)} ${distanceSymbol(v.distanceUnit)} تأخیر"
        remainingDays != null -> "${faDigits(remainingDays)} روز مانده"
        remainingDistance != null -> "${VehicleValueFormatter.formatDistance(remainingDistance, v.distanceUnit, locale)} ${distanceSymbol(v.distanceUnit)} مانده"
        else -> null
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (overdue) 2.dp else 1.dp, if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusPill(when (s.state) {
                    ReminderState.OVERDUE -> "تأخیر"
                    ReminderState.DUE_SOON -> "به‌زودی"
                    ReminderState.OK -> "به‌موقع"
                    ReminderState.INACTIVE -> "غیرفعال"
                    ReminderState.UNANCHORED -> "بدون لنگر"
                }, if (overdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer, if (overdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(intervalText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (nextDueDate != null) Text("موعد: ${Jalali.format(nextDueDate)}", style = MaterialTheme.typography.bodySmall, color = accent)
            if (nextDueOdometer != null) Text("موعد: ${VehicleValueFormatter.formatDistance(nextDueOdometer, v.distanceUnit, locale)} ${distanceSymbol(v.distanceUnit)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.intervalDistance != null && nextDueOdometer != null) {
                if (prediction != null) {
                    val daily = VehicleValueFormatter.formatDistance(Metres(prediction.rate.dailyMetres), v.distanceUnit, locale)
                    Text(
                        "تاریخ تقریبی: ${Jalali.format(prediction.predictedDate)} • میانگین روزانه $daily ${distanceSymbol(v.distanceUnit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (odometerRate == null) {
                    Text(
                        "تاریخ تقریبی نامشخص است؛ برای تخمین، ثبت کیلومترشمار در دست‌کم دو تاریخ با فاصلهٔ دو هفته لازم است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            remaining?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = accent, fontWeight = FontWeight.SemiBold) }
            if (dueSoon && remainingDistance != null && intervalDistance != null) {
                val progress = (remainingDistance.value.toFloat() / intervalDistance.value.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "ویرایش", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ویرایش") }
                TextButton(onClick = { vm.saveReminder(r.copy(anchorDate = LocalDate.now(), anchorOdometer = currentOdometer)) }, enabled = currentOdometer != null) { Icon(Icons.Outlined.Refresh, contentDescription = null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("بازنشانی") }
                IconButton(onClick = { vm.saveReminder(r.copy(active = !r.active)) }) { Icon(Icons.Outlined.PowerSettingsNew, contentDescription = if (r.active) "غیرفعال‌سازی" else "فعال‌سازی", tint = if (r.active) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
