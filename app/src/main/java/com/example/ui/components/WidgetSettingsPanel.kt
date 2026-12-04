package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FormatUtils
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import kotlin.math.roundToInt

private val WidgetOpacitySteps = listOf(0, 25, 50, 75, 100)
private val WidgetCnyIceCyan = Color(0xFF67E8F9)
private val WidgetRateMuted = Color(0xFF94A3B8)
private val WidgetTextLight = Color(0xFFE2E8F0)
private val WidgetLabelSlate = Color(0xFFCBD5E1)
private val WidgetProfitZero = Color(0xFF94A3B8)
private val WidgetButtonBg = Color(0xBD182226)
private val WidgetButtonBorder = Color(0x5264748B)
private val WidgetBorderSlate = Color(0xFF64748B)

@Composable
fun WidgetOpacityControlPanel(
    opacityPercent: Int,
    onOpacityChange: (Int) -> Unit,
    cnyBalanceText: String,
    rateText: String,
    stockPreview: String,
    profitRub: Double,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    val clampedOpacity = opacityPercent.coerceIn(0, 100)
    val bgAlpha = clampedOpacity / 100f
    val borderAlpha = if (clampedOpacity <= 0) 0f else (bgAlpha * 0.52f).coerceAtLeast(0.14f)

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.88f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )

    val profitColor = when {
        profitRub > 0.0 -> finance.profit
        profitRub < 0.0 -> finance.expense
        else -> WidgetProfitZero
    }
    val profitLabelColor = if (profitRub == 0.0) WidgetProfitZero else WidgetLabelSlate

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Wallpaper Preview of the 4x2 Widget
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1F3B4D),
                            Color(0xFF1E5649),
                            Color(0xFF42304C)
                        )
                    )
                )
                .padding(12.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color(0x4038BDF8),
                    radius = size.height * 0.45f,
                    center = Offset(size.width * 0.18f, size.height * 0.25f)
                )
                drawCircle(
                    color = Color(0x3867E8F9),
                    radius = size.height * 0.42f,
                    center = Offset(size.width * 0.85f, size.height * 0.78f)
                )
            }

            // Widget Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0E1715).copy(alpha = bgAlpha))
                    .border(
                        width = 1.dp,
                        color = WidgetBorderSlate.copy(alpha = borderAlpha),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = WidgetCnyIceCyan)) {
                                    append(cnyBalanceText)
                                }
                                withStyle(SpanStyle(color = WidgetRateMuted)) {
                                    append(" • Курс ")
                                    append(rateText)
                                }
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                shadow = textShadow
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0x99182226),
                            border = BorderStroke(1.dp, Color(0x4D64748B)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = WidgetLabelSlate,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stockPreview,
                            style = MaterialTheme.typography.bodySmall.copy(shadow = textShadow),
                            color = WidgetTextLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = profitLabelColor)) {
                                    append("Прибыль за месяц: ")
                                }
                                withStyle(SpanStyle(color = profitColor, fontWeight = FontWeight.Bold)) {
                                    append(FormatUtils.formatSignedRub(profitRub))
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                shadow = textShadow
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WidgetPreviewActionChip(
                            icon = Icons.Rounded.Calculate,
                            label = "Калькулятор",
                            modifier = Modifier.weight(1f)
                        )
                        WidgetPreviewActionChip(
                            icon = Icons.Rounded.AddShoppingCart,
                            label = "Закупка",
                            modifier = Modifier.weight(1f)
                        )
                        WidgetPreviewActionChip(
                            icon = Icons.Rounded.CurrencyExchange,
                            label = "Обмен",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Opacity Percentage Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Плотность фона виджета",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "0% — полностью прозрачный • 100% — плотный тёмный",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "$clampedOpacity%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Smooth Slider
        Slider(
            value = clampedOpacity.toFloat(),
            onValueChange = { value ->
                onOpacityChange(value.roundToInt().coerceIn(0, 100))
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_opacity_slider")
        )

        // Quick Preset Chips (0% / 25% / 50% / 75% / 100%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WidgetOpacitySteps.forEach { step ->
                val selected = clampedOpacity == step
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpacityChange(step) }
                        .testTag("widget_opacity_step_$step")
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$step%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewActionChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = WidgetButtonBg,
        border = BorderStroke(1.dp, WidgetButtonBorder),
        modifier = modifier.height(30.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = WidgetLabelSlate,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = WidgetTextLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
