package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AstraStrings
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraCoral
import com.example.core.theme.AstraCoralSoft
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.core.theme.AstraNavyDark
import com.example.core.theme.AstraOffWhite
import com.example.core.theme.AstraSlateLight
import com.example.ui.components.AstraTopBar
import com.example.ui.viewmodel.AstraSessionState

@Composable
fun LandingScreen(
    session: AstraSessionState,
    strings: AstraStrings,
    authError: String?,
    showRescueAgencyDialog: Boolean,
    onDismissRescueAgencyDialog: () -> Unit,
    onVerifyRescueAgencyEmail: (String) -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSelectCitizen: () -> Unit,
    onSelectRescueTeam: () -> Unit,
    onSelectAdmin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AstraOffWhite)
    ) {
        AstraTopBar(
            portalLabel = "COMMAND GATEWAY",
            language = session.language,
            strings = strings,
            bandwidthTier = session.networkStatus.tier,
            dataSaver = session.dataSaver,
            isSignedIn = session.uid != null,
            showHomeSwitch = false,
            onLanguageSelected = onLanguageSelected,
            onToggleDataSaver = onToggleDataSaver,
            onSwitchPortal = {},
            onSignOut = onSignOutClick
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Banner with bundled earth artwork
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_astra_earth_hero,
                        contentDescription = "ASTRA earth situational awareness satellite telemetry illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        AstraNavyDark.copy(alpha = 0.35f),
                                        AstraNavyDark.copy(alpha = 0.88f)
                                    )
                                )
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            Surface(
                                color = AstraCoral,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "SAT-LINK & LIVE GPS COORDINATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AstraNavyDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.appSubtitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.platformSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraSlateLight
                            )
                        }
                    }
                }

                // Authentication Card (Google Sign-In via Credential Manager)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AstraCardWhite,
                    border = BorderStroke(1.dp, AstraBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (session.uid != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Signed in",
                                    tint = AstraEmerald
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.displayName.ifBlank { "Authenticated User" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AstraCharcoal
                                    )
                                    Text(
                                        text = buildString {
                                            append(session.email.ifBlank { session.uid })
                                            if (session.isAdmin) append(" • Verified Admin")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AstraMutedText
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Account & Cloud Sync",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AstraNavy
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Sign in with Google to transmit live SOS alerts, coordinate with rescue teams, or manage dispatches. Citizens offline can also prepare SOS drafts in the local queue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraMutedText
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onSignInClick,
                                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.signInWithGoogle, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (!authError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(color = AstraEmergencyRedBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = authError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AstraEmergencyRed,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Role Selection Cards
                RoleSelectionCard(
                    title = strings.citizenRoleTitle,
                    description = strings.citizenRoleDesc,
                    icon = Icons.Default.Emergency,
                    accentColor = AstraEmergencyRed,
                    badgeText = if (session.queuedSosList.isNotEmpty()) "${session.queuedSosList.size} Queued" else "Any Citizen Email",
                    testTag = "role_citizen_card",
                    onClick = onSelectCitizen
                )

                val isRescueAuthorized = com.example.core.firebase.GovernmentAuthPolicy.isOfficialRescueEmail(session.email, session.isAdmin) ||
                    com.example.core.firebase.GovernmentAuthPolicy.isOfficialRescueEmail(session.rescueAgencyEmail, session.isAdmin)
                RoleSelectionCard(
                    title = strings.rescueRoleTitle,
                    description = "Responder command: manage SOS alerts, missing persons & Optical+SAR fusion. Accepts non-Gmail agency emails or domains (e.g. name@rescue1.com or name.rescue1.com).",
                    icon = Icons.Default.HealthAndSafety,
                    accentColor = AstraNavy,
                    badgeText = when {
                        session.uid == null -> "Non-Gmail / Rescue Email"
                        isRescueAuthorized -> "Rescue Email Verified"
                        else -> "Enter Rescue Email"
                    },
                    testTag = "role_rescue_card",
                    onClick = onSelectRescueTeam
                )

                // Always show Government Authority & Team Assignment portal
                RoleSelectionCard(
                    title = strings.adminPortalTitle,
                    description = "Government Command: verify official rescue agencies, assign rescue teams directly to citizen SOS alerts, define village/district jurisdictions, and audit operations.",
                    icon = Icons.Default.AdminPanelSettings,
                    accentColor = AstraCoral,
                    badgeText = if (session.isAdmin) "Verified Gov Command" else "Gov Auth Required",
                    testTag = "role_admin_card",
                    onClick = onSelectAdmin
                )

                // Emergency Disclaimer
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AstraCoralSoft.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, AstraCoral.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = "Emergency notice",
                            tint = AstraNavyDark,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.emergencyDisclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            color = AstraNavyDark
                        )
                    }
                }

                // Network telemetry info strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AstraEmeraldBg.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = AstraEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Network: ${session.networkStatus.transportLabel} (${session.networkStatus.downstreamKbps} kbps) • Adaptive UI active",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraCharcoal
                        )
                    }
                }
            }
        }
    }

    if (showRescueAgencyDialog) {
        var agencyInput by remember(session.rescueAgencyEmail) { mutableStateOf(session.rescueAgencyEmail) }
        var inputErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = onDismissRescueAgencyDialog,
            title = {
                Text(
                    text = "Rescue Unit Email / Domain",
                    fontWeight = FontWeight.Bold,
                    color = AstraNavy
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Personal Gmail accounts are blocked for normal citizens. Enter a custom rescue email or organization domain (e.g. name@rescue1.com, name.rescue1.com, or unit@ndrf.gov.in) to continue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraCharcoal
                    )
                    OutlinedTextField(
                        value = agencyInput,
                        onValueChange = { agencyInput = it; inputErr = null },
                        label = { Text("Rescue Email or Domain *") },
                        placeholder = { Text("e.g. name@rescue1.com or name.rescue1.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rescue_agency_email_input")
                    )
                    if (!inputErr.isNullOrBlank()) {
                        Text(inputErr!!, style = MaterialTheme.typography.bodySmall, color = AstraEmergencyRed)
                    }
                    TextButton(onClick = {
                        onDismissRescueAgencyDialog()
                        onSignInClick()
                    }) {
                        Text("Or switch Google Account", color = AstraNavy)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = agencyInput.trim()
                        if (com.example.core.firebase.GovernmentAuthPolicy.isOfficialRescueEmail(trimmed, session.isAdmin)) {
                            onVerifyRescueAgencyEmail(trimmed)
                        } else {
                            inputErr = "Enter a valid non-Gmail rescue email or domain (e.g. name@rescue1.com or name.rescue1.com)."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AstraNavy),
                    modifier = Modifier.height(48.dp).testTag("rescue_agency_email_confirm_btn")
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDismissRescueAgencyDialog, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AstraCardWhite),
        border = BorderStroke(1.5.dp, AstraBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AstraMutedText
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open $title",
                tint = AstraNavy
            )
        }
    }
}
