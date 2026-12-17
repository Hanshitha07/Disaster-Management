package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AstraStrings
import com.example.core.location.GeoMath
import com.example.core.location.LocationService
import com.example.core.location.OfflineMapData
import com.example.core.network.BandwidthTier
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraCoralSoft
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
import com.example.data.model.RescueTeam
import com.example.data.model.SafeShelter
import com.example.data.model.SosReport
import com.example.ui.components.AstraInteractiveMap
import com.example.ui.components.AstraTopBar
import com.example.ui.components.CaseChatDialog
import com.example.ui.components.MapPin
import com.example.ui.components.MapPinCategory
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SosTimelineStepper
import com.example.ui.components.StatusPill
import com.example.ui.components.VoiceAudioPlayerBar
import com.example.ui.components.VoiceMessageRecorderControl
import com.example.ui.viewmodel.AstraSessionState
import com.example.ui.viewmodel.CitizenViewModel
import com.example.ui.viewmodel.SosFormState
import java.util.Locale

private enum class CitizenTab { HOME, REQUESTS, MISSING_PERSON, SHELTERS }

@Composable
fun CitizenPortalScreen(
    session: AstraSessionState,
    strings: AstraStrings,
    viewModel: CitizenViewModel,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSwitchPortal: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSyncQueueNow: () -> Unit,
    onDeleteQueuedItem: (String) -> Unit,
    onClearSyncFeedback: () -> Unit
) {
    val context = LocalContext.current
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val mySosReports by viewModel.mySosReports.collectAsStateWithLifecycle()
    val assignedRescueTeam by viewModel.assignedRescueTeam.collectAsStateWithLifecycle()
    val verifiedShelters by viewModel.verifiedShelters.collectAsStateWithLifecycle()
    val myMissingPersons by viewModel.myMissingPersons.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val liveSharingSosId by viewModel.liveSharingSosId.collectAsStateWithLifecycle()
    val activeChatSosId by viewModel.activeChatSosId.collectAsStateWithLifecycle()
    val chatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableIntStateOf(0) } // 0=HOME, 1=REQUESTS, 2=MISSING, 3=SHELTERS
    var pendingLiveSharingSosId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage, session.syncFeedback) {
        val msg = actionMessage ?: session.syncFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            if (actionMessage != null) viewModel.clearMessage() else onClearSyncFeedback()
        }
    }

    // Back handling from SOS wizard or secondary tabs
    BackHandler(enabled = formState.wizardStep > 0 || currentTab != 0) {
        if (formState.wizardStep > 0) {
            viewModel.setWizardStep(formState.wizardStep - 1)
        } else {
            currentTab = 0
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val liveSos = pendingLiveSharingSosId
        pendingLiveSharingSosId = null
        if (granted) {
            if (liveSos != null) {
                viewModel.startLiveForegroundSharing(liveSos)
            } else {
                viewModel.captureCurrentGps(overwriteManualPin = true)
            }
        } else {
            viewModel.reportActionError("Location permission denied. You can still pin or enter coordinates manually.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(session.uid) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val isLowBandwidth = session.networkStatus.tier == BandwidthTier.LOW_BANDWIDTH ||
        session.networkStatus.tier == BandwidthTier.OFFLINE ||
        session.dataSaver

    Scaffold(
        containerColor = AstraOffWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AstraTopBar(
                portalLabel = "CITIZEN",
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
            if (formState.wizardStep == 0) {
                NavigationBar(containerColor = AstraCardWhite) {
                    NavigationBarItem(
                        selected = currentTab == 0,
                        onClick = { currentTab = 0 },
                        icon = { Icon(Icons.Default.Emergency, contentDescription = null) },
                        label = { Text("SOS", maxLines = 1) },
                        modifier = Modifier.testTag("citizen_tab_home")
                    )
                    NavigationBarItem(
                        selected = currentTab == 1,
                        onClick = { currentTab = 1 },
                        icon = { Icon(Icons.Default.History, contentDescription = null) },
                        label = { Text("Requests", maxLines = 1) },
                        modifier = Modifier.testTag("citizen_tab_requests")
                    )
                    NavigationBarItem(
                        selected = currentTab == 2,
                        onClick = { currentTab = 2 },
                        icon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                        label = { Text("Missing", maxLines = 1) },
                        modifier = Modifier.testTag("citizen_tab_missing")
                    )
                    NavigationBarItem(
                        selected = currentTab == 3,
                        onClick = { currentTab = 3 },
                        icon = { Icon(Icons.Default.LocalHospital, contentDescription = null) },
                        label = { Text("Shelters", maxLines = 1) },
                        modifier = Modifier.testTag("citizen_tab_shelters")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (formState.wizardStep > 0) {
                    SosWizardFlow(
                        formState = formState,
                        strings = strings,
                        session = session,
                        isLowBandwidth = isLowBandwidth,
                        viewModel = viewModel,
                        onRequestGps = {
                            if (LocationService.hasPermission(context)) {
                                viewModel.captureCurrentGps(overwriteManualPin = true)
                            } else {
                                pendingLiveSharingSosId = null
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        onOpenSmsFallback = {
                            if (!launchSmsFallback(context, formState)) {
                                viewModel.reportActionError("No SMS app is available on this device.")
                            }
                        }
                    )
                } else {
                    when (CitizenTab.entries[currentTab]) {
                        CitizenTab.HOME -> CitizenHomeDashboard(
                            session = session,
                            strings = strings,
                            isLowBandwidth = isLowBandwidth,
                            activeSos = mySosReports.firstOrNull { it.status !in listOf("CLOSED", "CANCELLED") },
                            assignedTeam = assignedRescueTeam,
                            notificationsCount = notifications.count { !it.read },
                            formState = formState,
                            onStartSosWizard = {
                                if (LocationService.hasPermission(context)) {
                                    viewModel.captureCurrentGps(overwriteManualPin = false)
                                }
                                viewModel.setWizardStep(1)
                            },
                            onOpenRequests = { currentTab = 1 },
                            onOpenMissingPerson = { currentTab = 2 },
                            onOpenShelters = { currentTab = 3 },
                            onSyncQueueNow = onSyncQueueNow,
                            onSignInClick = onSignInClick,
                            onSmsFallback = {
                                if (!launchSmsFallback(context, formState)) {
                                    viewModel.reportActionError("No SMS app is available on this device.")
                                }
                            }
                        )

                        CitizenTab.REQUESTS -> CitizenRequestsTab(
                            session = session,
                            strings = strings,
                            sosList = mySosReports,
                            assignedTeam = assignedRescueTeam,
                            liveSharingSosId = liveSharingSosId,
                            onSyncQueueNow = onSyncQueueNow,
                            onDeleteQueuedItem = onDeleteQueuedItem,
                            onToggleLiveSharing = { sosId, enable ->
                                if (enable) {
                                    if (LocationService.hasPermission(context)) {
                                        viewModel.startLiveForegroundSharing(sosId)
                                    } else {
                                        pendingLiveSharingSosId = sosId
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                } else {
                                    viewModel.stopLiveForegroundSharing(sosId)
                                }
                            },
                            onOpenChat = { viewModel.openCaseChat(it) },
                            onUpdateNotes = { id, notes -> viewModel.updateSosNotesOrCancel(id, notes, false) },
                            onUpdateWithVoice = { sos, notes, payload ->
                                viewModel.updateSosWithVoiceNote(sos, notes, payload, session.language.code)
                            },
                            onCancelSos = { id -> viewModel.updateSosNotesOrCancel(id, null, true) },
                            onVoiceError = { viewModel.reportActionError(it) },
                            onSignInClick = onSignInClick
                        )

                        CitizenTab.MISSING_PERSON -> CitizenMissingPersonTab(
                            session = session,
                            strings = strings,
                            cases = myMissingPersons,
                            gpsLat = formState.gpsReading?.latitude,
                            gpsLng = formState.gpsReading?.longitude,
                            bandwidthTier = session.networkStatus.tier,
                            onCaptureGps = {
                                if (LocationService.hasPermission(context)) {
                                    viewModel.captureCurrentGps(overwriteManualPin = false)
                                } else {
                                    pendingLiveSharingSosId = null
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            onValidationError = { msg -> viewModel.reportActionError(msg) },
                            onTranscribeVoice = { payload, onComplete ->
                                viewModel.transcribeMissingPersonVoice(payload, session.language.code, onComplete)
                            },
                            onSubmitMissingPerson = { name, age, desc, lat, lng, addr, seen, cloth, phone, info, transcript, vBase64, vDur ->
                                viewModel.submitMissingPerson(
                                    name, age, desc, lat, lng, addr, seen, cloth, phone, info,
                                    voiceTranscript = transcript,
                                    voiceAudioBase64 = vBase64,
                                    voiceDurationSec = vDur
                                )
                            },
                            onSignInClick = onSignInClick
                        )

                        CitizenTab.SHELTERS -> CitizenVerifiedSheltersTab(
                            strings = strings,
                            shelters = verifiedShelters,
                            isLowBandwidth = isLowBandwidth,
                            bandwidthTier = session.networkStatus.tier,
                            citizenLat = formState.gpsReading?.latitude,
                            citizenLng = formState.gpsReading?.longitude,
                            onNavigationUnavailable = { viewModel.reportActionError("No maps app installed on this device.") }
                        )
                    }
                }
            }
        }
    }

    val activeChatSos = mySosReports.firstOrNull { it.id == activeChatSosId }
    if (activeChatSos != null && session.uid != null) {
        CaseChatDialog(
            sos = activeChatSos,
            messages = chatMessages,
            currentUid = session.uid,
            onSend = { msg -> viewModel.sendCaseMessage(activeChatSos, session.displayName.ifBlank { "Citizen" }, msg) },
            onSendVoice = { draft, payload ->
                viewModel.sendCaseVoiceMessage(
                    sos = activeChatSos,
                    senderName = session.displayName.ifBlank { "Citizen" },
                    textDraft = draft,
                    payload = payload,
                    languageCode = session.language.code
                )
            },
            onVoiceError = { viewModel.reportActionError(it) },
            onDismiss = { viewModel.openCaseChat(null) }
        )
    }
}

private fun launchSmsFallback(context: android.content.Context, form: SosFormState): Boolean {
    val lat = form.manualLat.ifBlank { form.gpsReading?.latitude?.toString() ?: "Unknown" }
    val lng = form.manualLng.ifBlank { form.gpsReading?.longitude?.toString() ?: "Unknown" }
    val body = "ASTRA SOS | ${form.disasterType} | People:${form.peopleCount} | Injured:${form.injuredPresent}(${form.injuredCount}) | GPS:$lat,$lng | Needs:${form.assistanceTypes.joinToString(",")} | ${form.nearbyAddress}"
    val intent = Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).apply {
        putExtra("sms_body", body.take(300))
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

@Composable
private fun CitizenHomeDashboard(
    session: AstraSessionState,
    strings: AstraStrings,
    isLowBandwidth: Boolean,
    activeSos: SosReport?,
    assignedTeam: RescueTeam?,
    notificationsCount: Int,
    formState: SosFormState,
    onStartSosWizard: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenMissingPerson: () -> Unit,
    onOpenShelters: () -> Unit,
    onSyncQueueNow: () -> Unit,
    onSignInClick: () -> Unit,
    onSmsFallback: () -> Unit
) {
    // Offline/Queued Banner
    if (session.queuedSosList.isNotEmpty()) {
        Surface(
            color = AstraHighAmberBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AstraHighAmber)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudOff, contentDescription = null, tint = AstraHighAmber)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.queuedBannerTitle}: ${session.queuedSosList.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AstraCharcoal
                    )
                    Text(
                        text = if (session.uid == null) "Sign in with Google when online to transmit." else "Tap Sync to transmit to rescue teams.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraMutedText
                    )
                }
                if (session.uid == null) {
                    TextButton(onClick = onSignInClick) { Text("Sign In") }
                } else {
                    Button(
                        onClick = onSyncQueueNow,
                        enabled = !session.syncInProgress,
                        colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                        modifier = Modifier.testTag("sync_queued_sos_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.syncNowBtn, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    // Main Emergency SOS Action Card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AstraEmergencyRed,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onStartSosWizard)
            .testTag("send_emergency_sos_cta")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.Emergency,
                contentDescription = strings.emergencySosBtn,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.emergencySosBtn,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.emergencySosSub,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }

    // Bandwidth & Signal Adaptive Mode Telemetry Strip
    Surface(
        color = if (isLowBandwidth) AstraHighAmberBg else AstraEmeraldBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isLowBandwidth) AstraHighAmber else AstraEmerald.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                text = "Signal: ${session.networkStatus.transportLabel} (${session.networkStatus.downstreamKbps} kbps) • " +
                    if (isLowBandwidth) "Low-BW Mode (1–64 kbps)" else "Full-Feature Mode (64 kbps–1+ Mbps)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = AstraNavy
            )
            Text(
                text = if (isLowBandwidth) {
                    "Minimal SOS active: Disaster type + Timestamp + Live Map Location."
                } else {
                    "Full SOS active: Voice recording & translation, photo upload, descriptions, and live rescue tracking."
                },
                style = MaterialTheme.typography.labelSmall,
                color = AstraCharcoal
            )
        }
    }

    if (isLowBandwidth) {
        Surface(
            color = AstraCoralSoft,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AstraBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Low-Bandwidth / Offline Survival Mode Active",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AstraNavy
                )
                Text(
                    text = "Heavy photos and long forms are skipped for fast delivery. Send essential Disaster + Timestamp + Map Location, queue locally, or trigger SMS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraCharcoal
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSmsFallback,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_sms_fallback_btn")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.smsFallbackBtn)
                }
            }
        }
    }

    if (activeSos != null) {
        val teamHasGps = assignedTeam != null && (assignedTeam.teamLat != 0.0 || assignedTeam.teamLng != 0.0)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = AstraCardWhite,
            border = BorderStroke(1.5.dp, if (teamHasGps) AstraEmerald else AstraNavy.copy(alpha = 0.25f)),
            modifier = Modifier.clickable(onClick = onOpenRequests)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Emergency: ${activeSos.disasterType}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    PriorityBadge(activeSos.priority, activeSos.priorityScore)
                }
                StatusPill(activeSos.status, strings)
                SosTimelineStepper(activeSos.status, strings)
                if (activeSos.latitude != 0.0 || activeSos.longitude != 0.0) {
                    val trackingPins = buildList {
                        add(
                            MapPin(
                                id = activeSos.id,
                                label = "My SOS (${activeSos.disasterType})",
                                lat = activeSos.latitude,
                                lng = activeSos.longitude,
                                category = MapPinCategory.SOS_CRITICAL,
                                subtitle = activeSos.nearbyAddress
                            )
                        )
                        if (assignedTeam != null && teamHasGps) {
                            add(
                                MapPin(
                                    id = assignedTeam.id,
                                    label = assignedTeam.teamName,
                                    lat = assignedTeam.teamLat,
                                    lng = assignedTeam.teamLng,
                                    category = MapPinCategory.RESCUE_TEAM,
                                    subtitle = "Assigned Rescue Unit (${assignedTeam.contactPhone})"
                                )
                            )
                        }
                    }
                    AstraInteractiveMap(
                        pins = trackingPins,
                        routeStart = if (teamHasGps) assignedTeam!!.teamLat to assignedTeam.teamLng else null,
                        routeEnd = activeSos.latitude to activeSos.longitude,
                        bandwidthTier = session.networkStatus.tier,
                        heightDp = 210,
                        titleOverride = if (teamHasGps) "Live Rescue Tracking: ${assignedTeam!!.teamName}" else "My Active SOS Location"
                    )
                }
            }
        }
    }

    // Secondary Citizen Actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onOpenMissingPerson,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .testTag("home_missing_person_btn")
        ) {
            Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.reportMissingBtn, style = MaterialTheme.typography.labelMedium, maxLines = 2)
        }
        OutlinedButton(
            onClick = onOpenShelters,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .testTag("home_shelters_btn")
        ) {
            Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.safeLocationsBtn, style = MaterialTheme.typography.labelMedium, maxLines = 2)
        }
    }

    OutlinedButton(
        onClick = onOpenRequests,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("home_requests_btn")
    ) {
        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("${strings.myRequestsBtn} ${if (notificationsCount > 0) "($notificationsCount new)" else ""}")
    }

    if (formState.gpsReading != null) {
        Text(
            text = "Last GPS Fix: ${String.format(Locale.US, "%.5f, %.5f", formState.gpsReading.latitude, formState.gpsReading.longitude)} (±${formState.gpsReading.accuracyMeters.toInt()}m)",
            style = MaterialTheme.typography.labelSmall,
            color = AstraMutedText
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SosWizardFlow(
    formState: SosFormState,
    strings: AstraStrings,
    session: AstraSessionState,
    isLowBandwidth: Boolean,
    viewModel: CitizenViewModel,
    onRequestGps: () -> Unit,
    onOpenSmsFallback: () -> Unit
) {
    val totalSteps = if (isLowBandwidth) 2 else 7
    val formattedTimestamp = remember(formState.formTimestampMillis) {
        java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss z", Locale.getDefault())
            .format(java.util.Date(formState.formTimestampMillis))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzePhotoWithGemini(uri)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AstraCardWhite,
        border = BorderStroke(1.dp, AstraBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLowBandwidth) {
                        "Fast Survival SOS (Step ${formState.wizardStep} / 2 • <=64 kbps)"
                    } else {
                        "SOS Step ${formState.wizardStep} / 7 (Full Signal Mode)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = AstraNavy
                )
                TextButton(onClick = { viewModel.setWizardStep(0) }) {
                    Text("Exit Wizard")
                }
            }
            LinearProgressIndicator(
                progress = { (formState.wizardStep.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = AstraEmergencyRed
            )

            Surface(
                color = Color(0xFFF4F7FA),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AstraBorder)
            ) {
                Text(
                    text = "Captured Timestamp: $formattedTimestamp • Signal: ${session.networkStatus.transportLabel} (${session.networkStatus.downstreamKbps} kbps)",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraCharcoal,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            when {
                formState.wizardStep == 1 -> {
                    Text(strings.stepDisasterTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        strings.disasterOptions.forEach { (key, label) ->
                            val selected = formState.disasterType == key
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setDisasterType(key) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AstraEmergencyRed,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                !isLowBandwidth && formState.wizardStep == 2 -> {
                    Text(strings.stepAssistanceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        strings.assistanceOptions.forEach { (key, label) ->
                            val selected = key in formState.assistanceTypes
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.toggleAssistanceType(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                !isLowBandwidth && formState.wizardStep == 3 -> {
                    Text(strings.stepPeopleTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.setPeopleCount(formState.peopleCount - 1) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease people")
                        }
                        Text(
                            text = "${formState.peopleCount}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = AstraNavy
                        )
                        OutlinedButton(
                            onClick = { viewModel.setPeopleCount(formState.peopleCount + 1) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase people")
                        }
                    }
                    OutlinedTextField(
                        value = formState.citizenName,
                        onValueChange = { viewModel.updateContactDetails(it, formState.contactPhone, formState.emergencyContact) },
                        label = { Text("Your Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = formState.contactPhone,
                        onValueChange = { viewModel.updateContactDetails(formState.citizenName, it, formState.emergencyContact) },
                        label = { Text("Callback Phone Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = formState.emergencyContact,
                        onValueChange = { viewModel.updateContactDetails(formState.citizenName, formState.contactPhone, it) },
                        label = { Text("Family / Emergency Contact (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                !isLowBandwidth && formState.wizardStep == 4 -> {
                    Text(strings.stepInjuredTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("YES" to strings.yes, "NO" to strings.no, "UNSURE" to strings.notSure).forEach { (code, label) ->
                            FilterChip(
                                selected = formState.injuredPresent == code,
                                onClick = { viewModel.setInjuredState(code, if (code == "NO") 0 else maxOf(1L, formState.injuredCount), formState.urgentInjuryNotes) },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (formState.injuredPresent != "NO") {
                        Text(strings.injuredCountLabel, style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.setInjuredState(formState.injuredPresent, formState.injuredCount - 1, formState.urgentInjuryNotes) },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Default.Remove, contentDescription = "Decrease injured") }
                            Text("${formState.injuredCount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = { viewModel.setInjuredState(formState.injuredPresent, formState.injuredCount + 1, formState.urgentInjuryNotes) },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Default.Add, contentDescription = "Increase injured") }
                        }
                        OutlinedTextField(
                            value = formState.urgentInjuryNotes,
                            onValueChange = { viewModel.setInjuredState(formState.injuredPresent, formState.injuredCount, it) },
                            label = { Text("Urgent medical notes (bleeding, unconscious, trapped)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VoiceMessageRecorderControl(
                            tagPrefix = "sos_step4_injury",
                            promptLabel = "Or record a voice message about injuries instead of typing",
                            buttonLabel = strings.recordVoiceMsgBtn,
                            stopLabel = strings.stopVoiceMsgBtn,
                            attachedHint = strings.voiceAttachedHint,
                            transcribingLabel = strings.transcribingVoiceLabel,
                            attachedBase64 = formState.voiceAudioBase64,
                            attachedDurationSec = formState.voiceDurationSec,
                            transcribing = formState.transcribingVoice,
                            onVoiceRecorded = { payload ->
                                viewModel.attachSosVoiceNote(payload, "injury", session.language.code)
                            },
                            onClearAttached = { viewModel.clearSosVoiceNote() },
                            onError = { viewModel.reportActionError(it) }
                        )
                    }
                }

                !isLowBandwidth && formState.wizardStep == 5 -> {
                    Text(strings.stepVulnerableTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        strings.vulnerableOptions.forEach { (key, label) ->
                            FilterChip(
                                selected = key in formState.vulnerableGroups,
                                onClick = { viewModel.toggleVulnerableGroup(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                !isLowBandwidth && formState.wizardStep == 6 -> {
                    Text(strings.stepDetailsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = formState.additionalNotes,
                        onValueChange = { viewModel.setDetails(it, formState.voiceTranscript, formState.photoSummary) },
                        label = { Text("Situation details (optional if sending a voice message)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )

                    VoiceMessageRecorderControl(
                        tagPrefix = "sos_step6_details",
                        promptLabel = "Tap to speak & send an emergency voice message instead of writing (supports voice-to-text translation)",
                        buttonLabel = strings.recordVoiceMsgBtn,
                        stopLabel = strings.stopVoiceMsgBtn,
                        attachedHint = strings.voiceAttachedHint,
                        transcribingLabel = strings.transcribingVoiceLabel,
                        attachedBase64 = formState.voiceAudioBase64,
                        attachedDurationSec = formState.voiceDurationSec,
                        transcribing = formState.transcribingVoice,
                        onVoiceRecorded = { payload ->
                            viewModel.attachSosVoiceNote(payload, "details", session.language.code)
                        },
                        onClearAttached = { viewModel.clearSosVoiceNote() },
                        onError = { viewModel.reportActionError(it) }
                    )

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_picker_button")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.attachPhotoBtn, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }

                    if (formState.voiceTranscript.isNotBlank()) {
                        OutlinedTextField(
                            value = formState.voiceTranscript,
                            onValueChange = { viewModel.setDetails(formState.additionalNotes, it, formState.photoSummary) },
                            label = { Text("Voice Transcript (Review & edit before sending)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }

                    if (formState.analyzingPhoto) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing attached photo via Gemini...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!formState.photoUriString.isNullOrBlank()) {
                        AsyncImage(
                            model = formState.photoUriString,
                            contentDescription = "Attached SOS evidence photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(120.dp)
                        )
                    }
                    if (formState.photoSummary.isNotBlank()) {
                        OutlinedTextField(
                            value = formState.photoSummary,
                            onValueChange = { viewModel.setDetails(formState.additionalNotes, formState.voiceTranscript, it) },
                            label = { Text("Photo Hazard Summary") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                (isLowBandwidth && formState.wizardStep >= 2) || (!isLowBandwidth && formState.wizardStep >= 7) -> {
                    Text(strings.stepLocationTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onRequestGps,
                        colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("capture_gps_button")
                    ) {
                        Icon(Icons.Default.GpsFixed, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (formState.gpsLoading) "Fetching GPS Fix..." else strings.captureGpsBtn)
                    }
                    if (!formState.gpsError.isNullOrBlank()) {
                        Text(formState.gpsError, color = AstraEmergencyRed, style = MaterialTheme.typography.bodySmall)
                    }

                    val keptLat = formState.manualLat.toDoubleOrNull() ?: formState.gpsReading?.latitude
                    val keptLng = formState.manualLng.toDoubleOrNull() ?: formState.gpsReading?.longitude
                    val pickerPins = remember(keptLat, keptLng) {
                        if (keptLat != null && keptLng != null && (keptLat != 0.0 || keptLng != 0.0)) {
                            listOf(
                                MapPin(
                                    id = "citizen_kept_pin",
                                    label = "Kept Location",
                                    lat = keptLat,
                                    lng = keptLng,
                                    category = MapPinCategory.CITIZEN_KEPT
                                )
                            )
                        } else emptyList()
                    }
                    AstraInteractiveMap(
                        pins = pickerPins,
                        bandwidthTier = session.networkStatus.tier,
                        heightDp = 240,
                        titleOverride = "Pin / Keep Location on Real Map",
                        onLocationPicked = { pickedLat, pickedLng ->
                            viewModel.pickMapLocation(pickedLat, pickedLng)
                        }
                    )
                    if (keptLat != null && keptLng != null) {
                        Surface(
                            color = AstraEmeraldBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AstraEmerald.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Kept for Rescue Team: ${String.format(Locale.US, "%.5f, %.5f", keptLat, keptLng)}" +
                                    if (formState.manualLocationPinned) " (Pinned on map)" else " (GPS fix)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AstraEmerald,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = formState.manualLat,
                            onValueChange = { viewModel.setLocationInput(it, formState.manualLng, formState.nearbyAddress, formState.locationSharingEnabled) },
                            label = { Text("Latitude") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = formState.manualLng,
                            onValueChange = { viewModel.setLocationInput(formState.manualLat, it, formState.nearbyAddress, formState.locationSharingEnabled) },
                            label = { Text("Longitude") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!isLowBandwidth) {
                        OutlinedTextField(
                            value = formState.nearbyAddress,
                            onValueChange = { viewModel.setLocationInput(formState.manualLat, formState.manualLng, it, formState.locationSharingEnabled) },
                            label = { Text(strings.manualAddressHint) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VoiceMessageRecorderControl(
                            tagPrefix = "sos_step7_location",
                            promptLabel = "Or speak nearby landmarks / floor details instead of typing address",
                            buttonLabel = strings.recordVoiceMsgBtn,
                            stopLabel = strings.stopVoiceMsgBtn,
                            attachedHint = strings.voiceAttachedHint,
                            transcribingLabel = strings.transcribingVoiceLabel,
                            attachedBase64 = formState.voiceAudioBase64,
                            attachedDurationSec = formState.voiceDurationSec,
                            transcribing = formState.transcribingVoice,
                            onVoiceRecorded = { payload ->
                                viewModel.attachSosVoiceNote(payload, "location", session.language.code)
                            },
                            onClearAttached = { viewModel.clearSosVoiceNote() },
                            onError = { viewModel.reportActionError(it) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = formState.locationSharingEnabled,
                            onCheckedChange = { viewModel.setLocationInput(formState.manualLat, formState.manualLng, formState.nearbyAddress, it) }
                        )
                        Text(strings.liveSharingLabel, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(strings.gpsDisclaimer, style = MaterialTheme.typography.labelSmall, color = AstraMutedText)

                    if (!formState.submitError.isNullOrBlank()) {
                        Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(8.dp)) {
                            Text(formState.submitError, color = AstraEmergencyRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }

                    Button(
                        onClick = { viewModel.submitSos(saveToOfflineQueue = false) },
                        enabled = !formState.submitting,
                        colors = ButtonDefaults.buttonColors(containerColor = AstraEmergencyRed),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_sos_final_button")
                    ) {
                        if (formState.submitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text(strings.submitSosBtn, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.submitSos(saveToOfflineQueue = true, queueStatus = "QUEUED") },
                        enabled = !formState.submitting,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("queue_sos_offline_button")
                    ) {
                        Text(strings.queueOfflineBtn)
                    }

                    OutlinedButton(
                        onClick = onOpenSmsFallback,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.smsFallbackBtn)
                    }
                }
            }

            // Navigation row inside wizard
            if (formState.wizardStep < totalSteps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setWizardStep(formState.wizardStep - 1) },
                        modifier = Modifier.height(48.dp)
                    ) { Text(strings.backBtn) }
                    Button(
                        onClick = { viewModel.setWizardStep(formState.wizardStep + 1) },
                        colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                        modifier = Modifier.height(48.dp).testTag("wizard_next_btn")
                    ) { Text(strings.nextBtn) }
                }
            } else {
                OutlinedButton(
                    onClick = { viewModel.setWizardStep(formState.wizardStep - 1) },
                    modifier = Modifier.height(48.dp)
                ) { Text(strings.backBtn) }
            }
        }
    }
}

@Composable
private fun CitizenRequestsTab(
    session: AstraSessionState,
    strings: AstraStrings,
    sosList: List<SosReport>,
    assignedTeam: RescueTeam?,
    liveSharingSosId: String?,
    onSyncQueueNow: () -> Unit,
    onDeleteQueuedItem: (String) -> Unit,
    onToggleLiveSharing: (String, Boolean) -> Unit,
    onOpenChat: (String) -> Unit,
    onUpdateNotes: (String, String) -> Unit,
    onUpdateWithVoice: (SosReport, String, com.example.core.audio.VoiceRecordingPayload) -> Unit,
    onCancelSos: (String) -> Unit,
    onVoiceError: (String) -> Unit,
    onSignInClick: () -> Unit
) {
    Text(strings.myRequestsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AstraNavy)

    if (session.uid == null) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sign in with Google to view live cloud status updates and chat with rescue teams.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onSignInClick, colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)) {
                    Text(strings.signInWithGoogle)
                }
            }
        }
    }

    if (session.queuedSosList.isNotEmpty()) {
        Text("Local Offline Queue (${session.queuedSosList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraHighAmber)
        if (session.uid != null) {
            Button(onClick = onSyncQueueNow, colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)) {
                Icon(Icons.Default.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.syncNowBtn)
            }
        }
        session.queuedSosList.forEach { q ->
            Surface(color = AstraHighAmberBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AstraHighAmber)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${q.disasterType} (${q.queueStatus})", fontWeight = FontWeight.Bold, color = AstraCharcoal)
                        val voiceLabel = if (q.voiceAudioBase64.isNotBlank()) " • Voice ${q.voiceDurationSec}s" else ""
                        Text("People: ${q.peopleCount}$voiceLabel • ${String.format(Locale.US, "%.4f, %.4f", q.latitude, q.longitude)}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteQueuedItem(q.localId) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove queued SOS", tint = AstraEmergencyRed)
                    }
                }
            }
        }
    }

    val mappableSos = sosList.filter { (it.latitude != 0.0 || it.longitude != 0.0) && it.status != "CANCELLED" }
    val primaryActiveSos = mappableSos.firstOrNull { it.status !in listOf("CLOSED", "CANCELLED") } ?: mappableSos.firstOrNull()
    val teamHasGps = assignedTeam != null && (assignedTeam.teamLat != 0.0 || assignedTeam.teamLng != 0.0)
    if (primaryActiveSos != null && (primaryActiveSos.assignedTeamId.isNotBlank() && primaryActiveSos.assignedTeamId != "UNASSIGNED")) {
        Surface(
            color = if (teamHasGps) AstraEmeraldBg else Color(0xFFF4F7FA),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (teamHasGps) AstraEmerald else AstraBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (teamHasGps) {
                        val distKm = GeoMath.haversineKm(assignedTeam!!.teamLat, assignedTeam.teamLng, primaryActiveSos.latitude, primaryActiveSos.longitude)
                        val etaMin = GeoMath.estimateRoadTravelMinutes(distKm)
                        "Live Rescue Tracking: ${assignedTeam.teamName} • ${String.format(Locale.US, "%.2f", distKm)} km (~$etaMin min away)"
                    } else {
                        "Assigned Unit: ${primaryActiveSos.assignedTeamName.ifBlank { primaryActiveSos.assignedTeamId }} • Waiting for live team GPS"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (teamHasGps) AstraEmerald else AstraNavy
                )
                if (assignedTeam != null && assignedTeam.contactPhone.isNotBlank()) {
                    Text("Command Contact: ${assignedTeam.contactPhone}", style = MaterialTheme.typography.labelSmall, color = AstraCharcoal)
                }
            }
        }
    }
    if (mappableSos.isNotEmpty()) {
        val mapPins = buildList {
            mappableSos.forEach { sos ->
                add(
                    MapPin(
                        id = sos.id,
                        label = "${sos.disasterType} (${sos.status})",
                        lat = sos.latitude,
                        lng = sos.longitude,
                        category = if (sos.priority == "CRITICAL") MapPinCategory.SOS_CRITICAL else MapPinCategory.SOS_ACTIVE,
                        subtitle = sos.nearbyAddress
                    )
                )
            }
            if (assignedTeam != null && teamHasGps) {
                add(
                    MapPin(
                        id = assignedTeam.id,
                        label = "Rescue: ${assignedTeam.teamName}",
                        lat = assignedTeam.teamLat,
                        lng = assignedTeam.teamLng,
                        category = MapPinCategory.RESCUE_TEAM,
                        subtitle = "Live Assigned Unit • ${assignedTeam.jurisdictionName}"
                    )
                )
            }
        }
        AstraInteractiveMap(
            pins = mapPins,
            routeStart = if (teamHasGps && primaryActiveSos != null) assignedTeam!!.teamLat to assignedTeam.teamLng else null,
            routeEnd = primaryActiveSos?.let { it.latitude to it.longitude },
            bandwidthTier = session.networkStatus.tier,
            heightDp = 240,
            titleOverride = if (teamHasGps) "Live Citizen SOS ↔ Rescue Team Map" else "My SOS Locations Shared with Rescue"
        )
    }

    if (sosList.isEmpty() && session.uid != null) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Text(
                text = "You have no active or past SOS submissions.",
                style = MaterialTheme.typography.bodyMedium,
                color = AstraMutedText,
                modifier = Modifier.padding(16.dp)
            )
        }
    }

    sosList.forEach { sos ->
        var editingNotes by remember(sos.id) { mutableStateOf(sos.additionalNotes) }
        val isActive = sos.status !in listOf("CLOSED", "CANCELLED")
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${sos.disasterType} • ${sos.id.take(8)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
                    PriorityBadge(sos.priority, sos.priorityScore)
                }
                StatusPill(sos.status, strings)
                SosTimelineStepper(sos.status, strings)
                Text(
                    text = "Assigned Team: ${sos.assignedTeamName.ifBlank { sos.assignedTeamId }} • People: ${sos.peopleCount}, Injured: ${sos.injuredCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraCharcoal
                )
                Text(
                    text = "GPS: ${String.format(Locale.US, "%.5f, %.5f", sos.latitude, sos.longitude)} (±${sos.gpsAccuracy.toInt()}m) ${sos.nearbyAddress}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraMutedText
                )
                if (sos.voiceAudioBase64.isNotBlank()) {
                    VoiceAudioPlayerBar(
                        playbackKey = "citizen_sos_${sos.id}",
                        base64Audio = sos.voiceAudioBase64,
                        durationSec = sos.voiceDurationSec,
                        title = "Attached Voice Message",
                        transcript = sos.voiceTranscript,
                        onError = onVoiceError
                    )
                }
                if (sos.assistanceProvided.isNotBlank()) {
                    Text("Assistance Logged: ${sos.assistanceProvided}", style = MaterialTheme.typography.bodySmall, color = AstraEmerald)
                }

                if (isActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Foreground GPS", style = MaterialTheme.typography.labelMedium)
                        Switch(
                            checked = liveSharingSosId == sos.id,
                            onCheckedChange = { onToggleLiveSharing(sos.id, it) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onOpenChat(sos.id) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Case Chat")
                        }
                        OutlinedButton(
                            onClick = { onCancelSos(sos.id) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AstraEmergencyRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.cancelBtn)
                        }
                    }

                    OutlinedTextField(
                        value = editingNotes,
                        onValueChange = { editingNotes = it },
                        label = { Text("Add update note for rescue team") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    VoiceMessageRecorderControl(
                        tagPrefix = "sos_update_${sos.id}",
                        promptLabel = "Or record & send a voice update directly to rescue",
                        buttonLabel = strings.recordVoiceMsgBtn,
                        stopLabel = "Stop & Send Voice Update",
                        attachedHint = strings.voiceAttachedHint,
                        transcribingLabel = strings.transcribingVoiceLabel,
                        attachedBase64 = "",
                        attachedDurationSec = 0L,
                        transcribing = false,
                        onVoiceRecorded = { payload ->
                            onUpdateWithVoice(sos, editingNotes, payload)
                        },
                        onError = onVoiceError
                    )
                    TextButton(onClick = { onUpdateNotes(sos.id, editingNotes) }) {
                        Text("Save Note Update")
                    }
                }
            }
        }
    }
}

@Composable
private fun CitizenMissingPersonTab(
    session: AstraSessionState,
    strings: AstraStrings,
    cases: List<MissingPersonCase>,
    gpsLat: Double?,
    gpsLng: Double?,
    bandwidthTier: BandwidthTier,
    onCaptureGps: () -> Unit,
    onValidationError: (String) -> Unit,
    onTranscribeVoice: (com.example.core.audio.VoiceRecordingPayload, (String?) -> Unit) -> Unit,
    onSubmitMissingPerson: (String, String, String, Double, Double, String, String, String, String, String, String, String, Long) -> Unit,
    onSignInClick: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf(gpsLat?.let { String.format(Locale.US, "%.5f", it) }.orEmpty()) }
    var lngText by remember { mutableStateOf(gpsLng?.let { String.format(Locale.US, "%.5f", it) }.orEmpty()) }
    var address by remember { mutableStateOf("") }
    var lastSeen by remember { mutableStateOf("") }
    var clothing by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var voiceBase64 by remember { mutableStateOf("") }
    var voiceDurationSec by remember { mutableStateOf(0L) }
    var voiceTranscript by remember { mutableStateOf("") }
    var transcribingVoice by remember { mutableStateOf(false) }

    LaunchedEffect(gpsLat, gpsLng) {
        if (latText.isBlank() && lngText.isBlank() && gpsLat != null && gpsLng != null) {
            latText = String.format(Locale.US, "%.5f", gpsLat)
            lngText = String.format(Locale.US, "%.5f", gpsLng)
        }
    }

    Text(strings.missingPersonTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AstraNavy)

    if (session.uid == null) {
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Sign in with Google to file a restricted missing-person case directly with the assigned rescue team.")
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onSignInClick, colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)) {
                    Text(strings.signInWithGoogle)
                }
            }
        }
        return
    }

    Surface(color = AstraCardWhite, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AstraBorder)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceMessageRecorderControl(
                tagPrefix = "missing_person",
                promptLabel = "Speak all details (name, clothing, last seen, landmarks) instead of typing",
                buttonLabel = strings.recordVoiceMsgBtn,
                stopLabel = strings.stopVoiceMsgBtn,
                attachedHint = strings.voiceAttachedHint,
                transcribingLabel = strings.transcribingVoiceLabel,
                attachedBase64 = voiceBase64,
                attachedDurationSec = voiceDurationSec,
                transcribing = transcribingVoice,
                onVoiceRecorded = { payload ->
                    voiceBase64 = payload.base64Audio
                    voiceDurationSec = payload.durationSec
                    transcribingVoice = true
                    onTranscribeVoice(payload) { spoken ->
                        transcribingVoice = false
                        if (!spoken.isNullOrBlank()) {
                            voiceTranscript = if (voiceTranscript.isBlank()) spoken else "$voiceTranscript\n$spoken"
                            if (desc.isBlank()) desc = spoken
                        }
                    }
                },
                onClearAttached = {
                    voiceBase64 = ""
                    voiceDurationSec = 0L
                },
                onError = onValidationError
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Person Name (or Approximate Identifier)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Approximate Age") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Physical Description (or attach voice above)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Last Lat") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Last Lng") }, modifier = Modifier.weight(1f))
                IconButton(onClick = onCaptureGps, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.GpsFixed, contentDescription = "Use current GPS", tint = AstraNavy)
                }
            }
            val mpLat = latText.toDoubleOrNull()
            val mpLng = lngText.toDoubleOrNull()
            AstraInteractiveMap(
                pins = if (mpLat != null && mpLng != null && (mpLat != 0.0 || mpLng != 0.0)) {
                    listOf(MapPin("mp_kept", "Last Seen Pin", mpLat, mpLng, MapPinCategory.MISSING_PERSON))
                } else emptyList(),
                bandwidthTier = bandwidthTier,
                heightDp = 190,
                titleOverride = "Tap Real Map to Keep Last Known Location",
                onLocationPicked = { pLat, pLng ->
                    latText = String.format(Locale.US, "%.5f", pLat)
                    lngText = String.format(Locale.US, "%.5f", pLng)
                    val autoLabel = OfflineMapData.nearestPlaceLabel(pLat, pLng)
                    if (!autoLabel.isNullOrBlank() && (address.isBlank() || address.startsWith("Near ") || address.startsWith("~"))) {
                        address = autoLabel
                    }
                }
            )
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Last Known Location / Address") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = lastSeen, onValueChange = { lastSeen = it }, label = { Text("Date / Time Last Seen") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = clothing, onValueChange = { clothing = it }, label = { Text("Clothing / Distinguishing Marks") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Reporter Contact Phone") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = extra, onValueChange = { extra = it }, label = { Text("Additional Information") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: 0.0
                    val lng = lngText.toDoubleOrNull() ?: 0.0
                    if (desc.trim().length < 3 && voiceBase64.isBlank()) {
                        onValidationError("Please enter a physical description or record a voice message.")
                    } else {
                        onSubmitMissingPerson(name, age, desc, lat, lng, address, lastSeen, clothing, contact, extra, voiceTranscript, voiceBase64, voiceDurationSec)
                        name = ""; age = ""; desc = ""; address = ""; lastSeen = ""; clothing = ""; extra = ""
                        voiceBase64 = ""; voiceDurationSec = 0L; voiceTranscript = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_missing_person_btn")
            ) {
                Text("Submit Missing-Person Report", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (cases.isNotEmpty()) {
        Text("My Reported Cases (${cases.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AstraNavy)
        cases.forEach { mp ->
            Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(mp.personName.ifBlank { "Unnamed Case" }, fontWeight = FontWeight.Bold, color = AstraNavy)
                        StatusPill(mp.status, strings)
                    }
                    Text(mp.description, style = MaterialTheme.typography.bodySmall)
                    if (mp.voiceAudioBase64.isNotBlank()) {
                        VoiceAudioPlayerBar(
                            playbackKey = "citizen_mp_${mp.id}",
                            base64Audio = mp.voiceAudioBase64,
                            durationSec = mp.voiceDurationSec,
                            title = "Attached Voice Message",
                            transcript = mp.voiceTranscript,
                            onError = onValidationError
                        )
                    }
                    if (mp.sightingNotes.isNotBlank()) {
                        Text("Rescue Update: ${mp.sightingNotes}", style = MaterialTheme.typography.bodySmall, color = AstraEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun CitizenVerifiedSheltersTab(
    strings: AstraStrings,
    shelters: List<SafeShelter>,
    isLowBandwidth: Boolean,
    bandwidthTier: BandwidthTier,
    citizenLat: Double?,
    citizenLng: Double?,
    onNavigationUnavailable: () -> Unit
) {
    val context = LocalContext.current
    val offlineRegional = remember(citizenLat, citizenLng) {
        OfflineMapData.offlineRegionalShelters(citizenLat, citizenLng)
    }
    var includeOfflineAtlas by remember(shelters.isEmpty()) { mutableStateOf(true) }
    val displayShelters = remember(shelters, offlineRegional, includeOfflineAtlas) {
        if (shelters.isEmpty() || includeOfflineAtlas) {
            (shelters + offlineRegional).distinctBy { it.name.lowercase(Locale.US) }
        } else {
            shelters
        }
    }

    Text(strings.safeLocationsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AstraNavy)

    Surface(
        color = if (shelters.isEmpty() || isLowBandwidth) AstraHighAmberBg else AstraEmeraldBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (shelters.isEmpty() || isLowBandwidth) AstraHighAmber else AstraEmerald.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (shelters.isEmpty()) {
                    "Offline Safe Zones & Hospitals — Guindy/Anna Univ (20km) & AP"
                } else {
                    "Live Verified Shelters (${shelters.size}) + Offline Safe Zone Atlas"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = AstraNavy
            )
            Text(
                text = "Green markers show Safe Zones (Anna Univ Camp, IIT Madras Safe Zone, King Institute Guindy, VHS Adyar, RGGGH + regional hubs). Tap any green pin or card for details & directions.",
                style = MaterialTheme.typography.labelSmall,
                color = AstraCharcoal
            )
            if (shelters.isNotEmpty()) {
                FilterChip(
                    selected = includeOfflineAtlas,
                    onClick = { includeOfflineAtlas = !includeOfflineAtlas },
                    label = { Text("Include Guindy & Regional Offline Safe Zones (${offlineRegional.size})", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }

    val pins = displayShelters.map {
        MapPin(
            id = it.id,
            label = it.name,
            lat = it.latitude,
            lng = it.longitude,
            category = MapPinCategory.VERIFIED_SHELTER,
            subtitle = "${it.category} (${it.operationalStatus}) • Cap ${it.occupancy}/${it.capacity} • ${it.facilities.ifBlank { it.address }}"
        )
    }
    AstraInteractiveMap(
        pins = pins,
        routeStart = if (citizenLat != null && citizenLng != null && (citizenLat != 0.0 || citizenLng != 0.0)) citizenLat to citizenLng else null,
        routeEnd = displayShelters.firstOrNull()?.let { it.latitude to it.longitude },
        bandwidthTier = bandwidthTier,
        heightDp = 260,
        titleOverride = "Safe Zones & Hospitals (Green Safe Zones — Works Offline)"
    )

    displayShelters.forEach { s ->
        val isOfflineEntry = s.id.startsWith("offline_")
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy, modifier = Modifier.weight(1f))
                    Surface(color = if (isOfflineEntry) AstraHighAmberBg else AstraEmeraldBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = if (isOfflineEntry) "${s.category} • OFFLINE ATLAS" else "${s.category} • ${s.operationalStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOfflineEntry) AstraCharcoal else AstraEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(s.address, style = MaterialTheme.typography.bodySmall, color = AstraCharcoal)
                Text(
                    text = "Occupancy: ${s.occupancy} / ${s.capacity} • Facilities: ${s.facilities.ifBlank { "Verified shelter" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraMutedText
                )
                HorizontalDivider(color = AstraBorder, modifier = Modifier.padding(vertical = 4.dp))
                OutlinedButton(
                    onClick = {
                        val uri = "geo:${s.latitude},${s.longitude}?q=${s.latitude},${s.longitude}(${Uri.encode(s.name)})".toUri()
                        if (runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.isFailure) {
                            onNavigationUnavailable()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Navigate to Location")
                }
            }
        }
    }
}
