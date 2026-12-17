package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.core.network.BandwidthTier
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkStatus
import com.example.data.local.AstraLocalDatabase
import com.example.data.local.AstraPreferences
import com.example.data.local.QueuedSosEntity
import com.example.data.model.UserProfile
import com.example.data.repository.SosRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AstraSessionState(
    val uid: String? = null,
    val email: String = "",
    val rescueAgencyEmail: String = "",
    val displayName: String = "",
    val isAdmin: Boolean = false,
    val adminCheckCompleted: Boolean = false,
    val userProfile: UserProfile? = null,
    val language: AppLanguage = AppLanguage.EN,
    val dataSaver: Boolean = false,
    val activePortalRole: String = "LANDING", // LANDING, CITIZEN, RESCUE_TEAM, ADMIN
    val networkStatus: NetworkStatus = NetworkStatus(
        tier = BandwidthTier.MEDIUM_BANDWIDTH,
        isConnected = true,
        isMetered = false,
        downstreamKbps = 1500,
        transportLabel = "Checking..."
    ),
    val queuedSosList: List<QueuedSosEntity> = emptyList(),
    val syncInProgress: Boolean = false,
    val syncFeedback: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AstraSessionViewModel(
    application: Application,
    private val currentUid: String?
) : AndroidViewModel(application) {

    private val prefs = AstraPreferences(application)
    private val networkMonitor by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { NetworkMonitor(application) }
    private val sosRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { SosRepository(application) }
    private val queuedDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AstraLocalDatabase.getInstance(application).queuedSosDao()
    }

    private val _isAdmin = MutableStateFlow(false)
    private val _adminCheckCompleted = MutableStateFlow(currentUid == null)
    private val _syncInProgress = MutableStateFlow(false)
    private val _syncFeedback = MutableStateFlow<String?>(null)

    private val profileFlow = if (currentUid != null) {
        flow { emitAll(sosRepo.observeUserProfile(currentUid)) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(null)
            }
            .flowOn(Dispatchers.IO)
    } else {
        flowOf(null)
    }

    private val networkFlow = prefs.dataSaverEnabled.flatMapLatest { saver ->
        networkMonitor.observeStatus(dataSaverForced = saver)
    }

    private val queuedSosFlow = flow {
        emitAll(queuedDao.observeQueuedSos())
    }.catch { e ->
        if (e is CancellationException) throw e
        emit(emptyList())
    }.flowOn(Dispatchers.IO)

    private val syncPairFlow = combine(_syncInProgress, _syncFeedback) { a, b -> a to b }

    private data class PrefsSnapshot(
        val lang: AppLanguage,
        val saver: Boolean,
        val role: String,
        val rescueAgencyEmail: String,
        val net: NetworkStatus
    )

    private data class AccountSnapshot(
        val queue: List<QueuedSosEntity>,
        val profile: UserProfile?,
        val adminPair: Pair<Boolean, Boolean>,
        val syncPair: Pair<Boolean, String?>
    )

    private val prefsNetFlow = combine(
        prefs.preferredLanguage,
        prefs.dataSaverEnabled,
        prefs.activePortalRole,
        prefs.rescueAgencyEmail,
        networkFlow
    ) { lang, saver, role, agencyEmail, net ->
        PrefsSnapshot(lang, saver, role, agencyEmail, net)
    }.flowOn(Dispatchers.IO)

    private val adminPairFlow = combine(_isAdmin, _adminCheckCompleted) { a, done -> a to done }

    private val accountFlow = combine(
        queuedSosFlow,
        profileFlow,
        adminPairFlow,
        syncPairFlow
    ) { queue, profile, adminPair, syncPair ->
        AccountSnapshot(queue, profile, adminPair, syncPair)
    }.flowOn(Dispatchers.IO)

    val sessionState: StateFlow<AstraSessionState> = combine(
        prefsNetFlow,
        accountFlow
    ) { prefsSnap, acctSnap ->
        val user = if (currentUid != null) Firebase.auth.currentUser else null
        AstraSessionState(
            uid = currentUid,
            email = user?.email.orEmpty(),
            rescueAgencyEmail = prefsSnap.rescueAgencyEmail,
            displayName = acctSnap.profile?.name?.ifBlank { user?.displayName.orEmpty() }
                ?: user?.displayName.orEmpty(),
            isAdmin = acctSnap.adminPair.first,
            adminCheckCompleted = acctSnap.adminPair.second,
            userProfile = acctSnap.profile,
            language = prefsSnap.lang,
            dataSaver = prefsSnap.saver,
            activePortalRole = prefsSnap.role,
            networkStatus = prefsSnap.net,
            queuedSosList = acctSnap.queue,
            syncInProgress = acctSnap.syncPair.first,
            syncFeedback = acctSnap.syncPair.second
        )
    }.flowOn(Dispatchers.IO).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AstraSessionState(uid = currentUid)
    )

    init {
        if (currentUid != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val admin = sosRepo.checkIsAdmin()
                _isAdmin.value = admin
                _adminCheckCompleted.value = true
                if (!admin && prefs.activePortalRole.first() == "ADMIN") {
                    prefs.setActivePortalRole("LANDING")
                }
                val savedLang = prefs.preferredLanguage.first().code
                val user = Firebase.auth.currentUser
                sosRepo.ensureUserProfile(
                    name = user?.displayName.orEmpty(),
                    phone = "",
                    emergencyContact = "",
                    preferredLanguage = savedLang,
                    preserveExistingIdentity = true
                )
            }
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                if (prefs.activePortalRole.first() in listOf("RESCUE_TEAM", "ADMIN")) {
                    prefs.setActivePortalRole("LANDING")
                }
            }
        }
    }

    suspend fun refreshAndCheckAdmin(): Boolean {
        val admin = if (currentUid != null) sosRepo.checkIsAdmin() else false
        _isAdmin.value = admin
        _adminCheckCompleted.value = true
        return admin
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(lang)
            if (currentUid != null) {
                val prof = sessionState.value.userProfile
                sosRepo.ensureUserProfile(
                    name = prof?.name.orEmpty(),
                    phone = prof?.phone.orEmpty(),
                    emergencyContact = prof?.emergencyContact.orEmpty(),
                    preferredLanguage = lang.code,
                    preserveExistingIdentity = false
                )
            }
        }
    }

    fun setDataSaver(enabled: Boolean) {
        viewModelScope.launch { prefs.setDataSaver(enabled) }
    }

    fun setPortalRole(role: String) {
        viewModelScope.launch { prefs.setActivePortalRole(role) }
    }

    fun setRescueAgencyEmail(email: String) {
        viewModelScope.launch { prefs.setRescueAgencyEmail(email) }
    }

    fun saveUserProfileDetails(name: String, phone: String, emergencyContact: String) {
        viewModelScope.launch {
            val lang = sessionState.value.language.code
            val res = sosRepo.ensureUserProfile(name, phone, emergencyContact, lang)
            _syncFeedback.value = if (res.isSuccess) "Profile updated." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun syncQueuedSosNow() {
        if (currentUid == null) {
            _syncFeedback.value = "Sign in with Google first to transmit queued SOS reports."
            return
        }
        viewModelScope.launch {
            _syncInProgress.value = true
            _syncFeedback.value = null
            try {
                val pending = queuedDao.getPendingQueue()
                if (pending.isEmpty()) {
                    _syncFeedback.value = "No queued SOS reports pending transmission."
                } else {
                    var sentCount = 0
                    var lastErr: String? = null
                    for (item in pending) {
                        val res = sosRepo.submitSosReport(
                            citizenName = item.citizenName,
                            contactPhone = item.contactPhone,
                            emergencyContact = item.emergencyContact,
                            disasterType = item.disasterType,
                            assistanceTypes = item.assistanceTypesCsv.split("|").filter { it.isNotBlank() },
                            peopleCount = item.peopleCount,
                            injuredPresent = item.injuredPresent,
                            injuredCount = item.injuredCount,
                            urgentInjuryNotes = item.urgentInjuryNotes,
                            vulnerableGroups = item.vulnerableGroupsCsv.split("|").filter { it.isNotBlank() },
                            additionalNotes = item.additionalNotes,
                            voiceTranscript = item.voiceTranscript,
                            voiceAudioBase64 = item.voiceAudioBase64,
                            voiceDurationSec = item.voiceDurationSec,
                            photoSummary = item.photoSummary,
                            aiSummary = "",
                            latitude = item.latitude,
                            longitude = item.longitude,
                            gpsAccuracy = item.gpsAccuracy,
                            nearbyAddress = item.nearbyAddress,
                            locationSharingEnabled = item.locationSharingEnabled
                        )
                        if (res.isSuccess) {
                            queuedDao.deleteById(item.localId)
                            sentCount++
                        } else {
                            lastErr = res.exceptionOrNull()?.localizedMessage
                        }
                    }
                    _syncFeedback.value = if (lastErr == null) {
                        "Successfully transmitted $sentCount queued SOS report(s) to rescue teams."
                    } else {
                        "Transmitted $sentCount of ${pending.size} report(s). Pending error: $lastErr"
                    }
                }
            } finally {
                _syncInProgress.value = false
            }
        }
    }

    fun deleteQueuedSos(localId: String) {
        viewModelScope.launch {
            queuedDao.deleteById(localId)
        }
    }

    fun clearFeedback() {
        _syncFeedback.value = null
    }
}
