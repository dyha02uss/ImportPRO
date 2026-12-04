package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudSyncOutcome
import com.example.data.FormatUtils
import com.example.data.ImportProRepository
import com.example.data.local.AppPreferences
import com.example.model.BusinessCalculator
import com.example.model.CnyDeduction
import com.example.model.CnyOperationType
import com.example.model.CnyPoolCalculator
import com.example.model.DefaultBusinessPresets
import com.example.model.DeliveryCurrency
import com.example.model.DeliveryInputMode
import com.example.model.ExchangeBatch
import com.example.model.ItemStatus
import com.example.model.PersonalUseRecord
import com.example.model.PurchaseItem
import com.example.model.SaleRecord
import com.example.model.SellingExpenseDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class InventoryFilter(val labelRu: String) {
    ALL("Все"),
    IN_TRANSIT("В пути"),
    IN_STOCK("В наличии"),
    SOLD("Продано"),
    PERSONAL_USE("Личное")
}

data class GoogleAccountSnapshot(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?
)

data class MonthlyChartPoint(
    val monthKey: String,
    val monthLabel: String,
    val revenueRub: Double,
    val netProfitRub: Double,
    val expensesRub: Double
)

data class ChannelBreakdownItem(
    val channelName: String,
    val revenueRub: Double,
    val netProfitRub: Double,
    val salesCount: Int
)

data class CategoryBreakdownItem(
    val categoryName: String,
    val profitRub: Double,
    val revenueRub: Double,
    val stockCapitalRub: Double
)

data class AnalyticsSummary(
    val currentMonthNetProfitRub: Double,
    val totalNetProfitRub: Double,
    val capitalTiedInStockRub: Double,
    val totalSellingExpensesRub: Double,
    val averageRoiPercent: Double,
    val totalRevenueRub: Double,
    val totalSalesCount: Int,
    val monthlyPoints: List<MonthlyChartPoint>,
    val channelBreakdown: List<ChannelBreakdownItem>,
    val categoryBreakdown: List<CategoryBreakdownItem>
)

data class CurrencySummary(
    val totalRemainingCny: Double,
    val weightedAverageRate: Double,
    val totalSpentRub: Double,
    val totalReceivedCny: Double
)

