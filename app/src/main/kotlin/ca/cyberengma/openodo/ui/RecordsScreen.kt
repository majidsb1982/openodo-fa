// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.units.*
import java.time.LocalDate
import ca.cyberengma.openodo.ui.util.Jalali
import java.time.YearMonth
import java.util.Locale

// ---------- Records ----------

private sealed interface HistoryEntry {
    val date: LocalDate
    data class Fuel(val entry: FuelEntry) : HistoryEntry { override val date get() = entry.date }
    data class Expense(val record: ExpenseRecord) : HistoryEntry { override val date get() = record.date }
}

private enum class HistoryFilter(val label: String) {
    ALL("همه"), FUEL("سوخت"), SERVICE("سرویس"), REPAIR("تعمیر"), UPGRADE("ارتقا"), OTHER("سایر");

    fun categoryOrNull(): RecordCategory? = when (this) {
        SERVICE -> RecordCategory.SERVICE
        REPAIR -> RecordCategory.REPAIR
        UPGRADE -> RecordCategory.UPGRADE
        OTHER -> RecordCategory.OTHER
        else -> null
    }
}

@Composable
internal fun RecordsScreen(state: ShellState, vm: AppViewModel, modifier: Modifier, action: String?, clear: () -> Unit) {
    val v = state.vehicles.firstOrNull { it.id == state.activeVehicleId }
    var addFuel by remember { mutableStateOf(action == "fuel") }
    var addExpense by remember { mutableStateOf(action == "expense") }
    var editingFuel by remember { mutableStateOf<FuelEntry?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var deletingFuel by remember { mutableStateOf<FuelEntry?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(action) {
        when (action) {
            "fuel" -> { addFuel = true; clear() }
            "expense" -> { addExpense = true; clear() }
        }
    }

    if (v != null && (addFuel || editingFuel != null)) {
        FuelForm(v, vm, { vm.saveFuel(it); addFuel = false; editingFuel = null }, { addFuel = false; editingFuel = null }, modifier, editingFuel)
        return
    }
    if (v != null && (addExpense || editingExpense != null)) {
        ExpenseForm(v, vm, { vm.saveExpense(it); addExpense = false; editingExpense = null }, { addExpense = false; editingExpense = null }, modifier, editingExpense)
        return
    }
    val fuels = v?.let { vm.fuelEntries(it.id).collectAsState(initial = emptyList()).value } ?: emptyList()
    val expenses = v?.let { vm.expenseRecords(it.id).collectAsState(initial = emptyList()).value } ?: emptyList()
    val typeById = vm.recordTypes().collectAsState(initial = emptyList()).value.associateBy { it.id }
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }

    val entries = remember(fuels, expenses, typeById, filter) {
        buildList {
            if (filter == HistoryFilter.ALL || filter == HistoryFilter.FUEL) fuels.forEach { add(HistoryEntry.Fuel(it)) }
            expenses.forEach { record ->
                if (filter == HistoryFilter.ALL || filter.categoryOrNull() == record.category) add(HistoryEntry.Expense(record))
            }
        }.sortedByDescending { it.date }
    }

    val models = remember(entries) {
        val months = entries.groupBy { YearMonth.from(it.date) }
        buildList {
            months.keys.sortedDescending().forEach { month ->
                val list = months.getValue(month).sortedByDescending { it.date }
                list.forEachIndexed { index, entry ->
                    add(TimelineModel(entry, Jalali.formatYearMonth(month).takeIf { index == 0 }, index == list.lastIndex))
                }
            }
        }
    }

    ScreenHeader("سوابق", modifier, info = SectionInfo(
        "سوابق",
        "همهٔ سوخت‌گیری‌ها، شارژها و هزینه‌های خودروی فعال این‌جا به ترتیب تاریخ نمایش داده می‌شوند. با فیلترها می‌توانید فقط سوخت یا یک دستهٔ خاص را ببینید. روی هر مورد بزنید تا جزئیات، رسید، ویرایش و حذف نمایش داده شود.",
    ), actions = {
        Box {
            IconButton(onClick = { addMenu = true }) { Icon(Icons.Filled.Add, contentDescription = "افزودن مورد") }
            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                DropdownMenuItem(text = { Text("افزودن سوخت") }, onClick = { addMenu = false; addFuel = true })
                DropdownMenuItem(text = { Text("افزودن هزینه") }, onClick = { addMenu = false; addExpense = true })
            }
        }
    }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { f ->
                    FilterChip(filter == f, { filter = f }, label = { Text(f.label) })
                }
            }
            if (models.isEmpty()) {
                EmptyState("هنوز سابقه‌ای نیست", "سوخت، شارژ یا هزینه اضافه کنید تا سابقه ساخته شود.", "افزودن سوخت") { addFuel = true }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    items(models, key = { it.entry.key() }) { model ->
                        if (model.monthHeader != null) {
                            Text(model.monthHeader, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                        }
                        when (val entry = model.entry) {
                            is HistoryEntry.Fuel -> FuelHistoryItem(entry.entry, v, selectedKey == entry.key(), { selectedKey = if (selectedKey == entry.key()) null else entry.key() }, { editingFuel = entry.entry }, { deletingFuel = entry.entry }, model.isLast)
                            is HistoryEntry.Expense -> ExpenseHistoryItem(entry.record, typeById, v, selectedKey == entry.key(), { selectedKey = if (selectedKey == entry.key()) null else entry.key() }, { editingExpense = entry.record }, { deletingExpense = entry.record }, model.isLast)
                        }
                    }
                }
            }
        }
    }

    deletingFuel?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingFuel = null },
            title = { Text("حذف سوخت‌گیری؟") },
            text = { Text("حذف ${entry.fuelLabel} از ${Jalali.format(entry.date)}؟ قابل بازگشت نیست.") },
            confirmButton = { TextButton(onClick = { vm.deleteFuel(entry); deletingFuel = null }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingFuel = null }) { Text("انصراف") } },
        )
    }
    deletingExpense?.let { record ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("حذف هزینه؟") },
            text = { Text("این هزینه حذف شود؟ یادآورهای مرتبط به جدیدترین مورد منتقل یا بدون لنگر می‌شوند. قابل بازگشت نیست.") },
            confirmButton = { TextButton(onClick = { vm.deleteExpense(record); deletingExpense = null }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingExpense = null }) { Text("انصراف") } },
        )
    }
}

