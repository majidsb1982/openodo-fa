// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import ca.cyberengma.openodo.core.fuel.FuelStats
import ca.cyberengma.openodo.core.fuel.FuelStatsResult
import ca.cyberengma.openodo.core.fuel.Economy
import ca.cyberengma.openodo.core.fuel.PriceStats
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.money.Money
import ca.cyberengma.openodo.core.money.CurrencyMinorDigits
import ca.cyberengma.openodo.core.portability.ImportResult
import ca.cyberengma.openodo.core.reminders.DueCalculator
import ca.cyberengma.openodo.core.reminders.ReminderState
import ca.cyberengma.openodo.core.reminders.ReminderStatus
import ca.cyberengma.openodo.core.units.*
import ca.cyberengma.openodo.core.validation.ValidationResult
import ca.cyberengma.openodo.core.validation.Validators
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import ca.cyberengma.openodo.ui.util.CurrencyCatalog
import ca.cyberengma.openodo.ui.util.Jalali
import ca.cyberengma.openodo.ui.util.NumberFormatPrefs
import java.math.BigDecimal
import ca.cyberengma.openodo.ui.util.JalaliDatePickerDialog
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    VEHICLES("vehicles", "خودروها", Icons.Outlined.DirectionsCar),
    DASHBOARD("dashboard", "داشبورد", Icons.Outlined.Speed),
    RECORDS("records", "سوابق", Icons.AutoMirrored.Outlined.ReceiptLong),
    REMINDERS("reminders", "یادآورها", Icons.Outlined.Notifications),
    SETTINGS("settings", "تنظیمات", Icons.Outlined.Settings),
    STATS("statistics", "آمار", Icons.Outlined.BarChart),
    DATA("portability", "داده", Icons.Outlined.Storage),
    TYPES("record-types", "انواع سرویس", Icons.Outlined.Category),
}

internal fun initialAppRoute(hasVehicles: Boolean): String =
    if (hasVehicles) Destination.DASHBOARD.route else Destination.VEHICLES.route

