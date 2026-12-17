package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.GovernmentAuthPolicy
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AstraStrings
import com.example.core.location.LocationService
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
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueResource
import com.example.data.model.RescueTeam
import com.example.data.model.SafeShelter
import com.example.data.model.SosReport
import com.example.ui.components.AstraInteractiveMap
import com.example.ui.components.AstraTopBar
import com.example.ui.components.CaseChatDialog
import com.example.ui.components.MapBoundingBox
import com.example.ui.components.MapPin
import com.example.ui.components.MapPinCategory
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.UsbHardwareDialog
import com.example.ui.components.VoiceAudioPlayerBar
import com.example.ui.viewmodel.AstraSessionState
import com.example.ui.viewmodel.RescueOpsViewModel
import java.util.Locale

private enum class RescueTab { INBOX, MAP, ASSETS, EARTH, REPORTS }

@Composable
fun RescuePortalScreen(
    session: AstraSessionState,
    strings: AstraStrings,
    viewModel: RescueOpsViewModel,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSwitchPortal: () -> Unit,
    onOpenAdminPortal: () -> Unit = {},
    onSignOutClick: () -> Unit
) {
    val myTeams by viewModel.myRescueTeams.collectAsStateWithLifecycle()
    val allTeams by viewModel.allTeamsForAdmin.collectAsStateWithLifecycle()
    val sosList by viewModel.sosReports.collectAsStateWithLifecycle()
    val resources by viewModel.teamResources.collectAsStateWithLifecycle()
    val shelters by viewModel.shelters.collectAsStateWithLifecycle()
    val verifiedShelters by viewModel.verifiedSheltersPublic.collectAsStateWithLifecycle()
    val missingPersons by viewModel.missingPersons.collectAsStateWithLifecycle()
    val jurisdictions by viewModel.activeJurisdictions.collectAsStateWithLifecycle()
    val satelliteAnalyses by viewModel.satelliteAnalyses.collectAsStateWithLifecycle()
    val satState by viewModel.satelliteState.collectAsStateWithLifecycle()
    val priorityFilter by viewModel.priorityFilter.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val activeChatSosId by viewModel.activeChatSosId.collectAsStateWithLifecycle()
    val chatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val aiLoading by viewModel.aiSummaryLoading.collectAsStateWithLifecycle()
    val dutySharing by viewModel.dutyLocationSharing.collectAsStateWithLifecycle()

    var currentTab by remember { mutableIntStateOf(0) }
    var assetsSubTab by remember { mutableIntStateOf(0) }
    var selectedSosId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    BackHandler(enabled = selectedSosId != null || currentTab != 0) {
        if (selectedSosId != null) selectedSosId = null else currentTab = 0
    }

    val context = LocalContext.current
    val approvedTeam = myTeams.firstOrNull { it.approvalStatus == "APPROVED" }
    val pendingTeam = myTeams.firstOrNull { it.approvalStatus == "PENDING" }
    val deniedTeam = myTeams.firstOrNull { it.approvalStatus in listOf("REJECTED", "SUSPENDED") }
    val hasOperationalAccess = session.isAdmin || approvedTeam != null

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok && approvedTeam != null) {
            viewModel.toggleDutyLocationSharing(approvedTeam, true)
        } else if (!ok) {
            viewModel.reportFeedback("Location permission denied; duty GPS remains off.")
        }
    }

    Scaffold(
        containerColor = AstraOffWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AstraTopBar(
                portalLabel = if (session.isAdmin && approvedTeam == null) "RESCUE (ADMIN)" else "RESCUE TEAM",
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
        },
        bottomBar = {
            if (hasOperationalAccess) {
                NavigationBar(containerColor = AstraCardWhite) {
                    NavigationBarItem(
                        selected = currentTab == 0,
                        onClick = { currentTab = 0 },
                        icon = { Icon(Icons.Default.Inbox, contentDescription = null) },
                        label = { Text("Inbox", maxLines = 1) },
                        modifier = Modifier.testTag("rescue_tab_inbox")
                    )
                    NavigationBarItem(
                        selected = currentTab == 1,
                        onClick = { currentTab = 1 },
                        icon = { Icon(Icons.Default.Map, contentDescription = null) },
                        label = { Text("Map", maxLines = 1) },
                        modifier = Modifier.testTag("rescue_tab_map")
                    )
                    NavigationBarItem(
                        selected = currentTab == 2,
                        onClick = { currentTab = 2 },
                        icon = { Icon(Icons.Default.Inventory, contentDescription = null) },
                        label = { Text("Assets", maxLines = 1) },
                        modifier = Modifier.testTag("rescue_tab_assets")
                    )
                    NavigationBarItem(
                        selected = currentTab == 3,
                        onClick = { currentTab = 3 },
                        icon = { Icon(Icons.Default.SatelliteAlt, contentDescription = "Optical plus SAR Fusion") },
                        label = { Text("Optical+SAR", maxLines = 1) },
                        modifier = Modifier.testTag("rescue_tab_earth")
                    )
                    NavigationBarItem(
                        selected = currentTab == 4,
                        onClick = { currentTab = 4 },
                        icon = { Icon(Icons.Default.Assessment, contentDescription = null) },
                        label = { Text("Reports", maxLines = 1) },
                        modifier = Modifier.testTag("rescue_tab_reports")
                    )
                }
            }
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
                if (!hasOperationalAccess) {
                    RescueTeamApprovalGate(
                        pendingTeam = pendingTeam,
                        deniedTeam = deniedTeam,
                        defaultEmail = session.rescueAgencyEmail.ifBlank { session.email },
                        isAdmin = session.isAdmin,
                        onSubmitRegistration = { name, v, w, t, d, phone, email ->
                            viewModel.requestTeamRegistration(name, v, w, t, d, phone, email)
                        },
                        onSwitchPortal = onSwitchPortal
                    )
                } else {
                    when (RescueTab.entries[currentTab]) {
                        RescueTab.INBOX -> RescueInboxTab(
                            sosList = sosList,
                            missingPersons = missingPersons,
                            priorityFilter = priorityFilter,
                            statusFilter = statusFilter,
                            strings = strings,
                            approvedTeam = approvedTeam,
                            isAdmin = session.isAdmin,
                            onOpenAdminPortal = onOpenAdminPortal,
                            onOpenMissingPersonsTab = {
                                assetsSubTab = 2
                                currentTab = 2
                            },
                            onFilterChanged = { p, s -> viewModel.setFilters(p, s) },
                            onSelectSos = { selectedSosId = it.id },
                            onOpenLiveMap = { currentTab = 1 },
                            onReportAudioError = { viewModel.reportFeedback(it) },
                            onLaunchOpticalSarFusion = {
                                val topSos = sosList.firstOrNull { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }
                                if (topSos != null) {
                                    viewModel.runFusionForSos(topSos)
                                } else {
                                    viewModel.updateSatelliteInputs(mode = com.example.data.remote.SatelliteAnalysisMode.OPTICAL_SAR_FUSION)
                                    viewModel.runSatelliteAnalysis()
                                }
                                currentTab = 3
                            }
                        )

                        RescueTab.MAP -> RescueOperationsMapTab(
                            sosList = sosList,
                            approvedTeam = approvedTeam,
                            shelters = verifiedShelters,
                            missingPersons = missingPersons,
                            jurisdictions = jurisdictions,
                            dutySharing = dutySharing,
                            bandwidthTier = session.networkStatus.tier,
                            onToggleDutyGps = { enable ->
                                if (enable) {
                                    if (LocationService.hasPermission(context) && approvedTeam != null) {
                                        viewModel.toggleDutyLocationSharing(approvedTeam, true)
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                        )
                                    }
                                } else if (approvedTeam != null) {
                                    viewModel.toggleDutyLocationSharing(approvedTeam, false)
                                }
                            },
                            onSelectSos = { selectedSosId = it.id },
                            onRunFusionForSos = {
                                viewModel.runFusionForSos(it)
                                currentTab = 3
                            }
                        )

                        RescueTab.ASSETS -> RescueAssetsAndCasesTab(
                            subTab = assetsSubTab,
                            onSubTabChange = { assetsSubTab = it },
                            approvedTeam = approvedTeam,
                            isAdmin = session.isAdmin,
                            resources = resources,
                            shelters = shelters,
                            missingPersons = missingPersons,
                            sosList = sosList,
                            strings = strings,
                            viewModel = viewModel
                        )

                        RescueTab.EARTH -> EarthIntelligenceSection(
                            satState = satState,
                            sosList = sosList,
                            jurisdictions = jurisdictions,
                            savedAnalyses = satelliteAnalyses,
                            activeTeam = approvedTeam,
                            bandwidthTier = session.networkStatus.tier,
                            viewModel = viewModel
                        )

                        RescueTab.REPORTS -> ReportsSection(
                            preparedBy = session.displayName.ifBlank { session.email },
                            sosList = sosList,
                            resources = resources,
                            missingPersons = missingPersons,
                            satelliteAnalyses = satelliteAnalyses,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }

    val selectedSos = sosList.firstOrNull { it.id == selectedSosId }
    if (selectedSos != null) {
        RescueSosDetailDialog(
            sos = selectedSos,
            strings = strings,
            activeTeam = approvedTeam,
            allTeams = allTeams,
            isAdmin = session.isAdmin,
            availableResources = resources,
            aiLoading = aiLoading,
            preferredLangCode = session.language.code,
            bandwidthTier = session.networkStatus.tier,
            viewModel = viewModel,
            onOpenChat = { viewModel.openCaseChat(selectedSos.id) },
            onRunOpticalSarFusion = {
                viewModel.runFusionForSos(selectedSos)
                selectedSosId = null
                currentTab = 3
            },
            onOpenAdminPortal = onOpenAdminPortal,
            onDismiss = { selectedSosId = null }
        )
    }

    val activeChatSos = sosList.firstOrNull { it.id == activeChatSosId }
    if (activeChatSos != null && session.uid != null) {
        CaseChatDialog(
            sos = activeChatSos,
            messages = chatMessages,
            currentUid = session.uid,
            onSend = { msg -> viewModel.sendChatMessage(activeChatSos, session.displayName.ifBlank { "Rescue Team" }, msg) },
            onSendVoice = { draft, payload ->
                viewModel.sendVoiceChatMessage(
                    sos = activeChatSos,
                    senderName = session.displayName.ifBlank { "Rescue Team" },
                    textDraft = draft,
                    payload = payload,
                    languageCode = session.language.code
                )
            },
            onVoiceError = { viewModel.reportFeedback(it) },
            onDismiss = { viewModel.openCaseChat(null) }
        )
    }
}

@Composable
private fun RescueTeamApprovalGate(
    pendingTeam: RescueTeam?,
    deniedTeam: RescueTeam?,
    defaultEmail: String,
    isAdmin: Boolean,
    onSubmitRegistration: (String, String, String, String, String, String, String) -> Unit,
    onSwitchPortal: () -> Unit
) {
    if (!GovernmentAuthPolicy.isOfficialRescueEmail(defaultEmail, isAdmin)) {
        Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, AstraEmergencyRed)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AstraEmergencyRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rescue Email / Domain Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraEmergencyRed)
                }
                Text(
                    text = GovernmentAuthPolicy.rejectionReason(defaultEmail),
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraCharcoal
                )
                OutlinedButton(onClick = onSwitchPortal, modifier = Modifier.height(48.dp)) {
                    Text("Return to Portal Home")
                }
            }
        }
        return
    }

    if (pendingTeam != null) {
        Surface(color = AstraHighAmberBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, AstraHighAmber)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HourglassTop, contentDescription = null, tint = AstraHighAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rescue Team Approval Pending", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraCharcoal)
                }
                Text("Team: ${pendingTeam.teamName}", fontWeight = FontWeight.SemiBold)
                Text("Coverage Request: ${pendingTeam.jurisdictionName}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Your application is queued for Government Authority verification. Access to citizen SOS reports, missing-person cases, and dispatch tools remains locked until approved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraMutedText
                )
                OutlinedButton(onClick = onSwitchPortal, modifier = Modifier.height(48.dp)) { Text("Return to Portal Home") }
            }
        }
        return
    }

    if (deniedTeam != null) {
        Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, AstraEmergencyRed)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AstraEmergencyRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rescue Team Access ${deniedTeam.approvalStatus}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraEmergencyRed)
                }
                Text("Team '${deniedTeam.teamName}' does not currently hold approved operational status.")
                OutlinedButton(onClick = onSwitchPortal, modifier = Modifier.height(48.dp)) { Text("Return to Portal Home") }
            }
        }
        return
    }

    var teamName by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var ward by remember { mutableStateOf("") }
    var town by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(defaultEmail) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Surface(color = AstraCardWhite, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, AstraBorder)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = AstraNavy)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rescue Team Verification Request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
            }
            Text(
                "Rescue units must use a non-Gmail agency or custom rescue email/domain (e.g. name@rescue1.com, name.rescue1.com, or .gov.in) and obtain Government Authority approval before accessing live SOS alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = AstraMutedText
            )
            OutlinedTextField(value = teamName, onValueChange = { teamName = it; validationError = null }, label = { Text("Rescue Team / Unit Name *") }, modifier = Modifier.fillMaxWidth().testTag("rescue_reg_name"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = village, onValueChange = { village = it }, label = { Text("Village / Campus") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = ward, onValueChange = { ward = it }, label = { Text("Ward / Zone") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town / City") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District") }, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = phone, onValueChange = { phone = it; validationError = null }, label = { Text("Command Phone *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it; validationError = null }, label = { Text("Rescue Agency Email / Domain *") }, modifier = Modifier.fillMaxWidth())
            if (!validationError.isNullOrBlank()) {
                Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = AstraEmergencyRed)
            }
            Button(
                onClick = {
                    when {
                        teamName.trim().length < 2 -> validationError = "Enter a team name (at least 2 characters)."
                        phone.trim().length < 4 -> validationError = "Enter a valid command phone number."
                        !GovernmentAuthPolicy.isOfficialRescueEmail(email, isAdmin) ->
                            validationError = GovernmentAuthPolicy.rejectionReason(email)
                        else -> {
                            validationError = null
                            onSubmitRegistration(teamName, village, ward, town, district, phone, email)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_team_registration_btn")
            ) {
                Text("Submit Team Registration Request", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RescueInboxTab(
    sosList: List<SosReport>,
    missingPersons: List<MissingPersonCase>,
    priorityFilter: String,
    statusFilter: String,
    strings: AstraStrings,
    approvedTeam: RescueTeam?,
    isAdmin: Boolean,
    onOpenAdminPortal: () -> Unit,
    onOpenMissingPersonsTab: () -> Unit,
    onFilterChanged: (String?, String?) -> Unit,
    onSelectSos: (SosReport) -> Unit,
    onOpenLiveMap: () -> Unit,
    onReportAudioError: (String) -> Unit,
    onLaunchOpticalSarFusion: () -> Unit
) {
    val activeList = sosList.filter { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }
    val criticalCount = activeList.count { it.priority == "CRITICAL" }
    val dispatchedCount = activeList.count { it.status in listOf("DISPATCHED", "EN_ROUTE", "ARRIVED", "ASSISTANCE_IN_PROGRESS") }
    val resolvedCount = sosList.count { it.status in listOf("RESOLVED", "CLOSED") }
    val openMissingCount = missingPersons.count { it.status !in listOf("FOUND_SAFE", "CLOSED") }

    if (approvedTeam != null) {
        Text("Unit: ${approvedTeam.teamName} (${approvedTeam.jurisdictionName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
    }

    if (isAdmin) {
        Button(
            onClick = onOpenAdminPortal,
            colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("rescue_inbox_assign_teams_admin_btn")
        ) {
            Icon(Icons.Default.HealthAndSafety, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Government Command: Assign Teams & Jurisdictions", fontWeight = FontWeight.Bold)
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MetricChip("Total SOS", sosList.size, AstraNavy, AstraCardWhite, Modifier.weight(1f))
        MetricChip("Ongoing", activeList.size, AstraHighAmber, AstraHighAmberBg, Modifier.weight(1f))
        MetricChip("Resolved", resolvedCount, AstraEmerald, AstraEmeraldBg, Modifier.weight(1f))
        MetricChip("Critical", criticalCount, AstraEmergencyRed, AstraEmergencyRedBg, Modifier.weight(1f))
    }

    Surface(
        color = if (openMissingCount > 0) AstraEmergencyRedBg else AstraCardWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (openMissingCount > 0) AstraEmergencyRed.copy(alpha = 0.5f) else AstraBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenMissingPersonsTab() }
            .testTag("inbox_missing_person_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Missing Person Requests: $openMissingCount Open / ${missingPersons.size} Total",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (openMissingCount > 0) AstraEmergencyRed else AstraNavy
                )
                Text(
                    text = "Dispatched SOS Units: $dispatchedCount • Tap to review & update Missing Persons",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraCharcoal
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(onClick = onOpenMissingPersonsTab, modifier = Modifier.height(48.dp)) {
                Text("Missing (${missingPersons.size})", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    OutlinedButton(
        onClick = onOpenLiveMap,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("inbox_open_live_map_btn")
    ) {
        Icon(Icons.Default.Map, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("View Citizen Locations, Safe Zones & Routes (${activeList.size} ongoing)", fontWeight = FontWeight.SemiBold)
    }

    var showUsbDialog by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { showUsbDialog = true },
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("connect_usb_hardware_btn")
    ) {
        Icon(Icons.Default.Usb, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Connect USB Rescue Hardware / Satellite Modem", fontWeight = FontWeight.SemiBold)
    }

    if (showUsbDialog) {
        UsbHardwareDialog(onDismiss = { showUsbDialog = false })
    }

    // Optical + SAR Fusion Quick-Launch Card
    Surface(
        color = AstraEmeraldBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AstraEmerald.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.SatelliteAlt, contentDescription = null, tint = AstraNavy)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Optical + SAR Satellite Fusion",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    Text(
                        text = "Fuse Sentinel-2 L2A (Optical) + Sentinel-1 GRD (SAR) over active SOS zones via Copernicus STAC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraCharcoal
                    )
                }
            }
            Button(
                onClick = onLaunchOpticalSarFusion,
                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("inbox_launch_optical_sar_fusion_btn")
            ) {
                Icon(Icons.Default.SatelliteAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Optical + SAR Fusion", fontWeight = FontWeight.Bold)
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("ALL", "CRITICAL", "HIGH", "MEDIUM", "LOW").forEach { p ->
            FilterChip(selected = priorityFilter == p, onClick = { onFilterChanged(p, null) }, label = { Text(p, style = MaterialTheme.typography.labelSmall) })
        }
        listOf("ACTIVE", "RESOLVED", "ALL").forEach { st ->
            FilterChip(selected = statusFilter == st, onClick = { onFilterChanged(null, st) }, label = { Text(st, style = MaterialTheme.typography.labelSmall) })
        }
    }

    val filtered = sosList.filter { sos ->
        val pOk = priorityFilter == "ALL" || sos.priority == priorityFilter
        val sOk = when (statusFilter) {
            "ACTIVE" -> sos.status !in listOf("RESOLVED", "CLOSED", "CANCELLED")
            "RESOLVED" -> sos.status in listOf("RESOLVED", "CLOSED")
            else -> true
        }
        pOk && sOk
    }

    if (filtered.isEmpty()) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Text(
                text = "No SOS cases currently match this filter in your assigned jurisdiction.",
                style = MaterialTheme.typography.bodyMedium,
                color = AstraMutedText,
                modifier = Modifier.padding(16.dp)
            )
        }
    }

    filtered.forEach { sos ->
        val isUnassigned = sos.assignedTeamId.isBlank() || sos.assignedTeamId == "UNASSIGNED"
        val isCompleted = sos.status in listOf("RESOLVED", "CLOSED")
        val isCancelled = sos.status == "CANCELLED"
        Surface(
            color = AstraCardWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, if (sos.priority == "CRITICAL" && !isCompleted) AstraEmergencyRed else AstraBorder),
            modifier = Modifier.fillMaxWidth().clickable { onSelectSos(sos) }.testTag("rescue_sos_card_${sos.id}")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${sos.disasterType} • ${sos.citizenName.ifBlank { "Citizen" }} (${sos.peopleCount} ppl)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy,
                        modifier = Modifier.weight(1f)
                    )
                    PriorityBadge(sos.priority, sos.priorityScore)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = if (isCompleted) AstraEmeraldBg else if (isCancelled) AstraOffWhite else AstraHighAmberBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isCompleted) "RESOLVED" else if (isCancelled) "CANCELLED" else "ONGOING",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCompleted) AstraEmerald else if (isCancelled) AstraMutedText else AstraHighAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    StatusPill(sos.status, strings)
                    Surface(
                        color = if (isUnassigned) AstraEmergencyRedBg else AstraEmeraldBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isUnassigned) "UNASSIGNED" else "Team: ${sos.assignedTeamName.ifBlank { sos.assignedTeamId }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUnassigned) AstraEmergencyRed else AstraEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text("Citizen Needs: ${sos.assistanceTypes.joinToString(", ").ifBlank { "Emergency rescue" }} | Injured: ${sos.injuredCount}", style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                Text(
                    text = "Coords: ${String.format(Locale.US, "%.4f, %.4f", sos.latitude, sos.longitude)} • ${sos.nearbyAddress.ifBlank { sos.assignedTeamName }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraMutedText
                )
                if (sos.additionalNotes.isNotBlank() || sos.urgentInjuryNotes.isNotBlank()) {
                    val citizenMsg = listOf(sos.urgentInjuryNotes, sos.additionalNotes).filter { it.isNotBlank() }.joinToString(" | ")
                    Text("Citizen Message: $citizenMsg", style = MaterialTheme.typography.bodySmall, color = AstraNavy)
                }
                if (sos.voiceAudioBase64.isNotBlank()) {
                    VoiceAudioPlayerBar(
                        playbackKey = "inbox_sos_${sos.id}",
                        base64Audio = sos.voiceAudioBase64,
                        durationSec = sos.voiceDurationSec,
                        title = "Citizen Voice Message",
                        transcript = sos.voiceTranscript,
                        onError = onReportAudioError
                    )
                } else if (sos.voiceTranscript.isNotBlank()) {
                    Text("Voice Transcript: ${sos.voiceTranscript}", style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                }
                if (sos.assistanceProvided.isNotBlank()) {
                    Text("Assistance Given: ${sos.assistanceProvided}", style = MaterialTheme.typography.labelSmall, color = AstraEmerald, fontWeight = FontWeight.SemiBold)
                }
                if (sos.remainingNeeds.isNotBlank()) {
                    Text("Remaining Needs: ${sos.remainingNeeds}", style = MaterialTheme.typography.labelSmall, color = AstraEmergencyRed, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onSelectSos(sos) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = if (isCompleted) "View Resolution & Chat Log" else if (isUnassigned) "Assign Rescue Team & Dispatch" else "Manage Dispatch, Progress & Resolve",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, count: Int, fg: Color, bg: Color, modifier: Modifier) {
    Surface(color = bg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)), modifier = modifier) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RescueOperationsMapTab(
    sosList: List<SosReport>,
    approvedTeam: RescueTeam?,
    shelters: List<SafeShelter>,
    missingPersons: List<MissingPersonCase>,
    jurisdictions: List<com.example.data.model.Jurisdiction>,
    dutySharing: Boolean,
    bandwidthTier: com.example.core.network.BandwidthTier,
    onToggleDutyGps: (Boolean) -> Unit,
    onSelectSos: (SosReport) -> Unit,
    onRunFusionForSos: (SosReport) -> Unit
) {
    var includeClosed by remember { mutableStateOf(false) }
    var selectedPinId by remember { mutableStateOf<String?>(null) }

    Text("Live Operational Map", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AstraNavy)

    if (approvedTeam != null) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Voluntary Duty Team GPS", fontWeight = FontWeight.Bold, color = AstraNavy)
                    Text("Shares your team's live coordinates while on duty.", style = MaterialTheme.typography.bodySmall, color = AstraMutedText)
                }
                Switch(checked = dutySharing, onCheckedChange = onToggleDutyGps)
            }
        }
    }

    val teamStart = approvedTeam?.takeIf { it.sharingLocation && (it.teamLat != 0.0 || it.teamLng != 0.0) }?.let { it.teamLat to it.teamLng }
    var includeOfflineSafeZones by remember { mutableStateOf(true) }
    val offlineSafeZones = remember(teamStart) {
        OfflineMapData.offlineRegionalShelters(teamStart?.first, teamStart?.second)
    }
    val effectiveShelters = remember(shelters, offlineSafeZones, includeOfflineSafeZones) {
        if (shelters.isEmpty() || includeOfflineSafeZones) {
            (shelters + offlineSafeZones).distinctBy { it.name.lowercase(Locale.US) }
        } else {
            shelters
        }
    }

    val mappableSos = sosList.filter {
        (it.latitude != 0.0 || it.longitude != 0.0) &&
            (includeClosed || it.status !in listOf("CLOSED", "CANCELLED"))
    }
    val pins = buildList {
        mappableSos.forEach {
            val who = it.citizenName.ifBlank { "Citizen" }
            add(
                MapPin(
                    id = it.id,
                    label = "$who • ${it.disasterType}",
                    lat = it.latitude,
                    lng = it.longitude,
                    category = if (it.priority == "CRITICAL") MapPinCategory.SOS_CRITICAL else MapPinCategory.SOS_ACTIVE,
                    subtitle = "${it.nearbyAddress.ifBlank { "SOS Alert Zone" }} • ${it.status}"
                )
            )
        }
        if (approvedTeam != null && approvedTeam.sharingLocation && (approvedTeam.teamLat != 0.0 || approvedTeam.teamLng != 0.0)) {
            add(MapPin(approvedTeam.id, approvedTeam.teamName, approvedTeam.teamLat, approvedTeam.teamLng, MapPinCategory.RESCUE_TEAM, subtitle = "Active Rescue Unit GPS"))
        }
        effectiveShelters.filter { it.latitude != 0.0 || it.longitude != 0.0 }.forEach {
            add(
                MapPin(
                    id = it.id,
                    label = it.name,
                    lat = it.latitude,
                    lng = it.longitude,
                    category = MapPinCategory.VERIFIED_SHELTER,
                    subtitle = "SAFE ZONE (${it.operationalStatus}) • ${it.facilities.ifBlank { it.address }}"
                )
            )
        }
        missingPersons.filter { it.status != "CLOSED" && (it.lastKnownLat != 0.0 || it.lastKnownLng != 0.0) }.forEach {
            add(MapPin(it.id, it.personName.ifBlank { "Missing Person" }, it.lastKnownLat, it.lastKnownLng, MapPinCategory.MISSING_PERSON, subtitle = it.lastKnownAddress))
        }
    }
    val boxes = jurisdictions.map {
        MapBoundingBox(it.name, it.minLat, it.maxLat, it.minLng, it.maxLng, AstraNavy, dashed = true)
    }

    val focusedSos = mappableSos.firstOrNull { it.id == selectedPinId } ?: mappableSos.firstOrNull()

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(
            selected = !includeClosed,
            onClick = { includeClosed = false },
            label = { Text("Active SOS (${sosList.count { it.status !in listOf("CLOSED", "CANCELLED") }})", style = MaterialTheme.typography.labelSmall) }
        )
        FilterChip(
            selected = includeClosed,
            onClick = { includeClosed = true },
            label = { Text("All SOS (${sosList.size})", style = MaterialTheme.typography.labelSmall) }
        )
        FilterChip(
            selected = includeOfflineSafeZones,
            onClick = { includeOfflineSafeZones = !includeOfflineSafeZones },
            label = { Text("Green Safe Zones (${effectiveShelters.size})", style = MaterialTheme.typography.labelSmall) }
        )
    }

    AstraInteractiveMap(
        pins = pins,
        boundingBoxes = boxes,
        routeStart = teamStart,
        routeEnd = focusedSos?.let { it.latitude to it.longitude },
        bandwidthTier = bandwidthTier,
        heightDp = 340,
        titleOverride = "Live Ops Map • Red Alert Zones (${mappableSos.size}) & Green Safe Zones (${effectiveShelters.size})",
        selectedPinId = focusedSos?.id ?: selectedPinId,
        onPinSelected = { pin -> selectedPinId = pin.id }
    )

    if (focusedSos != null) {
        Surface(
            color = AstraCardWhite,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, if (focusedSos.priority == "CRITICAL") AstraEmergencyRed else AstraNavy)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${focusedSos.citizenName.ifBlank { "Citizen" }} • ${focusedSos.disasterType}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    PriorityBadge(focusedSos.priority, focusedSos.priorityScore)
                }
                Text(
                    text = "Kept Location: ${String.format(Locale.US, "%.5f, %.5f", focusedSos.latitude, focusedSos.longitude)} (${if (focusedSos.locationSharingEnabled) "LIVE GPS" else "PINNED"})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AstraEmerald
                )
                if (focusedSos.nearbyAddress.isNotBlank()) {
                    Text("Address: ${focusedSos.nearbyAddress}", style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                }
                Text("People: ${focusedSos.peopleCount} | Injured: ${focusedSos.injuredCount} | Needs: ${focusedSos.assistanceTypes.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = AstraMutedText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSelectSos(focusedSos) },
                        colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                        modifier = Modifier.weight(1f).testTag("map_open_selected_sos_btn")
                    ) {
                        Text("Inspect & Dispatch", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onRunFusionForSos(focusedSos) },
                        modifier = Modifier.weight(1f).testTag("map_fuse_selected_sos_btn")
                    ) {
                        Text("Optical+SAR Fusion", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (mappableSos.isEmpty()) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Text(
                text = "No citizen SOS locations are currently active in your view.",
                style = MaterialTheme.typography.bodySmall,
                color = AstraMutedText,
                modifier = Modifier.padding(14.dp)
            )
        }
    } else {
        Text("Citizen-Kept SOS Locations (${mappableSos.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
        mappableSos.forEach { sos ->
            Surface(
                color = if (focusedSos?.id == sos.id) AstraEmeraldBg else AstraCardWhite,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (focusedSos?.id == sos.id) AstraEmerald else AstraBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedPinId = sos.id }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${sos.citizenName.ifBlank { "Citizen" }} • ${sos.disasterType} (${sos.status})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AstraNavy
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.5f, %.5f", sos.latitude, sos.longitude)} • ${sos.nearbyAddress.ifBlank { "Coordinates pinned" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraMutedText
                        )
                    }
                    OutlinedButton(onClick = { onSelectSos(sos) }) {
                        Text("Open", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RescueAssetsAndCasesTab(
    subTab: Int,
    onSubTabChange: (Int) -> Unit,
    approvedTeam: RescueTeam?,
    isAdmin: Boolean,
    resources: List<RescueResource>,
    shelters: List<SafeShelter>,
    missingPersons: List<MissingPersonCase>,
    sosList: List<SosReport>,
    strings: AstraStrings,
    viewModel: RescueOpsViewModel
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = subTab == 0, onClick = { onSubTabChange(0) }, label = { Text("Resources (${resources.size})") })
        FilterChip(selected = subTab == 1, onClick = { onSubTabChange(1) }, label = { Text("Shelters (${shelters.size})") })
        FilterChip(selected = subTab == 2, onClick = { onSubTabChange(2) }, label = { Text("Missing (${missingPersons.size})") })
    }

    when (subTab) {
        0 -> {
            var cat by remember { mutableStateOf("Ambulances") }
            var label by remember { mutableStateOf("") }
            var qty by remember { mutableStateOf("1") }
            var loc by remember { mutableStateOf("") }
            val activeSos = sosList.firstOrNull { it.status !in listOf("CLOSED", "CANCELLED") }

            if (approvedTeam != null) {
                Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Rescue Resource", fontWeight = FontWeight.Bold, color = AstraNavy)
                        OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category (Ambulances, Boats, Medical Kits...)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Unit / Item Name") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Depot / Base") }, modifier = Modifier.weight(2f))
                        }
                        Button(
                            onClick = {
                                val q = qty.toLongOrNull()
                                if (label.trim().length < 2) {
                                    viewModel.reportFeedback("Enter a resource item or unit name (min 2 chars).")
                                } else if (q == null || q < 0L) {
                                    viewModel.reportFeedback("Enter a valid non-negative quantity.")
                                } else {
                                    viewModel.addResource(approvedTeam, cat, label, q, loc, approvedTeam.teamLat, approvedTeam.teamLng)
                                    label = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Resource") }
                    }
                }
            }

            resources.forEach { res ->
                Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${res.category}: ${res.label}", fontWeight = FontWeight.Bold, color = AstraNavy)
                            StatusPill(res.availabilityStatus, strings)
                        }
                        Text("Available: ${res.availableQuantity} | Allocated: ${res.allocatedQuantity} | Base: ${res.locationLabel}", style = MaterialTheme.typography.bodySmall)
                        if (activeSos != null && res.availableQuantity > 0) {
                            OutlinedButton(onClick = { viewModel.allocateResource(res, activeSos.id, 1L) }) {
                                Text("Allocate 1 unit to ${activeSos.disasterType} (${activeSos.id.take(6)})")
                            }
                        }
                    }
                }
            }
        }

        1 -> {
            var name by remember { mutableStateOf("") }
            var address by remember { mutableStateOf("") }
            var lat by remember { mutableStateOf("13.0109") }
            var lng by remember { mutableStateOf("80.2354") }
            var capacity by remember { mutableStateOf("150") }
            var facilities by remember { mutableStateOf("Drinking water, medical aid, power backup") }
            var verifiedNow by remember { mutableStateOf(true) }

            Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Publish Verified Safe Shelter / Hospital", fontWeight = FontWeight.Bold, color = AstraNavy)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Location Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address *") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = lat, onValueChange = { lat = it }, label = { Text("Latitude") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = lng, onValueChange = { lng = it }, label = { Text("Longitude") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = capacity, onValueChange = { capacity = it }, label = { Text("Capacity") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = facilities, onValueChange = { facilities = it }, label = { Text("Facilities") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = verifiedNow, onCheckedChange = { verifiedNow = it })
                        Text("Verified operational safe location (visible to citizens)", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            when {
                                name.trim().length < 2 || address.trim().length < 2 ->
                                    viewModel.reportFeedback("Enter both shelter name and address (min 2 chars each).")
                                approvedTeam == null && !isAdmin ->
                                    viewModel.reportFeedback("Approved rescue team or admin authorization required.")
                                else -> {
                                    viewModel.createShelter(
                                        team = approvedTeam,
                                        name = name,
                                        category = "SHELTER",
                                        address = address,
                                        lat = lat.toDoubleOrNull() ?: 0.0,
                                        lng = lng.toDoubleOrNull() ?: 0.0,
                                        contact = approvedTeam?.contactPhone.orEmpty(),
                                        capacity = capacity.toLongOrNull() ?: 100L,
                                        occupancy = 0L,
                                        status = "OPEN",
                                        facilities = facilities,
                                        verified = verifiedNow
                                    )
                                    name = ""; address = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Publish Shelter") }
                }
            }

            shelters.forEach { s ->
                Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${s.name} (${s.operationalStatus})", fontWeight = FontWeight.Bold, color = AstraNavy)
                        Text("${s.address} • Occupancy: ${s.occupancy}/${s.capacity}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val newOcc = s.occupancy + 10
                                    val nextStatus = if (s.capacity in 1..newOcc) "FULL" else "OPEN"
                                    viewModel.updateShelter(s.id, newOcc, nextStatus, true)
                                }
                            ) { Text("+10 Occupants") }
                            OutlinedButton(onClick = { viewModel.updateShelter(s.id, s.occupancy, "FULL", true) }) { Text("Mark Full") }
                        }
                    }
                }
            }
        }

        2 -> {
            if (missingPersons.isEmpty()) {
                Text("No restricted missing-person cases assigned to your unit.", color = AstraMutedText)
            }
            missingPersons.forEach { mp ->
                var notes by remember(mp.id) { mutableStateOf(mp.sightingNotes) }
                Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${mp.personName.ifBlank { "Unnamed" }} (${mp.approximateAge})", fontWeight = FontWeight.Bold, color = AstraNavy)
                            StatusPill(mp.status, strings)
                        }
                        Text(mp.description, style = MaterialTheme.typography.bodySmall)
                        if (mp.voiceAudioBase64.isNotBlank()) {
                            VoiceAudioPlayerBar(
                                playbackKey = "rescue_mp_${mp.id}",
                                base64Audio = mp.voiceAudioBase64,
                                durationSec = mp.voiceDurationSec,
                                title = "Reporter Voice Note",
                                transcript = mp.voiceTranscript,
                                onError = { viewModel.reportFeedback(it) }
                            )
                        }
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Sighting / Rescue Notes") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewModel.updateMissingPerson(mp.id, "UNDER_INVESTIGATION", notes) }) { Text("Investigate", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(onClick = { viewModel.updateMissingPerson(mp.id, "FOUND_SAFE", notes) }) { Text("Found Safe", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }
    }
}
