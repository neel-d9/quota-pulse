package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Carrier
import com.example.domain.DailyUsagePoint
import com.example.domain.DataFormatters
import com.example.domain.QuotaHealth
import com.example.domain.QuotaSnapshot
import com.example.ui.theme.DimSlate
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InstrumentSansFamily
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
 * Razor-thin 0.5dp Swiss structural hairline.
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
 * Authentic carrier brand logo rendered from crisp vector drawables (Jio, Airtel, Vi, BSNL, Custom).
 */
@Composable
fun CarrierLogo(
    carrier: Carrier,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val logoRes = when (carrier) {
        Carrier.JIO -> R.drawable.ic_carrier_jio
        Carrier.AIRTEL -> R.drawable.ic_carrier_airtel
        Carrier.VI -> R.drawable.ic_carrier_vi
        Carrier.BSNL -> R.drawable.ic_carrier_bsnl
        Carrier.CUSTOM -> R.drawable.ic_carrier_custom
    }
    Image(
        painter = painterResource(id = logoRes),
        contentDescription = "${carrier.displayName} logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

/**
 * Clean typographic radio status pill (zero pulsing dots).
 */
@Composable
fun RadioStatusChip(
    label: String,
    isFiveG: Boolean,
    isGuardActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "radio_chip_scale"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFiveG -> EmeraldNeon
            isGuardActive -> SoftIce
            else -> MutedSteel
        },
        animationSpec = tween(220),
        label = "radio_text_color"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFiveG -> EmeraldNeon.copy(alpha = 0.35f)
            isGuardActive -> HairlineBorder
            else -> HairlineSubtle
        },
        animationSpec = tween(220),
        label = "radio_border_color"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isGuardActive || isFiveG) SlateCard else Color.Transparent)
            .border(0.75.dp, borderColor, RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 3 })
            },
            label = "radio_status_label"
        ) { targetLabel ->
            Text(
                text = targetLabel,
                fontFamily = InstrumentSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.1.sp,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Lightweight recessed chip surface reserved strictly for quick-pickers in modal sheets.
 */
@Composable
fun BentoSurface(
    modifier: Modifier = Modifier,
    containerColor: Color = SlateCard,
    spotlightColor: Color? = null,
    cornerRadius: Dp = 12.dp,
    contentPadding: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.97f else 1f,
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

/**
 * Physics-driven sliding segmented control: active thumb glides smoothly via spring animation.
 */
@Composable
fun <T> SegmentedPillBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val selectedIndex = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(RecessedTrack)
            .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(3.dp)
    ) {
        val slotWidth = maxWidth / items.size
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "segment_slide"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(SlateElevated)
                .border(
                    0.5.dp,
                    Brush.verticalGradient(listOf(SpecularTop, SpecularBottom)),
                    RoundedCornerShape(7.dp)
                )
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEach { (value, label) ->
                val isSelected = value == selected
                val txtColor by animateColorAsState(
                    targetValue = if (isSelected) SoftIce else MutedSteel,
                    animationSpec = tween(180),
                    label = "seg_txt"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(value) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontFamily = DmSansFamily,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 12.5.sp,
                        color = txtColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
        targetValue = if (pressed && enabled) 0.97f else 1f,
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
                fontFamily = InstrumentSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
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
        targetValue = if (pressed) 0.97f else 1f,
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
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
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
 * Frameless Swiss Chronometer Dial floating on #060709 void.
 * Crisp Instrument Sans tabular numerals with smooth animated updates, clean rounded sweep arc, zero dot artefacts.
 */
@Composable
fun PrecisionDialGauge(
    snapshot: QuotaSnapshot,
    modifier: Modifier = Modifier
) {
    val signalAccent by animateColorAsState(
        targetValue = healthColor(snapshot.health),
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "dial_accent"
    )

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
            .height(258.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(250.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 148f
            val totalSweep = 244f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        signalAccent.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // 48 precision radial ticks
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
                    if (isMajor) signalAccent.copy(alpha = 0.85f) else signalAccent.copy(alpha = 0.32f)
                } else {
                    if (isMajor) HairlineBorder else HairlineSubtle
                }
                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.85.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Razor-clean 5dp sweep arc with pure rounded ends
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
                            signalAccent.copy(alpha = 0.45f),
                            signalAccent,
                            SoftIce.copy(alpha = 0.9f)
                        )
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            AnimatedContent(
                targetState = heroNumber to heroUnit,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 5 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 5 })
                },
                label = "hero_number_roll"
            ) { (num, unit) ->
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = num,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 56.sp,
                            lineHeight = 58.sp,
                            letterSpacing = (-2.2).sp
                        ),
                        color = SoftIce
                    )
                    Text(
                        text = unit,
                        fontFamily = InstrumentSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        color = MutedSteel,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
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
    val targetFourG = if (hasAny) (fourGMeteredMb / total).toFloat().coerceIn(0f, 1f) else 0f
    val targetFiveG = if (hasAny) (fiveGUnmeteredMb / total).toFloat().coerceIn(0f, 1f) else 0f

    val fourGShare by animateFloatAsState(
        targetValue = targetFourG,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "split_4g"
    )
    val fiveGShare by animateFloatAsState(
        targetValue = targetFiveG,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "split_5g"
    )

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

/**
 * Frameless 7-day usage chart.
 * Past days display a single unified cellular usage bar (since historical 4G/5G split is irrelevant
 * after a daily reset), while Today highlights the live 4G metered vs 5G unlimited split.
 */
@Composable
fun SevenDayUsageChart(
    points: List<DailyUsagePoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = max(
        points.maxOfOrNull { max(it.totalMobileMb, it.quotaMb) } ?: 1024.0,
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
                    val baseBottom = chartHeight + 5.dp.toPx()

                    if (!pt.showRadioSplit) {
                        // Unified historical mobile usage bar
                        val totalRatio = (pt.totalMobileMb / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = if (pt.totalMobileMb > 0.0) {
                            (chartHeight * totalRatio).coerceAtLeast(4.dp.toPx())
                        } else {
                            2.dp.toPx()
                        }
                        drawRoundRect(
                            color = if (pt.totalMobileMb > 0.0) MutedSteel.copy(alpha = 0.55f) else HairlineBorder,
                            topLeft = Offset(left, baseBottom - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    } else {
                        // Active cycle day (Today): crisp 4G metered + 5G unlimited stacked bar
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

                        if (fourGH > 0f) {
                            val fourGTop = baseBottom - fourGH
                            val fourGColor = if (pt.usedMb > pt.quotaMb) SolarAmber else ElectricCyan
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
                                color = EmeraldNeon.copy(alpha = 0.9f),
                                topLeft = Offset(left, fiveGTop),
                                size = Size(barWidth, fiveGH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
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
                val isToday = idx == points.lastIndex
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = DataFormatters.formatCompactDataMb(pt.totalMobileMb),
                        fontFamily = InstrumentSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (isToday) SoftIce else DimSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pt.dayLabel,
                        fontFamily = DmSansFamily,
                        fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 11.5.sp,
                        color = if (isToday) SoftIce else MutedSteel
                    )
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

/**
 * Floating Matte Glass Dock synced 1:1 with HorizontalPager progress for fluid, zero-lag tab glides.
 */
@Composable
fun FloatingNavDock(
    items: List<DockNavItem>,
    selectedIndex: Int,
    pageProgress: Float,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val clampedProgress = pageProgress.coerceIn(0f, (items.size - 1).toFloat())

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(29.dp))
                .background(ObsidianSurface.copy(alpha = 0.96f))
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(listOf(SpecularTop, SpecularBottom)),
                    shape = RoundedCornerShape(29.dp)
                )
                .padding(horizontal = 5.dp, vertical = 5.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val pillOffset = slotWidth * clampedProgress

            // Continuous capsule synced directly to pager position
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SlateElevated)
                    .border(
                        width = 0.5.dp,
                        brush = Brush.verticalGradient(listOf(SpecularTop, SpecularBottom)),
                        shape = RoundedCornerShape(24.dp)
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val selected = selectedIndex == index
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) SoftIce else MutedSteel,
                        animationSpec = tween(180),
                        label = "dock_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dock_icon_scale"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectIndex(index) }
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
                                modifier = Modifier
                                    .size(19.dp)
                                    .scale(iconScale)
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = item.label,
                                fontFamily = DmSansFamily,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                fontSize = 10.sp,
                                color = iconTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
