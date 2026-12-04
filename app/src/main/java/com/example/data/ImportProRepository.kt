package com.example.data

import com.example.data.local.AppPreferences
import com.example.data.local.ImportProDao
import com.example.data.local.UserPresetsEntity
import com.example.data.local.encodeStringList
import com.example.data.local.toEntity
import com.example.model.BusinessCalculator
import com.example.model.CnyDeduction
import com.example.model.CnyOperationType
import com.example.model.CnyPoolAllocation
import com.example.model.CnyPoolCalculator
import com.example.model.CnySourceKind
import com.example.model.DefaultBusinessPresets
import com.example.model.DeliveryCurrency
import com.example.model.DeliveryInputMode
import com.example.model.ExchangeBatch
import com.example.model.ItemStatus
import com.example.model.PersonalUseRecord
import com.example.model.PurchaseItem
import com.example.model.SaleRecord
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.UUID

sealed interface CloudSyncOutcome {
    data class Success(
        val syncedAtMillis: Long,
        val uploadedCount: Int,
        val downloadedCount: Int
    ) : CloudSyncOutcome

    data class NotSignedIn(val message: String) : CloudSyncOutcome
    data class AuthExpired(val message: String) : CloudSyncOutcome
    data class NetworkUnavailable(val message: String) : CloudSyncOutcome
    data class Error(val message: String) : CloudSyncOutcome
}