@Composable
fun OpenOdoApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    if (!state.isLoaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val navController = rememberNavController()
    val startRoute = initialAppRoute(state.vehicles.isNotEmpty())
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: startRoute
    var lastBack by remember { mutableStateOf(0L) }
    var previousEmpty by remember { mutableStateOf(state.vehicles.isEmpty()) }

    LaunchedEffect(state.vehicles.isEmpty()) {
        if (previousEmpty && state.vehicles.isNotEmpty() && currentRoute == Destination.VEHICLES.route) {
            navController.navigate(Destination.DASHBOARD.route) {
                popUpTo(Destination.VEHICLES.route) { inclusive = true }
            }
        }
        previousEmpty = state.vehicles.isEmpty()
    }

    BackHandler(enabled = currentRoute == Destination.DASHBOARD.route || (currentRoute == Destination.VEHICLES.route && state.vehicles.isEmpty())) {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000) (context as? Activity)?.finish()
        else { lastBack = now; Toast.makeText(context, "برای خروج دوباره بازگشت را بزنید", Toast.LENGTH_SHORT).show() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val primary = listOf(Destination.DASHBOARD, Destination.RECORDS, Destination.STATS, Destination.REMINDERS, Destination.SETTINGS)
            if (primary.any { it.route == currentRoute }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    primary.forEach { item ->
                        NavigationBarItem(
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                            selected = currentRoute == item.route,
                            onClick = {
                                if (item == Destination.DASHBOARD) navController.popBackStack(Destination.DASHBOARD.route, inclusive = false)
                                else navController.navigate(item.route) { launchSingleTop = true }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = startRoute, modifier = Modifier.padding(padding)) {
            composable(Destination.VEHICLES.route) { VehiclesScreen(state, viewModel, Modifier) }
            composable(Destination.DASHBOARD.route) {
                DashboardScreen(state, viewModel, Modifier, { navController.navigate("fuel/new") }, { navController.navigate("expense/new") }, { navController.navigate("reminder/new") }, { id -> navController.navigate("reminder/edit/$id") }, { navController.navigate(Destination.VEHICLES.route) }, { navController.navigate(Destination.DATA.route) })
            }
            composable(Destination.RECORDS.route) { RecordsScreen(state, viewModel, Modifier, null) {} }
            composable(Destination.REMINDERS.route) { RemindersScreen(state, viewModel, Modifier, false) {} }
            composable(Destination.SETTINGS.route) { SettingsScreen(state, viewModel, Modifier, { navController.navigate(Destination.VEHICLES.route) }, { navController.navigate(Destination.DATA.route) }, { navController.navigate(Destination.TYPES.route) }, { navController.navigate("guide") }) }
            composable(Destination.STATS.route) { StatisticsScreen(state, viewModel, Modifier) }
            composable(Destination.DATA.route) { PortabilityScreen(viewModel, Modifier) }
            composable(Destination.TYPES.route) { RecordTypesScreen(viewModel, Modifier) }
            composable("guide") { GuideScreen(Modifier) { navController.popBackStack() } }
            composable("fuel/new") {
                state.vehicles.firstOrNull { it.id == state.activeVehicleId }?.let { vehicle ->
                    FuelForm(vehicle, viewModel, { viewModel.saveFuel(it); navController.popBackStack() }, { navController.popBackStack() }, Modifier)
                }
            }
            composable("expense/new") {
                state.vehicles.firstOrNull { it.id == state.activeVehicleId }?.let { vehicle ->
                    ExpenseForm(vehicle, viewModel, { viewModel.saveExpense(it); navController.popBackStack() }, { navController.popBackStack() }, Modifier)
                }
            }
            composable("reminder/new") {
                state.vehicles.firstOrNull { it.id == state.activeVehicleId }?.let { vehicle ->
                    ReminderForm(vehicle, viewModel, { viewModel.saveReminder(it); navController.popBackStack() }, { navController.popBackStack() }, Modifier)
                }
            }
            composable("reminder/edit/{id}") { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id")?.toLongOrNull()
                state.vehicles.firstOrNull { it.id == state.activeVehicleId }?.let { vehicle ->
                    val reminder = viewModel.reminders(vehicle.id).collectAsState(initial = emptyList()).value.firstOrNull { it.id == id }
                    if (reminder != null) {
                        ReminderForm(vehicle, viewModel, { viewModel.saveReminder(it); navController.popBackStack() }, { navController.popBackStack() }, Modifier, reminder)
                    }
                }
            }
        }
    }
}

// ---------- Shared components ----------

internal data class SectionInfo(val title: String, val message: String)

@Composable
internal fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String = "خودرویار",
    info: SectionInfo? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    eyebrow,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                actions()
                if (info != null) SectionInfoButton(info)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        content()
    }
}

@Composable
internal fun SectionInfoButton(info: SectionInfo) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = "راهنمای این بخش",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            icon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(info.title) },
            text = { Text(info.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { open = false }) { Text("متوجه شدم") } },
        )
    }
}

internal fun isolateLtr(text: String): String = "\u2066$text\u2069"

@Composable
internal fun StatusPill(text: String, background: Color, foreground: Color) {
    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            text,
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun ConfigPill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun EmptyState(title: String, message: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null && onAction != null) {
                Button(onClick = onAction) { Text(action) }
            }
        }
    }
}

