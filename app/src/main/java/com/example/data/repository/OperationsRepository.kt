package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.Jurisdiction
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueResource
import com.example.data.model.RescueTeam
import com.example.data.model.SafeShelter
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.remote.SatellitePipelineResult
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

class OperationsRepository private constructor(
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
        auth.currentUser?.uid ?: throw IllegalStateException("Sign in with Google required.")

    private fun <T> Flow<T>.withErrorLog(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val toLog = fsErr ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Rescue Teams & Admin Governance ---

    fun observeMyRescueTeams(uid: String): Flow<List<RescueTeam>> = flow {
        val path = "rescueTeams"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberIds", uid)
                .snapshots()
                .map { snap -> snap.toObjects(RescueTeam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    fun observeRescueTeam(teamId: String): Flow<RescueTeam?> = flow {
        if (teamId.isBlank() || teamId == "UNASSIGNED") {
            emit(null)
            return@flow
        }
        val path = "rescueTeams/$teamId"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(RescueTeam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }
        )
    }

    fun observeAllRescueTeamsForAdmin(uid: String): Flow<List<RescueTeam>> = flow {
        val path = "rescueTeams"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RescueTeam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    suspend fun requestRescueTeamRegistration(
        teamName: String,
        village: String,
        ward: String,
        town: String,
        district: String,
        contactPhone: String,
        contactEmail: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rescueTeams").document()
        return try {
            val jurName = listOf(village, ward, town, district).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "General Jurisdiction" }
            val payload = mapOf(
                "teamName" to teamName.trim().take(120),
                "jurisdictionId" to "PENDING_ASSIGNMENT",
                "jurisdictionName" to jurName.take(120),
                "village" to village.take(80).ifBlank { null },
                "ward" to ward.take(80).ifBlank { null },
                "town" to town.take(80).ifBlank { null },
                "district" to district.take(80).ifBlank { null },
                "leaderId" to uid,
                "memberIds" to listOf(uid),
                "approvalStatus" to "PENDING",
                "contactPhone" to contactPhone.take(30),
                "contactEmail" to contactEmail.take(160).ifBlank { null },
                "sharingLocation" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTeamApproval(team: RescueTeam, newStatus: String, memberUidToPromote: String? = null): Result<Unit> {
        val path = "rescueTeams/${team.id}"
        return try {
            requireUserId()
            val updatedMembers = (
                team.memberIds +
                    listOfNotNull(team.leaderId.takeIf { it.isNotBlank() }, memberUidToPromote?.takeIf { it.isNotBlank() })
                ).distinct().take(50)
            db.document(path).update(
                mapOf(
                    "approvalStatus" to newStatus,
                    "memberIds" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == "APPROVED") {
                updatedMembers.forEach { memberUid ->
                    val userRef = db.collection("users").document(memberUid)
                    if (userRef.get().await().exists()) {
                        userRef.update(
                            mapOf(
                                "role" to "RESCUE_TEAM",
                                "teamId" to team.id,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        userRef.set(
                            mapOf(
                                "userId" to memberUid,
                                "name" to team.teamName.take(100),
                                "role" to "RESCUE_TEAM",
                                "teamId" to team.id,
                                "preferredLanguage" to "en",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } else {
                updatedMembers.forEach { memberUid ->
                    val userRef = db.collection("users").document(memberUid)
                    val userSnap = userRef.get().await()
                    if (userSnap.exists() && userSnap.getString("teamId") == team.id) {
                        userRef.update(
                            mapOf(
                                "role" to "CITIZEN",
                                "teamId" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                val jurSnap = db.collection("jurisdictions")
                    .whereEqualTo("assignedTeamId", team.id)
                    .get()
                    .await()
                jurSnap.documents.forEach { jurDoc ->
                    jurDoc.reference.update(
                        mapOf(
                            "assignedTeamId" to "UNASSIGNED",
                            "assignedTeamName" to "Unassigned",
                            "assignedMemberUids" to emptyList<String>(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRescueTeamDutyLocation(teamId: String, lat: Double, lng: Double, sharing: Boolean): Result<Unit> {
        val path = "rescueTeams/$teamId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "teamLat" to lat.coerceIn(-90.0, 90.0),
                    "teamLng" to lng.coerceIn(-180.0, 180.0),
                    "sharingLocation" to sharing,
                    "lastLocationAt" to FieldValue.serverTimestamp(),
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

    // --- Jurisdictions ---

    fun observeActiveJurisdictions(uid: String, isAdmin: Boolean): Flow<List<Jurisdiction>> = flow {
        val path = "jurisdictions"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereEqualTo("active", true)
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(Jurisdiction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    suspend fun createJurisdiction(
        name: String,
        type: String,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        assignedTeam: RescueTeam?,
        ackTimeoutMinutes: Long
    ): Result<String> {
        val docRef = db.collection("jurisdictions").document()
        return try {
            requireUserId()
            val cLat = (minLat + maxLat) / 2.0
            val cLng = (minLng + maxLng) / 2.0
            val memberUids = if (assignedTeam != null) {
                (assignedTeam.memberIds + assignedTeam.leaderId).filter { it.isNotBlank() }.distinct().take(50)
            } else emptyList()
            val payload = mapOf(
                "name" to name.trim().take(120),
                "type" to type,
                "minLat" to minOf(minLat, maxLat).coerceIn(-90.0, 90.0),
                "maxLat" to maxOf(minLat, maxLat).coerceIn(-90.0, 90.0),
                "minLng" to minOf(minLng, maxLng).coerceIn(-180.0, 180.0),
                "maxLng" to maxOf(minLng, maxLng).coerceIn(-180.0, 180.0),
                "centerLat" to cLat.coerceIn(-90.0, 90.0),
                "centerLng" to cLng.coerceIn(-180.0, 180.0),
                "assignedTeamId" to (assignedTeam?.id ?: "UNASSIGNED"),
                "assignedTeamName" to (assignedTeam?.teamName ?: "Unassigned"),
                "assignedMemberUids" to memberUids,
                "ackTimeoutMinutes" to ackTimeoutMinutes.coerceIn(1L, 1440L),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (assignedTeam != null) {
                db.collection("rescueTeams").document(assignedTeam.id).update(
                    mapOf(
                        "jurisdictionId" to docRef.id,
                        "jurisdictionName" to name.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Verified Safe Shelters ---

    fun observeVerifiedShelters(uid: String): Flow<List<SafeShelter>> = flow {
        val path = "shelters"
        emitAll(
            db.collection(path)
                .whereEqualTo("verified", true)
                .snapshots()
                .map { snap -> snap.toObjects(SafeShelter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    fun observeManageableShelters(uid: String, isAdmin: Boolean): Flow<List<SafeShelter>> = flow {
        val path = "shelters"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereEqualTo("createdByUid", uid)
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(SafeShelter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    suspend fun createAndPublishShelter(
        teamId: String,
        name: String,
        category: String,
        address: String,
        latitude: Double,
        longitude: Double,
        contactDetails: String,
        capacity: Long,
        occupancy: Long,
        operationalStatus: String,
        facilities: String,
        verified: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("shelters").document()
        return try {
            val payload = mapOf(
                "name" to name.trim().take(150),
                "category" to category,
                "address" to address.trim().take(300),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "contactDetails" to contactDetails.take(100).ifBlank { null },
                "capacity" to capacity.coerceAtLeast(0L),
                "occupancy" to occupancy.coerceAtLeast(0L),
                "operationalStatus" to operationalStatus,
                "facilities" to facilities.take(300).ifBlank { null },
                "verified" to verified,
                "verifiedByUid" to if (verified) uid else null,
                "createdByUid" to uid,
                "teamId" to teamId,
                "lastVerifiedAt" to if (verified) FieldValue.serverTimestamp() else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateShelterStatus(shelterId: String, occupancy: Long, operationalStatus: String, verified: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "shelters/$shelterId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "occupancy" to occupancy.coerceAtLeast(0L),
                "operationalStatus" to operationalStatus,
                "verified" to verified,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (verified) {
                updates["verifiedByUid"] = uid
                updates["lastVerifiedAt"] = FieldValue.serverTimestamp()
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Missing Persons ---

    fun observeCitizenMissingPersons(uid: String): Flow<List<MissingPersonCase>> = flow {
        val path = "missingPersons"
        emitAll(
            db.collection(path)
                .whereEqualTo("reporterId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MissingPersonCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    fun observeRescueMissingPersons(
        uid: String,
        isAdmin: Boolean,
        hasApprovedTeam: Boolean = false
    ): Flow<List<MissingPersonCase>> = flow {
        val path = "missingPersons"
        if (isAdmin) {
            emitAll(
                db.collection(path).snapshots()
                    .map { snap ->
                        snap.toObjects(MissingPersonCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                    .withErrorLog(OperationType.LIST, path, uid)
            )
        } else if (hasApprovedTeam) {
            val assignedFlow = db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { it.toObjects(MissingPersonCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            val unassignedFlow = db.collection(path)
                .whereEqualTo("assignedTeamId", "UNASSIGNED")
                .snapshots()
                .map { it.toObjects(MissingPersonCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
            emitAll(
                combine(assignedFlow, unassignedFlow) { assigned, unassigned ->
                    (assigned + unassigned)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }.withErrorLog(OperationType.LIST, path, uid)
            )
        } else {
            emitAll(
                db.collection(path)
                    .whereArrayContains("authorizedUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(MissingPersonCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                    .withErrorLog(OperationType.LIST, path, uid)
            )
        }
    }

    suspend fun submitMissingPersonReport(
        personName: String,
        approximateAge: String,
        description: String,
        lastKnownLat: Double,
        lastKnownLng: Double,
        lastKnownAddress: String,
        lastSeenText: String,
        clothingDetails: String,
        reporterContact: String,
        additionalInfo: String,
        voiceTranscript: String = "",
        voiceAudioBase64: String = "",
        voiceDurationSec: Long = 0L,
        matchedJurisdiction: Jurisdiction?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("missingPersons").document()
        return try {
            val assignedTeamId = matchedJurisdiction?.assignedTeamId?.takeIf { it.isNotBlank() } ?: "UNASSIGNED"
            val authorizedUids = if (assignedTeamId != "UNASSIGNED") {
                matchedJurisdiction?.assignedMemberUids?.take(50).orEmpty()
            } else emptyList()

            val payload = mapOf(
                "reporterId" to uid,
                "personName" to personName.take(100).ifBlank { null },
                "approximateAge" to approximateAge.take(30).ifBlank { null },
                "description" to description.trim().take(1000),
                "lastKnownLat" to lastKnownLat.coerceIn(-90.0, 90.0),
                "lastKnownLng" to lastKnownLng.coerceIn(-180.0, 180.0),
                "lastKnownAddress" to lastKnownAddress.take(300).ifBlank { null },
                "lastSeenText" to lastSeenText.take(120).ifBlank { null },
                "clothingDetails" to clothingDetails.take(400).ifBlank { null },
                "reporterContact" to reporterContact.take(60).ifBlank { null },
                "additionalInfo" to additionalInfo.take(800).ifBlank { null },
                "voiceTranscript" to voiceTranscript.take(4000).ifBlank { null },
                "voiceAudioBase64" to voiceAudioBase64.take(260000).ifBlank { null },
                "voiceDurationSec" to voiceDurationSec.takeIf { it > 0L && voiceAudioBase64.isNotBlank() }?.coerceIn(1L, 120L),
                "status" to "REPORTED",
                "assignedTeamId" to assignedTeamId,
                "authorizedUids" to authorizedUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMissingPersonStatus(caseId: String, status: String, sightingNotes: String): Result<Unit> {
        val path = "missingPersons/$caseId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to status,
                    "sightingNotes" to sightingNotes.take(1000),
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

    // --- Rescue Resources ---

    fun observeTeamResources(uid: String, isAdmin: Boolean): Flow<List<RescueResource>> = flow {
        val path = "resources"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereArrayContains("authorizedUids", uid)
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(RescueResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    suspend fun addRescueResource(
        team: RescueTeam,
        category: String,
        label: String,
        quantity: Long,
        locationLabel: String,
        lat: Double,
        lng: Double
    ): Result<String> {
        val docRef = db.collection("resources").document()
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "teamId" to team.id,
                "authorizedUids" to (team.memberIds + uid).distinct().take(50),
                "category" to category.take(60),
                "label" to label.trim().take(120),
                "availableQuantity" to quantity.coerceAtLeast(0L),
                "allocatedQuantity" to 0L,
                "locationLabel" to locationLabel.take(200),
                "latitude" to lat.coerceIn(-90.0, 90.0),
                "longitude" to lng.coerceIn(-180.0, 180.0),
                "availabilityStatus" to if (quantity > 0) "AVAILABLE" else "UNAVAILABLE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun allocateResourceToSos(resource: RescueResource, sosId: String, allocateQty: Long): Result<Unit> {
        if (allocateQty <= 0L || allocateQty > resource.availableQuantity) {
            return Result.failure(IllegalArgumentException("Allocation quantity must be between 1 and ${resource.availableQuantity}."))
        }
        val path = "resources/${resource.id}"
        return try {
            requireUserId()
            val newAvail = resource.availableQuantity - allocateQty
            val newAlloc = resource.allocatedQuantity + allocateQty
            val newStatus = when {
                newAvail == 0L -> "DEPLOYED"
                newAvail <= 2L -> "LOW_STOCK"
                else -> "AVAILABLE"
            }
            db.document(path).update(
                mapOf(
                    "availableQuantity" to newAvail,
                    "allocatedQuantity" to newAlloc,
                    "availabilityStatus" to newStatus,
                    "assignedSosId" to sosId,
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

    // --- Satellite Intelligence Persistence ---

    fun observeSatelliteAnalyses(uid: String, isAdmin: Boolean): Flow<List<SatelliteAnalysisRecord>> = flow {
        val path = "satelliteAnalyses"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereArrayContains("authorizedUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SatelliteAnalysisRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .withErrorLog(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveSatelliteAnalysis(
        team: RescueTeam?,
        areaName: String,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        startDate: String,
        endDate: String,
        result: SatellitePipelineResult
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("satelliteAnalyses").document()
        return try {
            val authUids = ((team?.memberIds ?: emptyList()) + uid).distinct().take(50)
            val payload = mapOf(
                "teamId" to (team?.id ?: "ADMIN_COMMAND"),
                "authorizedUids" to authUids,
                "createdByUid" to uid,
                "areaName" to areaName.trim().take(150),
                "minLat" to minLat.coerceIn(-90.0, 90.0),
                "maxLat" to maxLat.coerceIn(-90.0, 90.0),
                "minLng" to minLng.coerceIn(-180.0, 180.0),
                "maxLng" to maxLng.coerceIn(-180.0, 180.0),
                "startDate" to startDate.take(40),
                "endDate" to endDate.take(40),
                "disasterFocus" to result.disasterFocus.take(60),
                "analysisMode" to result.mode.name,
                "sourceProductIds" to result.products.map { it.id }.take(20),
                "acquisitionDates" to result.products.map { it.acquisitionDateTime }.take(20),
                "timeDifferenceHours" to result.timeDifferenceHours,
                "processingStatus" to if (result.products.isEmpty()) "INSUFFICIENT_DATA" else "COMPLETED",
                "severity" to result.severity,
                "confidenceScore" to result.confidenceScore.coerceIn(0.0, 100.0),
                "affectedAreaSqKm" to result.affectedAreaSqKm,
                "estimatedFloodedSqKm" to result.estimatedFloodedSqKm,
                "methodology" to result.methodology.take(1500),
                "limitations" to result.limitations.take(1500),
                "resultsSummary" to result.message.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun overrideSatelliteSeverity(analysisId: String, severity: String, reason: String): Result<Unit> {
        if (reason.trim().length < 4) return Result.failure(IllegalArgumentException("Provide a reason for severity override."))
        val path = "satelliteAnalyses/$analysisId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "overrideSeverity" to severity,
                    "overrideReason" to reason.take(500),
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
}
