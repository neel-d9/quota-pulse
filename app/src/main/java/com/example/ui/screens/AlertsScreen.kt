package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AlertConfigEntity
import com.example.data.local.UserPlanEntity
import com.example.data.model.FiveGVerificationMode
import com.example.domain.DataFormatters
import com.example.telemetry.LiveRadioState
import com.example.ui.components.CrispGhostButton
import com.example.ui.components.CrispPrimaryButton
import com.example.ui.components.PrecisionHairline
import com.example.ui.components.RadioStatusChip
import com.example.ui.components.SegmentedPillBar
import com.example.ui.theme.DimSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftIce

@Composable
fun AlertsScreen(
    config: AlertConfigEntity,
    activePlan: UserPlanEntity?,
    liveRadioState: LiveRadioState,
    onPhoneStatePermissionResult: () -> Unit,
    onToggleLiveRadioGuard: (Boolean) -> Unit,
    onUpdatePlan5gSettings: (supports5g: Boolean, mode: FiveGVerificationMode) -> Unit,
    onUpdateConfig: ((AlertConfigEntity) -> AlertConfigEntity) -> Unit,
    onSendTestAlert: () -> Unit,
    onOpenDataSaverSettings: () -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotifPermission = granted }
    )

    val guardPermsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onPhoneStatePermissionResult()
        if (results[Manifest.permission.READ_PHONE_STATE] == true || liveRadioState.hasPhoneStatePermission) {
            onToggleLiveRadioGuard(true)
        }
    }

    val activeMode = activePlan?.let { FiveGVerificationMode.fromString(it.fiveGVerificationMode) }
        ?: FiveGVerificationMode.NR_CELL_VERIFIED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 104.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Guard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftIce
                )
                RadioStatusChip(
                    label = liveRadioState.conciseStatusLabel(activeMode),
                    isFiveG = liveRadioState.hasActiveNrCellSignal,
                    isGuardActive = liveRadioState.isLiveGuardRunning
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                CrispPrimaryButton(
                    text = "Allow Notifications",
                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_notification_permission_button")
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Section 1: 5G Detection
        item {
            SectionCaption("5G DETECTION")
            Spacer(modifier = Modifier.height(8.dp))
            PrecisionHairline()

            SingleLineToggleRow(
                title = "Live 4G / 5G Split Guard",
                checked = liveRadioState.isLiveGuardRunning,
                onCheckedChange = { enable ->
                    if (enable) {
                        val perms = mutableListOf<String>()
                        if (!liveRadioState.hasPhoneStatePermission) perms.add(Manifest.permission.READ_PHONE_STATE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        if (perms.isEmpty()) onToggleLiveRadioGuard(true) else guardPermsLauncher.launch(perms.toTypedArray())
                    } else {
                        onToggleLiveRadioGuard(false)
                    }
                },
                testTag = "alerts_live_guard_switch"
            )
            PrecisionHairline()

            SingleLineToggleRow(
                title = "5G → 4G Drop Alert",
                checked = config.warnOn4gFallback,
                enabled = config.alertsEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(warnOn4gFallback = v) } },
                testTag = "warn_4g_fallback_switch"
            )
            PrecisionHairline()

            if (activePlan != null) {
                SingleLineToggleRow(
                    title = "Plan Unlimited 5G",
                    checked = activePlan.supports5gUnlimited,
                    onCheckedChange = { enabled ->
                        onUpdatePlan5gSettings(enabled, activeMode)
                    }
                )
                AnimatedVisibility(
                    visible = activePlan.supports5gUnlimited,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(4.dp))
                        SegmentedPillBar(
                            items = FiveGVerificationMode.entries.map { it to it.shortLabel },
                            selected = activeMode,
                            onSelect = { mode -> onUpdatePlan5gSettings(true, mode) }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
                PrecisionHairline()
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        // Section 2: 4G Thresholds
        item {
            SectionCaption("4G THRESHOLDS")
            Spacer(modifier = Modifier.height(8.dp))
            PrecisionHairline()

            SingleLineToggleRow(
                title = "Quota Alerts",
                checked = config.alertsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    onUpdateConfig { it.copy(alertsEnabled = enabled) }
                },
                testTag = "master_alerts_switch"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThresholdPill(
                    label = "50%",
                    active = config.warnAt50Percent,
                    enabled = config.alertsEnabled,
                    onClick = { onUpdateConfig { it.copy(warnAt50Percent = !it.warnAt50Percent) } },
                    modifier = Modifier.weight(1f)
                )
                ThresholdPill(
                    label = "80%",
                    active = config.warnAt80Percent,
                    enabled = config.alertsEnabled,
                    onClick = { onUpdateConfig { it.copy(warnAt80Percent = !it.warnAt80Percent) } },
                    modifier = Modifier.weight(1f)
                )
                ThresholdPill(
                    label = "90%",
                    active = config.warnAt90Percent,
                    enabled = config.alertsEnabled,
                    onClick = { onUpdateConfig { it.copy(warnAt90Percent = !it.warnAt90Percent) } },
                    modifier = Modifier.weight(1f)
                )
                ThresholdPill(
                    label = "100%",
                    active = config.warnAt100Percent,
                    enabled = config.alertsEnabled,
                    onClick = { onUpdateConfig { it.copy(warnAt100Percent = !it.warnAt100Percent) } },
                    modifier = Modifier.weight(1f)
                )
            }
            PrecisionHairline()

            SingleLineToggleRow(
                title = "Early Pace Alert",
                checked = config.enablePaceAlert,
                enabled = config.alertsEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(enablePaceAlert = v) } },
                testTag = "pace_alert_switch"
            )
            AnimatedVisibility(
                visible = config.enablePaceAlert && config.alertsEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    SegmentedPillBar(
                        items = listOf(19, 20, 21, 22).map { it to DataFormatters.formatHour12(it) },
                        selected = config.paceTargetHour,
                        onSelect = { hr -> onUpdateConfig { it.copy(paceTargetHour = hr) } }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
            PrecisionHairline()

            SingleLineToggleRow(
                title = "Expiry Reminder",
                checked = config.enableExpiryReminder,
                enabled = config.alertsEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(enableExpiryReminder = v) } }
            )
            PrecisionHairline()

            SingleLineToggleRow(
                title = "Weekend Rollover",
                checked = config.enableRolloverNotice,
                enabled = config.alertsEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(enableRolloverNotice = v) } }
            )
            PrecisionHairline()

            Spacer(modifier = Modifier.height(28.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CrispPrimaryButton(
                    text = "Test Alert",
                    onClick = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSendTestAlert()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_test_alert_button")
                )
                CrispGhostButton(
                    text = "Data Saver",
                    onClick = onOpenDataSaverSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("alerts_open_data_saver_button")
                )
            }
        }
    }
}

@Composable
private fun SectionCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = DimSlate
    )
}

@Composable
private fun SingleLineToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) SoftIce else DimSlate,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun ThresholdPill(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (enabled && active) SlateElevated else Color.Transparent,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> HairlineBorder.copy(alpha = 0.4f)
            active -> ElectricCyan.copy(alpha = 0.55f)
            else -> HairlineBorder
        },
        animationSpec = tween(180),
        label = "pill_border"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> DimSlate
            active -> SoftIce
            else -> MutedSteel
        },
        animationSpec = tween(180),
        label = "pill_text"
    )
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor
        )
    }
}