private data class TimelineModel(val entry: HistoryEntry, val monthHeader: String?, val isLast: Boolean)

private fun HistoryEntry.key(): String = when (this) {
    is HistoryEntry.Fuel -> "f${entry.id}"
    is HistoryEntry.Expense -> "e${record.id}"
}

private fun viewReceipt(context: android.content.Context, receipt: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse(receipt), "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }.onFailure {
        Toast.makeText(context, "هیچ برنامه‌ای این رسید را باز نمی‌کند", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun TimelineRow(icon: ImageVector, tint: Color, isLast: Boolean, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp)) }
            }
            if (!isLast) Box(Modifier.width(2.dp).weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        }
        Card(
            onClick = onClick,
            modifier = Modifier.weight(1f).padding(start = 10.dp, bottom = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

@Composable
private fun FuelHistoryItem(f: FuelEntry, v: Vehicle?, expanded: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, isLast: Boolean) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val title = f.stationName ?: f.fuelLabel.ifBlank { if (f.kind == FuelKind.ELECTRIC) "شارژ" else "سوخت" }
    val odometer = v?.let { VehicleValueFormatter.formatDistance(f.odometer, it.distanceUnit, locale) } ?: f.odometer.value.toString()
    val symbol = v?.let { distanceSymbol(it.distanceUnit) } ?: "m"
    val icon = if (f.kind == FuelKind.ELECTRIC) Icons.Outlined.Bolt else Icons.Outlined.LocalGasStation
    TimelineRow(icon = icon, tint = MaterialTheme.colorScheme.primary, isLast = isLast, onClick = onToggle) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(isolateLtr("$odometer $symbol"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(isolateLtr(Jalali.formatPretty(f.date)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            val volume = f.volume
            if (volume != null) Text("حجم: ${v?.let { VehicleValueFormatter.formatVolume(volume, it.volumeUnit, locale) } ?: volume.value.toString()} ${v?.let { volumeSymbol(it.volumeUnit) } ?: ""}", style = MaterialTheme.typography.bodySmall)
            val energy = f.energy
            if (energy != null) Text("انرژی: ${v?.let { VehicleValueFormatter.formatEnergy(energy, it.energyUnit, locale) } ?: energy.value.toString()} ${v?.let { energySymbol(it.energyUnit) } ?: ""}", style = MaterialTheme.typography.bodySmall)
            f.unitPrice?.let { Text("قیمت واحد: ${VehicleValueFormatter.formatUnitPrice(it, locale)}", style = MaterialTheme.typography.bodySmall) }
            Text("هزینه: ${f.totalCost.currency} ${VehicleValueFormatter.formatMoney(f.totalCost, locale)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConfigPill(f.fuelLabel.ifBlank { if (f.kind == FuelKind.ELECTRIC) "شارژ" else "سوخت" })
                if (f.fullTank) ConfigPill(if (f.kind == FuelKind.ELECTRIC) "شارژ کامل" else "باک کامل")
                if (f.missedPreviousFillUp) ConfigPill("سوخت‌گیری از دست‌رفته")
            }
            f.notes?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                f.receiptFileName?.let { receipt -> TextButton(onClick = { viewReceipt(context, receipt) }) { Icon(Icons.Outlined.Receipt, contentDescription = null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("رسید") } }
                TextButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "ویرایش", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ویرایش") }
                TextButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "حذف", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(4.dp)); Text("حذف", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ExpenseHistoryItem(r: ExpenseRecord, typeById: Map<Long, RecordType>, v: Vehicle?, expanded: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, isLast: Boolean) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val names = r.lineItems.map { typeById[it.typeId]?.name ?: "سرویس" }
    val title = if (names.isEmpty()) categoryLabel(r.category) else names.joinToString(", ")
    val odometer = v?.let { VehicleValueFormatter.formatDistance(r.odometer, it.distanceUnit, locale) } ?: r.odometer.value.toString()
    val symbol = v?.let { distanceSymbol(it.distanceUnit) } ?: "m"
    val category = r.category
    TimelineRow(icon = categoryIcon(category), tint = MaterialTheme.colorScheme.primary, isLast = isLast, onClick = onToggle) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(isolateLtr("$odometer $symbol"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(isolateLtr(Jalali.formatPretty(r.date)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            r.lineItems.forEach { li ->
                Text("${typeById[li.typeId]?.name ?: "سرویس"}: ${li.cost.currency} ${VehicleValueFormatter.formatMoney(li.cost, locale)}", style = MaterialTheme.typography.bodySmall)
            }
            Text("جمع: ${r.totalCost.currency} ${VehicleValueFormatter.formatMoney(r.totalCost, locale)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConfigPill(categoryLabel(category))
                ConfigPill(if (r.performedBy == PerformedBy.SHOP) "تعمیرگاه" else "خودم")
            }
            r.shopName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            r.warrantyUntil?.let { Text("گارانتی تا ${Jalali.format(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            r.notes?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                r.receiptFileName?.let { receipt -> TextButton(onClick = { viewReceipt(context, receipt) }) { Icon(Icons.Outlined.Receipt, contentDescription = null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("رسید") } }
                TextButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "ویرایش", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ویرایش") }
                TextButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "حذف", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(4.dp)); Text("حذف", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
internal fun RecentFuelRow(f: FuelEntry, v: Vehicle) {
    val locale = Locale.getDefault()
    val title = f.stationName ?: f.fuelLabel.ifBlank { if (f.kind == FuelKind.ELECTRIC) "شارژ" else "سوخت" }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = if (f.kind == FuelKind.ELECTRIC) Icons.Outlined.Bolt else Icons.Outlined.LocalGasStation, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(isolateLtr("${VehicleValueFormatter.formatDistance(f.odometer, v.distanceUnit, locale)} ${distanceSymbol(v.distanceUnit)}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(isolateLtr(Jalali.formatPretty(f.date)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("${f.totalCost.currency} ${VehicleValueFormatter.formatMoney(f.totalCost, locale)}", fontWeight = FontWeight.SemiBold)
        }
    }
}
