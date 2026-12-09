package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.IspPresetEntity
import com.example.data.model.BucketType
import com.example.data.model.Carrier
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.PresetCategory
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode
import com.example.domain.DataFormatters
import com.example.domain.QuotaSnapshot
import com.example.ui.theme.DimSlate
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SoftIce
import com.example.ui.theme.SolarAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogTopUpSheet(
    activeCarrier: Carrier,
    boosterPresets: List<IspPresetEntity>,
    onDismiss: () -> Unit,
    onAddBucket: (
        title: String,
        bucketType: BucketType,
        amountMb: Double,
        priceInr: Int,
        validityDays: Int,
        inheritsBaseValidity: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bucketType by remember { mutableStateOf(BucketType.TOPUP_BOOSTER) }
    var title by remember { mutableStateOf("${activeCarrier.shortBadge} Booster") }
    var amountText by remember { mutableStateOf("2") }
    var useGbUnit by remember { mutableStateOf(true) }
    var priceText by remember { mutableStateOf("29") }
    var validityText by remember { mutableStateOf("2") }
    var inheritsBase by remember { mutableStateOf(false) }

    val relevantBoosters = remember(boosterPresets, activeCarrier) {
        val exact = boosterPresets.filter {
            it.category == PresetCategory.DATA_BOOSTER.name &&
                it.carrier.equals(activeCarrier.name, ignoreCase = true)
        }
        if (exact.isNotEmpty()) exact else boosterPresets.filter { it.category == PresetCategory.DATA_BOOSTER.name }.take(6)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Log Top-Up", style = MaterialTheme.typography.headlineMedium, color = SoftIce)

            if (relevantBoosters.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    relevantBoosters.forEach { preset ->
                        BentoSurface(
                            containerColor = SlateCard,
                            cornerRadius = 10.dp,
                            contentPadding = 10.dp,
                            onClick = {
                                onAddBucket(
                                    preset.name,
                                    BucketType.TOPUP_BOOSTER,
                                    preset.quotaMb,
                                    preset.priceInr,
                                    preset.validityDays,
                                    preset.validityDays >= 28
                                )
                                onDismiss()
                            },
                            modifier = Modifier.testTag("quick_booster_${preset.priceInr}")
                        ) {
                            Text(
                                text = DataFormatters.formatRupees(preset.priceInr),
                                style = MaterialTheme.typography.titleMedium,
                                color = SoftIce,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${DataFormatters.formatCompactDataMb(preset.quotaMb)} · ${preset.validityDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarAmber
                            )
                        }
                    }
                }
            }

            PrecisionHairline()

            SegmentedPillBar(
                items = listOf(
                    BucketType.TOPUP_BOOSTER to "Top-Up",
                    BucketType.BONUS_FREEBIE to "Bonus",
                    BucketType.CARRYOVER to "Carryover"
                ),
                selected = bucketType,
                onSelect = {
                    bucketType = it
                    if (it == BucketType.BONUS_FREEBIE) {
                        title = "Bonus Data"
                        priceText = "0"
                    }
                }
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Label") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topup_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(if (useGbUnit) "GB" else "MB") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("topup_amount_input")
                )
                SegmentedPillBar(
                    items = listOf(true to "GB", false to "MB"),
                    selected = useGbUnit,
                    onSelect = { useGbUnit = it },
                    modifier = Modifier.weight(0.9f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("₹ Price") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = validityText,
                    onValueChange = { validityText = it.filter { ch -> ch.isDigit() } },
                    enabled = !inheritsBase,
                    label = { Text("Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Match Base Expiry", style = MaterialTheme.typography.bodyLarge, color = SoftIce)
                Switch(checked = inheritsBase, onCheckedChange = { inheritsBase = it })
            }

            CrispPrimaryButton(
                text = "Add to Stack",
                onClick = {
                    val rawVal = amountText.toDoubleOrNull() ?: 1.0
                    val mb = if (useGbUnit) rawVal * 1024.0 else rawVal
                    val price = priceText.toIntOrNull() ?: 0
                    val days = validityText.toIntOrNull() ?: 1
                    onAddBucket(title, bucketType, mb, price, days, inheritsBase)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_add_topup_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalibrateBalanceSheet(
    snapshot: QuotaSnapshot,
    onDismiss: () -> Unit,
    onCalibrateRemainingMb: (Double) -> Unit,
    onCalibrateFourGUsedMb: (Double) -> Unit,
    onLogManualDeltaMb: (Double, Boolean) -> Unit,
    onUpdateRolloverMb: (Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var enterModeUsed by remember { mutableStateOf(true) }
    var fourGInputGbText by remember {
        mutableStateOf(String.format("%.2f", snapshot.fourGMeteredTodayMb / 1024.0))
    }
    var rolloverGbText by remember {
        mutableStateOf(String.format("%.2f", snapshot.rolloverTotalMb / 1024.0))
    }
    var logAsFiveG by remember { mutableStateOf(false) }

    val parsedInputMb = (fourGInputGbText.toDoubleOrNull() ?: 0.0) * 1024.0
    val previewFourGUsedMb = if (enterModeUsed) {
        parsedInputMb.coerceAtLeast(0.0)
    } else {
        (snapshot.baseQuotaMb - parsedInputMb).coerceAtLeast(0.0)
    }
    val previewFiveGMb = if (snapshot.plan.supports5gUnlimited) {
        (maxOf(snapshot.todayTotalMobileMb, previewFourGUsedMb) - previewFourGUsedMb).coerceAtLeast(0.0)
    } else {
        0.0
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Sync 4G Counter", style = MaterialTheme.typography.headlineMedium, color = SoftIce)

            SegmentedPillBar(
                items = listOf(true to "4G Used Today", false to "4G Left Today"),
                selected = enterModeUsed,
                onSelect = { isUsed ->
                    enterModeUsed = isUsed
                    fourGInputGbText = if (isUsed) {
                        String.format("%.2f", snapshot.fourGMeteredTodayMb / 1024.0)
                    } else {
                        String.format("%.2f", snapshot.baseRemainingMb / 1024.0)
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = fourGInputGbText,
                    onValueChange = { fourGInputGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(if (enterModeUsed) "4G Used (GB)" else "4G Remaining (GB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calibrate_remaining_input")
                )
                CrispPrimaryButton(
                    text = "Sync",
                    onClick = {
                        val gb = fourGInputGbText.toDoubleOrNull() ?: 0.0
                        if (enterModeUsed) {
                            onCalibrateFourGUsedMb(gb * 1024.0)
                        } else {
                            onCalibrateRemainingMb(gb * 1024.0)
                        }
                        onDismiss()
                    },
                    modifier = Modifier.testTag("apply_calibration_button")
                )
            }

            if (snapshot.plan.supports5gUnlimited && snapshot.todayTotalMobileMb > 0.5) {
                Text(
                    text = "Today total ${DataFormatters.formatDataMb(maxOf(snapshot.todayTotalMobileMb, previewFourGUsedMb))} · 5G auto-set to ${DataFormatters.formatDataMb(previewFiveGMb)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel
                )
            }

            PrecisionHairline()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("QUICK LOG", style = MaterialTheme.typography.labelSmall, color = DimSlate)
                SegmentedPillBar(
                    items = listOf(false to "4G", true to "5G"),
                    selected = logAsFiveG,
                    onSelect = { logAsFiveG = it },
                    modifier = Modifier.width(130.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(100.0 to "+100 MB", 250.0 to "+250 MB", 512.0 to "+500 MB", 1024.0 to "+1 GB", -256.0 to "-256 MB").forEach { (delta, label) ->
                    CrispGhostButton(
                        text = label,
                        onClick = {
                            onLogManualDeltaMb(delta, logAsFiveG)
                            onDismiss()
                        },
                        contentColor = if (logAsFiveG) EmeraldNeon else SoftIce,
                        modifier = Modifier.testTag("manual_delta_${delta.toInt()}")
                    )
                }
            }

            if (snapshot.rolloverMode != RolloverMode.NONE) {
                PrecisionHairline()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rolloverGbText,
                        onValueChange = { rolloverGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Rollover (GB)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    CrispPrimaryButton(
                        text = "Save",
                        onClick = {
                            val gb = rolloverGbText.toDoubleOrNull() ?: 0.0
                            onUpdateRolloverMb(gb * 1024.0)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPlanBuilderSheet(
    initialPreset: IspPresetEntity? = null,
    defaultSimSlot: Int = 1,
    onDismiss: () -> Unit,
    onSavePlan: (
        simSlot: Int,
        carrier: Carrier,
        planName: String,
        priceInr: Int,
        cadence: QuotaCadence,
        quotaMb: Double,
        validityDays: Int,
        resetHour: Int,
        rolloverMode: RolloverMode,
        rolloverCapMb: Double,
        initialRolloverMb: Double,
        freeStartHour: Int,
        freeEndHour: Int,
        supports5gUnlimited: Boolean,
        verificationMode: FiveGVerificationMode,
        bonusMb: Double,
        saveAsPreset: Boolean,
        daysElapsedAlready: Int
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var simSlot by remember { mutableIntStateOf(defaultSimSlot) }
    var carrier by remember {
        mutableStateOf(initialPreset?.let { Carrier.fromString(it.carrier) } ?: Carrier.JIO)
    }
    var planName by remember { mutableStateOf(initialPreset?.name ?: "") }
    var priceText by remember { mutableStateOf(initialPreset?.priceInr?.toString() ?: "349") }
    var cadence by remember {
        mutableStateOf(initialPreset?.let { QuotaCadence.fromString(it.cadenceType) } ?: QuotaCadence.DAILY_RESET)
    }
    var quotaGbText by remember {
        mutableStateOf(
            if (initialPreset != null) String.format("%.1f", initialPreset.quotaMb / 1024.0) else "2.0"
        )
    }
    var validityDaysText by remember { mutableStateOf(initialPreset?.validityDays?.toString() ?: "28") }
    var daysElapsedText by remember { mutableStateOf("0") }
    var rolloverMode by remember {
        mutableStateOf(initialPreset?.let { RolloverMode.fromString(it.rolloverMode) } ?: RolloverMode.NONE)
    }
    var rolloverCapGbText by remember {
        mutableStateOf(
            if (initialPreset != null && initialPreset.rolloverCapMb > 0)
                String.format("%.0f", initialPreset.rolloverCapMb / 1024.0)
            else "200"
        )
    }
    var initialRolloverGbText by remember { mutableStateOf("0") }
    var supports5gUnlimited by remember { mutableStateOf(initialPreset?.supports5gUnlimited ?: true) }
    var verificationMode by remember {
        mutableStateOf(
            if (carrier == Carrier.JIO) FiveGVerificationMode.STRICT_SA_ONLY else FiveGVerificationMode.NR_CELL_VERIFIED
        )
    }
    var enableFreeWindow by remember {
        mutableStateOf(initialPreset != null && initialPreset.freeWindowStartHour >= 0)
    }
    var freeStartHour by remember { mutableIntStateOf(initialPreset?.freeWindowStartHour?.takeIf { it >= 0 } ?: 0) }
    var freeEndHour by remember { mutableIntStateOf(initialPreset?.freeWindowEndHour?.takeIf { it >= 0 } ?: 6) }
    var bonusGbText by remember {
        mutableStateOf(
            if (initialPreset != null && initialPreset.bonusMb > 0)
                String.format("%.1f", initialPreset.bonusMb / 1024.0)
            else "0"
        )
    }
    var saveAsPreset by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialPreset != null) "Tweak Plan" else "Custom Plan",
                style = MaterialTheme.typography.headlineMedium,
                color = SoftIce
            )

            SegmentedPillBar(
                items = listOf(1 to "SIM 1", 2 to "SIM 2"),
                selected = simSlot,
                onSelect = { simSlot = it }
            )

            SegmentedPillBar(
                items = Carrier.entries.map { it to it.shortBadge },
                selected = carrier,
                onSelect = {
                    carrier = it
                    verificationMode = if (it == Carrier.JIO) {
                        FiveGVerificationMode.STRICT_SA_ONLY
                    } else {
                        FiveGVerificationMode.NR_CELL_VERIFIED
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = planName,
                    onValueChange = { planName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("custom_plan_name_input")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            SegmentedPillBar(
                items = QuotaCadence.entries.map { it to it.displayName },
                selected = cadence,
                onSelect = { cadence = it }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = quotaGbText,
                    onValueChange = { quotaGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("4G Cap (GB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_plan_quota_input")
                )
                OutlinedTextField(
                    value = validityDaysText,
                    onValueChange = { validityDaysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("custom_plan_validity_input")
                )
                OutlinedTextField(
                    value = daysElapsedText,
                    onValueChange = { daysElapsedText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Elapsed") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.75f)
                )
            }

            PrecisionHairline()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Unlimited 5G", style = MaterialTheme.typography.bodyLarge, color = SoftIce)
                Switch(checked = supports5gUnlimited, onCheckedChange = { supports5gUnlimited = it })
            }
            if (supports5gUnlimited) {
                SegmentedPillBar(
                    items = FiveGVerificationMode.entries.map { it to it.shortLabel },
                    selected = verificationMode,
                    onSelect = { verificationMode = it }
                )
            }

            PrecisionHairline()

            Text("ROLLOVER", style = MaterialTheme.typography.labelSmall, color = DimSlate)
            SegmentedPillBar(
                items = listOf(
                    RolloverMode.NONE to "None",
                    RolloverMode.WEEKEND_SAT_SUN to "Weekend",
                    RolloverMode.MONTHLY_CAP to "Cycle Cap"
                ),
                selected = rolloverMode,
                onSelect = { rolloverMode = it }
            )

            if (rolloverMode != RolloverMode.NONE) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = initialRolloverGbText,
                        onValueChange = { initialRolloverGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Rollover (GB)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (rolloverMode == RolloverMode.MONTHLY_CAP) {
                        OutlinedTextField(
                            value = rolloverCapGbText,
                            onValueChange = { rolloverCapGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Cap (GB)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Off-Peak Free Window", style = MaterialTheme.typography.bodyLarge, color = SoftIce)
                Switch(checked = enableFreeWindow, onCheckedChange = { enableFreeWindow = it })
            }
            if (enableFreeWindow) {
                SegmentedPillBar(
                    items = listOf(6 to "12–6 AM", 12 to "12 AM–12 PM"),
                    selected = freeEndHour,
                    onSelect = {
                        freeStartHour = 0
                        freeEndHour = it
                    }
                )
            }

            OutlinedTextField(
                value = bonusGbText,
                onValueChange = { bonusGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Bonus Data (GB)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save to catalog", style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
            }

            CrispPrimaryButton(
                text = "Activate on SIM $simSlot",
                onClick = {
                    val quotaMb = (quotaGbText.toDoubleOrNull() ?: 2.0) * 1024.0
                    val days = validityDaysText.toIntOrNull() ?: 28
                    val elapsed = daysElapsedText.toIntOrNull() ?: 0
                    val price = priceText.toIntOrNull() ?: 0
                    val capMb = (rolloverCapGbText.toDoubleOrNull() ?: 200.0) * 1024.0
                    val initRollMb = (initialRolloverGbText.toDoubleOrNull() ?: 0.0) * 1024.0
                    val bonusMb = (bonusGbText.toDoubleOrNull() ?: 0.0) * 1024.0
                    onSavePlan(
                        simSlot,
                        carrier,
                        planName,
                        price,
                        cadence,
                        quotaMb,
                        days,
                        0,
                        rolloverMode,
                        capMb,
                        initRollMb,
                        if (enableFreeWindow) freeStartHour else -1,
                        if (enableFreeWindow) freeEndHour else -1,
                        supports5gUnlimited,
                        verificationMode,
                        bonusMb,
                        saveAsPreset,
                        elapsed
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_custom_plan_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivatePresetSheet(
    preset: IspPresetEntity,
    defaultSimSlot: Int,
    onDismiss: () -> Unit,
    onTweakPreset: ((IspPresetEntity) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onConfirmActivate: (
        simSlot: Int,
        daysElapsedAlready: Int,
        startingRolloverMb: Double,
        startingUsedTodayMb: Double?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var simSlot by remember { mutableIntStateOf(defaultSimSlot) }
    var daysElapsedText by remember { mutableStateOf("0") }
    var rolloverGbText by remember { mutableStateOf("0") }
    var alreadyUsedTodayGbText by remember { mutableStateOf("") }
    val carrier = Carrier.fromString(preset.carrier)
    val rolloverMode = RolloverMode.fromString(preset.rolloverMode)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CarrierLogo(carrier = carrier, size = 30.dp)
                    Text(
                        text = carrier.shortBadge,
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftIce
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DataFormatters.formatRupees(preset.priceInr),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SoftIce,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (preset.isCustomUserPreset && onDeletePreset != null) {
                        IconButton(
                            onClick = {
                                onDeletePreset(preset.id)
                                onDismiss()
                            }
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete preset", tint = DimSlate)
                        }
                    }
                }
            }

            Column {
                Text(text = preset.name, style = MaterialTheme.typography.titleLarge, color = SoftIce)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${DataFormatters.formatCompactDataMb(preset.quotaMb)} · ${preset.validityDays}d" +
                        if (preset.supports5gUnlimited) " · 5G" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel
                )
            }

            SegmentedPillBar(
                items = listOf(1 to "SIM 1", 2 to "SIM 2"),
                selected = simSlot,
                onSelect = { simSlot = it }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = daysElapsedText,
                    onValueChange = { daysElapsedText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Days Elapsed") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = alreadyUsedTodayGbText,
                    onValueChange = { alreadyUsedTodayGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("4G Used Today (GB)") },
                    placeholder = { Text("0 (optional)", color = DimSlate) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            if (rolloverMode != RolloverMode.NONE) {
                OutlinedTextField(
                    value = rolloverGbText,
                    onValueChange = { rolloverGbText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Rollover (GB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onTweakPreset != null) {
                    CrispGhostButton(
                        text = "Tweak",
                        icon = Icons.Filled.Edit,
                        onClick = {
                            onDismiss()
                            onTweakPreset(preset)
                        },
                        modifier = Modifier.weight(0.65f)
                    )
                }
                CrispPrimaryButton(
                    text = "Activate",
                    onClick = {
                        val elapsed = daysElapsedText.toIntOrNull() ?: 0
                        val rolloverMb = (rolloverGbText.toDoubleOrNull() ?: 0.0) * 1024.0
                        val usedTodayMb = alreadyUsedTodayGbText.toDoubleOrNull()?.let { it * 1024.0 }
                        onConfirmActivate(simSlot, elapsed, rolloverMb, usedTodayMb)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_activate_preset_button")
                )
            }
        }
    }
}
