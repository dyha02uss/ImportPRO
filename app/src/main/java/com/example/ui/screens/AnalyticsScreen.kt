package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FormatUtils
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthlyPerformanceChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.ImportProViewModel
import kotlin.math.abs

@Composable
fun AnalyticsScreen(
    viewModel: ImportProViewModel,
    modifier: Modifier = Modifier
) {
    val summary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val finance = LocalFinanceColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2x2 KPI Cards Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Чистая прибыль за месяц",
                        value = FormatUtils.formatSignedRub(summary.currentMonthNetProfitRub),
                        subtitle = "Всего: ${FormatUtils.formatSignedRub(summary.totalNetProfitRub)}",
                        accentColor = if (summary.currentMonthNetProfitRub >= 0.0) finance.profit else finance.expense,
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Заморожено в товаре",
                        value = FormatUtils.formatRub(summary.capitalTiedInStockRub),
                        subtitle = "В пути и на складе",
                        accentColor = finance.transit,
                        icon = Icons.Rounded.Inventory,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Доп. расходы на продажи",
                        value = FormatUtils.formatRub(summary.totalSellingExpensesRub),
                        subtitle = "Авито, реклама, упаковка",
                        accentColor = finance.expense,
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Средняя рентабельность",
                        value = FormatUtils.formatPercent(summary.averageRoiPercent),
                        subtitle = "Сделок: ${summary.totalSalesCount}",
                        accentColor = if (summary.averageRoiPercent >= 0.0) finance.profit else finance.expense,
                        icon = Icons.Rounded.Percent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Monthly Bar + Line Chart
            item {
                MonthlyPerformanceChart(points = summary.monthlyPoints)
            }

            // Breakdown by Sales Channel
            item {
                Text(
                    text = "По площадкам продаж",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (summary.channelBreakdown.isEmpty()) {
                item {
                    EmptyAnalyticsCard("Данные по площадкам появятся после первой продажи.")
                }
            } else {
                val maxChannelProfit = summary.channelBreakdown.maxOfOrNull { abs(it.netProfitRub) }?.coerceAtLeast(1.0) ?: 1.0
                items(summary.channelBreakdown, key = { "ch_${it.channelName}" }) { ch ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${ch.channelName} (${ch.salesCount} сд.)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = FormatUtils.formatSignedRub(ch.netProfitRub),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (ch.netProfitRub >= 0.0) finance.profit else finance.expense
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (abs(ch.netProfitRub) / maxChannelProfit).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(MaterialTheme.shapes.extraSmall),
                                color = if (ch.netProfitRub >= 0.0) finance.profit else finance.expense,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "Выручка: ${FormatUtils.formatRub(ch.revenueRub)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Breakdown by Product Category
            item {
                Text(
                    text = "По категориям товаров",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (summary.categoryBreakdown.isEmpty()) {
                item {
                    EmptyAnalyticsCard("Добавьте закупки и продажи для разбивки по категориям.")
                }
            } else {
                items(summary.categoryBreakdown, key = { "cat_${it.categoryName}" }) { cat ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.categoryName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Выручка: ${FormatUtils.formatRub(cat.revenueRub)} • В товаре: ${
                                        FormatUtils.formatRub(cat.stockCapitalRub)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FormatUtils.formatSignedRub(cat.profitRub),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (cat.profitRub >= 0.0) finance.profit else finance.expense
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAnalyticsCard(message: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}
