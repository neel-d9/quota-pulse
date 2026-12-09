package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DataFormatters
import com.example.ui.components.CrispGhostButton
import com.example.ui.components.CrispPrimaryButton
import com.example.ui.components.PrecisionHairline
import com.example.ui.components.QuotaLinearBar
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.SevenDayUsageChart
import com.example.ui.theme.DimSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InstrumentSansFamily
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SoftIce
import com.example.ui.theme.SolarAmber
import com.example.ui.viewmodel.QuotaPulseUiState

@Composable
fun InsightsScreen(
    state: QuotaPulseUiState,
    onChangePerAppDays: (Int) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDataSaverSettings: () -> Unit
) {
    val snapshot = state.currentSnapshot
    val total7dMb = snapshot?.last7Days?.sumOf { it.totalMobileMb } ?: 0.0
    val avgDailyMb = snapshot?.last7Days?.map { it.totalMobileMb }?.average()?.takeIf { !it.isNaN() } ?: 0.0
    val todayFourGMb = snapshot?.fourGMeteredTodayMb ?: 0.0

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
                    text = "Insights",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftIce
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRefreshTelemetry)
                        .testTag("insights_refresh_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Refresh",
                        tint = MutedSteel,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Frameless 3-Column KPI Strip separated by vertical hairlines
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                KpiMetric(
                    label = "7D TOTAL",
                    value = DataFormatters.formatCompactDataMb(total7dMb),
                    valueColor = SoftIce,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(34.dp)
                        .background(HairlineBorder)
                )
                KpiMetric(
                    label = "DAILY AVG",
                    value = DataFormatters.formatCompactDataMb(avgDailyMb),
                    valueColor = SoftIce,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(34.dp)
                        .background(HairlineBorder)
                )
                KpiMetric(
                    label = "TODAY 4G",
                    value = DataFormatters.formatCompactDataMb(todayFourGMb),
                    valueColor = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
            PrecisionHairline()
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Frameless 7-Day Usage Chart: unified past days + live Today 4G/5G split
        if (snapshot != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("7-DAY USAGE", style = MaterialTheme.typography.labelSmall, color = DimSlate)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Past", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                        Text("4G", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        if (snapshot.plan.supports5gUnlimited) {
                            Text("5G", style = MaterialTheme.typography.labelMedium, color = EmeraldNeon)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SevenDayUsageChart(points = snapshot.last7Days)
                Spacer(modifier = Modifier.height(28.dp))
                PrecisionHairline()
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Per-App Cellular Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("APPS", style = MaterialTheme.typography.labelSmall, color = DimSlate)
                if (state.hasUsageAccessPermission) {
                    Text(
                        text = "Cellular only",
                        style = MaterialTheme.typography.bodySmall,
                        color = DimSlate
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (!state.hasUsageAccessPermission) {
                CrispPrimaryButton(
                    text = "Enable Usage Access",
                    onClick = onOpenUsageAccessSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_grant_usage_access_button")
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                            .testTag("insights_open_app_info_settings")
                    )
                }
            } else {
                SegmentedPillBar(
                    items = listOf(1 to "Today", 7 to "7d", 30 to "30d"),
                    selected = state.perAppDaysFilter,
                    onSelect = onChangePerAppDays
                )
                Spacer(modifier = Modifier.height(18.dp))

                AnimatedContent(
                    targetState = state.perAppDaysFilter to state.perAppUsage,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "per_app_list_transition"
                ) { (_, apps) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (apps.isEmpty()) {
                            Text(
                                text = "No cellular traffic in this window",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSteel,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            val maxAppMb = apps.maxOfOrNull { it.mobileMb }?.coerceAtLeast(1.0) ?: 1.0
                            val sumAppMb = apps.sumOf { it.mobileMb }.coerceAtLeast(1.0)
                            apps.forEachIndexed { index, app ->
                                if (index > 0) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                                val sharePct = ((app.mobileMb / sumAppMb) * 100.0).toInt().coerceIn(1, 100)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SoftIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = DataFormatters.formatDataMb(app.mobileMb),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SoftIce
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                QuotaLinearBar(
                                    fractionRemaining = (app.mobileMb / maxAppMb).toFloat().coerceIn(0.04f, 1f),
                                    accentColor = if (sharePct >= 35) SolarAmber else ElectricCyan,
                                    height = 3.dp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                CrispGhostButton(
                    text = "Data Saver",
                    onClick = onOpenDataSaverSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun KpiMetric(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = DimSlate
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = InstrumentSansFamily,
                fontSize = 18.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}
