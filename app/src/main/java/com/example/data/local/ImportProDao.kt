package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ImportProDao {

    // ---- Reactive UI Queries ----

    @Query("SELECT * FROM user_presets WHERE id = 'active_presets' LIMIT 1")
    fun observeUserPresets(): Flow<UserPresetsEntity?>

    @Query("SELECT * FROM exchange_batches WHERE pendingDelete = 0 ORDER BY exchangeDateMillis DESC")
    fun observeExchangeBatches(): Flow<List<ExchangeBatchEntity>>

    @Query("SELECT * FROM cny_deductions WHERE pendingDelete = 0 ORDER BY deductionDateMillis DESC")
    fun observeCnyDeductions(): Flow<List<CnyDeductionEntity>>

    @Query("SELECT * FROM purchases WHERE pendingDelete = 0 ORDER BY purchaseDateMillis DESC")
    fun observePurchases(): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM sales WHERE pendingDelete = 0 ORDER BY saleDateMillis DESC")
    fun observeSales(): Flow<List<SaleRecordEntity>>

    @Query("SELECT * FROM personal_uses WHERE pendingDelete = 0 ORDER BY dateMillis DESC")
    fun observePersonalUses(): Flow<List<PersonalUseRecordEntity>>

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM user_presets WHERE pendingSync = 1) +
            (SELECT COUNT(*) FROM exchange_batches WHERE pendingSync = 1 OR pendingDelete = 1) +
            (SELECT COUNT(*) FROM cny_deductions WHERE pendingSync = 1 OR pendingDelete = 1) +
            (SELECT COUNT(*) FROM purchases WHERE pendingSync = 1 OR pendingDelete = 1) +
            (SELECT COUNT(*) FROM sales WHERE pendingSync = 1 OR pendingDelete = 1) +
            (SELECT COUNT(*) FROM personal_uses WHERE pendingSync = 1 OR pendingDelete = 1)
        """
    )
    fun observePendingSyncCount(): Flow<Int>

    // ---- Single-item / List Snapshot Queries ----

    @Query("SELECT * FROM user_presets WHERE id = 'active_presets' LIMIT 1")
    suspend fun getUserPresets(): UserPresetsEntity?

    @Query("SELECT * FROM exchange_batches")
    suspend fun getAllExchangeBatchesRaw(): List<ExchangeBatchEntity>

    @Query("SELECT * FROM exchange_batches WHERE id = :id LIMIT 1")
    suspend fun getExchangeBatchById(id: String): ExchangeBatchEntity?

    @Query("SELECT * FROM cny_deductions")
    suspend fun getAllCnyDeductionsRaw(): List<CnyDeductionEntity>

    @Query("SELECT * FROM cny_deductions WHERE id = :id LIMIT 1")
    suspend fun getCnyDeductionById(id: String): CnyDeductionEntity?

    @Query("SELECT * FROM purchases")
    suspend fun getAllPurchasesRaw(): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchases WHERE id = :id LIMIT 1")
    suspend fun getPurchaseById(id: String): PurchaseItemEntity?

    @Query("SELECT * FROM sales")
    suspend fun getAllSalesRaw(): List<SaleRecordEntity>

    @Query("SELECT * FROM personal_uses")
    suspend fun getAllPersonalUsesRaw(): List<PersonalUseRecordEntity>

    // ---- Upserts & Deletes ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserPresets(entity: UserPresetsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExchangeBatch(entity: ExchangeBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExchangeBatches(entities: List<ExchangeBatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCnyDeduction(entity: CnyDeductionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCnyDeductions(entities: List<CnyDeductionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(entity: PurchaseItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchases(entities: List<PurchaseItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(entity: SaleRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSales(entities: List<SaleRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersonalUse(entity: PersonalUseRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersonalUses(entities: List<PersonalUseRecordEntity>)

    @Query("DELETE FROM exchange_batches WHERE id = :id")
    suspend fun hardDeleteExchangeBatch(id: String)

    @Query("DELETE FROM cny_deductions WHERE id = :id")
    suspend fun hardDeleteCnyDeduction(id: String)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun hardDeletePurchase(id: String)

    @Query("DELETE FROM sales WHERE id = :id")
    suspend fun hardDeleteSale(id: String)

    @Query("DELETE FROM personal_uses WHERE id = :id")
    suspend fun hardDeletePersonalUse(id: String)

    // ---- Atomic Business Transactions ----

    @Transaction
    suspend fun deductCnyAndUpdateSources(
        deduction: CnyDeductionEntity,
        updatedBatches: List<ExchangeBatchEntity>,
        updatedTopUps: List<CnyDeductionEntity>
    ) {
        upsertCnyDeduction(deduction)
        if (updatedBatches.isNotEmpty()) {
            upsertExchangeBatches(updatedBatches)
        }
        if (updatedTopUps.isNotEmpty()) {
            upsertCnyDeductions(updatedTopUps)
        }
    }

    @Transaction
    suspend fun markDeductionDeletedAndRestoreSources(
        deductionId: String,
        restoredBatches: List<ExchangeBatchEntity>,
        restoredTopUps: List<CnyDeductionEntity>
    ) {
        val existing = getCnyDeductionById(deductionId)
        if (existing != null) {
            upsertCnyDeduction(
                existing.copy(
                    pendingDelete = true,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        if (restoredBatches.isNotEmpty()) {
            upsertExchangeBatches(restoredBatches)
        }
        if (restoredTopUps.isNotEmpty()) {
            upsertCnyDeductions(restoredTopUps)
        }
    }

    @Transaction
    suspend fun insertPurchaseAndUpdateSources(
        purchase: PurchaseItemEntity,
        updatedBatches: List<ExchangeBatchEntity>,
        updatedTopUps: List<CnyDeductionEntity>
    ) {
        upsertPurchase(purchase)
        if (updatedBatches.isNotEmpty()) {
            upsertExchangeBatches(updatedBatches)
        }
        if (updatedTopUps.isNotEmpty()) {
            upsertCnyDeductions(updatedTopUps)
        }
    }

    @Transaction
    suspend fun markPurchaseDeletedAndRestoreSources(
        purchaseId: String,
        restoredBatches: List<ExchangeBatchEntity>,
        restoredTopUps: List<CnyDeductionEntity>
    ) {
        val existing = getPurchaseById(purchaseId)
        if (existing != null) {
            upsertPurchase(
                existing.copy(
                    pendingDelete = true,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        if (restoredBatches.isNotEmpty()) {
            upsertExchangeBatches(restoredBatches)
        }
        if (restoredTopUps.isNotEmpty()) {
            upsertCnyDeductions(restoredTopUps)
        }
    }

    @Transaction
    suspend fun insertSaleAndUpdatePurchase(
        sale: SaleRecordEntity,
        updatedPurchase: PurchaseItemEntity
    ) {
        upsertSale(sale)
        upsertPurchase(updatedPurchase)
    }

    @Transaction
    suspend fun markSaleDeletedAndRestorePurchase(
        saleId: String,
        restoredPurchase: PurchaseItemEntity?
    ) {
        val existing = getAllSalesRaw().firstOrNull { it.id == saleId }
        if (existing != null) {
            upsertSale(
                existing.copy(
                    pendingDelete = true,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        if (restoredPurchase != null) {
            upsertPurchase(restoredPurchase)
        }
    }

    @Transaction
    suspend fun insertPersonalUseAndUpdatePurchase(
        record: PersonalUseRecordEntity,
        updatedPurchase: PurchaseItemEntity
    ) {
        upsertPersonalUse(record)
        upsertPurchase(updatedPurchase)
    }

    @Transaction
    suspend fun markPersonalUseDeletedAndRestorePurchase(
        recordId: String,
        restoredPurchase: PurchaseItemEntity?
    ) {
        val existing = getAllPersonalUsesRaw().firstOrNull { it.id == recordId }
        if (existing != null) {
            upsertPersonalUse(
                existing.copy(
                    pendingDelete = true,
                    pendingSync = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        if (restoredPurchase != null) {
            upsertPurchase(restoredPurchase)
        }
    }

    // ---- Account Switching / Adoption Helpers ----

    @Query("DELETE FROM exchange_batches WHERE ownerUid != '' AND ownerUid != :newUid AND pendingSync = 0 AND pendingDelete = 0")
    suspend fun clearOtherAccountSyncedBatches(newUid: String)

    @Query("DELETE FROM cny_deductions WHERE ownerUid != '' AND ownerUid != :newUid AND pendingSync = 0 AND pendingDelete = 0")
    suspend fun clearOtherAccountSyncedDeductions(newUid: String)

    @Query("DELETE FROM purchases WHERE ownerUid != '' AND ownerUid != :newUid AND pendingSync = 0 AND pendingDelete = 0")
    suspend fun clearOtherAccountSyncedPurchases(newUid: String)

    @Query("DELETE FROM sales WHERE ownerUid != '' AND ownerUid != :newUid AND pendingSync = 0 AND pendingDelete = 0")
    suspend fun clearOtherAccountSyncedSales(newUid: String)

    @Query("DELETE FROM personal_uses WHERE ownerUid != '' AND ownerUid != :newUid AND pendingSync = 0 AND pendingDelete = 0")
    suspend fun clearOtherAccountSyncedPersonalUses(newUid: String)

    @Query("UPDATE exchange_batches SET ownerUid = :uid, pendingSync = 1 WHERE ownerUid = ''")
    suspend fun adoptLocalBatches(uid: String)

    @Query("UPDATE cny_deductions SET ownerUid = :uid, pendingSync = 1 WHERE ownerUid = ''")
    suspend fun adoptLocalDeductions(uid: String)

    @Query("UPDATE purchases SET ownerUid = :uid, pendingSync = 1 WHERE ownerUid = ''")
    suspend fun adoptLocalPurchases(uid: String)

    @Query("UPDATE sales SET ownerUid = :uid, pendingSync = 1 WHERE ownerUid = ''")
    suspend fun adoptLocalSales(uid: String)

    @Query("UPDATE personal_uses SET ownerUid = :uid, pendingSync = 1 WHERE ownerUid = ''")
    suspend fun adoptLocalPersonalUses(uid: String)

    @Transaction
    suspend fun prepareLocalStoreForAccount(newUid: String) {
        clearOtherAccountSyncedBatches(newUid)
        clearOtherAccountSyncedDeductions(newUid)
        clearOtherAccountSyncedPurchases(newUid)
        clearOtherAccountSyncedSales(newUid)
        clearOtherAccountSyncedPersonalUses(newUid)

        adoptLocalBatches(newUid)
        adoptLocalDeductions(newUid)
        adoptLocalPurchases(newUid)
        adoptLocalSales(newUid)
        adoptLocalPersonalUses(newUid)

        val presets = getUserPresets()
        if (presets != null && presets.ownerUid != newUid) {
            if (presets.ownerUid.isEmpty() || presets.pendingSync) {
                upsertUserPresets(presets.copy(ownerUid = newUid, pendingSync = true))
            } else {
                upsertUserPresets(UserPresetsEntity(ownerUid = newUid, pendingSync = false))
            }
        }
    }
}
