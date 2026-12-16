package com.rhmvo.office.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed class VoiceRecordResult {
    data class Success(val base64: String, val durationSec: Int) : VoiceRecordResult()
    data object TooLarge : VoiceRecordResult()
    data object EmptyOrTooShort : VoiceRecordResult()
    data object Failed : VoiceRecordResult()
}

class VoiceRecorderManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    private var pausedAccumMs: Long = 0L
    private var pauseStartedMs: Long = 0L
    @Volatile
    private var pausedNow: Boolean = false

    fun startRecording(onMaxDurationReached: () -> Unit): Boolean {
        stopInternal(deleteFile = true)
        return runCatching {
            val file = File.createTempFile("rhmvo_rec_", ".m4a", context.cacheDir)
            val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(20_000)
                setMaxFileSize(650_000L)
                setOutputFile(file.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) {
                        onMaxDurationReached()
                    }
                }
                prepare()
                start()
            }

            recorder = newRecorder
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            pausedAccumMs = 0L
            pausedNow = false
            true
        }.getOrElse {
            stopInternal(deleteFile = true)
            false
        }
    }

    suspend fun stopAndEncode(): VoiceRecordResult = withContext(Dispatchers.IO) {
        val file = outputFile
        val nowMs = System.currentTimeMillis()
        val activePauseMs = if (pausedNow) nowMs - pauseStartedMs else 0L
        val elapsedSec = ((nowMs - startTimeMs - pausedAccumMs - activePauseMs) / 1000L)
            .toInt()
            .coerceAtLeast(1)

        val stoppedCleanly = runCatching {
            recorder?.stop()
            true
        }.getOrDefault(false)

        runCatching { recorder?.release() }
        recorder = null
        outputFile = null

        if (!stoppedCleanly || file == null || !file.exists() || file.length() < 128L) {
            runCatching { file?.delete() }
            return@withContext VoiceRecordResult.EmptyOrTooShort
        }

        val encodedResult = runCatching {
            val bytes = file.readBytes()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length >= MediaLimits.MAX_AUDIO_BASE64_BYTES) {
                VoiceRecordResult.TooLarge
            } else {
                VoiceRecordResult.Success(base64 = base64, durationSec = elapsedSec)
            }
        }.getOrElse {
            VoiceRecordResult.Failed
        }

        runCatching { file.delete() }
        encodedResult
    }

    fun currentLevel(): Float {
        if (pausedNow) return 0f
        return runCatching { ((recorder?.maxAmplitude ?: 0) / 32767f).coerceIn(0f, 1f) }.getOrDefault(0f)
    }

    fun pause(): Boolean {
        if (pausedNow) return true
        val ok = runCatching { recorder?.pause(); recorder != null }.getOrDefault(false)
        if (ok) {
            pausedNow = true
            pauseStartedMs = System.currentTimeMillis()
        }
        return ok
    }

    fun resume(): Boolean {
        if (!pausedNow) return true
        val ok = runCatching { recorder?.resume(); recorder != null }.getOrDefault(false)
        if (ok) {
            pausedAccumMs += System.currentTimeMillis() - pauseStartedMs
            pausedNow = false
        }
        return ok
    }

    fun cancelRecording() {
        pausedNow = false
        stopInternal(deleteFile = true)
    }

    private fun stopInternal(deleteFile: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        if (deleteFile) {
            runCatching { outputFile?.delete() }
        }
        outputFile = null
    }
}

data class VoicePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val durationSec: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

class VoicePlayerManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun togglePlayPause(
        messageId: String,
        audioBase64: String,
        fallbackDurationSec: Int,
        onError: () -> Unit
    ) {
        val current = _playbackState.value
        if (current.activeMessageId == messageId && mediaPlayer != null) {
            val player = mediaPlayer!!
            if (player.isPlaying) {
                player.pause()
                progressJob?.cancel()
                _playbackState.value = current.copy(
                    isPlaying = false,
                    positionMs = player.currentPosition.toLong().coerceAtLeast(0L)
                )
            } else {
                player.start()
                _playbackState.value = current.copy(isPlaying = true)
                startProgressLoop(
                    messageId = messageId,
                    durationSec = current.durationSec.coerceAtLeast(1),
                    durationMs = current.durationMs.coerceAtLeast(1000L)
                )
            }
            return
        }

        stop()

        scope.launch {
            val decodedFile = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                    val file = File.createTempFile("rhmvo_play_", ".m4a", context.cacheDir)
                    file.writeBytes(bytes)
                    file
                }.getOrNull()
            }

            if (decodedFile == null) {
                onError()
                return@launch
            }

            runCatching {
                val player = MediaPlayer().apply {
                    setDataSource(decodedFile.absolutePath)
                    prepare()
                    setOnCompletionListener {
                        stop()
                    }
                    start()
                }
                mediaPlayer = player
                tempFile = decodedFile
                val rawDurationMs = player.duration.toLong()
                val actualDurationMs = if (rawDurationMs > 0L) {
                    rawDurationMs
                } else {
                    fallbackDurationSec.coerceAtLeast(1) * 1000L
                }
                val actualDurationSec = (actualDurationMs / 1000L).toInt().coerceAtLeast(1)
                _playbackState.value = VoicePlaybackState(
                    activeMessageId = messageId,
                    isPlaying = true,
                    positionSec = 0,
                    durationSec = actualDurationSec,
                    positionMs = 0L,
                    durationMs = actualDurationMs
                )
                startProgressLoop(messageId, actualDurationSec, actualDurationMs)
            }.onFailure {
                runCatching { decodedFile.delete() }
                stop()
                onError()
            }
        }
    }

    private fun startProgressLoop(messageId: String, durationSec: Int, durationMs: Long) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                if (!player.isPlaying) break
                val posMs = player.currentPosition.toLong().coerceAtLeast(0L)
                val posSec = (posMs / 1000L).toInt().coerceAtLeast(0)
                _playbackState.value = VoicePlaybackState(
                    activeMessageId = messageId,
                    isPlaying = true,
                    positionSec = posSec,
                    durationSec = durationSec,
                    positionMs = posMs,
                    durationMs = durationMs
                )
                delay(100L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { tempFile?.delete() }
        tempFile = null
        _playbackState.value = VoicePlaybackState()
    }
}


/** Live recording signals read by the composer UI: waveform levels, paused flag, pause toggle. */
object VoiceRecordingSignals {
    val levels = kotlinx.coroutines.flow.MutableStateFlow<List<Float>>(emptyList())
    val paused = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** True when the size limit stopped the recording and the audio is kept as an unsent draft. */
    val draftReady = kotlinx.coroutines.flow.MutableStateFlow(false)
    val draftPlaying = kotlinx.coroutines.flow.MutableStateFlow(false)
    @Volatile
    var onTogglePause: (() -> Unit)? = null
}
