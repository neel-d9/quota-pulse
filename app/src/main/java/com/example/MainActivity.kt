package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.IspPresetEntity
import com.example.data.model.BucketType
import com.example.ui.components.ActivatePresetSheet
import com.example.ui.components.CalibrateBalanceSheet
import com.example.ui.components.CustomPlanBuilderSheet
import com.example.ui.components.DockNavItem
import com.example.ui.components.FloatingNavDock
import com.example.ui.components.LogTopUpSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.PlansCatalogScreen
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OledBlack
import com.example.ui.theme.QuotaPulseTheme
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftIce
import com.example.ui.viewmodel.QuotaPulseViewModel
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_TOPUP = "extra_open_topup"
        const val ROUTE_DASHBOARD = "dashboard"
        const val ROUTE_PLANS = "plans"
        const val ROUTE_INSIGHTS = "insights"
        const val ROUTE_ALERTS = "alerts"
    }

    private var openTopUpRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        openTopUpRequested = intent?.getBooleanExtra(EXTRA_OPEN_TOPUP, false) == true

        setContent {
            QuotaPulseTheme {
                QuotaPulseApp(
                    initialOpenTopUp = openTopUpRequested,
                    onConsumeOpenTopUp = { openTopUpRequested = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_TOPUP, false)) {
            openTopUpRequested = true
        }
    }
}

