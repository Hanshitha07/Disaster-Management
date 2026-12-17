package com.example.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AstraStrings
import com.example.core.network.BandwidthTier
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraHighAmber
import com.example.core.theme.AstraHighAmberBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.data.model.RescueResource
import com.example.data.model.RescueTeam
import com.example.data.model.SosReport
import com.example.ui.components.AstraInteractiveMap
import com.example.ui.components.MapPin
import com.example.ui.components.MapPinCategory
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SosTimelineStepper
import com.example.ui.components.StatusPill
import com.example.ui.components.VoiceAudioPlayerBar
import com.example.ui.viewmodel.RescueOpsViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RescueSosDetailDialog(
    sos: SosReport,
    strings: AstraStrings,
    activeTeam: RescueTeam?,
    allTeams: List<RescueTeam> = emptyList(),
    isAdmin: Boolean = false,
    availableResources: List<RescueResource>,
    aiLoading: Boolean,
    preferredLangCode: String,
    bandwidthTier: BandwidthTier = BandwidthTier.HIGH_BANDWIDTH,
    viewModel: RescueOpsViewModel,
    onOpenChat: () -> Unit,
    onRunOpticalSarFusion: () -> Unit,
    onOpenAdminPortal: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var personnel by remember(sos.id) { mutableStateOf("") }
    var vehicle by remember(sos.id) { mutableStateOf("") }
    var category by remember(sos.id) { mutableStateOf(sos.assistanceTypes.firstOrNull() ?: "Rescue / evacuation") }
    var dispatchNotes by remember(sos.id) { mutableStateOf("") }
    var selectedResIds by remember(sos.id) { mutableStateOf(setOf<String>()) }
    var dispatchCheckbox by remember(sos.id) { mutableStateOf(false) }

    var assistanceProvided by remember(sos.id) { mutableStateOf(sos.assistanceProvided) }
    var resourcesConsumed by remember(sos.id) { mutableStateOf(sos.resourcesConsumed) }
    var remainingNeeds by remember(sos.id) { mutableStateOf(sos.remainingNeeds) }
    var completedCheckbox by remember(sos.id) { mutableStateOf(false) }
    var closureOverrideReason by remember(sos.id) { mutableStateOf("") }

    var overridePriority by remember(sos.id) { mutableStateOf(sos.priority) }
    var overridePriorityReason by remember(sos.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AstraCardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${sos.disasterType} • ${sos.id.take(8)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PriorityBadge(sos.priority, sos.priorityScore)
                        StatusPill(sos.status, strings)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close SOS detail")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SosTimelineStepper(sos.status, strings)

                Surface(color = Color(0xFFF6F8FA), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Citizen: ${sos.citizenName.ifBlank { "Unnamed" }} • Phone: ${sos.contactPhone.ifBlank { "N/A" }}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text("People: ${sos.peopleCount} | Injured: ${sos.injuredPresent} (${sos.injuredCount})", style = MaterialTheme.typography.bodySmall)
                        Text("Needs: ${sos.assistanceTypes.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                        if (sos.vulnerableGroups.isNotEmpty()) {
                            Text("Vulnerable: ${sos.vulnerableGroups.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = AstraEmergencyRed)
                        }
                        if (sos.urgentInjuryNotes.isNotBlank()) Text("Injury Notes: ${sos.urgentInjuryNotes}", style = MaterialTheme.typography.bodySmall, color = AstraEmergencyRed)
                        if (sos.additionalNotes.isNotBlank()) Text("Notes: ${sos.additionalNotes}", style = MaterialTheme.typography.bodySmall)
                        if (sos.voiceTranscript.isNotBlank()) Text("Voice Transcript: ${sos.voiceTranscript}", style = MaterialTheme.typography.bodySmall)
                        if (sos.photoSummary.isNotBlank()) Text("Photo Assessment: ${sos.photoSummary}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "GPS: ${String.format(Locale.US, "%.5f, %.5f", sos.latitude, sos.longitude)} (±${sos.gpsAccuracy.toInt()}m) • ${sos.nearbyAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraNavy
                        )
                        Text("Priority Basis: ${sos.priorityReason} [${sos.priorityConfidence}]", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                    }
                }

                if (sos.voiceAudioBase64.isNotBlank()) {
                    VoiceAudioPlayerBar(
                        playbackKey = "rescue_sos_${sos.id}",
                        base64Audio = sos.voiceAudioBase64,
                        durationSec = sos.voiceDurationSec,
                        title = "Citizen Voice Message",
                        transcript = sos.voiceTranscript,
                        transcribing = aiLoading,
                        onTranscribeClick = if (sos.voiceTranscript.isBlank()) {
                            { viewModel.transcribeCitizenSosVoice(sos, preferredLangCode) }
                        } else null,
                        onError = { viewModel.reportFeedback(it) }
                    )
                }

                if (sos.latitude != 0.0 || sos.longitude != 0.0) {
                    val dialogPins = buildList {
                        add(
                            MapPin(
                                id = sos.id,
                                label = sos.citizenName.ifBlank { sos.disasterType },
                                lat = sos.latitude,
                                lng = sos.longitude,
                                category = if (sos.priority == "CRITICAL") MapPinCategory.SOS_CRITICAL else MapPinCategory.SOS_ACTIVE
                            )
                        )
                        if (activeTeam != null && activeTeam.sharingLocation && (activeTeam.teamLat != 0.0 || activeTeam.teamLng != 0.0)) {
                            add(
                                MapPin(
                                    id = activeTeam.id,
                                    label = activeTeam.teamName,
                                    lat = activeTeam.teamLat,
                                    lng = activeTeam.teamLng,
                                    category = MapPinCategory.RESCUE_TEAM
                                )
                            )
                        }
                    }
                    AstraInteractiveMap(
                        pins = dialogPins,
                        routeStart = activeTeam?.takeIf { it.sharingLocation && (it.teamLat != 0.0 || it.teamLng != 0.0) }?.let { it.teamLat to it.teamLng },
                        routeEnd = sos.latitude to sos.longitude,
                        bandwidthTier = bandwidthTier,
                        heightDp = 180,
                        titleOverride = "Citizen Kept SOS Location",
                        selectedPinId = sos.id
                    )
                }

                // Directions & Chat
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val uri = "geo:${sos.latitude},${sos.longitude}?q=${sos.latitude},${sos.longitude}(SOS)".toUri()
                            if (runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.isFailure) {
                                viewModel.reportFeedback("No maps app installed on this device.")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Navigate", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onOpenChat, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Case Chat", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // 1-Tap Optical + SAR Fusion for this SOS location
                Button(
                    onClick = onRunOpticalSarFusion,
                    colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("run_sos_optical_sar_fusion_btn")
                ) {
                    Icon(Icons.Default.SatelliteAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Optical + SAR Fusion for SOS Area", fontWeight = FontWeight.SemiBold)
                }

                // Gemini Tactical Summary
                OutlinedButton(
                    onClick = { viewModel.generateGeminiSummaryForSos(sos, preferredLangCode) },
                    enabled = !aiLoading,
                    modifier = Modifier.fillMaxWidth().testTag("gemini_summarize_sos_btn")
                ) {
                    if (aiLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Gemini Tactical Brief")
                    }
                }
                if (sos.aiSummary.isNotBlank()) {
                    Surface(color = AstraEmeraldBg, shape = RoundedCornerShape(8.dp)) {
                        Text(sos.aiSummary, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal, modifier = Modifier.padding(8.dp))
                    }
                }

                HorizontalDivider(color = AstraBorder)

                // Prominent Rescue Team Assignment Card (Admin or Responder Claim)
                if (sos.status !in listOf("CLOSED", "CANCELLED")) {
                    val approvedTeams = allTeams.filter { it.approvalStatus == "APPROVED" }
                    val isUnassigned = sos.assignedTeamId.isBlank() || sos.assignedTeamId == "UNASSIGNED"
                    Surface(
                        color = if (isUnassigned) AstraHighAmberBg else AstraEmeraldBg.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isUnassigned) AstraHighAmber else AstraEmerald.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Assign Rescue Team",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AstraNavy
                            )
                            Text(
                                text = if (isUnassigned) {
                                    "Current Team: UNASSIGNED — Assign a rescue team below."
                                } else {
                                    "Assigned Team: ${sos.assignedTeamName.ifBlank { sos.assignedTeamId }}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AstraCharcoal
                            )
                            if (isAdmin) {
                                if (approvedTeams.isEmpty()) {
                                    Text(
                                        text = "No approved rescue teams yet. Open Admin Portal to approve a team or create a jurisdiction.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstraMutedText
                                    )
                                    if (onOpenAdminPortal != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onDismiss()
                                                onOpenAdminPortal()
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("dialog_open_admin_assign_btn")
                                        ) {
                                            Text("Open Admin Team Governance", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                } else {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        approvedTeams.forEach { team ->
                                            val isCurrent = sos.assignedTeamId == team.id
                                            Button(
                                                onClick = {
                                                    viewModel.adminAssignSosToTeam(
                                                        sosId = sos.id,
                                                        team = team,
                                                        reason = "Assigned via SOS Tactical Detail",
                                                        currentStatus = sos.status
                                                    )
                                                },
                                                enabled = !isCurrent,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isCurrent) AstraEmerald else AstraNavy
                                                ),
                                                modifier = Modifier.testTag("dialog_assign_team_${team.id}")
                                            ) {
                                                Text(
                                                    text = if (isCurrent) "Assigned: ${team.teamName}" else "Assign ${team.teamName}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (activeTeam != null && isUnassigned) {
                                Button(
                                    onClick = {
                                        viewModel.adminAssignSosToTeam(
                                            sosId = sos.id,
                                            team = activeTeam,
                                            reason = "Claimed by ${activeTeam.teamName}",
                                            currentStatus = sos.status
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                                    modifier = Modifier.fillMaxWidth().testTag("claim_unassigned_sos_btn")
                                ) {
                                    Text("Assign to My Team (${activeTeam.teamName})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Stage Workflow Controls
                if (sos.status in listOf("SUBMITTED", "RECEIVED", "TEAM_ASSIGNED")) {
                    Button(
                        onClick = { viewModel.acceptSos(sos, activeTeam) },
                        colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                        modifier = Modifier.fillMaxWidth().testTag("accept_sos_btn")
                    ) {
                        Text("ACCEPT & ACKNOWLEDGE SOS", fontWeight = FontWeight.Bold)
                    }
                }

                if (sos.status !in listOf("RESOLVED", "CLOSED", "CANCELLED")) {
                    val alreadyDispatched = sos.status in listOf("DISPATCHED", "EN_ROUTE", "ARRIVED", "ASSISTANCE_IN_PROGRESS")
                    Text(
                        text = if (alreadyDispatched) "Update Dispatch / Personnel & Vehicle" else "Assign & Dispatch Rescue Team (Personnel & Vehicle)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    OutlinedTextField(value = personnel, onValueChange = { personnel = it }, label = { Text("Assigned Personnel / Unit Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vehicle, onValueChange = { vehicle = it }, label = { Text("Vehicle / Boat / Ambulance") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Assistance Category") }, modifier = Modifier.fillMaxWidth())
                    if (availableResources.isNotEmpty()) {
                        Text("Attach Resources:", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableResources.filter { it.availableQuantity > 0 }.take(6).forEach { res ->
                                FilterChip(
                                    selected = res.id in selectedResIds,
                                    onClick = {
                                        selectedResIds = if (res.id in selectedResIds) selectedResIds - res.id else selectedResIds + res.id
                                    },
                                    label = { Text("${res.label} (${res.availableQuantity})", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = dispatchNotes, onValueChange = { dispatchNotes = it }, label = { Text("Dispatch Notes") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = dispatchCheckbox, onCheckedChange = { dispatchCheckbox = it }, modifier = Modifier.testTag("confirm_dispatch_checkbox"))
                        Text("Confirm: Rescue team dispatched", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            if (personnel.isNotBlank()) {
                                viewModel.dispatchSos(
                                    sos = sos,
                                    teamId = activeTeam?.id ?: sos.assignedTeamId,
                                    personnel = personnel,
                                    vehicle = vehicle,
                                    category = category,
                                    selectedResourceIds = selectedResIds.toList(),
                                    dispatchedConfirmed = dispatchCheckbox,
                                    notes = dispatchNotes
                                )
                            }
                        },
                        enabled = dispatchCheckbox && personnel.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald),
                        modifier = Modifier.fillMaxWidth().testTag("dispatch_sos_btn")
                    ) {
                        Text(if (alreadyDispatched) "UPDATE DISPATCH UNIT" else "DISPATCH RESCUE TEAM", fontWeight = FontWeight.Bold)
                    }
                }

                if (sos.status in listOf("DISPATCHED", "EN_ROUTE", "ARRIVED")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (sos.status == "DISPATCHED") {
                            Button(onClick = { viewModel.advanceStage(sos, "EN_ROUTE") }, modifier = Modifier.weight(1f)) {
                                Text("En Route", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (sos.status in listOf("DISPATCHED", "EN_ROUTE")) {
                            Button(onClick = { viewModel.advanceStage(sos, "ARRIVED") }, modifier = Modifier.weight(1f)) {
                                Text("Arrived", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (sos.status == "ARRIVED") {
                            Button(onClick = { viewModel.advanceStage(sos, "ASSISTANCE_IN_PROGRESS") }, modifier = Modifier.weight(1f)) {
                                Text("Assisting", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (sos.status !in listOf("CLOSED", "CANCELLED")) {
                    HorizontalDivider(color = AstraBorder)
                    Text("Completion & Closure Verification", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = AstraNavy)
                    OutlinedTextField(value = assistanceProvided, onValueChange = { assistanceProvided = it }, label = { Text("Assistance Provided Summary") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = resourcesConsumed, onValueChange = { resourcesConsumed = it }, label = { Text("Resources Consumed") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = remainingNeeds, onValueChange = { remainingNeeds = it }, label = { Text("Remaining Needs (if any)") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = completedCheckbox, onCheckedChange = { completedCheckbox = it }, modifier = Modifier.testTag("confirm_completed_checkbox"))
                        Text("Confirm: Assistance completed and location cleared", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (!sos.dispatchedConfirmed || !completedCheckbox) {
                        OutlinedTextField(
                            value = closureOverrideReason,
                            onValueChange = { closureOverrideReason = it },
                            label = { Text("Override Reason (required if dispatch/completion unchecked)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.completeAndCloseSos(sos, "RESOLVED", completedCheckbox, assistanceProvided, resourcesConsumed, remainingNeeds, closureOverrideReason)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Mark Resolved") }
                        Button(
                            onClick = {
                                viewModel.completeAndCloseSos(sos, "CLOSED", completedCheckbox, assistanceProvided, resourcesConsumed, remainingNeeds, closureOverrideReason)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                            modifier = Modifier.weight(1f).testTag("close_sos_btn")
                        ) { Text("Close Case") }
                    }
                }

                // Priority Override
                HorizontalDivider(color = AstraBorder)
                Text("Manual Priority Override (Logged)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CRITICAL" to 95L, "HIGH" to 70L, "MEDIUM" to 45L, "LOW" to 20L).forEach { (lvl, _) ->
                        FilterChip(selected = overridePriority == lvl, onClick = { overridePriority = lvl }, label = { Text(lvl, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = overridePriorityReason, onValueChange = { overridePriorityReason = it }, label = { Text("Override Reason") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        val score = when (overridePriority) {
                            "CRITICAL" -> 95L; "HIGH" -> 70L; "MEDIUM" -> 45L; else -> 20L
                        }
                        viewModel.overridePriority(sos.id, overridePriority, score, overridePriorityReason)
                    }
                ) { Text("Apply Priority Override") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
