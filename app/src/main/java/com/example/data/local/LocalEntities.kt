package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CnyDeduction
import com.example.model.CnyOperationType
import com.example.model.DefaultBusinessPresets
import com.example.model.DeliveryCurrency
import com.example.model.DeliveryInputMode
import com.example.model.ExchangeBatch
import com.example.model.ItemStatus
import com.example.model.PersonalUseRecord
import com.example.model.PurchaseItem
import com.example.model.SaleRecord
import org.json.JSONArray

@Entity(tableName = "user_presets")
data class UserPresetsEntity(
    @PrimaryKey val id: String = PRESETS_ROW_ID,
    val ownerUid: String = "",
    val customCategoriesJson: String = encodeStringList(DefaultBusinessPresets.defaultCategories),
    val customPlatformsJson: String = encodeStringList(DefaultBusinessPresets.defaultPlatforms),
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun categoriesList(): List<String> =
        decodeStringList(customCategoriesJson).ifEmpty { DefaultBusinessPresets.defaultCategories }

    fun platformsList(): List<String> =
        decodeStringList(customPlatformsJson).ifEmpty { DefaultBusinessPresets.defaultPlatforms }

    companion object {
        const val PRESETS_ROW_ID = "active_presets"
    }
}

@Entity(tableName = "exchange_batches")
data class ExchangeBatchEntity(
    @PrimaryKey val id: String,
    val ownerUid: String = "",
    val exchangeDateMillis: Long = 0L,
    val spentRub: Double = 0.0,
    val receivedCny: Double = 0.0,
    val remainingCny: Double = 0.0,
    val effectiveRate: Double = 0.0,
    val note: String? = null,
    val pendingSync: Boolean = true,
    val pendingDelete: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): ExchangeBatch = ExchangeBatch(
        id = id,
        userId = ownerUid,
        exchangeDateMillis = exchangeDateMillis,
        spentRub = spentRub,
        receivedCny = receivedCny,
        remainingCny = remainingCny,
        effectiveRate = effectiveRate,
        note = note
    )
}

@Entity(tableName = "cny_deductions")
data class CnyDeductionEntity(
    @PrimaryKey val id: String,
    val ownerUid: String = "",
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
    val pendingSync: Boolean = true,
    val pendingDelete: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): CnyDeduction = CnyDeduction(
        id = id,
        userId = ownerUid,
        deductionDateMillis = deductionDateMillis,
        amountCny = amountCny,
        equivalentRub = equivalentRub,
        batchId = batchId,
        batchSummary = batchSummary,
        reason = reason,
        operationType = operationType,
        remainingCny = remainingCny,
        effectiveRate = effectiveRate,
        allocationsJson = allocationsJson
    )
}

@Entity(tableName = "purchases")
data class PurchaseItemEntity(
    @PrimaryKey val id: String,
    val ownerUid: String = "",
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
    val pendingSync: Boolean = true,
    val pendingDelete: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): PurchaseItem = PurchaseItem(
        id = id,
        userId = ownerUid,
        purchaseDateMillis = purchaseDateMillis,
        productName = productName,
        category = category,
        exchangeBatchId = exchangeBatchId,
        exchangeRateUsed = exchangeRateUsed,
        unitPriceCny = unitPriceCny,
        quantity = quantity,
        remainingQuantity = remainingQuantity,
        agentFeePercent = agentFeePercent,
        totalCnyDeducted = totalCnyDeducted,
        deliveryCurrency = deliveryCurrency,
        deliveryInputMode = deliveryInputMode,
        deliveryInputAmount = deliveryInputAmount,
        deliveryCostRub = deliveryCostRub,
        baseCostRub = baseCostRub,
        totalLandedCostRub = totalLandedCostRub,
        landedCostPerUnitRub = landedCostPerUnitRub,
        status = status,
        photoBase64 = photoBase64,
        note = note,
        allocationsJson = allocationsJson
    )
}

@Entity(tableName = "sales")
data class SaleRecordEntity(
    @PrimaryKey val id: String,
    val ownerUid: String = "",
    val purchaseId: String = "",
    val productName: String = "",
    val category: String = "",
    val saleDateMillis: Long = 0L,
    val soldQuantity: Int = 1,
    val salePricePerUnitRub: Double = 0.0,
    val platform: String = "Авито",
    val extraExpensesRub: Double = 0.0,
    val expensesBreakdown: String? = null,
    val expenseTagsJson: String = "[]",
    val grossRevenueRub: Double = 0.0,
    val cogsRub: Double = 0.0,
    val netProfitRub: Double = 0.0,
    val roiPercent: Double = 0.0,
    val pendingSync: Boolean = true,
    val pendingDelete: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): SaleRecord = SaleRecord(
        id = id,
        userId = ownerUid,
        purchaseId = purchaseId,
        productName = productName,
        category = category,
        saleDateMillis = saleDateMillis,
        soldQuantity = soldQuantity,
        salePricePerUnitRub = salePricePerUnitRub,
        platform = platform,
        extraExpensesRub = extraExpensesRub,
        expensesBreakdown = expensesBreakdown,
        expenseTags = decodeStringList(expenseTagsJson),
        grossRevenueRub = grossRevenueRub,
        cogsRub = cogsRub,
        netProfitRub = netProfitRub,
        roiPercent = roiPercent
    )
}

