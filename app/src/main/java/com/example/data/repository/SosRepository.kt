package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.location.GeoMath
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.CaseMessage
import com.example.data.model.Jurisdiction
import com.example.data.model.PriorityAssessmentEngine
import com.example.data.model.RescueDispatch
import com.example.data.model.RescueTeam
import com.example.data.model.SosReport
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val ADMIN_BOOTSTRAP_EMAIL = "killihanshitha7@gmail.com"

class SosRepository private constructor(
    private val providedDb: FirebaseFirestore?,
    private val appContext: Context?
) {
    constructor(db: FirebaseFirestore) : this(providedDb = db, appContext = null)
    constructor(context: Context) : this(providedDb = null, appContext = context.applicationContext)

    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        providedDb ?: FirebaseFirestore.getInstance(
            appContext!!.getString(R.string.firestore_database_id)
        )
    }

    private val auth by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Firebase.auth }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")

    private fun <T> Flow<T>.withFirestoreErrorLogging(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- User Profile & Admin Check ---

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email.equals(ADMIN_BOOTSTRAP_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(
        name: String,
        phone: String,
        emergencyContact: String,
        preferredLanguage: String,
        preserveExistingIdentity: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val email = auth.currentUser?.email.orEmpty()
            val cleanName = name.ifBlank { auth.currentUser?.displayName.orEmpty().ifBlank { "Citizen" } }.take(100)
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "phone" to phone.take(30).ifBlank { null },
                    "email" to email.take(160).ifBlank { null },
                    "emergencyContact" to emergencyContact.take(80).ifBlank { null },
                    "role" to "CITIZEN",
                    "teamId" to "",
                    "preferredLanguage" to preferredLanguage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!preserveExistingIdentity) {
                    updates["name"] = cleanName
                    updates["preferredLanguage"] = preferredLanguage
                } else {
                    if (existing.getString("name").isNullOrBlank()) updates["name"] = cleanName
                    if (existing.getString("preferredLanguage").isNullOrBlank()) updates["preferredLanguage"] = preferredLanguage
                }
                if (phone.isNotBlank()) updates["phone"] = phone.take(30)
                if (emergencyContact.isNotBlank()) updates["emergencyContact"] = emergencyContact.take(80)
                if (email.isNotBlank()) updates["email"] = email.take(160)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Real-time SOS Queries ---

    fun observeCitizenSosReports(uid: String): Flow<List<SosReport>> = flow {
        val path = "sosReports"
        emitAll(
            db.collection(path)
                .whereEqualTo("citizenId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SosReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withFirestoreErrorLogging(OperationType.LIST, path, uid)
        )
    }

    fun observeRescueSosReports(
        uid: String,
        isAdmin: Boolean,
        approvedTeamIds: List<String> = emptyList()
    ): Flow<List<SosReport>> = flow {
        val path = "sosReports"
        if (isAdmin) {
            emitAll(
                db.collection(path)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(SosReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedWith(
                                compareByDescending<SosReport> { it.priorityScore }
                                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                            )
                    }
                    .withFirestoreErrorLogging(OperationType.LIST, path, uid)
            )
        } else {
            val authFlow = db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { it.toObjects(SosReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }

            val unassignedFlow = db.collection(path)
                .whereEqualTo("assignedTeamId", "UNASSIGNED")
                .snapshots()
                .map { it.toObjects(SosReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }

            val teamFlows = approvedTeamIds.map { teamId ->
                db.collection(path)
                    .whereEqualTo("assignedTeamId", teamId)
                    .snapshots()
                    .map { it.toObjects(SosReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
            }

            val allFlows = listOf(authFlow, unassignedFlow) + teamFlows
            emitAll(
                combine(allFlows) { arrays ->
                    arrays.flatMap { it.orEmpty() }
                        .distinctBy { it.id }
                        .sortedWith(
                            compareByDescending<SosReport> { it.priorityScore }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }.withFirestoreErrorLogging(OperationType.LIST, path, uid)
            )
        }
    }

    // --- Jurisdiction Matching & Real SOS Submission ---

    suspend fun findMatchingJurisdiction(lat: Double, lng: Double): Jurisdiction? {
        return try {
            val snap = db.collection("jurisdictions")
                .whereEqualTo("active", true)
                .get()
                .await()
            val all = snap.toObjects(Jurisdiction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.assignedTeamId.isNotBlank() && it.assignedTeamId != "UNASSIGNED" }
            if (all.isEmpty()) return null
            // Exact bounding box match first (prefer smallest/most specific area like Village/Ward over District)
            val inside = all.filter {
                lat in it.minLat..it.maxLat && lng in it.minLng..it.maxLng
            }.minByOrNull {
                GeoMath.boundingBoxAreaSqKm(it.minLat, it.maxLat, it.minLng, it.maxLng)
            }
            if (inside != null) return inside
            // Escalate to nearest active jurisdiction if outside defined boxes
            all.minByOrNull { GeoMath.haversineKm(lat, lng, it.centerLat, it.centerLng) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "jurisdictions")
            null
        }
    }

    suspend fun submitSosReport(
        citizenName: String,
        contactPhone: String,
        emergencyContact: String,
        disasterType: String,
        assistanceTypes: List<String>,
        peopleCount: Long,
        injuredPresent: String,
        injuredCount: Long,
        urgentInjuryNotes: String,
        vulnerableGroups: List<String>,
        additionalNotes: String,
        voiceTranscript: String,
        voiceAudioBase64: String = "",
        voiceDurationSec: Long = 0L,
        photoSummary: String,
        aiSummary: String,
        latitude: Double,
        longitude: Double,
        gpsAccuracy: Double,
        nearbyAddress: String,
        locationSharingEnabled: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in with Google to transmit SOS."))
        val docRef = db.collection("sosReports").document()
        return try {
            val matchedJurisdiction = findMatchingJurisdiction(latitude, longitude)
            val assignedTeamId = matchedJurisdiction?.assignedTeamId?.takeIf { it.isNotBlank() } ?: "UNASSIGNED"
            val assignedTeamName = matchedJurisdiction?.assignedTeamName.orEmpty()
            val authorizedUids = if (assignedTeamId != "UNASSIGNED") {
                matchedJurisdiction?.assignedMemberUids?.take(50).orEmpty()
            } else emptyList()

            val initialStatus = if (assignedTeamId != "UNASSIGNED") "TEAM_ASSIGNED" else "SUBMITTED"
            val priorityEval = PriorityAssessmentEngine.evaluate(
                disasterType = disasterType,
                assistanceTypes = assistanceTypes,
                peopleCount = peopleCount.coerceIn(1L, 10000L),
                injuredPresent = injuredPresent,
                injuredCount = injuredCount.coerceIn(0L, 10000L),
                vulnerableGroups = vulnerableGroups,
                gpsAccuracyMeters = gpsAccuracy
            )

            val payload = mapOf(
                "citizenId" to uid,
                "citizenName" to citizenName.take(100).ifBlank { null },
                "contactPhone" to contactPhone.take(30).ifBlank { null },
                "emergencyContact" to emergencyContact.take(80).ifBlank { null },
                "disasterType" to disasterType.take(60),
                "assistanceTypes" to assistanceTypes.take(15),
                "peopleCount" to peopleCount.coerceIn(1L, 10000L),
                "injuredPresent" to injuredPresent,
                "injuredCount" to injuredCount.coerceIn(0L, 10000L),
                "urgentInjuryNotes" to urgentInjuryNotes.take(500).ifBlank { null },
                "vulnerableGroups" to vulnerableGroups.take(10).ifEmpty { null },
                "additionalNotes" to additionalNotes.take(1000).ifBlank { null },
                "voiceTranscript" to voiceTranscript.take(4000).ifBlank { null },
                "voiceAudioBase64" to voiceAudioBase64.take(260000).ifBlank { null },
                "voiceDurationSec" to voiceDurationSec.takeIf { it > 0L && voiceAudioBase64.isNotBlank() }?.coerceIn(1L, 120L),
                "photoSummary" to photoSummary.take(500).ifBlank { null },
                "aiSummary" to aiSummary.take(1500).ifBlank { null },
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "gpsAccuracy" to gpsAccuracy.coerceIn(0.0, 100000.0),
                "nearbyAddress" to nearbyAddress.take(300).ifBlank { null },
                "locationSharingEnabled" to locationSharingEnabled,
                "lastLocationUpdate" to FieldValue.serverTimestamp(),
                "priority" to priorityEval.level,
                "priorityScore" to priorityEval.score,
                "priorityReason" to priorityEval.reason.take(500),
                "priorityEvidence" to priorityEval.evidence.take(500),
                "priorityConfidence" to priorityEval.confidence.take(50),
                "jurisdictionId" to matchedJurisdiction?.id?.take(128),
                "assignedTeamId" to assignedTeamId,
                "assignedTeamName" to assignedTeamName.take(120).ifBlank { null },
                "authorizedUids" to authorizedUids,
                "status" to initialStatus,
                "dispatchedConfirmed" to false,
                "completedConfirmed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            // Notify assigned rescue team members
            authorizedUids.forEach { memberUid ->
                createNotification(
                    recipientId = memberUid,
                    sosId = docRef.id,
                    type = "NEW_SOS",
                    title = "${priorityEval.level} SOS: $disasterType",
                    message = "$peopleCount people need ${assistanceTypes.joinToString(", ")} at $nearbyAddress"
                )
            }
            recordAuditLog("CREATE_SOS", "sosReports", docRef.id, "Status=$initialStatus, Team=$assignedTeamId")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Citizen Live GPS & Notes Update / Cancel ---

    suspend fun updateCitizenLiveLocation(
        sosId: String,
        latitude: Double,
        longitude: Double,
        gpsAccuracy: Double,
        nearbyAddress: String,
        sharingEnabled: Boolean
    ): Result<Unit> {
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "gpsAccuracy" to gpsAccuracy.coerceIn(0.0, 100000.0),
                "locationSharingEnabled" to sharingEnabled,
                "lastLocationUpdate" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (nearbyAddress.isNotBlank()) updates["nearbyAddress"] = nearbyAddress.take(300)
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCitizenNotesOrCancel(
        sosId: String,
        notes: String?,
        cancel: Boolean,
        voiceTranscript: String? = null,
        voiceAudioBase64: String? = null,
        voiceDurationSec: Long? = null
    ): Result<Unit> {
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (notes != null) updates["additionalNotes"] = notes.take(1000)
            if (voiceTranscript != null) updates["voiceTranscript"] = voiceTranscript.take(4000)
            if (!voiceAudioBase64.isNullOrBlank()) {
                updates["voiceAudioBase64"] = voiceAudioBase64.take(260000)
                if (voiceDurationSec != null && voiceDurationSec > 0L) {
                    updates["voiceDurationSec"] = voiceDurationSec.coerceIn(1L, 120L)
                }
            }
            if (cancel) {
                updates["status"] = "CANCELLED"
                updates["locationSharingEnabled"] = false
            }
            db.document(path).update(updates).await()
            if (cancel) recordAuditLog("CANCEL_SOS", "sosReports", sosId, "Cancelled by citizen")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Rescue Team Operational Workflow ---

    suspend fun acceptSosRequest(sos: SosReport, team: RescueTeam?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sosReports/${sos.id}"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to "ACKNOWLEDGED",
                "acceptedByUid" to uid,
                "acceptedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (team != null && sos.assignedTeamId == "UNASSIGNED") {
                val memberUids = (team.memberIds + team.leaderId).filter { it.isNotBlank() }.distinct().take(50)
                updates["assignedTeamId"] = team.id
                updates["assignedTeamName"] = team.teamName
                updates["authorizedUids"] = memberUids
            }
            db.document(path).update(updates).await()
            createNotification(
                recipientId = sos.citizenId,
                sosId = sos.id,
                type = "SOS_ACKNOWLEDGED",
                title = "SOS Acknowledged",
                message = "Rescue team ${team?.teamName ?: sos.assignedTeamName} has accepted your SOS."
            )
            recordAuditLog("ACCEPT_SOS", "sosReports", sos.id, "Accepted by $uid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dispatchSosTeam(
        sos: SosReport,
        teamId: String,
        personnel: String,
        vehicleOrEquipment: String,
        assistanceCategory: String,
        resourceIds: List<String>,
        dispatchedConfirmed: Boolean,
        notes: String
    ): Result<Unit> {
        if (!dispatchedConfirmed) {
            return Result.failure(IllegalArgumentException("Please confirm the 'Rescue team dispatched' checkbox before dispatching."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sosPath = "sosReports/${sos.id}"
        val dispatchRef = db.collection("rescueDispatches").document()
        return try {
            val authUids = (sos.authorizedUids + uid).distinct().take(50)
            val dispatchPayload = mapOf(
                "sosId" to sos.id,
                "teamId" to teamId,
                "authorizedUids" to authUids,
                "citizenId" to sos.citizenId,
                "assignedPersonnel" to personnel.take(300),
                "vehicleOrEquipment" to vehicleOrEquipment.take(200).ifBlank { null },
                "assistanceCategory" to assistanceCategory.take(120).ifBlank { null },
                "assignedResourceIds" to resourceIds.take(20).ifEmpty { null },
                "dispatchStatus" to "DISPATCHED",
                "dispatchedAt" to FieldValue.serverTimestamp(),
                "notes" to notes.take(800).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            dispatchRef.set(dispatchPayload).await()

            val sosUpdates = mutableMapOf<String, Any>(
                "status" to "DISPATCHED",
                "dispatchedConfirmed" to true,
                "dispatchedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sos.assignedTeamId == "UNASSIGNED" && teamId.isNotBlank() && teamId != "UNASSIGNED") {
                sosUpdates["assignedTeamId"] = teamId
                sosUpdates["authorizedUids"] = authUids
            }
            db.document(sosPath).update(sosUpdates).await()

            val vehicleLabel = vehicleOrEquipment.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            createNotification(
                recipientId = sos.citizenId,
                sosId = sos.id,
                type = "TEAM_DISPATCHED",
                title = "Rescue Team Dispatched",
                message = "$personnel$vehicleLabel is dispatched to your coordinates."
            )
            recordAuditLog("DISPATCH_TEAM", "sosReports", sos.id, "Personnel=$personnel, Resources=${resourceIds.size}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sosPath)
            Result.failure(e)
        }
    }

    suspend fun advanceSosOperationalStage(sos: SosReport, newStatus: String): Result<Unit> {
        val path = "sosReports/${sos.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == "ARRIVED") {
                updates["arrivedAt"] = FieldValue.serverTimestamp()
            }
            db.document(path).update(updates).await()
            createNotification(
                recipientId = sos.citizenId,
                sosId = sos.id,
                type = newStatus,
                title = "Rescue Status: $newStatus",
                message = "Your emergency request ${sos.id.take(8)} status updated to $newStatus."
            )
            recordAuditLog("STAGE_$newStatus", "sosReports", sos.id, "Transitioned to $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeAndCloseSos(
        sos: SosReport,
        targetStatus: String, // "RESOLVED" or "CLOSED"
        completedConfirmed: Boolean,
        assistanceProvided: String,
        resourcesConsumed: String,
        remainingNeeds: String,
        overrideReason: String
    ): Result<Unit> {
        val path = "sosReports/${sos.id}"
        return try {
            requireUserId()
            if (!(sos.dispatchedConfirmed && completedConfirmed) && overrideReason.trim().length < 5) {
                return Result.failure(
                    IllegalArgumentException("Requires both dispatch/completion confirmations checked, or an override reason (min 5 chars).")
                )
            }
            val updates = mutableMapOf<String, Any>(
                "status" to targetStatus,
                "completedConfirmed" to completedConfirmed,
                "completedAt" to FieldValue.serverTimestamp(),
                "assistanceProvided" to assistanceProvided.take(800),
                "resourcesConsumed" to resourcesConsumed.take(800),
                "remainingNeeds" to remainingNeeds.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (overrideReason.isNotBlank()) updates["closureOverrideReason"] = overrideReason.take(500)
            if (targetStatus == "CLOSED") updates["locationSharingEnabled"] = false

            db.document(path).update(updates).await()
            createNotification(
                recipientId = sos.citizenId,
                sosId = sos.id,
                type = targetStatus,
                title = "Emergency $targetStatus",
                message = "Case ${sos.id.take(8)} marked $targetStatus. $assistanceProvided"
            )
            recordAuditLog("CLOSE_SOS", "sosReports", sos.id, "Status=$targetStatus; Override=$overrideReason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun overrideSosPriority(sosId: String, newPriority: String, newScore: Long, reason: String): Result<Unit> {
        if (reason.trim().length < 3) return Result.failure(IllegalArgumentException("Please enter a reason for priority override."))
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "priority" to newPriority,
                    "priorityScore" to newScore.coerceIn(0L, 100L),
                    "priorityOverrideReason" to reason.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("PRIORITY_OVERRIDE", "sosReports", sosId, "$newPriority: $reason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAiSummaryToSos(sosId: String, summary: String): Result<Unit> {
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "aiSummary" to summary.take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveVoiceTranscriptToSos(sosId: String, transcript: String): Result<Unit> {
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "voiceTranscript" to transcript.take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignSosToTeam(
        sosId: String,
        team: RescueTeam,
        reason: String,
        currentStatus: String = ""
    ): Result<Unit> {
        val path = "sosReports/$sosId"
        return try {
            requireUserId()
            val memberUids = (team.memberIds + team.leaderId).filter { it.isNotBlank() }.distinct().take(50)
            val nextStatus = if (currentStatus.isBlank() || currentStatus in listOf("SUBMITTED", "RECEIVED", "TEAM_ASSIGNED")) {
                "TEAM_ASSIGNED"
            } else {
                currentStatus
            }
            db.document(path).update(
                mapOf(
                    "assignedTeamId" to team.id,
                    "assignedTeamName" to team.teamName.take(120),
                    "authorizedUids" to memberUids,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            memberUids.forEach { memberUid ->
                createNotification(
                    recipientId = memberUid,
                    sosId = sosId,
                    type = "TEAM_ASSIGNED",
                    title = "SOS Assigned to ${team.teamName}",
                    message = "Assigned emergency ${sosId.take(8)} to your rescue team. $reason"
                )
            }
            recordAuditLog("ASSIGN_TEAM", "sosReports", sosId, "Assigned to ${team.teamName}: $reason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Case Messaging & Notifications & Audit ---

    fun observeCaseMessages(sosId: String, uid: String, isAdmin: Boolean): Flow<List<CaseMessage>> = flow {
        val path = "caseMessages"
        val query = if (isAdmin) {
            db.collection(path).whereEqualTo("sosId", sosId)
        } else {
            db.collection(path).whereEqualTo("sosId", sosId).whereArrayContains("participantUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CaseMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .withFirestoreErrorLogging(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendCaseMessage(
        sos: SosReport,
        senderRole: String,
        senderName: String,
        message: String,
        voiceAudioBase64: String = "",
        voiceDurationSec: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val hasVoice = voiceAudioBase64.isNotBlank()
        if (message.isBlank() && !hasVoice) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        val effectiveMessage = message.trim().ifBlank {
            "Voice message (${voiceDurationSec.coerceAtLeast(1L)}s)"
        }.take(1000)
        val docRef = db.collection("caseMessages").document()
        return try {
            val participants = (listOf(sos.citizenId, uid) + sos.authorizedUids).distinct().take(55)
            val payload = mutableMapOf<String, Any>(
                "sosId" to sos.id,
                "senderId" to uid,
                "senderRole" to senderRole,
                "senderName" to senderName.take(100).ifBlank { "Responder" },
                "participantUids" to participants,
                "message" to effectiveMessage,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (hasVoice) {
                payload["voiceAudioBase64"] = voiceAudioBase64.take(260000)
                payload["voiceDurationSec"] = voiceDurationSec.coerceIn(1L, 120L)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withFirestoreErrorLogging(OperationType.LIST, path, uid)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.document(path).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createNotification(
        recipientId: String,
        sosId: String,
        type: String,
        title: String,
        message: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (recipientId.isBlank()) return
        try {
            val ref = db.collection("notifications").document()
            ref.set(
                mapOf(
                    "recipientId" to recipientId,
                    "senderId" to uid,
                    "sosId" to sosId,
                    "type" to type.take(60),
                    "title" to title.take(150),
                    "message" to message.take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
        }
    }

    suspend fun recordAuditLog(action: String, targetCollection: String, targetId: String, reason: String) {
        val user = auth.currentUser ?: return
        try {
            val ref = db.collection("auditLogs").document()
            ref.set(
                mapOf(
                    "actorId" to user.uid,
                    "actorEmail" to user.email.orEmpty().take(160),
                    "action" to action.take(100),
                    "targetCollection" to targetCollection.take(60),
                    "targetId" to targetId.take(128),
                    "reason" to reason.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs")
        }
    }

    fun observeAuditLogs(uid: String, isAdmin: Boolean): Flow<List<AuditLog>> = flow {
        val path = "auditLogs"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereEqualTo("actorId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withFirestoreErrorLogging(OperationType.LIST, path, uid)
        )
    }

    fun observeDispatches(uid: String, isAdmin: Boolean): Flow<List<RescueDispatch>> = flow {
        val path = "rescueDispatches"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereArrayContains("authorizedUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(RescueDispatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withFirestoreErrorLogging(OperationType.LIST, path, uid)
        )
    }
}
