package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.FormatUtils
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ImportProWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                ImportProWidgetUpdater.updateWidgetsBlocking(appContext, appWidgetManager, appWidgetIds)
            } catch (e: Exception) {
                Log.e("ImportProWidget", "Failed onUpdate", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                ImportProWidgetUpdater.updateWidgetsBlocking(
                    context = appContext,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = intArrayOf(appWidgetId)
                )
            } catch (e: Exception) {
                Log.e("ImportProWidget", "Failed onAppWidgetOptionsChanged", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

object ImportProWidgetUpdater {

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val COLOR_EMERALD = 0xFF2DD4BF.toInt()
    private const val COLOR_GOLD = 0xFFFBBF24.toInt()
    private const val COLOR_MUTED = 0xFF94A3B8.toInt()
    private const val COLOR_WHITE = 0xFFF1F5F9.toInt()
    private const val COLOR_PROFIT = 0xFF34D399.toInt()
    private const val COLOR_LOSS = 0xFFFB7185.toInt()
    private const val EXPANDED_MIN_HEIGHT_DP = 105

    fun updateAllWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        backgroundScope.launch {
            try {
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, ImportProWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    updateWidgetsBlocking(appContext, manager, ids)
                }
            } catch (e: Exception) {
                Log.e("ImportProWidget", "Async widget refresh failed", e)
            }
        }
    }

    suspend fun updateWidgetsBlocking(
        context: Context,
        appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context),
        appWidgetIds: IntArray? = null
    ) {
        val targetIds = appWidgetIds ?: appWidgetManager.getAppWidgetIds(
            ComponentName(context, ImportProWidgetProvider::class.java)
        )
        if (targetIds.isEmpty()) return

        val dao = AppDatabase.getInstance(context).importProDao()
        val prefs = AppPreferences(context)
        val opacityPercent = prefs.getWidgetBgOpacity()

        val metrics = WidgetMetricsCalculator.compute(
            batches = dao.getAllExchangeBatchesRaw(),
            purchases = dao.getAllPurchasesRaw(),
            sales = dao.getAllSalesRaw(),
            operations = dao.getAllCnyDeductionsRaw()
        )

        targetIds.forEach { widgetId ->
            val remoteViews = buildResponsiveRemoteViews(
                context = context,
                appWidgetManager = appWidgetManager,
                widgetId = widgetId,
                metrics = metrics,
                opacityPercent = opacityPercent
            )
            appWidgetManager.updateAppWidget(widgetId, remoteViews)
        }
    }

    private fun buildResponsiveRemoteViews(
        context: Context,
        appWidgetManager: AppWidgetManager,
        widgetId: Int,
        metrics: WidgetMetrics,
        opacityPercent: Int
    ): RemoteViews {
        val compact = buildSingleLayoutViews(
            context = context,
            widgetId = widgetId,
            layoutId = R.layout.widget_import_pro_4x1,
            metrics = metrics,
            opacityPercent = opacityPercent,
            isExpanded = false
        )
        val expanded = buildSingleLayoutViews(
            context = context,
            widgetId = widgetId,
            layoutId = R.layout.widget_import_pro_4x2,
            metrics = metrics,
            opacityPercent = opacityPercent,
            isExpanded = true
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val viewMapping = mapOf(
                SizeF(220f, 50f) to compact,
                SizeF(220f, EXPANDED_MIN_HEIGHT_DP.toFloat()) to expanded
            )
            return RemoteViews(viewMapping)
        }

        val options = appWidgetManager.getAppWidgetOptions(widgetId)
        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 60)
        return if (minHeightDp >= EXPANDED_MIN_HEIGHT_DP) expanded else compact
    }

    private fun buildSingleLayoutViews(
        context: Context,
        widgetId: Int,
        layoutId: Int,
        metrics: WidgetMetrics,
        opacityPercent: Int,
        isExpanded: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)
        val clampedOpacity = opacityPercent.coerceIn(0, 100)
        val bgAlpha = (clampedOpacity * 255) / 100
        val borderAlpha = if (clampedOpacity <= 0) 0 else ((clampedOpacity * 130) / 100).coerceIn(28, 130)

        views.setInt(R.id.widget_bg_image, "setImageAlpha", bgAlpha)
        views.setInt(R.id.widget_border_image, "setImageAlpha", borderAlpha)

        // Line 1: CNY balance + weighted exchange rate
        val cnyRateSpannable = buildCnyRateText(metrics)
        views.setTextViewText(R.id.widget_cny_rate_text, cnyRateSpannable)

        val profitColor = if (metrics.currentMonthProfitRub >= 0.0) COLOR_PROFIT else COLOR_LOSS

        if (!isExpanded) {
            val stockProfitSpannable = buildCompactStockProfitText(metrics, profitColor)
            views.setTextViewText(R.id.widget_stock_profit_text, stockProfitSpannable)
            views.setOnClickPendingIntent(
                R.id.widget_text_area_row2,
                makeDeepLinkPendingIntent(context, WidgetDeepLinkAction.OPEN_HOME, 1001)
            )
        } else {
            views.setTextViewText(R.id.widget_stock_text, buildExpandedStatusText(metrics))
            views.setTextViewText(
                R.id.widget_profit_text,
                "Прибыль за месяц: ${FormatUtils.formatSignedRub(metrics.currentMonthProfitRub)}"
            )
            views.setTextColor(R.id.widget_profit_text, profitColor)
            views.setOnClickPendingIntent(
                R.id.widget_btn_settings,
                makeConfigPendingIntent(context, widgetId)
            )
        }

        // Deep links
        views.setOnClickPendingIntent(
            R.id.widget_text_area,
            makeDeepLinkPendingIntent(context, WidgetDeepLinkAction.OPEN_HOME, 1001)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_calc,
            makeDeepLinkPendingIntent(context, WidgetDeepLinkAction.OPEN_CALCULATOR, 1002)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_purchase,
            makeDeepLinkPendingIntent(context, WidgetDeepLinkAction.OPEN_NEW_PURCHASE, 1003)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_exchange,
            makeDeepLinkPendingIntent(context, WidgetDeepLinkAction.OPEN_NEW_EXCHANGE, 1004)
        )

        return views
    }

    private fun buildCnyRateText(metrics: WidgetMetrics): CharSequence {
        val cnyPart = FormatUtils.formatCny(metrics.remainingCny)
        val dotPart = " • "
        val ratePart = "Курс ${FormatUtils.formatRate(metrics.weightedRate)}"
        return SpannableStringBuilder().apply {
            appendColored(cnyPart, COLOR_EMERALD)
            appendColored(dotPart, COLOR_MUTED)
            appendColored(ratePart, COLOR_GOLD)
        }
    }

    private fun buildExpandedStatusText(metrics: WidgetMetrics): CharSequence {
        val raw = WidgetMetricsFormatter.formatStatusSummary(metrics, compact = false)
        return when {
            metrics.inStockUnits > 0 && metrics.inTransitUnits > 0 -> {
                val stockPart = "Склад: ${metrics.inStockUnits} шт."
                val dotPart = " • "
                val transitPart = "В пути: ${metrics.inTransitUnits} шт."
                val capitalPart = " (${FormatUtils.formatRub(metrics.totalFrozenCapitalRub)})"
                SpannableStringBuilder().apply {
                    appendColored(stockPart, COLOR_WHITE)
                    appendColored(dotPart, COLOR_MUTED)
                    appendColored(transitPart, COLOR_GOLD)
                    appendColored(capitalPart, COLOR_WHITE)
                }
            }
            metrics.inTransitUnits > 0 -> {
                val labelPart = "В пути: ${metrics.inTransitUnits} шт."
                val capitalPart = " (${FormatUtils.formatRub(metrics.inTransitCapitalRub)})"
                SpannableStringBuilder().apply {
                    appendColored(labelPart, COLOR_GOLD)
                    appendColored(capitalPart, COLOR_WHITE)
                }
            }
            else -> raw
        }
    }

    private fun buildCompactStockProfitText(metrics: WidgetMetrics, profitColor: Int): CharSequence {
        val statusText = WidgetMetricsFormatter.formatStatusSummary(metrics, compact = true)
        val statusColor = if (metrics.inTransitUnits > 0 && metrics.inStockUnits == 0) COLOR_GOLD else COLOR_WHITE
        val dotPart = " • "
        val profitPart = "Прибыль: ${FormatUtils.formatSignedRub(metrics.currentMonthProfitRub)}"
        return SpannableStringBuilder().apply {
            appendColored(statusText, statusColor)
            appendColored(dotPart, COLOR_MUTED)
            appendColored(profitPart, profitColor)
        }
    }

    private fun SpannableStringBuilder.appendColored(text: String, color: Int) {
        val start = length
        append(text)
        setSpan(
            ForegroundColorSpan(color),
            start,
            length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    private fun makeDeepLinkPendingIntent(
        context: Context,
        action: WidgetDeepLinkAction,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action.intentAction
            data = Uri.parse("importpro://widget/${action.name.lowercase()}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun makeConfigPendingIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            data = Uri.parse("importpro://widget/config/$widgetId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            2000 + widgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