class ImportProViewModel(
    private val repository: ImportProRepository,
    private val prefs: AppPreferences,
    private val onWidgetRefreshRequested: () -> Unit = {}
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(InventoryFilter.ALL)
    val selectedFilter: StateFlow<InventoryFilter> = _selectedFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncNotice = MutableStateFlow<String?>(null)
    val syncNotice: StateFlow<String?> = _syncNotice.asStateFlow()

    private val _authAccount = MutableStateFlow(Firebase.auth.currentUser.toSnapshot())
    val authAccount: StateFlow<GoogleAccountSnapshot?> = _authAccount.asStateFlow()

    val syncEnabled: StateFlow<Boolean> = prefs.syncEnabled
    val lastSyncMillis: StateFlow<Long> = prefs.lastSyncMillis
    val widgetBgOpacity: StateFlow<Int> = prefs.widgetBgOpacity

    private var lastBackgroundNoticeAt: Long = 0L

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount()
        .catch { emit(0) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    val hasPendingWrites: StateFlow<Boolean> = pendingSyncCount
        .map { it > 0 }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    private val userPresets: StateFlow<Pair<List<String>, List<String>>> = repository.observeUserPresets()
        .catch {
            emit(DefaultBusinessPresets.defaultCategories to DefaultBusinessPresets.defaultPlatforms)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DefaultBusinessPresets.defaultCategories to DefaultBusinessPresets.defaultPlatforms
        )

    val categories: StateFlow<List<String>> = userPresets
        .map { it.first }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DefaultBusinessPresets.defaultCategories
        )

    val platforms: StateFlow<List<String>> = userPresets
        .map { it.second }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DefaultBusinessPresets.defaultPlatforms
        )

    val exchangeBatchesState: StateFlow<UiState<List<ExchangeBatch>>> =
        repository.observeExchangeBatches()
            .map<List<ExchangeBatch>, UiState<List<ExchangeBatch>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Ошибка чтения локальных данных"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val cnyDeductionsState: StateFlow<UiState<List<CnyDeduction>>> =
        repository.observeCnyDeductions()
            .map<List<CnyDeduction>, UiState<List<CnyDeduction>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Ошибка чтения локальных данных"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val purchasesState: StateFlow<UiState<List<PurchaseItem>>> =
        repository.observePurchases()
            .map<List<PurchaseItem>, UiState<List<PurchaseItem>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Ошибка чтения локальных данных"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val salesState: StateFlow<UiState<List<SaleRecord>>> =
        repository.observeSales()
            .map<List<SaleRecord>, UiState<List<SaleRecord>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Ошибка чтения локальных данных"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val personalUsesState: StateFlow<UiState<List<PersonalUseRecord>>> =
        repository.observePersonalUses()
            .map<List<PersonalUseRecord>, UiState<List<PersonalUseRecord>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Ошибка чтения локальных данных"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val filteredPurchases: StateFlow<List<PurchaseItem>> = combine(
        purchasesState,
        _searchQuery,
        _selectedFilter
    ) { state, query, filter ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                InventoryFilter.ALL -> true
                InventoryFilter.IN_TRANSIT -> item.itemStatus == ItemStatus.IN_TRANSIT
                InventoryFilter.IN_STOCK -> item.itemStatus == ItemStatus.IN_STOCK
                InventoryFilter.SOLD -> item.itemStatus == ItemStatus.SOLD
                InventoryFilter.PERSONAL_USE -> item.itemStatus == ItemStatus.PERSONAL_USE
            }
            val matchesQuery = q.isEmpty() ||
                item.productName.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                (item.note?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val currencySummary: StateFlow<CurrencySummary> = combine(
        exchangeBatchesState,
        cnyDeductionsState
    ) { bState, dState ->
        val batches = (bState as? UiState.Success)?.data ?: emptyList()
        val operations = (dState as? UiState.Success)?.data ?: emptyList()
        val pool = CnyPoolCalculator.computeSummary(batches, operations)
        CurrencySummary(
            totalRemainingCny = pool.totalRemainingCny,
            weightedAverageRate = pool.weightedAverageRate,
            totalSpentRub = pool.totalSpentRub,
            totalReceivedCny = pool.totalReceivedCny
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CurrencySummary(0.0, 0.0, 0.0, 0.0)
    )

    val analyticsSummary: StateFlow<AnalyticsSummary> = combine(
        purchasesState,
        salesState
    ) { pState, sState ->
        val purchases = (pState as? UiState.Success)?.data ?: emptyList()
        val sales = (sState as? UiState.Success)?.data ?: emptyList()

        val nowCal = Calendar.getInstance()
        val currentMonthKey = FormatUtils.monthKey(nowCal.timeInMillis)

        val monthProfit = sales
            .filter { FormatUtils.monthKey(it.saleDateMillis) == currentMonthKey }
            .sumOf { it.netProfitRub }

        val capitalInStock = purchases
            .filter {
                it.itemStatus != ItemStatus.SOLD &&
                    it.itemStatus != ItemStatus.PERSONAL_USE &&
                    it.remainingQuantity > 0
            }
            .sumOf { it.landedCostPerUnitRub * it.remainingQuantity }

        val totalSellingExpenses = sales.sumOf { it.extraExpensesRub }
        val totalNetProfit = sales.sumOf { it.netProfitRub }
        val totalRevenue = sales.sumOf { it.grossRevenueRub }
        val totalInvestedInSold = sales.sumOf { it.cogsRub + it.extraExpensesRub }
        val avgRoi = if (totalInvestedInSold > 0.0) (totalNetProfit / totalInvestedInSold) * 100.0 else 0.0

        val monthlyPoints = sales
            .groupBy { FormatUtils.monthKey(it.saleDateMillis) }
            .entries
            .sortedBy { it.key }
            .takeLast(6)
            .map { (key, list) ->
                val sampleMillis = list.first().saleDateMillis
                MonthlyChartPoint(
                    monthKey = key,
                    monthLabel = FormatUtils.formatMonthLabel(sampleMillis),
                    revenueRub = list.sumOf { it.grossRevenueRub },
                    netProfitRub = list.sumOf { it.netProfitRub },
                    expensesRub = list.sumOf { it.cogsRub + it.extraExpensesRub }
                )
            }

        val channelBreakdown = sales
            .groupBy { it.platform.ifBlank { "Другое" } }
            .entries
            .map { (channel, list) ->
                ChannelBreakdownItem(
                    channelName = channel,
                    revenueRub = list.sumOf { it.grossRevenueRub },
                    netProfitRub = list.sumOf { it.netProfitRub },
                    salesCount = list.size
                )
            }
            .sortedByDescending { it.netProfitRub }

        val allCategoryNames = (sales.map { it.category } + purchases.map { it.category })
            .map { it.ifBlank { "Другое" } }
            .distinct()

        val categoryBreakdown = allCategoryNames.map { cat ->
            val catSales = sales.filter { it.category.ifBlank { "Другое" } == cat }
            val catPurchases = purchases.filter {
                it.category.ifBlank { "Другое" } == cat &&
                    it.itemStatus != ItemStatus.SOLD &&
                    it.itemStatus != ItemStatus.PERSONAL_USE
            }
            CategoryBreakdownItem(
                categoryName = cat,
                profitRub = catSales.sumOf { it.netProfitRub },
                revenueRub = catSales.sumOf { it.grossRevenueRub },
                stockCapitalRub = catPurchases.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }
            )
        }.sortedByDescending { it.profitRub }

        AnalyticsSummary(
            currentMonthNetProfitRub = monthProfit,
            totalNetProfitRub = totalNetProfit,
            capitalTiedInStockRub = capitalInStock,
            totalSellingExpensesRub = totalSellingExpenses,
            averageRoiPercent = avgRoi,
            totalRevenueRub = totalRevenue,
            totalSalesCount = sales.size,
            monthlyPoints = monthlyPoints,
            channelBreakdown = channelBreakdown,
            categoryBreakdown = categoryBreakdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AnalyticsSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, emptyList(), emptyList(), emptyList())
    )

    init {
        if (Firebase.auth.currentUser != null && prefs.syncEnabled.value) {
            viewModelScope.launch {
                runCloudSync(userInitiated = false)
            }
        }
    }

    fun onAuthUserChanged(user: FirebaseUser?) {
        val prevUid = _authAccount.value?.uid
        val newSnapshot = user.toSnapshot()
        _authAccount.value = newSnapshot
        if (newSnapshot != null && newSnapshot.uid != prevUid) {
            _syncNotice.value = null
            if (prefs.syncEnabled.value) {
                viewModelScope.launch {
                    runCloudSync(userInitiated = true, customSuccessMessage = "Аккаунт Google подключён, данные синхронизированы")
                }
            }
        } else if (newSnapshot == null) {
            _syncNotice.value = null
        }
    }

    fun setSyncEnabled(enabled: Boolean) {
        prefs.setSyncEnabled(enabled)
        viewModelScope.launch {
            if (enabled) {
                if (_authAccount.value != null) {
                    runCloudSync(userInitiated = true, customSuccessMessage = "Синхронизация включена и выполнена")
                } else {
                    _events.emit("Синхронизация включена. Войдите в Google-аккаунт для отправки копии в облако.")
                }
            } else {
                _syncNotice.value = null
                _events.emit("Автосинхронизация отключена. Все данные сохраняются локально.")
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            runCloudSync(userInitiated = true)
        }
    }

    fun setWidgetBackgroundOpacity(percent: Int) {
        prefs.setWidgetBgOpacity(percent)
        onWidgetRefreshRequested()
    }

    private fun triggerBackgroundSyncIfEligible() {
        if (_authAccount.value != null && prefs.syncEnabled.value) {
            viewModelScope.launch {
                runCloudSync(userInitiated = false)
            }
        }
    }

    private suspend fun runCloudSync(
        userInitiated: Boolean,
        customSuccessMessage: String? = null
    ) {
        if (_isSyncing.value && !userInitiated) return
        _isSyncing.value = true
        val outcome = try {
            repository.syncWithCloud()
        } finally {
            _isSyncing.value = false
        }

        when (outcome) {
            is CloudSyncOutcome.Success -> {
                _syncNotice.value = null
                if (userInitiated) {
                    _events.emit(customSuccessMessage ?: "Резервная копия и синхронизация выполнены")
                }
            }

            is CloudSyncOutcome.NotSignedIn -> {
                if (userInitiated) {
                    _events.emit(outcome.message)
                }
            }

            is CloudSyncOutcome.AuthExpired -> {
                _syncNotice.value = outcome.message
                val now = System.currentTimeMillis()
                if (userInitiated || now - lastBackgroundNoticeAt > BACKGROUND_NOTICE_THROTTLE_MS) {
                    lastBackgroundNoticeAt = now
                    _events.emit(outcome.message)
                }
            }

            is CloudSyncOutcome.NetworkUnavailable -> {
                _syncNotice.value = outcome.message
                val now = System.currentTimeMillis()
                if (userInitiated || now - lastBackgroundNoticeAt > BACKGROUND_NOTICE_THROTTLE_MS) {
                    lastBackgroundNoticeAt = now
                    _events.emit(outcome.message)
                }
            }

            is CloudSyncOutcome.Error -> {
                _syncNotice.value = outcome.message
                val now = System.currentTimeMillis()
                if (userInitiated || now - lastBackgroundNoticeAt > BACKGROUND_NOTICE_THROTTLE_MS) {
                    lastBackgroundNoticeAt = now
                    _events.emit(outcome.message)
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedFilter(filter: InventoryFilter) {
        _selectedFilter.value = filter
    }

    fun addExchangeBatch(
        exchangeDateMillis: Long,
        spentRub: Double,
        receivedCny: Double,
        note: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addExchangeBatch(
                exchangeDateMillis = exchangeDateMillis,
                spentRub = spentRub,
                receivedCny = receivedCny,
                note = note
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Партия обмена добавлена")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось сохранить партию обмена") }
            )
        }
    }

    fun deleteExchangeBatch(batchId: String) {
        viewModelScope.launch {
            val result = repository.deleteExchangeBatch(batchId)
            result.fold(
                onSuccess = {
                    _events.emit("Партия обмена удалена")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось удалить партию") }
            )
        }
    }

    fun addCnyTopUp(
        operationDateMillis: Long,
        amountCny: Double,
        rateOrNull: Double?,
        rubEquivalentOrNull: Double?,
        comment: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addCnyTopUp(
                operationDateMillis = operationDateMillis,
                amountCny = amountCny,
                rateOrNull = rateOrNull,
                rubEquivalentOrNull = rubEquivalentOrNull,
                comment = comment
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("На баланс зачислено ${FormatUtils.formatCny(amountCny)}")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось зачислить юани") }
            )
        }
    }

    fun deductCny(
        deductionDateMillis: Long,
        amountCny: Double,
        reason: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deductCnyFromGeneralBalance(
                deductionDateMillis = deductionDateMillis,
                amountCny = amountCny,
                reason = reason
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Списано ${FormatUtils.formatCny(amountCny)} с общего баланса")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось списать юани") }
            )
        }
    }

    fun deleteCnyOperation(operation: CnyDeduction) {
        viewModelScope.launch {
            val result = repository.deleteCnyOperation(operation)
            result.fold(
                onSuccess = {
                    val msg = if (operation.opType == CnyOperationType.TOP_UP) {
                        "Запись о приходе удалена"
                    } else if (operation.allocationsJson.isNotBlank() || operation.batchId.isNotBlank()) {
                        "Списание удалено, ${FormatUtils.formatCny(operation.amountCny)} возвращено на баланс"
                    } else {
                        "Запись о списании удалена"
                    }
                    _events.emit(msg)
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось удалить операцию") }
            )
        }
    }

    fun addPurchase(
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
        note: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addPurchaseWithGeneralBalanceDeduction(
                purchaseDateMillis = purchaseDateMillis,
                productName = productName,
                category = category,
                useManualRate = useManualRate,
                manualRate = manualRate,
                unitPriceCny = unitPriceCny,
                priceInputMode = priceInputMode,
                quantity = quantity,
                agentFeePercent = agentFeePercent,
                deliveryCurrency = deliveryCurrency,
                deliveryInputMode = deliveryInputMode,
                deliveryInputAmount = deliveryInputAmount,
                deductCnyDeliveryFromBalance = deductCnyDeliveryFromBalance,
                initialStatus = initialStatus,
                photoBase64 = photoBase64,
                note = note
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Закупка сохранена, себестоимость рассчитана")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось сохранить закупку") }
            )
        }
    }

    fun updatePurchaseStatus(purchase: PurchaseItem, newStatus: ItemStatus) {
        viewModelScope.launch {
            val result = repository.updatePurchaseStatus(
                purchaseId = purchase.id,
                newStatus = newStatus,
                remainingQuantity = purchase.remainingQuantity
            )
            result.fold(
                onSuccess = {
                    _events.emit("Статус обновлён: ${newStatus.labelRu}")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось обновить статус") }
            )
        }
    }

    fun updatePurchaseDetails(
        purchaseId: String,
        productName: String,
        category: String,
        status: ItemStatus,
        purchaseDateMillis: Long,
        photoBase64: String?,
        note: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updatePurchaseDetails(
                purchaseId = purchaseId,
                productName = productName,
                category = category,
                status = status,
                purchaseDateMillis = purchaseDateMillis,
                photoBase64 = photoBase64,
                note = note
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Товар обновлён")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось обновить товар") }
            )
        }
    }

    fun deletePurchase(purchase: PurchaseItem) {
        viewModelScope.launch {
            val result = repository.deletePurchaseAndRestoreBalance(purchase)
            result.fold(
                onSuccess = {
                    _events.emit("Закупка удалена")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось удалить закупку") }
            )
        }
    }

    fun recordSale(
        purchase: PurchaseItem,
        saleDateMillis: Long,
        soldQuantity: Int,
        salePricePerUnitRub: Double,
        platform: String,
        expenseDrafts: List<SellingExpenseDraft>,
        quickExtraRub: Double,
        quickBreakdownNote: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val calc = BusinessCalculator.calculateSaleProfit(
                soldQuantity = soldQuantity,
                salePricePerUnitRub = salePricePerUnitRub,
                landedCostPerUnitRub = purchase.landedCostPerUnitRub,
                expenseDrafts = expenseDrafts,
                quickExtraRub = quickExtraRub,
                quickBreakdownNote = quickBreakdownNote
            )
            val result = repository.recordSaleWithInventoryUpdate(
                purchase = purchase,
                saleDateMillis = saleDateMillis,
                soldQuantity = soldQuantity,
                salePricePerUnitRub = salePricePerUnitRub,
                platform = platform,
                extraExpensesRub = calc.extraExpensesRub,
                expensesBreakdown = calc.breakdownText,
                expenseTags = calc.expenseTags,
                grossRevenueRub = calc.grossRevenueRub,
                cogsRub = calc.cogsRub,
                netProfitRub = calc.netProfitRub,
                roiPercent = calc.roiPercent
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Продажа оформлена! Прибыль: ${FormatUtils.formatSignedRub(calc.netProfitRub)}")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось оформить продажу") }
            )
        }
    }

    fun deleteSale(sale: SaleRecord) {
        viewModelScope.launch {
            val purchases = (purchasesState.value as? UiState.Success)?.data ?: emptyList()
            val purchase = purchases.firstOrNull { it.id == sale.purchaseId }
            val result = repository.deleteSaleAndRestoreInventory(sale, purchase)
            result.fold(
                onSuccess = {
                    _events.emit("Продажа отменена, остаток восстановлен")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось отменить продажу") }
            )
        }
    }

    fun recordPersonalUse(
        purchase: PurchaseItem,
        dateMillis: Long,
        quantity: Int,
        note: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val sales = (salesState.value as? UiState.Success)?.data ?: emptyList()
            val hasExistingSales = sales.any { it.purchaseId == purchase.id }
            val result = repository.recordPersonalUseWithInventoryUpdate(
                purchase = purchase,
                hasExistingSales = hasExistingSales,
                dateMillis = dateMillis,
                quantity = quantity,
                note = note
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Списано в личное пользование: $quantity шт.")
                    onSuccess()
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось списать товар") }
            )
        }
    }

    fun deletePersonalUse(record: PersonalUseRecord) {
        viewModelScope.launch {
            val purchases = (purchasesState.value as? UiState.Success)?.data ?: emptyList()
            val purchase = purchases.firstOrNull { it.id == record.purchaseId }
            val result = repository.deletePersonalUseAndRestoreInventory(record, purchase)
            result.fold(
                onSuccess = {
                    _events.emit("Списание себе отменено, остаток восстановлен")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось отменить списание") }
            )
        }
    }

    fun savePresets(newCategories: List<String>, newPlatforms: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateUserPresets(newCategories, newPlatforms)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.emit("Справочники сохранены")
                    triggerBackgroundSyncIfEligible()
                },
                onFailure = { _events.emit(it.localizedMessage ?: "Не удалось сохранить справочники") }
            )
        }
    }

    private fun FirebaseUser?.toSnapshot(): GoogleAccountSnapshot? {
        val u = this ?: return null
        return GoogleAccountSnapshot(
            uid = u.uid,
            displayName = u.displayName?.takeIf { it.isNotBlank() } ?: "Предприниматель",
            email = u.email,
            photoUrl = u.photoUrl?.toString()
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val BACKGROUND_NOTICE_THROTTLE_MS = 25_000L
    }
}
