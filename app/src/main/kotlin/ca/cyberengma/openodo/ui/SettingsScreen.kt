// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.model.*

// ---------- Settings / Stats / Portability ----------

@Composable
internal fun SettingsScreen(
    state: ShellState,
    vm: AppViewModel,
    modifier: Modifier,
    onVehicles: () -> Unit,
    onData: () -> Unit,
    onTypes: () -> Unit,
    onGuide: () -> Unit,
) {
    val themeMode by vm.themeMode.collectAsState()
    var showAbout by remember { mutableStateOf(false) }
    val lastBackupAt by vm.lastBackupAt.collectAsState()
    val backupDismissedAt by vm.backupReminderDismissedAt.collectAsState()
    var hasRecordData by remember { mutableStateOf(false) }
    LaunchedEffect(state.vehicles.size) { hasRecordData = vm.hasRecordData() }
    val showBackupReminder = shouldShowBackupReminder(lastBackupAt, backupDismissedAt, System.currentTimeMillis(), hasRecordData)
    ScreenHeader("تنظیمات", modifier) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showBackupReminder) item(key = "settings-backup-reminder") { BackupReminderCard(onBackup = onData, onDismiss = { vm.dismissBackupReminder() }) }
            item(key = "settings-active-vehicle") { SettingsRow("خودروی فعال", state.vehicles.firstOrNull { it.id == state.activeVehicleId }?.name ?: "بدون خودرو", onVehicles) }
            item(key = "settings-vehicles") { SettingsRow("خودروها", "مدیریت گاراژ و واحدها", onVehicles) }
            item(key = "settings-guide") { SettingsRow("راهنمای استفاده", "آموزش گام‌به‌گام همهٔ بخش‌ها", onGuide) }
            item(key = "settings-appearance") {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ظاهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("تم را انتخاب کنید یا از تنظیم دستگاه پیروی کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { vm.setThemeMode(mode) },
                                    label = { Text(when (mode) { ThemeMode.SYSTEM -> "سیستم"; ThemeMode.LIGHT -> "روشن"; ThemeMode.DARK -> "تاریک" }) },
                                )
                            }
                        }
                    }
                }
            }
            item(key = "settings-types") { SettingsRow("انواع سرویس", "مدیریت انواع سرویس، تعمیر، ارتقا و سایر", onTypes) }
            item(key = "settings-data") { SettingsRow("پشتیبان و انتقال داده", "JSON • CSV • درایوو • فیولیو", onData) }
            item(key = "settings-privacy") { SettingsRow("حریم خصوصی و دربارهٔ برنامه", "کاملاً آفلاین • بدون ردیابی • مجوز GPLv3", { showAbout = true }) }
        }
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            icon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("حریم خصوصی و دربارهٔ برنامه") },
            text = {
                Text(
                    "خودرویار کاملاً آفلاین است؛ هیچ حساب، تبلیغات، ردیاب یا همگام‌سازی ابری ندارد و همهٔ داده‌ها فقط روی همین دستگاه ذخیره می‌شوند.\n\n" +
                        "این برنامه نسخه‌ای فارسی و بازطراحی‌شده از پروژهٔ متن‌باز OpenOdo است و تحت مجوز GNU GPLv3 منتشر می‌شود. حق نسخه‌برداری و مجوز متعلق به سازندگان OpenOdo است.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("بستن") } },
        )
    }
}

@Composable
internal fun RecordTypesScreen(vm: AppViewModel, modifier: Modifier) {
    val types = vm.recordTypes().collectAsState(initial = emptyList()).value
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(RecordCategory.SERVICE) }
    ScreenHeader(
        "انواع سرویس",
        modifier,
        info = SectionInfo(
            "انواع سرویس",
            "انواع سرویس، تعمیر، ارتقا و سایر را این‌جا مدیریت کنید. این نوع‌ها در فرم هزینه و یادآورها انتخاب می‌شوند. می‌توانید نوع جدید با دستهٔ دلخواه بسازید.",
        ),
        actions = {
            TextButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "افزودن نوع"); Spacer(Modifier.width(4.dp)); Text("افزودن") }
        },
    ) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (adding) {
                item(key = "record-type-add-form") {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField(
                                name,
                                { name = it },
                                Modifier.fillMaxWidth(),
                                label = { Text("نام نوع") },
                                placeholder = { Text("مثال: تعویض روغن موتور") },
                                singleLine = true,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RecordCategory.entries.forEach { c -> FilterChip(category == c, { category = c }, leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(16.dp)) }, label = { Text(categoryLabel(c)) }) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { adding = false; name = "" }, Modifier.weight(1f)) { Text("انصراف") }
                                Button(onClick = { if (name.isNotBlank()) { vm.saveRecordType(RecordType(category = category, name = name.trim(), isDefault = false)); adding = false; name = "" } }, Modifier.weight(1f), enabled = name.isNotBlank()) { Text("ذخیره") }
                            }
                        }
                    }
                }
            }
            RecordCategory.entries.forEach { c ->
                val inCategory = types.filter { it.category == c }
                if (inCategory.isNotEmpty()) {
                    item(key = "record-type-header-${c.name}") { Text(categoryLabel(c), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(inCategory, key = { "record-type-${it.id}" }) { t ->
                        Card(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) { Text(t.name, Modifier.padding(14.dp)) }
                    }
                }
            }
        }
    }
}
