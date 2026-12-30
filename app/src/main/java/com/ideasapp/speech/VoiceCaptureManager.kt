package com.ideasapp.speech

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class VoiceState(
    val isListening: Boolean = false,
    val elapsedMillis: Long = 0L,
    val maxDurationMillis: Long = VoiceCaptureManager.MAX_DURATION_MS,
    val amplitude: Float = 0f, // 0f..1f normalized
    val errorMessage: String? = null
) {
    val elapsedSeconds: Int get() = (elapsedMillis / 1000L).toInt().coerceAtMost((maxDurationMillis / 1000L).toInt())
    val maxSeconds: Int get() = (maxDurationMillis / 1000L).toInt()
    val progress: Float get() = (elapsedMillis.toFloat() / maxDurationMillis.toFloat()).coerceIn(0f, 1f)
}

/**
 * Continuous AAC/M4A voice note recorder (up to 60 seconds) designed for direct upload to Gemini API.
 * Unlike Android SpeechRecognizer, it NEVER cuts off during natural thinking pauses.
 *
 * Output file size for 60 seconds at 48 kbps mono 16 kHz is ~360 KB — fast and crisp even on mobile data.
 */
class VoiceCaptureManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var timerJob: Job? = null
    private var startTimeMs: Long = 0L
    private var activeCallback: ((File) -> Unit)? = null

    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    fun startRecording(onRecordingComplete: (File) -> Unit) {
        cancelRecording()

        val outputFile = File(context.cacheDir, "ideasapp_note_${System.currentTimeMillis()}.m4a")
        currentFile = outputFile
        activeCallback = onRecordingComplete

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context.applicationContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(48_000)
                setAudioSamplingRate(16_000)
                setAudioChannels(1)
                setMaxDuration(MAX_DURATION_MS.toInt())
                setOutputFile(outputFile.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        finishAndProcess()
                    }
                }
                prepare()
                start()
            }
            recorder = mr
            startTimeMs = System.currentTimeMillis()
            _state.value = VoiceState(isListening = true, elapsedMillis = 0L, amplitude = 0f)
            startTimerLoop()
        } catch (e: Exception) {
            runCatching { mr.release() }
            recorder = null
            runCatching { outputFile.delete() }
            currentFile = null
            activeCallback = null
            _state.value = VoiceState(
                isListening = false,
                errorMessage = "Could not start microphone: ${e.message?.take(80) ?: "unknown error"}"
            )
        }
    }

    fun finishAndProcess() {
        val mr = recorder ?: return
        val file = currentFile
        val callback = activeCallback
        timerJob?.cancel()
        timerJob = null
        recorder = null
        currentFile = null
        activeCallback = null

        val durationMs = System.currentTimeMillis() - startTimeMs
        val stoppedOk = runCatching {
            mr.stop()
        }.isSuccess
        runCatching { mr.release() }

        _state.value = VoiceState(isListening = false, elapsedMillis = 0L, amplitude = 0f)

        if (!stoppedOk || file == null || !file.exists() || file.length() < 1_024L || durationMs < 600L) {
            runCatching { file?.delete() }
            _state.value = VoiceState(
                isListening = false,
                errorMessage = "Recording was too short. Hold your thought and speak for at least 1 second."
            )
            return
        }

        callback?.invoke(file)
    }

    fun cancelRecording() {
        timerJob?.cancel()
        timerJob = null
        val mr = recorder
        recorder = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        val file = currentFile
        currentFile = null
        activeCallback = null
        runCatching { file?.delete() }
        _state.value = VoiceState(isListening = false, elapsedMillis = 0L, amplitude = 0f)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun cleanupOrphanedAudioFiles() {
        runCatching {
            val cutoff = System.currentTimeMillis() - 10 * 60_000L
            context.cacheDir.listFiles { f ->
                (f.name.startsWith("ideasapp_note_") || f.name.startsWith("capture_rk_")) && f.name.endsWith(".m4a")
            }?.forEach { file ->
                if (file != currentFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (recorder != null) {
                val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtMost(MAX_DURATION_MS)
                val maxAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (maxAmp / 16_000f).coerceIn(0f, 1f)
                _state.value = _state.value.copy(
                    isListening = true,
                    elapsedMillis = elapsed,
                    amplitude = normalized
                )
                if (elapsed >= MAX_DURATION_MS) {
                    finishAndProcess()
                    break
                }
                delay(200L)
            }
        }
    }

    companion object {
        const val MAX_DURATION_MS = 60_000L // 1 full minute continuous recording
    }
}
