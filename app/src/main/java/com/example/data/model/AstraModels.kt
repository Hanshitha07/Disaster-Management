package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val emergencyContact: String = "",
    val role: String = "CITIZEN",
    val teamId: String = "",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RescueTeam(
    @DocumentId val id: String = "",
    val teamName: String = "",
    val jurisdictionId: String = "",
    val jurisdictionName: String = "",
    val village: String = "",
    val ward: String = "",
    val town: String = "",
    val district: String = "",
    val leaderId: String = "",
    val memberIds: List<String> = emptyList(),
    val approvalStatus: String = "PENDING",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val teamLat: Double = 0.0,
    val teamLng: Double = 0.0,
    val sharingLocation: Boolean = false,
    val lastLocationAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Jurisdiction(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = "DISTRICT",
    val minLat: Double = 0.0,
    val maxLat: Double = 0.0,
    val minLng: Double = 0.0,
    val maxLng: Double = 0.0,
    val centerLat: Double = 0.0,
    val centerLng: Double = 0.0,
    val assignedTeamId: String = "UNASSIGNED",
    val assignedTeamName: String = "",
    val assignedMemberUids: List<String> = emptyList(),
    val ackTimeoutMinutes: Long = 10L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SosReport(
    @DocumentId val id: String = "",
    val citizenId: String = "",
    val citizenName: String = "",
    val contactPhone: String = "",
    val emergencyContact: String = "",
    val disasterType: String = "",
    val assistanceTypes: List<String> = emptyList(),
    val peopleCount: Long = 1L,
    val injuredPresent: String = "NO",
    val injuredCount: Long = 0L,
    val urgentInjuryNotes: String = "",
    val vulnerableGroups: List<String> = emptyList(),
    val additionalNotes: String = "",
    val voiceTranscript: String = "",
    val voiceAudioBase64: String = "",
    val voiceDurationSec: Long = 0L,
    val photoSummary: String = "",
    val aiSummary: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val gpsAccuracy: Double = 0.0,
    val nearbyAddress: String = "",
    val locationSharingEnabled: Boolean = false,
    val lastLocationUpdate: Timestamp? = null,
    val priority: String = "MEDIUM",
    val priorityScore: Long = 50L,
    val priorityReason: String = "",
    val priorityEvidence: String = "",
    val priorityConfidence: String = "MEDIUM",
    val priorityOverrideReason: String = "",
    val jurisdictionId: String = "",
    val assignedTeamId: String = "UNASSIGNED",
    val assignedTeamName: String = "",
    val authorizedUids: List<String> = emptyList(),
    val status: String = "SUBMITTED",
    val acceptedByUid: String = "",
    val acceptedAt: Timestamp? = null,
    val dispatchedConfirmed: Boolean = false,
    val dispatchedAt: Timestamp? = null,
    val arrivedAt: Timestamp? = null,
    val completedConfirmed: Boolean = false,
    val completedAt: Timestamp? = null,
    val assistanceProvided: String = "",
    val resourcesConsumed: String = "",
    val remainingNeeds: String = "",
    val closureOverrideReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MissingPersonCase(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val personName: String = "",
    val approximateAge: String = "",
    val description: String = "",
    val lastKnownLat: Double = 0.0,
    val lastKnownLng: Double = 0.0,
    val lastKnownAddress: String = "",
    val lastSeenText: String = "",
    val clothingDetails: String = "",
    val reporterContact: String = "",
    val additionalInfo: String = "",
    val voiceTranscript: String = "",
    val voiceAudioBase64: String = "",
    val voiceDurationSec: Long = 0L,
    val status: String = "REPORTED",
    val sightingNotes: String = "",
    val assignedTeamId: String = "UNASSIGNED",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RescueDispatch(
    @DocumentId val id: String = "",
    val sosId: String = "",
    val teamId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val citizenId: String = "",
    val assignedPersonnel: String = "",
    val vehicleOrEquipment: String = "",
    val assistanceCategory: String = "",
    val assignedResourceIds: List<String> = emptyList(),
    val dispatchStatus: String = "DISPATCHED",
    val dispatchedAt: Timestamp? = null,
    val arrivedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RescueResource(
    @DocumentId val id: String = "",
    val teamId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val category: String = "",
    val label: String = "",
    val availableQuantity: Long = 0L,
    val allocatedQuantity: Long = 0L,
    val locationLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val availabilityStatus: String = "AVAILABLE",
    val assignedSosId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafeShelter(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "SHELTER",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val contactDetails: String = "",
    val capacity: Long = 0L,
    val occupancy: Long = 0L,
    val operationalStatus: String = "OPEN",
    val facilities: String = "",
    val verified: Boolean = false,
    val verifiedByUid: String = "",
    val createdByUid: String = "",
    val teamId: String = "",
    val lastVerifiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SatelliteAnalysisRecord(
    @DocumentId val id: String = "",
    val teamId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val areaName: String = "",
    val minLat: Double = 0.0,
    val maxLat: Double = 0.0,
    val minLng: Double = 0.0,
    val maxLng: Double = 0.0,
    val startDate: String = "",
    val endDate: String = "",
    val disasterFocus: String = "",
    val analysisMode: String = "OPTICAL_SAR_FUSION",
    val sourceProductIds: List<String> = emptyList(),
    val acquisitionDates: List<String> = emptyList(),
    val timeDifferenceHours: Double = 0.0,
    val processingStatus: String = "COMPLETED",
    val severity: String = "INSUFFICIENT_DATA",
    val confidenceScore: Double = 0.0,
    val affectedAreaSqKm: Double = 0.0,
    val estimatedFloodedSqKm: Double = 0.0,
    val methodology: String = "",
    val limitations: String = "",
    val overrideSeverity: String = "",
    val overrideReason: String = "",
    val resultsSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val sosId: String = "",
    val type: String = "",
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaseMessage(
    @DocumentId val id: String = "",
    val sosId: String = "",
    val senderId: String = "",
    val senderRole: String = "CITIZEN",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val message: String = "",
    val voiceAudioBase64: String = "",
    val voiceDurationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
