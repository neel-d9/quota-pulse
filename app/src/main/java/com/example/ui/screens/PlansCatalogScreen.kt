package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.IspPresetEntity
import com.example.data.model.Carrier
import com.example.data.model.PresetCategory
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode
import com.example.domain.DataFormatters
import com.example.ui.components.CarrierLogo
import com.example.ui.components.CrispPrimaryButton
import com.example.ui.components.PrecisionHairline
import com.example.ui.components.SegmentedPillBar
import com.example.ui.theme.DimSlate
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InstrumentSansFamily
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.RecessedTrack
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftIce
import com.example.ui.theme.SolarAmber

@Composable
fun PlansCatalogScreen(
    presets: List<IspPresetEntity>,
    hasActivePlan: Boolean,
    onOpenCustomBuilder: (IspPresetEntity?) -> Unit,
    onSelectPresetToActivate: (IspPresetEntity) -> Unit,
    onAddBoosterDirectly: (IspPresetEntity) -> Unit,
    onDeleteCustomPreset: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCarrier by remember { mutableStateOf<Carrier?>(null) }
    var selectedCategory by remember { mutableStateOf<PresetCategory?>(null) }

    val filteredPresets = remember(presets, searchQuery, selectedCarrier, selectedCategory) {
        presets.filter { item ->
            val carrierMatches = selectedCarrier == null ||
                item.carrier.equals(selectedCarrier?.name, ignoreCase = true)
            val categoryMatches = selectedCategory == null ||
                item.category.equals(selectedCategory?.name, ignoreCase = true)
            val query = searchQuery.trim().lowercase()
            val textMatches = query.isEmpty() ||
                item.name.lowercase().contains(query) ||
                item.perksSummary.lowercase().contains(query) ||
                item.priceInr.toString().contains(query) ||
                item.carrier.lowercase().contains(query)
            carrierMatches && categoryMatches && textMatches
        }
    }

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
                    text = "Plans",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftIce
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SlateCard)
                        .border(0.75.dp, HairlineBorder, RoundedCornerShape(50))
                        .clickable { onOpenCustomBuilder(null) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("build_custom_plan_button"),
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
                        text = "Custom",
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = SoftIce
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search ₹349, 5G, rollover...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DimSlate
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "Search plans",
                        tint = MutedSteel,
                        modifier = Modifier.size(17.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = MutedSteel,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RecessedTrack,
                    unfocusedContainerColor = RecessedTrack,
                    focusedBorderColor = SlateElevated,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_search_input")
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        item {
            SegmentedPillBar(
                items = listOf(
                    null to "All",
                    Carrier.JIO to "Jio",
                    Carrier.AIRTEL to "Airtel",
                    Carrier.VI to "Vi",
                    Carrier.BSNL to "BSNL"
                ),
                selected = selectedCarrier,
                onSelect = { selectedCarrier = it }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val cats: List<Pair<PresetCategory?, String>> = listOf(null to "All") +
                    PresetCategory.entries.map { it to it.displayName }
                cats.forEach { (cat, label) ->
                    val active = selectedCategory == cat
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) SoftIce else MutedSteel,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) SlateElevated else Color.Transparent)
                            .border(
                                0.75.dp,
                                if (active) HairlineBorder else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            PrecisionHairline()
        }

        if (filteredPresets.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No matching plans", style = MaterialTheme.typography.titleMedium, color = MutedSteel)
                    Spacer(modifier = Modifier.height(16.dp))
                    CrispPrimaryButton(
                        text = "Build Custom Plan",
                        onClick = { onOpenCustomBuilder(null) }
                    )
                }
            }
        } else {
            items(filteredPresets, key = { it.id }) { preset ->
                val carrier = Carrier.fromString(preset.carrier)
                val category = PresetCategory.fromString(preset.category)
                val cadence = QuotaCadence.fromString(preset.cadenceType)
                val rollover = RolloverMode.fromString(preset.rolloverMode)
                val isBooster = category == PresetCategory.DATA_BOOSTER

                val specLine = buildString {
                    append(DataFormatters.formatCompactDataMb(preset.quotaMb))
                    if (cadence == QuotaCadence.DAILY_RESET) append("/d")
                    append(" · ${preset.validityDays}d")
                    if (preset.supports5gUnlimited) append(" · 5G")
                    if (rollover != RolloverMode.NONE) append(" · Rollover")
                    if (isBooster) append(" · Booster")
                }

                Column(modifier = Modifier.animateItem()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isBooster && hasActivePlan) {
                                    onAddBoosterDirectly(preset)
                                } else {
                                    onSelectPresetToActivate(preset)
                                }
                            }
                            .padding(vertical = 15.dp)
                            .testTag(if (isBooster) "add_booster_preset_${preset.id}" else "activate_preset_${preset.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(13.dp)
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
                                    text = specLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        isBooster -> SolarAmber.copy(alpha = 0.9f)
                                        preset.supports5gUnlimited -> EmeraldNeon.copy(alpha = 0.85f)
                                        else -> MutedSteel
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = DataFormatters.formatRupees(preset.priceInr),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = InstrumentSansFamily,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SoftIce
                        )
                    }
                    PrecisionHairline()
                }
            }
        }
    }
}