@Entity(tableName = "personal_uses")
data class PersonalUseRecordEntity(
    @PrimaryKey val id: String,
    val ownerUid: String = "",
    val purchaseId: String = "",
    val productName: String = "",
    val category: String = "",
    val dateMillis: Long = 0L,
    val quantity: Int = 1,
    val unitCostRub: Double = 0.0,
    val totalCostRub: Double = 0.0,
    val note: String? = null,
    val pendingSync: Boolean = true,
    val pendingDelete: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): PersonalUseRecord = PersonalUseRecord(
        id = id,
        userId = ownerUid,
        purchaseId = purchaseId,
        productName = productName,
        category = category,
        dateMillis = dateMillis,
        quantity = quantity,
        unitCostRub = unitCostRub,
        totalCostRub = totalCostRub,
        note = note
    )
}

fun ExchangeBatch.toEntity(ownerUid: String, pendingSync: Boolean, pendingDelete: Boolean = false): ExchangeBatchEntity =
    ExchangeBatchEntity(
        id = id,
        ownerUid = ownerUid,
        exchangeDateMillis = exchangeDateMillis,
        spentRub = spentRub,
        receivedCny = receivedCny,
        remainingCny = remainingCny,
        effectiveRate = effectiveRate,
        note = note,
        pendingSync = pendingSync,
        pendingDelete = pendingDelete,
        updatedAtMillis = System.currentTimeMillis()
    )

fun CnyDeduction.toEntity(ownerUid: String, pendingSync: Boolean, pendingDelete: Boolean = false): CnyDeductionEntity =
    CnyDeductionEntity(
        id = id,
        ownerUid = ownerUid,
        deductionDateMillis = deductionDateMillis,
        amountCny = amountCny,
        equivalentRub = equivalentRub,
        batchId = batchId,
        batchSummary = batchSummary,
        reason = reason,
        operationType = operationType,
        remainingCny = remainingCny,
        effectiveRate = effectiveRate,
        allocationsJson = allocationsJson,
        pendingSync = pendingSync,
        pendingDelete = pendingDelete,
        updatedAtMillis = System.currentTimeMillis()
    )

fun PurchaseItem.toEntity(ownerUid: String, pendingSync: Boolean, pendingDelete: Boolean = false): PurchaseItemEntity =
    PurchaseItemEntity(
        id = id,
        ownerUid = ownerUid,
        purchaseDateMillis = purchaseDateMillis,
        productName = productName,
        category = category,
        exchangeBatchId = exchangeBatchId,
        exchangeRateUsed = exchangeRateUsed,
        unitPriceCny = unitPriceCny,
        quantity = quantity,
        remainingQuantity = remainingQuantity,
        agentFeePercent = agentFeePercent,
        totalCnyDeducted = totalCnyDeducted,
        deliveryCurrency = deliveryCurrency,
        deliveryInputMode = deliveryInputMode,
        deliveryInputAmount = deliveryInputAmount,
        deliveryCostRub = deliveryCostRub,
        baseCostRub = baseCostRub,
        totalLandedCostRub = totalLandedCostRub,
        landedCostPerUnitRub = landedCostPerUnitRub,
        status = status,
        photoBase64 = photoBase64,
        note = note,
        allocationsJson = allocationsJson,
        pendingSync = pendingSync,
        pendingDelete = pendingDelete,
        updatedAtMillis = System.currentTimeMillis()
    )

fun SaleRecord.toEntity(ownerUid: String, pendingSync: Boolean, pendingDelete: Boolean = false): SaleRecordEntity =
    SaleRecordEntity(
        id = id,
        ownerUid = ownerUid,
        purchaseId = purchaseId,
        productName = productName,
        category = category,
        saleDateMillis = saleDateMillis,
        soldQuantity = soldQuantity,
        salePricePerUnitRub = salePricePerUnitRub,
        platform = platform,
        extraExpensesRub = extraExpensesRub,
        expensesBreakdown = expensesBreakdown,
        expenseTagsJson = encodeStringList(expenseTags),
        grossRevenueRub = grossRevenueRub,
        cogsRub = cogsRub,
        netProfitRub = netProfitRub,
        roiPercent = roiPercent,
        pendingSync = pendingSync,
        pendingDelete = pendingDelete,
        updatedAtMillis = System.currentTimeMillis()
    )

fun PersonalUseRecord.toEntity(ownerUid: String, pendingSync: Boolean, pendingDelete: Boolean = false): PersonalUseRecordEntity =
    PersonalUseRecordEntity(
        id = id,
        ownerUid = ownerUid,
        purchaseId = purchaseId,
        productName = productName,
        category = category,
        dateMillis = dateMillis,
        quantity = quantity,
        unitCostRub = unitCostRub,
        totalCostRub = totalCostRub,
        note = note,
        pendingSync = pendingSync,
        pendingDelete = pendingDelete,
        updatedAtMillis = System.currentTimeMillis()
    )

fun encodeStringList(items: List<String>): String = JSONArray(items).toString()

fun decodeStringList(rawJson: String): List<String> {
    if (rawJson.isBlank()) return emptyList()
    return try {
        val array = JSONArray(rawJson)
        buildList(array.length()) {
            for (i in 0 until array.length()) {
                val item = array.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
