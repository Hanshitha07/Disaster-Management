package com.example.data.remote

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueResource
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.model.SosReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AstraReportType(val title: String) {
    INDIVIDUAL_SOS("1. Individual SOS Report"),
    DAILY_EMERGENCY("2. Daily Emergency Report"),
    AREA_SITUATION("3. Village / Ward Situation Report"),
    DISASTER_SEVERITY("4. Disaster Severity Report"),
    RESOURCE_ALLOCATION("5. Resource Allocation Report"),
    MISSING_PERSON("6. Missing-Person Report"),
    COMPLETED_RESCUE("7. Completed Rescue Report"),
    UNRESOLVED_EMERGENCY("8. Unresolved Emergency Report"),
    SATELLITE_ANALYSIS("9. Satellite Analysis Report")
}

data class FilteredReportDataset(
    val sosList: List<SosReport>,
    val resources: List<RescueResource>,
    val missingPersons: List<MissingPersonCase>,
    val satelliteAnalyses: List<SatelliteAnalysisRecord>
)

object PdfReportGenerator {
    fun filterDataset(
        areaFilter: String,
        sosList: List<SosReport>,
        resources: List<RescueResource>,
        missingPersons: List<MissingPersonCase>,
        satelliteAnalyses: List<SatelliteAnalysisRecord>
    ): FilteredReportDataset {
        val needle = areaFilter.trim().lowercase(Locale.US)
        if (needle.isBlank()) {
            return FilteredReportDataset(sosList, resources, missingPersons, satelliteAnalyses)
        }
        return FilteredReportDataset(
            sosList = sosList.filter { sos ->
                listOf(sos.nearbyAddress, sos.assignedTeamName, sos.disasterType, sos.citizenName, sos.jurisdictionId)
                    .any { it.lowercase(Locale.US).contains(needle) }
            },
            resources = resources.filter { res ->
                listOf(res.locationLabel, res.label, res.category)
                    .any { it.lowercase(Locale.US).contains(needle) }
            },
            missingPersons = missingPersons.filter { mp ->
                listOf(mp.lastKnownAddress, mp.personName, mp.description)
                    .any { it.lowercase(Locale.US).contains(needle) }
            },
            satelliteAnalyses = satelliteAnalyses.filter { sat ->
                listOf(sat.areaName, sat.disasterFocus, sat.analysisMode)
                    .any { it.lowercase(Locale.US).contains(needle) }
            }
        )
    }

