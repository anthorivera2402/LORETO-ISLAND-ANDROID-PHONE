package com.anthony.auraisland.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.anthony.auraisland.island.IslandStateBus
import java.text.Normalizer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Motor de voz silencioso en 2 etapas para "Loreto":
 * 1) VAD local con AudioRecord (100% silencioso, 0 pitidos de MIUI, 0 red): solo vigila cuando
 *    la pantalla está encendida, desbloqueada y sin música/llamadas activas.
 * 2) SpeechRecognizer puntual: solo se abre al detectar voz clara cercana (para verificar "Loreto")
 *    o al mantener presionada la Dynamic Island.
 */
class LoretoVoiceEngine(
    private val context: Context,
    private val onWakeWordTriggered: () -> Unit,
    private val onPartialCommand: (String) -> Unit,
    private val onCommandCaptured: (String) -> Unit,
    private val onVoiceError: (String) -> Unit
) {

    private enum class Mode { IDLE, VAD_MONITOR, PASSIVE_VERIFY, ACTIVE_COMMAND }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var mode: Mode = Mode.IDLE
    private var wakeWordEnabled: Boolean = false
    private var wakeWord: String = "Loreto"
    private var isScreenInteractive: Boolean = true
    private var destroyed: Boolean = false

    // Hilo ligero del detector de actividad de voz (AudioRecord)
    private val vadRunning = AtomicBoolean(false)
    private var vadThread: Thread? = null

    // Control de silenciamiento momentáneo del pitido del sistema en verificación pasiva
    private var mutedStreamsForPassive: List<Int> = emptyList()

    private val resumeVadRunnable = Runnable {
        if (!destroyed && mode != Mode.ACTIVE_COMMAND) {
            syncPassiveState()
        }
    }

    private val unmuteRunnable = Runnable {
        restorePassiveMutes()
    }

    fun configureWakeWord(enabled: Boolean, word: String) {
        mainHandler.post {
            wakeWordEnabled = enabled
            wakeWord = word.trim().ifBlank { "Loreto" }
            if (mode != Mode.ACTIVE_COMMAND) {
                syncPassiveState()
            }
        }
    }

    fun onScreenStateChanged(interactive: Boolean) {
        mainHandler.post {
            isScreenInteractive = interactive
            if (!interactive && mode != Mode.ACTIVE_COMMAND) {
                stopAllPassive()
                mode = Mode.IDLE
                IslandStateBus.setWakeWordListening(false)
            } else if (interactive && mode != Mode.ACTIVE_COMMAND) {
                syncPassiveState()
            }
        }
    }

    fun startActiveCommandCapture() {
        mainHandler.post {
            if (!hasMicPermission()) {
                onVoiceError("Otorga el permiso de Micrófono en la pestaña Isla para hablar con $wakeWord.")
                return@post
            }
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onVoiceError("El reconocimiento de voz no está disponible en este dispositivo.")
                return@post
            }
            stopAllPassive()
            mode = Mode.ACTIVE_COMMAND
            IslandStateBus.setWakeWordListening(false)
            IslandStateBus.postLoretoListening(statusText = "$wakeWord te escucha...", partialTranscript = "")
            // Esperar 80ms para que AudioRecord libere completamente el micrófono en MIUI
            mainHandler.postDelayed({
                if (!destroyed && mode == Mode.ACTIVE_COMMAND) {
                    beginRecognitionSession(isActiveCommand = true)
                }
            }, 80L)
        }
    }

    fun cancelActiveCapture() {
        mainHandler.post {
            if (mode == Mode.ACTIVE_COMMAND) {
                stopRecognizerQuietly()
                restorePassiveMutes()
                mode = Mode.IDLE
                IslandStateBus.clearEvent()
                syncPassiveState()
            }
        }
    }

    fun destroy() {
        destroyed = true
        mainHandler.removeCallbacksAndMessages(null)
        stopVadMonitor()
        mainHandler.post {
            stopRecognizerQuietly()
            restorePassiveMutes()
            mode = Mode.IDLE
            IslandStateBus.setWakeWordListening(false)
        }
    }

    private fun syncPassiveState() {
        mainHandler.removeCallbacks(resumeVadRunnable)
        if (shouldRunPassive()) {
            stopRecognizerQuietly()
            restorePassiveMutes()
            mode = Mode.VAD_MONITOR
            IslandStateBus.setWakeWordListening(true)
            startVadMonitor()
        } else {
            stopAllPassive()
            mode = Mode.IDLE
            IslandStateBus.setWakeWordListening(false)
        }
    }

    private fun stopAllPassive() {
        mainHandler.removeCallbacks(resumeVadRunnable)
        stopVadMonitor()
        stopRecognizerQuietly()
        restorePassiveMutes()
    }

    private fun shouldRunPassive(): Boolean {
        if (destroyed || !wakeWordEnabled || !isScreenInteractive) return false
        if (!hasMicPermission() || !SpeechRecognizer.isRecognitionAvailable(context)) return false
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) return false
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true) return false
        return true
    }

    private fun isAudioBusy(): Boolean {
        return audioManager.isMusicActive || audioManager.mode != AudioManager.MODE_NORMAL
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Etapa 1: Detector de actividad de voz 100% silencioso en memoria (sin pitidos ni red).
     */
    @SuppressLint("MissingPermission")
    private fun startVadMonitor() {
        if (vadRunning.get() || destroyed) return
        vadRunning.set(true)

        val thread = Thread({
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                vadRunning.set(false)
                return@Thread
            }

            val chunkSamples = 1600 // 100 ms por bloque
            val bufferSize = maxOf(minBuf, chunkSamples * 2 * 2)
            var recorder: AudioRecord? = null

            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    vadRunning.set(false)
                    return@Thread
                }

                recorder.startRecording()
                val pcm = ShortArray(chunkSamples)
                var speechFrames = 0

                while (vadRunning.get() && !destroyed) {
                    if (isAudioBusy()) {
                        speechFrames = 0
                        Thread.sleep(500)
                        continue
                    }

                    val read = recorder.read(pcm, 0, pcm.size)
                    if (read <= 0) {
                        Thread.sleep(80)
                        continue
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = pcm[i].toDouble()
                        sumSq += s * s
                    }
                    val rms = sqrt(sumSq / read)

                    if (rms >= SPEECH_RMS_THRESHOLD) {
                        speechFrames++
                        if (speechFrames >= REQUIRED_SPEECH_FRAMES) {
                            // Voz humana clara detectada: liberar micrófono y verificar "Loreto"
                            vadRunning.set(false)
                            break
                        }
                    } else {
                        speechFrames = 0
                    }
                }
            } catch (_: Exception) {
                vadRunning.set(false)
                return@Thread
            } finally {
                try {
                    recorder?.stop()
                } catch (_: Exception) {
                }
                try {
                    recorder?.release()
                } catch (_: Exception) {
                }
            }

            // Si salió porque detectó voz (y no por cancelación/destrucción), abrir verificación puntual
            if (!destroyed && wakeWordEnabled && isScreenInteractive && mode == Mode.VAD_MONITOR) {
                mainHandler.postDelayed({
                    if (!destroyed && mode == Mode.VAD_MONITOR && shouldRunPassive() && !isAudioBusy()) {
                        mode = Mode.PASSIVE_VERIFY
                        beginRecognitionSession(isActiveCommand = false)
                    } else if (!destroyed && mode == Mode.VAD_MONITOR) {
                        scheduleVadResume(2000L)
                    }
                }, 70L)
            }
        }, "LoretoVadThread")

        vadThread = thread
        thread.isDaemon = true
        thread.start()
    }

    private fun stopVadMonitor() {
        vadRunning.set(false)
        vadThread?.interrupt()
        vadThread = null
    }

    private fun beginRecognitionSession(isActiveCommand: Boolean) {
        if (destroyed) return
        stopRecognizerQuietly()

        // En verificación pasiva silenciamos momentáneamente el pitido del sistema si no hay música
        if (!isActiveCommand && !isAudioBusy()) {
            muteChimeBriefly()
        }

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (_: Exception) {
            restorePassiveMutes()
            if (isActiveCommand) {
                onVoiceError("No se pudo iniciar el micrófono.")
            } else {
                scheduleVadResume(3000L)
            }
            return
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!isActiveCommand) {
                    mainHandler.removeCallbacks(unmuteRunnable)
                    mainHandler.postDelayed(unmuteRunnable, 350L)
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (!isActiveCommand && !isAudioBusy()) {
                    muteChimeBriefly()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val spoken = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isBlank()) return

                if (mode == Mode.ACTIVE_COMMAND) {
                    onPartialCommand(spoken)
                } else if (mode == Mode.PASSIVE_VERIFY) {
                    val afterWake = extractCommandAfterWakeWord(spoken, wakeWord)
                    if (afterWake != null) {
                        IslandStateBus.postLoretoListening(
                            statusText = "$wakeWord te escucha...",
                            partialTranscript = afterWake
                        )
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val best = candidates.firstOrNull()?.trim().orEmpty()

                if (mode == Mode.ACTIVE_COMMAND) {
                    stopRecognizerQuietly()
                    restorePassiveMutes()
                    mode = Mode.IDLE
                    if (best.isNotBlank()) {
                        val cleaned = extractCommandAfterWakeWord(best, wakeWord)
                            ?.takeIf { it.isNotBlank() } ?: best
                        onCommandCaptured(cleaned)
                    } else {
                        IslandStateBus.clearEvent()
                    }
                    scheduleVadResume(2500L)
                } else if (mode == Mode.PASSIVE_VERIFY) {
                    stopRecognizerQuietly()
                    mainHandler.postDelayed(unmuteRunnable, 300L)
                    val matchedCommand = candidates.firstNotNullOfOrNull {
                        extractCommandAfterWakeWord(it, wakeWord)
                    }
                    if (matchedCommand != null) {
                        onWakeWordTriggered()
                        if (matchedCommand.length >= 3) {
                            mode = Mode.IDLE
                            onCommandCaptured(matchedCommand)
                            scheduleVadResume(3000L)
                        } else {
                            startActiveCommandCapture()
                        }
                    } else {
                        // No dijo "Loreto": volver al VAD silencioso tras cooldown de 3.5 s
                        mode = Mode.IDLE
                        scheduleVadResume(NON_MATCH_COOLDOWN_MS)
                    }
                }
            }

            override fun onError(error: Int) {
                if (mode == Mode.ACTIVE_COMMAND) {
                    stopRecognizerQuietly()
                    restorePassiveMutes()
                    mode = Mode.IDLE
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No alcancé a escucharte. Mantén presionada la Isla para reintentar."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin conexión para transcribir tu voz."
                        else -> "No se pudo capturar el audio ($error)."
                    }
                    IslandStateBus.clearEvent()
                    onVoiceError(msg)
                    scheduleVadResume(2500L)
                } else if (mode == Mode.PASSIVE_VERIFY) {
                    stopRecognizerQuietly()
                    mainHandler.postDelayed(unmuteRunnable, 300L)
                    mode = Mode.IDLE
                    scheduleVadResume(NON_MATCH_COOLDOWN_MS)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (isActiveCommand) 1800L else 1100L
            )
        }

        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            restorePassiveMutes()
            if (mode == Mode.PASSIVE_VERIFY) {
                mode = Mode.IDLE
                scheduleVadResume(NON_MATCH_COOLDOWN_MS)
            }
        }
    }

    private fun muteChimeBriefly() {
        mainHandler.removeCallbacks(unmuteRunnable)
        val streamsToMute = mutableListOf<Int>()
        val candidates = listOf(
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_SYSTEM,
            AudioManager.STREAM_NOTIFICATION
        )
        for (stream in candidates) {
            try {
                if (!audioManager.isStreamMute(stream)) {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    streamsToMute.add(stream)
                }
            } catch (_: SecurityException) {
                // Ignorar si modo No Molestar restringe algún canal
            }
        }
        mutedStreamsForPassive = (mutedStreamsForPassive + streamsToMute).distinct()
        mainHandler.postDelayed(unmuteRunnable, 750L)
    }

    private fun restorePassiveMutes() {
        mainHandler.removeCallbacks(unmuteRunnable)
        if (mutedStreamsForPassive.isEmpty()) return
        for (stream in mutedStreamsForPassive) {
            try {
                audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
            } catch (_: SecurityException) {
            }
        }
        mutedStreamsForPassive = emptyList()
    }

    private fun scheduleVadResume(delayMs: Long) {
        mainHandler.removeCallbacks(resumeVadRunnable)
        if (!destroyed && shouldRunPassive()) {
            mainHandler.postDelayed(resumeVadRunnable, delayMs)
        }
    }

    private fun stopRecognizerQuietly() {
        speechRecognizer?.let { rec ->
            try {
                rec.stopListening()
            } catch (_: Exception) {
            }
            try {
                rec.cancel()
            } catch (_: Exception) {
            }
            try {
                rec.destroy()
            } catch (_: Exception) {
            }
        }
        speechRecognizer = null
    }

    companion object {
        private const val SPEECH_RMS_THRESHOLD = 1450.0
        private const val REQUIRED_SPEECH_FRAMES = 2
        private const val NON_MATCH_COOLDOWN_MS = 3_500L

        fun extractCommandAfterWakeWord(spoken: String, wakeWord: String): String? {
            val normalizedSpoken = normalize(spoken)
            val normalizedWake = normalize(wakeWord)
            if (normalizedWake.isBlank()) return null

            val variants = mutableListOf(normalizedWake)
            if (normalizedWake == "loreto") {
                variants.addAll(listOf("loretto", "loretta", "loreta", "loret"))
            }

            for (variant in variants) {
                val regex = Regex("""\b(?:oye\s+|hey\s+|hola\s+)?${Regex.escape(variant)}\b[\s,.:;!?-]*(.*)""")
                val match = regex.find(normalizedSpoken)
                if (match != null) {
                    return match.groupValues[1].trim()
                }
            }
            return null
        }

        private fun normalize(text: String): String {
            val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
        }
    }
}
