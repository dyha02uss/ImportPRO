package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FormatUtils
import com.example.data.ImageUtils
import com.example.model.ItemStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.MonthlyChartPoint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

fun categoryIconFor(category: String): ImageVector {
    val lower = category.lowercase()
    return when {
        lower.contains("авто") -> Icons.Rounded.DirectionsCar
        lower.contains("электр") || lower.contains("гаджет") -> Icons.Rounded.Devices
        lower.contains("инструм") -> Icons.Rounded.Build
        lower.contains("дом") || lower.contains("сад") -> Icons.Rounded.Home
        lower.contains("аксесс") || lower.contains("одеж") -> Icons.Rounded.ShoppingBag
        lower.contains("достав") -> Icons.Rounded.LocalShipping
        else -> Icons.Rounded.Category
    }
}

@Composable
fun ProductThumbnail(
    photoBase64: String?,
    category: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(photoBase64) { ImageUtils.decodeBase64ToImageBitmap(photoBase64) }
    Surface(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.medium),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Фото товара",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = categoryIconFor(category),
                    contentDescription = category,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.46f)
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    status: ItemStatus,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    val (bg, fg) = when (status) {
        ItemStatus.IN_TRANSIT -> finance.transitContainer to finance.transit
        ItemStatus.IN_STOCK -> finance.profitContainer to finance.profit
        ItemStatus.SOLD -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ItemStatus.PERSONAL_USE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.labelRu,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showDialog = true },
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = FormatUtils.formatDate(dateMillis),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showDialog) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onDateSelected(it) }
                        showDialog = false
                    }
                ) {
                    Text("Выбрать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Отмена")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MonthlyPerformanceChart(
    points: List<MonthlyChartPoint>,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryHighlight = MaterialTheme.colorScheme.primary
    val revenueColor = finance.revenue
    val expenseColor = finance.expense
    val profitColor = finance.profit

    var selectedIndex by remember(points) {
        mutableIntStateOf((points.size - 1).coerceAtLeast(0))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Динамика по месяцам",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (points.isNotEmpty()) {
                    val activePoint = points.getOrNull(selectedIndex) ?: points.last()
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, primaryHighlight.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = primaryHighlight,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = activePoint.monthLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Unified legend in exact bar order: Выручка -> Расходы -> Чистая прибыль
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendDot(color = revenueColor, label = "Выручка")
                ChartLegendDot(color = expenseColor, label = "Расходы")
                ChartLegendDot(color = profitColor, label = "Чистая прибыль")
            }

            if (points.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Оформите первую продажу для графика",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                val activePoint = points.getOrNull(selectedIndex) ?: points.last()
                val activeProfitColor = if (activePoint.netProfitRub >= 0.0) profitColor else expenseColor

                // Three clearly labeled summary mini-cards for the selected month
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartSummaryMiniCard(
                        label = "Выручка",
                        value = FormatUtils.formatRub(activePoint.revenueRub),
                        accentColor = revenueColor,
                        modifier = Modifier.weight(1f)
                    )
                    ChartSummaryMiniCard(
                        label = "Расходы",
                        value = FormatUtils.formatRub(activePoint.expensesRub),
                        accentColor = expenseColor,
                        modifier = Modifier.weight(1f)
                    )
                    ChartSummaryMiniCard(
                        label = "Прибыль",
                        value = FormatUtils.formatSignedRub(activePoint.netProfitRub),
                        accentColor = activeProfitColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val maxVal = remember(points) {
                    val rawMax = points.maxOf {
                        max(it.revenueRub, max(it.expensesRub, abs(it.netProfitRub)))
                    }
                    niceChartMax(rawMax)
                }

                val axisWidth = 56.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Y-axis labels centered on top (max), middle (half), and bottom (0) gridlines
                    Box(
                        modifier = Modifier
                            .width(axisWidth)
                            .fillMaxHeight()
                            .padding(end = 6.dp)
                    ) {
                        Text(
                            text = formatCompactAxisRub(maxVal),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        Text(
                            text = formatCompactAxisRub(maxVal / 2.0),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                        Text(
                            text = "0\u00A0₽",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val slotWidth = size.width.toFloat() / points.size.toFloat()
                                        selectedIndex = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                    }
                                }
                            }
                            .pointerInput(points) {
                                detectHorizontalDragGestures { change, _ ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val slotWidth = size.width.toFloat() / points.size.toFloat()
                                        selectedIndex = (change.position.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                    }
                                }
                            }
                            .pointerInput(points) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Move || event.type == PointerEventType.Enter) {
                                            val pos = event.changes.firstOrNull()?.position
                                            if (pos != null && points.isNotEmpty() && size.width > 0) {
                                                val slotWidth = size.width.toFloat() / points.size.toFloat()
                                                selectedIndex = (pos.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 7.dp.toPx()
                        val bottomPad = 7.dp.toPx()
                        val chartH = (h - topPad - bottomPad).coerceAtLeast(10f)
                        val baselineY = topPad + chartH

                        // Dashed horizontal guide lines + solid baseline
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f)
                        for (step in 0..4) {
                            val y = topPad + chartH * (step / 4f)
                            val isBaseline = step == 4
                            val isMajor = step == 0 || step == 2
                            drawLine(
                                color = when {
                                    isBaseline -> gridColor.copy(alpha = 0.9f)
                                    isMajor -> gridColor.copy(alpha = 0.55f)
                                    else -> gridColor.copy(alpha = 0.25f)
                                },
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = if (isBaseline) 1.5.dp.toPx() else 1.dp.toPx(),
                                pathEffect = if (isBaseline) null else dashEffect
                            )
                        }

                        val groupCount = points.size
                        val slotW = w / groupCount
                        val interGroupMinGap = 14.dp.toPx()
                        val usableSlotW = (slotW - interGroupMinGap).coerceAtLeast(18.dp.toPx())
                        val maxCap = when (groupCount) {
                            1 -> 40.dp.toPx()
                            2 -> 30.dp.toPx()
                            3 -> 22.dp.toPx()
                            else -> 16.dp.toPx()
                        }
                        val barW = (usableSlotW / 3.6f).coerceIn(7.dp.toPx(), maxCap)
                        val gap = (barW * 0.28f).coerceIn(3.dp.toPx(), 12.dp.toPx())
                        val groupTotalW = barW * 3f + gap * 2f

                        points.forEachIndexed { idx, pt ->
                            val isSelected = idx == selectedIndex
                            val centerX = slotW * idx + slotW / 2f

                            if (isSelected) {
                                val highlightPad = if (groupCount == 1) 18.dp.toPx() else 10.dp.toPx()
                                val highlightW = (groupTotalW + highlightPad * 2f).coerceAtMost(slotW - 4.dp.toPx())
                                drawRoundRect(
                                    color = primaryHighlight.copy(alpha = 0.08f),
                                    topLeft = Offset(centerX - highlightW / 2f, topPad - 2.dp.toPx()),
                                    size = Size(highlightW, chartH + 4.dp.toPx()),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                )
                                drawRoundRect(
                                    color = primaryHighlight.copy(alpha = 0.28f),
                                    topLeft = Offset(centerX - highlightW / 2f, topPad - 2.dp.toPx()),
                                    size = Size(highlightW, chartH + 4.dp.toPx()),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }

                            val barAlpha = if (groupCount > 1 && !isSelected) 0.65f else 1f
                            val barCorner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            val minVisibleH = 3.dp.toPx()

                            val revH = if (pt.revenueRub > 0.0) {
                                ((pt.revenueRub / maxVal) * chartH).toFloat().coerceIn(minVisibleH, chartH)
                            } else 0f
                            val expH = if (pt.expensesRub > 0.0) {
                                ((pt.expensesRub / maxVal) * chartH).toFloat().coerceIn(minVisibleH, chartH)
                            } else 0f
                            val profH = if (pt.netProfitRub > 0.0) {
                                ((pt.netProfitRub / maxVal) * chartH).toFloat().coerceIn(minVisibleH, chartH)
                            } else if (pt.netProfitRub < 0.0) {
                                ((abs(pt.netProfitRub) / maxVal) * chartH).toFloat().coerceIn(minVisibleH, chartH)
                            } else 0f

                            val startX = centerX - groupTotalW / 2f

                            // 1. Выручка (синий)
                            if (revH > 0f) {
                                drawRoundRect(
                                    color = revenueColor.copy(alpha = barAlpha),
                                    topLeft = Offset(startX, baselineY - revH),
                                    size = Size(barW, revH),
                                    cornerRadius = barCorner
                                )
                            }

                            // 2. Расходы (кораллово-красный)
                            if (expH > 0f) {
                                drawRoundRect(
                                    color = expenseColor.copy(alpha = barAlpha),
                                    topLeft = Offset(startX + barW + gap, baselineY - expH),
                                    size = Size(barW, expH),
                                    cornerRadius = barCorner
                                )
                            }

                            // 3. Чистая прибыль (изумрудно-зеленый, или коралловый контур при убытке)
                            if (profH > 0f) {
                                val barX = startX + (barW + gap) * 2f
                                if (pt.netProfitRub >= 0.0) {
                                    drawRoundRect(
                                        color = profitColor.copy(alpha = barAlpha),
                                        topLeft = Offset(barX, baselineY - profH),
                                        size = Size(barW, profH),
                                        cornerRadius = barCorner
                                    )
                                } else {
                                    drawRoundRect(
                                        color = expenseColor.copy(alpha = 0.25f * barAlpha),
                                        topLeft = Offset(barX, baselineY - profH),
                                        size = Size(barW, profH),
                                        cornerRadius = barCorner
                                    )
                                    drawRoundRect(
                                        color = expenseColor.copy(alpha = barAlpha),
                                        topLeft = Offset(barX, baselineY - profH),
                                        size = Size(barW, profH),
                                        cornerRadius = barCorner,
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }

                // Month labels below bars aligned with the Canvas slots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = axisWidth, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    points.forEachIndexed { idx, pt ->
                        val isSelected = idx == selectedIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else Color.Transparent
                                )
                                .clickable { selectedIndex = idx }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pt.monthLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) primaryHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartSummaryMiniCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = accentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun niceChartMax(rawMax: Double): Double {
    if (rawMax <= 0.0) return 1_000.0
    val target = max(100.0, rawMax * 1.15)
    val exponent = floor(log10(target))
    val magnitude = 10.0.pow(exponent)
    val normalized = target / magnitude
    val niceSteps = doubleArrayOf(1.0, 1.2, 1.4, 1.6, 2.0, 2.4, 3.0, 3.6, 4.0, 5.0, 6.0, 7.0, 8.0, 10.0)
    val chosen = niceSteps.firstOrNull { it >= normalized } ?: 10.0
    return chosen * magnitude
}

private fun formatCompactAxisRub(value: Double): String {
    return when {
        value <= 0.0 -> "0\u00A0₽"
        value >= 1_000_000 -> {
            val m = value / 1_000_000.0
            val str = if (abs(m - m.toInt()) < 0.05) {
                "${m.toInt()}"
            } else {
                String.format(java.util.Locale.US, "%.1f", m).replace('.', ',')
            }
            "${str}М\u00A0₽"
        }
        value >= 1_000 -> {
            val k = value / 1_000.0
            val str = if (abs(k - k.toInt()) < 0.05) {
                "${k.toInt()}"
            } else {
                String.format(java.util.Locale.US, "%.1f", k).replace('.', ',')
            }
            "${str}к\u00A0₽"
        }
        else -> "${value.toInt()}\u00A0₽"
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
