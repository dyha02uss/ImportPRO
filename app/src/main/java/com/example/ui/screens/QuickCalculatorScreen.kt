package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FormatUtils
import com.example.model.BusinessCalculator
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.ImportProViewModel

@Composable
fun QuickCalculatorScreen(
    viewModel: ImportProViewModel,
    modifier: Modifier = Modifier
) {
    val currencySummary by viewModel.currencySummary.collectAsStateWithLifecycle()
    val finance = LocalFinanceColors.current

    var rateText by rememberSaveable { mutableStateOf("13.50") }
    var hasAutoFilledRate by rememberSaveable { mutableStateOf(false) }
    var priceCnyText by rememberSaveable { mutableStateOf("") }
    var quantityText by rememberSaveable { mutableStateOf("") }

    // 0 = 0%, 1 = 5%, 2 = custom
    var feeOptionIndex by rememberSaveable { mutableIntStateOf(0) }
    var customFeeText by rememberSaveable { mutableStateOf("3") }

    var weightKgText by rememberSaveable { mutableStateOf("") }
    var deliveryCostText by rememberSaveable { mutableStateOf("") }
    var deliveryPerKg by rememberSaveable { mutableStateOf(true) }
    var deliveryInCny by rememberSaveable { mutableStateOf(false) }
    var targetSalePriceText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(currencySummary.weightedAverageRate) {
        if (!hasAutoFilledRate && currencySummary.weightedAverageRate > 0.0) {
            rateText = String.format(java.util.Locale.US, "%.2f", currencySummary.weightedAverageRate)
            hasAutoFilledRate = true
        }
    }

    val cnyRate = FormatUtils.parseNumberInput(rateText) ?: 0.0
    val priceCny = FormatUtils.parseNumberInput(priceCnyText) ?: 0.0
    val quantity = if (quantityText.isBlank()) 1 else (quantityText.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val agentFeePercent = when (feeOptionIndex) {
        0 -> 0.0
        1 -> 5.0
        else -> (FormatUtils.parseNumberInput(customFeeText) ?: 0.0).coerceIn(0.0, 100.0)
    }
    val weightKg = FormatUtils.parseNumberInput(weightKgText) ?: 0.0
    val deliveryCost = FormatUtils.parseNumberInput(deliveryCostText) ?: 0.0

    val result = remember(
        cnyRate, priceCny, quantity, agentFeePercent, weightKg, deliveryCost, deliveryPerKg, deliveryInCny
    ) {
        BusinessCalculator.calculateQuickEstimate(
            cnyRate = cnyRate,
            priceCny = priceCny,
            quantity = quantity,
            agentFeePercent = agentFeePercent,
            weightKg = weightKg,
            deliveryCostInput = deliveryCost,
            deliveryPerKg = deliveryPerKg,
            deliveryInCny = deliveryInCny
        )
    }

    val targetSalePrice = FormatUtils.parseNumberInput(targetSalePriceText) ?: 0.0
    val estimatedUnitProfit = targetSalePrice - result.perUnitRub
    val estimatedRoi = if (result.perUnitRub > 0.0 && targetSalePrice > 0.0) {
        (estimatedUnitProfit / result.perUnitRub) * 100.0
    } else 0.0

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Result Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0A2E2B),
                                        Color(0xFF0F4C46),
                                        Color(0xFF13685E)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (quantity > 1) {
                                            "Примерная цена за 1 шт."
                                        } else {
                                            "Примерная цена в рублях"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFFA7F3D0)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = FormatUtils.formatRub(result.perUnitRub, showDecimals = true),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.testTag("calc_result_unit_rub")
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Calculate,
                                        contentDescription = null,
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            if (quantity > 1) {
                                Text(
                                    text = "Вся партия ($quantity шт.): ${FormatUtils.formatRub(result.totalRub, showDecimals = true)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFBBF24)
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                            CalcBreakdownLine("Товар (${FormatUtils.formatCny(result.goodsCny)})", FormatUtils.formatRub(result.goodsRub, showDecimals = true))
                            CalcBreakdownLine(
                                "Посредник ${agentFeePercent.toInt()}% (${FormatUtils.formatCny(result.agentFeeCny)})",
                                FormatUtils.formatRub(result.agentFeeRub, showDecimals = true)
                            )
                            CalcBreakdownLine(
                                "Доставка (${if (deliveryPerKg) "${weightKg} кг" else "фикс"})",
                                FormatUtils.formatRub(result.deliveryRub, showDecimals = true)
                            )
                        }
                    }
                }
            }

            // Inputs Card: Rate, Price CNY, Quantity
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Параметры товара и курса",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(
                                onClick = {
                                    priceCnyText = ""
                                    quantityText = ""
                                    feeOptionIndex = 0
                                    weightKgText = ""
                                    deliveryCostText = ""
                                    targetSalePriceText = ""
                                    if (currencySummary.weightedAverageRate > 0.0) {
                                        rateText = String.format(
                                            java.util.Locale.US,
                                            "%.2f",
                                            currencySummary.weightedAverageRate
                                        )
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Сбросить")
                            }
                        }

                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Курс юаня (₽ за 1 ¥)") },
                            placeholder = { Text("Например: 13.45") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_rate_input")
                        )

                        if (currencySummary.weightedAverageRate > 0.0) {
                            AssistChip(
                                onClick = {
                                    rateText = String.format(
                                        java.util.Locale.US,
                                        "%.2f",
                                        currencySummary.weightedAverageRate
                                    )
                                },
                                label = {
                                    Text(
                                        "Мой средний курс: ${
                                            FormatUtils.formatRate(currencySummary.weightedAverageRate)
                                        }"
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = priceCnyText,
                                onValueChange = { priceCnyText = it },
                                label = { Text("Цена в Китае (¥)", maxLines = 1, softWrap = false) },
                                placeholder = { Text("Например: 180") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.65f)
                                    .testTag("calc_price_cny_input")
                            )
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() }) {
                                        quantityText = raw
                                    }
                                },
                                label = { Text("Кол-во", maxLines = 1, softWrap = false) },
                                placeholder = { Text("1") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.35f)
                                    .testTag("calc_qty_input")
                            )
                        }

                        // Agent Fee %
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Комиссия посреднику (%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = feeOptionIndex == 0,
                                    onClick = { feeOptionIndex = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                                ) { Text("0%") }
                                SegmentedButton(
                                    selected = feeOptionIndex == 1,
                                    onClick = { feeOptionIndex = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                                ) { Text("5%") }
                                SegmentedButton(
                                    selected = feeOptionIndex == 2,
                                    onClick = { feeOptionIndex = 2 },
                                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                                ) { Text("Другой %") }
                            }
                            if (feeOptionIndex == 2) {
                                OutlinedTextField(
                                    value = customFeeText,
                                    onValueChange = { customFeeText = it },
                                    label = { Text("Свой процент посредника (%)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Delivery & Weight Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Вес и стоимость доставки",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.3f)) {
                                SegmentedButton(
                                    selected = deliveryPerKg,
                                    onClick = { deliveryPerKg = true },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text("Тариф за кг", style = MaterialTheme.typography.labelSmall) }
                                SegmentedButton(
                                    selected = !deliveryPerKg,
                                    onClick = { deliveryPerKg = false },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text("Фикс. сумма", style = MaterialTheme.typography.labelSmall) }
                            }

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(0.9f)) {
                                SegmentedButton(
                                    selected = !deliveryInCny,
                                    onClick = { deliveryInCny = false },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text("₽", style = MaterialTheme.typography.labelSmall) }
                                SegmentedButton(
                                    selected = deliveryInCny,
                                    onClick = { deliveryInCny = true },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text("¥", style = MaterialTheme.typography.labelSmall) }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = weightKgText,
                                onValueChange = { weightKgText = it },
                                label = {
                                    Text(
                                        text = "Прим. вес (кг)",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                placeholder = { Text("Например: 1.0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_weight_input")
                            )

                            OutlinedTextField(
                                value = deliveryCostText,
                                onValueChange = { deliveryCostText = it },
                                label = {
                                    val unit = if (deliveryInCny) "¥" else "₽"
                                    Text(
                                        text = if (deliveryPerKg) "Доставка ($unit/кг)" else "Доставка ($unit)",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                placeholder = { Text(if (deliveryPerKg) "Например: 450" else "Например: 1200") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_delivery_input")
                            )
                        }
                    }
                }
            }

            // Optional Quick Target Margin Check
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Проверка маржи (по желанию)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = targetSalePriceText,
                            onValueChange = { targetSalePriceText = it },
                            label = { Text("Планируемая цена продажи за 1 шт. (₽)") },
                            placeholder = { Text("Например: 4500") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (targetSalePrice > 0.0 && result.perUnitRub > 0.0) {
                            Surface(
                                color = if (estimatedUnitProfit >= 0.0) {
                                    finance.profitContainer.copy(alpha = 0.7f)
                                } else {
                                    finance.expenseContainer.copy(alpha = 0.7f)
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Прибыль с 1 шт.",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${FormatUtils.formatSignedRub(estimatedUnitProfit)} (${
                                            FormatUtils.formatPercent(estimatedRoi)
                                        })",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (estimatedUnitProfit >= 0.0) finance.profit else finance.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcBreakdownLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD1FAE5)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White
        )
    }
}