@Composable
fun QuotaPulseApp(
    initialOpenTopUp: Boolean = false,
    onConsumeOpenTopUp: () -> Unit = {},
    viewModel: QuotaPulseViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var showTopUpSheet by remember { mutableStateOf(false) }
    var showCalibrateSheet by remember { mutableStateOf(false) }
    var showCustomBuilderSheet by remember { mutableStateOf(false) }
    var customBuilderSeedPreset by remember { mutableStateOf<IspPresetEntity?>(null) }
    var presetPendingActivation by remember { mutableStateOf<IspPresetEntity?>(null) }

    val destinations = remember {
        listOf(
            DockNavItem(
                route = MainActivity.ROUTE_DASHBOARD,
                label = "Home",
                selectedIcon = Icons.Filled.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard
            ),
            DockNavItem(
                route = MainActivity.ROUTE_PLANS,
                label = "Plans",
                selectedIcon = Icons.Filled.SimCard,
                unselectedIcon = Icons.Outlined.SimCard
            ),
            DockNavItem(
                route = MainActivity.ROUTE_INSIGHTS,
                label = "Insights",
                selectedIcon = Icons.Filled.BarChart,
                unselectedIcon = Icons.Outlined.BarChart
            ),
            DockNavItem(
                route = MainActivity.ROUTE_ALERTS,
                label = "Guard",
                selectedIcon = Icons.Filled.NotificationsActive,
                unselectedIcon = Icons.Outlined.NotificationsActive
            )
        )
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { destinations.size }
    )

    fun animateToPage(index: Int) {
        val safeIdx = index.coerceIn(0, destinations.lastIndex)
        coroutineScope.launch {
            pagerState.animateScrollToPage(
                page = safeIdx,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 380f
                )
            )
        }
    }

    // Pressing Android Back from Plans, Insights, or Guard smoothly glides back to Home
    BackHandler(enabled = pagerState.currentPage != 0) {
        animateToPage(0)
    }

    LaunchedEffect(initialOpenTopUp, state.currentSnapshot) {
        if (initialOpenTopUp && state.currentSnapshot != null) {
            showTopUpSheet = true
            onConsumeOpenTopUp()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTelemetry()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun safeLaunchIntent(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Gracefully ignore OEM settings mismatch
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = OledBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 82.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    if (useNavRail) {
                        NavigationRail(containerColor = ObsidianSurface) {
                            destinations.forEachIndexed { index, dest ->
                                val selected = pagerState.currentPage == index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { animateToPage(index) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = SoftIce,
                                        selectedTextColor = SoftIce,
                                        indicatorColor = SlateElevated,
                                        unselectedIconColor = MutedSteel,
                                        unselectedTextColor = MutedSteel
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 3,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) { page ->
                            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .absoluteValue
                                .coerceIn(0f, 1f)
                            val pageScale = 0.96f + (1f - pageOffset) * 0.04f
                            val pageAlpha = 0.55f + (1f - pageOffset) * 0.45f

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        alpha = pageAlpha
                                    }
                            ) {
                                when (page) {
                                    0 -> DashboardScreen(
                                        state = state,
                                        onSelectSimSlot = viewModel::selectSimSlot,
                                        onRefreshTelemetry = viewModel::refreshTelemetry,
                                        onPhoneStatePermissionResult = viewModel::onPhoneStatePermissionUpdated,
                                        onToggleLiveRadioGuard = viewModel::setLiveRadioGuardEnabled,
                                        onOpenLogTopUp = { showTopUpSheet = true },
                                        onOpenCalibrate = { showCalibrateSheet = true },
                                        onOpenCustomBuilder = {
                                            customBuilderSeedPreset = null
                                            showCustomBuilderSheet = true
                                        },
                                        onNavigateToCatalog = { animateToPage(1) },
                                        onQuickActivatePreset = { preset ->
                                            presetPendingActivation = preset
                                        },
                                        onToggle5gUnmetered = viewModel::toggle5gUnmetered,
                                        onDeleteBucket = viewModel::deleteBucket,
                                        onOpenUsageAccessSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildUsageAccessSettingsIntent())
                                        },
                                        onOpenAppInfoSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildAppInfoSettingsIntent())
                                        },
                                        onOpenDataSaverSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildDataSaverSettingsIntent())
                                        }
                                    )

                                    1 -> PlansCatalogScreen(
                                        presets = state.presets,
                                        hasActivePlan = state.currentSnapshot != null,
                                        onOpenCustomBuilder = { seed ->
                                            customBuilderSeedPreset = seed
                                            showCustomBuilderSheet = true
                                        },
                                        onSelectPresetToActivate = { preset ->
                                            presetPendingActivation = preset
                                        },
                                        onAddBoosterDirectly = { booster ->
                                            viewModel.addTopUpOrBonus(
                                                title = booster.name,
                                                bucketType = BucketType.TOPUP_BOOSTER,
                                                amountMb = booster.quotaMb,
                                                priceInr = booster.priceInr,
                                                validityDays = booster.validityDays,
                                                inheritsBaseValidity = booster.validityDays >= 28
                                            )
                                            animateToPage(0)
                                        },
                                        onDeleteCustomPreset = viewModel::deleteCustomPreset
                                    )

                                    2 -> InsightsScreen(
                                        state = state,
                                        onChangePerAppDays = viewModel::setPerAppDaysFilter,
                                        onRefreshTelemetry = viewModel::refreshTelemetry,
                                        onOpenUsageAccessSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildUsageAccessSettingsIntent())
                                        },
                                        onOpenAppInfoSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildAppInfoSettingsIntent())
                                        },
                                        onOpenDataSaverSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildDataSaverSettingsIntent())
                                        }
                                    )

                                    3 -> AlertsScreen(
                                        config = state.alertConfig,
                                        activePlan = state.currentSnapshot?.plan,
                                        liveRadioState = state.liveRadioState,
                                        onPhoneStatePermissionResult = viewModel::onPhoneStatePermissionUpdated,
                                        onToggleLiveRadioGuard = viewModel::setLiveRadioGuardEnabled,
                                        onUpdatePlan5gSettings = viewModel::updatePlan5gSettings,
                                        onUpdateConfig = viewModel::updateAlertConfig,
                                        onSendTestAlert = viewModel::sendTestAlertNotification,
                                        onOpenDataSaverSettings = {
                                            safeLaunchIntent(viewModel.telemetryProvider.buildDataSaverSettingsIntent())
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (!useNavRail) {
                    FloatingNavDock(
                        items = destinations,
                        selectedIndex = pagerState.currentPage,
                        pageProgress = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                        onSelectIndex = ::animateToPage,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    val currentSnapshot = state.currentSnapshot

    if (showTopUpSheet && currentSnapshot != null) {
        LogTopUpSheet(
            activeCarrier = currentSnapshot.carrier,
            boosterPresets = state.presets,
            onDismiss = { showTopUpSheet = false },
            onAddBucket = viewModel::addTopUpOrBonus
        )
    }

    if (showCalibrateSheet && currentSnapshot != null) {
        CalibrateBalanceSheet(
            snapshot = currentSnapshot,
            onDismiss = { showCalibrateSheet = false },
            onCalibrateRemainingMb = viewModel::calibrateRemainingBalanceMb,
            onCalibrateFourGUsedMb = viewModel::calibrateFourGUsedTodayMb,
            onLogManualDeltaMb = viewModel::logManualUsageMb,
            onUpdateRolloverMb = viewModel::updateRolloverPoolMb
        )
    }

    if (showCustomBuilderSheet) {
        CustomPlanBuilderSheet(
            initialPreset = customBuilderSeedPreset,
            defaultSimSlot = state.selectedSimSlot,
            onDismiss = {
                showCustomBuilderSheet = false
                customBuilderSeedPreset = null
            },
            onSavePlan = { simSlot, carrier, name, price, cadence, quotaMb, days, resetHour, rolloverMode, rolloverCapMb, initRollMb, freeStart, freeEnd, supports5g, verificationMode, bonusMb, saveAsPreset, daysElapsed ->
                viewModel.activateCustomPlan(
                    simSlot = simSlot,
                    carrier = carrier,
                    planName = name,
                    priceInr = price,
                    cadence = cadence,
                    quotaMb = quotaMb,
                    validityDays = days,
                    resetHour = resetHour,
                    rolloverMode = rolloverMode,
                    rolloverCapMb = rolloverCapMb,
                    initialRolloverMb = initRollMb,
                    freeStartHour = freeStart,
                    freeEndHour = freeEnd,
                    supports5gUnlimited = supports5g,
                    verificationMode = verificationMode,
                    bonusMb = bonusMb,
                    saveAsPreset = saveAsPreset,
                    daysElapsedAlready = daysElapsed
                )
                animateToPage(0)
            }
        )
    }

    presetPendingActivation?.let { preset ->
        ActivatePresetSheet(
            preset = preset,
            defaultSimSlot = state.selectedSimSlot,
            onDismiss = { presetPendingActivation = null },
            onTweakPreset = { seed ->
                customBuilderSeedPreset = seed
                showCustomBuilderSheet = true
            },
            onDeletePreset = viewModel::deleteCustomPreset,
            onConfirmActivate = { simSlot, elapsed, rolloverMb, usedTodayMb ->
                viewModel.activateFromPreset(
                    preset = preset,
                    simSlot = simSlot,
                    daysElapsedAlready = elapsed,
                    startingRolloverMb = rolloverMb,
                    startingUsedTodayMb = usedTodayMb
                )
                animateToPage(0)
            }
        )
    }
}
