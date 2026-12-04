package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ImportProRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ExchangeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuickCalculatorScreen
import com.example.ui.theme.ImportProTheme
import com.example.viewmodel.ImportProViewModel
import com.example.widget.ImportProWidgetUpdater
import com.example.widget.WidgetDeepLinkAction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

data class PendingWidgetNavigation(
    val requestId: Long,
    val action: WidgetDeepLinkAction
)

enum class MainTab(
    val titleRu: String,
    val headerRu: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
) {
    INVENTORY(
        titleRu = "Склад",
        headerRu = "Склад и Закупки",
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTagName = "tab_inventory"
    ),
    EXCHANGE(
        titleRu = "Обмен",
        headerRu = "Обмен валюты",
        selectedIcon = Icons.Rounded.CurrencyExchange,
        unselectedIcon = Icons.Outlined.CurrencyExchange,
        testTagName = "tab_exchange"
    ),
    CALCULATOR(
        titleRu = "Расчёт",
        headerRu = "Быстрый калькулятор",
        selectedIcon = Icons.Rounded.Calculate,
        unselectedIcon = Icons.Outlined.Calculate,
        testTagName = "tab_calculator"
    ),
    ANALYTICS(
        titleRu = "Аналитика",
        headerRu = "Аналитика бизнеса",
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTagName = "tab_analytics"
    ),
    PROFILE(
        titleRu = "Профиль",
        headerRu = "Профиль и настройки",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTagName = "tab_profile"
    );

    companion object {
        fun fromNameOrDefault(name: String?): MainTab =
            entries.firstOrNull { it.name == name } ?: INVENTORY
    }
}

class MainActivity : ComponentActivity() {

    private var pendingWidgetNavigation by mutableStateOf<PendingWidgetNavigation?>(null)
    private var navSequence = 1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            dispatchWidgetIntent(intent)
        }
        setContent {
            ImportProTheme {
                MainShell(
                    pendingWidgetNav = pendingWidgetNavigation,
                    onWidgetNavConsumed = { consumedId ->
                        if (pendingWidgetNavigation?.requestId == consumedId) {
                            pendingWidgetNavigation = null
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchWidgetIntent(intent)
    }

    private fun dispatchWidgetIntent(intent: Intent?) {
        val action = WidgetDeepLinkAction.fromIntent(intent) ?: return
        pendingWidgetNavigation = PendingWidgetNavigation(
            requestId = navSequence++,
            action = action
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(
    pendingWidgetNav: PendingWidgetNavigation? = null,
    onWidgetNavConsumed: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val appPrefs = remember(context) { AppPreferences(context) }

    val viewModel: ImportProViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val dao = AppDatabase.getInstance(app).importProDao()
                val prefs = AppPreferences(app)
                val refreshWidget: () -> Unit = { ImportProWidgetUpdater.updateAllWidgetsAsync(app) }
                ImportProViewModel(
                    repository = ImportProRepository(
                        dao = dao,
                        prefs = prefs,
                        db = db,
                        onLocalDataChanged = refreshWidget
                    ),
                    prefs = prefs,
                    onWidgetRefreshRequested = refreshWidget
                )
            }
        }
    )

    LaunchedEffect(context) {
        ImportProWidgetUpdater.updateAllWidgetsAsync(context)
    }

    DisposableEffect(viewModel) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            viewModel.onAuthUserChanged(auth.currentUser)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var selectedTab by rememberSaveable {
        mutableStateOf(MainTab.fromNameOrDefault(appPrefs.getLastOpenedTabName()))
    }
    var openAddPurchaseRequestId by remember { mutableLongStateOf(0L) }
    var openAddExchangeRequestId by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val selectTab: (MainTab) -> Unit = { tab ->
        selectedTab = tab
        appPrefs.setLastOpenedTabName(tab.name)
    }

    LaunchedEffect(pendingWidgetNav) {
        val nav = pendingWidgetNav ?: return@LaunchedEffect
        when (nav.action) {
            WidgetDeepLinkAction.OPEN_HOME -> {
                selectTab(MainTab.INVENTORY)
            }
            WidgetDeepLinkAction.OPEN_CALCULATOR -> {
                selectTab(MainTab.CALCULATOR)
            }
            WidgetDeepLinkAction.OPEN_NEW_PURCHASE -> {
                selectTab(MainTab.INVENTORY)
                openAddPurchaseRequestId = nav.requestId
            }
            WidgetDeepLinkAction.OPEN_NEW_EXCHANGE -> {
                selectTab(MainTab.EXCHANGE)
                openAddExchangeRequestId = nav.requestId
            }
        }
        onWidgetNavConsumed(nav.requestId)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = selectedTab.headerRu,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.titleRu
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.titleRu,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.titleRu
                                    )
                                },
                                label = { Text(tab.titleRu, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        MainTab.INVENTORY -> InventoryScreen(
                            viewModel = viewModel,
                            openAddPurchaseRequestId = openAddPurchaseRequestId,
                            onAddPurchaseRequestConsumed = { openAddPurchaseRequestId = 0L }
                        )
                        MainTab.EXCHANGE -> ExchangeScreen(
                            viewModel = viewModel,
                            openAddExchangeRequestId = openAddExchangeRequestId,
                            onAddExchangeRequestConsumed = { openAddExchangeRequestId = 0L }
                        )
                        MainTab.CALCULATOR -> QuickCalculatorScreen(viewModel = viewModel)
                        MainTab.ANALYTICS -> AnalyticsScreen(viewModel = viewModel)
                        MainTab.PROFILE -> ProfileScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