class ImportProRepository(
    private val dao: ImportProDao,
    private val prefs: AppPreferences,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val onLocalDataChanged: () -> Unit = {}
) {
    private val syncMutex = Mutex()

    init {
        try {
            db.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            }
        } catch (_: IllegalStateException) {
            // Settings already applied for this FirebaseFirestore instance
        }
    }

    private fun currentOwnerUid(): String = auth.currentUser?.uid.orEmpty()

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun batchesCol(uid: String) = userDoc(uid).collection("exchangeBatches")
    private fun deductionsCol(uid: String) = userDoc(uid).collection("cnyDeductions")
    private fun purchasesCol(uid: String) = userDoc(uid).collection("purchases")
    private fun salesCol(uid: String) = userDoc(uid).collection("sales")
    private fun personalUsesCol(uid: String) = userDoc(uid).collection("personalUses")

    // ---- Reactive Local Flows (100% offline-available) ----

    fun observeUserPresets(): Flow<Pair<List<String>, List<String>>> =
        dao.observeUserPresets().map { entity ->
            if (entity == null) {
                DefaultBusinessPresets.defaultCategories to DefaultBusinessPresets.defaultPlatforms
            } else {
                entity.categoriesList() to entity.platformsList()
            }
        }

    fun observeExchangeBatches(): Flow<List<ExchangeBatch>> =
        dao.observeExchangeBatches().map { list -> list.map { it.toDomain() } }

    fun observeCnyDeductions(): Flow<List<CnyDeduction>> =
        dao.observeCnyDeductions().map { list -> list.map { it.toDomain() } }

    fun observePurchases(): Flow<List<PurchaseItem>> =
        dao.observePurchases().map { list -> list.map { it.toDomain() } }

    fun observeSales(): Flow<List<SaleRecord>> =
        dao.observeSales().map { list -> list.map { it.toDomain() } }

    fun observePersonalUses(): Flow<List<PersonalUseRecord>> =
        dao.observePersonalUses().map { list -> list.map { it.toDomain() } }

    fun observePendingSyncCount(): Flow<Int> = dao.observePendingSyncCount()

    // ---- Local Mutations (Always succeed offline) ----

    suspend fun updateUserPresets(
        categories: List<String>,
        platforms: List<String>
    ): Result<Unit> {
        return try {
            val cleanCats = categories.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(30)
            val cleanPlats = platforms.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(20)
            require(cleanCats.isNotEmpty()) { "Нужна хотя бы одна категория" }
            require(cleanPlats.isNotEmpty()) { "Нужна хотя бы одна площадка" }

            dao.upsertUserPresets(
                UserPresetsEntity(
                    id = UserPresetsEntity.PRESETS_ROW_ID,
                    ownerUid = currentOwnerUid(),
                    customCategoriesJson = encodeStringList(cleanCats),
                    customPlatformsJson = encodeStringList(cleanPlats),
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addExchangeBatch(
        exchangeDateMillis: Long,
        spentRub: Double,
        receivedCny: Double,
        note: String?
    ): Result<Unit> {
        return try {
            require(spentRub > 0.0) { "Сумма в рублях должна быть больше 0" }
            require(receivedCny > 0.0) { "Сумма в юанях должна быть больше 0" }
            val effectiveRate = spentRub / receivedCny
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val uid = currentOwnerUid()
            val batch = ExchangeBatch(
                id = UUID.randomUUID().toString(),
                userId = uid,
                exchangeDateMillis = exchangeDateMillis.coerceAtLeast(0L),
                spentRub = spentRub,
                receivedCny = receivedCny,
                remainingCny = receivedCny,
                effectiveRate = effectiveRate,
                note = cleanNote
            )
            dao.upsertExchangeBatch(batch.toEntity(ownerUid = uid, pendingSync = true))
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteExchangeBatch(batchId: String): Result<Unit> {
        return try {
            require(batchId.isNotBlank())
            val existing = dao.getExchangeBatchById(batchId) ?: return Result.success(Unit)
            dao.upsertExchangeBatch(
                existing.copy(
                    pendingDelete = true,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addCnyTopUp(
        operationDateMillis: Long,
        amountCny: Double,
        rateOrNull: Double?,
        rubEquivalentOrNull: Double?,
        comment: String?
    ): Result<Unit> {
        return try {
            require(amountCny > 0.0) { "Сумма пополнения должна быть больше 0" }
            val (effectiveRate, equivalentRub) = when {
                rateOrNull != null && rateOrNull > 0.0 -> rateOrNull to (amountCny * rateOrNull)
                rubEquivalentOrNull != null && rubEquivalentOrNull > 0.0 ->
                    (rubEquivalentOrNull / amountCny) to rubEquivalentOrNull
                else -> 0.0 to 0.0
            }
            val cleanComment = comment?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val uid = currentOwnerUid()
            val topUp = CnyDeduction(
                id = UUID.randomUUID().toString(),
                userId = uid,
                deductionDateMillis = operationDateMillis.coerceAtLeast(0L),
                amountCny = amountCny,
                equivalentRub = equivalentRub.coerceAtLeast(0.0),
                batchId = "",
                batchSummary = "Приход на общий баланс",
                reason = cleanComment,
                operationType = CnyOperationType.TOP_UP.code,
                remainingCny = amountCny,
                effectiveRate = effectiveRate.coerceAtLeast(0.0),
                allocationsJson = ""
            )
            dao.upsertCnyDeduction(topUp.toEntity(ownerUid = uid, pendingSync = true))
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deductCnyFromGeneralBalance(
        deductionDateMillis: Long,
        amountCny: Double,
        reason: String?
    ): Result<Unit> {
        return try {
            require(amountCny > 0.0) { "Сумма списания должна быть больше 0" }

            val activeBatchEntities = dao.getAllExchangeBatchesRaw().filter { !it.pendingDelete }
            val activeOpEntities = dao.getAllCnyDeductionsRaw().filter { !it.pendingDelete }
            val plan = CnyPoolCalculator.planFifoDeduction(
                requestedCny = amountCny,
                batches = activeBatchEntities.map { it.toDomain() },
                operations = activeOpEntities.map { it.toDomain() }
            )

            require(plan.totalAvailableCny + 0.001 >= amountCny) {
                "Недостаточно юаней на общем балансе (доступно ${FormatUtils.formatCny(plan.totalAvailableCny)})"
            }
            require(plan.allocations.isNotEmpty() && plan.totalDeductedCny > 0.0) {
                "На общем балансе нет доступного остатка юаней"
            }

            val summaryText = if (plan.allocations.size == 1 && plan.allocations[0].kind == CnySourceKind.BATCH) {
                val batch = activeBatchEntities.firstOrNull { it.id == plan.allocations[0].id }
                if (batch != null) {
                    "С общего баланса (партия от ${FormatUtils.formatDate(batch.exchangeDateMillis)})"
                } else {
                    "С общего баланса (FIFO)"
                }
            } else {
                "С общего баланса (FIFO, ${plan.allocations.size} ист.)"
            }.take(150)

            val cleanReason = reason?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val uid = currentOwnerUid()
            val deduction = CnyDeduction(
                id = UUID.randomUUID().toString(),
                userId = uid,
                deductionDateMillis = deductionDateMillis.coerceAtLeast(0L),
                amountCny = plan.totalDeductedCny,
                equivalentRub = plan.equivalentRub.coerceAtLeast(0.0),
                batchId = plan.singleBatchId,
                batchSummary = summaryText,
                reason = cleanReason,
                operationType = CnyOperationType.DEDUCTION.code,
                remainingCny = 0.0,
                effectiveRate = 0.0,
                allocationsJson = plan.encodedAllocations
            )

            val (updatedBatches, updatedTopUps) = buildConsumedSourceUpdates(plan.allocations)

            dao.deductCnyAndUpdateSources(
                deduction = deduction.toEntity(ownerUid = uid, pendingSync = true),
                updatedBatches = updatedBatches,
                updatedTopUps = updatedTopUps
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCnyOperation(operation: CnyDeduction): Result<Unit> {
        return try {
            require(operation.id.isNotBlank())
            if (operation.opType == CnyOperationType.TOP_UP) {
                dao.markDeductionDeletedAndRestoreSources(
                    deductionId = operation.id,
                    restoredBatches = emptyList(),
                    restoredTopUps = emptyList()
                )
            } else {
                val allocations = resolveAllocationsForRestore(
                    allocationsJson = operation.allocationsJson,
                    legacyBatchId = operation.batchId,
                    legacyAmountCny = operation.amountCny
                )
                val (restoredBatches, restoredTopUps) = buildRestoredSourceUpdates(allocations)
                dao.markDeductionDeletedAndRestoreSources(
                    deductionId = operation.id,
                    restoredBatches = restoredBatches,
                    restoredTopUps = restoredTopUps
                )
            }
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addPurchaseWithGeneralBalanceDeduction(
        purchaseDateMillis: Long,
        productName: String,
        category: String,
        useManualRate: Boolean,
        manualRate: Double,
        unitPriceCny: Double,
        priceInputMode: DeliveryInputMode = DeliveryInputMode.PER_UNIT,
        quantity: Int,
        agentFeePercent: Double,
        deliveryCurrency: DeliveryCurrency,
        deliveryInputMode: DeliveryInputMode,
        deliveryInputAmount: Double,
        deductCnyDeliveryFromBalance: Boolean,
        initialStatus: ItemStatus,
        photoBase64: String?,
        note: String?
    ): Result<Unit> {
        return try {
            val cleanName = productName.trim().take(150)
            val cleanCategory = category.trim().take(60).ifBlank { "Другое" }
            require(cleanName.isNotEmpty()) { "Укажите название товара" }
            require(unitPriceCny > 0.0) { "Цена в юанях должна быть больше 0" }
            require(quantity in 1..1_000_000) { "Количество должно быть от 1" }

            val activeBatchEntities = dao.getAllExchangeBatchesRaw().filter { !it.pendingDelete }
            val activeOpEntities = dao.getAllCnyDeductionsRaw().filter { !it.pendingDelete }
            val activeBatches = activeBatchEntities.map { it.toDomain() }
            val activeOps = activeOpEntities.map { it.toDomain() }
            val poolSummary = CnyPoolCalculator.computeSummary(activeBatches, activeOps)

            val rateUsed = if (useManualRate) {
                manualRate
            } else if (poolSummary.weightedAverageRate > 0.0) {
                poolSummary.weightedAverageRate
            } else {
                manualRate
            }
            require(rateUsed > 0.0) { "Курс юаня должен быть больше 0" }

            val calc = BusinessCalculator.calculateLandedCost(
                unitPriceCny = unitPriceCny,
                quantity = quantity,
                agentFeePercent = agentFeePercent,
                effectiveRate = rateUsed,
                deliveryCurrency = deliveryCurrency,
                deliveryInputMode = deliveryInputMode,
                deliveryInputAmount = deliveryInputAmount,
                deductCnyDeliveryFromBatch = deductCnyDeliveryFromBalance,
                priceInputMode = priceInputMode
            )

            val plan = CnyPoolCalculator.planFifoDeduction(
                requestedCny = calc.totalCnyDeducted,
                batches = activeBatches,
                operations = activeOps
            )

            val cleanNote = note?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 }
            val uid = currentOwnerUid()
            val resolvedUnitPriceCny = calc.goodsCny / quantity.coerceAtLeast(1)

            val purchase = PurchaseItem(
                id = UUID.randomUUID().toString(),
                userId = uid,
                purchaseDateMillis = purchaseDateMillis.coerceAtLeast(0L),
                productName = cleanName,
                category = cleanCategory,
                exchangeBatchId = plan.singleBatchId,
                exchangeRateUsed = rateUsed,
                unitPriceCny = resolvedUnitPriceCny,
                quantity = quantity,
                remainingQuantity = quantity,
                agentFeePercent = agentFeePercent,
                totalCnyDeducted = plan.totalDeductedCny,
                deliveryCurrency = deliveryCurrency.code,
                deliveryInputMode = deliveryInputMode.code,
                deliveryInputAmount = deliveryInputAmount.coerceAtLeast(0.0),
                deliveryCostRub = calc.deliveryCostRub,
                baseCostRub = calc.baseCostRub,
                totalLandedCostRub = calc.totalLandedCostRub,
                landedCostPerUnitRub = calc.landedCostPerUnitRub,
                status = initialStatus.code,
                photoBase64 = cleanPhoto,
                note = cleanNote,
                allocationsJson = plan.encodedAllocations
            )

            val (updatedBatches, updatedTopUps) = buildConsumedSourceUpdates(plan.allocations)

            dao.insertPurchaseAndUpdateSources(
                purchase = purchase.toEntity(ownerUid = uid, pendingSync = true),
                updatedBatches = updatedBatches,
                updatedTopUps = updatedTopUps
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseDetails(
        purchaseId: String,
        productName: String,
        category: String,
        status: ItemStatus,
        purchaseDateMillis: Long,
        photoBase64: String?,
        note: String?
    ): Result<Unit> {
        return try {
            require(purchaseId.isNotBlank())
            val cleanName = productName.trim().take(150)
            require(cleanName.isNotEmpty()) { "Название товара не может быть пустым" }
            val existing = dao.getPurchaseById(purchaseId) ?: return Result.failure(IllegalStateException("Товар не найден"))

            val updated = existing.copy(
                productName = cleanName,
                category = category.trim().take(60).ifBlank { "Другое" },
                status = status.code,
                purchaseDateMillis = purchaseDateMillis.coerceAtLeast(0L),
                photoBase64 = photoBase64?.take(150_000) ?: existing.photoBase64,
                note = note?.trim()?.take(500) ?: "",
                pendingSync = true,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertPurchase(updated)
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseStatus(
        purchaseId: String,
        newStatus: ItemStatus,
        remainingQuantity: Int
    ): Result<Unit> {
        return try {
            require(purchaseId.isNotBlank())
            val existing = dao.getPurchaseById(purchaseId) ?: return Result.failure(IllegalStateException("Товар не найден"))
            dao.upsertPurchase(
                existing.copy(
                    status = newStatus.code,
                    remainingQuantity = remainingQuantity.coerceAtLeast(0),
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePurchaseAndRestoreBalance(purchase: PurchaseItem): Result<Unit> {
        return try {
            require(purchase.id.isNotBlank())
            val allocations = resolveAllocationsForRestore(
                allocationsJson = purchase.allocationsJson,
                legacyBatchId = purchase.exchangeBatchId,
                legacyAmountCny = purchase.totalCnyDeducted
            )
            val (restoredBatches, restoredTopUps) = buildRestoredSourceUpdates(allocations)
            dao.markPurchaseDeletedAndRestoreSources(
                purchaseId = purchase.id,
                restoredBatches = restoredBatches,
                restoredTopUps = restoredTopUps
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveAllocationsForRestore(
        allocationsJson: String,
        legacyBatchId: String,
        legacyAmountCny: Double
    ): List<CnyPoolAllocation> {
        val parsed = CnyPoolCalculator.decodeAllocations(allocationsJson)
        if (parsed.isNotEmpty()) return parsed
        if (legacyBatchId.isNotBlank() && legacyAmountCny > 0.0) {
            return listOf(
                CnyPoolAllocation(
                    kind = CnySourceKind.BATCH,
                    id = legacyBatchId,
                    amountCny = legacyAmountCny
                )
            )
        }
        return emptyList()
    }

    private suspend fun buildConsumedSourceUpdates(
        allocations: List<CnyPoolAllocation>
    ): Pair<List<com.example.data.local.ExchangeBatchEntity>, List<com.example.data.local.CnyDeductionEntity>> {
        val now = System.currentTimeMillis()
        val updatedBatches = allocations
            .filter { it.kind == CnySourceKind.BATCH }
            .mapNotNull { alloc ->
                val entity = dao.getExchangeBatchById(alloc.id) ?: return@mapNotNull null
                val newRemaining = (entity.remainingCny - alloc.amountCny).coerceIn(0.0, entity.receivedCny)
                entity.copy(
                    remainingCny = newRemaining,
                    pendingSync = true,
                    updatedAtMillis = now
                )
            }
        val updatedTopUps = allocations
            .filter { it.kind == CnySourceKind.TOP_UP }
            .mapNotNull { alloc ->
                val entity = dao.getCnyDeductionById(alloc.id) ?: return@mapNotNull null
                val newRemaining = (entity.remainingCny - alloc.amountCny).coerceIn(0.0, entity.amountCny)
                entity.copy(
                    remainingCny = newRemaining,
                    pendingSync = true,
                    updatedAtMillis = now
                )
            }
        return updatedBatches to updatedTopUps
    }

    private suspend fun buildRestoredSourceUpdates(
        allocations: List<CnyPoolAllocation>
    ): Pair<List<com.example.data.local.ExchangeBatchEntity>, List<com.example.data.local.CnyDeductionEntity>> {
        val now = System.currentTimeMillis()
        val restoredBatches = allocations
            .filter { it.kind == CnySourceKind.BATCH }
            .mapNotNull { alloc ->
                val entity = dao.getExchangeBatchById(alloc.id) ?: return@mapNotNull null
                if (entity.pendingDelete) return@mapNotNull null
                val newRemaining = (entity.remainingCny + alloc.amountCny).coerceAtMost(entity.receivedCny)
                entity.copy(
                    remainingCny = newRemaining,
                    pendingSync = true,
                    updatedAtMillis = now
                )
            }
        val restoredTopUps = allocations
            .filter { it.kind == CnySourceKind.TOP_UP }
            .mapNotNull { alloc ->
                val entity = dao.getCnyDeductionById(alloc.id) ?: return@mapNotNull null
                if (entity.pendingDelete) return@mapNotNull null
                val newRemaining = (entity.remainingCny + alloc.amountCny).coerceAtMost(entity.amountCny)
                entity.copy(
                    remainingCny = newRemaining,
                    pendingSync = true,
                    updatedAtMillis = now
                )
            }
        return restoredBatches to restoredTopUps
    }

    suspend fun recordSaleWithInventoryUpdate(
        purchase: PurchaseItem,
        saleDateMillis: Long,
        soldQuantity: Int,
        salePricePerUnitRub: Double,
        platform: String,
        extraExpensesRub: Double,
        expensesBreakdown: String,
        expenseTags: List<String>,
        grossRevenueRub: Double,
        cogsRub: Double,
        netProfitRub: Double,
        roiPercent: Double
    ): Result<Unit> {
        return try {
            require(purchase.id.isNotBlank())
            val purchaseEntity = dao.getPurchaseById(purchase.id) ?: purchase.toEntity(currentOwnerUid(), pendingSync = true)
            require(soldQuantity in 1..purchaseEntity.remainingQuantity) {
                "Количество продажи должно быть от 1 до ${purchaseEntity.remainingQuantity}"
            }
            require(salePricePerUnitRub >= 0.0) { "Цена продажи не может быть отрицательной" }

            val newRemainingQty = (purchaseEntity.remainingQuantity - soldQuantity).coerceAtLeast(0)
            val newStatus = if (newRemainingQty == 0) {
                ItemStatus.SOLD.code
            } else if (purchaseEntity.status == ItemStatus.IN_TRANSIT.code) {
                ItemStatus.IN_STOCK.code
            } else {
                purchaseEntity.status
            }

            val cleanTags = expenseTags.map { it.take(100) }.take(10)
            val cleanBreakdown = expensesBreakdown.trim().take(300).takeIf { it.isNotEmpty() }
            val uid = currentOwnerUid()

            val sale = SaleRecord(
                id = UUID.randomUUID().toString(),
                userId = uid,
                purchaseId = purchase.id,
                productName = purchase.productName.take(150),
                category = purchase.category.take(60),
                saleDateMillis = saleDateMillis.coerceAtLeast(0L),
                soldQuantity = soldQuantity,
                salePricePerUnitRub = salePricePerUnitRub,
                platform = platform.trim().take(60).ifBlank { "Другое" },
                extraExpensesRub = extraExpensesRub.coerceAtLeast(0.0),
                expensesBreakdown = cleanBreakdown,
                expenseTags = cleanTags,
                grossRevenueRub = grossRevenueRub.coerceAtLeast(0.0),
                cogsRub = cogsRub.coerceAtLeast(0.0),
                netProfitRub = netProfitRub,
                roiPercent = roiPercent
            )

            val updatedPurchase = purchaseEntity.copy(
                remainingQuantity = newRemainingQty,
                status = newStatus,
                pendingSync = true,
                updatedAtMillis = System.currentTimeMillis()
            )

            dao.insertSaleAndUpdatePurchase(
                sale = sale.toEntity(ownerUid = uid, pendingSync = true),
                updatedPurchase = updatedPurchase
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSaleAndRestoreInventory(
        sale: SaleRecord,
        purchase: PurchaseItem?
    ): Result<Unit> {
        return try {
            require(sale.id.isNotBlank())
            val purchaseEntity = purchase?.id?.takeIf { it.isNotBlank() }?.let { dao.getPurchaseById(it) }
            val restoredPurchase = if (purchaseEntity != null) {
                val restoredQty = (purchaseEntity.remainingQuantity + sale.soldQuantity)
                    .coerceAtMost(purchaseEntity.quantity)
                val restoredStatus = if (restoredQty > 0 && purchaseEntity.status == ItemStatus.SOLD.code) {
                    ItemStatus.IN_STOCK.code
                } else {
                    purchaseEntity.status
                }
                purchaseEntity.copy(
                    remainingQuantity = restoredQty,
                    status = restoredStatus,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            } else {
                null
            }
            dao.markSaleDeletedAndRestorePurchase(sale.id, restoredPurchase)
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordPersonalUseWithInventoryUpdate(
        purchase: PurchaseItem,
        hasExistingSales: Boolean,
        dateMillis: Long,
        quantity: Int,
        note: String?
    ): Result<Unit> {
        return try {
            require(purchase.id.isNotBlank())
            val purchaseEntity = dao.getPurchaseById(purchase.id) ?: purchase.toEntity(currentOwnerUid(), pendingSync = true)
            require(quantity in 1..purchaseEntity.remainingQuantity) {
                "Количество списания должно быть от 1 до ${purchaseEntity.remainingQuantity}"
            }

            val newRemainingQty = (purchaseEntity.remainingQuantity - quantity).coerceAtLeast(0)
            val newStatus = if (newRemainingQty == 0) {
                if (hasExistingSales) ItemStatus.SOLD.code else ItemStatus.PERSONAL_USE.code
            } else if (purchaseEntity.status == ItemStatus.IN_TRANSIT.code) {
                ItemStatus.IN_STOCK.code
            } else {
                purchaseEntity.status
            }

            val unitCostRub = purchaseEntity.landedCostPerUnitRub.coerceAtLeast(0.0)
            val totalCostRub = (unitCostRub * quantity).coerceAtLeast(0.0)
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val uid = currentOwnerUid()

            val record = PersonalUseRecord(
                id = UUID.randomUUID().toString(),
                userId = uid,
                purchaseId = purchase.id,
                productName = purchase.productName.take(150),
                category = purchase.category.take(60).ifBlank { "Другое" },
                dateMillis = dateMillis.coerceAtLeast(0L),
                quantity = quantity,
                unitCostRub = unitCostRub,
                totalCostRub = totalCostRub,
                note = cleanNote
            )

            val updatedPurchase = purchaseEntity.copy(
                remainingQuantity = newRemainingQty,
                status = newStatus,
                pendingSync = true,
                updatedAtMillis = System.currentTimeMillis()
            )

            dao.insertPersonalUseAndUpdatePurchase(
                record = record.toEntity(ownerUid = uid, pendingSync = true),
                updatedPurchase = updatedPurchase
            )
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePersonalUseAndRestoreInventory(
        record: PersonalUseRecord,
        purchase: PurchaseItem?
    ): Result<Unit> {
        return try {
            require(record.id.isNotBlank())
            val purchaseEntity = purchase?.id?.takeIf { it.isNotBlank() }?.let { dao.getPurchaseById(it) }
            val restoredPurchase = if (purchaseEntity != null) {
                val restoredQty = (purchaseEntity.remainingQuantity + record.quantity)
                    .coerceAtMost(purchaseEntity.quantity)
                val restoredStatus = if (restoredQty > 0 &&
                    (purchaseEntity.status == ItemStatus.SOLD.code || purchaseEntity.status == ItemStatus.PERSONAL_USE.code)
                ) {
                    ItemStatus.IN_STOCK.code
                } else {
                    purchaseEntity.status
                }
                purchaseEntity.copy(
                    remainingQuantity = restoredQty,
                    status = restoredStatus,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            } else {
                null
            }
            dao.markPersonalUseDeletedAndRestorePurchase(record.id, restoredPurchase)
            onLocalDataChanged()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Cloud Synchronization & Backup (Google Account + Firestore) ----

    suspend fun syncWithCloud(): CloudSyncOutcome = syncMutex.withLock {
        val currentUser = auth.currentUser
            ?: return@withLock CloudSyncOutcome.NotSignedIn(
                "Войдите в Google-аккаунт в разделе «Профиль», чтобы включить синхронизацию."
            )
        val uid = currentUser.uid
        if (uid.isBlank()) {
            return@withLock CloudSyncOutcome.NotSignedIn("Сессия Google не активна. Данные сохранены локально.")
        }

        var activePath = "users/$uid"
        var activeOp = OperationType.GET
        var uploadedCount = 0
        var downloadedCount = 0

        try {
            // Ensure local ID token is usable
            currentUser.getIdToken(false).await()

            // Isolate previously synced account cache if user switched accounts, adopt offline records
            dao.prepareLocalStoreForAccount(uid)
            prefs.setLastAuthUid(uid)

            // 1. Fetch remote state directly from server to detect offline/expired tokens honestly
            activePath = "users/$uid"
            activeOp = OperationType.GET
            val remoteUserSnap = userDoc(uid).get(Source.SERVER).await()

            activePath = "users/$uid/exchangeBatches"
            activeOp = OperationType.LIST
            val remoteBatchesSnap = batchesCol(uid).get(Source.SERVER).await()

            activePath = "users/$uid/cnyDeductions"
            val remoteDeductionsSnap = deductionsCol(uid).get(Source.SERVER).await()

            activePath = "users/$uid/purchases"
            val remotePurchasesSnap = purchasesCol(uid).get(Source.SERVER).await()

            activePath = "users/$uid/sales"
            val remoteSalesSnap = salesCol(uid).get(Source.SERVER).await()

            activePath = "users/$uid/personalUses"
            val remotePersonalUsesSnap = personalUsesCol(uid).get(Source.SERVER).await()

            // 2. Sync UserProfile & Presets
            activePath = "users/$uid"
            val localPresets = dao.getUserPresets()
            if (!remoteUserSnap.exists()) {
                activeOp = OperationType.CREATE
                val cats = localPresets?.categoriesList() ?: DefaultBusinessPresets.defaultCategories
                val plats = localPresets?.platformsList() ?: DefaultBusinessPresets.defaultPlatforms
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (currentUser.displayName?.ifBlank { "Предприниматель" } ?: "Предприниматель").take(100),
                    "email" to currentUser.email?.take(150),
                    "customCategories" to cats,
                    "customPlatforms" to plats,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDoc(uid).set(payload).await()
                dao.upsertUserPresets(
                    UserPresetsEntity(
                        ownerUid = uid,
                        customCategoriesJson = encodeStringList(cats),
                        customPlatformsJson = encodeStringList(plats),
                        pendingSync = false,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                uploadedCount++
            } else {
                val remoteProfile = remoteUserSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (localPresets != null && localPresets.pendingSync) {
                    activeOp = OperationType.UPDATE
                    val updates = mutableMapOf<String, Any>(
                        "displayName" to (currentUser.displayName?.ifBlank { "Предприниматель" } ?: "Предприниматель").take(100),
                        "customCategories" to localPresets.categoriesList(),
                        "customPlatforms" to localPresets.platformsList(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    currentUser.email?.take(150)?.let { updates["email"] = it }
                    userDoc(uid).update(updates).await()
                    dao.upsertUserPresets(localPresets.copy(ownerUid = uid, pendingSync = false))
                    uploadedCount++
                } else if (remoteProfile != null) {
                    dao.upsertUserPresets(
                        UserPresetsEntity(
                            ownerUid = uid,
                            customCategoriesJson = encodeStringList(
                                remoteProfile.customCategories.ifEmpty { DefaultBusinessPresets.defaultCategories }
                            ),
                            customPlatformsJson = encodeStringList(
                                remoteProfile.customPlatforms.ifEmpty { DefaultBusinessPresets.defaultPlatforms }
                            ),
                            pendingSync = false,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            }

            // 3. Push local ExchangeBatches, then Pull remote
            val remoteBatches = remoteBatchesSnap.toObjects(
                ExchangeBatch::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }
            val deletedBatchIds = mutableSetOf<String>()
            val pendingBatchIds = mutableSetOf<String>()

            for (local in dao.getAllExchangeBatchesRaw()) {
                if (local.pendingDelete) {
                    deletedBatchIds.add(local.id)
                    if (local.id in remoteBatches) {
                        activePath = "users/$uid/exchangeBatches/${local.id}"
                        activeOp = OperationType.DELETE
                        batchesCol(uid).document(local.id).delete().await()
                        uploadedCount++
                    }
                    dao.hardDeleteExchangeBatch(local.id)
                } else if (local.pendingSync) {
                    pendingBatchIds.add(local.id)
                    val remote = remoteBatches[local.id]
                    activePath = "users/$uid/exchangeBatches/${local.id}"
                    if (remote == null) {
                        activeOp = OperationType.CREATE
                        val payload = mapOf(
                            "userId" to uid,
                            "exchangeDateMillis" to local.exchangeDateMillis.coerceAtLeast(0L),
                            "spentRub" to local.spentRub,
                            "receivedCny" to local.receivedCny,
                            "remainingCny" to local.remainingCny.coerceIn(0.0, local.receivedCny),
                            "effectiveRate" to local.effectiveRate,
                            "note" to local.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        batchesCol(uid).document(local.id).set(payload).await()
                    } else {
                        activeOp = OperationType.UPDATE
                        val updates = mutableMapOf<String, Any>(
                            "exchangeDateMillis" to local.exchangeDateMillis.coerceAtLeast(0L),
                            "spentRub" to local.spentRub,
                            "receivedCny" to local.receivedCny,
                            "remainingCny" to local.remainingCny.coerceIn(0.0, local.receivedCny),
                            "effectiveRate" to local.effectiveRate,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        val cleanNote = local.note?.trim()?.take(300)
                        if (!cleanNote.isNullOrEmpty()) {
                            updates["note"] = cleanNote
                        } else if (remote.note != null) {
                            updates["note"] = ""
                        }
                        batchesCol(uid).document(local.id).update(updates).await()
                    }
                    dao.upsertExchangeBatch(local.copy(ownerUid = uid, pendingSync = false))
                    uploadedCount++
                } else if (local.ownerUid == uid && local.id !in remoteBatches) {
                    dao.hardDeleteExchangeBatch(local.id)
                }
            }
            for ((id, remote) in remoteBatches) {
                if (id !in deletedBatchIds && id !in pendingBatchIds) {
                    val existing = dao.getExchangeBatchById(id)
                    dao.upsertExchangeBatch(remote.toEntity(ownerUid = uid, pendingSync = false))
                    if (existing == null) downloadedCount++
                }
            }

            // 4. Push local CnyDeductions, then Pull remote
            val remoteDeductions = remoteDeductionsSnap.toObjects(
                CnyDeduction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }
            val deletedDeductionIds = mutableSetOf<String>()
            val pendingDeductionIds = mutableSetOf<String>()
            val existingDeductionsById = dao.getAllCnyDeductionsRaw().associateBy { it.id }

            for (local in existingDeductionsById.values) {
                if (local.pendingDelete) {
                    deletedDeductionIds.add(local.id)
                    if (local.id in remoteDeductions) {
                        activePath = "users/$uid/cnyDeductions/${local.id}"
                        activeOp = OperationType.DELETE
                        deductionsCol(uid).document(local.id).delete().await()
                        uploadedCount++
                    }
                    dao.hardDeleteCnyDeduction(local.id)
                } else if (local.pendingSync) {
                    pendingDeductionIds.add(local.id)
                    val remote = remoteDeductions[local.id]
                    activePath = "users/$uid/cnyDeductions/${local.id}"
                    if (remote == null) {
                        activeOp = OperationType.CREATE
                        val payload = mapOf(
                            "userId" to uid,
                            "deductionDateMillis" to local.deductionDateMillis.coerceAtLeast(0L),
                            "amountCny" to local.amountCny,
                            "equivalentRub" to local.equivalentRub.coerceAtLeast(0.0),
                            "batchId" to local.batchId.take(128),
                            "batchSummary" to local.batchSummary.take(150).ifBlank { "Операция с юанями" },
                            "reason" to local.reason?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                            "operationType" to local.operationType,
                            "remainingCny" to local.remainingCny.coerceIn(0.0, local.amountCny),
                            "effectiveRate" to local.effectiveRate.coerceAtLeast(0.0),
                            "allocationsJson" to local.allocationsJson.take(2000).takeIf { it.isNotEmpty() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        deductionsCol(uid).document(local.id).set(payload).await()
                        uploadedCount++
                    } else if (local.operationType == CnyOperationType.TOP_UP.code &&
                        kotlin.math.abs(local.remainingCny - remote.remainingCny) > 0.0001
                    ) {
                        activeOp = OperationType.UPDATE
                        deductionsCol(uid).document(local.id).update(
                            mapOf(
                                "remainingCny" to local.remainingCny.coerceIn(0.0, local.amountCny),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        uploadedCount++
                    }
                    dao.upsertCnyDeduction(local.copy(ownerUid = uid, pendingSync = false))
                } else if (local.ownerUid == uid && local.id !in remoteDeductions) {
                    dao.hardDeleteCnyDeduction(local.id)
                }
            }
            for ((id, remote) in remoteDeductions) {
                if (id !in deletedDeductionIds && id !in pendingDeductionIds) {
                    dao.upsertCnyDeduction(remote.toEntity(ownerUid = uid, pendingSync = false))
                    if (id !in existingDeductionsById) downloadedCount++
                }
            }

            // 5. Push local Purchases, then Pull remote
            val remotePurchases = remotePurchasesSnap.toObjects(
                PurchaseItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }
            val deletedPurchaseIds = mutableSetOf<String>()
            val pendingPurchaseIds = mutableSetOf<String>()
            val existingPurchasesById = dao.getAllPurchasesRaw().associateBy { it.id }

            for (local in existingPurchasesById.values) {
                if (local.pendingDelete) {
                    deletedPurchaseIds.add(local.id)
                    if (local.id in remotePurchases) {
                        activePath = "users/$uid/purchases/${local.id}"
                        activeOp = OperationType.DELETE
                        purchasesCol(uid).document(local.id).delete().await()
                        uploadedCount++
                    }
                    dao.hardDeletePurchase(local.id)
                } else if (local.pendingSync) {
                    pendingPurchaseIds.add(local.id)
                    val remote = remotePurchases[local.id]
                    activePath = "users/$uid/purchases/${local.id}"
                    if (remote == null) {
                        activeOp = OperationType.CREATE
                        val payload = mapOf(
                            "userId" to uid,
                            "purchaseDateMillis" to local.purchaseDateMillis.coerceAtLeast(0L),
                            "productName" to local.productName.take(150).ifBlank { "Товар" },
                            "category" to local.category.take(60).ifBlank { "Другое" },
                            "exchangeBatchId" to local.exchangeBatchId.take(128),
                            "exchangeRateUsed" to local.exchangeRateUsed,
                            "unitPriceCny" to local.unitPriceCny,
                            "quantity" to local.quantity.coerceIn(1, 1_000_000),
                            "remainingQuantity" to local.remainingQuantity.coerceIn(0, local.quantity.coerceAtLeast(1)),
                            "agentFeePercent" to local.agentFeePercent.coerceIn(0.0, 100.0),
                            "totalCnyDeducted" to local.totalCnyDeducted.coerceAtLeast(0.0),
                            "deliveryCurrency" to local.deliveryCurrency,
                            "deliveryInputMode" to local.deliveryInputMode,
                            "deliveryInputAmount" to local.deliveryInputAmount.coerceAtLeast(0.0),
                            "deliveryCostRub" to local.deliveryCostRub.coerceAtLeast(0.0),
                            "baseCostRub" to local.baseCostRub.coerceAtLeast(0.0),
                            "totalLandedCostRub" to local.totalLandedCostRub.coerceAtLeast(0.0),
                            "landedCostPerUnitRub" to local.landedCostPerUnitRub.coerceAtLeast(0.0),
                            "status" to local.status,
                            "photoBase64" to local.photoBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 },
                            "note" to local.note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                            "allocationsJson" to local.allocationsJson.take(2000).takeIf { it.isNotEmpty() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        purchasesCol(uid).document(local.id).set(payload).await()
                    } else {
                        activeOp = OperationType.UPDATE
                        if (local.remainingQuantity != remote.remainingQuantity || local.status != remote.status) {
                            purchasesCol(uid).document(local.id).update(
                                mapOf(
                                    "remainingQuantity" to local.remainingQuantity.coerceIn(0, local.quantity.coerceAtLeast(1)),
                                    "status" to local.status,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        if (local.purchaseDateMillis != remote.purchaseDateMillis ||
                            local.productName != remote.productName ||
                            local.category != remote.category ||
                            local.photoBase64 != remote.photoBase64 ||
                            (local.note ?: "") != (remote.note ?: "")
                        ) {
                            val detailsUpdates = mutableMapOf<String, Any>(
                                "purchaseDateMillis" to local.purchaseDateMillis.coerceAtLeast(0L),
                                "productName" to local.productName.take(150).ifBlank { "Товар" },
                                "category" to local.category.take(60).ifBlank { "Другое" },
                                "status" to local.status,
                                "note" to (local.note?.trim()?.take(500) ?: ""),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            val cleanPhoto = local.photoBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 }
                            if (cleanPhoto != null) {
                                detailsUpdates["photoBase64"] = cleanPhoto
                            }
                            purchasesCol(uid).document(local.id).update(detailsUpdates).await()
                        }
                    }
                    dao.upsertPurchase(local.copy(ownerUid = uid, pendingSync = false))
                    uploadedCount++
                } else if (local.ownerUid == uid && local.id !in remotePurchases) {
                    dao.hardDeletePurchase(local.id)
                }
            }
            for ((id, remote) in remotePurchases) {
                if (id !in deletedPurchaseIds && id !in pendingPurchaseIds) {
                    dao.upsertPurchase(remote.toEntity(ownerUid = uid, pendingSync = false))
                    if (id !in existingPurchasesById) downloadedCount++
                }
            }

            // 6. Push local Sales, then Pull remote
            val remoteSales = remoteSalesSnap.toObjects(
                SaleRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }
            val deletedSaleIds = mutableSetOf<String>()
            val pendingSaleIds = mutableSetOf<String>()
            val existingSalesById = dao.getAllSalesRaw().associateBy { it.id }

            for (local in existingSalesById.values) {
                if (local.pendingDelete) {
                    deletedSaleIds.add(local.id)
                    if (local.id in remoteSales) {
                        activePath = "users/$uid/sales/${local.id}"
                        activeOp = OperationType.DELETE
                        salesCol(uid).document(local.id).delete().await()
                        uploadedCount++
                    }
                    dao.hardDeleteSale(local.id)
                } else if (local.pendingSync) {
                    pendingSaleIds.add(local.id)
                    if (local.id !in remoteSales) {
                        activePath = "users/$uid/sales/${local.id}"
                        activeOp = OperationType.CREATE
                        val domain = local.toDomain()
                        val payload = mapOf(
                            "userId" to uid,
                            "purchaseId" to domain.purchaseId.take(128),
                            "productName" to domain.productName.take(150).ifBlank { "Товар" },
                            "category" to domain.category.take(60).ifBlank { "Другое" },
                            "saleDateMillis" to domain.saleDateMillis.coerceAtLeast(0L),
                            "soldQuantity" to domain.soldQuantity.coerceIn(1, 1_000_000),
                            "salePricePerUnitRub" to domain.salePricePerUnitRub.coerceAtLeast(0.0),
                            "platform" to domain.platform.take(60).ifBlank { "Другое" },
                            "extraExpensesRub" to domain.extraExpensesRub.coerceAtLeast(0.0),
                            "expensesBreakdown" to domain.expensesBreakdown?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                            "expenseTags" to domain.expenseTags.map { it.take(100) }.take(10),
                            "grossRevenueRub" to domain.grossRevenueRub.coerceAtLeast(0.0),
                            "cogsRub" to domain.cogsRub.coerceAtLeast(0.0),
                            "netProfitRub" to domain.netProfitRub,
                            "roiPercent" to domain.roiPercent,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        salesCol(uid).document(local.id).set(payload).await()
                        uploadedCount++
                    }
                    dao.upsertSale(local.copy(ownerUid = uid, pendingSync = false))
                } else if (local.ownerUid == uid && local.id !in remoteSales) {
                    dao.hardDeleteSale(local.id)
                }
            }
            for ((id, remote) in remoteSales) {
                if (id !in deletedSaleIds && id !in pendingSaleIds) {
                    dao.upsertSale(remote.toEntity(ownerUid = uid, pendingSync = false))
                    if (id !in existingSalesById) downloadedCount++
                }
            }

            // 7. Push local PersonalUses, then Pull remote
            val remotePersonalUses = remotePersonalUsesSnap.toObjects(
                PersonalUseRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }
            val deletedPersonalIds = mutableSetOf<String>()
            val pendingPersonalIds = mutableSetOf<String>()
            val existingPersonalById = dao.getAllPersonalUsesRaw().associateBy { it.id }

            for (local in existingPersonalById.values) {
                if (local.pendingDelete) {
                    deletedPersonalIds.add(local.id)
                    if (local.id in remotePersonalUses) {
                        activePath = "users/$uid/personalUses/${local.id}"
                        activeOp = OperationType.DELETE
                        personalUsesCol(uid).document(local.id).delete().await()
                        uploadedCount++
                    }
                    dao.hardDeletePersonalUse(local.id)
                } else if (local.pendingSync) {
                    pendingPersonalIds.add(local.id)
                    if (local.id !in remotePersonalUses) {
                        activePath = "users/$uid/personalUses/${local.id}"
                        activeOp = OperationType.CREATE
                        val payload = mapOf(
                            "userId" to uid,
                            "purchaseId" to local.purchaseId.take(128),
                            "productName" to local.productName.take(150).ifBlank { "Товар" },
                            "category" to local.category.take(60).ifBlank { "Другое" },
                            "dateMillis" to local.dateMillis.coerceAtLeast(0L),
                            "quantity" to local.quantity.coerceIn(1, 1_000_000),
                            "unitCostRub" to local.unitCostRub.coerceAtLeast(0.0),
                            "totalCostRub" to local.totalCostRub.coerceAtLeast(0.0),
                            "note" to local.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        personalUsesCol(uid).document(local.id).set(payload).await()
                        uploadedCount++
                    }
                    dao.upsertPersonalUse(local.copy(ownerUid = uid, pendingSync = false))
                } else if (local.ownerUid == uid && local.id !in remotePersonalUses) {
                    dao.hardDeletePersonalUse(local.id)
                }
            }
            for ((id, remote) in remotePersonalUses) {
                if (id !in deletedPersonalIds && id !in pendingPersonalIds) {
                    dao.upsertPersonalUse(remote.toEntity(ownerUid = uid, pendingSync = false))
                    if (id !in existingPersonalById) downloadedCount++
                }
            }

            val syncedAt = System.currentTimeMillis()
            prefs.setLastSyncMillis(syncedAt)
            onLocalDataChanged()
            CloudSyncOutcome.Success(
                syncedAtMillis = syncedAt,
                uploadedCount = uploadedCount,
                downloadedCount = downloadedCount
            )
        } catch (e: CancellationException) {
            val firestoreError = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null) throw e
            handleFirestoreError(firestoreError, activeOp, activePath)
            classifySyncFailure(firestoreError)
        } catch (e: Exception) {
            handleFirestoreError(e, activeOp, activePath)
            classifySyncFailure(e)
        }
    }

    private fun classifySyncFailure(error: Throwable): CloudSyncOutcome {
        val causes = generateSequence(error) { it.cause }.toList()
        val fsCode = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code
        val hasAuthError = causes.any { it is FirebaseAuthException } ||
            fsCode == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
            fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED
        if (hasAuthError) {
            return CloudSyncOutcome.AuthExpired(
                "Сессия Google устарела — данные сохранены локально. Повторите вход в Профиле для синхронизации."
            )
        }

        val msg = causes.joinToString(" ") { it.message.orEmpty() }
        val hasNetworkError = causes.any { it is FirebaseNetworkException || it is IOException } ||
            fsCode == FirebaseFirestoreException.Code.UNAVAILABLE ||
            fsCode == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
            msg.contains("offline", ignoreCase = true) ||
            msg.contains("network", ignoreCase = true) ||
            msg.contains("unavailable", ignoreCase = true) ||
            msg.contains("Unable to resolve host", ignoreCase = true)

        if (hasNetworkError) {
            return CloudSyncOutcome.NetworkUnavailable(
                "Нет подключения к интернету — данные сохранены локально, синхронизация выполнится позже."
            )
        }

        return CloudSyncOutcome.Error(
            "Данные сохранены локально, синхронизация с облаком выполнится позже."
        )
    }
}