@Composable
internal fun MetricCard(label: String, value: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun ChartCard(title: String, message: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SettingsRow(title: String, detail: String, onClick: (() -> Unit)? = null) {
    Card(
        onClick = { onClick?.invoke() },
        modifier = Modifier.fillMaxWidth(),
        enabled = onClick != null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

// ---------- Vehicles ----------

@Composable
internal fun FormTopBar(title: String, onClose: () -> Unit, onSave: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "بستن") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Button(onClick = onSave) { Text("ذخیره") }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
internal fun rememberDiscardRequest(dirty: Boolean, discard: () -> Unit): () -> Unit {
    var confirm by remember { mutableStateOf(false) }
    val request: () -> Unit = { if (dirty) confirm = true else discard() }
    BackHandler { request() }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("تغییرات ذخیره نشده؟") },
            text = { Text("تغییرات ذخیره نشده از بین می‌روند.") },
            confirmButton = { TextButton(onClick = { confirm = false; discard() }) { Text("صرف‌نظر", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("ادامه ویرایش") } },
        )
    }
    return request
}

@Composable
internal fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun CurrencyField(currency: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var customOpen by remember { mutableStateOf(false) }
    var customCode by remember { mutableStateOf("") }
    val options = remember(currency) {
        val items = CurrencyCatalog.items
        if (items.any { it.code == currency }) items else listOf(CurrencyCatalog.Item(currency, currency)) + items
    }
    val currentLabel = options.firstOrNull { it.code == currency }?.label ?: currency
    Box {
        TextField(
            value = currentLabel,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            readOnly = true,
            label = { Text("واحد پول") },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            singleLine = true,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    onClick = { onSelect(item.code); expanded = false },
                )
            }
            DropdownMenuItem(
                text = { Text("کد ارز دلخواه…") },
                onClick = { customCode = currency; expanded = false; customOpen = true },
            )
        }
        Box(
            Modifier.matchParentSize()
                .semantics { contentDescription = "واحد پول: $currentLabel" }
                .clickable(onClickLabel = "باز کردن", role = Role.Button) { expanded = true },
        )
    }
    if (customOpen) {
        AlertDialog(
            onDismissRequest = { customOpen = false },
            title = { Text("کد ارز دلخواه") },
            text = {
                OutlinedTextField(
                    value = customCode,
                    onValueChange = { customCode = it.uppercase().filter { ch -> ch in 'A'..'Z' }.take(3) },
                    label = { Text("کد ISO ارز") },
                    placeholder = { Text("مثال: USD") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onSelect(customCode); customOpen = false },
                    enabled = customCode.length == 3,
                ) { Text("تأیید") }
            },
            dismissButton = { TextButton(onClick = { customOpen = false }) { Text("انصراف") } },
        )
    }
}

@Composable
internal fun DateField(
    value: LocalDate?,
    label: String,
    onSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    allowClear: Boolean = false,
    placeholder: String = "مثال: ۱۴۰۵/۱۰/۰۹",
) {
    var showPicker by remember { mutableStateOf(false) }
    val description = if (value != null) "$label: ${Jalali.format(value)}" else "$label: انتخاب نشده"
    Box(modifier) {
        TextField(
            value = value?.let { Jalali.format(it) }.orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            trailingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
            singleLine = true,
        )
        Box(
            Modifier.matchParentSize()
                .semantics { contentDescription = description }
                .clickable(onClickLabel = "باز کردن", role = Role.Button) { showPicker = true },
        )
    }
    if (showPicker) {
        JalaliDatePickerDialog(
            initial = value,
            onConfirm = { selected ->
                onSelect(selected)
                showPicker = false
            },
            onDismiss = { showPicker = false },
            onClear = if (allowClear) {
                {
                    onSelect(null)
                    showPicker = false
                }
            } else null,
        )
    }
}

@Composable
internal fun SuggestionField(
    value: String,
    label: String,
    suggestions: List<String>,
    placeholder: String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            TextField(
                value = value,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                readOnly = true,
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                singleLine = true,
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                suggestions.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
                }
                if (value.isNotBlank()) DropdownMenuItem(text = { Text("پاک کردن انتخاب") }, onClick = { onSelect(""); expanded = false })
                DropdownMenuItem(
                    text = { Text("افزودن سریع") },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = { draft = ""; adding = true; expanded = false },
                )
            }
            val description = "$label: ${value.ifBlank { placeholder }}"
            Box(
                Modifier.matchParentSize()
                    .semantics { contentDescription = description }
                    .clickable(onClickLabel = "باز کردن", role = Role.Button) { expanded = true },
            )
        }
        if (adding) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(draft, { draft = it }, Modifier.weight(1f), label = { Text("$label جدید") }, placeholder = { Text(placeholder) }, singleLine = true)
                TextButton(
                    onClick = { onSelect(draft.trim()); adding = false },
                    enabled = draft.isNotBlank(),
                ) { Text("افزودن") }
                TextButton(onClick = { adding = false }) { Text("انصراف") }
            }
        }
    }
}

