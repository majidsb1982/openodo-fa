// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import ca.cyberengma.openodo.core.fuel.Economy
import ca.cyberengma.openodo.core.fuel.FuelStats
import ca.cyberengma.openodo.core.fuel.FuelStatsResult
import ca.cyberengma.openodo.core.history.ServiceHistoryBuilder
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.units.*
import ca.cyberengma.openodo.ui.pdf.ServiceHistoryPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class StatisticsSnapshot(
    val perDistanceTitle: String,
    val totalCostText: String,
    val totalPerDay: String,
    val totalPerDistance: String,
    val fuelCostText: String,
    val fuelPerDay: String,
    val fuelPerDistance: String,
    val expenseCostText: String,
    val expensePerDay: String,
    val expensePerDistance: String,
    val totalVolumeMl: Long?,
    val averageFillMl: Long?,
    val drivenMetres: Long,
    val kmPerLitre: String?,
    val categoryLines: List<Pair<RecordCategory, String>>,
    val monthlyCosts: List<MonthlyCost>,
    val breakdown: List<CostShare>,
)

@Composable
internal fun StatisticsScreen(state: ShellState, vm: AppViewModel, modifier: Modifier) {
    val v = state.vehicles.firstOrNull { it.id == state.activeVehicleId }
    val entries = if (v == null) emptyList() else vm.fuelEntries(v.id).collectAsState(initial = emptyList()).value
    val expenses = if (v == null) emptyList() else vm.expenseRecords(v.id).collectAsState(initial = emptyList()).value
    val recordTypes = vm.recordTypes().collectAsState(initial = emptyList()).value
    val locale = Locale.getDefault()
    var period by remember { mutableIntStateOf(1) }
    val months = listOf(3, 6, 12, 24)
    val periodLabels = listOf("۳ ماه", "۶ ماه", "۱ سال", "۲ سال")
    val currency = v?.currency ?: "IRT"
    val distanceUnit = v?.distanceUnit ?: DistanceUnit.KILOMETRES
    val volumeUnit = v?.volumeUnit ?: VolumeUnit.LITRES

    val snapshot = remember(entries, expenses, period, locale, currency, distanceUnit, volumeUnit) {
        val monthCount = months[period]
        val nowMonth = YearMonth.now()
        val firstMonth = nowMonth.minusMonths(monthCount.toLong() - 1)
        val daysInPeriod = ChronoUnit.DAYS.between(firstMonth.atDay(1), nowMonth.atEndOfMonth()) + 1
        val filteredEntries = entries.filter { YearMonth.from(it.date) >= firstMonth }
        val filteredExpenses = expenses.filter { YearMonth.from(it.date) >= firstMonth }
        val stats = FuelStats.of(filteredEntries, Clock.systemUTC(), firstMonth, nowMonth) as? FuelStatsResult.Stats

        val fuelCostMinor = stats?.totalCost?.minor ?: 0L
        val expenseCostMinor = filteredExpenses.flatMap { it.lineItems }.sumOf { it.cost.minor }
        val odoReadings = filteredEntries.map { it.odometer.value } + filteredExpenses.map { it.odometer.value }
        val drivenMetres = StatisticsMath.drivenMetres(odoReadings)
        val totalCostMinor = fuelCostMinor + expenseCostMinor

        fun money(minor: Long): String = formatMoney(minor, currency)
        fun withCurrency(minor: Long): String = "$currency ${money(minor)}"
        fun byDay(minor: Long): String = StatisticsMath.costPerDay(minor, daysInPeriod)?.let(::money) ?: "—"
        fun byDistance(minor: Long): String = StatisticsMath.perDistance(minor, drivenMetres, distanceUnit)?.let(::money) ?: "—"
        val perDistanceTitle = "هزینه هر ${distanceLabel(distanceUnit)}"

        val expenseByCategory = filteredExpenses.groupBy { it.category }
            .mapValues { (_, recs) -> recs.flatMap { it.lineItems }.sumOf { it.cost.minor } }
        val categoryLines = listOf(RecordCategory.SERVICE, RecordCategory.REPAIR, RecordCategory.UPGRADE, RecordCategory.OTHER)
            .mapNotNull { cat ->
                val minor = expenseByCategory[cat] ?: 0L
                if (minor > 0L) cat to "${withCurrency(minor)} • روزانه ${byDay(minor)} • $perDistanceTitle ${byDistance(minor)}" else null
            }
        val filledEntries = filteredEntries.filter { it.volume != null }
        val averageFillMl = StatisticsMath.averageFillMl(filledEntries.map { it.volume?.value ?: 0L })

        val monthList = (0 until monthCount).map { firstMonth.plusMonths(it.toLong()) }
        val monthlyCosts = StatisticsChartData.monthly(
            monthList,
            filteredEntries.map { it.date to it.totalCost.minor },
            filteredExpenses.map { record -> record.date to record.lineItems.sumOf { it.cost.minor } },
        )
        val breakdown = StatisticsChartData.breakdown(fuelCostMinor, expenseByCategory)

        StatisticsSnapshot(
            perDistanceTitle = perDistanceTitle,
            totalCostText = withCurrency(totalCostMinor),
            totalPerDay = byDay(totalCostMinor),
            totalPerDistance = byDistance(totalCostMinor),
            fuelCostText = withCurrency(fuelCostMinor),
            fuelPerDay = byDay(fuelCostMinor),
            fuelPerDistance = byDistance(fuelCostMinor),
            expenseCostText = withCurrency(expenseCostMinor),
            expensePerDay = byDay(expenseCostMinor),
            expensePerDistance = byDistance(expenseCostMinor),
            totalVolumeMl = stats?.totalVolume?.value,
            averageFillMl = averageFillMl,
            drivenMetres = drivenMetres,
            kmPerLitre = stats?.averageMlPer100Km?.let { VehicleValueFormatter.formatDecimal(Economy.kmPerLitre(it, 2), 2) },
            categoryLines = categoryLines,
            monthlyCosts = monthlyCosts,
            breakdown = breakdown,
        )
    }

    ScreenHeader(
        if (v == null) "آمار" else "آمار ${v.name}",
        modifier,
        info = SectionInfo(
            "آمار و گزارش‌ها",
            "آمار هزینه و مصرف خودروی فعال را برای بازهٔ انتخابی خلاصه می‌کند. هزینهٔ کل شامل سوخت و هزینه‌ها است و هزینهٔ روزانه و هزینه به ازای مسافت محاسبه می‌شود. مصرف سوخت فقط از سوخت‌گیری‌های با باک کامل و دارای فاصلهٔ معتبر به دست می‌آید. نمودارها روند هزینهٔ ماهانه و سهم سوخت و سرویس را نشان می‌دهند. با دکمهٔ PDF می‌توانید شناسنامهٔ سرویس خودرو را به فارسی ذخیره یا به اشتراک بگذارید.",
        ),
    ) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stats-periods") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    periodLabels.forEachIndexed { i, label -> FilterChip(period == i, { period = i }, label = { Text(label) }) }
                }
            }

            item(key = "stats-chart-monthly") { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("روند هزینهٔ ماهانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("مجموع سوخت و هزینه‌ها در هر ماه؛ از راست (قدیمی‌تر) به چپ (جدیدتر).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                MonthlyCostBarChart(snapshot.monthlyCosts, currency)
            } }

            item(key = "stats-chart-breakdown") { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ترکیب هزینه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("سوخت در مقابل سرویس، تعمیر، ارتقا و سایر هزینه‌ها.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                CostBreakdownChart(snapshot.breakdown, currency)
            } }

            item(key = "stats-total") { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هزینه کل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(snapshot.totalCostText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("سوخت + هزینه‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("هزینه روزانه: ${snapshot.totalPerDay}", style = MaterialTheme.typography.bodySmall)
                    Text("${snapshot.perDistanceTitle}: ${snapshot.totalPerDistance}", style = MaterialTheme.typography.bodySmall)
                }
            } }

            item(key = "stats-fuel") { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("سوخت‌گیری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("هزینه: ${snapshot.fuelCostText}", style = MaterialTheme.typography.bodyMedium)
                    Text("هزینه روزانه: ${snapshot.fuelPerDay} • ${snapshot.perDistanceTitle}: ${snapshot.fuelPerDistance}", style = MaterialTheme.typography.bodySmall)
                    snapshot.totalVolumeMl?.takeIf { it > 0L }?.let {
                        Text("حجم کل: ${VehicleValueFormatter.formatVolume(Millilitres(it), volumeUnit, locale)} ${volumeSymbol(volumeUnit)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    snapshot.averageFillMl?.let {
                        Text("میانگین هر بار سوخت‌گیری: ${VehicleValueFormatter.formatVolume(Millilitres(it), volumeUnit, locale)} ${volumeSymbol(volumeUnit)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (snapshot.drivenMetres > 0L) {
                        Text("مسافت طی‌شده: ${VehicleValueFormatter.formatDistance(Metres(snapshot.drivenMetres), distanceUnit, locale)} ${distanceSymbol(distanceUnit)}", style = MaterialTheme.typography.bodySmall)
                    }
                    snapshot.kmPerLitre?.let {
                        Text("مصرف سوخت: $it کیلومتر بر لیتر", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } }

            item(key = "stats-expenses") { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هزینه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("هزینه: ${snapshot.expenseCostText}", style = MaterialTheme.typography.bodyMedium)
                    Text("هزینه روزانه: ${snapshot.expensePerDay} • ${snapshot.perDistanceTitle}: ${snapshot.expensePerDistance}", style = MaterialTheme.typography.bodySmall)
                    if (snapshot.categoryLines.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    snapshot.categoryLines.forEach { (cat, line) ->
                        Text(categoryLabel(cat), style = MaterialTheme.typography.titleSmall)
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } }

            if (v != null) {
                item(key = "stats-pdf") {
                    ServiceHistoryPdfCard(v, entries, expenses, recordTypes)
                }
            }
        }
    }
}

@Composable
private fun ServiceHistoryPdfCard(
    vehicle: Vehicle,
    entries: List<FuelEntry>,
    expenses: List<ExpenseRecord>,
    recordTypes: List<RecordType>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun buildPdf(): ByteArray {
        val history = ServiceHistoryBuilder.build(vehicle, entries, expenses, recordTypes)
        return ServiceHistoryPdf.bytes(history, LocalDate.now())
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = buildPdf()
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no stream")
                    }.isSuccess
                }
                busy = false
                message = if (ok) "فایل PDF ذخیره شد" else "ذخیرهٔ PDF ممکن نشد"
            }
        }
    }

    fun sharePdf() {
        scope.launch {
            busy = true
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "service-history").apply { mkdirs() }
                    val file = File(dir, "service-history-${vehicle.id}.pdf")
                    file.writeBytes(buildPdf())
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()
            }
            val shared = if (uri == null) {
                false
            } else {
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "اشتراک شناسنامهٔ سرویس"))
                }.isSuccess
            }
            busy = false
            message = if (shared) null else "اشتراک PDF ممکن نشد"
        }
    }

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("شناسنامهٔ سرویس خودرو (PDF)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "گزارش فارسی مشخصات خودرو، کیلومترشمار فعلی، سوابق سرویس و تعمیر و جمع هزینه‌ها؛ مناسب برای تعمیرگاه یا فروش خودرو.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { saveLauncher.launch("service-history.pdf") },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("ذخیرهٔ PDF") }
            OutlinedButton(
                onClick = { sharePdf() },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("اشتراک PDF") }
        }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
