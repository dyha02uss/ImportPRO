package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.ImageUtils
import com.example.model.BusinessCalculator
import com.example.model.DeliveryCurrency
import com.example.model.DeliveryInputMode
import com.example.model.ItemStatus
import com.example.model.PurchaseItem
import com.example.ui.components.DatePickerField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.CurrencySummary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPurchaseSheet(
    categories: List<String>,
    currencySummary: CurrencySummary,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        purchaseDateMillis: Long,
        productName: String,
        category: String,
        useManualRate: Boolean,
        manualRate: Double,
        unitPriceCny: Double,
        priceInputMode: DeliveryInputMode,
        quantity: Int,
        agentFeePercent: Double,
        deliveryCurrency: DeliveryCurrency,
        deliveryInputMode: DeliveryInputMode,
        deliveryInputAmount: Double,
        deductCnyDeliveryFromBalance: Boolean,
        initialStatus: ItemStatus,
        photoBase64: String?,
        note: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finance = LocalFinanceColors.current

    val hasWeightedRate = currencySummary.weightedAverageRate > 0.0

    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var productName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull() ?: "Другое") }
    var useManualRate by remember { mutableStateOf(false) }
    var hasUserEditedManualRate by remember { mutableStateOf(false) }
    var manualRateText by remember {
        mutableStateOf(
            if (hasWeightedRate) {
                String.format(java.util.Locale.US, "%.2f", currencySummary.weightedAverageRate)
            } else {
                ""
            }
        )
    }
    androidx.compose.runtime.LaunchedEffect(currencySummary.weightedAverageRate) {
        if (currencySummary.weightedAverageRate > 0.0 && !hasUserEditedManualRate) {
            manualRateText = String.format(
                java.util.Locale.US,
                "%.2f",
                currencySummary.weightedAverageRate
            )
        }
    }

    var priceInputMode by remember { mutableStateOf(DeliveryInputMode.PER_UNIT) }
    var priceCnyText by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("") }
    var agentFeePercent by remember { mutableDoubleStateOf(0.0) }
    var deliveryCurrency by remember { mutableStateOf(DeliveryCurrency.RUB) }
    var deliveryInputMode by remember { mutableStateOf(DeliveryInputMode.TOTAL) }
    var deliveryAmountText by remember { mutableStateOf("") }
    var deductCnyDeliveryFromBalance by remember { mutableStateOf(true) }
    var initialStatus by remember { mutableStateOf(ItemStatus.IN_TRANSIT) }
    var noteText by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                photoBase64 = ImageUtils.compressUriToBase64(context, uri)
                isProcessingPhoto = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                isProcessingPhoto = true
                photoBase64 = ImageUtils.compressUriToBase64(context, uri)
                isProcessingPhoto = false
            }
        }
    }

    val effectiveManualMode = useManualRate || !hasWeightedRate
    val effectiveRate = if (effectiveManualMode) {
        FormatUtils.parseNumberInput(manualRateText) ?: 0.0
    } else {
        currencySummary.weightedAverageRate
    }
    val priceInputCny = FormatUtils.parseNumberInput(priceCnyText) ?: 0.0
    val parsedQuantity = if (quantityText.isBlank()) 1 else (quantityText.trim().toIntOrNull() ?: 0)
    val quantity = parsedQuantity.coerceAtLeast(0)
    val deliveryInputAmount = FormatUtils.parseNumberInput(deliveryAmountText) ?: 0.0

    val calc = BusinessCalculator.calculateLandedCost(
        unitPriceCny = priceInputCny,
        quantity = quantity.coerceAtLeast(1),
        agentFeePercent = agentFeePercent,
        effectiveRate = effectiveRate,
        deliveryCurrency = deliveryCurrency,
        deliveryInputMode = deliveryInputMode,
        deliveryInputAmount = deliveryInputAmount,
        deductCnyDeliveryFromBatch = deductCnyDeliveryFromBalance,
        priceInputMode = priceInputMode
    )

    val canSave = productName.trim().isNotEmpty() &&
        priceInputCny > 0.0 &&
        quantity >= 1 &&
        effectiveRate > 0.0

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
                text = "Новая закупка товара",
                style = MaterialTheme.typography.headlineSmall
            )

            // Photo Picker + Camera Row
            PhotoPickerSection(
                photoBase64 = photoBase64,
                isProcessing = isProcessingPhoto,
                onPickGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakePhoto = {
                    val uri = ImageUtils.createCameraImageUri(context)
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                onClearPhoto = { photoBase64 = null }
            )

            DatePickerField(
                label = "Дата покупки",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )

            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("Название товара *") },
                placeholder = { Text("Например: Видеорегистратор 70mai A800S") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_name_input")
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Категория",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            // Unified General CNY Balance & Weighted Rate
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Общий баланс юаней",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatCny(currencySummary.totalRemainingCny),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (currencySummary.totalRemainingCny >= calc.totalCnyDeducted) {
                                    finance.profit
                                } else {
                                    finance.transit
                                }
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Средний курс",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (hasWeightedRate) {
                                    FormatUtils.formatRate(currencySummary.weightedAverageRate)
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ввести курс вручную",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (effectiveManualMode) {
                                    "Себестоимость считается по ручному курсу"
                                } else {
                                    "Используется средневзвешенный курс баланса"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = effectiveManualMode,
                            onCheckedChange = { checked ->
                                useManualRate = checked
                                if (checked && hasWeightedRate && manualRateText.isBlank()) {
                                    manualRateText = String.format(
                                        java.util.Locale.US,
                                        "%.2f",
                                        currencySummary.weightedAverageRate
                                    )
                                }
                            },
                            enabled = hasWeightedRate,
                            modifier = Modifier.testTag("purchase_manual_rate_switch")
                        )
                    }

                    if (effectiveManualMode) {
                        OutlinedTextField(
                            value = manualRateText,
                            onValueChange = {
                                hasUserEditedManualRate = true
                                manualRateText = it
                            },
                            label = { Text("Курс юаня вручную (₽ за 1 ¥) *") },
                            placeholder = { Text("Например: 12.89") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_manual_rate_input")
                        )
                    }
                }
            }

            // CNY Goods Price + Input Mode ("За 1 шт." vs "За всю партию")
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Стоимость товара (¥)",
                        style = MaterialTheme.typography.titleSmall
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val priceModes = listOf(DeliveryInputMode.PER_UNIT, DeliveryInputMode.TOTAL)
                        priceModes.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = priceInputMode == mode,
                                onClick = { priceInputMode = mode },
                                shape = SegmentedButtonDefaults.itemShape(idx, priceModes.size),
                                modifier = Modifier.testTag(
                                    if (mode == DeliveryInputMode.PER_UNIT) "price_mode_per_unit" else "price_mode_total"
                                )
                            ) {
                                Text(mode.labelRu, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = priceCnyText,
                            onValueChange = { priceCnyText = it },
                            label = {
                                Text(
                                    text = if (priceInputMode == DeliveryInputMode.PER_UNIT) {
                                        "Цена (¥) *"
                                    } else {
                                        "Сумма (¥) *"
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            },
                            placeholder = {
                                Text(if (priceInputMode == DeliveryInputMode.PER_UNIT) "180" else "3400")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.65f)
                                .testTag("purchase_price_cny_input")
                        )
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { raw ->
                                if (raw.all { it.isDigit() }) {
                                    quantityText = raw
                                }
                            },
                            label = {
                                Text(
                                    text = "Кол-во *",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            },
                            placeholder = { Text("1") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.35f)
                                .testTag("purchase_qty_input")
                        )
                    }

                    if (priceInputCny > 0.0 && quantity > 1) {
                        Text(
                            text = if (priceInputMode == DeliveryInputMode.TOTAL) {
                                "Цена за 1 шт.: ≈ ${FormatUtils.formatCny(priceInputCny / quantity)}"
                            } else {
                                "За все $quantity шт.: ${FormatUtils.formatCny(priceInputCny * quantity)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Agent Fee Selector: 0% vs 5%
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Комиссия посреднику (%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = agentFeePercent == 0.0,
                        onClick = { agentFeePercent = 0.0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("agent_fee_0")
                    ) {
                        Text("0% (Без посредника)")
                    }
                    SegmentedButton(
                        selected = agentFeePercent == 5.0,
                        onClick = { agentFeePercent = 5.0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("agent_fee_5")
                    ) {
                        Text("5% (Посредник)")
                    }
                }
            }

            // China-Russia Delivery Cost
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Доставка из Китая в Россию",
                        style = MaterialTheme.typography.titleSmall
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        DeliveryCurrency.entries.forEachIndexed { idx, cur ->
                            SegmentedButton(
                                selected = deliveryCurrency == cur,
                                onClick = { deliveryCurrency = cur },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2)
                            ) {
                                Text(cur.labelRu, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val deliveryModes = listOf(DeliveryInputMode.PER_UNIT, DeliveryInputMode.TOTAL)
                        deliveryModes.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = deliveryInputMode == mode,
                                onClick = { deliveryInputMode = mode },
                                shape = SegmentedButtonDefaults.itemShape(idx, deliveryModes.size),
                                modifier = Modifier.testTag(
                                    if (mode == DeliveryInputMode.PER_UNIT) "delivery_mode_per_unit" else "delivery_mode_total"
                                )
                            ) {
                                Text(mode.labelRu, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = deliveryAmountText,
                        onValueChange = { deliveryAmountText = it },
                        label = {
                            Text(
                                text = "Доставка (${deliveryCurrency.symbol}, ${deliveryInputMode.labelRu.lowercase()})",
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_delivery_input")
                    )

                    if (deliveryCurrency == DeliveryCurrency.CNY && deliveryInputAmount > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Списать доставку в ¥ с общего баланса",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = deductCnyDeliveryFromBalance,
                                onCheckedChange = { deductCnyDeliveryFromBalance = it }
                            )
                        }
                    }
                }
            }

            // Initial Status
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Начальный статус",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val statuses = listOf(ItemStatus.IN_TRANSIT, ItemStatus.IN_STOCK)
                    statuses.forEachIndexed { idx, status ->
                        SegmentedButton(
                            selected = initialStatus == status,
                            onClick = { initialStatus = status },
                            shape = SegmentedButtonDefaults.itemShape(idx, 2)
                        ) {
                            Text(status.labelRu)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Заметка (поставщик, трек-номер карго)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Live Landed Cost Calculation Preview
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Предварительный расчёт себестоимости",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    PreviewRow("Курс расчёта", if (effectiveRate > 0.0) FormatUtils.formatRate(effectiveRate) else "—")
                    PreviewRow("Базовая стоимость с комиссией", FormatUtils.formatRub(calc.baseCostRub, showDecimals = true))
                    PreviewRow("Доставка в рублях", FormatUtils.formatRub(calc.deliveryCostRub, showDecimals = true))
                    val balanceSufficient = currencySummary.totalRemainingCny + 0.0001 >= calc.totalCnyDeducted
                    PreviewRow(
                        label = "Спишется с баланса ¥",
                        value = FormatUtils.formatCny(calc.totalCnyDeducted),
                        valueColor = if (balanceSufficient) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            finance.transit
                        }
                    )
                    if (!balanceSufficient && calc.totalCnyDeducted > 0.0) {
                        Text(
                            text = if (currencySummary.totalRemainingCny > 0.0001) {
                                "Внимание: сумма превышает общий баланс (${
                                    FormatUtils.formatCny(currencySummary.totalRemainingCny)
                                }). Доступный остаток юаней будет списан до 0 ¥."
                            } else {
                                "На общем балансе 0 ¥ — списание не выполнится, себестоимость рассчитается по указанному курсу."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = finance.transit
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Итого за всю партию",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = FormatUtils.formatRub(calc.totalLandedCostRub, showDecimals = true),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("preview_total_landed_cost")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Себестоимость 1 шт.",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = FormatUtils.formatRub(calc.landedCostPerUnitRub, showDecimals = true),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("preview_unit_landed_cost")
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSave(
                        dateMillis,
                        productName,
                        selectedCategory,
                        effectiveManualMode,
                        effectiveRate,
                        priceInputCny,
                        priceInputMode,
                        quantity,
                        agentFeePercent,
                        deliveryCurrency,
                        deliveryInputMode,
                        deliveryInputAmount,
                        deductCnyDeliveryFromBalance,
                        initialStatus,
                        photoBase64,
                        noteText
                    )
                },
                enabled = canSave && !isBusy && !isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_purchase_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Сохранить закупку", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPurchaseSheet(
    purchase: PurchaseItem,
    categories: List<String>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        productName: String,
        category: String,
        status: ItemStatus,
        purchaseDateMillis: Long,
        photoBase64: String?,
        note: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var productName by remember { mutableStateOf(purchase.productName) }
    var selectedCategory by remember { mutableStateOf(purchase.category) }
    var status by remember { mutableStateOf(purchase.itemStatus) }
    var dateMillis by remember { mutableLongStateOf(purchase.purchaseDateMillis) }
    var noteText by remember { mutableStateOf(purchase.note.orEmpty()) }
    var photoBase64 by remember { mutableStateOf(purchase.photoBase64) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                photoBase64 = ImageUtils.compressUriToBase64(context, uri)
                isProcessingPhoto = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                isProcessingPhoto = true
                photoBase64 = ImageUtils.compressUriToBase64(context, uri)
                isProcessingPhoto = false
            }
        }
    }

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
                text = "Редактировать товар",
                style = MaterialTheme.typography.headlineSmall
            )

            PhotoPickerSection(
                photoBase64 = photoBase64,
                isProcessing = isProcessingPhoto,
                onPickGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakePhoto = {
                    val uri = ImageUtils.createCameraImageUri(context)
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                onClearPhoto = { photoBase64 = "" }
            )

            DatePickerField(
                label = "Дата покупки",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )

            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("Название товара *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Категория",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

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
                            selected = status == st,
                            onClick = { status = st },
                            shape = SegmentedButtonDefaults.itemShape(idx, manualStatuses.size)
                        ) {
                            Text(st.labelRu, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Заметка") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(productName, selectedCategory, status, dateMillis, photoBase64, noteText)
                },
                enabled = productName.trim().isNotEmpty() && !isBusy && !isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Сохранить изменения", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PhotoPickerSection(
    photoBase64: String?,
    isProcessing: Boolean,
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onClearPhoto: () -> Unit
) {
    val bitmap = remember(photoBase64) { ImageUtils.decodeBase64ToImageBitmap(photoBase64) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bitmap != null) {
            Box(modifier = Modifier.size(72.dp)) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Фото товара",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.medium)
                )
                IconButton(
                    onClick = onClearPhoto,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(24.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Удалить фото",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onPickGallery,
            enabled = !isProcessing,
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.small
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Галерея", maxLines = 1)
        }

        OutlinedButton(
            onClick = onTakePhoto,
            enabled = !isProcessing,
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.small
        ) {
            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Камера", maxLines = 1)
        }
    }
}

@Composable
internal fun PreviewRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (isBold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = (if (isBold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium).copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}
