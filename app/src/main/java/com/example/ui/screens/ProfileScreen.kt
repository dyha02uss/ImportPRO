package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.FormatUtils
import com.example.model.ItemStatus
import com.example.ui.components.WidgetOpacityControlPanel
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.ImportProViewModel
import com.example.viewmodel.UiState
import com.example.widget.ImportProWidgetProvider
import com.example.widget.WidgetMetricsFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ImportProViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val finance = LocalFinanceColors.current

    val authAccount by viewModel.authAccount.collectAsStateWithLifecycle()
    val syncEnabled by viewModel.syncEnabled.collectAsStateWithLifecycle()
    val lastSyncMillis by viewModel.lastSyncMillis.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncNotice by viewModel.syncNotice.collectAsStateWithLifecycle()
    val widgetBgOpacity by viewModel.widgetBgOpacity.collectAsStateWithLifecycle()
    val currencySummary by viewModel.currencySummary.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val purchasesState by viewModel.purchasesState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val platforms by viewModel.platforms.collectAsStateWithLifecycle()

    var isAuthLoading by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var newCategoryText by remember { mutableStateOf("") }
    var newPlatformText by remember { mutableStateOf("") }

    val account = authAccount

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Google Account Card (Sign-In, Switch Account, Sign-Out)
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_google_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (account?.photoUrl != null) {
                                AsyncImage(
                                    model = account.photoUrl,
                                    contentDescription = "Аватар Google",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = "Профиль",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account?.displayName ?: "Локальный профиль",
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (account != null) {
                                        account.email ?: "Аккаунт Google подключён"
                                    } else {
                                        "Все данные хранятся на устройстве. Войдите в Google для облачного бэкапа."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (authErrorMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, finance.transit.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = authErrorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (account == null) {
                            Button(
                                onClick = {
                                    authErrorMessage = null
                                    isAuthLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        clearPreviousStateFirst = false,
                                        onAuthSuccess = {
                                            isAuthLoading = false
                                        },
                                        onAuthError = { msg ->
                                            isAuthLoading = false
                                            authErrorMessage = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isAuthLoading = false
                                        }
                                    )
                                },
                                enabled = !isAuthLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_sign_in_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                if (isAuthLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Подключение...")
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Войти через Google", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        authErrorMessage = null
                                        isAuthLoading = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            clearPreviousStateFirst = true,
                                            onAuthSuccess = {
                                                isAuthLoading = false
                                            },
                                            onAuthError = { msg ->
                                                isAuthLoading = false
                                                authErrorMessage = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = {
                                                isAuthLoading = false
                                            }
                                        )
                                    },
                                    enabled = !isAuthLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("switch_google_account_button"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    if (isAuthLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Сменить",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        authErrorMessage = null
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    },
                                    enabled = !isAuthLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sign_out_button"),
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Выйти",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cloud Sync & Backup Card
            item {
                val statusIcon = when {
                    account == null || !syncEnabled -> Icons.Rounded.CloudOff
                    syncNotice != null || pendingSyncCount > 0 -> Icons.Rounded.CloudSync
                    else -> Icons.Rounded.CloudDone
                }
                val statusTint = when {
                    account == null || !syncEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    syncNotice != null || pendingSyncCount > 0 -> finance.transit
                    else -> finance.profit
                }
                val statusContainer = when {
                    account == null || !syncEnabled -> MaterialTheme.colorScheme.surfaceVariant
                    syncNotice != null || pendingSyncCount > 0 -> finance.transitContainer
                    else -> finance.profitContainer
                }
                val statusTitle = when {
                    account == null -> "Работаете локально (без аккаунта)"
                    !syncEnabled -> "Автосинхронизация выключена"
                    syncNotice != null -> "Сохранено локально (ожидает сеть/вход)"
                    pendingSyncCount > 0 -> "Есть несинхронизированные данные ($pendingSyncCount)"
                    else -> "Облако синхронизировано"
                }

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
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(statusContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = "Статус облачной синхронизации",
                                    tint = statusTint
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = statusTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusTint
                                )
                                Text(
                                    text = "Последняя синхронизация: ${FormatUtils.formatDateTime(lastSyncMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (syncNotice != null && account != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, finance.transit.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = syncNotice!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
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
                                    text = "Синхронизация с Google",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Автоматически сохранять резервную копию в облаке",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = syncEnabled,
                                onCheckedChange = { viewModel.setSyncEnabled(it) },
                                modifier = Modifier.testTag("sync_enabled_switch")
                            )
                        }

                        Button(
                            onClick = { viewModel.syncNow() },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_now_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSyncing) "Синхронизация..." else "Синхронизировать / Резервная копия",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Home Screen Widget Card
            item {
                val purchasesList = (purchasesState as? UiState.Success)?.data ?: emptyList()
                val inStockPurchases = remember(purchasesList) {
                    purchasesList.filter { it.itemStatus == ItemStatus.IN_STOCK && it.remainingQuantity > 0 }
                }
                val inTransitPurchases = remember(purchasesList) {
                    purchasesList.filter { it.itemStatus == ItemStatus.IN_TRANSIT && it.remainingQuantity > 0 }
                }
                val inStockUnits = inStockPurchases.sumOf { it.remainingQuantity }
                val inStockRub = inStockPurchases.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }
                val inTransitUnits = inTransitPurchases.sumOf { it.remainingQuantity }
                val inTransitRub = inTransitPurchases.sumOf { it.landedCostPerUnitRub * it.remainingQuantity }
                val statusPreview = WidgetMetricsFormatter.formatStatusSummary(
                    inStockUnits = inStockUnits,
                    inStockCapitalRub = inStockRub,
                    inTransitUnits = inTransitUnits,
                    inTransitCapitalRub = inTransitRub
                )

                val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
                val canRequestPin = remember(appWidgetManager) {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        appWidgetManager.isRequestPinAppWidgetSupported
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_widget_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Виджет главного экрана",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Размеры 4×1 и 4×2 • работает офлайн",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        WidgetOpacityControlPanel(
                            opacityPercent = widgetBgOpacity,
                            onOpacityChange = viewModel::setWidgetBackgroundOpacity,
                            cnyBalanceText = FormatUtils.formatCny(currencySummary.totalRemainingCny),
                            rateText = FormatUtils.formatRate(currencySummary.weightedAverageRate),
                            stockPreview = statusPreview,
                            profitRub = analyticsSummary.currentMonthNetProfitRub
                        )

                        if (canRequestPin && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            OutlinedButton(
                                onClick = {
                                    val provider = ComponentName(context, ImportProWidgetProvider::class.java)
                                    appWidgetManager.requestPinAppWidget(provider, null, null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pin_widget_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text("Добавить виджет на рабочий стол")
                            }
                        } else {
                            Text(
                                text = "Чтобы добавить виджет: удерживайте пустое место на рабочем столе → «Виджеты» → «ИмпортПро».",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Custom Categories Manager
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
                            text = "Категории товаров",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            categories.forEach { cat ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        if (categories.size > 1) {
                                            viewModel.savePresets(
                                                categories - cat,
                                                platforms
                                            )
                                        }
                                    },
                                    label = { Text(cat) },
                                    trailingIcon = if (categories.size > 1) {
                                        {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Удалить категорию",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newCategoryText,
                                onValueChange = { newCategoryText = it },
                                label = { Text("Новая категория") },
                                placeholder = { Text("Например: Мотозапчасти") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val clean = newCategoryText.trim()
                                    if (clean.isNotEmpty() && !categories.contains(clean)) {
                                        viewModel.savePresets(categories + clean, platforms)
                                        newCategoryText = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Добавить категорию",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Custom Sales Platforms Manager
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
                            text = "Площадки продаж",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            platforms.forEach { plat ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        if (platforms.size > 1) {
                                            viewModel.savePresets(
                                                categories,
                                                platforms - plat
                                            )
                                        }
                                    },
                                    label = { Text(plat) },
                                    trailingIcon = if (platforms.size > 1) {
                                        {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Удалить площадку",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newPlatformText,
                                onValueChange = { newPlatformText = it },
                                label = { Text("Новая площадка") },
                                placeholder = { Text("Например: Telegram / Ozon") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val clean = newPlatformText.trim()
                                    if (clean.isNotEmpty() && !platforms.contains(clean)) {
                                        viewModel.savePresets(categories, platforms + clean)
                                        newPlatformText = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Добавить площадку",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
