package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AstraStrings
import com.example.core.location.OfflineMapData
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraHighAmber
import com.example.core.theme.AstraHighAmberBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.core.theme.AstraOffWhite
import com.example.ui.components.AstraTopBar
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.AstraSessionState
import com.example.ui.viewmodel.RescueOpsViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPortalScreen(
    session: AstraSessionState,
    strings: AstraStrings,
    viewModel: RescueOpsViewModel,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSwitchPortal: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val allTeams by viewModel.allTeamsForAdmin.collectAsStateWithLifecycle()
    val sosReports by viewModel.sosReports.collectAsStateWithLifecycle()
    val jurisdictions by viewModel.activeJurisdictions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = AstraOffWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AstraTopBar(
                portalLabel = "GOVERNMENT AUTHORITY",
                language = session.language,
                strings = strings,
                bandwidthTier = session.networkStatus.tier,
                dataSaver = session.dataSaver,
                isSignedIn = session.uid != null,
                showHomeSwitch = true,
                onLanguageSelected = onLanguageSelected,
                onToggleDataSaver = onToggleDataSaver,
                onSwitchPortal = onSwitchPortal,
                onSignOut = onSignOutClick
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!session.isAdmin) {
                    Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraEmergencyRed)) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Government Authority Access Restricted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraEmergencyRed)
                            Text("Only verified Government Authority / Admin accounts can approve rescue agencies, assign teams to SOS alerts, or modify jurisdictions.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onSwitchPortal) { Text("Back to Home") }
                        }
                    }
                    return@Column
                }

                val approvedTeams = allTeams.filter { it.approvalStatus == "APPROVED" }
                val activeSos = sosReports.filter { it.status !in listOf("CLOSED", "CANCELLED") }
                val unassignedSos = activeSos.filter { it.assignedTeamId.isBlank() || it.assignedTeamId == "UNASSIGNED" }
                var showOnlyUnassigned by remember { mutableStateOf(false) }
                val sosForAssignment = if (showOnlyUnassigned) unassignedSos else activeSos

                // Always-visible Assign Rescue Team to SOS Reports Card
                Surface(
                    color = if (unassignedSos.isNotEmpty()) AstraEmergencyRedBg else AstraCardWhite,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, if (unassignedSos.isNotEmpty()) AstraEmergencyRed else AstraNavy)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (unassignedSos.isNotEmpty()) AstraEmergencyRed else AstraNavy
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Assign Rescue Team to SOS Reports",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unassignedSos.isNotEmpty()) AstraEmergencyRed else AstraNavy
                                )
                                Text(
                                    text = "Unassigned: ${unassignedSos.size} • Total Active SOS: ${activeSos.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstraMutedText
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !showOnlyUnassigned,
                                onClick = { showOnlyUnassigned = false },
                                label = { Text("All Active (${activeSos.size})", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showOnlyUnassigned,
                                onClick = { showOnlyUnassigned = true },
                                label = { Text("Unassigned (${unassignedSos.size})", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        if (sosForAssignment.isEmpty()) {
                            Text(
                                text = if (activeSos.isEmpty()) {
                                    "No active SOS reports yet. Once a citizen sends an SOS, you can assign or reassign any approved rescue team here."
                                } else {
                                    "No unassigned SOS alerts — tap 'All Active' above to reassign teams."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraMutedText
                            )
                        } else {
                            sosForAssignment.forEach { sos ->
                                val isUnassigned = sos.assignedTeamId.isBlank() || sos.assignedTeamId == "UNASSIGNED"
                                Surface(
                                    color = AstraCardWhite,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isUnassigned) AstraHighAmber else AstraBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${sos.disasterType} • ${sos.peopleCount} people", fontWeight = FontWeight.Bold, color = AstraNavy)
                                            PriorityBadge(sos.priority, sos.priorityScore)
                                        }
                                        Text(
                                            text = "Current Team: ${if (isUnassigned) "UNASSIGNED" else sos.assignedTeamName.ifBlank { sos.assignedTeamId }} • ${sos.nearbyAddress.ifBlank { String.format(Locale.US, "%.4f, %.4f", sos.latitude, sos.longitude) }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isUnassigned) AstraEmergencyRed else AstraCharcoal
                                        )
                                        if (approvedTeams.isEmpty()) {
                                            Text("Approve a rescue team below to assign.", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                                        } else {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                approvedTeams.take(6).forEach { team ->
                                                    val isCurrent = sos.assignedTeamId == team.id
                                                    Button(
                                                        onClick = {
                                                            viewModel.adminAssignSosToTeam(
                                                                sosId = sos.id,
                                                                team = team,
                                                                reason = "Admin dispatch assignment",
                                                                currentStatus = sos.status
                                                            )
                                                        },
                                                        enabled = !isCurrent,
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = if (isCurrent) AstraEmerald else AstraNavy
                                                        ),
                                                        modifier = Modifier.testTag("admin_assign_${sos.id}_${team.id}")
                                                    ) {
                                                        Text(
                                                            text = if (isCurrent) "Assigned: ${team.teamName}" else "Assign ${team.teamName}",
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Rescue Team Approvals
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AstraNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rescue Team Approvals (${allTeams.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
                }

                if (allTeams.isEmpty()) {
                    Text("No rescue team registration requests found.", style = MaterialTheme.typography.bodySmall, color = AstraMutedText)
                }
                allTeams.forEach { team ->
                    Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(team.teamName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                                StatusPill(team.approvalStatus, strings)
                            }
                            Text("Coverage: ${team.jurisdictionName} • Phone: ${team.contactPhone} • Email: ${team.contactEmail}", style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (team.approvalStatus != "APPROVED") {
                                    Button(
                                        onClick = { viewModel.adminUpdateTeamApproval(team, "APPROVED") },
                                        colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald),
                                        modifier = Modifier.testTag("approve_team_${team.id}")
                                    ) { Text("Approve") }
                                }
                                if (team.approvalStatus != "REJECTED") {
                                    OutlinedButton(
                                        onClick = { viewModel.adminUpdateTeamApproval(team, "REJECTED") },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AstraEmergencyRed)
                                    ) { Text("Reject") }
                                }
                            }
                        }
                    }
                }

                // Jurisdiction Bounding Box Creator
                var jurName by remember { mutableStateOf("") }
                var jurType by remember { mutableStateOf("DISTRICT") }
                var minLat by remember { mutableStateOf("16.30") }
                var maxLat by remember { mutableStateOf("16.80") }
                var minLng by remember { mutableStateOf("80.40") }
                var maxLng by remember { mutableStateOf("80.90") }
                var ackTimeout by remember { mutableStateOf("10") }
                var selectedTeamId by remember { mutableStateOf("") }

                Surface(color = AstraCardWhite, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Create / Assign Jurisdiction Coverage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
                        Text("Quick Regional Presets (Guindy 20km / Guntur–Vijayawada–Amaravati):", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OfflineMapData.jumpPresets.forEach { preset ->
                                OutlinedButton(
                                    onClick = {
                                        jurName = preset.label
                                        jurType = if (preset.id == "corridor" || preset.id == "guindy_chennai") "DISTRICT" else "TOWN"
                                        minLat = String.format(Locale.US, "%.4f", preset.minLat)
                                        maxLat = String.format(Locale.US, "%.4f", preset.maxLat)
                                        minLng = String.format(Locale.US, "%.4f", preset.minLng)
                                        maxLng = String.format(Locale.US, "%.4f", preset.maxLng)
                                    }
                                ) {
                                    Text(preset.label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        OutlinedTextField(value = jurName, onValueChange = { jurName = it }, label = { Text("Jurisdiction Name (Village / Ward / District) *") }, modifier = Modifier.fillMaxWidth())
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("VILLAGE", "WARD", "TOWN", "DISTRICT").forEach { t ->
                                FilterChip(selected = jurType == t, onClick = { jurType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minLat, onValueChange = { minLat = it }, label = { Text("Min Lat") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = maxLat, onValueChange = { maxLat = it }, label = { Text("Max Lat") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minLng, onValueChange = { minLng = it }, label = { Text("Min Lng") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = maxLng, onValueChange = { maxLng = it }, label = { Text("Max Lng") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = ackTimeout, onValueChange = { ackTimeout = it }, label = { Text("Escalation Ack Timeout (minutes)") }, modifier = Modifier.fillMaxWidth())

                        if (approvedTeams.isNotEmpty()) {
                            Text("Assign Approved Rescue Team:", style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                approvedTeams.forEach { t ->
                                    FilterChip(
                                        selected = selectedTeamId == t.id,
                                        onClick = { selectedTeamId = t.id },
                                        label = { Text(t.teamName, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val minLa = minLat.toDoubleOrNull()
                                val maxLa = maxLat.toDoubleOrNull()
                                val minLn = minLng.toDoubleOrNull()
                                val maxLn = maxLng.toDoubleOrNull()
                                val timeout = ackTimeout.toLongOrNull()
                                when {
                                    jurName.trim().length < 2 ->
                                        viewModel.reportFeedback("Enter a jurisdiction name (min 2 chars).")
                                    minLa == null || maxLa == null || minLn == null || maxLn == null ||
                                        minLa >= maxLa || minLn >= maxLn ->
                                        viewModel.reportFeedback("Enter valid bounding coordinates (min < max).")
                                    timeout == null || timeout < 1L ->
                                        viewModel.reportFeedback("Enter a valid positive escalation timeout in minutes.")
                                    else -> {
                                        val chosenTeam = approvedTeams.firstOrNull { it.id == selectedTeamId } ?: approvedTeams.firstOrNull()
                                        viewModel.adminCreateJurisdiction(
                                            name = jurName,
                                            type = jurType,
                                            minLat = minLa,
                                            maxLat = maxLa,
                                            minLng = minLn,
                                            maxLng = maxLn,
                                            assignedTeam = chosenTeam,
                                            ackTimeoutMinutes = timeout
                                        )
                                        jurName = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_jurisdiction_btn")
                        ) { Text("Save Jurisdiction & Assign Team", fontWeight = FontWeight.Bold) }
                    }
                }

                if (jurisdictions.isNotEmpty()) {
                    Text("Configured Jurisdictions (${jurisdictions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                    jurisdictions.forEach { j ->
                        Surface(color = AstraCardWhite, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AstraBorder)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${j.name} (${j.type})", fontWeight = FontWeight.Bold, color = AstraNavy)
                                Text("Assigned Team: ${j.assignedTeamName.ifBlank { j.assignedTeamId }} • Timeout: ${j.ackTimeoutMinutes}m", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Audit Logs
                Text("Governance Audit Trail (${auditLogs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                auditLogs.take(20).forEach { log ->
                    Surface(color = AstraCardWhite, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AstraBorder)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${log.action} • ${log.targetCollection}/${log.targetId.take(8)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = AstraNavy)
                            Text("${log.actorEmail.ifBlank { log.actorId }} — ${log.reason}", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                        }
                    }
                }
            }
        }
    }
}
