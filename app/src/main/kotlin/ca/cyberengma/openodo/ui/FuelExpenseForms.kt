// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.money.CurrencyMinorDigits
import ca.cyberengma.openodo.core.units.*
import ca.cyberengma.openodo.core.validation.ValidationResult
import ca.cyberengma.openodo.core.validation.Validators
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun FuelForm(v: Vehicle, vm: AppViewModel, save: (FuelEntry) -> Unit, cancel: () -> Unit, modifier: Modifier, initial: FuelEntry? = null) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val existingFuels = vm.fuelEntries(v.id).collectAsState(initial = emptyList()).value
    val stationSuggestions = remember(existingFuels) { existingFuels.mapNotNull { it.stationName?.trim() }.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() } }
    val labelSuggestions = remember(existingFuels) { existingFuels.map { it.fuelLabel.trim() }.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() } }
    var kind by remember(initial) { mutableStateOf(initial?.kind ?: if (v.fuelType == FuelType.ELECTRIC) FuelKind.ELECTRIC else FuelKind.LIQUID) }
    var date by remember(initial) { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var amount by remember(initial, v.volumeUnit, v.energyUnit) { mutableStateOf(if (initial?.kind == FuelKind.ELECTRIC) initial.energy?.let { VehicleValueFormatter.formatEnergyInput(it, v.energyUnit) } ?: "" else initial?.volume?.let { VehicleValueFormatter.formatVolumeInput(it, v.volumeUnit) } ?: "") }
    var unitPrice by remember(initial) { mutableStateOf(initial?.unitPrice?.let { VehicleValueFormatter.formatUnitPriceInput(it) } ?: "") }
    var cost by remember(initial) { mutableStateOf(initial?.totalCost?.let { VehicleValueFormatter.formatMoneyInput(it) } ?: "") }
    var priceIsSource by remember { mutableStateOf(true) }
    var odo by remember(initial, v.distanceUnit) { mutableStateOf(initial?.odometer?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") }
    var label by remember(initial) { mutableStateOf(initial?.fuelLabel ?: "") }
    var station by remember(initial) { mutableStateOf(initial?.stationName ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var full by remember(initial) { mutableStateOf(initial?.fullTank ?: true) }
    var missed by remember(initial) { mutableStateOf(initial?.missedPreviousFillUp ?: false) }
    var receipt by remember(initial) { mutableStateOf(initial?.receiptFileName) }
    var error by remember { mutableStateOf<String?>(null) }
    val initialAmount = if (initial?.kind == FuelKind.ELECTRIC) initial.energy?.let { VehicleValueFormatter.formatEnergyInput(it, v.energyUnit) } ?: "" else initial?.volume?.let { VehicleValueFormatter.formatVolumeInput(it, v.volumeUnit) } ?: ""
    val dirty = kind != (initial?.kind ?: FuelKind.LIQUID) || date != (initial?.date ?: LocalDate.now()) || amount != initialAmount || unitPrice != (initial?.unitPrice?.let { VehicleValueFormatter.formatUnitPriceInput(it) } ?: "") || cost != (initial?.totalCost?.let { VehicleValueFormatter.formatMoneyInput(it) } ?: "") || odo != (initial?.odometer?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") || label != (initial?.fuelLabel ?: "") || station != (initial?.stationName ?: "") || notes != (initial?.notes ?: "") || full != (initial?.fullTank ?: true) || missed != (initial?.missedPreviousFillUp ?: false) || receipt != initial?.receiptFileName
    fun recomputeDerived() {
        val amountDecimal = VehicleValueFormatter.parseDecimal(amount, locale) ?: return
        if (priceIsSource) {
            val priceDecimal = unitPrice.takeIf { it.isNotBlank() }?.let { VehicleValueFormatter.parseDecimal(it, locale) } ?: return
            if (priceDecimal.signum() == 0) return
            val digits = CurrencyMinorDigits.of(v.currency)
            cost = VehicleValueFormatter.formatDecimal(amountDecimal.multiply(priceDecimal), digits, digits)
        } else {
            val totalDecimal = cost.takeIf { it.isNotBlank() }?.let { VehicleValueFormatter.parseDecimal(it, locale) } ?: return
            if (amountDecimal.signum() == 0) return
            unitPrice = VehicleValueFormatter.formatDecimal(totalDecimal.divide(amountDecimal, 12, java.math.RoundingMode.HALF_EVEN), 3)
        }
    }
    val requestCancel = rememberDiscardRequest(dirty, cancel)
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            receipt = uri.toString()
        }
    }
    val doSave: () -> Unit = {
        val parsedOdometer = VehicleValueFormatter.parseDistance(odo, v.distanceUnit, locale)
        val parsedMoney = VehicleValueFormatter.parseMoney(cost, v.currency, locale)
        val parsedVolume = if (kind == FuelKind.LIQUID) VehicleValueFormatter.parseVolume(amount, v.volumeUnit, locale) else null
        val parsedEnergy = if (kind == FuelKind.ELECTRIC) VehicleValueFormatter.parseEnergy(amount, v.energyUnit, locale) else null
        val candidate = if (parsedOdometer != null && parsedMoney != null && (parsedVolume != null || parsedEnergy != null)) FuelEntry(id = initial?.id ?: 0, vehicleId = v.id, date = date, odometer = parsedOdometer, kind = kind, volume = parsedVolume, energy = parsedEnergy, unitPrice = unitPrice.takeIf { it.isNotBlank() }?.let { VehicleValueFormatter.parseUnitPrice(it, v.currency, locale) }, totalCost = parsedMoney, fuelLabel = label.ifBlank { if (kind == FuelKind.LIQUID) "سوخت" else "شارژ" }, fullTank = full, missedPreviousFillUp = missed, stationName = station.ifBlank { null }, receiptFileName = receipt, notes = notes.ifBlank { null }, createdAt = initial?.createdAt ?: System.currentTimeMillis(), updatedAt = System.currentTimeMillis()) else null
        when (val validation = candidate?.let { Validators.fuelEntry(it, Clock.systemDefaultZone()) }) {
            null -> error = "تاریخ، مسافت، مقدار، هزینه و در صورت نیاز قیمت واحد را درست وارد کنید"
            is ValidationResult.Error -> error = validationErrorText(validation)
            else -> save(candidate)
        }
    }

    Column(modifier.fillMaxSize()) {
        FormTopBar(if (initial == null) "افزودن سوخت" else "ویرایش سوخت", onClose = requestCancel, onSave = doSave)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (v.fuelType == FuelType.HYBRID) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(kind == FuelKind.LIQUID, { kind = FuelKind.LIQUID }, label = { Text("سوخت مایع") }, leadingIcon = { Icon(Icons.Outlined.LocalGasStation, null, Modifier.size(16.dp)) }, modifier = Modifier.weight(1f))
                        FilterChip(kind == FuelKind.ELECTRIC, { kind = FuelKind.ELECTRIC }, label = { Text("شارژ برقی") }, leadingIcon = { Icon(Icons.Outlined.Bolt, null, Modifier.size(16.dp)) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            item {
                SectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DateField(date, "تاریخ", { selected -> if (selected != null) date = selected }, Modifier.weight(1f))
                    }
                    TextField(odo, { odo = it }, Modifier.fillMaxWidth(), label = { Text("کیلومترشمار (${distanceLabel(v.distanceUnit)})") }, placeholder = { Text("مثال: ۱۲۵۰۰۰") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            }
            item {
                SectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextField(amount, { amount = it; recomputeDerived() }, Modifier.weight(1f), label = { Text(if (kind == FuelKind.LIQUID) "حجم (${volumeLabel(v.volumeUnit)})" else "انرژی (${energyLabel(v.energyUnit)})") }, placeholder = { Text(if (kind == FuelKind.LIQUID) "مثال: ۴۵.۵" else "مثال: ۳۲.۵") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        TextField(unitPrice, { unitPrice = it; priceIsSource = true; recomputeDerived() }, Modifier.weight(1f), label = { Text("قیمت واحد") }, placeholder = { Text("مثال: ۳۵۰۰") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                    TextField(cost, { cost = it; priceIsSource = false; recomputeDerived() }, Modifier.fillMaxWidth(), label = { Text("هزینه کل (${v.currency})") }, placeholder = { Text("مثال: ۲٬۵۰۰٬۰۰۰") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Text("مقدار و یکی از قیمت واحد یا هزینه کل را وارد کنید — دیگری خودکار پر می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(Modifier.toggleable(value = full, role = Role.Checkbox, onValueChange = { full = it }), verticalAlignment = Alignment.CenterVertically) { Checkbox(full, null); Text(if (kind == FuelKind.LIQUID) "باک کامل" else "شارژ کامل") }
                        Row(Modifier.toggleable(value = missed, role = Role.Checkbox, onValueChange = { missed = it }), verticalAlignment = Alignment.CenterVertically) { Checkbox(missed, null); Text("سوخت‌گیری از دست‌رفته") }
                    }
                }
            }
            item {
                SectionCard {
                    SuggestionField(station, "پمپ بنزین", stationSuggestions, "مثال: پمپ بنزین مرکزی") { station = it }
                    SuggestionField(label, "گرید سوخت (اختیاری)", labelSuggestions, "مثال: بنزین سوپر") { label = it }
                    TextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("یادداشت (اختیاری)") }, placeholder = { Text("مثال: تعویض روغن موتور") }, minLines = 2)
                    TextButton(onClick = { receiptPicker.launch(arrayOf("image/*", "application/pdf")) }) {
                        Icon(if (receipt == null) Icons.Outlined.AttachFile else Icons.Filled.CheckCircle, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receipt == null) "پیوست رسید" else "رسید پیوست شد")
                    }
                }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        }
    }
}

@Composable
internal fun ExpenseForm(v: Vehicle, vm: AppViewModel, save: (ExpenseRecord) -> Unit, cancel: () -> Unit, modifier: Modifier, initial: ExpenseRecord? = null) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    var date by remember(initial) { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var odo by remember(initial, v.distanceUnit) { mutableStateOf(initial?.odometer?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") }
    val types = vm.recordTypes().collectAsState(initial = emptyList()).value
    var category by remember(initial) { mutableStateOf(initial?.category ?: RecordCategory.SERVICE) }
    var lineCosts by remember(initial) { mutableStateOf<Map<Long, String>>(initial?.lineItems?.associate { it.typeId to VehicleValueFormatter.formatMoneyInput(it.cost) } ?: emptyMap()) }
    var performedBy by remember(initial) { mutableStateOf(initial?.performedBy ?: PerformedBy.SELF) }
    var shop by remember(initial) { mutableStateOf(initial?.shopName ?: "") }
    var warranty by remember(initial) { mutableStateOf(initial?.warrantyUntil) }
    var receipt by remember(initial) { mutableStateOf(initial?.receiptFileName) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val categoryTypes = remember(types, category) { types.filter { it.category == category } }
    val dirty = date != (initial?.date ?: LocalDate.now()) || description != (initial?.description ?: "") || odo != (initial?.odometer?.let { VehicleValueFormatter.formatDistanceInput(it, v.distanceUnit) } ?: "") || category != (initial?.category ?: RecordCategory.SERVICE) || lineCosts != (initial?.lineItems?.associate { it.typeId to VehicleValueFormatter.formatMoneyInput(it.cost) } ?: emptyMap<Long, String>()) || performedBy != (initial?.performedBy ?: PerformedBy.SELF) || shop != (initial?.shopName ?: "") || warranty != initial?.warrantyUntil || receipt != initial?.receiptFileName || notes != (initial?.notes ?: "")
    val requestCancel = rememberDiscardRequest(dirty, cancel)
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            receipt = uri.toString()
        }
    }
    val doSave: () -> Unit = {
        val parsedOdometer = VehicleValueFormatter.parseDistance(odo, v.distanceUnit, locale)
        val lineItems = lineCosts.mapNotNull { (typeId, costText) ->
            VehicleValueFormatter.parseMoney(costText, v.currency, locale)?.let { ExpenseLineItem(typeId, it) }
        }
        val candidate = if (lineItems.isNotEmpty() && parsedOdometer != null) ExpenseRecord(id = initial?.id ?: 0, vehicleId = v.id, category = category, date = date, odometer = parsedOdometer, description = description.ifBlank { null }, performedBy = performedBy, shopName = shop.ifBlank { null }, warrantyUntil = warranty, receiptFileName = receipt, notes = notes.ifBlank { null }, lineItems = lineItems, createdAt = initial?.createdAt ?: System.currentTimeMillis(), updatedAt = System.currentTimeMillis()) else null
        when (val validation = candidate?.let(Validators::expenseRecord)) {
            null -> error = "حداقل یک سرویس انتخاب کنید و هزینه، کیلومتر و تاریخ را وارد کنید"
            is ValidationResult.Error -> error = validationErrorText(validation)
            else -> save(candidate)
        }
    }

    Column(modifier.fillMaxSize()) {
        FormTopBar(if (initial == null) "افزودن هزینه" else "ویرایش هزینه", onClose = requestCancel, onSave = doSave)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text("دسته‌بندی", style = MaterialTheme.typography.titleSmall) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecordCategory.entries.forEach { c ->
                        FilterChip(category == c, { category = c; lineCosts = emptyMap() }, leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(16.dp)) }, label = { Text(categoryLabel(c)) })
                    }
                }
            }
            item { Text("سرویس‌ها", style = MaterialTheme.typography.titleSmall) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryTypes.forEach { t ->
                        val selected = t.id in lineCosts
                        FilterChip(
                            selected = selected,
                            onClick = {
                                lineCosts = if (selected) lineCosts - t.id else lineCosts + (t.id to "")
                            },
                            label = { Text(t.name) },
                        )
                    }
                }
            }
            if (lineCosts.isNotEmpty()) {
                item { Text("هزینه هر سرویس", style = MaterialTheme.typography.titleSmall) }
                items(lineCosts.keys.toList(), key = { "line-$it" }) { typeId ->
                    val name = types.firstOrNull { it.id == typeId }?.name ?: "سرویس"
                    TextField(
                        value = lineCosts[typeId] ?: "",
                        onValueChange = { text -> lineCosts = lineCosts + (typeId to text) },
                        Modifier.fillMaxWidth(),
                        label = { Text("$name (${v.currency})") },
                        placeholder = { Text("مثال: ۲٬۵۰۰٬۰۰۰") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                }
            }
            item { DateField(date, "تاریخ", { selected -> if (selected != null) date = selected }) }
            item { TextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("توضیحات (اختیاری)") }, placeholder = { Text("مثال: تعویض روغن موتور") }, minLines = 2) }
            item { TextField(odo, { odo = it }, Modifier.fillMaxWidth(), label = { Text("کیلومترشمار (${distanceLabel(v.distanceUnit)})") }, placeholder = { Text("مثال: ۱۲۵۰۰۰") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) }
            item { Text("انجام‌دهنده", style = MaterialTheme.typography.titleSmall) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(performedBy == PerformedBy.SELF, { performedBy = PerformedBy.SELF }, label = { Text("خودم") })
                    FilterChip(performedBy == PerformedBy.SHOP, { performedBy = PerformedBy.SHOP }, label = { Text("تعمیرگاه") })
                }
            }
            if (performedBy == PerformedBy.SHOP) item { TextField(shop, { shop = it }, Modifier.fillMaxWidth(), label = { Text("نام تعمیرگاه / مکانیک") }, placeholder = { Text("مثال: تعمیرگاه مرکزی") }, singleLine = true) }
            item { DateField(warranty, "گارانتی تا (اختیاری)", { warranty = it }, allowClear = true) }
            item { TextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("یادداشت (اختیاری)") }, placeholder = { Text("مثال: تعویض روغن موتور") }, minLines = 2) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { receiptPicker.launch(arrayOf("image/*", "application/pdf")) }) {
                        Icon(if (receipt == null) Icons.Outlined.AttachFile else Icons.Filled.CheckCircle, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receipt == null) "پیوست رسید" else "جایگزینی رسید")
                    }
                    if (receipt != null) TextButton(onClick = { receipt = null }) { Text("حذف") }
                }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        }
    }
}