@Composable
internal fun RecordTypeDropdown(types: List<RecordType>, selected: Long, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = types.firstOrNull { it.id == selected }?.name ?: "انتخاب نوع"
    val description = "نوع سرویس: $selectedName"
    Box {
        TextField(
            value = selectedName,
            onValueChange = {},
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            readOnly = true,
            label = { Text("نوع سرویس") },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            singleLine = true,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            types.forEach { t -> DropdownMenuItem(text = { Text(t.name) }, onClick = { onSelect(t.id); expanded = false }) }
        }
        // Invisible clickable overlay to open the menu
        Box(
            Modifier.matchParentSize()
                .semantics { contentDescription = description }
                .clickable(onClickLabel = "باز کردن", role = Role.Button) { expanded = true },
        )
    }
}

internal fun distanceLabel(u: DistanceUnit) = when (u) {
    DistanceUnit.METRES -> "متر (m)"
    DistanceUnit.KILOMETRES -> "کیلومتر (km)"
    DistanceUnit.MILES -> "مایل (mi)"
}

internal fun fuelTypeLabel(t: FuelType) = when (t) {
    FuelType.FUEL -> "سوخت"
    FuelType.ELECTRIC -> "برقی"
    FuelType.HYBRID -> "هیبرید"
}

internal fun distanceSymbol(u: DistanceUnit) = when (u) {
    DistanceUnit.METRES -> "m"
    DistanceUnit.KILOMETRES -> "km"
    DistanceUnit.MILES -> "mi"
}

internal fun volumeSymbol(u: VolumeUnit) = when (u) {
    VolumeUnit.MILLILITRES -> "mL"
    VolumeUnit.LITRES -> "L"
    VolumeUnit.US_GALLONS -> "gal"
    VolumeUnit.UK_GALLONS -> "gal"
}

internal fun energySymbol(u: EnergyUnit) = when (u) {
    EnergyUnit.WATT_HOURS -> "Wh"
    EnergyUnit.KILOWATT_HOURS -> "kWh"
}

internal fun volumeLabel(u: VolumeUnit) = when (u) {
    VolumeUnit.MILLILITRES -> "میلی‌لیتر (mL)"
    VolumeUnit.LITRES -> "لیتر (L)"
    VolumeUnit.US_GALLONS -> "گالن آمریکایی (gal)"
    VolumeUnit.UK_GALLONS -> "گالن انگلیسی (gal)"
}

internal fun energyLabel(u: EnergyUnit) = when (u) {
    EnergyUnit.WATT_HOURS -> "وات‌ساعت (Wh)"
    EnergyUnit.KILOWATT_HOURS -> "کیلووات‌ساعت (kWh)"
}

internal fun categoryLabel(c: RecordCategory) = when (c) {
    RecordCategory.SERVICE -> "سرویس"
    RecordCategory.REPAIR -> "تعمیر"
    RecordCategory.UPGRADE -> "ارتقا"
    RecordCategory.OTHER -> "سایر"
}

internal fun categoryIcon(c: RecordCategory): ImageVector = when (c) {
    RecordCategory.SERVICE -> Icons.Outlined.Build
    RecordCategory.REPAIR -> Icons.Outlined.Handyman
    RecordCategory.UPGRADE -> Icons.Outlined.AutoAwesome
    RecordCategory.OTHER -> Icons.Outlined.MoreHoriz
}

internal fun faDigits(value: Long): String =
    VehicleValueFormatter.formatDecimal(BigDecimal(value), 0)

internal fun faDigitsPlain(value: Long): String =
    VehicleValueFormatter.formatDecimal(BigDecimal(value), 0, grouping = false)

internal fun formatMoney(minor: Long, currency: String): String =
    VehicleValueFormatter.formatMoney(Money(minor, currency))
