package com.example

import com.example.core.audio.MAX_VOICE_BASE64_LENGTH
import com.example.core.audio.VoiceAudioUtils
import com.example.core.location.GeoMath
import com.example.data.model.CaseMessage
import com.example.data.model.MissingPersonCase
import com.example.data.model.PriorityAssessmentEngine
import com.example.data.model.RescueResource
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.model.SosReport
import com.example.data.remote.PdfReportGenerator
import com.example.ui.components.GeoMapProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `priority engine assigns CRITICAL when injured and vulnerable life-safety SOS`() {
        val eval = PriorityAssessmentEngine.evaluate(
            disasterType = "Building collapse",
            assistanceTypes = listOf("Rescue / evacuation", "Medical assistance"),
            peopleCount = 6L,
            injuredPresent = "YES",
            injuredCount = 3L,
            vulnerableGroups = listOf("Children", "Elderly people"),
            gpsAccuracyMeters = 12.0
        )
        assertEquals("CRITICAL", eval.level)
        assertTrue(eval.score >= 75L)
        assertTrue(eval.confidence.startsWith("HIGH"))
    }

    @Test
    fun `priority engine assigns LOW for non-injured minor request`() {
        val eval = PriorityAssessmentEngine.evaluate(
            disasterType = "Other emergency",
            assistanceTypes = listOf("Food"),
            peopleCount = 1L,
            injuredPresent = "NO",
            injuredCount = 0L,
            vulnerableGroups = emptyList(),
            gpsAccuracyMeters = 0.0
        )
        assertEquals("LOW", eval.level)
        assertTrue(eval.confidence.startsWith("LOW"))
    }

    @Test
    fun `geo math haversine and bounding box area are physically accurate`() {
        // ~111 km per degree of latitude
        val dist = GeoMath.haversineKm(16.0, 80.0, 17.0, 80.0)
        assertTrue(dist in 110.0..112.5)
        val area = GeoMath.boundingBoxAreaSqKm(16.0, 17.0, 80.0, 81.0)
        assertTrue(area > 11_000.0 && area < 12_500.0)
    }

    @Test
    fun `map projection converts lat lng to tile XY and back accurately`() {
        val lat = 16.5062
        val lng = 80.6480
        val (tx, ty) = GeoMapProjection.latLngToTileXY(lat, lng, 14)
        val (roundLat, roundLng) = GeoMapProjection.tileXYToLatLng(tx, ty, 14)
        assertEquals(lat, roundLat, 1e-5)
        assertEquals(lng, roundLng, 1e-5)

        val closeZoom = GeoMapProjection.computeFitZoom(listOf(16.50 to 80.64, 16.51 to 80.65))
        val wideZoom = GeoMapProjection.computeFitZoom(listOf(13.0 to 77.5, 17.4 to 80.6))
        assertTrue(closeZoom > wideZoom)
    }

    @Test
    fun `pdf dataset filter narrows all collections by area keyword case-insensitively`() {
        val sos = listOf(
            SosReport(id = "1", nearbyAddress = "Vijayawada Ward 4", disasterType = "Flood"),
            SosReport(id = "2", nearbyAddress = "Guntur Town", disasterType = "Fire")
        )
        val res = listOf(
            RescueResource(id = "r1", label = "Boat A", locationLabel = "Vijayawada Depot"),
            RescueResource(id = "r2", label = "Truck B", locationLabel = "Nellore Base")
        )
        val mp = listOf(
            MissingPersonCase(id = "m1", personName = "Raju", lastKnownAddress = "Vijayawada Canal"),
            MissingPersonCase(id = "m2", personName = "Sita", lastKnownAddress = "Kakinada")
        )
        val sat = listOf(
            SatelliteAnalysisRecord(id = "s1", areaName = "Vijayawada Flood Zone"),
            SatelliteAnalysisRecord(id = "s2", areaName = "Vizag Coast")
        )
        val filtered = PdfReportGenerator.filterDataset("vijayawada", sos, res, mp, sat)
        assertEquals(1, filtered.sosList.size)
        assertEquals(1, filtered.resources.size)
        assertEquals(1, filtered.missingPersons.size)
        assertEquals(1, filtered.satelliteAnalyses.size)
    }

    @Test
    fun `voice message formatting and payload defaults stay within Firestore limits`() {
        assertEquals("0:00", VoiceAudioUtils.formatDuration(-3L))
        assertEquals("0:09", VoiceAudioUtils.formatDuration(9L))
        assertEquals("1:15", VoiceAudioUtils.formatDuration(75L))
        assertTrue(MAX_VOICE_BASE64_LENGTH <= 260_000)

        val sos = SosReport(voiceAudioBase64 = "abc", voiceDurationSec = 12L)
        val mp = MissingPersonCase(voiceAudioBase64 = "def", voiceDurationSec = 8L, voiceTranscript = "Red shirt")
        val msg = CaseMessage(voiceAudioBase64 = "ghi", voiceDurationSec = 5L)
        assertEquals(12L, sos.voiceDurationSec)
        assertEquals("Red shirt", mp.voiceTranscript)
        assertEquals(5L, msg.voiceDurationSec)
    }
}
