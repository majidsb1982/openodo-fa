// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ca.cyberengma.openodo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.cyberengma.openodo.core.fuel.FuelStats
import ca.cyberengma.openodo.core.fuel.FuelStatsResult
import ca.cyberengma.openodo.core.fuel.Economy
import ca.cyberengma.openodo.core.model.*
import ca.cyberengma.openodo.core.units.*
import java.time.Clock
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
internal fun StatisticsScreen(state: ShellState, vm: AppViewModel, modifier: Modifier) {
    val v = state.vehicles.firstOrNull { it.id == state.activeVehicleId }
    val entries = if (v == null) emptyList() else vm.fuelEntries(v.id).collectAsState(initial = emptyList()).value
    val expenses = if (v == null) emptyList() else vm.expenseRecords(v.id).collectAsState(initial = emptyList()).value
    val locale = Locale.getDefault()
    var period by remember { mutableIntStateOf(1) }
    val months = listOf(3, 6, 12, 24)
    val periodLabels = listOf("۳ ماه", "۶ ماه", "۱ سال", "۲ سال")
    val monthCount = months[period]
    val firstMonth = YearMonth.now().minusMonths(monthCount.toLong() - 1)
    val daysInPeriod = ChronoUnit.DAYS.between(firstMonth.atDay(1), YearMonth.now().atEndOfMonth()) + 1
    val filteredEntries = entries.filter { YearMonth.from(it.date) >= firstMonth }
    val filteredExpenses = expenses.filter { YearMonth.from(it.date) >= firstMonth }
    val result = FuelStats.of(filteredEntries, Clock.systemUTC(), firstMonth, YearMonth.now())
    val stats = result as? FuelStatsResult.Stats

    val currency = v?.currency ?: "IRT"
    val distanceUnit = v?.distanceUnit ?: DistanceUnit.KILOMETRES
    val volumeUnit = v?.volumeUnit ?: VolumeUnit.LITRES
    val fuelCostMinor = stats?.totalCost?.minor ?: 0L
    val expenseLineItems = filteredExpenses.flatMap { it.lineItems }
    val expenseCostMinor = expenseLineItems.sumOf { it.cost.minor }

    val odoReadings = (filteredEntries.map { it.odometer.value } + filteredExpenses.map { it.odometer.value })
    val drivenMetres = StatisticsMath.drivenMetres(odoReadings)

    val totalCostMinor = fuelCostMinor + expenseCostMinor
    fun money(minor: Long): String = formatMoney(minor, currency)
    fun byDay(minor: Long): String = StatisticsMath.costPerDay(minor, daysInPeriod)?.let(::money) ?: "—"
    fun byKm(minor: Long): String = StatisticsMath.perDistance(minor, drivenMetres)?.let(::money) ?: "—"

    val expenseByCategory = filteredExpenses.groupBy { it.category }
        .mapValues { (_, recs) -> recs.flatMap { it.lineItems }.sumOf { it.cost.minor } }

    fun withCurrency(minor: Long): String = "${currency} ${money(minor)}"
    val perDistanceTitle: String = "هزینه هر ${distanceLabel(distanceUnit)}"
    val filledEntries = filteredEntries.filter { it.volume != null }
    val averageFillMl = StatisticsMath.averageFillMl(filledEntries.map { it.volume?.value ?: 0L })

    ScreenHeader(if (v == null) "آمار" else "آمار ${v.name}", modifier) {
        LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    periodLabels.forEachIndexed { i, label -> FilterChip(period == i, { period = i }, label = { Text(label) }) }
                }
            }

            item { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هزینه کل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(withCurrency(totalCostMinor), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("سوخت + هزینه‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("هزینه روزانه: ${byDay(totalCostMinor)}", style = MaterialTheme.typography.bodySmall)
                    Text("$perDistanceTitle: ${byKm(totalCostMinor)}", style = MaterialTheme.typography.bodySmall)
                }
            } }

            item { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("سوخت‌گیری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("هزینه: ${withCurrency(fuelCostMinor)}", style = MaterialTheme.typography.bodyMedium)
                    Text("هزینه روزانه: ${byDay(fuelCostMinor)} • $perDistanceTitle: ${byKm(fuelCostMinor)}", style = MaterialTheme.typography.bodySmall)
                    stats?.totalVolume?.takeIf { it.value > 0L }?.let {
                        Text("حجم کل: ${VehicleValueFormatter.formatVolume(it, volumeUnit, locale)} ${volumeSymbol(volumeUnit)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    averageFillMl?.let {
                        Text("میانگین هر بار سوخت‌گیری: ${VehicleValueFormatter.formatVolume(Millilitres(it), volumeUnit, locale)} ${volumeSymbol(volumeUnit)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (drivenMetres > 0L) {
                        Text("مسافت طی‌شده: ${VehicleValueFormatter.formatDistance(Metres(drivenMetres), distanceUnit, locale)} ${distanceSymbol(distanceUnit)}", style = MaterialTheme.typography.bodySmall)
                    }
                    stats?.averageMlPer100Km?.let {
                        val kmPerL = VehicleValueFormatter.formatDecimal(Economy.kmPerLitre(it, 2), 2)
                        Text("مصرف سوخت: $kmPerL کیلومتر بر لیتر", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } }

            item { SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هزینه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("هزینه: ${withCurrency(expenseCostMinor)}", style = MaterialTheme.typography.bodyMedium)
                    Text("هزینه روزانه: ${byDay(expenseCostMinor)} • $perDistanceTitle: ${byKm(expenseCostMinor)}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    listOf(RecordCategory.SERVICE, RecordCategory.REPAIR, RecordCategory.UPGRADE, RecordCategory.OTHER).forEach { cat ->
                        val minor = expenseByCategory[cat] ?: 0L
                        if (minor > 0L) {
                            Text(categoryLabel(cat), style = MaterialTheme.typography.titleSmall)
                            Text("${withCurrency(minor)} • روزانه ${byDay(minor)} • $perDistanceTitle ${byKm(minor)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } }
        }
    }
}
