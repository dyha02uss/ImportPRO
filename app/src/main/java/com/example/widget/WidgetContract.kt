package com.example.widget

import android.content.Intent
import com.example.data.FormatUtils
import com.example.data.local.CnyDeductionEntity
import com.example.data.local.ExchangeBatchEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.SaleRecordEntity
import com.example.model.CnyPoolCalculator
import com.example.model.ItemStatus

enum class WidgetDeepLinkAction(val intentAction: String) {
    OPEN_HOME("com.example.widget.ACTION_OPEN_HOME"),
    OPEN_CALCULATOR("com.example.widget.ACTION_OPEN_CALCULATOR"),
    OPEN_NEW_PURCHASE("com.example.widget.ACTION_OPEN_NEW_PURCHASE"),
    OPEN_NEW_EXCHANGE("com.example.widget.ACTION_OPEN_NEW_EXCHANGE");

    companion object {
        fun fromIntent(intent: Intent?): WidgetDeepLinkAction? {
            val action = intent?.action ?: return null
            return entries.firstOrNull { it.intentAction == action }
        }
    }
}

data class WidgetMetrics(
    val remainingCny: Double,
    val weightedRate: Double,
    val inStockUnits: Int,
    val inStockCapitalRub: Double,
    val inTransitUnits: Int,
    val inTransitCapitalRub: Double,
    val currentMonthProfitRub: Double
) {
    val totalActiveUnits: Int
        get() = inStockUnits + inTransitUnits

    val totalFrozenCapitalRub: Double
        get() = inStockCapitalRub + inTransitCapitalRub
}

object WidgetMetricsFormatter {
    fun formatStatusSummary(
        inStockUnits: Int,
        inStockCapitalRub: Double,
        inTransitUnits: Int,
        inTransitCapitalRub: Double,
        compact: Boolean = false
    ): String {
        return when {
            inStockUnits > 0 && inTransitUnits > 0 -> {
                val totalRub = FormatUtils.formatRub(inStockCapitalRub + inTransitCapitalRub)
                if (compact) {
                    "Склад: $inStockUnits, в пути: $inTransitUnits ($totalRub)"
                } else {
                    "Склад: $inStockUnits шт. • В пути: $inTransitUnits шт. ($totalRub)"
                }
            }
            inTransitUnits > 0 -> {
                "В пути: $inTransitUnits шт. (${FormatUtils.formatRub(inTransitCapitalRub)})"
            }
            inStockUnits > 0 -> {
                "Склад: $inStockUnits шт. (${FormatUtils.formatRub(inStockCapitalRub)})"
            }
            else -> {
                "Склад: 0 шт. (0\u00A0₽)"
            }
        }
    }

    fun formatStatusSummary(metrics: WidgetMetrics, compact: Boolean = false): String =
        formatStatusSummary(
            inStockUnits = metrics.inStockUnits,
            inStockCapitalRub = metrics.inStockCapitalRub,
            inTransitUnits = metrics.inTransitUnits,
            inTransitCapitalRub = metrics.inTransitCapitalRub,
            compact = compact
        )
}

object WidgetMetricsCalculator {

    fun compute(
        batches: List<ExchangeBatchEntity>,
        purchases: List<PurchaseItemEntity>,
        sales: List<SaleRecordEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        operations: List<CnyDeductionEntity> = emptyList()
    ): WidgetMetrics {
        val activeBatches = batches.filter { !it.pendingDelete }.map { it.toDomain() }
        val activeOperations = operations.filter { !it.pendingDelete }.map { it.toDomain() }
        val poolSummary = CnyPoolCalculator.computeSummary(activeBatches, activeOperations)

        val activePurchases = purchases.filter { item ->
            !item.pendingDelete &&
                item.remainingQuantity > 0 &&
                (item.status == ItemStatus.IN_STOCK.code || item.status == ItemStatus.IN_TRANSIT.code)
        }
        val inStockPurchases = activePurchases.filter { it.status == ItemStatus.IN_STOCK.code }
        val inTransitPurchases = activePurchases.filter { it.status == ItemStatus.IN_TRANSIT.code }

        val inStockUnits = inStockPurchases.sumOf { it.remainingQuantity }
        val inStockCapitalRub = inStockPurchases.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }

        val inTransitUnits = inTransitPurchases.sumOf { it.remainingQuantity }
        val inTransitCapitalRub = inTransitPurchases.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }

        val currentMonthKey = FormatUtils.monthKey(nowMillis)
        val currentMonthProfit = sales
            .filter { !it.pendingDelete && FormatUtils.monthKey(it.saleDateMillis) == currentMonthKey }
            .sumOf { it.netProfitRub }

        return WidgetMetrics(
            remainingCny = poolSummary.totalRemainingCny,
            weightedRate = poolSummary.weightedAverageRate,
            inStockUnits = inStockUnits,
            inStockCapitalRub = inStockCapitalRub,
            inTransitUnits = inTransitUnits,
            inTransitCapitalRub = inTransitCapitalRub,
            currentMonthProfitRub = currentMonthProfit
        )
    }
}
