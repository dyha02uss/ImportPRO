package com.example

import com.example.model.BusinessCalculator
import com.example.model.DeliveryCurrency
import com.example.model.DeliveryInputMode
import com.example.model.SellingExpenseDraft
import org.junit.Assert.assertEquals
import org.junit.Test

class BusinessCalculatorTest {

    @Test
    fun `effective exchange rate calculates RUB per CNY accurately`() {
        val rate = BusinessCalculator.calculateEffectiveRate(spentRub = 134_500.0, receivedCny = 10_000.0)
        assertEquals(13.45, rate, 0.0001)
    }

    @Test
    fun `landed cost calculates 5 percent agent fee and RUB total delivery`() {
        val calc = BusinessCalculator.calculateLandedCost(
            unitPriceCny = 200.0,
            quantity = 10,
            agentFeePercent = 5.0,
            effectiveRate = 13.45,
            deliveryCurrency = DeliveryCurrency.RUB,
            deliveryInputMode = DeliveryInputMode.TOTAL,
            deliveryInputAmount = 5_500.0,
            deductCnyDeliveryFromBatch = true
        )

        // (200 * 10) * 1.05 = 2100 CNY
        assertEquals(2_100.0, calc.cnyWithAgentFee, 0.001)
        assertEquals(2_100.0, calc.totalCnyDeducted, 0.001)
        // 2100 * 13.45 = 28245 RUB
        assertEquals(28_245.0, calc.baseCostRub, 0.001)
        assertEquals(5_500.0, calc.deliveryCostRub, 0.001)
        assertEquals(33_745.0, calc.totalLandedCostRub, 0.001)
        assertEquals(3_374.5, calc.landedCostPerUnitRub, 0.001)
    }

    @Test
    fun `landed cost calculates 0 percent agent fee and CNY per-unit delivery`() {
        val calc = BusinessCalculator.calculateLandedCost(
            unitPriceCny = 100.0,
            quantity = 5,
            agentFeePercent = 0.0,
            effectiveRate = 13.0,
            deliveryCurrency = DeliveryCurrency.CNY,
            deliveryInputMode = DeliveryInputMode.PER_UNIT,
            deliveryInputAmount = 20.0,
            deductCnyDeliveryFromBatch = true
        )

        // Goods = 500 CNY, Delivery = 100 CNY -> Total deducted = 600 CNY
        assertEquals(500.0, calc.cnyWithAgentFee, 0.001)
        assertEquals(100.0, calc.deliveryCnyIfCny, 0.001)
        assertEquals(600.0, calc.totalCnyDeducted, 0.001)
        // Base = 6500 RUB, Delivery = 1300 RUB -> Total = 7800 RUB -> 1560 RUB/unit
        assertEquals(6_500.0, calc.baseCostRub, 0.001)
        assertEquals(1_300.0, calc.deliveryCostRub, 0.001)
        assertEquals(7_800.0, calc.totalLandedCostRub, 0.001)
        assertEquals(1_560.0, calc.landedCostPerUnitRub, 0.001)
    }

    @Test
    fun `sale profit and ROI include partial quantity and mixed percentage plus fixed expenses`() {
        val expenses = listOf(
            SellingExpenseDraft(id = "1", label = "Комиссия Авито", amount = 5.0, isPercent = true),
            SellingExpenseDraft(id = "2", label = "Упаковка", amount = 150.0, isPercent = false)
        )
        val sale = BusinessCalculator.calculateSaleProfit(
            soldQuantity = 2,
            salePricePerUnitRub = 5_900.0,
            landedCostPerUnitRub = 3_374.5,
            expenseDrafts = expenses
        )

        // Gross = 11,800 RUB
        // COGS = 6,749 RUB
        // Extra = 5% of 11,800 (590) + 150 = 740 RUB
        // Net Profit = 11,800 - 6,749 - 740 = 4,311 RUB
        // Total Invested = 6,749 + 740 = 7,489 RUB
        // ROI = (4311 / 7489) * 100 = 57.5644%
        assertEquals(11_800.0, sale.grossRevenueRub, 0.001)
        assertEquals(6_749.0, sale.cogsRub, 0.001)
        assertEquals(740.0, sale.extraExpensesRub, 0.001)
        assertEquals(4_311.0, sale.netProfitRub, 0.001)
        assertEquals(57.5644, sale.roiPercent, 0.01)
    }

