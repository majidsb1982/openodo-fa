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
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.portability.ImportResult
import ca.cyberengma.openodo.core.portability.importer.OpenOdoCsvImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val csvFormatsHint: String = "فرمت‌های پشتیبانی‌شده: " +
    "${isolateLtr("Drivvo (#Vehicle, #Refueling, #Expense, #Service)")}، " +
    "${isolateLtr("Fuelio (## Vehicle, ## Log)")} و خروجی CSV خود خودرویار (سوخت و هزینه) با جداکنندهٔ , یا ;. " +
    "وارد کردن CSV خودرویار در خودروی فعال انجام می‌شود و ردیف‌های تکراری را رد می‌کند. بازگردانی کامل با پشتیبان JSON انجام می‌شود."

@Composable
internal fun PortabilityScreen(vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("هنوز عملیات انتقال داده انجام نشده") }
    var preview by remember { mutableStateOf<ImportResult?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun runExclusive(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }

    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runExclusive {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.backupJson().toByteArray()) } }.isSuccess
            }
            if (ok) vm.markBackupDone()
            message = if (ok) "پشتیبان JSON ساخته شد" else "ذخیرهٔ پشتیبان ممکن نشد"
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runExclusive {
            val result = withContext(Dispatchers.IO) {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (text == null) null else vm.restoreJson(text).isSuccess
            }
            message = when (result) {
                null -> "خواندن پشتیبان ممکن نشد"
                true -> "پشتیبان بازیابی شد"
                false -> "بازیابی پشتیبان ناموفق"
            }
        }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runExclusive {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportFuelCsv().toByteArray()) } }.isSuccess
            }
            message = if (ok) "CSV سوخت صادر شد" else "ذخیرهٔ CSV ممکن نشد"
        }
    }
    val expensesCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runExclusive {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportExpenseCsv().toByteArray()) } }.isSuccess
            }
            message = if (ok) "CSV هزینه صادر شد" else "ذخیرهٔ CSV ممکن نشد"
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runExclusive {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("cannot open CSV")
                    decodeCsv(bytes)
                }
            }.getOrNull()
            if (text == null) {
                preview = null
                message = "فایل CSV خوانده نشد یا خراب است"
                return@runExclusive
            }
            if (OpenOdoCsvImporter.detect(text) != OpenOdoCsvImporter.Kind.UNKNOWN) {
                vm.importOwnCsv(text).onSuccess { summary ->
                    preview = null
                    val label = if (summary.kind == OpenOdoCsvImporter.Kind.FUEL) "سوخت" else "هزینه"
                    val parts = buildList {
                        add("${faDigits(summary.imported.toLong())} ردیف $label وارد شد")
                        if (summary.duplicates > 0) add("${faDigits(summary.duplicates.toLong())} تکراری رد شد")
                        if (summary.skipped > 0) add("${faDigits(summary.skipped.toLong())} نامعتبر رد شد")
                    }
                    message = parts.joinToString(" • ")
                }.onFailure {
                    preview = null
                    message = "وارد کردن CSV خودرویار ممکن نشد. خودروی فعال را بررسی کنید"
                }
                return@runExclusive
            }
            val parsed = runCatching {
                withContext(Dispatchers.IO) {
                    val isDrivvo = text.lineSequence().any { it.trim().trim('"').startsWith("#Refueling", ignoreCase = true) }
                    if (isDrivvo) vm.importDrivvo(text) else vm.importFuelio(text)
                }
            }
            parsed.onSuccess { p ->
                if (p.domain.vehicles.size != 1) {
                    preview = null
                    message = "فایل CSV خودرو معتبر ندارد یا قالب آن پشتیبانی نمی‌شود. فرمت‌های پشتیبانی‌شده: Drivvo، Fuelio یا خروجی CSV خودرویار."
                } else {
                    preview = p
                    message = "قبل از اعمال، واردات را بررسی کنید"
                }
            }.onFailure {
                preview = null
                message = "فایل CSV خوانده نشد یا خراب است. فایل Drivvo، Fuelio یا خروجی CSV خودرویار (با جداکننده , یا ;) را بررسی کنید"
            }
        }
    }

    ScreenHeader(
        "انتقال داده",
        modifier,
        eyebrow = "داده آفلاین",
        info = SectionInfo(
            "انتقال داده",
            "از این بخش پشتیبان کامل JSON بگیرید و در صورت نیاز بازیابی کنید. خروجی CSV برای مشاهده در صفحه‌گسترده است. وارد کردن CSV از Drivvo یا Fuelio خودرو را به‌صورت جداگانه اضافه می‌کند و پیش‌نمایش نشان می‌دهد. خروجی CSV خود خودرویار (سوخت و هزینه) در خودروی فعال وارد می‌شود و ردیف‌های تکراری و نامعتبر را رد می‌کند.",
        ),
    ) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "portability-intro") { Text("داده‌هایتان را قابل انتقال و محلی نگه دارید.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item(key = "portability-backup") { Button(onClick = { json.launch("openodo-backup.json") }, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.Save, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("پشتیبان JSON") } }
            item(key = "portability-restore") { OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/json")) }, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.Upload, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("بازیابی JSON") } }
            item(key = "portability-fuel-csv") { OutlinedButton(onClick = { csv.launch("openodo-fuel.csv") }, Modifier.fillMaxWidth(), enabled = !busy) { Text("خروجی CSV سوخت") } }
            item(key = "portability-expense-csv") { OutlinedButton(onClick = { expensesCsv.launch("openodo-expenses.csv") }, Modifier.fillMaxWidth(), enabled = !busy) { Text("خروجی CSV هزینه") } }
            item(key = "portability-import") { OutlinedButton(onClick = { importer.launch(arrayOf("text/csv", "text/plain", "text/comma-separated-values")) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("وارد کردن CSV (خودرویار / درایوو / فیولیو)") } }
            item(key = "portability-formats") {
                Text(
                    csvFormatsHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            preview?.let { p ->
                item(key = "portability-preview-summary") {
                    val fuelCount = faDigits(p.domain.fuelEntries.size.toLong())
                    val expenseCount = faDigits(p.domain.expenseRecords.size.toLong())
                    val warnCount = faDigits(p.report.count { it.level.toString().contains("WARN") }.toLong())
                    val skipCount = faDigits(p.report.count { it.level.toString().contains("SKIP") }.toLong())
                    ChartCard("پیش‌نمایش واردات", "$fuelCount سوخت • $expenseCount هزینه • $warnCount هشدار • $skipCount ردشده")
                }
                if (p.domain.recordTypes.isNotEmpty()) {
                    item(key = "portability-type-map-header") {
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
                if (p.report.isNotEmpty()) item(key = "portability-report") { ChartCard("جزئیات گزارش", p.report.take(8).joinToString("\n") { "سطر ${faDigits(it.row.toLong())}: ${importCodeText(it.code)}" }) }
                item(key = "portability-apply") {
                    Button(onClick = {
                        runExclusive {
                            val applied = withContext(Dispatchers.IO) { vm.applyImport(p).isSuccess }
                            if (applied) {
                                preview = null
                                message = "واردات اعمال شد"
                            } else {
                                message = "اعمال واردات ممکن نشد"
                            }
                        }
                    }, Modifier.fillMaxWidth(), enabled = !busy) { Text("اعمال واردات") }
                }
            }
            item(key = "portability-message") { Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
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
