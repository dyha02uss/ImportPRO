package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ItemStatus(val code: String, val labelRu: String) {
    IN_TRANSIT("IN_TRANSIT", "В пути"),
    IN_STOCK("IN_STOCK", "В наличии"),
    SOLD("SOLD", "Продано"),
    PERSONAL_USE("PERSONAL_USE", "Личное");

    companion object {
        fun fromCode(raw: String): ItemStatus =
            entries.firstOrNull { it.code == raw } ?: IN_TRANSIT
    }
}

enum class DeliveryCurrency(val code: String, val symbol: String, val labelRu: String) {
    RUB("RUB", "₽", "RUB (₽)"),
    CNY("CNY", "¥", "CNY (¥)");

    companion object {
        fun fromCode(raw: String): DeliveryCurrency =
            entries.firstOrNull { it.code == raw } ?: RUB
    }
}

enum class DeliveryInputMode(val code: String, val labelRu: String) {
    TOTAL("TOTAL", "За всю партию"),
    PER_UNIT("PER_UNIT", "За 1 шт.");

    companion object {
        fun fromCode(raw: String): DeliveryInputMode =
            entries.firstOrNull { it.code == raw } ?: TOTAL
    }
}

object DefaultBusinessPresets {
    val defaultCategories = listOf(
        "Автотовары",
        "Электроника",
        "Инструменты",
        "Аксессуары",
        "Дом и сад",
        "Другое"
    )

