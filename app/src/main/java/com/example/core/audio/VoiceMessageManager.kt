package com.example.core.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

const val MAX_VOICE_DURATION_SEC = 45L
const val MAX_VOICE_BASE64_LENGTH = 250_000

data class VoiceRecordingPayload(
    val base64Audio: String,
    val durationSec: Long,
    val rawBytes: ByteArray
)

object VoiceAudioUtils {
    fun formatDuration(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(0L)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return "$mins:${secs.toString().padStart(2, '0')}"
    }
}

class VoiceMessageRecorder(context: Context) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(onMaxDurationReached: (() -> Unit)? = null): Result<Unit> {
        cancelRecording()
        return try {
            val dir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "rec_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(24_000)
                setAudioChannels(1)
                setMaxDuration((MAX_VOICE_DURATION_SEC * 1_000L).toInt())
                setOutputFile(file.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        onMaxDurationReached?.invoke()
                    }
                }
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun readAmplitude(): Int {
        return try {
            recorder?.maxAmplitude ?: 0
        } catch (_: Exception) {
            0
        }
    }

    suspend fun stopRecording(): Result<VoiceRecordingPayload> {
        val activeRecorder = recorder ?: return Result.failure(IllegalStateException("Recorder is not active."))
        val file = outputFile
        val elapsedSec = max(1L, ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtMost(MAX_VOICE_DURATION_SEC))
        recorder = null
        outputFile = null
        return withContext(Dispatchers.IO) {
            try {
                try {
                    activeRecorder.stop()
                } catch (e: Exception) {
                    return@withContext Result.failure(IllegalStateException("Recording was too short. Hold or speak for at least 1 second.", e))
                } finally {
                    runCatching { activeRecorder.reset() }
                    runCatching { activeRecorder.release() }
                }

                if (file == null || !file.exists() || file.length() <= 0L) {
                    return@withContext Result.failure(IllegalStateException("No audio was captured."))
                }
                val bytes = file.readBytes()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length > MAX_VOICE_BASE64_LENGTH) {
                    return@withContext Result.failure(
                        IllegalStateException("Voice note exceeded size limit; please keep messages under $MAX_VOICE_DURATION_SEC seconds.")
                    )
                }
                Result.success(
                    VoiceRecordingPayload(
                        base64Audio = encoded,
                        durationSec = elapsedSec,
                        rawBytes = bytes
                    )
                )
            } finally {
                runCatching { file?.delete() }
            }
        }
    }

    fun cancelRecording() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        runCatching { file?.delete() }
    }
}

class VoiceAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    var activeKey: String? = null
        private set

    suspend fun playBase64(
        context: Context,
        key: String,
        base64Audio: String,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        if (base64Audio.isBlank()) {
            onError("No voice audio attached.")
            return
        }
        val appContext = context.applicationContext
        val decodedFileResult = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = Base64.decode(base64Audio, Base64.DEFAULT)
                val dir = File(appContext.cacheDir, "voice_playback").apply { mkdirs() }
                val file = File(dir, "play_${System.currentTimeMillis()}.m4a")
                file.writeBytes(bytes)
                file
            }
        }
        val file = decodedFileResult.getOrElse { err ->
            onError(err.localizedMessage ?: "Unable to decode voice message.")
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Unable to play this voice audio.")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            tempFile = file
            activeKey = key
        } catch (e: Exception) {
            runCatching { file.delete() }
            stop()
            onError(e.localizedMessage ?: "Audio playback failed.")
        }
    }

    fun currentPositionSec(): Long {
        return try {
            ((mediaPlayer?.currentPosition ?: 0) / 1000L).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }

    fun stop() {
        activeKey = null
        val mp = mediaPlayer
        val file = tempFile
        mediaPlayer = null
        tempFile = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        runCatching { file?.delete() }
    }
}
