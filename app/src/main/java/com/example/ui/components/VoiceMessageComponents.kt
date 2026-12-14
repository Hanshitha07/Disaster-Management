package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.audio.MAX_VOICE_DURATION_SEC
import com.example.core.audio.VoiceAudioPlayer
import com.example.core.audio.VoiceAudioUtils
import com.example.core.audio.VoiceMessageRecorder
import com.example.core.audio.VoiceRecordingPayload
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraCoral
import com.example.core.theme.AstraCoralSoft
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmeraldBg
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraEmergencyRedBg
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VoiceAudioPlayerBar(
    playbackKey: String,
    base64Audio: String,
    durationSec: Long,
    modifier: Modifier = Modifier,
    title: String = "Voice Message",
    transcript: String = "",
    darkBackground: Boolean = false,
    transcribing: Boolean = false,
    onTranscribeClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onError: ((String) -> Unit)? = null
) {
    if (base64Audio.isBlank()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { VoiceAudioPlayer() }
    var isPlaying by remember(playbackKey) { mutableStateOf(false) }
    var elapsedSec by remember(playbackKey) { mutableLongStateOf(0L) }
    val safeTotalSec = durationSec.coerceAtLeast(1L)

    DisposableEffect(playbackKey, base64Audio) {
        onDispose {
            isPlaying = false
            player.stop()
        }
    }

    LaunchedEffect(isPlaying, playbackKey) {
        while (isPlaying) {
            elapsedSec = player.currentPositionSec().coerceAtMost(safeTotalSec)
            delay(200L)
        }
        elapsedSec = 0L
    }

    val containerColor = if (darkBackground) Color.White.copy(alpha = 0.14f) else AstraEmeraldBg
    val borderColor = if (darkBackground) Color.White.copy(alpha = 0.25f) else AstraEmerald.copy(alpha = 0.45f)
    val primaryFg = if (darkBackground) Color.White else AstraNavy
    val secondaryFg = if (darkBackground) AstraCoralSoft else AstraMutedText

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (isPlaying) {
                            player.stop()
                            isPlaying = false
                        } else {
                            scope.launch {
                                isPlaying = true
                                player.playBase64(
                                    context = context,
                                    key = playbackKey,
                                    base64Audio = base64Audio,
                                    onCompleted = { isPlaying = false },
                                    onError = { err ->
                                        isPlaying = false
                                        onError?.invoke(err)
                                    }
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) AstraEmergencyRed else primaryFg)
                        .testTag("play_voice_$playbackKey")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Stop voice message" else "Play voice message",
                        tint = Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = primaryFg, modifier = Modifier.size(16.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = primaryFg
                            )
                        }
                        Text(
                            text = if (isPlaying) {
                                "${VoiceAudioUtils.formatDuration(elapsedSec)} / ${VoiceAudioUtils.formatDuration(safeTotalSec)}"
                            } else {
                                VoiceAudioUtils.formatDuration(safeTotalSec)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryFg,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (isPlaying) (elapsedSec.toFloat() / safeTotalSec.toFloat()).coerceIn(0f, 1f) else 0f
                        },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (darkBackground) AstraCoral else AstraEmerald,
                        trackColor = if (darkBackground) Color.White.copy(alpha = 0.2f) else Color.White
                    )
                }

                if (onRemove != null) {
                    IconButton(
                        onClick = {
                            player.stop()
                            isPlaying = false
                            onRemove()
                        },
                        modifier = Modifier.size(48.dp).testTag("remove_voice_$playbackKey")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Remove voice message",
                            tint = if (darkBackground) AstraCoralSoft else AstraEmergencyRed
                        )
                    }
                }
            }

            if (transcript.isNotBlank()) {
                Text(
                    text = "Transcript: $transcript",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (darkBackground) Color.White else AstraCharcoal
                )
            } else if (onTranscribeClick != null) {
                OutlinedButton(
                    onClick = onTranscribeClick,
                    enabled = !transcribing,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("transcribe_voice_$playbackKey")
                ) {
                    if (transcribing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Transcribing with Gemini...", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Transcribe Voice Note with Gemini", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceMessageRecorderControl(
    tagPrefix: String,
    promptLabel: String,
    buttonLabel: String,
    stopLabel: String,
    attachedHint: String,
    transcribingLabel: String,
    attachedBase64: String,
    attachedDurationSec: Long,
    transcribing: Boolean,
    onVoiceRecorded: (VoiceRecordingPayload) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    onClearAttached: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VoiceMessageRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var level by remember { mutableFloatStateOf(0.1f) }
    var finalizing by remember { mutableStateOf(false) }

    fun finishAndEmitRecording() {
        if (!isRecording || finalizing) return
        finalizing = true
        isRecording = false
        scope.launch {
            val result = recorder.stopRecording()
            finalizing = false
            result.onSuccess { payload ->
                onVoiceRecorded(payload)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Unable to save voice recording.")
            }
        }
    }

    fun beginRecording() {
        val startResult = recorder.startRecording(onMaxDurationReached = {
            scope.launch { finishAndEmitRecording() }
        })
        startResult.onSuccess {
            elapsedSec = 0L
            level = 0.12f
            isRecording = true
        }.onFailure { err ->
            isRecording = false
            onError(err.localizedMessage ?: "Microphone is unavailable right now.")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecording()
        } else {
            onError("Microphone permission is needed to record a voice message.")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isRecording = false
            recorder.cancelRecording()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            val startedMs = System.currentTimeMillis()
            while (isRecording) {
                elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000L).coerceAtMost(MAX_VOICE_DURATION_SEC)
                val amp = recorder.readAmplitude()
                level = (amp / 14_000f).coerceIn(0.08f, 1f)
                delay(140L)
            }
        } else {
            elapsedSec = 0L
            level = 0.1f
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isRecording) {
            Surface(
                color = AstraEmergencyRedBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, AstraEmergencyRed)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(AstraEmergencyRed)
                            )
                            Text(
                                text = "Recording Voice Message...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = AstraEmergencyRed
                            )
                        }
                        Text(
                            text = "${VoiceAudioUtils.formatDuration(elapsedSec)} / ${VoiceAudioUtils.formatDuration(MAX_VOICE_DURATION_SEC)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AstraCharcoal
                        )
                    }
                    LinearProgressIndicator(
                        progress = { level },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = AstraEmergencyRed,
                        trackColor = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { finishAndEmitRecording() },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraEmergencyRed),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("${tagPrefix}_stop_voice_btn")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stopLabel, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                isRecording = false
                                recorder.cancelRecording()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("${tagPrefix}_cancel_voice_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Discard recording", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Discard")
                        }
                    }
                }
            }
        } else {
            OutlinedButton(
                onClick = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        beginRecording()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                enabled = !finalizing,
                border = BorderStroke(1.dp, AstraNavy.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${tagPrefix}_record_voice_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = AstraNavy, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (attachedBase64.isNotBlank()) "Re-record Voice Message" else buttonLabel,
                    fontWeight = FontWeight.SemiBold,
                    color = AstraNavy
                )
            }
            Text(
                text = promptLabel,
                style = MaterialTheme.typography.labelSmall,
                color = AstraMutedText
            )
        }

        if (transcribing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(transcribingLabel, style = MaterialTheme.typography.bodySmall, color = AstraNavy)
            }
        }

        if (attachedBase64.isNotBlank()) {
            VoiceAudioPlayerBar(
                playbackKey = "${tagPrefix}_preview",
                base64Audio = attachedBase64,
                durationSec = attachedDurationSec,
                title = attachedHint,
                onRemove = onClearAttached,
                onError = onError
            )
        }
    }
}
