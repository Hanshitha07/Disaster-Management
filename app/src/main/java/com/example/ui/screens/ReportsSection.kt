package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.data.model.MissingPersonCase
import com.example.data.model.RescueResource
import com.example.data.model.SatelliteAnalysisRecord
import com.example.data.model.SosReport
import com.example.data.remote.AstraReportType
import com.example.ui.viewmodel.RescueOpsViewModel

@Composable
fun ReportsSection(
    preparedBy: String,
    sosList: List<SosReport>,
    resources: List<RescueResource>,
    missingPersons: List<MissingPersonCase>,
    satelliteAnalyses: List<SatelliteAnalysisRecord>,
    viewModel: RescueOpsViewModel
) {
    val context = LocalContext.current
    var areaFilter by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val filtered = remember(areaFilter, sosList, resources, missingPersons, satelliteAnalyses) {
        com.example.data.remote.PdfReportGenerator.filterDataset(
            areaFilter = areaFilter,
            sosList = sosList,
            resources = resources,
            missingPersons = missingPersons,
            satelliteAnalyses = satelliteAnalyses
        )
    }
    val fSos = filtered.sosList
    val fRes = filtered.resources
    val fMissing = filtered.missingPersons
    val fSat = filtered.satelliteAnalyses

    Text("Official Operational Reports & PDF Export", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AstraNavy)
    Text(
        text = "All reports are generated strictly from live Firestore records — zero fabricated placeholders.",
        style = MaterialTheme.typography.bodySmall,
        color = AstraMutedText
    )

    Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = areaFilter,
                onValueChange = { areaFilter = it },
                label = { Text("Area / Village / Ward / District Filter (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Matching Counts — SOS: ${fSos.size} • Resources: ${fRes.size} • Missing Persons: ${fMissing.size} • Satellite Records: ${fSat.size}",
                style = MaterialTheme.typography.labelMedium,
                color = AstraCharcoal,
                fontWeight = FontWeight.SemiBold
            )
            if (!statusNotice.isNullOrBlank()) {
                Text(statusNotice!!, style = MaterialTheme.typography.bodySmall, color = AstraEmerald)
            }
        }
    }

    AstraReportType.entries.forEach { reportType ->
        Surface(color = AstraCardWhite, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AstraBorder)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(reportType.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AstraNavy)
                    Text(
                        text = when (reportType) {
                            AstraReportType.OVERALL_OPERATIONAL -> "Complete bundle: ${fSos.size} SOS • ${fRes.size} resources • ${fMissing.size} missing • ${fSat.size} satellite runs"
                            AstraReportType.COMPLETED_RESCUE -> "${fSos.count { it.status in listOf("RESOLVED", "CLOSED") }} resolved/closed cases"
                            AstraReportType.UNRESOLVED_EMERGENCY -> "${fSos.count { it.status !in listOf("RESOLVED", "CLOSED", "CANCELLED") }} unresolved emergencies"
                            AstraReportType.RESOURCE_ALLOCATION -> "${fRes.size} resource records"
                            AstraReportType.MISSING_PERSON -> "${fMissing.size} restricted cases"
                            AstraReportType.SATELLITE_ANALYSIS -> "${fSat.size} saved Copernicus runs"
                            else -> "${fSos.size} live SOS records"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraMutedText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val dlRes = viewModel.downloadPdfToDevice(reportType, areaFilter, preparedBy)
                            statusNotice = dlRes.fold(
                                onSuccess = { savedPath -> "Saved ${reportType.title} to $savedPath" },
                                onFailure = { err -> "Download error: ${err.localizedMessage}" }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald),
                        modifier = Modifier.height(48.dp).testTag("download_pdf_${reportType.name.lowercase()}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download PDF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Download", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            val res = viewModel.generatePdfReport(reportType, areaFilter, preparedBy)
                            res.onSuccess { uri ->
                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/pdf")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val opened = runCatching { context.startActivity(viewIntent) }.isSuccess
                                statusNotice = if (opened) {
                                    "Opened ${reportType.title} PDF."
                                } else {
                                    "PDF generated (use Download or Share button)."
                                }
                            }.onFailure { err ->
                                statusNotice = "PDF error: ${err.localizedMessage}"
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("export_pdf_${reportType.name.lowercase()}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "View PDF", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            val res = viewModel.generatePdfReport(reportType, areaFilter, preparedBy)
                            res.onSuccess { uri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                if (runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share ${reportType.title}")) }.isFailure) {
                                    statusNotice = "No share target available for PDF."
                                }
                            }.onFailure { err ->
                                statusNotice = "PDF error: ${err.localizedMessage}"
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("share_pdf_${reportType.name.lowercase()}")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share PDF", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
