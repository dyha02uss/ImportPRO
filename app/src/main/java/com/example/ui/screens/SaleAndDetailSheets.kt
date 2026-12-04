package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.model.BusinessCalculator
import com.example.model.ItemStatus
import com.example.model.PersonalUseRecord
import com.example.model.PurchaseItem
import com.example.model.SaleRecord
import com.example.model.SellingExpenseDraft
import com.example.ui.components.DatePickerField
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseDetailSheet(
    purchase: PurchaseItem,
    salesForPurchase: List<SaleRecord>,
    personalUsesForPurchase: List<PersonalUseRecord>,
    onDismiss: () -> Unit,
    onRecordSaleClick: () -> Unit,
    onPersonalUseClick: () -> Unit,
    onEditClick: () -> Unit,
    onStatusChange: (ItemStatus) -> Unit,
    onDeletePurchase: () -> Unit,
    onDeleteSale: (SaleRecord) -> Unit,
    onDeletePersonalUse: (PersonalUseRecord) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finance = LocalFinanceColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Photo + Title + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductThumbnail(
                    photoBase64 = purchase.photoBase64,
                    category = purchase.category,
                    size = 64.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = purchase.productName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(status = purchase.itemStatus)
                        Text(
                            text = purchase.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Редактировать товар")
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить закупку",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Prominent Record Sale & Personal Use CTAs
            if (purchase.remainingQuantity > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRecordSaleClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("record_sale_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = finance.profit
                        )
                    ) {
                        Icon(Icons.Rounded.PointOfSale, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Оформить продажу (ост. ${purchase.remainingQuantity} шт.)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onPersonalUseClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("personal_use_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.PersonOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "В личное пользование",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Quick status switcher
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Статус партии",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val manualStatuses = listOf(ItemStatus.IN_TRANSIT, ItemStatus.IN_STOCK, ItemStatus.SOLD)
                    manualStatuses.forEachIndexed { idx, st ->
                        SegmentedButton(
                            selected = purchase.itemStatus == st,
                            onClick = { onStatusChange(st) },
                            shape = SegmentedButtonDefaults.itemShape(idx, manualStatuses.size)
                        ) {
                            Text(st.labelRu, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Full Landed Cost Breakdown Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Структура себестоимости",
                        style = MaterialTheme.typography.titleSmall
                    )
                    PreviewRow("Дата закупки", FormatUtils.formatDate(purchase.purchaseDateMillis))
                    PreviewRow(
                        "Количество (остаток / всего)",
                        "${purchase.remainingQuantity} / ${purchase.quantity} шт."
                    )
                    PreviewRow("Цена за 1 шт. в Китае", FormatUtils.formatCny(purchase.unitPriceCny))
                    PreviewRow("Комиссия посредника", "${purchase.agentFeePercent.toInt()}%")
                    PreviewRow("Применённый курс", FormatUtils.formatRate(purchase.exchangeRateUsed))
                    if (purchase.totalCnyDeducted > 0.0) {
                        PreviewRow("Списано с баланса ¥", FormatUtils.formatCny(purchase.totalCnyDeducted))
                    }
                    PreviewRow("База товара (₽)", FormatUtils.formatRub(purchase.baseCostRub, showDecimals = true))
                    PreviewRow("Доставка из Китая (₽)", FormatUtils.formatRub(purchase.deliveryCostRub, showDecimals = true))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PreviewRow(
                        "Итого вся закупка",
                        FormatUtils.formatRub(purchase.totalLandedCostRub, showDecimals = true),
                        isBold = true
                    )
                    PreviewRow(
                        "Себестоимость 1 шт.",
                        FormatUtils.formatRub(purchase.landedCostPerUnitRub, showDecimals = true),
                        isBold = true,
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (!purchase.note.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Заметка: ${purchase.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Sales history for this batch
            Text(
                text = "История продаж (${salesForPurchase.size})",
                style = MaterialTheme.typography.titleMedium
            )

            if (salesForPurchase.isEmpty()) {
                Text(
                    text = "По этой закупке ещё не было продаж.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                salesForPurchase.forEach { sale ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${FormatUtils.formatDate(sale.saleDateMillis)} • ${sale.platform}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(
                                    onClick = { onDeleteSale(sale) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Отменить продажу",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${sale.soldQuantity} шт. × ${FormatUtils.formatRub(sale.salePricePerUnitRub)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "${FormatUtils.formatSignedRub(sale.netProfitRub)} (${FormatUtils.formatPercent(sale.roiPercent)})",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (sale.netProfitRub >= 0) finance.profit else finance.expense
                                )
                            }
                            if (sale.extraExpensesRub > 0.0) {
                                Text(
                                    text = "Доп. расходы: -${FormatUtils.formatRub(sale.extraExpensesRub)}${
                                        if (!sale.expensesBreakdown.isNullOrBlank()) " (${sale.expensesBreakdown})" else ""
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = finance.expense
                                )
                            }
                        }
                    }
                }
            }

            if (personalUsesForPurchase.isNotEmpty()) {
                Text(
                    text = "В личное пользование (${personalUsesForPurchase.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                personalUsesForPurchase.forEach { record ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${FormatUtils.formatDate(record.dateMillis)} • Списано себе",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(
                                    onClick = { onDeletePersonalUse(record) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Отменить списание себе",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${record.quantity} шт.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Себестоимость: ${FormatUtils.formatRub(record.totalCostRub, showDecimals = true)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!record.note.isNullOrBlank()) {
                                Text(
                                    text = record.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить закупку?") },
            text = {
                Text(
                    if (purchase.totalCnyDeducted > 0.0) {
                        "Товар «${purchase.productName}» будет удалён со склада, а списанные юани (${
                            FormatUtils.formatCny(purchase.totalCnyDeducted)
                        }) вернутся на общий баланс юаней."
                    } else {
                        "Товар «${purchase.productName}» будет удалён со склада."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePurchase()
                    }
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordSaleSheet(
    purchase: PurchaseItem,
    platforms: List<String>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmSale: (
        saleDateMillis: Long,
        soldQuantity: Int,
        salePricePerUnitRub: Double,
        platform: String,
        expenseDrafts: List<SellingExpenseDraft>,
        quickExtraRub: Double,
        quickBreakdownNote: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finance = LocalFinanceColors.current

    var saleDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var soldQuantity by remember { mutableIntStateOf(1.coerceAtMost(purchase.remainingQuantity)) }
    var salePriceText by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf(platforms.firstOrNull() ?: "Авито") }

    val expenseDrafts = remember { mutableStateListOf<SellingExpenseDraft>() }
    var newExpLabel by remember { mutableStateOf("") }
    var newExpAmountText by remember { mutableStateOf("") }
    var newExpIsPercent by remember { mutableStateOf(false) }

    var quickExtraRubText by remember { mutableStateOf("") }
    var quickNoteText by remember { mutableStateOf("") }

    val salePrice = FormatUtils.parseNumberInput(salePriceText) ?: 0.0
    val quickExtraRub = FormatUtils.parseNumberInput(quickExtraRubText) ?: 0.0

    val calc = BusinessCalculator.calculateSaleProfit(
        soldQuantity = soldQuantity,
        salePricePerUnitRub = salePrice,
        landedCostPerUnitRub = purchase.landedCostPerUnitRub,
        expenseDrafts = expenseDrafts,
        quickExtraRub = quickExtraRub,
        quickBreakdownNote = quickNoteText
    )

    val canSave = soldQuantity in 1..purchase.remainingQuantity && salePrice > 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Оформление продажи",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${purchase.productName} • себест. ${
                    FormatUtils.formatRub(purchase.landedCostPerUnitRub, showDecimals = true)
                }/шт.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            DatePickerField(
                label = "Дата продажи",
                dateMillis = saleDateMillis,
                onDateSelected = { saleDateMillis = it }
            )

            // Quantity stepper (supports partial sales)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Продано (шт.)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Доступно: ${purchase.remainingQuantity} шт.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (soldQuantity > 1) soldQuantity-- },
                            enabled = soldQuantity > 1
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Уменьшить")
                        }
                        Text(
                            text = "$soldQuantity",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (soldQuantity < purchase.remainingQuantity) soldQuantity++ },
                            enabled = soldQuantity < purchase.remainingQuantity
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Увеличить")
                        }
                        if (purchase.remainingQuantity > 1) {
                            TextButton(onClick = { soldQuantity = purchase.remainingQuantity }) {
                                Text("Все")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = salePriceText,
                onValueChange = { salePriceText = it },
                label = { Text("Цена продажи за 1 шт. (₽) *") },
                placeholder = { Text("Например: 5900") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sale_price_input")
            )

            // Sales platform chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Площадка продажи",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    platforms.forEach { plat ->
                        FilterChip(
                            selected = selectedPlatform == plat,
                            onClick = { selectedPlatform = plat },
                            label = { Text(plat) }
                        )
                    }
                }
            }

            // Extra Selling Expenses Section
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Доп. расходы на продажу",
                        style = MaterialTheme.typography.titleSmall
                    )

                    // Quick presets for Russian reselling
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                expenseDrafts.add(
                                    SellingExpenseDraft(UUID.randomUUID().toString(), "Комиссия Авито", 5.0, true)
                                )
                            },
                            label = { Text("+ Авито 5%") }
                        )
                        AssistChip(
                            onClick = {
                                expenseDrafts.add(
                                    SellingExpenseDraft(UUID.randomUUID().toString(), "Комиссия Авито", 7.0, true)
                                )
                            },
                            label = { Text("+ Авито 7%") }
                        )
                        AssistChip(
                            onClick = {
                                expenseDrafts.add(
                                    SellingExpenseDraft(UUID.randomUUID().toString(), "Продвижение XL", 350.0, false)
                                )
                            },
                            label = { Text("+ Продвижение 350 ₽") }
                        )
                        AssistChip(
                            onClick = {
                                expenseDrafts.add(
                                    SellingExpenseDraft(UUID.randomUUID().toString(), "Упаковка / пупырка", 150.0, false)
                                )
                            },
                            label = { Text("+ Упаковка 150 ₽") }
                        )
                    }

                    if (expenseDrafts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            expenseDrafts.forEach { draft ->
                                val resolvedRub = draft.resolvedRub(calc.grossRevenueRub)
                                InputChip(
                                    selected = true,
                                    onClick = { expenseDrafts.remove(draft) },
                                    label = {
                                        Text(
                                            text = if (draft.isPercent) {
                                                "${draft.label} ${draft.amount.toInt()}% (${FormatUtils.formatRub(resolvedRub)})"
                                            } else {
                                                "${draft.label} ${FormatUtils.formatRub(draft.amount)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Удалить расход",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Custom expense adder row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newExpLabel,
                            onValueChange = { newExpLabel = it },
                            label = { Text("Статья расхода") },
                            placeholder = { Text("Такси / СДЭК") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = newExpAmountText,
                            onValueChange = { newExpAmountText = it },
                            label = { Text(if (newExpIsPercent) "%" else "₽") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = !newExpIsPercent,
                                onClick = { newExpIsPercent = false },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("₽") }
                            SegmentedButton(
                                selected = newExpIsPercent,
                                onClick = { newExpIsPercent = true },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("%") }
                        }

                        OutlinedButton(
                            onClick = {
                                val amt = FormatUtils.parseNumberInput(newExpAmountText) ?: 0.0
                                if (amt > 0.0) {
                                    expenseDrafts.add(
                                        SellingExpenseDraft(
                                            id = UUID.randomUUID().toString(),
                                            label = newExpLabel.trim().ifBlank { "Доп. расход" },
                                            amount = amt,
                                            isPercent = newExpIsPercent
                                        )
                                    )
                                    newExpLabel = ""
                                    newExpAmountText = ""
                                }
                            },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Добавить тег")
                        }
                    }

                    // Quick total + note fallback
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickExtraRubText,
                            onValueChange = { quickExtraRubText = it },
                            label = { Text("Быстрая сумма (₽)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.85f)
                        )
                        OutlinedTextField(
                            value = quickNoteText,
                            onValueChange = { quickNoteText = it },
                            label = { Text("Расшифровка") },
                            placeholder = { Text("Упаковка и доставка") },
                            singleLine = true,
                            modifier = Modifier.weight(1.15f)
                        )
                    }
                }
            }

            // Live Profit & ROI Preview Card BEFORE Saving
            Surface(
                color = if (calc.netProfitRub >= 0.0) {
                    finance.profitContainer.copy(alpha = 0.7f)
                } else {
                    finance.expenseContainer.copy(alpha = 0.7f)
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Итог сделки (до сохранения)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    PreviewRow("Выручка", FormatUtils.formatRub(calc.grossRevenueRub))
                    PreviewRow("Себестоимость ($soldQuantity шт.)", "-${FormatUtils.formatRub(calc.cogsRub)}")
                    PreviewRow(
                        "Доп. расходы на продажу",
                        "-${FormatUtils.formatRub(calc.extraExpensesRub)}",
                        valueColor = finance.expense
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PreviewRow(
                        label = "Чистая прибыль на руки",
                        value = FormatUtils.formatSignedRub(calc.netProfitRub),
                        isBold = true,
                        valueColor = if (calc.netProfitRub >= 0.0) finance.profit else finance.expense
                    )
                    PreviewRow(
                        label = "Реальная рентабельность (ROI)",
                        value = FormatUtils.formatPercent(calc.roiPercent),
                        isBold = true,
                        valueColor = if (calc.roiPercent >= 0.0) finance.profit else finance.expense
                    )
                }
            }

            Button(
                onClick = {
                    onConfirmSale(
                        saleDateMillis,
                        soldQuantity,
                        salePrice,
                        selectedPlatform,
                        expenseDrafts.toList(),
                        quickExtraRub,
                        quickNoteText
                    )
                },
                enabled = canSave && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_sale_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = finance.profit
                )
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Зафиксировать продажу", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalUseSheet(
    purchase: PurchaseItem,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (dateMillis: Long, quantity: Int, note: String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var quantity by remember { mutableIntStateOf(1.coerceAtMost(purchase.remainingQuantity)) }
    var noteText by remember { mutableStateOf("") }

    val totalWrittenOffRub = purchase.landedCostPerUnitRub * quantity
    val isValid = quantity in 1..purchase.remainingQuantity

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Списание в личное пользование",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${purchase.productName} • себест. ${
                    FormatUtils.formatRub(purchase.landedCostPerUnitRub, showDecimals = true)
                }/шт.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            DatePickerField(
                label = "Дата списания",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Забрать себе (шт.)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Доступно на складе: ${purchase.remainingQuantity} шт.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (quantity > 1) quantity-- },
                            enabled = quantity > 1
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Уменьшить")
                        }
                        Text(
                            text = "$quantity",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (quantity < purchase.remainingQuantity) quantity++ },
                            enabled = quantity < purchase.remainingQuantity
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Увеличить")
                        }
                        if (purchase.remainingQuantity > 1) {
                            TextButton(onClick = { quantity = purchase.remainingQuantity }) {
                                Text("Все")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Комментарий (необязательно)") },
                placeholder = { Text("Например: оставил себе / подарок") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personal_use_note_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreviewRow("Спишется со склада", "$quantity шт.")
                    PreviewRow(
                        "Выйдет из замороженных средств",
                        FormatUtils.formatRub(totalWrittenOffRub, showDecimals = true),
                        isBold = true
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Не учитывается в выручке, чистой прибыли, рентабельности и статистике продаж.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Button(
                onClick = { onConfirm(dateMillis, quantity, noteText) },
                enabled = isValid && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_personal_use_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Списать в личное пользование", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
