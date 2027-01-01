// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ca.cyberengma.openodo.ui.util.Jalali

/**
 * Monthly expense bar chart drawn with Compose Canvas. Time runs right to
 * left: the oldest month is on the right and the newest month is on the left.
 */
@Composable
internal fun MonthlyCostBarChart(
    data: List<MonthlyCost>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val peak = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val maxTotal = data.maxOfOrNull { it.totalMinor } ?: 0L
    val peakMonth = data.maxByOrNull { it.totalMinor }?.takeIf { it.totalMinor > 0L }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (maxTotal <= 0L || peakMonth == null) {
            Text(
                "در این بازه هزینه‌ای ثبت نشده است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Text(
            "بیشترین ماه: ${Jalali.formatYearMonth(peakMonth.month)} • ${formatMoney(peakMonth.totalMinor, currency)} $currency",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val count = data.size.coerceAtLeast(1)
            val slot = size.width / count
            val barWidth = (slot * 0.5f).coerceAtMost(28.dp.toPx()).coerceAtLeast(2.dp.toPx())
            val topGap = 4.dp.toPx()
            val usableHeight = (size.height - topGap).coerceAtLeast(1f)
            // Grid lines at 25, 50 and 75 percent.
            for (frac in listOf(0.25f, 0.5f, 0.75f)) {
                val y = topGap + usableHeight * (1f - frac)
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            data.forEachIndexed { index, item ->
                val ratio = item.totalMinor.toFloat() / maxTotal.toFloat()
                val barHeight = (usableHeight * ratio).coerceAtLeast(if (item.totalMinor > 0L) 2.dp.toPx() else 0f)
                // Oldest month (index 0) is drawn at the right edge.
                val slotRight = size.width - index * slot
                val left = slotRight - (slot + barWidth) / 2f
                val color = if (item.totalMinor == maxTotal) peak else primary
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
            }
        }
        val step = when {
            data.size <= 6 -> 1
            data.size <= 12 -> 2
            else -> 4
        }
        Row(Modifier.fillMaxWidth()) {
            data.forEachIndexed { index, item ->
                val show = index % step == 0 || index == data.lastIndex
                Text(
                    text = if (show) Jalali.monthNames.getOrElse(item.month.monthValue - 1) { "" } else "",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/**
 * Fuel vs. service/maintenance/other breakdown: a stacked bar drawn with
 * Compose Canvas (first bucket on the right for RTL) plus a legend.
 */
@Composable
internal fun CostBreakdownChart(
    shares: List<CostShare>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shares.isEmpty()) {
            Text(
                "در این بازه هزینه‌ای ثبت نشده است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        val colors = shares.map { bucketColor(it.bucket) }
        Box(
            Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)),
        ) {
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                var right = size.width
                shares.forEachIndexed { index, share ->
                    val segment = size.width * share.fraction
                    right -= segment
                    if (segment > 0f) {
                        drawRect(
                            color = colors[index],
                            topLeft = Offset(right, 0f),
                            size = Size(segment, size.height),
                        )
                    }
                }
            }
        }
        shares.forEachIndexed { index, share ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(colors[index], CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(
                    bucketLabel(share.bucket),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${faDigits(share.percent.toLong())}٪ • ${formatMoney(share.minor, currency)} $currency",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "سهم هر بخش از کل هزینهٔ بازه",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun bucketColor(bucket: CostBucket): Color = when (bucket) {
    CostBucket.FUEL -> MaterialTheme.colorScheme.primary
    CostBucket.SERVICE -> MaterialTheme.colorScheme.secondary
    CostBucket.REPAIR -> MaterialTheme.colorScheme.tertiary
    CostBucket.UPGRADE -> MaterialTheme.colorScheme.error
    CostBucket.OTHER -> MaterialTheme.colorScheme.outline
}

private fun bucketLabel(bucket: CostBucket): String = when (bucket) {
    CostBucket.FUEL -> "سوخت"
    CostBucket.SERVICE -> "سرویس"
    CostBucket.REPAIR -> "تعمیر"
    CostBucket.UPGRADE -> "ارتقا"
    CostBucket.OTHER -> "سایر"
}
