package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.FormatUtils
import com.example.model.ItemStatus
import com.example.model.PersonalUseRecord
import com.example.model.PurchaseItem
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.ImportProViewModel
import com.example.viewmodel.InventoryFilter
import com.example.viewmodel.UiState

@Composable
fun InventoryScreen(
    viewModel: ImportProViewModel,
    openAddPurchaseRequestId: Long = 0L,
    onAddPurchaseRequestConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val purchasesState by viewModel.purchasesState.collectAsStateWithLifecycle()
    val filteredPurchases by viewModel.filteredPurchases.collectAsStateWithLifecycle()
    val currencySummary by viewModel.currencySummary.collectAsStateWithLifecycle()
    val salesState by viewModel.salesState.collectAsStateWithLifecycle()
    val personalUsesState by viewModel.personalUsesState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val platforms by viewModel.platforms.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var selectedPurchaseId by remember { mutableStateOf<String?>(null) }
    var editingPurchase by remember { mutableStateOf<PurchaseItem?>(null) }
    var recordingSaleFor by remember { mutableStateOf<PurchaseItem?>(null) }
    var recordingPersonalUseFor by remember { mutableStateOf<PurchaseItem?>(null) }

    androidx.compose.runtime.LaunchedEffect(openAddPurchaseRequestId) {
        if (openAddPurchaseRequestId > 0L) {
            selectedPurchaseId = null
            showAddSheet = true
            onAddPurchaseRequestConsumed()
        }
    }

    val allPurchases = (purchasesState as? UiState.Success)?.data ?: emptyList()
    val allSales = (salesState as? UiState.Success)?.data ?: emptyList()
    val allPersonalUses = (personalUsesState as? UiState.Success)?.data ?: emptyList()
    val selectedPurchase = allPurchases.firstOrNull { it.id == selectedPurchaseId }

    val activeStockCount = remember(allPurchases) {
        allPurchases.filter {
            it.itemStatus != ItemStatus.SOLD &&
                it.itemStatus != ItemStatus.PERSONAL_USE &&
                it.remainingQuantity > 0
        }.sumOf { it.remainingQuantity }
    }
    val activeStockRub = remember(allPurchases) {
        allPurchases.filter {
            it.itemStatus != ItemStatus.SOLD &&
                it.itemStatus != ItemStatus.PERSONAL_USE &&
                it.remainingQuantity > 0
        }.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_purchase_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Добавить закупку")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick summary header strip
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Склад и в пути",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$activeStockCount шт. • ${FormatUtils.formatRub(activeStockRub)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Всего позиций: ${allPurchases.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = {
                            Text(
                                text = "Поиск: товар, категория, заметка",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_search_input")
                    )
                }

                // Filter chips
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InventoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { viewModel.setSelectedFilter(filter) },
                                label = { Text(filter.labelRu) },
                                modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                when (val state = purchasesState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (filteredPurchases.isEmpty()) {
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_empty_inventory),
                                            contentDescription = "Склад пуст",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(150.dp)
                                                .clip(MaterialTheme.shapes.large)
                                        )
                                        Text(
                                            text = if (allPurchases.isEmpty()) {
                                                "Закупок пока нет"
                                            } else {
                                                "Ничего не найдено"
                                            },
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (allPurchases.isEmpty()) {
                                                "Добавьте первую закупку из Китая — приложение рассчитает себестоимость 1 шт. с учётом курса юаня, комиссии посредника и доставки."
                                            } else {
                                                "Попробуйте изменить поисковый запрос или фильтр статуса."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        if (allPurchases.isEmpty()) {
                                            Button(onClick = { showAddSheet = true }) {
                                                Text("Добавить закупку")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            items(filteredPurchases, key = { it.id }) { item ->
                                PurchaseCard(
                                    item = item,
                                    onClick = { selectedPurchaseId = item.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddPurchaseSheet(
            categories = categories,
            currencySummary = currencySummary,
            isBusy = isBusy,
            onDismiss = { showAddSheet = false },
            onSave = { purchaseDateMillis, productName, category, useManualRate, manualRate, unitPriceCny, priceInputMode, quantity, agentFeePercent, deliveryCurrency, deliveryInputMode, deliveryInputAmount, deductCnyDeliveryFromBalance, initialStatus, photoBase64, note ->
                viewModel.addPurchase(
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
                    note = note,
                    onSuccess = { showAddSheet = false }
                )
            }
        )
    }

    selectedPurchase?.let { purchase ->
        val itemSales = remember(allSales, purchase.id) {
            allSales.filter { it.purchaseId == purchase.id }
        }
        val itemPersonalUses = remember(allPersonalUses, purchase.id) {
            allPersonalUses.filter { it.purchaseId == purchase.id }
        }
        PurchaseDetailSheet(
            purchase = purchase,
            salesForPurchase = itemSales,
            personalUsesForPurchase = itemPersonalUses,
            onDismiss = { selectedPurchaseId = null },
            onRecordSaleClick = {
                recordingSaleFor = purchase
            },
            onPersonalUseClick = {
                recordingPersonalUseFor = purchase
            },
            onEditClick = {
                editingPurchase = purchase
            },
            onStatusChange = { newStatus ->
                viewModel.updatePurchaseStatus(purchase, newStatus)
            },
            onDeletePurchase = {
                viewModel.deletePurchase(purchase)
                selectedPurchaseId = null
            },
            onDeleteSale = { sale ->
                viewModel.deleteSale(sale)
            },
            onDeletePersonalUse = { record ->
                viewModel.deletePersonalUse(record)
            }
        )
    }

    editingPurchase?.let { purchase ->
        EditPurchaseSheet(
            purchase = purchase,
            categories = categories,
            isBusy = isBusy,
            onDismiss = { editingPurchase = null },
            onSave = { name, cat, st, date, photo, note ->
                viewModel.updatePurchaseDetails(
                    purchaseId = purchase.id,
                    productName = name,
                    category = cat,
                    status = st,
                    purchaseDateMillis = date,
                    photoBase64 = photo,
                    note = note,
                    onSuccess = { editingPurchase = null }
                )
            }
        )
    }

    recordingSaleFor?.let { purchase ->
        RecordSaleSheet(
            purchase = purchase,
            platforms = platforms,
            isBusy = isBusy,
            onDismiss = { recordingSaleFor = null },
            onConfirmSale = { dateMillis, soldQty, salePrice, platform, expenseDrafts, quickExtraRub, quickNote ->
                viewModel.recordSale(
                    purchase = purchase,
                    saleDateMillis = dateMillis,
                    soldQuantity = soldQty,
                    salePricePerUnitRub = salePrice,
                    platform = platform,
                    expenseDrafts = expenseDrafts,
                    quickExtraRub = quickExtraRub,
                    quickBreakdownNote = quickNote,
                    onSuccess = { recordingSaleFor = null }
                )
            }
        )
    }

    recordingPersonalUseFor?.let { purchase ->
        PersonalUseSheet(
            purchase = purchase,
            isBusy = isBusy,
            onDismiss = { recordingPersonalUseFor = null },
            onConfirm = { dateMillis, quantity, note ->
                viewModel.recordPersonalUse(
                    purchase = purchase,
                    dateMillis = dateMillis,
                    quantity = quantity,
                    note = note,
                    onSuccess = { recordingPersonalUseFor = null }
                )
            }
        )
    }
}

@Composable
private fun PurchaseCard(
    item: PurchaseItem,
    onClick: () -> Unit
) {
    val finance = LocalFinanceColors.current

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("purchase_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumbnail(
                photoBase64 = item.photoBase64,
                category = item.category,
                size = 58.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(status = item.itemStatus)
                }

                Text(
                    text = "${item.category} • ${FormatUtils.formatDate(item.purchaseDateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Остаток: ${item.remainingQuantity} из ${item.quantity} шт.",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.remainingQuantity > 0) finance.profit else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${FormatUtils.formatRub(item.landedCostPerUnitRub, showDecimals = true)} / шт.",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
