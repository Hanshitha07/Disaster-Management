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
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.core.theme.AstraOffWhite
import com.example.ui.components.AstraTopBar
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.AstraSessionState
import com.example.ui.viewmodel.RescueOpsViewModel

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
                portalLabel = "ADMIN GOVERNANCE",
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
                            Text("Admin Access Restricted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraEmergencyRed)
                            Text("Only verified Admin accounts can approve rescue teams or modify jurisdictions.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onSwitchPortal) { Text("Back to Home") }
                        }
                    }
                    return@Column
                }

                val approvedTeams = allTeams.filter { it.approvalStatus == "APPROVED" }
                val unassignedSos = sosReports.filter {
                    it.assignedTeamId == "UNASSIGNED" && it.status !in listOf("CLOSED", "CANCELLED")
                }

                // Unassigned SOS Alert Banner
                if (unassignedSos.isNotEmpty()) {
                    Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.5.dp, AstraEmergencyRed)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AstraEmergencyRed)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("UNASSIGNED SOS ALERTS (${unassignedSos.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraEmergencyRed)
                            }
                            unassignedSos.forEach { sos ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${sos.disasterType} (${sos.peopleCount} people)", fontWeight = FontWeight.Bold)
                                        PriorityBadge(sos.priority, sos.priorityScore)
                                    }
                                    if (approvedTeams.isEmpty()) {
                                        Text("Approve a rescue team below to assign.", style = MaterialTheme.typography.labelSmall, color = AstraMutedText)
                                    } else if (approvedTeams.size == 1) {
                                        Button(
                                            onClick = { viewModel.adminAssignSosToTeam(sos.id, approvedTeams.first(), "Admin emergency dispatch assignment") },
                                            colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)
                                        ) { Text("Assign ${approvedTeams.first().teamName}", style = MaterialTheme.typography.labelSmall) }
                                    } else {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            approvedTeams.take(4).forEach { team ->
                                                Button(
                                                    onClick = { viewModel.adminAssignSosToTeam(sos.id, team, "Admin emergency dispatch assignment") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)
                                                ) { Text("Assign ${team.teamName}", style = MaterialTheme.typography.labelSmall) }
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
