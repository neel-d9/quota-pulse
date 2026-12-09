package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Carrier
import com.example.domain.DailyUsagePoint
import com.example.domain.DataFormatters
import com.example.domain.QuotaHealth
import com.example.domain.QuotaSnapshot
import com.example.ui.theme.DimSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OledBlack
import com.example.ui.theme.RecessedTrack
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftIce
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SpecularBottom
import com.example.ui.theme.SpecularTop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Razor-thin 0.5dp Linear/Raycast structural hairline.
 */
@Composable
fun PrecisionHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = HairlineBorder
    )
}

/**
 * Lightweight recessed surface reserved strictly for compact interactive chips/pickers in sheets.
 */
@Composable
fun BentoSurface(
    modifier: Modifier = Modifier,
    containerColor: Color = SlateCard,
    spotlightColor: Color? = null,
    cornerRadius: Dp = 14.dp,
    contentPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "surface_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = spotlightColor?.copy(alpha = 0.25f) ?: HairlineBorder

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(containerColor)
            .border(0.75.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LiveRadioBeacon(
    color: Color,
    isPulsing: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radio_pulse")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    Box(
        modifier = modifier.size(14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isPulsing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = (size.minDimension / 2f) * (0.35f + 0.65f * pulseProgress)
                drawCircle(
                    color = color.copy(alpha = (1f - pulseProgress) * 0.45f),
                    radius = radius
                )
            }
        }
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun CarrierDotTag(
    carrier: Carrier,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(carrier.accentColor)
        )
        Text(
            text = carrier.shortBadge,
            style = MaterialTheme.typography.titleMedium,
            color = SoftIce,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun <T> SegmentedPillBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(RecessedTrack)
            .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { (value, label) ->
            val isSelected = value == selected
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) SlateElevated else Color.Transparent,
                label = "seg_bg"
            )
            val txtColor by animateColorAsState(
                targetValue = if (isSelected) SoftIce else MutedSteel,
                label = "seg_txt"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgColor)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = txtColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CrispPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) SoftIce else SlateCard,
        contentColor = if (enabled) OledBlack else DimSlate,
        modifier = modifier
            .scale(scale)
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CrispGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentColor: Color = SoftIce
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ghost_scale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        contentColor = contentColor,
        border = BorderStroke(0.75.dp, HairlineBorder),
        modifier = modifier
            .scale(scale)
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun healthColor(health: QuotaHealth): Color = when (health) {
    QuotaHealth.UNMETERED -> EmeraldNeon
    QuotaHealth.SAFE -> ElectricCyan
    QuotaHealth.MODERATE -> ElectricCyan
    QuotaHealth.WARNING -> SolarAmber
    QuotaHealth.CRITICAL -> SignalCoral
}

/**
 * Frameless Chronometer Telemetry Dial floating directly on #060709 void.
 * Ultra-crisp 54sp tabular hero figure + single minimal caption. Zero box/border bloat.
 */
@Composable
fun PrecisionDialGauge(
    snapshot: QuotaSnapshot,
    modifier: Modifier = Modifier
) {
    val signalAccent = healthColor(snapshot.health)

    val animatedFraction by animateFloatAsState(
        targetValue = snapshot.dailyFractionRemaining,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "dial_sweep"
    )

    val (heroNumber, heroUnit) = remember(snapshot.baseRemainingMb) {
        val safe = snapshot.baseRemainingMb.coerceAtLeast(0.0)
        if (safe >= 1024.0) {
            String.format("%.2f", safe / 1024.0) to "GB"
        } else {
            String.format("%.0f", safe) to "MB"
        }
    }

    val captionText = when {
        snapshot.isFiveGUnlimitedActiveNow -> "4G paused · ${snapshot.radioStatusLabel}"
        snapshot.isFreeWindowActiveNow -> "4G paused · free window"
        else -> "4G left · ${snapshot.projectedDepletionLabel.lowercase()}"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(256.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(248.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 148f
            val totalSweep = 244f

            // Subtle ambient radial halo behind active arc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        signalAccent.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // 48 machined micro-ticks
            val tickCount = 48
            val outerR = size.minDimension / 2f - 2.dp.toPx()
            val innerR = outerR - 6.dp.toPx()
            val activeTicks = (tickCount * animatedFraction).toInt()

            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount
                val angleDeg = startAngle + totalSweep * frac
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 12 == 0
                val tickInner = if (isMajor) innerR - 3.dp.toPx() else innerR
                val p1 = Offset(
                    center.x + (tickInner * cos(rad)).toFloat(),
                    center.y + (tickInner * sin(rad)).toFloat()
                )
                val p2 = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                )
                val tickColor = if (i <= activeTicks && animatedFraction > 0f) {
                    if (isMajor) signalAccent.copy(alpha = 0.85f) else signalAccent.copy(alpha = 0.35f)
                } else {
                    if (isMajor) HairlineBorder else HairlineSubtle
                }
                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Razor-clean 5dp sweep arc
            val arcRadius = innerR - 14.dp.toPx()
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val strokePx = 5.dp.toPx()

            drawArc(
                color = HairlineSubtle,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val sweepAngle = (totalSweep * animatedFraction).coerceAtLeast(if (animatedFraction > 0f) 2.5f else 0f)
            if (sweepAngle > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            signalAccent.copy(alpha = 0.4f),
                            signalAccent,
                            SoftIce.copy(alpha = 0.92f)
                        )
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                val endRad = (startAngle + sweepAngle) * (PI / 180.0)
                val tipX = center.x + (arcRadius * cos(endRad)).toFloat()
                val tipY = center.y + (arcRadius * sin(endRad)).toFloat()
                drawCircle(
                    color = signalAccent.copy(alpha = 0.32f),
                    radius = 7.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
                drawCircle(
                    color = SoftIce,
                    radius = 2.8.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = heroNumber,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 54.sp,
                    lineHeight = 56.sp,
                    letterSpacing = (-2.0).sp,
                    color = SoftIce
                )
                Text(
                    text = heroUnit,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = MutedSteel,
                    modifier = Modifier.padding(bottom = 9.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = captionText,
                style = MaterialTheme.typography.bodySmall,
                color = if (snapshot.isUnmeteredNow) EmeraldNeon else MutedSteel
            )
        }
    }
}

@Composable
fun FourGFiveGSplitBar(
    fourGMeteredMb: Double,
    fiveGUnmeteredMb: Double,
    modifier: Modifier = Modifier
) {
    val total = (fourGMeteredMb + fiveGUnmeteredMb).coerceAtLeast(1.0)
    val hasAny = fourGMeteredMb + fiveGUnmeteredMb > 0.0
    val fourGShare = if (hasAny) (fourGMeteredMb / total).toFloat().coerceIn(0f, 1f) else 0f
    val fiveGShare = if (hasAny) (fiveGUnmeteredMb / total).toFloat().coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(HairlineSubtle),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (fourGShare > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(fourGShare)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(ElectricCyan)
            )
        }
        if (fiveGShare > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(fiveGShare)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(EmeraldNeon)
            )
        }
        if (fourGShare <= 0.01f && fiveGShare <= 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HairlineBorder)
            )
        }
    }
}

