package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.VoiceRecordingPayload
import com.example.core.location.GpsReading
import com.example.core.location.LocationService
import com.example.core.location.OfflineMapData
import com.example.data.local.AstraLocalDatabase
import com.example.data.local.QueuedSosEntity
import com.example.data.model.AppNotification
import com.example.data.model.CaseMessage
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueTeam
import com.example.data.model.SafeShelter
import com.example.data.model.SosReport
import com.example.data.remote.GeminiAiService
import com.example.data.remote.NotificationHelper
import com.example.data.repository.OperationsRepository
import com.example.data.repository.SosRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.withContext
import java.util.UUID

data class SosFormState(
    val wizardStep: Int = 0, // 0 = Home dashboard, 1..7 = A..G/H steps
    val citizenName: String = "",
    val contactPhone: String = "",
    val emergencyContact: String = "",
    val disasterType: String = "Flood",
    val assistanceTypes: Set<String> = setOf("Rescue / evacuation"),
    val peopleCount: Long = 1L,
    val injuredPresent: String = "NO", // YES, NO, UNSURE
    val injuredCount: Long = 0L,
    val urgentInjuryNotes: String = "",
    val vulnerableGroups: Set<String> = emptySet(),
    val additionalNotes: String = "",
    val voiceTranscript: String = "",
    val voiceAudioBase64: String = "",
    val voiceDurationSec: Long = 0L,
    val transcribingVoice: Boolean = false,
    val photoSummary: String = "",
    val photoUriString: String? = null,
    val analyzingPhoto: Boolean = false,
    val gpsReading: GpsReading? = null,
    val manualLat: String = "",
    val manualLng: String = "",
    val manualLocationPinned: Boolean = false,
    val nearbyAddress: String = "",
    val locationSharingEnabled: Boolean = true,
    val gpsLoading: Boolean = false,
    val gpsError: String? = null,
    val submitting: Boolean = false,
    val submitError: String? = null,
    val submitSuccessId: String? = null,
    val formTimestampMillis: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
class CitizenViewModel(
    application: Application,
    private val uid: String?
) : AndroidViewModel(application) {

    private val sosRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { SosRepository(application) }
    private val opsRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { OperationsRepository(application) }
    private val locationService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { LocationService(application) }
    private val geminiService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { GeminiAiService() }
    private val queuedDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AstraLocalDatabase.getInstance(application).queuedSosDao()
    }

    private val _formState = MutableStateFlow(SosFormState())
    val formState: StateFlow<SosFormState> = _formState.asStateFlow()

    private val _liveSharingSosId = MutableStateFlow<String?>(null)
    val liveSharingSosId: StateFlow<String?> = _liveSharingSosId.asStateFlow()

    private val _activeChatSosId = MutableStateFlow<String?>(null)
    val activeChatSosId: StateFlow<String?> = _activeChatSosId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var liveLocationJob: Job? = null
    private val notifiedIds = mutableSetOf<String>()

    val mySosReports: StateFlow<List<SosReport>> = if (uid != null) {
        flow { emitAll(sosRepo.observeCitizenSosReports(uid)) }
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val assignedRescueTeam: StateFlow<RescueTeam?> = mySosReports
        .flatMapLatest { reports ->
            val activeTeamId = reports
                .firstOrNull {
                    it.status !in listOf("CLOSED", "CANCELLED") &&
                        it.assignedTeamId.isNotBlank() &&
                        it.assignedTeamId != "UNASSIGNED"
                }
                ?.assignedTeamId
            if (uid != null && !activeTeamId.isNullOrBlank()) {
                opsRepo.observeRescueTeam(activeTeamId)
            } else {
                flowOf(null)
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val verifiedShelters: StateFlow<List<SafeShelter>> = if (uid != null) {
        flow { emitAll(opsRepo.observeVerifiedShelters(uid)) }
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val myMissingPersons: StateFlow<List<MissingPersonCase>> = if (uid != null) {
        flow { emitAll(opsRepo.observeCitizenMissingPersons(uid)) }
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val notifications: StateFlow<List<AppNotification>> = if (uid != null) {
        flow { emitAll(sosRepo.observeNotifications(uid)) }
            .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val activeChatMessages: StateFlow<List<CaseMessage>> = _activeChatSosId.flatMapLatest { sosId ->
        if (uid != null && !sosId.isNullOrBlank()) {
            sosRepo.observeCaseMessages(sosId, uid, isAdmin = false)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (uid != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val displayName = Firebase.auth.currentUser?.displayName.orEmpty()
                if (displayName.isNotBlank()) {
                    _formState.update { state ->
                        if (state.citizenName.isBlank()) state.copy(citizenName = displayName) else state
                    }
                }
            }
            viewModelScope.launch(Dispatchers.IO) {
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
            viewModelScope.launch {
                mySosReports.collect { reports ->
                    val sharingId = _liveSharingSosId.value ?: return@collect
                    val current = reports.firstOrNull { it.id == sharingId }
                    if (current != null && current.status in listOf("CLOSED", "CANCELLED")) {
                        liveLocationJob?.cancel()
                        liveLocationJob = null
                        _liveSharingSosId.value = null
                    }
                }
            }
        }
    }

    // --- Wizard Form State Updates (preserved across language switches) ---

    fun setWizardStep(step: Int) {
        _formState.update {
            it.copy(
                wizardStep = step,
                submitError = null,
                submitSuccessId = null,
                formTimestampMillis = if (it.wizardStep == 0 && step > 0) System.currentTimeMillis() else it.formTimestampMillis
            )
        }
    }

    fun updateContactDetails(name: String, phone: String, emergencyContact: String) {
        _formState.update { it.copy(citizenName = name, contactPhone = phone, emergencyContact = emergencyContact) }
    }

    fun setDisasterType(type: String) {
        _formState.update { it.copy(disasterType = type) }
    }

    fun toggleAssistanceType(type: String) {
        _formState.update { state ->
            val next = state.assistanceTypes.toMutableSet()
            if (type in next) {
                if (next.size > 1) next.remove(type)
            } else {
                next.add(type)
            }
            state.copy(assistanceTypes = next)
        }
    }

    fun setPeopleCount(count: Long) {
        _formState.update { it.copy(peopleCount = count.coerceIn(1L, 10000L)) }
    }

    fun setInjuredState(present: String, count: Long, notes: String) {
        _formState.update {
            it.copy(
                injuredPresent = present,
                injuredCount = if (present == "NO") 0L else count.coerceIn(0L, 10000L),
                urgentInjuryNotes = notes
            )
        }
    }

    fun toggleVulnerableGroup(group: String) {
        _formState.update { state ->
            val next = state.vulnerableGroups.toMutableSet()
            if (group in next) next.remove(group) else next.add(group)
            state.copy(vulnerableGroups = next)
        }
    }

    fun setDetails(notes: String, voiceTranscript: String, photoSummary: String) {
        _formState.update {
            it.copy(additionalNotes = notes, voiceTranscript = voiceTranscript, photoSummary = photoSummary)
        }
    }

    fun appendVoiceTranscript(transcript: String) {
        if (transcript.isBlank()) return
        _formState.update { state ->
            val merged = if (state.voiceTranscript.isBlank()) transcript.trim()
            else "${state.voiceTranscript}\n${transcript.trim()}"
            state.copy(voiceTranscript = merged)
        }
    }

    fun attachSosVoiceNote(
        payload: VoiceRecordingPayload,
        targetField: String, // "injury", "details", "location"
        languageCode: String
    ) {
        _formState.update {
            it.copy(
                voiceAudioBase64 = payload.base64Audio,
                voiceDurationSec = payload.durationSec,
                transcribingVoice = true
            )
        }
        val fieldContext = when (targetField) {
            "injury" -> "Urgent medical and injury condition notes"
            "location" -> "Nearby address, road, or landmark details"
            else -> "Emergency situation details, water depth, floor level, or access hazards"
        }
        viewModelScope.launch {
            val res = geminiService.transcribeVoiceMessage(
                audioBytes = payload.rawBytes,
                preferredLanguageCode = languageCode,
                fieldContext = fieldContext
            )
            res.onSuccess { text ->
                _formState.update { state ->
                    val labeled = when (targetField) {
                        "injury" -> "Injury voice: $text"
                        "location" -> "Location voice: $text"
                        else -> text
                    }
                    val mergedTranscript = if (state.voiceTranscript.isBlank()) labeled
                    else "${state.voiceTranscript}\n$labeled"

                    val nextInjuryNotes = if (targetField == "injury") {
                        if (state.urgentInjuryNotes.isBlank()) text else "${state.urgentInjuryNotes}\n$text"
                    } else state.urgentInjuryNotes

                    val nextAddress = if (targetField == "location") {
                        if (state.nearbyAddress.isBlank()) text.take(260) else "${state.nearbyAddress}, ${text.take(180)}"
                    } else state.nearbyAddress

                    state.copy(
                        urgentInjuryNotes = nextInjuryNotes,
                        nearbyAddress = nextAddress,
                        voiceTranscript = mergedTranscript,
                        transcribingVoice = false
                    )
                }
                _actionMessage.value = "Voice message attached (${payload.durationSec}s) & transcribed."
            }.onFailure {
                _formState.update { it.copy(transcribingVoice = false) }
                _actionMessage.value = "Voice message attached (${payload.durationSec}s audio will be sent even without transcription)."
            }
        }
    }

    fun clearSosVoiceNote() {
        _formState.update {
            it.copy(
                voiceAudioBase64 = "",
                voiceDurationSec = 0L,
                transcribingVoice = false
            )
        }
    }

    fun setLocationInput(manualLat: String, manualLng: String, nearbyAddress: String, sharingEnabled: Boolean) {
        _formState.update { state ->
            val coordsEdited = manualLat != state.manualLat || manualLng != state.manualLng
            state.copy(
                manualLat = manualLat,
                manualLng = manualLng,
                nearbyAddress = nearbyAddress,
                manualLocationPinned = if (coordsEdited) true else state.manualLocationPinned,
                locationSharingEnabled = if (coordsEdited) false else sharingEnabled
            )
        }
    }

    fun pickMapLocation(lat: Double, lng: Double) {
        val autoLabel = OfflineMapData.nearestPlaceLabel(lat, lng)
        _formState.update { state ->
            val canAutoFillAddress = state.nearbyAddress.isBlank() ||
                state.nearbyAddress.startsWith("Near ") ||
                state.nearbyAddress.startsWith("~")
            state.copy(
                manualLat = String.format(java.util.Locale.US, "%.6f", lat.coerceIn(-85.0, 85.0)),
                manualLng = String.format(java.util.Locale.US, "%.6f", lng.coerceIn(-180.0, 180.0)),
                nearbyAddress = if (canAutoFillAddress && !autoLabel.isNullOrBlank()) autoLabel else state.nearbyAddress,
                manualLocationPinned = true,
                locationSharingEnabled = false,
                gpsError = null
            )
        }
    }

    fun captureCurrentGps(overwriteManualPin: Boolean = true) {
        viewModelScope.launch {
            _formState.update { it.copy(gpsLoading = true, gpsError = null) }
            val result = locationService.fetchCurrentLocation()
            result.onSuccess { reading ->
                val autoLabel = OfflineMapData.nearestPlaceLabel(reading.latitude, reading.longitude)
                _formState.update { state ->
                    val keepManual = !overwriteManualPin && state.manualLocationPinned
                    val canAutoFillAddress = !keepManual && (
                        state.nearbyAddress.isBlank() ||
                            state.nearbyAddress.startsWith("Near ") ||
                            state.nearbyAddress.startsWith("~")
                        )
                    state.copy(
                        gpsReading = reading,
                        manualLat = if (keepManual) state.manualLat else String.format(java.util.Locale.US, "%.6f", reading.latitude),
                        manualLng = if (keepManual) state.manualLng else String.format(java.util.Locale.US, "%.6f", reading.longitude),
                        nearbyAddress = if (canAutoFillAddress && !autoLabel.isNullOrBlank()) autoLabel else state.nearbyAddress,
                        manualLocationPinned = if (keepManual) true else false,
                        locationSharingEnabled = if (keepManual) state.locationSharingEnabled else true,
                        gpsLoading = false,
                        gpsError = null
                    )
                }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        gpsLoading = false,
                        gpsError = err.localizedMessage ?: "Unable to capture GPS fix."
                    )
                }
            }
        }
    }

    fun analyzePhotoWithGemini(uri: Uri) {
        viewModelScope.launch {
            _formState.update { it.copy(photoUriString = uri.toString(), analyzingPhoto = true) }
            val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri, 1024) }
            if (bitmap == null) {
                _formState.update {
                    it.copy(analyzingPhoto = false, photoSummary = "Photo attached (unable to decode preview for AI summary).")
                }
                _actionMessage.value = "Photo attached, but could not decode preview for AI hazard analysis."
                return@launch
            }
            val result = geminiService.analyzeEvidencePhoto(bitmap, _formState.value.disasterType)
            result.onFailure { err ->
                _actionMessage.value = "Photo attached; Gemini analysis unavailable (${err.localizedMessage ?: "offline"})."
            }
            _formState.update { state ->
                state.copy(
                    analyzingPhoto = false,
                    photoSummary = result.getOrElse { err ->
                        "Photo attached (AI analysis skipped: ${err.localizedMessage ?: "offline"})"
                    }
                )
            }
        }
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val cr = getApplication<Application>().contentResolver
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, optsBounds) }
            var sampleSize = 1
            while (optsBounds.outWidth / sampleSize > maxDim || optsBounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveEffectiveCoordinates(): Triple<Double, Double, Double>? {
        val state = _formState.value
        val parsedLat = state.manualLat.toDoubleOrNull()
        val parsedLng = state.manualLng.toDoubleOrNull()
        if (parsedLat != null && parsedLng != null && parsedLat in -90.0..90.0 && parsedLng in -180.0..180.0) {
            val acc = if (state.gpsReading != null &&
                kotlin.math.abs(state.gpsReading.latitude - parsedLat) < 0.0001 &&
                kotlin.math.abs(state.gpsReading.longitude - parsedLng) < 0.0001
            ) state.gpsReading.accuracyMeters.toDouble() else 0.0
            return Triple(parsedLat, parsedLng, acc)
        }
        val gps = state.gpsReading ?: return null
        return Triple(gps.latitude, gps.longitude, gps.accuracyMeters.toDouble())
    }

    fun submitSos(saveToOfflineQueue: Boolean, queueStatus: String = "QUEUED") {
        val state = _formState.value
        val coords = resolveEffectiveCoordinates()
        if (coords == null) {
            _formState.update {
                it.copy(submitError = "Please capture live GPS or enter valid latitude/longitude coordinates before sending SOS.")
            }
            return
        }
        viewModelScope.launch {
            _formState.update { it.copy(submitting = true, submitError = null) }
            if (saveToOfflineQueue || uid == null) {
                val localId = "LOCAL-${UUID.randomUUID().toString().take(8)}"
                queuedDao.upsert(
                    QueuedSosEntity(
                        localId = localId,
                        citizenName = state.citizenName,
                        contactPhone = state.contactPhone,
                        emergencyContact = state.emergencyContact,
                        disasterType = state.disasterType,
                        assistanceTypesCsv = state.assistanceTypes.joinToString("|"),
                        peopleCount = state.peopleCount,
                        injuredPresent = state.injuredPresent,
                        injuredCount = state.injuredCount,
                        urgentInjuryNotes = state.urgentInjuryNotes,
                        vulnerableGroupsCsv = state.vulnerableGroups.joinToString("|"),
                        additionalNotes = state.additionalNotes,
                        voiceTranscript = state.voiceTranscript,
                        voiceAudioBase64 = state.voiceAudioBase64,
                        voiceDurationSec = state.voiceDurationSec,
                        photoSummary = state.photoSummary,
                        latitude = coords.first,
                        longitude = coords.second,
                        gpsAccuracy = coords.third,
                        nearbyAddress = state.nearbyAddress,
                        locationSharingEnabled = state.locationSharingEnabled,
                        queueStatus = queueStatus
                    )
                )
                _formState.update {
                    it.copy(
                        submitting = false,
                        submitSuccessId = localId,
                        wizardStep = 0
                    )
                }
                _actionMessage.value = if (uid == null) {
                    "SOS saved to offline queue ($localId). Sign in with Google when online to transmit."
                } else {
                    "SOS queued locally ($localId) and will sync once connection is ready."
                }
                return@launch
            }

            val res = sosRepo.submitSosReport(
                citizenName = state.citizenName,
                contactPhone = state.contactPhone,
                emergencyContact = state.emergencyContact,
                disasterType = state.disasterType,
                assistanceTypes = state.assistanceTypes.toList(),
                peopleCount = state.peopleCount,
                injuredPresent = state.injuredPresent,
                injuredCount = state.injuredCount,
                urgentInjuryNotes = state.urgentInjuryNotes,
                vulnerableGroups = state.vulnerableGroups.toList(),
                additionalNotes = state.additionalNotes,
                voiceTranscript = state.voiceTranscript,
                voiceAudioBase64 = state.voiceAudioBase64,
                voiceDurationSec = state.voiceDurationSec,
                photoSummary = state.photoSummary,
                aiSummary = "",
                latitude = coords.first,
                longitude = coords.second,
                gpsAccuracy = coords.third,
                nearbyAddress = state.nearbyAddress,
                locationSharingEnabled = state.locationSharingEnabled
            )
            res.onSuccess { sosId ->
                _formState.update {
                    it.copy(
                        submitting = false,
                        submitSuccessId = sosId,
                        wizardStep = 0
                    )
                }
                _actionMessage.value = "SOS transmitted ($sosId). Rescue teams notified."
                if (state.locationSharingEnabled) {
                    startLiveForegroundSharing(sosId)
                }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        submitting = false,
                        submitError = err.localizedMessage ?: "SOS transmission failed. Save to offline queue instead."
                    )
                }
            }
        }
    }

    fun startLiveForegroundSharing(sosId: String) {
        if (uid == null) return
        if (!LocationService.hasPermission(getApplication())) {
            _actionMessage.value = "Location permission is required for live GPS sharing."
            return
        }
        liveLocationJob?.cancel()
        _liveSharingSosId.value = sosId
        liveLocationJob = viewModelScope.launch {
            locationService.observeForegroundUpdates(10_000L).collect { reading ->
                sosRepo.updateCitizenLiveLocation(
                    sosId = sosId,
                    latitude = reading.latitude,
                    longitude = reading.longitude,
                    gpsAccuracy = reading.accuracyMeters.toDouble(),
                    nearbyAddress = _formState.value.nearbyAddress,
                    sharingEnabled = true
                )
            }
        }
    }

    fun stopLiveForegroundSharing(sosId: String) {
        liveLocationJob?.cancel()
        liveLocationJob = null
        _liveSharingSosId.value = null
        val last = _formState.value.gpsReading
        val existingSos = mySosReports.value.firstOrNull { it.id == sosId }
        val lat = last?.latitude ?: existingSos?.latitude
        val lng = last?.longitude ?: existingSos?.longitude
        val acc = last?.accuracyMeters?.toDouble() ?: existingSos?.gpsAccuracy ?: 0.0
        if (uid != null && lat != null && lng != null) {
            viewModelScope.launch {
                sosRepo.updateCitizenLiveLocation(
                    sosId = sosId,
                    latitude = lat,
                    longitude = lng,
                    gpsAccuracy = acc,
                    nearbyAddress = "",
                    sharingEnabled = false
                )
            }
        }
    }

    fun updateSosNotesOrCancel(sosId: String, notes: String?, cancel: Boolean) {
        if (uid == null) return
        viewModelScope.launch {
            if (cancel && _liveSharingSosId.value == sosId) {
                liveLocationJob?.cancel()
                _liveSharingSosId.value = null
            }
            val res = sosRepo.updateCitizenNotesOrCancel(sosId, notes, cancel)
            _actionMessage.value = res.fold(
                onSuccess = { if (cancel) "SOS request cancelled." else "Notes updated." },
                onFailure = { it.localizedMessage ?: "Action failed." }
            )
        }
    }

    fun updateSosWithVoiceNote(
        sos: SosReport,
        currentNotes: String,
        payload: VoiceRecordingPayload,
        languageCode: String
    ) {
        if (uid == null) return
        viewModelScope.launch {
            val transcriptResult = geminiService.transcribeVoiceMessage(
                audioBytes = payload.rawBytes,
                preferredLanguageCode = languageCode,
                fieldContext = "Citizen SOS status update note"
            )
            val newSegment = transcriptResult.getOrNull().orEmpty().trim()
            val mergedTranscript = when {
                newSegment.isBlank() -> sos.voiceTranscript
                sos.voiceTranscript.isBlank() -> newSegment
                else -> "${sos.voiceTranscript}\nUpdate: $newSegment"
            }
            val res = sosRepo.updateCitizenNotesOrCancel(
                sosId = sos.id,
                notes = currentNotes,
                cancel = false,
                voiceTranscript = mergedTranscript.ifBlank { null },
                voiceAudioBase64 = payload.base64Audio,
                voiceDurationSec = payload.durationSec
            )
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (newSegment.isNotBlank()) "Voice update (${payload.durationSec}s) saved & transcribed."
                    else "Voice update (${payload.durationSec}s) saved for rescue team."
                },
                onFailure = { it.localizedMessage ?: "Failed to attach voice update." }
            )
        }
    }

    fun transcribeMissingPersonVoice(
        payload: VoiceRecordingPayload,
        languageCode: String,
        onComplete: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = geminiService.transcribeVoiceMessage(
                audioBytes = payload.rawBytes,
                preferredLanguageCode = languageCode,
                fieldContext = "Missing person physical description, clothing, and last seen details"
            )
            res.onSuccess { text ->
                _actionMessage.value = "Voice report (${payload.durationSec}s) attached & transcribed."
                onComplete(text)
            }.onFailure {
                _actionMessage.value = "Voice report (${payload.durationSec}s) attached for rescue team."
                onComplete(null)
            }
        }
    }

    fun submitMissingPerson(
        personName: String,
        approximateAge: String,
        description: String,
        lat: Double,
        lng: Double,
        address: String,
        lastSeen: String,
        clothing: String,
        contact: String,
        additionalInfo: String,
        voiceTranscript: String = "",
        voiceAudioBase64: String = "",
        voiceDurationSec: Long = 0L
    ) {
        if (uid == null) {
            _actionMessage.value = "Please sign in with Google to submit a Missing-Person report."
            return
        }
        val effectiveDescription = description.trim().ifBlank {
            voiceTranscript.trim().ifBlank {
                if (voiceAudioBase64.isNotBlank()) "Voice message attached (${voiceDurationSec.coerceAtLeast(1L)}s audio)"
                else ""
            }
        }
        viewModelScope.launch {
            val jurisdiction = sosRepo.findMatchingJurisdiction(lat, lng)
            val res = opsRepo.submitMissingPersonReport(
                personName = personName,
                approximateAge = approximateAge,
                description = effectiveDescription,
                lastKnownLat = lat,
                lastKnownLng = lng,
                lastKnownAddress = address,
                lastSeenText = lastSeen,
                clothingDetails = clothing,
                reporterContact = contact,
                additionalInfo = additionalInfo,
                voiceTranscript = voiceTranscript,
                voiceAudioBase64 = voiceAudioBase64,
                voiceDurationSec = voiceDurationSec,
                matchedJurisdiction = jurisdiction
            )
            _actionMessage.value = res.fold(
                onSuccess = { "Missing-person report submitted ($it)." },
                onFailure = { it.localizedMessage ?: "Failed to submit report." }
            )
        }
    }

    fun openCaseChat(sosId: String?) {
        _activeChatSosId.value = sosId
    }

    fun sendCaseMessage(sos: SosReport, senderName: String, message: String) {
        viewModelScope.launch {
            val res = sosRepo.sendCaseMessage(sos, "CITIZEN", senderName, message)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun sendCaseVoiceMessage(
        sos: SosReport,
        senderName: String,
        textDraft: String,
        payload: VoiceRecordingPayload,
        languageCode: String
    ) {
        viewModelScope.launch {
            val spokenText = geminiService.transcribeVoiceMessage(
                audioBytes = payload.rawBytes,
                preferredLanguageCode = languageCode,
                fieldContext = "Citizen case coordination voice message"
            ).getOrNull().orEmpty().trim()
            val combined = listOf(textDraft.trim(), spokenText).filter { it.isNotBlank() }.joinToString("\n")
            val res = sosRepo.sendCaseMessage(
                sos = sos,
                senderRole = "CITIZEN",
                senderName = senderName,
                message = combined,
                voiceAudioBase64 = payload.base64Audio,
                voiceDurationSec = payload.durationSec
            )
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to send voice message."
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { sosRepo.markNotificationRead(id) }
    }

    fun reportActionError(message: String) {
        _actionMessage.value = message
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        liveLocationJob?.cancel()
    }
}
