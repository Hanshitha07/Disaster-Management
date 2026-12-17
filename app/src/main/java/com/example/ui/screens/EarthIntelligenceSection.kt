package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.location.OfflineMapData
import com.example.core.network.BandwidthTier
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraCoral
import com.example.core.theme.AstraCoralSoft
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraHighAmber
import com.example.core.theme.AstraHighAmberBg
import com.example.core.theme.AstraMediumBlue
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.core.theme.AstraNavyDark
import com.example.core.theme.AstraSlateLight
import com.example.data.model.Jurisdiction
import com.example.data.model.RescueTeam
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.model.SosReport
import com.example.data.remote.SatelliteAnalysisMode
import com.example.data.remote.SatellitePipelineResult
import com.example.ui.components.AstraInteractiveMap
import com.example.ui.components.MapBoundingBox
import com.example.ui.components.MapPin
import com.example.ui.components.MapPinCategory
import com.example.ui.components.PriorityBadge
import com.example.ui.viewmodel.RescueOpsViewModel
import com.example.ui.viewmodel.SatelliteUiState
import java.util.Locale

private val DISASTER_FOCUS_OPTIONS = listOf(
    "Flood extent assessment",
    "Cyclone impact mapping",
    "Landslide detection",
    "Wildfire burn area",
    "Waterlogging mapping",
    "Building damage indicators",
    "Road accessibility assessment"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EarthIntelligenceSection(
    satState: SatelliteUiState,
    sosList: List<SosReport>,
    jurisdictions: List<Jurisdiction>,
    savedAnalyses: List<SatelliteAnalysisRecord>,
    activeTeam: RescueTeam?,
    bandwidthTier: BandwidthTier,
    viewModel: RescueOpsViewModel
) {
    LaunchedEffect(Unit) {
        if (satState.result == null && !satState.loading) {
            viewModel.runSatelliteAnalysis()
        }
    }

    // Header Banner
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_satellite_earth_bg,
            contentDescription = "ASTRA Earth Intelligence orbital telemetry",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(AstraNavyDark.copy(alpha = 0.45f), AstraNavyDark.copy(alpha = 0.9f))
                    )
                )
                .padding(16.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column {
                Text(
                    text = "ASTRA OPTICAL + SAR INTELLIGENCE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Live Copernicus Data Space Ecosystem STAC v1 (Sentinel-2 Optical & Sentinel-1 SAR)",
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraSlateLight
                )
            }
        }
    }

    // AOI Configuration Card
    Surface(color = AstraCardWhite, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraBorder)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Area of Interest (AOI) & Observation Window", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)

            Text("Quick Regional Presets & Active SOS Fusion:", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OfflineMapData.jumpPresets.forEach { preset ->
                    OutlinedButton(onClick = { viewModel.runFusionForPreset(preset) }) {
                        Text(preset.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
                sosList.take(3).forEach { sos ->
                    OutlinedButton(onClick = { viewModel.runFusionForSos(sos) }) {
                        Text("Fuse SOS ${sos.id.take(6)} (${sos.disasterType})", style = MaterialTheme.typography.labelSmall)
                    }
                }
                jurisdictions.take(3).forEach { jur ->
                    OutlinedButton(onClick = { viewModel.setAoiFromJurisdiction(jur) }) {
                        Text("Jur: ${jur.name}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedTextField(
                value = satState.areaName,
                onValueChange = { viewModel.updateSatelliteInputs(areaName = it) },
                label = { Text("Area / Region Name") },
                modifier = Modifier.fillMaxWidth()
            )
            Text("Center Coordinates & Search Radius (auto-computes AOI box):", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = satState.centerLat,
                    onValueChange = { viewModel.updateCenterRadiusInputs(centerLat = it, applyToBounds = true) },
                    label = { Text("Center Lat") },
                    modifier = Modifier.weight(1f).testTag("sat_center_lat_input")
                )
                OutlinedTextField(
                    value = satState.centerLng,
                    onValueChange = { viewModel.updateCenterRadiusInputs(centerLng = it, applyToBounds = true) },
                    label = { Text("Center Lng") },
                    modifier = Modifier.weight(1f).testTag("sat_center_lng_input")
                )
                OutlinedTextField(
                    value = satState.radiusKm,
                    onValueChange = { viewModel.updateCenterRadiusInputs(radiusKm = it, applyToBounds = true) },
                    label = { Text("Radius km") },
                    modifier = Modifier.weight(0.8f).testTag("sat_radius_km_input")
                )
            }
            OutlinedButton(
                onClick = { viewModel.setAoiFromDeviceGps() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sat_use_gps_btn")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Center AOI on Current Device GPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = satState.minLat,
                    onValueChange = { viewModel.updateSatelliteInputs(minLat = it) },
                    label = { Text("Min Lat") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = satState.maxLat,
                    onValueChange = { viewModel.updateSatelliteInputs(maxLat = it) },
                    label = { Text("Max Lat") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = satState.minLng,
                    onValueChange = { viewModel.updateSatelliteInputs(minLng = it) },
                    label = { Text("Min Lng") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = satState.maxLng,
                    onValueChange = { viewModel.updateSatelliteInputs(maxLng = it) },
                    label = { Text("Max Lng") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = satState.startDate,
                    onValueChange = { viewModel.updateSatelliteInputs(startDate = it) },
                    label = { Text("Start (YYYY-MM-DD)") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = satState.endDate,
                    onValueChange = { viewModel.updateSatelliteInputs(endDate = it) },
                    label = { Text("End (YYYY-MM-DD)") },
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Satellite Analysis Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SatelliteAnalysisMode.entries.forEach { mode ->
                    FilterChip(
                        selected = satState.mode == mode,
                        onClick = { viewModel.updateSatelliteInputs(mode = mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Text("Disaster Assessment Focus", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DISASTER_FOCUS_OPTIONS.forEach { focus ->
                    FilterChip(
                        selected = satState.disasterFocus == focus,
                        onClick = { viewModel.updateSatelliteInputs(disasterFocus = focus) },
                        label = { Text(focus, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Button(
                onClick = { viewModel.runSatelliteAnalysis() },
                enabled = !satState.loading,
                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_copernicus_stac_button")
            ) {
                if (satState.loading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Default.SatelliteAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (satState.mode == SatelliteAnalysisMode.OPTICAL_SAR_FUSION) {
                            "Run Optical + SAR Fusion (Copernicus STAC)"
                        } else {
                            "Query Copernicus STAC & Evaluate"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!satState.error.isNullOrBlank()) {
                Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(8.dp)) {
                    Text(satState.error, color = AstraEmergencyRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }
        }
    }

    // Analysis Result Display
    val result = satState.result
    if (result != null) {
        val minLat = satState.minLat.toDoubleOrNull() ?: 0.0
        val maxLat = satState.maxLat.toDoubleOrNull() ?: 0.0
        val minLng = satState.minLng.toDoubleOrNull() ?: 0.0
        val maxLng = satState.maxLng.toDoubleOrNull() ?: 0.0

        val boxes = buildList {
            add(MapBoundingBox("AOI", minLat, maxLat, minLng, maxLng, AstraCoral, dashed = false))
            result.products.forEach { prod ->
                if (prod.bbox.size >= 4) {
                    val isOpt = prod.collection == "sentinel-2-l2a"
                    val isSar = prod.collection == "sentinel-1-grd"
                    if ((isOpt && satState.showOpticalLayer) || (isSar && satState.showSarLayer)) {
                        add(
                            MapBoundingBox(
                                label = prod.mission,
                                minLat = prod.bbox[1],
                                maxLat = prod.bbox[3],
                                minLng = prod.bbox[0],
                                maxLng = prod.bbox[2],
                                color = if (isOpt) AstraEmerald else AstraMediumBlue,
                                dashed = true
                            )
                        )
                    }
                }
            }
            if (satState.showFusionLayer && result.severity != "INSUFFICIENT_DATA") {
                add(MapBoundingBox("Fusion", minLat, maxLat, minLng, maxLng, AstraNavy, dashed = true))
            }
        }

        val sosPins = sosList.filter { it.status !in listOf("CLOSED", "CANCELLED") }.map {
            MapPin(it.id, it.disasterType, it.latitude, it.longitude, if (it.priority == "CRITICAL") MapPinCategory.SOS_CRITICAL else MapPinCategory.SOS_ACTIVE)
        }

        Surface(color = AstraCardWhite, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (result.mode == SatelliteAnalysisMode.OPTICAL_SAR_FUSION) "Optical + SAR Fusion Result" else "Evaluation Result",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    PriorityBadge(result.severity, result.confidenceScore.toLong())
                }
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)

                // Dual-Sensor Breakdown (Sentinel-2 Optical vs Sentinel-1 SAR vs Fusion)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = AstraEmeraldBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AstraEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Optical (Sentinel-2)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraEmerald)
                            Text("${result.opticalProducts.size} scenes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                            val minCloud = result.opticalProducts.mapNotNull { it.cloudCoverage }.minOrNull()
                            Text(
                                text = if (minCloud != null) "Best cloud: ${String.format(Locale.US, "%.1f", minCloud)}%" else "No S2 passes",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstraMutedText
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFFEAF2FF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AstraMediumBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("SAR (Sentinel-1)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraMediumBlue)
                            Text("${result.sarProducts.size} passes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                            val sarPol = result.sarProducts.firstOrNull()?.polarization?.ifBlank { "IW GRD" } ?: "No S1 passes"
                            Text(
                                text = sarPol,
                                style = MaterialTheme.typography.labelSmall,
                                color = AstraMutedText
                            )
                        }
                    }
                }

                // Interactive Optical <-> SAR Fusion Weighting Controls
                Surface(
                    color = AstraNavy.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AstraNavy.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = AstraNavy, modifier = Modifier.size(18.dp))
                                Text("Optical ↔ SAR AI Fusion Balance", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Auto Cloud", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                                Switch(
                                    checked = satState.autoCloudAdaptive,
                                    onCheckedChange = { viewModel.toggleAutoCloudAdaptive(it) }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Optical (Sentinel-2): ${satState.opticalWeightPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AstraEmerald
                            )
                            Text(
                                text = "SAR (Sentinel-1): ${100 - satState.opticalWeightPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AstraMediumBlue
                            )
                        }
                        Slider(
                            value = satState.opticalWeightPct.toFloat(),
                            onValueChange = { viewModel.setOpticalWeightPct(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = AstraNavy,
                                activeTrackColor = AstraEmerald,
                                inactiveTrackColor = AstraMediumBlue
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("optical_sar_fusion_slider")
                        )
                        Text(
                            text = if (satState.opticalWeightPct >= 60) {
                                "High-Optical weighting prioritizes true-color/NDWI clarity when sky cover is low."
                            } else if (satState.opticalWeightPct <= 35) {
                                "Cloud-penetrating SAR-heavy weighting uses C-band radar to map flood & debris under dense monsoon clouds."
                            } else {
                                "Balanced 50/50 Optical + SAR fusion blends multispectral water indices with all-weather radar backscatter."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraCharcoal
                        )
                        DualSensorSwathCanvas(result = result, opticalWeightPct = satState.opticalWeightPct)
                        if (result.fusionSummary.isNotBlank()) {
                            Text(result.fusionSummary, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                        }
                        Button(
                            onClick = { viewModel.generateAiOpticalSarBrief(sosList) },
                            enabled = !satState.aiFusionLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = AstraCoral),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_ai_fusion_brief_btn")
                        ) {
                            if (satState.aiFusionLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate Gemini Optical + SAR AI Fusion Brief", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!satState.aiFusionBrief.isNullOrBlank()) {
                            Surface(
                                color = AstraCardWhite,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AstraCoral.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Gemini AI Optical+SAR Operational Brief", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                                    Text(satState.aiFusionBrief, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                                }
                            }
                        }
                    }
                }

                if (result.cloudWarning != null) {
                    Surface(color = AstraHighAmberBg, shape = RoundedCornerShape(8.dp)) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudQueue, contentDescription = null, tint = AstraHighAmber, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(result.cloudWarning, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                        }
                    }
                }
                if (result.temporalWarning != null) {
                    Surface(color = AstraCoralSoft, shape = RoundedCornerShape(8.dp)) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AstraNavyDark, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(result.temporalWarning, style = MaterialTheme.typography.bodySmall, color = AstraNavyDark)
                        }
                    }
                }

                // Layer visibility toggles
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = satState.showOpticalLayer, onCheckedChange = { viewModel.toggleSatelliteLayer(optical = it) })
                        Text("Optical Layer", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = satState.showSarLayer, onCheckedChange = { viewModel.toggleSatelliteLayer(sar = it) })
                        Text("SAR Layer", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = satState.showFusionLayer, onCheckedChange = { viewModel.toggleSatelliteLayer(fusion = it) })
                        Text("Fusion Extent", style = MaterialTheme.typography.labelSmall)
                    }
                }

                AstraInteractiveMap(
                    pins = sosPins,
                    boundingBoxes = boxes,
                    bandwidthTier = bandwidthTier,
                    heightDp = 240
                )

                Text(
                    text = "Affected AOI Coverage: ${String.format(Locale.US, "%.2f", result.affectedAreaSqKm)} sq.km | Temporal Delta: ${String.format(Locale.US, "%.1f", result.timeDifferenceHours)} hrs",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AstraNavy
                )
                Text("Methodology: ${result.methodology}", style = MaterialTheme.typography.bodySmall, color = AstraMutedText)
                Surface(color = AstraHighAmberBg.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp)) {
                    Text("Limitations & Transparency: ${result.limitations}", style = MaterialTheme.typography.bodySmall, color = AstraCharcoal, modifier = Modifier.padding(10.dp))
                }

                Text("12-Step Processing Log:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
                result.workflowSteps.forEach { step ->
                    Text(step, style = MaterialTheme.typography.labelSmall, color = AstraCharcoal)
                }

                if (result.products.isNotEmpty()) {
                    HorizontalDivider(color = AstraBorder)
                    Text(
                        text = "Real Copernicus Products (Optical: ${result.opticalProducts.size} | SAR: ${result.sarProducts.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    val displayProducts = buildList {
                        addAll(result.opticalProducts.take(4))
                        addAll(result.sarProducts.take(4))
                    }.ifEmpty { result.products.take(6) }
                    displayProducts.forEach { prod ->
                        val isSar = prod.collection == "sentinel-1-grd"
                        Surface(
                            color = if (isSar) Color(0xFFF0F5FF) else Color(0xFFF4FBF7),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isSar) AstraMediumBlue.copy(alpha = 0.35f) else AstraEmerald.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = if (isSar) "SAR • ${prod.mission}" else "OPTICAL • ${prod.mission}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSar) AstraMediumBlue else AstraEmerald
                                    )
                                    Text(
                                        text = prod.acquisitionDateTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstraMutedText
                                    )
                                }
                                Text(prod.id, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                                Text(
                                    text = "${prod.processingLevel} • ${prod.spatialResolution} • Orbit: ${prod.orbitState} • Pol: ${prod.polarization}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstraMutedText
                                )
                                if (prod.cloudCoverage != null) {
                                    Text("Cloud Cover: ${String.format(Locale.US, "%.1f", prod.cloudCoverage)}%", style = MaterialTheme.typography.labelSmall)
                                }
                                if (prod.isDatedAlternative) {
                                    Text("Dated reference observation (fallback window)", style = MaterialTheme.typography.labelSmall, color = AstraHighAmber)
                                }
                                if (bandwidthTier != BandwidthTier.OFFLINE && !prod.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = prod.thumbnailUrl,
                                        contentDescription = "Copernicus quicklook preview for ${prod.id}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(120.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { viewModel.saveSatelliteAnalysis(activeTeam) },
                    colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_satellite_analysis_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Analysis Record to Firestore", fontWeight = FontWeight.Bold)
                }
                if (!satState.savedNotice.isNullOrBlank()) {
                    Text(satState.savedNotice, style = MaterialTheme.typography.bodySmall, color = AstraEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Saved Satellite Analyses History + Manual Override
    if (savedAnalyses.isNotEmpty()) {
        Text("Saved Earth Intelligence Records (${savedAnalyses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
        savedAnalyses.forEach { rec ->
            var overrideReason by remember(rec.id) { mutableStateOf("") }
            var selectedSev by remember(rec.id) { mutableStateOf(rec.overrideSeverity.ifBlank { "HIGH" }) }
            Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(rec.areaName, fontWeight = FontWeight.Bold, color = AstraNavy)
                        PriorityBadge(rec.overrideSeverity.ifBlank { rec.severity }, rec.confidenceScore.toLong())
                    }
                    Text("${rec.analysisMode} • ${rec.startDate} to ${rec.endDate}", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                    Text("Sources: ${rec.sourceProductIds.joinToString(", ").ifBlank { "None" }}", style = MaterialTheme.typography.labelSmall)
                    if (rec.overrideReason.isNotBlank()) {
                        Text("Override (${rec.overrideSeverity}): ${rec.overrideReason}", style = MaterialTheme.typography.bodySmall, color = AstraEmerald)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LOW", "MODERATE", "HIGH", "CRITICAL").forEach { sev ->
                            FilterChip(selected = selectedSev == sev, onClick = { selectedSev = sev }, label = { Text(sev, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(
                        value = overrideReason,
                        onValueChange = { overrideReason = it },
                        label = { Text("Severity Override Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { viewModel.overrideSatelliteSeverity(rec.id, selectedSev, overrideReason) }) {
                        Text("Save Severity Override")
                    }
                }
            }
        }
    }
}

@Composable
private fun DualSensorSwathCanvas(result: SatellitePipelineResult, opticalWeightPct: Int) {
    val optCount = result.opticalProducts.size
    val sarCount = result.sarProducts.size
    val minCloud = result.opticalProducts.mapNotNull { it.cloudCoverage }.minOrNull()
    val confidenceFraction = (result.confidenceScore / 100.0).toFloat().coerceIn(0.15f, 1f)
    val optFactor = (opticalWeightPct / 100f).coerceIn(0.05f, 0.95f)
    val sarFactor = (1f - optFactor).coerceIn(0.05f, 0.95f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("OPTICAL ($opticalWeightPct%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraEmerald)
            Text("SAR (${100 - opticalWeightPct}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraMediumBlue)
            Text("FUSED AOI (${result.confidenceScore.toInt()}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0E1B2B))
        ) {
            val panelGap = 8.dp.toPx()
            val panelW = (size.width - panelGap * 2f) / 3f
            val panelH = size.height

            // Panel 1: Optical S2 Swath
            drawRoundRect(
                color = Color(0xFF143129),
                topLeft = Offset(0f, 0f),
                size = Size(panelW, panelH),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            drawRect(
                color = AstraEmerald.copy(alpha = (if (optCount > 0) 0.75f else 0.35f) * optFactor + 0.1f),
                topLeft = Offset(panelW * 0.14f, panelH * 0.16f),
                size = Size(panelW * 0.72f, panelH * 0.68f)
            )
            val cloudAlpha = ((minCloud ?: 20.0) / 100.0).toFloat().coerceIn(0.05f, 0.7f)
            drawCircle(
                color = Color.White.copy(alpha = cloudAlpha),
                radius = panelW * 0.18f,
                center = Offset(panelW * 0.62f, panelH * 0.36f)
            )

            // Panel 2: SAR S1 Radar Swath
            val p2X = panelW + panelGap
            drawRoundRect(
                color = Color(0xFF112642),
                topLeft = Offset(p2X, 0f),
                size = Size(panelW, panelH),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            val scanColor = AstraMediumBlue.copy(alpha = (if (sarCount > 0) 0.85f else 0.4f) * sarFactor + 0.15f)
            for (i in 1..6) {
                val y = panelH * (i / 7f)
                drawLine(
                    color = scanColor,
                    start = Offset(p2X + panelW * 0.12f, y),
                    end = Offset(p2X + panelW * 0.88f, y - 6f),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Panel 3: Fused Optical + SAR AOI Composite scaled by slider weights
            val p3X = (panelW + panelGap) * 2f
            drawRoundRect(
                color = Color(0xFF1A2538),
                topLeft = Offset(p3X, 0f),
                size = Size(panelW, panelH),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            drawRect(
                color = AstraEmerald.copy(alpha = (0.75f * optFactor * confidenceFraction).coerceIn(0.08f, 0.85f)),
                topLeft = Offset(p3X + panelW * 0.15f, panelH * 0.18f),
                size = Size(panelW * 0.70f, panelH * 0.64f)
            )
            drawRect(
                color = AstraMediumBlue.copy(alpha = (0.75f * sarFactor * confidenceFraction).coerceIn(0.08f, 0.85f)),
                topLeft = Offset(p3X + panelW * 0.22f, panelH * 0.26f),
                size = Size(panelW * 0.56f, panelH * 0.48f)
            )
            drawRect(
                color = AstraCoral,
                topLeft = Offset(p3X + panelW * 0.15f, panelH * 0.18f),
                size = Size(panelW * 0.70f, panelH * 0.64f),
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            )
        }
    }
}
