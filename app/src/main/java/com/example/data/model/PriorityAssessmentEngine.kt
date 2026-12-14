package com.example.data.model

data class PriorityAssessment(
    val level: String, // CRITICAL, HIGH, MEDIUM, LOW
    val score: Long,
    val reason: String,
    val evidence: String,
    val confidence: String
)

object PriorityAssessmentEngine {
    fun evaluate(
        disasterType: String,
        assistanceTypes: List<String>,
        peopleCount: Long,
        injuredPresent: String,
        injuredCount: Long,
        vulnerableGroups: List<String>,
        gpsAccuracyMeters: Double
    ): PriorityAssessment {
        var score = 20L
        val reasons = mutableListOf<String>()
        val evidence = mutableListOf<String>()

        if (injuredPresent == "YES" || injuredCount > 0) {
            val injuryBoost = (25L + (injuredCount.coerceAtMost(10L) * 4L)).coerceAtMost(45L)
            score += injuryBoost
            reasons.add("Injuries reported ($injuredCount)")
            evidence.add("injuredPresent=$injuredPresent, injuredCount=$injuredCount")
        } else if (injuredPresent == "UNSURE") {
            score += 10L
            reasons.add("Possible unconfirmed injuries")
            evidence.add("injuredPresent=UNSURE")
        }

        if (assistanceTypes.any { it.contains("Medical", ignoreCase = true) || it.contains("Rescue", ignoreCase = true) }) {
            score += 18L
            reasons.add("Life-safety rescue/medical assistance requested")
            evidence.add("assistance=${assistanceTypes.joinToString(",")}")
        }

        if (disasterType in listOf("Building collapse", "Tsunami", "Fire", "Earthquake", "Flood", "Landslide", "Cyclone")) {
            score += 15L
            reasons.add("High-hazard event ($disasterType)")
            evidence.add("disaster=$disasterType")
        }

        if (vulnerableGroups.isNotEmpty()) {
            score += (vulnerableGroups.size * 5L).coerceAtMost(15L)
            reasons.add("Vulnerable groups present (${vulnerableGroups.joinToString(", ")})")
            evidence.add("vulnerable=${vulnerableGroups.joinToString(",")}")
        }

        if (peopleCount >= 5L) {
            score += 10L
            reasons.add("Group size $peopleCount people")
            evidence.add("peopleCount=$peopleCount")
        } else if (peopleCount >= 2L) {
            score += 4L
            evidence.add("peopleCount=$peopleCount")
        }

        val clampedScore = score.coerceIn(0L, 100L)
        val level = when {
            clampedScore >= 75L -> "CRITICAL"
            clampedScore >= 55L -> "HIGH"
            clampedScore >= 35L -> "MEDIUM"
            else -> "LOW"
        }

        val confidence = when {
            gpsAccuracyMeters in 0.1..50.0 -> "HIGH (GPS ±${gpsAccuracyMeters.toInt()}m)"
            gpsAccuracyMeters > 50.0 -> "MEDIUM (GPS ±${gpsAccuracyMeters.toInt()}m)"
            else -> "LOW (Manual/Unverified GPS)"
        }

        return PriorityAssessment(
            level = level,
            score = clampedScore,
            reason = if (reasons.isEmpty()) "Standard assistance request" else reasons.joinToString(" • "),
            evidence = evidence.joinToString("; "),
            confidence = confidence
        )
    }
}