@Composable
fun QuotaLinearBar(
    fractionRemaining: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fractionRemaining.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "linear_bar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(HairlineSubtle)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .height(height)
                .clip(RoundedCornerShape(50))
                .background(accentColor)
        )
    }
}

@Composable
fun SevenDayUsageChart(
    points: List<DailyUsagePoint>,
    onSelectDay: ((DailyUsagePoint) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val maxVal = max(
        points.maxOfOrNull { max(it.usedMb + it.fiveGUnmeteredMb, it.quotaMb) } ?: 1024.0,
        512.0
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barCount = points.size.coerceAtLeast(1)
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.34f).coerceAtMost(20.dp.toPx())
                val chartHeight = size.height - 10.dp.toPx()

                for (i in 0..2) {
                    val y = chartHeight * (i / 2f) + 5.dp.toPx()
                    drawLine(
                        color = HairlineSubtle,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 0.75.dp.toPx()
                    )
                }

                val quotaSample = points.lastOrNull()?.quotaMb ?: 0.0
                if (quotaSample > 0.0) {
                    val quotaRatio = (quotaSample / maxVal).toFloat().coerceIn(0f, 1f)
                    val quotaY = chartHeight * (1f - quotaRatio) + 5.dp.toPx()
                    drawLine(
                        color = DimSlate,
                        start = Offset(0f, quotaY),
                        end = Offset(size.width, quotaY),
                        strokeWidth = 0.75.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                points.forEachIndexed { index, pt ->
                    val left = slotWidth * index + (slotWidth - barWidth) / 2f
                    val fourGRatio = (pt.usedMb / maxVal).toFloat().coerceIn(0f, 1f)
                    val fiveGRatio = (pt.fiveGUnmeteredMb / maxVal).toFloat().coerceIn(0f, 1f - fourGRatio)

                    val fourGH = if (pt.usedMb > 0.0) {
                        (chartHeight * fourGRatio).coerceAtLeast(4.dp.toPx())
                    } else if (pt.fiveGUnmeteredMb <= 0.0) {
                        2.dp.toPx()
                    } else {
                        0f
                    }
                    val fiveGH = if (pt.fiveGUnmeteredMb > 0.0) {
                        (chartHeight * fiveGRatio).coerceAtLeast(4.dp.toPx())
                    } else {
                        0f
                    }

                    val baseBottom = chartHeight + 5.dp.toPx()
                    if (fourGH > 0f) {
                        val fourGTop = baseBottom - fourGH
                        val fourGColor = when {
                            pt.usedMb > pt.quotaMb -> SolarAmber
                            index == points.lastIndex -> ElectricCyan
                            pt.isBackfilled -> ElectricCyan.copy(alpha = 0.42f)
                            else -> ElectricCyan.copy(alpha = 0.65f)
                        }
                        drawRoundRect(
                            color = fourGColor,
                            topLeft = Offset(left, fourGTop),
                            size = Size(barWidth, fourGH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    if (fiveGH > 0f) {
                        val anchorY = if (fourGH > 0f) (baseBottom - fourGH - 2.dp.toPx()) else baseBottom
                        val fiveGTop = (anchorY - fiveGH).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = EmeraldNeon.copy(alpha = if (pt.isBackfilled) 0.55f else 0.85f),
                            topLeft = Offset(left, fiveGTop),
                            size = Size(barWidth, fiveGH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEachIndexed { idx, pt ->
                val tappable = pt.isBackfilled && onSelectDay != null && (pt.usedMb + pt.fiveGUnmeteredMb) > 0.1
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(
                            if (tappable) Modifier.clickable { onSelectDay?.invoke(pt) } else Modifier
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = DataFormatters.formatCompactDataMb(pt.usedMb + pt.fiveGUnmeteredMb),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx == points.lastIndex) SoftIce else DimSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pt.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx == points.lastIndex) SoftIce else MutedSteel
                    )
                    if (tappable) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (pt.fiveGUnmeteredMb > pt.usedMb) EmeraldNeon else DimSlate)
                        )
                    }
                }
            }
        }
    }
}

data class DockNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun FloatingNavDock(
    items: List<DockNavItem>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianSurface.copy(alpha = 0.96f))
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(listOf(SpecularTop, SpecularBottom)),
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val pillBg by animateColorAsState(
                    targetValue = if (selected) SlateElevated else Color.Transparent,
                    label = "dock_bg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) SoftIce else MutedSteel,
                    label = "dock_tint"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .clickable { onSelectRoute(item.route) }
                        .testTag("nav_tab_${item.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            color = iconTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
