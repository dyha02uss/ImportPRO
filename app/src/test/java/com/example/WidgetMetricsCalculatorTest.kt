package com.example

import com.example.data.local.ExchangeBatchEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.SaleRecordEntity
import com.example.model.ItemStatus
import com.example.widget.WidgetMetricsCalculator
import com.example.widget.WidgetMetricsFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WidgetMetricsCalculatorTest {

    @Test
    fun `computes weighted rate separates stock and transit and tracks monthly profit`() {
        val decCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val novCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val batches = listOf(
            ExchangeBatchEntity(
                id = "b1",
                spentRub = 12_000.0,
                receivedCny = 1000.0,
                remainingCny = 1000.0,
                effectiveRate = 12.0,
                exchangeDateMillis = decCal.timeInMillis
            ),
            ExchangeBatchEntity(
                id = "b2",
                spentRub = 27_000.0,
                receivedCny = 2000.0,
                remainingCny = 2000.0,
                effectiveRate = 13.5,
                exchangeDateMillis = novCal.timeInMillis
            ),
            ExchangeBatchEntity(
                id = "b3_deleted",
                spentRub = 100_000.0,
                receivedCny = 5000.0,
                remainingCny = 5000.0,
                effectiveRate = 20.0,
                pendingDelete = true
            )
        )

        val purchases = listOf(
            PurchaseItemEntity(
                id = "p1",
                status = ItemStatus.IN_STOCK.code,
                remainingQuantity = 2,
                landedCostPerUnitRub = 15_000.0
            ),
            PurchaseItemEntity(
                id = "p2",
                status = ItemStatus.IN_TRANSIT.code,
                remainingQuantity = 3,
                landedCostPerUnitRub = 2_000.0
            ),
            PurchaseItemEntity(
                id = "p3_sold",
                status = ItemStatus.SOLD.code,
                remainingQuantity = 0,
                landedCostPerUnitRub = 10_000.0
            ),
            PurchaseItemEntity(
                id = "p4_personal",
                status = ItemStatus.PERSONAL_USE.code,
                remainingQuantity = 1,
                landedCostPerUnitRub = 5_000.0
            ),
            PurchaseItemEntity(
                id = "p5_deleted",
                status = ItemStatus.IN_STOCK.code,
                remainingQuantity = 10,
                landedCostPerUnitRub = 99_000.0,
                pendingDelete = true
            )
        )

        val sales = listOf(
            SaleRecordEntity(
                id = "s1",
                saleDateMillis = decCal.timeInMillis,
                netProfitRub = 6_500.0
            ),
            SaleRecordEntity(
                id = "s2",
                saleDateMillis = decCal.timeInMillis,
                netProfitRub = 2_510.0
            ),
            SaleRecordEntity(
                id = "s3_prev_month",
                saleDateMillis = novCal.timeInMillis,
                netProfitRub = 50_000.0
            ),
            SaleRecordEntity(
                id = "s4_deleted",
                saleDateMillis = decCal.timeInMillis,
                netProfitRub = 99_999.0,
                pendingDelete = true
            )
        )

        val metrics = WidgetMetricsCalculator.compute(
            batches = batches,
            purchases = purchases,
            sales = sales,
            nowMillis = decCal.timeInMillis
        )

        // (12000 + 27000) / (1000 + 2000) = 39000 / 3000 = 13.0
        assertEquals(3000.0, metrics.remainingCny, 0.001)
        assertEquals(13.0, metrics.weightedRate, 0.001)
        assertEquals(2, metrics.inStockUnits)
        assertEquals(30_000.0, metrics.inStockCapitalRub, 0.001)
        assertEquals(3, metrics.inTransitUnits)
        assertEquals(6_000.0, metrics.inTransitCapitalRub, 0.001)
        assertEquals(5, metrics.totalActiveUnits)
        assertEquals(36_000.0, metrics.totalFrozenCapitalRub, 0.001)
        assertEquals(9_010.0, metrics.currentMonthProfitRub, 0.001)

        val mixedSummary = WidgetMetricsFormatter.formatStatusSummary(metrics)
        assertTrue(mixedSummary.startsWith("Склад: 2 шт. • В пути: 3 шт."))
    }

    @Test
    fun `shows in transit status accurately when all active orders are in transit`() {
        val summary = WidgetMetricsFormatter.formatStatusSummary(
            inStockUnits = 0,
            inStockCapitalRub = 0.0,
            inTransitUnits = 2,
            inTransitCapitalRub = 36_227.0
        )
        assertTrue(summary.startsWith("В пути: 2 шт."))
    }

    @Test
    fun `computes weighted rate from all batches even when all CNY spent`() {
        val metrics = WidgetMetricsCalculator.compute(
            batches = listOf(
                ExchangeBatchEntity(
                    id = "old",
                    spentRub = 11_500.0,
                    receivedCny = 1000.0,
                    remainingCny = 0.0,
                    effectiveRate = 11.5,
                    exchangeDateMillis = 1000L
                ),
                ExchangeBatchEntity(
                    id = "latest",
                    spentRub = 13_250.0,
                    receivedCny = 1000.0,
                    remainingCny = 0.0,
                    effectiveRate = 13.25,
                    exchangeDateMillis = 5000L
                )
            ),
            purchases = emptyList(),
            sales = emptyList(),
            nowMillis = 10_000L
        )

        assertEquals(0.0, metrics.remainingCny, 0.001)
        // (11500 + 13250) / 2000 = 12.375 -> 12.38
        assertEquals(12.38, metrics.weightedRate, 0.001)
        assertEquals(0, metrics.totalActiveUnits)
        assertEquals(0.0, metrics.totalFrozenCapitalRub, 0.001)
        assertEquals(0.0, metrics.currentMonthProfitRub, 0.001)
    }

    @Test
    fun `includes topUp operations in remainingCny while only priced topUps affect weightedRate`() {
        val batches = listOf(
            com.example.data.local.ExchangeBatchEntity(
                id = "b1",
                remainingCny = 1000.0,
                effectiveRate = 12.0,
                exchangeDateMillis = 1000L
            )
        )
        val operations = listOf(
            com.example.data.local.CnyDeductionEntity(
                id = "op_topup_unpriced",
                operationType = com.example.model.CnyOperationType.TOP_UP.code,
                amountCny = 500.0,
                remainingCny = 500.0,
                effectiveRate = 0.0,
                deductionDateMillis = 2000L
            ),
            com.example.data.local.CnyDeductionEntity(
                id = "op_topup_priced",
                operationType = com.example.model.CnyOperationType.TOP_UP.code,
                amountCny = 1000.0,
                remainingCny = 1000.0,
                effectiveRate = 14.0,
                deductionDateMillis = 3000L
            ),
            com.example.data.local.CnyDeductionEntity(
                id = "op_deduct",
                operationType = com.example.model.CnyOperationType.DEDUCTION.code,
                amountCny = 200.0,
                remainingCny = 0.0,
                effectiveRate = 0.0,
                deductionDateMillis = 4000L
            )
        )

        val metrics = WidgetMetricsCalculator.compute(
            batches = batches,
            operations = operations,
            purchases = emptyList(),
            sales = emptyList(),
            nowMillis = 5000L
        )

        // 1000 + 500 + 1000 = 2500 CNY remaining
        assertEquals(2500.0, metrics.remainingCny, 0.001)
        // Weighted rate uses priced sources only: (1000*12 + 1000*14) / 2000 = 13.0
        assertEquals(13.0, metrics.weightedRate, 0.001)
    }
}
