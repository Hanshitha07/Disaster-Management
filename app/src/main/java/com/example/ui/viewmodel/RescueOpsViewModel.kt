package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.VoiceRecordingPayload
import com.example.core.location.LocationService
import com.example.core.location.OfflineMapData
import com.example.core.location.RegionalJumpPreset
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.CaseMessage
import com.example.data.model.Jurisdiction
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueDispatch
import com.example.data.model.RescueResource
import com.example.data.model.RescueTeam
import com.example.data.model.SafeShelter
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.model.SosReport
import com.example.data.remote.AstraReportType
import com.example.data.remote.CopernicusStacService
import com.example.data.remote.GeminiAiService
import com.example.data.remote.IsoUtcDate
import com.example.data.remote.NotificationHelper
import com.example.data.remote.PdfReportGenerator
import com.example.data.remote.SatelliteAnalysisMode
import com.example.data.remote.SatellitePipelineResult
import com.example.data.repository.OperationsRepository
import com.example.data.repository.SosRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SatelliteUiState(
    val areaName: String = "Guindy - Anna Univ (20km Radius)",
    val centerLat: String = "13.0109",
    val centerLng: String = "80.2354",
    val radiusKm: String = "20",
    val minLat: String = "12.8800",
    val maxLat: String = "13.1400",
    val minLng: String = "80.1000",
    val maxLng: String = "80.3200",
    val startDate: String = IsoUtcDate.daysAgoIso(30),
    val endDate: String = IsoUtcDate.todayIso(),
    val mode: SatelliteAnalysisMode = SatelliteAnalysisMode.OPTICAL_SAR_FUSION,
    val disasterFocus: String = "Flood extent assessment",
    val opticalWeightPct: Int = 50,
    val autoCloudAdaptive: Boolean = true,
    val aiFusionBrief: String? = null,
    val aiFusionLoading: Boolean = false,
    val loading: Boolean = false,
    val result: SatellitePipelineResult? = null,
    val error: String? = null,
    val showOpticalLayer: Boolean = true,
    val showSarLayer: Boolean = true,
    val showFusionLayer: Boolean = true,
    val savedNotice: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class RescueOpsViewModel(
    application: Application,
    private val uid: String,
    isAdminInitial: Boolean
) : AndroidViewModel(application) {

    private val sosRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { SosRepository(application) }
    private val opsRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { OperationsRepository(application) }
    private val stacService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { CopernicusStacService() }
    private val geminiService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { GeminiAiService() }
    private val locationService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { LocationService(application) }

    private val _isAdmin = MutableStateFlow(isAdminInitial)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _priorityFilter = MutableStateFlow("ALL")
    val priorityFilter: StateFlow<String> = _priorityFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow("ACTIVE")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _activeChatSosId = MutableStateFlow<String?>(null)
    val activeChatSosId: StateFlow<String?> = _activeChatSosId.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _aiSummaryLoading = MutableStateFlow(false)
    val aiSummaryLoading: StateFlow<Boolean> = _aiSummaryLoading.asStateFlow()

    private val _dutyLocationSharing = MutableStateFlow(false)
    val dutyLocationSharing: StateFlow<Boolean> = _dutyLocationSharing.asStateFlow()

    private val _satelliteState = MutableStateFlow(SatelliteUiState())
    val satelliteState: StateFlow<SatelliteUiState> = _satelliteState.asStateFlow()

    private var dutyLocationJob: Job? = null
    private val notifiedIds = mutableSetOf<String>()

    val myRescueTeams: StateFlow<List<RescueTeam>> = flow { emitAll(opsRepo.observeMyRescueTeams(uid)) }
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sosReports: StateFlow<List<SosReport>> = combine(_isAdmin, myRescueTeams) { admin, teams ->
        admin to teams.filter { it.approvalStatus == "APPROVED" }.map { it.id }
    }.flatMapLatest { (admin, approvedTeamIds) ->
        sosRepo.observeRescueSosReports(uid, admin, approvedTeamIds)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val teamResources: StateFlow<List<RescueResource>> = _isAdmin.flatMapLatest { admin ->
        opsRepo.observeTeamResources(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shelters: StateFlow<List<SafeShelter>> = _isAdmin.flatMapLatest { admin ->
        opsRepo.observeManageableShelters(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val verifiedSheltersPublic: StateFlow<List<SafeShelter>> = flow { emitAll(opsRepo.observeVerifiedShelters(uid)) }
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val missingPersons: StateFlow<List<MissingPersonCase>> = combine(_isAdmin, myRescueTeams) { admin, teams ->
        admin to teams.any { it.approvalStatus == "APPROVED" }
    }.flatMapLatest { (admin, hasApproved) ->
        opsRepo.observeRescueMissingPersons(uid, admin, hasApproved)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dispatches: StateFlow<List<RescueDispatch>> = _isAdmin.flatMapLatest { admin ->
        sosRepo.observeDispatches(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val satelliteAnalyses: StateFlow<List<SatelliteAnalysisRecord>> = _isAdmin.flatMapLatest { admin ->
        opsRepo.observeSatelliteAnalyses(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeJurisdictions: StateFlow<List<Jurisdiction>> = _isAdmin.flatMapLatest { admin ->
        opsRepo.observeActiveJurisdictions(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTeamsForAdmin: StateFlow<List<RescueTeam>> = _isAdmin.flatMapLatest { admin ->
        if (admin) {
            opsRepo.observeAllRescueTeamsForAdmin(uid)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = _isAdmin.flatMapLatest { admin ->
        sosRepo.observeAuditLogs(uid, admin)
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = flow { emitAll(sosRepo.observeNotifications(uid)) }
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeChatMessages: StateFlow<List<CaseMessage>> = _activeChatSosId.flatMapLatest { sosId ->
        if (!sosId.isNullOrBlank()) {
            sosRepo.observeCaseMessages(sosId, uid, _isAdmin.value)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            _isAdmin.value = sosRepo.checkIsAdmin()
        }
        viewModelScope.launch {
            notifications.collect { list ->
                list.filter { !it.read && it.id !in notifiedIds }.forEach { notif ->
                    notifiedIds.add(notif.id)
                    NotificationHelper.showEmergencyNotification(
                        context = getApplication(),
                        id = notif.id.hashCode(),
                        title = notif.title,
                        body = notif.message
                    )
                }
            }
        }
    }

    fun syncAdminStatus(isAdmin: Boolean) {
        if (_isAdmin.value != isAdmin) {
            _isAdmin.value = isAdmin
        }
    }

    fun setFilters(priority: String? = null, status: String? = null) {
        if (priority != null) _priorityFilter.value = priority
        if (status != null) _statusFilter.value = status
    }

    fun reportFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun openCaseChat(sosId: String?) {
        _activeChatSosId.value = sosId
    }

    fun sendChatMessage(sos: SosReport, senderName: String, message: String) {
        viewModelScope.launch {
            val role = if (_isAdmin.value) "ADMIN" else "RESCUE_TEAM"
            val res = sosRepo.sendCaseMessage(sos, role, senderName, message)
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun sendVoiceChatMessage(
        sos: SosReport,
        senderName: String,
        textDraft: String,
        payload: VoiceRecordingPayload,
        languageCode: String
    ) {
        viewModelScope.launch {
            val role = if (_isAdmin.value) "ADMIN" else "RESCUE_TEAM"
            val spoken = geminiService.transcribeVoiceMessage(
                audioBytes = payload.rawBytes,
                preferredLanguageCode = languageCode,
                fieldContext = "Rescue responder voice instruction to citizen"
            ).getOrNull().orEmpty().trim()
            val combined = listOf(textDraft.trim(), spoken).filter { it.isNotBlank() }.joinToString("\n")
            val res = sosRepo.sendCaseMessage(
                sos = sos,
                senderRole = role,
                senderName = senderName,
                message = combined,
                voiceAudioBase64 = payload.base64Audio,
                voiceDurationSec = payload.durationSec
            )
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to send voice message."
            }
        }
    }

    fun transcribeCitizenSosVoice(sos: SosReport, preferredLanguageCode: String) {
        if (sos.voiceAudioBase64.isBlank()) return
        viewModelScope.launch {
            _aiSummaryLoading.value = true
            try {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { Base64.decode(sos.voiceAudioBase64, Base64.DEFAULT) }.getOrNull()
                }
                if (bytes == null || bytes.isEmpty()) {
                    _feedbackMessage.value = "Unable to decode citizen voice recording."
                    return@launch
                }
                val res = geminiService.transcribeVoiceMessage(
                    audioBytes = bytes,
                    preferredLanguageCode = preferredLanguageCode,
                    fieldContext = "Citizen SOS emergency voice report (${sos.disasterType})"
                )
                res.onSuccess { transcript ->
                    val saveRes = sosRepo.saveVoiceTranscriptToSos(sos.id, transcript)
                    _feedbackMessage.value = saveRes.fold(
                        onSuccess = { "Voice message transcribed and saved to SOS." },
                        onFailure = { "Transcribed: $transcript" }
                    )
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Voice transcription unavailable."
                }
            } finally {
                _aiSummaryLoading.value = false
            }
        }
    }

    // --- Team Registration & Admin Governance ---

    fun requestTeamRegistration(
        teamName: String,
        village: String,
        ward: String,
        town: String,
        district: String,
        contactPhone: String,
        contactEmail: String
    ) {
        viewModelScope.launch {
            val res = opsRepo.requestRescueTeamRegistration(teamName, village, ward, town, district, contactPhone, contactEmail)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Rescue team registration submitted ($it). Pending Admin approval." },
                onFailure = { it.localizedMessage ?: "Registration failed." }
            )
        }
    }

    fun adminUpdateTeamApproval(team: RescueTeam, newStatus: String) {
        viewModelScope.launch {
            val res = opsRepo.updateTeamApproval(team, newStatus)
            if (res.isSuccess) {
                sosRepo.recordAuditLog("TEAM_$newStatus", "rescueTeams", team.id, "Admin updated ${team.teamName}")
            }
            _feedbackMessage.value = res.fold(
                onSuccess = { "${team.teamName} status set to $newStatus." },
                onFailure = { it.localizedMessage ?: "Update failed." }
            )
        }
    }

    fun adminCreateJurisdiction(
        name: String,
        type: String,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        assignedTeam: RescueTeam?,
        ackTimeoutMinutes: Long
    ) {
        viewModelScope.launch {
            val res = opsRepo.createJurisdiction(name, type, minLat, maxLat, minLng, maxLng, assignedTeam, ackTimeoutMinutes)
            if (res.isSuccess) {
                sosRepo.recordAuditLog("CREATE_JURISDICTION", "jurisdictions", res.getOrNull().orEmpty(), "$name -> ${assignedTeam?.teamName ?: "UNASSIGNED"}")
            }
            _feedbackMessage.value = res.fold(
                onSuccess = { "Jurisdiction $name saved." },
                onFailure = { it.localizedMessage ?: "Failed to save jurisdiction." }
            )
        }
    }

    fun adminAssignSosToTeam(sosId: String, team: RescueTeam, reason: String, currentStatus: String = "") {
        viewModelScope.launch {
            val res = sosRepo.assignSosToTeam(sosId, team, reason, currentStatus)
            _feedbackMessage.value = res.fold(
                onSuccess = { "SOS assigned to ${team.teamName}." },
                onFailure = { it.localizedMessage ?: "Assignment failed." }
            )
        }
    }

    // --- Rescue Operations ---

    fun acceptSos(sos: SosReport, team: RescueTeam?) {
        viewModelScope.launch {
            val res = sosRepo.acceptSosRequest(sos, team)
            _feedbackMessage.value = res.fold(
                onSuccess = { "SOS accepted & citizen notified." },
                onFailure = { it.localizedMessage ?: "Failed to accept SOS." }
            )
        }
    }

    fun dispatchSos(
        sos: SosReport,
        teamId: String,
        personnel: String,
        vehicle: String,
        category: String,
        selectedResourceIds: List<String>,
        dispatchedConfirmed: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val effectiveTeamId = teamId.takeIf { it.isNotBlank() && it != "UNASSIGNED" }
                ?: if (_isAdmin.value) "ADMIN_COMMAND" else {
                    _feedbackMessage.value = "An approved rescue team assignment is required to dispatch."
                    return@launch
                }
            val res = sosRepo.dispatchSosTeam(
                sos = sos,
                teamId = effectiveTeamId,
                personnel = personnel,
                vehicleOrEquipment = vehicle,
                assistanceCategory = category,
                resourceIds = selectedResourceIds,
                dispatchedConfirmed = dispatchedConfirmed,
                notes = notes
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { "Rescue team dispatched & citizen notified." },
                onFailure = { it.localizedMessage ?: "Dispatch failed." }
            )
        }
    }

    fun advanceStage(sos: SosReport, status: String) {
        viewModelScope.launch {
            val res = sosRepo.advanceSosOperationalStage(sos, status)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Case updated to $status." },
                onFailure = { it.localizedMessage ?: "Status update failed." }
            )
        }
    }

    fun completeAndCloseSos(
        sos: SosReport,
        targetStatus: String,
        completedConfirmed: Boolean,
        assistanceProvided: String,
        resourcesConsumed: String,
        remainingNeeds: String,
        overrideReason: String
    ) {
        viewModelScope.launch {
            val res = sosRepo.completeAndCloseSos(
                sos = sos,
                targetStatus = targetStatus,
                completedConfirmed = completedConfirmed,
                assistanceProvided = assistanceProvided,
                resourcesConsumed = resourcesConsumed,
                remainingNeeds = remainingNeeds,
                overrideReason = overrideReason
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { "Case marked $targetStatus." },
                onFailure = { it.localizedMessage ?: "Completion failed." }
            )
        }
    }

    fun overridePriority(sosId: String, newPriority: String, newScore: Long, reason: String) {
        viewModelScope.launch {
            val res = sosRepo.overrideSosPriority(sosId, newPriority, newScore, reason)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Priority updated to $newPriority." },
                onFailure = { it.localizedMessage ?: "Priority override failed." }
            )
        }
    }

    fun generateGeminiSummaryForSos(sos: SosReport, preferredLanguageCode: String) {
        viewModelScope.launch {
            _aiSummaryLoading.value = true
            try {
                val res = geminiService.summarizeSosReport(
                    disasterType = sos.disasterType,
                    assistanceTypes = sos.assistanceTypes,
                    peopleCount = sos.peopleCount,
                    injuredCount = sos.injuredCount,
                    vulnerableGroups = sos.vulnerableGroups,
                    notes = sos.additionalNotes,
                    voiceTranscript = sos.voiceTranscript,
                    preferredLanguageCode = preferredLanguageCode
                )
                res.onSuccess { structured ->
                    val formatted = buildString {
                        append(structured.tacticalSummary)
                        if (structured.immediateActions.isNotEmpty()) {
                            append("\nActions: ")
                            append(structured.immediateActions.joinToString(" | "))
                        }
                    }
                    sosRepo.saveAiSummaryToSos(sos.id, formatted)
                    _feedbackMessage.value = "Gemini tactical summary generated and saved."
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gemini summary unavailable."
                }
            } finally {
                _aiSummaryLoading.value = false
            }
        }
    }

    fun toggleDutyLocationSharing(team: RescueTeam, enable: Boolean) {
        dutyLocationJob?.cancel()
        if (!enable) {
            _dutyLocationSharing.value = false
            viewModelScope.launch {
                opsRepo.updateRescueTeamDutyLocation(team.id, team.teamLat, team.teamLng, false)
            }
            return
        }
        if (!LocationService.hasPermission(getApplication())) {
            _dutyLocationSharing.value = false
            _feedbackMessage.value = "Location permission is required to broadcast duty GPS."
            return
        }
        _dutyLocationSharing.value = true
        dutyLocationJob = viewModelScope.launch {
            locationService.observeForegroundUpdates(12_000L).collect { reading ->
                opsRepo.updateRescueTeamDutyLocation(team.id, reading.latitude, reading.longitude, true)
            }
        }
    }

    // --- Resources, Shelters & Missing Persons ---

    fun addResource(
        team: RescueTeam,
        category: String,
        label: String,
        quantity: Long,
        locationLabel: String,
        lat: Double,
        lng: Double
    ) {
        viewModelScope.launch {
            val res = opsRepo.addRescueResource(team, category, label, quantity, locationLabel, lat, lng)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Resource $label added." },
                onFailure = { it.localizedMessage ?: "Failed to add resource." }
            )
        }
    }

    fun allocateResource(resource: RescueResource, sosId: String, qty: Long) {
        viewModelScope.launch {
            val res = opsRepo.allocateResourceToSos(resource, sosId, qty)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Allocated $qty of ${resource.label}." },
                onFailure = { it.localizedMessage ?: "Allocation failed." }
            )
        }
    }

    fun createShelter(
        team: RescueTeam?,
        name: String,
        category: String,
        address: String,
        lat: Double,
        lng: Double,
        contact: String,
        capacity: Long,
        occupancy: Long,
        status: String,
        facilities: String,
        verified: Boolean
    ) {
        viewModelScope.launch {
            val effectiveTeamId = team?.id ?: "ADMIN_COMMAND"
            val res = opsRepo.createAndPublishShelter(
                teamId = effectiveTeamId,
                name = name,
                category = category,
                address = address,
                latitude = lat,
                longitude = lng,
                contactDetails = contact,
                capacity = capacity,
                occupancy = occupancy,
                operationalStatus = status,
                facilities = facilities,
                verified = verified
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { "Safe shelter published." },
                onFailure = { it.localizedMessage ?: "Failed to publish shelter." }
            )
        }
    }

    fun updateShelter(shelterId: String, occupancy: Long, status: String, verified: Boolean) {
        viewModelScope.launch {
            val res = opsRepo.updateShelterStatus(shelterId, occupancy, status, verified)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Shelter updated." },
                onFailure = { it.localizedMessage ?: "Update failed." }
            )
        }
    }

    fun updateMissingPerson(caseId: String, status: String, notes: String) {
        viewModelScope.launch {
            val res = opsRepo.updateMissingPersonStatus(caseId, status, notes)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Missing-person case updated." },
                onFailure = { it.localizedMessage ?: "Failed to update case." }
            )
        }
    }

    // --- ASTRA Earth Intelligence (Copernicus STAC) ---

    fun updateSatelliteInputs(
        areaName: String? = null,
        minLat: String? = null,
        maxLat: String? = null,
        minLng: String? = null,
        maxLng: String? = null,
        startDate: String? = null,
        endDate: String? = null,
        mode: SatelliteAnalysisMode? = null,
        disasterFocus: String? = null
    ) {
        _satelliteState.update { s ->
            s.copy(
                areaName = areaName ?: s.areaName,
                minLat = minLat ?: s.minLat,
                maxLat = maxLat ?: s.maxLat,
                minLng = minLng ?: s.minLng,
                maxLng = maxLng ?: s.maxLng,
                startDate = startDate ?: s.startDate,
                endDate = endDate ?: s.endDate,
                mode = mode ?: s.mode,
                disasterFocus = disasterFocus ?: s.disasterFocus,
                savedNotice = null
            )
        }
    }

    fun updateCenterRadiusInputs(
        centerLat: String? = null,
        centerLng: String? = null,
        radiusKm: String? = null,
        applyToBounds: Boolean = true
    ) {
        _satelliteState.update { s ->
            val nextCenterLat = centerLat ?: s.centerLat
            val nextCenterLng = centerLng ?: s.centerLng
            val nextRadius = radiusKm ?: s.radiusKm
            val latVal = nextCenterLat.toDoubleOrNull()
            val lngVal = nextCenterLng.toDoubleOrNull()
            val radVal = nextRadius.toDoubleOrNull()?.coerceIn(1.0, 150.0)
            if (applyToBounds && latVal != null && lngVal != null && radVal != null &&
                latVal in -89.0..89.0 && lngVal in -179.0..179.0
            ) {
                val latDelta = radVal / 111.32
                val cosLat = kotlin.math.cos(Math.toRadians(latVal)).coerceAtLeast(0.2)
                val lngDelta = radVal / (111.32 * cosLat)
                s.copy(
                    centerLat = nextCenterLat,
                    centerLng = nextCenterLng,
                    radiusKm = nextRadius,
                    minLat = String.format(java.util.Locale.US, "%.4f", (latVal - latDelta).coerceIn(-89.9, 89.9)),
                    maxLat = String.format(java.util.Locale.US, "%.4f", (latVal + latDelta).coerceIn(-89.9, 89.9)),
                    minLng = String.format(java.util.Locale.US, "%.4f", (lngVal - lngDelta).coerceIn(-179.9, 179.9)),
                    maxLng = String.format(java.util.Locale.US, "%.4f", (lngVal + lngDelta).coerceIn(-179.9, 179.9)),
                    error = null,
                    savedNotice = null,
                    aiFusionBrief = null
                )
            } else {
                s.copy(
                    centerLat = nextCenterLat,
                    centerLng = nextCenterLng,
                    radiusKm = nextRadius,
                    savedNotice = null
                )
            }
        }
    }

    fun setOpticalWeightPct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        _satelliteState.update {
            it.copy(opticalWeightPct = clamped, autoCloudAdaptive = false)
        }
    }

    fun toggleAutoCloudAdaptive(enabled: Boolean) {
        _satelliteState.update { s ->
            val nextOpt = if (enabled && s.result != null) {
                computeAdaptiveOpticalWeight(s.result)
            } else {
                s.opticalWeightPct
            }
            s.copy(autoCloudAdaptive = enabled, opticalWeightPct = nextOpt)
        }
    }

    fun setAoiFromDeviceGps() {
        viewModelScope.launch {
            if (!LocationService.hasPermission(getApplication())) {
                _feedbackMessage.value = "Grant location permission to center satellite AOI on device GPS."
                return@launch
            }
            val reading = locationService.fetchCurrentLocation().getOrNull()
            if (reading == null) {
                _feedbackMessage.value = "Unable to acquire GPS fix right now; enter coordinates manually."
                return@launch
            }
            updateCenterRadiusInputs(
                centerLat = String.format(java.util.Locale.US, "%.5f", reading.latitude),
                centerLng = String.format(java.util.Locale.US, "%.5f", reading.longitude),
                radiusKm = _satelliteState.value.radiusKm.ifBlank { "15" },
                applyToBounds = true
            )
            _satelliteState.update {
                it.copy(areaName = "Device GPS Sector (${String.format(java.util.Locale.US, "%.4f, %.4f", reading.latitude, reading.longitude)})")
            }
        }
    }

    private fun computeAdaptiveOpticalWeight(pipeline: SatellitePipelineResult): Int {
        if (pipeline.sarProducts.isEmpty() && pipeline.opticalProducts.isNotEmpty()) return 85
        if (pipeline.opticalProducts.isEmpty() && pipeline.sarProducts.isNotEmpty()) return 15
        val minCloud = pipeline.opticalProducts.mapNotNull { it.cloudCoverage }.minOrNull()
        return when {
            minCloud == null -> 35
            minCloud > 50.0 -> 15
            minCloud > 25.0 -> 30
            else -> 60
        }
    }

    fun setAoiFromSos(sos: SosReport) {
        val delta = 0.12
        _satelliteState.update {
            it.copy(
                areaName = sos.nearbyAddress.ifBlank { "${sos.disasterType} Zone (${sos.id.take(6)})" },
                centerLat = String.format(java.util.Locale.US, "%.4f", sos.latitude),
                centerLng = String.format(java.util.Locale.US, "%.4f", sos.longitude),
                radiusKm = "13",
                minLat = String.format(java.util.Locale.US, "%.4f", (sos.latitude - delta).coerceIn(-89.0, 89.0)),
                maxLat = String.format(java.util.Locale.US, "%.4f", (sos.latitude + delta).coerceIn(-89.0, 89.0)),
                minLng = String.format(java.util.Locale.US, "%.4f", (sos.longitude - delta).coerceIn(-179.0, 179.0)),
                maxLng = String.format(java.util.Locale.US, "%.4f", (sos.longitude + delta).coerceIn(-179.0, 179.0)),
                aiFusionBrief = null,
                error = null,
                savedNotice = null
            )
        }
    }

    fun runFusionForSos(sos: SosReport) {
        setAoiFromSos(sos)
        _satelliteState.update {
            it.copy(
                mode = SatelliteAnalysisMode.OPTICAL_SAR_FUSION,
                showOpticalLayer = true,
                showSarLayer = true,
                showFusionLayer = true
            )
        }
        runSatelliteAnalysis()
    }

    fun setAoiFromJurisdiction(jur: Jurisdiction) {
        val radApprox = (((jur.maxLat - jur.minLat) * 111.32) / 2.0).coerceIn(1.0, 150.0).toInt()
        _satelliteState.update {
            it.copy(
                areaName = jur.name,
                centerLat = String.format(java.util.Locale.US, "%.4f", jur.centerLat),
                centerLng = String.format(java.util.Locale.US, "%.4f", jur.centerLng),
                radiusKm = radApprox.toString(),
                minLat = String.format(java.util.Locale.US, "%.4f", jur.minLat),
                maxLat = String.format(java.util.Locale.US, "%.4f", jur.maxLat),
                minLng = String.format(java.util.Locale.US, "%.4f", jur.minLng),
                maxLng = String.format(java.util.Locale.US, "%.4f", jur.maxLng),
                aiFusionBrief = null,
                error = null,
                savedNotice = null
            )
        }
    }

    fun runFusionForPreset(preset: RegionalJumpPreset) {
        val radApprox = (((preset.maxLat - preset.minLat) * 111.32) / 2.0).coerceIn(1.0, 150.0).toInt()
        _satelliteState.update {
            it.copy(
                areaName = preset.label,
                centerLat = String.format(java.util.Locale.US, "%.4f", preset.centerLat),
                centerLng = String.format(java.util.Locale.US, "%.4f", preset.centerLng),
                radiusKm = radApprox.toString(),
                minLat = String.format(java.util.Locale.US, "%.4f", preset.minLat),
                maxLat = String.format(java.util.Locale.US, "%.4f", preset.maxLat),
                minLng = String.format(java.util.Locale.US, "%.4f", preset.minLng),
                maxLng = String.format(java.util.Locale.US, "%.4f", preset.maxLng),
                mode = SatelliteAnalysisMode.OPTICAL_SAR_FUSION,
                showOpticalLayer = true,
                showSarLayer = true,
                showFusionLayer = true,
                aiFusionBrief = null,
                error = null,
                savedNotice = null
            )
        }
        runSatelliteAnalysis()
    }

    fun toggleSatelliteLayer(optical: Boolean? = null, sar: Boolean? = null, fusion: Boolean? = null) {
        _satelliteState.update {
            it.copy(
                showOpticalLayer = optical ?: it.showOpticalLayer,
                showSarLayer = sar ?: it.showSarLayer,
                showFusionLayer = fusion ?: it.showFusionLayer
            )
        }
    }

    fun runSatelliteAnalysis() {
        val s = _satelliteState.value
        val minLat = s.minLat.toDoubleOrNull()
        val maxLat = s.maxLat.toDoubleOrNull()
        val minLng = s.minLng.toDoubleOrNull()
        val maxLng = s.maxLng.toDoubleOrNull()
        if (minLat == null || maxLat == null || minLng == null || maxLng == null ||
            minLat >= maxLat || minLng >= maxLng ||
            minLat < -90.0 || maxLat > 90.0 || minLng < -180.0 || maxLng > 180.0
        ) {
            _satelliteState.update { it.copy(error = "Enter valid geographic coordinates (min < max within ±90 / ±180).") }
            return
        }
        val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        val start = s.startDate.trim()
        val end = s.endDate.trim()
        if (!dateRegex.matches(start) || !dateRegex.matches(end) || start > end) {
            _satelliteState.update { it.copy(error = "Enter valid YYYY-MM-DD dates with Start Date <= End Date.") }
            return
        }
        viewModelScope.launch {
            _satelliteState.update { it.copy(loading = true, error = null, savedNotice = null, aiFusionBrief = null) }
            val res = stacService.searchAndAnalyze(
                minLat = minLat,
                maxLat = maxLat,
                minLng = minLng,
                maxLng = maxLng,
                startDate = start,
                endDate = end,
                mode = s.mode,
                disasterFocus = s.disasterFocus
            )
            res.onSuccess { pipeline ->
                _satelliteState.update { cur ->
                    val nextWeight = if (cur.autoCloudAdaptive) computeAdaptiveOpticalWeight(pipeline) else cur.opticalWeightPct
                    cur.copy(loading = false, result = pipeline, opticalWeightPct = nextWeight, error = null)
                }
            }.onFailure { err ->
                val reason = err.localizedMessage ?: "Network offline"
                val offlineBaseline = stacService.buildOfflineBaselineResult(
                    areaName = s.areaName,
                    minLat = minLat,
                    maxLat = maxLat,
                    minLng = minLng,
                    maxLng = maxLng,
                    mode = s.mode,
                    disasterFocus = s.disasterFocus,
                    errorReason = reason
                )
                _satelliteState.update { cur ->
                    val nextWeight = if (cur.autoCloudAdaptive) 35 else cur.opticalWeightPct
                    cur.copy(
                        loading = false,
                        result = offlineBaseline,
                        opticalWeightPct = nextWeight,
                        error = "Live Copernicus STAC offline ($reason) — showing offline Optical+SAR regional baseline."
                    )
                }
            }
        }
    }

    fun generateAiOpticalSarBrief(sosList: List<SosReport>) {
        val s = _satelliteState.value
        val result = s.result ?: run {
            _feedbackMessage.value = "Run Optical + SAR analysis before generating an AI fusion brief."
            return
        }
        viewModelScope.launch {
            _satelliteState.update { it.copy(aiFusionLoading = true) }
            try {
                val activeSosSummary = sosList
                    .filter { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }
                    .take(5)
                    .joinToString(" | ") { sos ->
                        "${sos.disasterType} (${sos.priority}, ${sos.peopleCount}ppl, ${String.format(java.util.Locale.US, "%.4f,%.4f", sos.latitude, sos.longitude)} ${sos.nearbyAddress})"
                    }
                val res = geminiService.generateOpticalSarFusionBrief(
                    areaName = s.areaName,
                    disasterFocus = s.disasterFocus,
                    opticalWeightPct = s.opticalWeightPct,
                    sarWeightPct = 100 - s.opticalWeightPct,
                    opticalCount = result.opticalProducts.size,
                    sarCount = result.sarProducts.size,
                    minCloudPct = result.opticalProducts.mapNotNull { it.cloudCoverage }.minOrNull(),
                    activeSosSummary = activeSosSummary,
                    productIds = result.products.map { it.id }
                )
                res.onSuccess { brief ->
                    _satelliteState.update { it.copy(aiFusionBrief = brief, aiFusionLoading = false) }
                }.onFailure { err ->
                    _satelliteState.update { it.copy(aiFusionLoading = false) }
                    _feedbackMessage.value = err.localizedMessage ?: "Gemini Optical+SAR fusion brief unavailable."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _satelliteState.update { it.copy(aiFusionLoading = false) }
            }
        }
    }

    fun saveSatelliteAnalysis(team: RescueTeam?) {
        val s = _satelliteState.value
        val result = s.result ?: return
        val minLat = s.minLat.toDoubleOrNull() ?: return
        val maxLat = s.maxLat.toDoubleOrNull() ?: return
        val minLng = s.minLng.toDoubleOrNull() ?: return
        val maxLng = s.maxLng.toDoubleOrNull() ?: return

        viewModelScope.launch {
            val saveRes = opsRepo.saveSatelliteAnalysis(
                team = team,
                areaName = s.areaName,
                minLat = minLat,
                maxLat = maxLat,
                minLng = minLng,
                maxLng = maxLng,
                startDate = s.startDate,
                endDate = s.endDate,
                result = result
            )
            _satelliteState.update {
                it.copy(
                    savedNotice = saveRes.fold(
                        onSuccess = { id -> "Saved analysis record ($id) to Firestore." },
                        onFailure = { err -> "Save failed: ${err.localizedMessage}" }
                    )
                )
            }
        }
    }

    fun overrideSatelliteSeverity(analysisId: String, severity: String, reason: String) {
        viewModelScope.launch {
            val res = opsRepo.overrideSatelliteSeverity(analysisId, severity, reason)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Satellite severity override saved." },
                onFailure = { it.localizedMessage ?: "Override failed." }
            )
        }
    }

    // --- PDF Report Generation ---

    fun generatePdfReport(reportType: AstraReportType, areaFilter: String, preparedBy: String): Result<Uri> {
        return PdfReportGenerator.generatePdf(
            context = getApplication(),
            reportType = reportType,
            areaFilter = areaFilter,
            preparedBy = preparedBy,
            sosList = sosReports.value,
            resources = teamResources.value,
            missingPersons = missingPersons.value,
            satelliteAnalyses = satelliteAnalyses.value
        )
    }

    fun downloadPdfToDevice(reportType: AstraReportType, areaFilter: String, preparedBy: String): Result<String> {
        return PdfReportGenerator.savePdfToDownloads(
            context = getApplication(),
            reportType = reportType,
            areaFilter = areaFilter,
            preparedBy = preparedBy,
            sosList = sosReports.value,
            resources = teamResources.value,
            missingPersons = missingPersons.value,
            satelliteAnalyses = satelliteAnalyses.value
        )
    }

    override fun onCleared() {
        super.onCleared()
        dutyLocationJob?.cancel()
    }
}
