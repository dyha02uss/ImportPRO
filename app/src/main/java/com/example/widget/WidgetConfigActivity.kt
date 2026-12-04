package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.ui.components.WidgetOpacityControlPanel
import com.example.ui.theme.ImportProTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure pressing Back cancels widget placement cleanly when adding a new widget
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val prefs = AppPreferences(applicationContext)

        setContent {
            var opacityPercent by remember { mutableIntStateOf(prefs.getWidgetBgOpacity()) }
            var previewMetrics by remember {
                mutableStateOf(
                    WidgetMetrics(
                        remainingCny = 2624.62,
                        weightedRate = 12.87,
                        inStockUnits = 0,
                        inStockCapitalRub = 0.0,
                        inTransitUnits = 2,
                        inTransitCapitalRub = 36227.0,
                        currentMonthProfitRub = 9010.0
                    )
                )
            }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                val loaded = withContext(Dispatchers.IO) {
                    val dao = AppDatabase.getInstance(applicationContext).importProDao()
                    WidgetMetricsCalculator.compute(
                        batches = dao.getAllExchangeBatchesRaw(),
                        purchases = dao.getAllPurchasesRaw(),
                        sales = dao.getAllSalesRaw()
                    )
                }
                previewMetrics = loaded
            }

            ImportProTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Настройка виджета",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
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
                                        text = "Внешний вид на рабочем столе",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    WidgetOpacityControlPanel(
                                        opacityPercent = opacityPercent,
                                        onOpacityChange = { newVal ->
                                            opacityPercent = newVal
                                            prefs.setWidgetBgOpacity(newVal)
                                            ImportProWidgetUpdater.updateAllWidgetsAsync(applicationContext)
                                        },
                                        cnyBalanceText = FormatUtils.formatCny(previewMetrics.remainingCny),
                                        rateText = FormatUtils.formatRate(previewMetrics.weightedRate),
                                        stockPreview = WidgetMetricsFormatter.formatStatusSummary(previewMetrics),
                                        profitRub = previewMetrics.currentMonthProfitRub
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { finish() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("widget_config_cancel"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Отмена")
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            prefs.setWidgetBgOpacity(opacityPercent)
                                            withContext(Dispatchers.IO) {
                                                ImportProWidgetUpdater.updateWidgetsBlocking(applicationContext)
                                            }
                                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                                val resultValue = Intent().putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId
                                                )
                                                setResult(Activity.RESULT_OK, resultValue)
                                            }
                                            finish()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("widget_config_save"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Применить", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
