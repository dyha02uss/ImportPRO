package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.CurrencyYuan
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FormatUtils
import com.example.model.BusinessCalculator
import com.example.model.CnyDeduction
import com.example.model.CnyOperationType
import com.example.model.CnyPoolCalculator
import com.example.model.ExchangeBatch
import com.example.ui.components.DatePickerField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.CurrencySummary
import com.example.viewmodel.ImportProViewModel
import com.example.viewmodel.UiState

private enum class ExchangeHistoryMode(val labelRu: String) {
    BATCHES("Партии обмена"),
    OPERATIONS("Операции")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeScreen(
    viewModel: ImportProViewModel,
    openAddExchangeRequestId: Long = 0L,
    onAddExchangeRequestConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val batchesState by viewModel.exchangeBatchesState.collectAsStateWithLifecycle()
    val deductionsState by viewModel.cnyDeductionsState.collectAsStateWithLifecycle()
    val summary by viewModel.currencySummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var showAdjustSheet by remember { mutableStateOf(false) }
    var batchToDelete by remember { mutableStateOf<ExchangeBatch?>(null) }
    var operationToDelete by remember { mutableStateOf<CnyDeduction?>(null) }
    var selectedHistoryMode by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(openAddExchangeRequestId) {
        if (openAddExchangeRequestId > 0L) {
            selectedHistoryMode = 0
            showAddSheet = true
            onAddExchangeRequestConsumed()
        }
    }

    val batchesList = (batchesState as? UiState.Success)?.data ?: emptyList()
    val operationsList = (deductionsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CurrencyBalanceHeroCard(
                        summary = summary,
                        onAddExchangeClick = { showAddSheet = true },
                        onAdjustClick = { showAdjustSheet = true }
                    )
                }

                item {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exchange_history_mode_switch")
                    ) {
                        ExchangeHistoryMode.entries.forEachIndexed { index, mode ->
                            val count = if (mode == ExchangeHistoryMode.BATCHES) {
                                batchesList.size
                            } else {
                                operationsList.size
                            }
                            SegmentedButton(
                                selected = selectedHistoryMode == index,
                                onClick = { selectedHistoryMode = index },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ExchangeHistoryMode.entries.size
                                ),
                                modifier = Modifier.testTag(
                                    if (mode == ExchangeHistoryMode.BATCHES) {
                                        "tab_exchange_batches"
                                    } else {
                                        "tab_cny_deductions"
                                    }
                                )
                            ) {
                                Text("${mode.labelRu} ($count)")
                            }
                        }
                    }
                }

                if (selectedHistoryMode == 0) {
                    when (val state = batchesState) {
                        is UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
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
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                item {
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CurrencyExchange,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                            Text(
                                                text = "Нет партий обмена валюты",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Добавьте обмен RUB → CNY, чтобы фиксировать точный курс и контролировать остаток юаней при закупках.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                            Button(onClick = { showAddSheet = true }) {
                                                Text("Добавить первый обмен")
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(state.data, key = { it.id }) { batch ->
                                    ExchangeBatchCard(
                                        batch = batch,
                                        onDeleteClick = { batchToDelete = batch }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when (val state = deductionsState) {
                        is UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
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
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                item {
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapVert,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                            Text(
                                                text = "Нет корректировок и операций",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Добавляйте приходы (переводы, возвраты) или ручные списания юаней с общего баланса.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                            OutlinedButton(onClick = { showAdjustSheet = true }) {
                                                Text("Корректировка ¥")
                                            }
                                        }
                                    }
                                }
                            } else {
                                item {
                                    val finance = LocalFinanceColors.current
                                    val totalTopUpCny = state.data
                                        .filter { it.opType == CnyOperationType.TOP_UP }
                                        .sumOf { it.amountCny }
                                    val totalDeductedCny = state.data
                                        .filter { it.opType == CnyOperationType.DEDUCTION }
                                        .sumOf { it.amountCny }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Приход (+)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "+${FormatUtils.formatCny(totalTopUpCny)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = finance.profit
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "Списано вручную (−)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "-${FormatUtils.formatCny(totalDeductedCny)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }

                                items(state.data, key = { it.id }) { operation ->
                                    CnyOperationCard(
                                        operation = operation,
                                        onDeleteClick = { operationToDelete = operation }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddExchangeBatchSheet(
            isBusy = isBusy,
            onDismiss = { showAddSheet = false },
            onSave = { dateMillis, spentRub, receivedCny, note ->
                viewModel.addExchangeBatch(
                    exchangeDateMillis = dateMillis,
                    spentRub = spentRub,
                    receivedCny = receivedCny,
                    note = note,
                    onSuccess = { showAddSheet = false }
                )
            }
        )
    }

    if (showAdjustSheet) {
        CnyAdjustmentSheet(
            isBusy = isBusy,
            totalRemainingCny = summary.totalRemainingCny,
            weightedAverageRate = summary.weightedAverageRate,
            batches = batchesList,
            operations = operationsList,
            onDismiss = { showAdjustSheet = false },
            onConfirmTopUp = { dateMillis, amountCny, rateOrNull, rubEquivalentOrNull, comment ->
                viewModel.addCnyTopUp(
                    operationDateMillis = dateMillis,
                    amountCny = amountCny,
                    rateOrNull = rateOrNull,
                    rubEquivalentOrNull = rubEquivalentOrNull,
                    comment = comment,
                    onSuccess = {
                        showAdjustSheet = false
                        selectedHistoryMode = 1
                    }
                )
            },
            onConfirmDeduct = { dateMillis, amountCny, reason ->
                viewModel.deductCny(
                    deductionDateMillis = dateMillis,
                    amountCny = amountCny,
                    reason = reason,
                    onSuccess = {
                        showAdjustSheet = false
                        selectedHistoryMode = 1
                    }
                )
            }
        )
    }

    batchToDelete?.let { batch ->
        AlertDialog(
            onDismissRequest = { batchToDelete = null },
            title = { Text("Удалить партию обмена?") },
            text = {
                Text(
                    "Партия от ${FormatUtils.formatDate(batch.exchangeDateMillis)} на сумму ${
                        FormatUtils.formatCny(batch.receivedCny)
                    } будет удалена. Уже созданные закупки сохранят свой курс."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExchangeBatch(batch.id)
                        batchToDelete = null
                    }
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { batchToDelete = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    operationToDelete?.let { operation ->
        val isTopUp = operation.opType == CnyOperationType.TOP_UP
        val canRestoreDeduction = !isTopUp &&
            (operation.allocationsJson.isNotBlank() || operation.batchId.isNotBlank())
        AlertDialog(
            onDismissRequest = { operationToDelete = null },
            title = {
                Text(if (isTopUp) "Удалить пополнение юаней?" else "Удалить списание юаней?")
            },
            text = {
                Text(
                    when {
                        isTopUp && operation.remainingCny + 0.0001 < operation.amountCny ->
                            "Запись о приходе ${FormatUtils.formatCny(operation.amountCny)} будет удалена. Неизрасходованный остаток (${FormatUtils.formatCny(operation.remainingCny)}) будет убран с общего баланса."
                        isTopUp ->
                            "Запись о приходе ${FormatUtils.formatCny(operation.amountCny)} будет удалена, а эта сумма будет убрана с общего баланса юаней."
                        canRestoreDeduction ->
                            "Запись о списании ${FormatUtils.formatCny(operation.amountCny)} будет удалена, а эта сумма вернётся на общий баланс юаней."
                        else ->
                            "Запись о списании ${FormatUtils.formatCny(operation.amountCny)} будет удалена без изменения текущего остатка."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCnyOperation(operation)
                        operationToDelete = null
                    }
                ) {
                    Text(
                        text = if (canRestoreDeduction) "Удалить и вернуть" else "Удалить",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { operationToDelete = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun CurrencyBalanceHeroCard(
    summary: CurrencySummary,
    onAddExchangeClick: () -> Unit,
    onAdjustClick: () -> Unit
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Активный баланс юаней",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFA7F3D0)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = FormatUtils.formatCny(summary.totalRemainingCny),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = Color.White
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
                            imageVector = Icons.Rounded.CurrencyYuan,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Средневзвешенный курс",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1FAE5)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (summary.weightedAverageRate > 0.0) {
                                    FormatUtils.formatRate(summary.weightedAverageRate)
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFFFBBF24)
                            )
                        }
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Всего обменено",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1FAE5)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = FormatUtils.formatRub(summary.totalSpentRub),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddExchangeClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("new_exchange_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color(0xFF042F2E)
                        ),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Новый обмен", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = onAdjustClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("adjust_cny_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White
                        ),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Корректировка ¥", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExchangeBatchCard(
    batch: ExchangeBatch,
    onDeleteClick: () -> Unit
) {
    val finance = LocalFinanceColors.current
    val progress = if (batch.receivedCny > 0.0) {
        (batch.remainingCny / batch.receivedCny).toFloat().coerceIn(0f, 1f)
    } else 0f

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FormatUtils.formatDate(batch.exchangeDateMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = finance.transitContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = FormatUtils.formatRate(batch.effectiveRate),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = finance.transit,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить партию",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "${FormatUtils.formatRub(batch.spentRub)} → ${FormatUtils.formatCny(batch.receivedCny)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Остаток юаней",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${FormatUtils.formatCny(batch.remainingCny)} / ${FormatUtils.formatCny(batch.receivedCny)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (batch.remainingCny > 0.0) finance.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(MaterialTheme.shapes.extraSmall),
                    color = if (batch.remainingCny > 0.0) finance.profit else MaterialTheme.colorScheme.outline,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            if (!batch.note.isNullOrBlank()) {
                Text(
                    text = batch.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CnyOperationCard(
    operation: CnyDeduction,
    onDeleteClick: () -> Unit
) {
    val finance = LocalFinanceColors.current
    val isTopUp = operation.opType == CnyOperationType.TOP_UP
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtils.formatDate(operation.deductionDateMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isTopUp) {
                            "+${FormatUtils.formatCny(operation.amountCny)}"
                        } else {
                            "-${FormatUtils.formatCny(operation.amountCny)}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isTopUp) finance.profit else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val badgeContainer = when {
                        isTopUp && operation.effectiveRate > 0.0 -> finance.profitContainer
                        isTopUp -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    }
                    val badgeContent = when {
                        isTopUp && operation.effectiveRate > 0.0 -> finance.profit
                        isTopUp -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    val badgeText = when {
                        isTopUp && operation.effectiveRate > 0.0 ->
                            "${FormatUtils.formatRate(operation.effectiveRate)} • ≈ ${FormatUtils.formatRub(operation.equivalentRub)}"
                        isTopUp -> "Без расчёта ₽"
                        else -> "≈ ${FormatUtils.formatRub(operation.equivalentRub)}"
                    }
                    Surface(
                        color = badgeContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = badgeContent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить операцию",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = if (isTopUp) {
                    "Приход на баланс · остаток: ${FormatUtils.formatCny(operation.remainingCny)}"
                } else {
                    operation.batchSummary
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!operation.reason.isNullOrBlank()) {
                Text(
                    text = operation.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CnyAdjustmentSheet(
    isBusy: Boolean,
    totalRemainingCny: Double,
    weightedAverageRate: Double,
    batches: List<ExchangeBatch>,
    operations: List<CnyDeduction>,
    onDismiss: () -> Unit,
    onConfirmTopUp: (Long, Double, Double?, Double?, String?) -> Unit,
    onConfirmDeduct: (Long, Double, String?) -> Unit
) {
    val finance = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Приход (+ ¥), 1 = Списание (- ¥)
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Top-up states
    var topUpAmountText by remember { mutableStateOf("") }
    var valuationMode by remember { mutableIntStateOf(0) } // 0 = Без ₽, 1 = Курс ₽/¥, 2 = Сумма ₽
    var topUpRateText by remember { mutableStateOf("") }
    var topUpRubText by remember { mutableStateOf("") }
    var topUpCommentText by remember { mutableStateOf("") }

    // Deduction states
    var deductAmountText by remember { mutableStateOf("") }
    var deductReasonText by remember { mutableStateOf("") }

    val topUpAmountCny = FormatUtils.parseNumberInput(topUpAmountText) ?: 0.0
    val topUpRateInput = FormatUtils.parseNumberInput(topUpRateText) ?: 0.0
    val topUpRubInput = FormatUtils.parseNumberInput(topUpRubText) ?: 0.0

    val resolvedTopUpRate: Double? = when (valuationMode) {
        1 -> topUpRateInput.takeIf { it > 0.0 }
        2 -> if (topUpAmountCny > 0.0 && topUpRubInput > 0.0) topUpRubInput / topUpAmountCny else null
        else -> null
    }
    val resolvedTopUpRub: Double? = when (valuationMode) {
        1 -> if (topUpAmountCny > 0.0 && topUpRateInput > 0.0) topUpAmountCny * topUpRateInput else null
        2 -> topUpRubInput.takeIf { it > 0.0 }
        else -> null
    }
    val isTopUpValid = topUpAmountCny > 0.0 && when (valuationMode) {
        1 -> topUpRateInput > 0.0
        2 -> topUpRubInput > 0.0
        else -> true
    }

    val deductAmountCny = FormatUtils.parseNumberInput(deductAmountText) ?: 0.0
    val fifoPlan = remember(deductAmountCny, batches, operations) {
        if (deductAmountCny > 0.0) {
            CnyPoolCalculator.planFifoDeduction(
                requestedCny = deductAmountCny,
                batches = batches,
                operations = operations
            )
        } else {
            null
        }
    }
    val remainingAfterDeduct = (totalRemainingCny - deductAmountCny).coerceAtLeast(0.0)
    val exceedsAvailable = deductAmountCny > totalRemainingCny + 0.001
    val isDeductValid = deductAmountCny > 0.0 && !exceedsAvailable && totalRemainingCny > 0.0001

    val topUpPresets = listOf("Перевод", "Возврат", "Пополнение", "Бонус / кешбэк")
    val deductPresets = listOf(
        "Неучтённая покупка",
        "Комиссия / перевод",
        "Корректировка баланса",
        "Личные траты"
    )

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Корректировка баланса ¥",
                style = MaterialTheme.typography.headlineSmall
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cny_adjustment_mode_switch")
            ) {
                SegmentedButton(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("adjust_mode_topup")
                ) {
                    Text("Приход (+ ¥)", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("adjust_mode_deduct")
                ) {
                    Text("Списание (− ¥)", maxLines = 1)
                }
            }

            DatePickerField(
                label = if (selectedMode == 0) "Дата поступления" else "Дата списания",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )

            if (selectedMode == 0) {
                Text(
                    text = "Зафиксируйте перевод, возврат средств от поставщика или прямое пополнение счёта юаней.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topUpAmountText,
                    onValueChange = { topUpAmountText = it },
                    label = { Text("Сумма поступления (¥)") },
                    placeholder = { Text("Например: 500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adjust_topup_amount_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Оценка в рублях (необязательно)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Без ₽", "Курс ₽/¥", "Сумма ₽").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = valuationMode == idx,
                                onClick = { valuationMode = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }

                    if (valuationMode == 1) {
                        OutlinedTextField(
                            value = topUpRateText,
                            onValueChange = { topUpRateText = it },
                            label = { Text("Курс для этой суммы (₽/¥)") },
                            placeholder = {
                                Text(
                                    if (weightedAverageRate > 0.0) {
                                        "Например: ${String.format(java.util.Locale.US, "%.2f", weightedAverageRate)}"
                                    } else {
                                        "Например: 12.85"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adjust_topup_rate_input")
                        )
                    } else if (valuationMode == 2) {
                        OutlinedTextField(
                            value = topUpRubText,
                            onValueChange = { topUpRubText = it },
                            label = { Text("Эквивалент в рублях (₽)") },
                            placeholder = { Text("Например: 6500") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adjust_topup_rub_input")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Комментарий",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topUpPresets.forEach { preset ->
                            FilterChip(
                                selected = topUpCommentText.trim() == preset,
                                onClick = { topUpCommentText = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = topUpCommentText,
                        onValueChange = { topUpCommentText = it },
                        label = { Text("Комментарий (необязательно)") },
                        placeholder = { Text("Например: возврат с 1688 или перевод") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adjust_topup_comment_input")
                    )
                }

                Surface(
                    color = finance.profitContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Рублёвая оценка",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (resolvedTopUpRub != null && resolvedTopUpRate != null) {
                                    "${FormatUtils.formatRate(resolvedTopUpRate)} • ≈ ${FormatUtils.formatRub(resolvedTopUpRub)}"
                                } else {
                                    "Без влияния на средний курс"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Новый общий баланс ¥",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatCny(totalRemainingCny + topUpAmountCny),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = finance.profit
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onConfirmTopUp(
                            dateMillis,
                            topUpAmountCny,
                            if (valuationMode == 1) resolvedTopUpRate else null,
                            if (valuationMode == 2) resolvedTopUpRub else null,
                            topUpCommentText
                        )
                    },
                    enabled = isTopUpValid && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = finance.profit,
                        contentColor = Color(0xFF042F2E)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_topup_cny_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF042F2E),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Зачислить юани", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "С общего баланса (авто FIFO)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (weightedAverageRate > 0.0) {
                                    "Средний курс: ${FormatUtils.formatRate(weightedAverageRate)}"
                                } else {
                                    "Средний курс: —"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = FormatUtils.formatCny(totalRemainingCny),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (totalRemainingCny > 0.0001) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = deductAmountText,
                    onValueChange = { deductAmountText = it },
                    label = { Text("Сумма списания (¥)") },
                    placeholder = { Text("Например: 500") },
                    isError = exceedsAvailable,
                    supportingText = {
                        if (exceedsAvailable) {
                            Text("Превышает общий остаток (${FormatUtils.formatCny(totalRemainingCny)})")
                        } else {
                            Text("Доступно на балансе: ${FormatUtils.formatCny(totalRemainingCny)}")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deduct_amount_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100.0, 500.0, 1000.0).forEach { quickAmt ->
                        if (totalRemainingCny >= quickAmt) {
                            FilterChip(
                                selected = deductAmountCny == quickAmt,
                                onClick = { deductAmountText = quickAmt.toInt().toString() },
                                label = { Text("${quickAmt.toInt()} ¥") }
                            )
                        }
                    }
                    if (totalRemainingCny > 0.0001) {
                        val exactRemainingText = remember(totalRemainingCny) {
                            java.math.BigDecimal.valueOf(totalRemainingCny)
                                .setScale(4, java.math.RoundingMode.DOWN)
                                .stripTrailingZeros()
                                .toPlainString()
                        }
                        FilterChip(
                            selected = kotlin.math.abs(deductAmountCny - totalRemainingCny) < 0.001,
                            onClick = { deductAmountText = exactRemainingText },
                            label = { Text("Весь остаток") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Причина списания",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        deductPresets.forEach { preset ->
                            FilterChip(
                                selected = deductReasonText.trim() == preset,
                                onClick = { deductReasonText = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = deductReasonText,
                        onValueChange = { deductReasonText = it },
                        label = { Text("Комментарий (необязательно)") },
                        placeholder = { Text("Например: покупка на 1688 мимо учёта") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deduct_reason_input")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Рублёвый эквивалент (FIFO)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    fifoPlan == null -> "—"
                                    fifoPlan.equivalentRub > 0.0 -> "≈ ${FormatUtils.formatRub(fifoPlan.equivalentRub)}"
                                    else -> "Без расчёта ₽"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Останется на балансе",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatCny(remainingAfterDeduct),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (exceedsAvailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Button(
                    onClick = { onConfirmDeduct(dateMillis, deductAmountCny, deductReasonText) },
                    enabled = isDeductValid && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_deduct_cny_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Списать юани", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExchangeBatchSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, Double, Double, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var spentRubText by remember { mutableStateOf("") }
    var receivedCnyText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val spentRub = FormatUtils.parseNumberInput(spentRubText) ?: 0.0
    val receivedCny = FormatUtils.parseNumberInput(receivedCnyText) ?: 0.0
    val effectiveRate = BusinessCalculator.calculateEffectiveRate(spentRub, receivedCny)
    val isValid = spentRub > 0.0 && receivedCny > 0.0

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Новый обмен RUB → CNY",
                style = MaterialTheme.typography.headlineSmall
            )

            DatePickerField(
                label = "Дата обмена",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )

            OutlinedTextField(
                value = spentRubText,
                onValueChange = { spentRubText = it },
                label = { Text("Потрачено рублей (₽)") },
                placeholder = { Text("Например: 134500") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exchange_rub_input")
            )

            OutlinedTextField(
                value = receivedCnyText,
                onValueChange = { receivedCnyText = it },
                label = { Text("Получено юаней (¥)") },
                placeholder = { Text("Например: 10000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exchange_cny_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Итоговый курс юаня",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = if (effectiveRate > 0.0) FormatUtils.formatRate(effectiveRate) else "—",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Комментарий (необязательно)") },
                placeholder = { Text("Например: Bybit P2P + Alipay") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSave(dateMillis, spentRub, receivedCny, noteText) },
                enabled = isValid && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_exchange_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Сохранить партию обмена", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