    @Test
    fun `quick calculator estimates ruble cost with weight and per-kg delivery`() {
        val res = BusinessCalculator.calculateQuickEstimate(
            cnyRate = 13.5,
            priceCny = 100.0,
            quantity = 2,
            agentFeePercent = 5.0,
            weightKg = 1.5,
            deliveryCostInput = 400.0,
            deliveryPerKg = true,
            deliveryInCny = false
        )

        // Goods: 200 CNY * 13.5 = 2700 RUB
        // Agent 5%: 10 CNY * 13.5 = 135 RUB
        // Delivery: 1.5 kg * 400 RUB = 600 RUB
        // Total = 3435 RUB, Per Unit = 1717.5 RUB
        assertEquals(2_700.0, res.goodsRub, 0.001)
        assertEquals(135.0, res.agentFeeRub, 0.001)
        assertEquals(600.0, res.deliveryRub, 0.001)
        assertEquals(3_435.0, res.totalRub, 0.001)
        assertEquals(1_717.5, res.perUnitRub, 0.001)
    }

    @Test
    fun `landed cost calculates TOTAL price mode and 1-of-3 sale profit uses per-unit landed cost`() {
        val calc = BusinessCalculator.calculateLandedCost(
            unitPriceCny = 3_400.0,
            quantity = 3,
            agentFeePercent = 5.0,
            effectiveRate = 12.89,
            deliveryCurrency = DeliveryCurrency.RUB,
            deliveryInputMode = DeliveryInputMode.TOTAL,
            deliveryInputAmount = 1_500.0,
            deductCnyDeliveryFromBatch = true,
            priceInputMode = DeliveryInputMode.TOTAL
        )

        // Goods = 3400 CNY (not 3400 * 3), Agent 5% -> 3570 CNY
        assertEquals(3_400.0, calc.goodsCny, 0.001)
        assertEquals(3_570.0, calc.cnyWithAgentFee, 0.001)
        assertEquals(3_570.0, calc.totalCnyDeducted, 0.001)
        // Base = 3570 * 12.89 = 46017.30 RUB, Delivery = 1500 -> Total = 47517.30 RUB
        assertEquals(46_017.30, calc.baseCostRub, 0.001)
        assertEquals(47_517.30, calc.totalLandedCostRub, 0.001)
        // Per unit = 47517.30 / 3 = 15839.10 RUB
        assertEquals(15_839.10, calc.landedCostPerUnitRub, 0.001)

        // Selling 1 out of 3 at 22,000 RUB uses per-unit landed cost 15,839.10 RUB
        val sale = BusinessCalculator.calculateSaleProfit(
            soldQuantity = 1,
            salePricePerUnitRub = 22_000.0,
            landedCostPerUnitRub = calc.landedCostPerUnitRub,
            expenseDrafts = emptyList()
        )
        assertEquals(22_000.0, sale.grossRevenueRub, 0.001)
        assertEquals(15_839.10, sale.cogsRub, 0.001)
        assertEquals(6_160.90, sale.netProfitRub, 0.001)
    }

    @Test
    fun `landed cost combines TOTAL goods price with PER_UNIT CNY delivery`() {
        val calc = BusinessCalculator.calculateLandedCost(
            unitPriceCny = 1_200.0,
            quantity = 4,
            agentFeePercent = 0.0,
            effectiveRate = 12.50,
            deliveryCurrency = DeliveryCurrency.CNY,
            deliveryInputMode = DeliveryInputMode.PER_UNIT,
            deliveryInputAmount = 25.0,
            deductCnyDeliveryFromBatch = true,
            priceInputMode = DeliveryInputMode.TOTAL
        )

        // Goods = 1200 CNY, Delivery = 25 * 4 = 100 CNY -> Total deducted = 1300 CNY
        assertEquals(1_200.0, calc.goodsCny, 0.001)
        assertEquals(100.0, calc.deliveryCnyIfCny, 0.001)
        assertEquals(1_300.0, calc.totalCnyDeducted, 0.001)
        // Base = 1200 * 12.5 = 15,000 RUB, Delivery = 100 * 12.5 = 1,250 RUB
        assertEquals(15_000.0, calc.baseCostRub, 0.001)
        assertEquals(1_250.0, calc.deliveryCostRub, 0.001)
        assertEquals(16_250.0, calc.totalLandedCostRub, 0.001)
        assertEquals(4_062.5, calc.landedCostPerUnitRub, 0.001)
    }
}
