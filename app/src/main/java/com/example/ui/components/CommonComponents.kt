package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.VoiceRecordingPayload
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AstraStrings
import com.example.core.network.BandwidthTier
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraCoral
import com.example.core.theme.AstraCoralSoft
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraHighAmber
import com.example.core.theme.AstraHighAmberBg
import com.example.core.theme.AstraMediumBlue
import com.example.core.theme.AstraMediumBlueBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import com.example.core.theme.AstraNavyDark
import com.example.core.theme.AstraSlateLight
import com.example.data.model.CaseMessage
import com.example.data.model.SosReport

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AstraTopBar(
    portalLabel: String,
    language: AppLanguage,
    strings: AstraStrings,
    bandwidthTier: BandwidthTier,
    dataSaver: Boolean,
    isSignedIn: Boolean,
    showHomeSwitch: Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSwitchPortal: () -> Unit,
    onSignOut: () -> Unit
) {
    var langExpanded by remember { mutableStateOf(false) }

    Surface(
        color = AstraNavy,
        contentColor = Color.White,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showHomeSwitch) {
                        IconButton(
                            onClick = onSwitchPortal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("switch_portal_button")
                        ) {
                            Icon(
                                Icons.Default.Home,
                                contentDescription = "Return to portal selection",
                                tint = Color.White
                            )
                        }
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ASTRA",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = AstraCoral,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = portalLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstraNavyDark,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraSlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { langExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("language_selector_button")
                        ) {
                            Icon(
                                Icons.Default.Language,
                                contentDescription = "Select language",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = langExpanded,
                            onDismissRequest = { langExpanded = false }
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = lang.nativeLabel,
                                            fontWeight = if (lang == language) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        langExpanded = false
                                        onLanguageSelected(lang)
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onToggleDataSaver(!dataSaver) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("data_saver_toggle")
                    ) {
                        Icon(
                            Icons.Default.DataSaverOn,
                            contentDescription = strings.dataSaver,
                            tint = if (dataSaver) AstraCoral else Color.White.copy(alpha = 0.78f)
                        )
                    }

                    if (isSignedIn) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = strings.signOut,
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BandwidthBadge(tier = bandwidthTier, strings = strings)
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = language.nativeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (dataSaver) {
                    Surface(
                        color = AstraCoralSoft,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${strings.dataSaver}: ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraNavyDark,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BandwidthBadge(tier: BandwidthTier, strings: AstraStrings) {
    val (label, bg, fg, icon) = when (tier) {
        BandwidthTier.OFFLINE -> Quad(strings.offlineMode, AstraEmergencyRedBg, AstraEmergencyRed, Icons.Default.SignalWifiOff)
        BandwidthTier.LOW_BANDWIDTH -> Quad(strings.lowBandwidth, AstraHighAmberBg, AstraHighAmber, Icons.Default.SignalCellularAlt)
        BandwidthTier.MEDIUM_BANDWIDTH -> Quad(strings.mediumBandwidth, AstraMediumBlueBg, AstraMediumBlue, Icons.Default.SignalCellularAlt)
        BandwidthTier.HIGH_BANDWIDTH -> Quad(strings.highBandwidth, AstraEmeraldBg, AstraEmerald, Icons.Default.SignalCellularAlt)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun PriorityBadge(priority: String, score: Long? = null) {
    val (bg, fg) = when (priority.uppercase()) {
        "CRITICAL" -> AstraEmergencyRed to Color.White
        "HIGH" -> AstraHighAmberBg to AstraHighAmber
        "MEDIUM" -> AstraMediumBlueBg to AstraMediumBlue
        else -> AstraEmeraldBg to AstraEmerald
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = if (priority.uppercase() == "CRITICAL") null else BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Text(
            text = if (score != null) "$priority ($score)" else priority,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusPill(status: String, strings: AstraStrings) {
    val label = strings.statusLabels[status] ?: status
    val (bg, fg) = when (status) {
        "RESOLVED", "CLOSED", "FOUND_SAFE", "APPROVED" -> AstraEmeraldBg to AstraEmerald
        "CANCELLED", "REJECTED", "SUSPENDED" -> AstraEmergencyRedBg to AstraEmergencyRed
        "DISPATCHED", "EN_ROUTE", "ARRIVED", "ASSISTANCE_IN_PROGRESS" -> AstraMediumBlueBg to AstraMediumBlue
        else -> AstraHighAmberBg to AstraHighAmber
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private val SOS_STAGE_ORDER = listOf(
    "SUBMITTED",
    "ACKNOWLEDGED",
    "TEAM_ASSIGNED",
    "DISPATCHED",
    "EN_ROUTE",
    "ARRIVED",
    "ASSISTANCE_IN_PROGRESS",
    "RESOLVED",
    "CLOSED"
)

@Composable
fun SosTimelineStepper(currentStatus: String, strings: AstraStrings) {
    val currentIdx = SOS_STAGE_ORDER.indexOf(currentStatus)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SOS_STAGE_ORDER.forEachIndexed { idx, stage ->
            val reached = currentIdx >= idx && currentStatus != "CANCELLED"
            val isCurrent = currentStatus == stage
            Surface(
                color = when {
                    isCurrent -> AstraNavy
                    reached -> AstraEmeraldBg
                    else -> Color(0xFFF0F2F5)
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isCurrent) AstraNavy else if (reached) AstraEmerald else AstraBorder
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    if (reached && !isCurrent) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = AstraEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) AstraCoral else AstraMutedText.copy(alpha = 0.4f))
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = strings.statusLabels[stage] ?: stage,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCurrent) Color.White else if (reached) AstraEmerald else AstraMutedText,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun CaseChatDialog(
    sos: SosReport,
    messages: List<CaseMessage>,
    currentUid: String,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
    onSendVoice: ((String, VoiceRecordingPayload) -> Unit)? = null,
    onVoiceError: ((String) -> Unit)? = null
) {
    var draft by remember { mutableStateOf("") }
    var showVoiceRecorder by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AstraCardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Case Coordination Chat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    Text(
                        text = "${sos.disasterType} • ${sos.id.take(8)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstraMutedText
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close chat")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                text = "No messages yet. Updates sent here sync live between citizen and assigned rescue team.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraMutedText
                            )
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == currentUid
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                color = if (isMine) AstraNavy else Color(0xFFF1F4F8),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${msg.senderName} (${msg.senderRole})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) AstraCoralSoft else AstraNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (msg.voiceAudioBase64.isNotBlank()) {
                                        VoiceAudioPlayerBar(
                                            playbackKey = "chat_${msg.id}",
                                            base64Audio = msg.voiceAudioBase64,
                                            durationSec = msg.voiceDurationSec,
                                            title = "Voice Message",
                                            darkBackground = isMine,
                                            onError = onVoiceError
                                        )
                                    }
                                    if (msg.message.isNotBlank()) {
                                        Text(
                                            text = msg.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isMine) Color.White else AstraCharcoal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = AstraBorder)
                Spacer(modifier = Modifier.height(8.dp))
                if (showVoiceRecorder && onSendVoice != null) {
                    VoiceMessageRecorderControl(
                        tagPrefix = "chat_${sos.id}",
                        promptLabel = "Speak to send a voice message (automatically transcribed when online)",
                        buttonLabel = "Start Voice Message",
                        stopLabel = "Stop & Send Voice",
                        attachedHint = "Voice message ready",
                        transcribingLabel = "Sending...",
                        attachedBase64 = "",
                        attachedDurationSec = 0L,
                        transcribing = false,
                        onVoiceRecorded = { payload ->
                            onSendVoice(draft, payload)
                            draft = ""
                            showVoiceRecorder = false
                        },
                        onError = { err -> onVoiceError?.invoke(err) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Type or record voice...") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("case_chat_input"),
                        maxLines = 3
                    )
                    if (onSendVoice != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { showVoiceRecorder = !showVoiceRecorder },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("case_chat_voice_toggle")
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = if (showVoiceRecorder) "Hide voice recorder" else "Record voice message",
                                tint = if (showVoiceRecorder) AstraEmergencyRed else AstraNavy
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSend(draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("case_chat_send")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = AstraNavy
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