    val defaultPlatforms = listOf(
        "Авито",
        "Личная встреча / Наличные",
        "Drom / Авто.ру",
        "Другое"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val customCategories: List<String> = DefaultBusinessPresets.defaultCategories,
    val customPlatforms: List<String> = DefaultBusinessPresets.defaultPlatforms,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExchangeBatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val exchangeDateMillis: Long = 0L,
    val spentRub: Double = 0.0,
    val receivedCny: Double = 0.0,
    val remainingCny: Double = 0.0,
    val effectiveRate: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class CnyOperationType(val code: String) {
    DEDUCTION("DEDUCTION"),
    TOP_UP("TOP_UP");

    companion object {
        fun fromCode(raw: String): CnyOperationType =
            entries.firstOrNull { it.code == raw } ?: DEDUCTION
    }
}

enum class CnySourceKind(val prefix: String) {
    BATCH("B"),
    TOP_UP("T");

    companion object {
        fun fromPrefix(raw: String): CnySourceKind? =
            entries.firstOrNull { it.prefix == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class CnyDeduction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deductionDateMillis: Long = 0L,
    val amountCny: Double = 0.0,
    val equivalentRub: Double = 0.0,
    val batchId: String = "",
    val batchSummary: String = "",
    val reason: String? = null,
    val operationType: String = CnyOperationType.DEDUCTION.code,
    val remainingCny: Double = 0.0,
    val effectiveRate: Double = 0.0,
    val allocationsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val opType: CnyOperationType
        get() = CnyOperationType.fromCode(operationType)
}

@Keep
@IgnoreExtraProperties
data class PurchaseItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val purchaseDateMillis: Long = 0L,
    val productName: String = "",
    val category: String = "Другое",
    val exchangeBatchId: String = "",
    val exchangeRateUsed: Double = 0.0,
    val unitPriceCny: Double = 0.0,
    val quantity: Int = 1,
    val remainingQuantity: Int = 1,
    val agentFeePercent: Double = 0.0,
    val totalCnyDeducted: Double = 0.0,
    val deliveryCurrency: String = DeliveryCurrency.RUB.code,
    val deliveryInputMode: String = DeliveryInputMode.TOTAL.code,
    val deliveryInputAmount: Double = 0.0,
    val deliveryCostRub: Double = 0.0,
    val baseCostRub: Double = 0.0,
    val totalLandedCostRub: Double = 0.0,
    val landedCostPerUnitRub: Double = 0.0,
    val status: String = ItemStatus.IN_TRANSIT.code,
    val photoBase64: String? = null,
    val note: String? = null,
    val allocationsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val itemStatus: ItemStatus
        get() = ItemStatus.fromCode(status)
}

@Keep
@IgnoreExtraProperties
data class SaleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val purchaseId: String = "",
    val productName: String = "",
    val category: String = "",
    val saleDateMillis: Long = 0L,
    val soldQuantity: Int = 1,
    val salePricePerUnitRub: Double = 0.0,
    val platform: String = "Авито",
    val extraExpensesRub: Double = 0.0,
    val expensesBreakdown: String? = null,
    val expenseTags: List<String> = emptyList(),
    val grossRevenueRub: Double = 0.0,
    val cogsRub: Double = 0.0,
    val netProfitRub: Double = 0.0,
    val roiPercent: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalUseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val purchaseId: String = "",
    val productName: String = "",
    val category: String = "",
    val dateMillis: Long = 0L,
    val quantity: Int = 1,
    val unitCostRub: Double = 0.0,
    val totalCostRub: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SellingExpenseDraft(
    val id: String,
    val label: String,
    val amount: Double,
    val isPercent: Boolean
) {
    fun resolvedRub(grossRevenueRub: Double): Double =
        if (isPercent) grossRevenueRub * (amount / 100.0) else amount
}

data class LandedCostCalculation(
    val goodsCny: Double,
    val cnyWithAgentFee: Double,
    val deliveryCnyIfCny: Double,
    val totalCnyDeducted: Double,
    val baseCostRub: Double,
    val deliveryCostRub: Double,
    val totalLandedCostRub: Double,
    val landedCostPerUnitRub: Double
)

data class SaleProfitCalculation(
    val grossRevenueRub: Double,
    val cogsRub: Double,
    val extraExpensesRub: Double,
    val netProfitRub: Double,
    val roiPercent: Double,
    val expenseTags: List<String>,
    val breakdownText: String
)

object BusinessCalculator {

    fun calculateEffectiveRate(spentRub: Double, receivedCny: Double): Double {
        if (spentRub <= 0.0 || receivedCny <= 0.0) return 0.0
        return spentRub / receivedCny
    }

    fun calculateLandedCost(
        unitPriceCny: Double,
        quantity: Int,
        agentFeePercent: Double,
        effectiveRate: Double,
        deliveryCurrency: DeliveryCurrency,
        deliveryInputMode: DeliveryInputMode,
        deliveryInputAmount: Double,
        deductCnyDeliveryFromBatch: Boolean = true,
        priceInputMode: DeliveryInputMode = DeliveryInputMode.PER_UNIT
    ): LandedCostCalculation {
        val safeQty = quantity.coerceAtLeast(1)
        val safePriceInput = unitPriceCny.coerceAtLeast(0.0)
        val safeRate = effectiveRate.coerceAtLeast(0.0)
        val safeFee = agentFeePercent.coerceIn(0.0, 100.0)
        val safeDeliveryInput = deliveryInputAmount.coerceAtLeast(0.0)

        val goodsCny = when (priceInputMode) {
            DeliveryInputMode.TOTAL -> safePriceInput
            DeliveryInputMode.PER_UNIT -> safePriceInput * safeQty
        }
        val cnyWithAgentFee = goodsCny * (1.0 + safeFee / 100.0)
        val baseCostRub = cnyWithAgentFee * safeRate

        val totalDeliveryInput = when (deliveryInputMode) {
            DeliveryInputMode.TOTAL -> safeDeliveryInput
            DeliveryInputMode.PER_UNIT -> safeDeliveryInput * safeQty
        }

        val deliveryCnyIfCny = if (deliveryCurrency == DeliveryCurrency.CNY) totalDeliveryInput else 0.0
        val deliveryCostRub = when (deliveryCurrency) {
            DeliveryCurrency.RUB -> totalDeliveryInput
            DeliveryCurrency.CNY -> totalDeliveryInput * safeRate
        }

        val totalCnyDeducted = cnyWithAgentFee + if (deductCnyDeliveryFromBatch && deliveryCurrency == DeliveryCurrency.CNY) {
            deliveryCnyIfCny
        } else {
            0.0
        }

        val totalLandedCostRub = baseCostRub + deliveryCostRub
        val landedCostPerUnitRub = totalLandedCostRub / safeQty

        return LandedCostCalculation(
            goodsCny = goodsCny,
            cnyWithAgentFee = cnyWithAgentFee,
            deliveryCnyIfCny = deliveryCnyIfCny,
            totalCnyDeducted = totalCnyDeducted,
            baseCostRub = baseCostRub,
            deliveryCostRub = deliveryCostRub,
            totalLandedCostRub = totalLandedCostRub,
            landedCostPerUnitRub = landedCostPerUnitRub
        )
    }

    fun calculateSaleProfit(
        soldQuantity: Int,
        salePricePerUnitRub: Double,
        landedCostPerUnitRub: Double,
        expenseDrafts: List<SellingExpenseDraft>,
        quickExtraRub: Double = 0.0,
        quickBreakdownNote: String = ""
    ): SaleProfitCalculation {
        val safeQty = soldQuantity.coerceAtLeast(1)
        val safePrice = salePricePerUnitRub.coerceAtLeast(0.0)
        val safeUnitCost = landedCostPerUnitRub.coerceAtLeast(0.0)

        val grossRevenueRub = safePrice * safeQty
        val cogsRub = safeUnitCost * safeQty

        val tagList = mutableListOf<String>()
        var itemizedRub = 0.0
        expenseDrafts.take(10).forEach { draft ->
            val rub = draft.resolvedRub(grossRevenueRub).coerceAtLeast(0.0)
            if (rub > 0.0 || draft.amount > 0.0) {
                itemizedRub += rub
                val suffix = if (draft.isPercent) {
                    "${formatCompact(draft.amount)}% (${formatRubPlain(rub)})"
                } else {
                    formatRubPlain(rub)
                }
                tagList.add("${draft.label.trim().ifBlank { "Расход" }}: $suffix".take(100))
            }
        }

        val safeQuickRub = quickExtraRub.coerceAtLeast(0.0)
        if (safeQuickRub > 0.0 && tagList.size < 10) {
            val label = quickBreakdownNote.trim().ifBlank { "Прочие расходы" }
            tagList.add("$label: ${formatRubPlain(safeQuickRub)}".take(100))
        }

        val totalExtraRub = itemizedRub + safeQuickRub
        val netProfitRub = grossRevenueRub - cogsRub - totalExtraRub
        val totalInvested = cogsRub + totalExtraRub
        val roiPercent = if (totalInvested > 0.0) (netProfitRub / totalInvested) * 100.0 else 0.0

        val breakdownText = buildString {
            if (tagList.isNotEmpty()) {
                append(tagList.joinToString(" + "))
            } else if (quickBreakdownNote.isNotBlank()) {
                append(quickBreakdownNote.trim())
            }
        }.take(300)

        return SaleProfitCalculation(
            grossRevenueRub = grossRevenueRub,
            cogsRub = cogsRub,
            extraExpensesRub = totalExtraRub,
            netProfitRub = netProfitRub,
            roiPercent = roiPercent,
            expenseTags = tagList,
            breakdownText = breakdownText
        )
    }

    private fun formatCompact(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun formatRubPlain(v: Double): String =
        "${String.format(java.util.Locale.US, "%.0f", v)} ₽"

    fun calculateQuickEstimate(
        cnyRate: Double,
        priceCny: Double,
        quantity: Int,
        agentFeePercent: Double,
        weightKg: Double,
        deliveryCostInput: Double,
        deliveryPerKg: Boolean,
        deliveryInCny: Boolean
    ): QuickCalculatorResult {
        val safeRate = cnyRate.coerceAtLeast(0.0)
        val safePriceCny = priceCny.coerceAtLeast(0.0)
        val safeQty = quantity.coerceAtLeast(1)
        val safeFee = agentFeePercent.coerceIn(0.0, 100.0)
        val safeWeight = weightKg.coerceAtLeast(0.0)
        val safeDelivery = deliveryCostInput.coerceAtLeast(0.0)

        val goodsCny = safePriceCny * safeQty
        val agentFeeCny = goodsCny * (safeFee / 100.0)
        val goodsWithFeeCny = goodsCny + agentFeeCny
        val goodsRub = goodsCny * safeRate
        val agentFeeRub = agentFeeCny * safeRate

        val rawDelivery = if (deliveryPerKg) safeWeight * safeDelivery else safeDelivery
        val deliveryRub = if (deliveryInCny) rawDelivery * safeRate else rawDelivery
        val deliveryCny = if (deliveryInCny) rawDelivery else if (safeRate > 0.0) rawDelivery / safeRate else 0.0

        val totalRub = goodsRub + agentFeeRub + deliveryRub
        val perUnitRub = totalRub / safeQty

        return QuickCalculatorResult(
            goodsCny = goodsCny,
            agentFeeCny = agentFeeCny,
            totalCnyNeeded = goodsWithFeeCny + (if (deliveryInCny) deliveryCny else 0.0),
            goodsRub = goodsRub,
            agentFeeRub = agentFeeRub,
            deliveryRub = deliveryRub,
            totalRub = totalRub,
            perUnitRub = perUnitRub
        )
    }
}

data class QuickCalculatorResult(
    val goodsCny: Double,
    val agentFeeCny: Double,
    val totalCnyNeeded: Double,
    val goodsRub: Double,
    val agentFeeRub: Double,
    val deliveryRub: Double,
    val totalRub: Double,
    val perUnitRub: Double
)

data class CnyPoolAllocation(
    val kind: CnySourceKind,
    val id: String,
    val amountCny: Double,
    val effectiveRate: Double = 0.0
)

data class CnyPoolSummary(
    val totalRemainingCny: Double,
    val weightedAverageRate: Double,
    val totalSpentRub: Double,
    val totalReceivedCny: Double
)

data class FifoDeductionPlan(
    val totalAvailableCny: Double,
    val totalDeductedCny: Double,
    val equivalentRub: Double,
    val allocations: List<CnyPoolAllocation>,
    val encodedAllocations: String,
    val singleBatchId: String
)

object CnyPoolCalculator {

    private data class PoolSource(
        val kind: CnySourceKind,
        val id: String,
        val dateMillis: Long,
        val remainingCny: Double,
        val effectiveRate: Double
    )

    fun roundRate(rate: Double): Double {
        if (rate <= 0.0 || rate.isNaN() || rate.isInfinite()) return 0.0
        return java.math.BigDecimal.valueOf(rate)
            .setScale(2, java.math.RoundingMode.HALF_UP)
            .toDouble()
    }

    fun computeSummary(
        batches: List<ExchangeBatch>,
        operations: List<CnyDeduction>
    ): CnyPoolSummary {
        val activeTopUps = operations.filter { it.opType == CnyOperationType.TOP_UP }
        val batchRemaining = batches.sumOf { it.remainingCny.coerceAtLeast(0.0) }
        val topUpRemaining = activeTopUps.sumOf { it.remainingCny.coerceAtLeast(0.0) }
        val totalRemaining = batchRemaining + topUpRemaining

        var totalRubForRate = 0.0
        var totalCnyForRate = 0.0

        batches.forEach { batch ->
            when {
                batch.receivedCny > 0.0 && batch.spentRub > 0.0 -> {
                    totalRubForRate += batch.spentRub
                    totalCnyForRate += batch.receivedCny
                }
                batch.receivedCny > 0.0 && batch.effectiveRate > 0.0 -> {
                    totalRubForRate += batch.receivedCny * batch.effectiveRate
                    totalCnyForRate += batch.receivedCny
                }
                batch.remainingCny > 0.0 && batch.effectiveRate > 0.0 -> {
                    totalRubForRate += batch.remainingCny * batch.effectiveRate
                    totalCnyForRate += batch.remainingCny
                }
            }
        }

        activeTopUps.forEach { op ->
            if (op.amountCny > 0.0 && (op.equivalentRub > 0.0 || op.effectiveRate > 0.0)) {
                val rub = if (op.equivalentRub > 0.0) op.equivalentRub else op.amountCny * op.effectiveRate
                totalRubForRate += rub
                totalCnyForRate += op.amountCny
            }
        }

        val rawWeightedRate = if (totalCnyForRate > 0.0001) {
            totalRubForRate / totalCnyForRate
        } else {
            0.0
        }

        return CnyPoolSummary(
            totalRemainingCny = totalRemaining,
            weightedAverageRate = roundRate(rawWeightedRate),
            totalSpentRub = batches.sumOf { it.spentRub.coerceAtLeast(0.0) },
            totalReceivedCny = batches.sumOf { it.receivedCny.coerceAtLeast(0.0) }
        )
    }

    fun planFifoDeduction(
        requestedCny: Double,
        batches: List<ExchangeBatch>,
        operations: List<CnyDeduction>
    ): FifoDeductionPlan {
        val sources = buildList {
            batches.forEach { batch ->
                if (batch.id.isNotBlank() && batch.remainingCny > 0.0001) {
                    add(
                        PoolSource(
                            kind = CnySourceKind.BATCH,
                            id = batch.id,
                            dateMillis = batch.exchangeDateMillis,
                            remainingCny = batch.remainingCny,
                            effectiveRate = batch.effectiveRate.coerceAtLeast(0.0)
                        )
                    )
                }
            }
            operations.forEach { op ->
                if (op.id.isNotBlank() && op.opType == CnyOperationType.TOP_UP && op.remainingCny > 0.0001) {
                    add(
                        PoolSource(
                            kind = CnySourceKind.TOP_UP,
                            id = op.id,
                            dateMillis = op.deductionDateMillis,
                            remainingCny = op.remainingCny,
                            effectiveRate = op.effectiveRate.coerceAtLeast(0.0)
                        )
                    )
                }
            }
        }.sortedWith(compareBy<PoolSource> { it.dateMillis }.thenBy { it.kind.prefix }.thenBy { it.id })

        val totalAvailable = sources.sumOf { it.remainingCny }
        var remainingToTake = requestedCny.coerceAtLeast(0.0)
        val allocations = mutableListOf<CnyPoolAllocation>()
        var rubEquiv = 0.0

        for (source in sources) {
            if (remainingToTake <= 0.0001) break
            val take = minOf(remainingToTake, source.remainingCny)
            if (take > 0.0001) {
                allocations += CnyPoolAllocation(
                    kind = source.kind,
                    id = source.id,
                    amountCny = take,
                    effectiveRate = source.effectiveRate
                )
                if (source.effectiveRate > 0.0) {
                    rubEquiv += take * source.effectiveRate
                }
                remainingToTake -= take
            }
        }

        val totalDeducted = allocations.sumOf { it.amountCny }
        val singleBatchId = if (allocations.size == 1 && allocations[0].kind == CnySourceKind.BATCH) {
            allocations[0].id
        } else {
            ""
        }

        return FifoDeductionPlan(
            totalAvailableCny = totalAvailable,
            totalDeductedCny = totalDeducted,
            equivalentRub = rubEquiv,
            allocations = allocations,
            encodedAllocations = encodeAllocations(allocations),
            singleBatchId = singleBatchId
        )
    }

    fun encodeAllocations(allocations: List<CnyPoolAllocation>): String {
        if (allocations.isEmpty()) return ""
        val encoded = allocations
            .filter { it.id.isNotBlank() && it.amountCny > 0.0 }
            .joinToString(";") { alloc ->
                "${alloc.kind.prefix}:${alloc.id}:${String.format(java.util.Locale.US, "%.6f", alloc.amountCny)}"
            }
        return encoded.take(2000)
    }

    fun decodeAllocations(raw: String): List<CnyPoolAllocation> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size != 3) return@mapNotNull null
            val kind = CnySourceKind.fromPrefix(parts[0]) ?: return@mapNotNull null
            val id = parts[1].trim()
            val amount = parts[2].toDoubleOrNull() ?: return@mapNotNull null
            if (id.isBlank() || amount <= 0.0) return@mapNotNull null
            CnyPoolAllocation(kind = kind, id = id, amountCny = amount)
        }
    }
}