    fun generatePdf(
        context: Context,
        reportType: AstraReportType,
        areaFilter: String,
        preparedBy: String,
        sosList: List<SosReport>,
        resources: List<RescueResource>,
        missingPersons: List<MissingPersonCase>,
        satelliteAnalyses: List<SatelliteAnalysisRecord>
    ): Result<Uri> {
        return try {
            val filtered = filterDataset(areaFilter, sosList, resources, missingPersons, satelliteAnalyses)
            val filteredSosList = filtered.sosList
            val filteredResources = filtered.resources
            val filteredMissing = filtered.missingPersons
            val filteredSatellite = filtered.satelliteAnalyses

            val reportDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val timestampSlug = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val pdfFile = File(reportDir, "ASTRA_${reportType.name}_$timestampSlug.pdf")

            val doc = PdfDocument()
            val pageWidth = 595 // A4 points
            val pageHeight = 842
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            val headerPaint = Paint().apply {
                color = Color.rgb(35, 49, 74) // #23314A
                textSize = 18f
                isFakeBoldText = true
            }
            val subPaint = Paint().apply {
                color = Color.rgb(219, 128, 132) // #DB8084
                textSize = 11f
                isFakeBoldText = true
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(35, 49, 74)
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 36, 48)
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(143, 161, 177)
                strokeWidth = 1f
            }

            var y = 48f
            fun ensureSpace(needed: Float = 24f) {
                if (y + needed > pageHeight - 48f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun writeLine(text: String, paint: Paint = bodyPaint, step: Float = 16f) {
                val maxChars = 84
                val lines = text.split('\n').flatMap { line ->
                    line.chunked(maxChars).ifEmpty { listOf("") }
                }
                for (chunk in lines) {
                    ensureSpace(step)
                    canvas.drawText(chunk, 40f, y, paint)
                    y += step
                }
            }

            // ASTRA Branding Header
            writeLine("ASTRA — ADAPTIVE SITUATIONAL TRACKING & RESCUE ASSISTANCE", headerPaint, 20f)
            writeLine("${reportType.title}  |  Report ID: RPT-$timestampSlug", subPaint, 16f)
            writeLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())}  |  Area: ${areaFilter.ifBlank { "All Jurisdictions" }}", bodyPaint, 14f)
            writeLine("Prepared By: $preparedBy  |  Approval: ______________________", bodyPaint, 18f)
            canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
            y += 18f

            // Operational Summary from live Firestore data
            val criticalCount = filteredSosList.count { it.priority == "CRITICAL" }
            val highCount = filteredSosList.count { it.priority == "HIGH" }
            val resolvedCount = filteredSosList.count { it.status in listOf("RESOLVED", "CLOSED") }
            val pendingCount = filteredSosList.count { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }

            writeLine("LIVE FIRESTORE OPERATIONAL SUMMARY", sectionPaint, 18f)
            writeLine("Total SOS Records: ${filteredSosList.size}  |  Critical: $criticalCount  |  High: $highCount  |  Resolved/Closed: $resolvedCount  |  Pending: $pendingCount", bodyPaint, 16f)
            writeLine("Resources Tracked: ${filteredResources.size}  |  Missing Person Cases: ${filteredMissing.size}  |  Satellite Analyses: ${filteredSatellite.size}", bodyPaint, 20f)

            when (reportType) {
                AstraReportType.RESOURCE_ALLOCATION -> {
                    writeLine("RESOURCE ALLOCATION & INVENTORY", sectionPaint, 18f)
                    if (filteredResources.isEmpty()) writeLine("No live resources matching filter in Firestore.")
                    filteredResources.forEach { res ->
                        writeLine("• [${res.category}] ${res.label}: Available=${res.availableQuantity}, Allocated=${res.allocatedQuantity}, Status=${res.availabilityStatus}, Location=${res.locationLabel}")
                    }
                }
                AstraReportType.MISSING_PERSON -> {
                    writeLine("MISSING-PERSON CASES (RESTRICTED)", sectionPaint, 18f)
                    if (filteredMissing.isEmpty()) writeLine("No missing-person records matching filter.")
                    filteredMissing.forEach { mp ->
                        writeLine("• Case ${mp.id.take(8)} | ${mp.personName.ifBlank { "Unnamed" }} (${mp.approximateAge}) | Status=${mp.status} | Last: ${mp.lastKnownAddress.ifBlank { "${mp.lastKnownLat}, ${mp.lastKnownLng}" }}")
                        if (mp.sightingNotes.isNotBlank()) writeLine("   Sighting: ${mp.sightingNotes}")
                    }
                }
                AstraReportType.SATELLITE_ANALYSIS -> {
                    writeLine("ASTRA EARTH INTELLIGENCE — SATELLITE ANALYSES", sectionPaint, 18f)
                    if (filteredSatellite.isEmpty()) writeLine("No saved Copernicus satellite analyses matching filter.")
                    filteredSatellite.forEach { sat ->
                        writeLine("• ${sat.areaName} | Mode=${sat.analysisMode} | Severity=${sat.overrideSeverity.ifBlank { sat.severity }} | Conf=${sat.confidenceScore.toInt()}%")
                        writeLine("   Products: ${sat.sourceProductIds.joinToString(", ").ifBlank { "None" }}")
                        writeLine("   Limitations: ${sat.limitations}")
                    }
                }
                else -> {
                    val reportSos = when (reportType) {
                        AstraReportType.COMPLETED_RESCUE -> filteredSosList.filter { it.status in listOf("RESOLVED", "CLOSED") }
                        AstraReportType.UNRESOLVED_EMERGENCY -> filteredSosList.filter { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }
                        AstraReportType.INDIVIDUAL_SOS -> filteredSosList.take(1)
                        else -> filteredSosList
                    }
                    writeLine("SOS CASE DETAILS (${reportSos.size})", sectionPaint, 18f)
                    if (reportSos.isEmpty()) writeLine("No matching SOS records in Firestore.")
                    reportSos.forEach { sos ->
                        writeLine("• SOS ${sos.id.take(8)} | ${sos.disasterType} | Priority=${sos.priority} (${sos.priorityScore}) | Status=${sos.status}")
                        writeLine("   People=${sos.peopleCount}, Injured=${sos.injuredCount}, Team=${sos.assignedTeamName.ifBlank { sos.assignedTeamId }}")
                        writeLine("   Coords=${String.format(Locale.US, "%.5f, %.5f", sos.latitude, sos.longitude)} (±${sos.gpsAccuracy.toInt()}m) ${sos.nearbyAddress}")
                        writeLine("   Needs: ${sos.assistanceTypes.joinToString(", ")}")
                        if (sos.assistanceProvided.isNotBlank()) writeLine("   Assistance Provided: ${sos.assistanceProvided}")
                        if (sos.resourcesConsumed.isNotBlank()) writeLine("   Resources Consumed: ${sos.resourcesConsumed}")
                        y += 4f
                    }
                }
            }

            doc.finishPage(page)
            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
