// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.portability.ImportResult
import ca.cyberengma.openodo.core.units.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PortabilityScreen(vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("هنوز عملیات انتقال داده انجام نشده") }
    var preview by remember { mutableStateOf<ImportResult?>(null) }

    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.backupJson().toByteArray()) }; message = "پشتیبان JSON ساخته شد" }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            message = if (text == null) "خواندن پشتیبان ممکن نشد" else if (vm.restoreJson(text).isSuccess) "پشتیبان بازیابی شد" else "بازیابی پشتیبان ناموفق"
        }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportFuelCsv().toByteArray()) }; message = "CSV سوخت صادر شد" }
    }
    val expensesCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportExpenseCsv().toByteArray()) }; message = "CSV هزینه صادر شد" }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val parsed = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("cannot open CSV")
                    val text = decodeCsv(bytes)
                    val isDrivvo = text.lineSequence().any { it.trim().trim('"').startsWith("#Refueling", ignoreCase = true) }
                    if (isDrivvo) vm.importDrivvo(text) else vm.importFuelio(text)
                }
            }
            parsed.onSuccess { p ->
                if (p.domain.vehicles.size != 1) {
                    preview = null
                    message = "فایل CSV خودرو معتبر ندارد یا قالب آن پشتیبانی نمی‌شود. فرمت‌های پشتیبانی‌شده: Drivvo یا Fuelio."
                } else {
                    preview = p
                    message = "قبل از اعمال، واردات را بررسی کنید"
                }
            }.onFailure {
                preview = null
                message = "فایل CSV خوانده نشد یا خراب است. فایل Drivvo یا Fuelio (با جداکننده , یا ;) را بررسی کنید"
            }
        }
    }

    ScreenHeader("انتقال داده", modifier, eyebrow = "داده آفلاین") {
        LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("داده‌هایتان را قابل انتقال و محلی نگه دارید.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Button(onClick = { json.launch("openodo-backup.json") }, Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Save, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("پشتیبان JSON") } }
            item { OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/json")) }, Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Upload, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("بازیابی JSON") } }
            item { OutlinedButton(onClick = { csv.launch("openodo-fuel.csv") }, Modifier.fillMaxWidth()) { Text("خروجی CSV سوخت") } }
            item { OutlinedButton(onClick = { expensesCsv.launch("openodo-expenses.csv") }, Modifier.fillMaxWidth()) { Text("خروجی CSV هزینه") } }
            item { OutlinedButton(onClick = { importer.launch(arrayOf("text/csv", "text/plain", "text/comma-separated-values")) }, Modifier.fillMaxWidth()) { Text("وارد کردن CSV درایوو / فیولیو") } }
            item { Text("فرمت‌های پشتیبانی‌شده: Drivvo (#Vehicle، #Refueling، #Expense، #Service) و Fuelio (## Vehicle، ## Log) با جداکننده , یا ;. خروجی CSV خود برنامه فقط برای مشاهده و صفحه‌گسترده است؛ بازگردانی کامل با پشتیبان JSON انجام می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            preview?.let { p ->
                item {
                    val fuelCount = faDigits(p.domain.fuelEntries.size.toLong())
                    val expenseCount = faDigits(p.domain.expenseRecords.size.toLong())
                    val warnCount = faDigits(p.report.count { it.level.toString().contains("WARN") }.toLong())
                    val skipCount = faDigits(p.report.count { it.level.toString().contains("SKIP") }.toLong())
                    ChartCard("پیش‌نمایش واردات", "$fuelCount سوخت • $expenseCount هزینه • $warnCount هشدار • $skipCount ردشده")
                }
                if (p.domain.recordTypes.isNotEmpty()) {
                    item {
                        Text("اتصال نوع هزینه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("قبل از اعمال، محل نمایش هر نوع درایوو را مشخص کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(p.domain.recordTypes, key = { "import-type-${it.id}" }) { type ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(type.name, fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RecordCategory.entries.forEach { category ->
                                        FilterChip(
                                            selected = type.category == category,
                                            onClick = {
                                                preview = p.copy(
                                                    domain = p.domain.copy(
                                                        recordTypes = p.domain.recordTypes.map { candidate ->
                                                            if (candidate.id == type.id) candidate.copy(category = category) else candidate
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text(categoryLabel(category)) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (p.report.isNotEmpty()) item { ChartCard("جزئیات گزارش", p.report.take(8).joinToString("\n") { "سطر ${faDigits(it.row.toLong())}: ${importCodeText(it.code)}" }) }
                item { Button(onClick = {
                    scope.launch {
                        if (vm.applyImport(p).isSuccess) {
                            preview = null
                            message = "واردات اعمال شد"
                        } else {
                            message = "اعمال واردات ممکن نشد"
                        }
                    }
                }, Modifier.fillMaxWidth()) { Text("اعمال واردات") } }
            }
            item { Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

internal fun decodeCsv(bytes: ByteArray): String = when {
    bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
        String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
        String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
        String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    else -> String(bytes, Charsets.UTF_8)
}
