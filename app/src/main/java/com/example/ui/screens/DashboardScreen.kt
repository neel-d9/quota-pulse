package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.IspPresetEntity
import com.example.data.model.BucketType
import com.example.data.model.Carrier
import com.example.data.model.RolloverMode
import com.example.domain.DataFormatters
import com.example.ui.components.CarrierLogo
import com.example.ui.components.CrispGhostButton
import com.example.ui.components.CrispPrimaryButton
import com.example.ui.components.FourGFiveGSplitBar
import com.example.ui.components.PrecisionDialGauge
import com.example.ui.components.PrecisionHairline
import com.example.ui.components.QuotaLinearBar
import com.example.ui.components.RadioStatusChip
import com.example.ui.components.healthColor
import com.example.ui.theme.DimSlate
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InstrumentSansFamily
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SoftIce
import com.example.ui.theme.SolarAmber
import com.example.ui.viewmodel.QuotaPulseUiState

@Composable
fun DashboardScreen(
    state: QuotaPulseUiState,
    onSelectSimSlot: (Int) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onPhoneStatePermissionResult: () -> Unit,
    onToggleLiveRadioGuard: (Boolean) -> Unit,
    onOpenLogTopUp: () -> Unit,
    onOpenCalibrate: () -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onNavigateToCatalog: () -> Unit,
    onQuickActivatePreset: (IspPresetEntity) -> Unit,
    onToggle5gUnmetered: () -> Unit,
    onDeleteBucket: (Long) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDataSaverSettings: () -> Unit
) {
    val snapshot = state.currentSnapshot
    if (snapshot == null) {
        OnboardingEmptyDashboard(
            popularPresets = state.presets.filter {
                it.priceInr in listOf(349, 365, 379, 199) && it.category == "DAILY_PACK"
            }.take(4),
            onQuickActivatePreset = onQuickActivatePreset,
            onNavigateToCatalog = onNavigateToCatalog,
            onOpenCustomBuilder = onOpenCustomBuilder
        )
        return
    }

    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (detailsExpanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "details_chevron"
    )

    val radio = state.liveRadioState
    val radioPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onPhoneStatePermissionResult()
        val phoneGranted = results[Manifest.permission.READ_PHONE_STATE] == true || radio.hasPhoneStatePermission
        if (phoneGranted) {
            onToggleLiveRadioGuard(true)
        }
    }

    fun requestAndStartGuard() {
        val perms = mutableListOf<String>()
        if (!radio.hasPhoneStatePermission) {
            perms.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isEmpty()) {
            onToggleLiveRadioGuard(true)
        } else {
            radioPermissionsLauncher.launch(perms.toTypedArray())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 104.dp)
    ) {
        // 1. Minimalist Swiss Header with Monochrome Carrier Monogram + Clean Radio Chip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    CarrierLogo(carrier = snapshot.carrier, size = 28.dp)
                    Text(
                        text = "${snapshot.carrier.shortBadge} · ${DataFormatters.formatRupees(snapshot.plan.priceInr)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftIce,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.activePlans.size > 1) {
                        val nextSlot = if (state.selectedSimSlot == 1) 2 else 1
                        Text(
                            text = "S${state.selectedSimSlot}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
                                .clickable { onSelectSimSlot(nextSlot) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RadioStatusChip(
                        label = snapshot.radioStatusLabel,
                        isFiveG = snapshot.isFiveGUnlimitedActiveNow,
                        isGuardActive = radio.isLiveGuardRunning,
                        onClick = {
                            if (radio.isLiveGuardRunning) onToggleLiveRadioGuard(false) else requestAndStartGuard()
                        },
                        modifier = Modifier.testTag("live_radio_status_pill")
                    )

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRefreshTelemetry)
                            .testTag("refresh_telemetry_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh",
                            tint = MutedSteel,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(32.dp)) }

        // 2. Frameless Hero Dial floating on #060709
        item {
            PrecisionDialGauge(
                snapshot = snapshot,
                modifier = Modifier
                    .clickable { detailsExpanded = !detailsExpanded }
                    .testTag("hero_dial_gauge")
            )
        }

        item { Spacer(modifier = Modifier.height(32.dp)) }

        // 3. Pure Typographic 4G / 5G Split Line (Zero Dots)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = DataFormatters.formatDataMb(snapshot.fourGMeteredTodayMb),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SoftIce
                        )
                        Text(
                            text = "4G",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "5G",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldNeon.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                        Text(
                            text = DataFormatters.formatDataMb(snapshot.fiveGUnmeteredTodayMb),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EmeraldNeon
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FourGFiveGSplitBar(
                    fourGMeteredMb = snapshot.fourGMeteredTodayMb,
                    fiveGUnmeteredMb = snapshot.fiveGUnmeteredTodayMb
                )

                if (snapshot.hasUncalibratedPreInstallToday) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenCalibrate)
                            .padding(vertical = 4.dp)
                            .testTag("preinstall_calibrate_prompt"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pre-install ${DataFormatters.formatCompactDataMb(snapshot.todayTotalMobileMb)} today assumed 5G",
                            style = MaterialTheme.typography.bodySmall,
                            color = DimSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Set 4G",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(32.dp)) }

        // 4. Single Expandable Details Row + Compact "+ Top-Up" Pill
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                PrecisionHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { detailsExpanded = !detailsExpanded }
                            .padding(vertical = 10.dp)
                            .testTag("expand_details_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = SoftIce
                        )
                        if (snapshot.totalReserveRemainingMb > 1.0) {
                            Text(
                                text = "+${DataFormatters.formatCompactDataMb(snapshot.totalReserveRemainingMb)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                color = SolarAmber
                            )
                        } else {
                            Text(
                                text = "Day ${snapshot.cycleDayIndex}/${snapshot.plan.validityDays}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (detailsExpanded) "Collapse details" else "Expand details",
                            tint = MutedSteel,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(chevronRotation)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SlateCard)
                            .border(0.75.dp, HairlineBorder, RoundedCornerShape(50))
                            .clickable(onClick = onOpenLogTopUp)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("quick_action_topup"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = SoftIce,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Top-Up",
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = SoftIce
                        )
                    }
                }
                PrecisionHairline()
            }
        }

        // 5. Progressive Disclosure Panel
        item {
            AnimatedVisibility(
                visible = detailsExpanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    MinimalStackRow(
                        label = "Base ${snapshot.cadence.displayName}",
                        rightPrimary = DataFormatters.formatDataMb(snapshot.baseRemainingMb),
                        rightSecondary = "/ ${DataFormatters.formatCompactDataMb(snapshot.baseQuotaMb)}",
                        fraction = snapshot.dailyFractionRemaining,
                        accent = healthColor(snapshot.health)
                    )

                    if (snapshot.rolloverMode != RolloverMode.NONE) {
                        MinimalStackRow(
                            label = if (snapshot.rolloverUnlockedNow) "Rollover · Active" else "Rollover · Sat–Sun",
                            rightPrimary = DataFormatters.formatDataMb(snapshot.rolloverRemainingMb),
                            rightSecondary = "",
                            fraction = if (snapshot.rolloverTotalMb > 0) (snapshot.rolloverRemainingMb / snapshot.rolloverTotalMb).toFloat() else 0f,
                            accent = if (snapshot.rolloverUnlockedNow) EmeraldNeon else DimSlate
                        )
                    }

                    snapshot.activeBuckets.forEach { bucket ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                MinimalStackRow(
                                    label = "${bucket.title} · ${bucket.statusNote}",
                                    rightPrimary = DataFormatters.formatDataMb(bucket.remainingMb),
                                    rightSecondary = "/ ${DataFormatters.formatCompactDataMb(bucket.totalMb)}",
                                    fraction = (bucket.remainingMb / bucket.totalMb.coerceAtLeast(1.0)).toFloat(),
                                    accent = if (bucket.bucketType == BucketType.BONUS_FREEBIE) EmeraldNeon else SolarAmber
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBucket(bucket.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove bucket",
                                    tint = DimSlate,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    PrecisionHairline()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "4G / 5G Split Guard",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SoftIce
                        )
                        Switch(
                            checked = radio.isLiveGuardRunning,
                            onCheckedChange = { enable ->
                                if (enable) requestAndStartGuard() else onToggleLiveRadioGuard(false)
                            },
                            modifier = Modifier.testTag("toggle_live_radio_guard")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "5G Free Override",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SoftIce
                        )
                        Switch(
                            checked = snapshot.plan.isUnmetered5gEnabled,
                            onCheckedChange = { onToggle5gUnmetered() },
                            modifier = Modifier.testTag("toggle_manual_5g_override")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CrispGhostButton(
                            text = "Calibrate",
                            icon = Icons.Filled.Tune,
                            onClick = onOpenCalibrate,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_calibrate")
                        )
                        if (!state.hasUsageAccessPermission) {
                            CrispGhostButton(
                                text = "Usage Access",
                                onClick = onOpenUsageAccessSettings,
                                contentColor = ElectricCyan,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("enable_usage_access_banner_button")
                            )
                        } else {
                            CrispGhostButton(
                                text = "Data Saver",
                                onClick = onOpenDataSaverSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_data_saver")
                            )
                        }
                    }

                    if (!state.hasUsageAccessPermission) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Blocked as restricted? Allow restricted settings in App Info.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DimSlate,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "App Info",
                                style = MaterialTheme.typography.labelMedium,
                                color = SoftIce,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenAppInfoSettings)
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("dashboard_open_app_info_settings")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalStackRow(
    label: String,
    rightPrimary: String,
    rightSecondary: String,
    fraction: Float,
    accent: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = rightPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftIce,
                    fontWeight = FontWeight.Medium
                )
                if (rightSecondary.isNotEmpty()) {
                    Text(
                        text = rightSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        color = DimSlate
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        QuotaLinearBar(fractionRemaining = fraction, accentColor = accent, height = 3.dp)
    }
}

@Composable
private fun OnboardingEmptyDashboard(
    popularPresets: List<IspPresetEntity>,
    onQuickActivatePreset: (IspPresetEntity) -> Unit,
    onNavigateToCatalog: () -> Unit,
    onOpenCustomBuilder: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 104.dp)
    ) {
        item {
            Text(
                text = "QuotaPulse",
                style = MaterialTheme.typography.displayMedium,
                color = SoftIce
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "4G cap and 5G NR telemetry",
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSteel
            )
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CrispPrimaryButton(
                    text = "Browse Plans",
                    onClick = onNavigateToCatalog,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_browse_isp_button")
                )
                CrispGhostButton(
                    text = "Custom",
                    onClick = onOpenCustomBuilder,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_custom_plan_button")
                )
            }
            Spacer(modifier = Modifier.height(36.dp))
        }

        if (popularPresets.isNotEmpty()) {
            item {
                Text(
                    text = "QUICK START",
                    style = MaterialTheme.typography.labelSmall,
                    color = DimSlate
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrecisionHairline()
            }

            popularPresets.forEach { preset ->
                item(key = preset.id) {
                    val carrier = Carrier.fromString(preset.carrier)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQuickActivatePreset(preset) }
                            .padding(vertical = 15.dp)
                            .testTag("quick_start_${preset.priceInr}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CarrierLogo(carrier = carrier, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SoftIce,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${DataFormatters.formatCompactDataMb(preset.quotaMb)}/d · ${preset.validityDays}d" +
                                        if (preset.supports5gUnlimited) " · 5G" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSteel
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = DataFormatters.formatRupees(preset.priceInr),
                            fontFamily = InstrumentSansFamily,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SoftIce
                        )
                    }
                    PrecisionHairline()
                }
            }
        }
    }
}
