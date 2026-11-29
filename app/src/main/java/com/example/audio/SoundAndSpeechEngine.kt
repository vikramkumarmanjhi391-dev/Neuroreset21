package com.example.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class VoiceNetworkStatus {
    OFFLINE_CONFIRMED,
    NETWORK_REQUIRED,
    UNKNOWN
}

sealed class HindiTtsState {
    object Initializing : HindiTtsState()
    data class Ready(
        val voiceName: String?,
        val networkStatus: VoiceNetworkStatus,
        val infoMessage: String? = null
    ) : HindiTtsState()

    data class Unavailable(val errorMessage: String) : HindiTtsState()
}

sealed class UtteranceOutcome {
    object Completed : UtteranceOutcome()
    data class Failed(val reason: String) : UtteranceOutcome()
}

enum class SpeechSessionType {
    PREVIEW,
    REHEARSAL
}

data class TtsVoiceDescriptor(
    val name: String,
    val locale: Locale?,
    val quality: Int = Voice.QUALITY_NORMAL,
    val latency: Int = Voice.LATENCY_NORMAL,
    val isNetworkConnectionRequired: Boolean = false,
    val features: Set<String> = emptySet()
)

interface UtteranceCallbacks {
    fun onStart(utteranceId: String)
    fun onDone(utteranceId: String)
    fun onError(utteranceId: String, errorCode: Int? = null)
    fun onStop(utteranceId: String, interrupted: Boolean)
}

interface TtsEngineAdapter {
    fun isLanguageAvailable(locale: Locale): Int
    fun setLanguage(locale: Locale): Int
    fun setSpeechRate(rate: Float): Int
    fun setPitch(pitch: Float): Int
    fun getVoices(): Set<TtsVoiceDescriptor>?
    fun setVoice(voiceName: String): Int
    fun getVoice(): TtsVoiceDescriptor?
    fun setUtteranceCallbacks(callbacks: UtteranceCallbacks): Int
    fun speak(text: String, queueMode: Int, utteranceId: String): Int
    fun stop(): Int
    fun shutdown()
}

private class AndroidTtsEngineAdapter(private val tts: TextToSpeech) : TtsEngineAdapter {
    override fun isLanguageAvailable(locale: Locale): Int = tts.isLanguageAvailable(locale)
    override fun setLanguage(locale: Locale): Int = tts.setLanguage(locale)
    override fun setSpeechRate(rate: Float): Int = tts.setSpeechRate(rate)
    override fun setPitch(pitch: Float): Int = tts.setPitch(pitch)

    override fun getVoices(): Set<TtsVoiceDescriptor>? {
        val rawVoices: Set<Voice>? = try {
            tts.voices
        } catch (_: Exception) {
            null
        }
        return rawVoices?.map { v ->
            TtsVoiceDescriptor(
                name = v.name,
                locale = v.locale,
                quality = v.quality,
                latency = v.latency,
                isNetworkConnectionRequired = v.isNetworkConnectionRequired,
                features = v.features ?: emptySet()
            )
        }?.toSet()
    }

    override fun setVoice(voiceName: String): Int {
        val target: Voice = try {
            tts.voices?.firstOrNull { it.name == voiceName }
        } catch (_: Exception) {
            null
        } ?: return TextToSpeech.ERROR
        return try {
            tts.setVoice(target)
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
    }

    override fun getVoice(): TtsVoiceDescriptor? {
        val v = try {
            tts.voice
        } catch (_: Exception) {
            null
        } ?: return null
        return TtsVoiceDescriptor(
            name = v.name,
            locale = v.locale,
            quality = v.quality,
            latency = v.latency,
            isNetworkConnectionRequired = v.isNetworkConnectionRequired,
            features = v.features ?: emptySet()
        )
    }

    override fun setUtteranceCallbacks(callbacks: UtteranceCallbacks): Int {
        return tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null) callbacks.onStart(utteranceId)
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null) callbacks.onDone(utteranceId)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null) callbacks.onError(utteranceId, null)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null) callbacks.onError(utteranceId, errorCode)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId != null) callbacks.onStop(utteranceId, interrupted)
            }
        })
    }

    override fun speak(text: String, queueMode: Int, utteranceId: String): Int {
        return tts.speak(text, queueMode, Bundle(), utteranceId)
    }

    override fun stop(): Int = tts.stop()
    override fun shutdown() = tts.shutdown()
}

private class ActiveSpeechSession(
    val sessionId: Long,
    val type: SpeechSessionType,
    val onCancelled: () -> Unit
) {
    var job: Job? = null
    @Volatile
    var currentUtteranceId: String? = null
    val terminalNotified = AtomicBoolean(false)
}

class SoundAndSpeechEngine(
    context: Context?,
    autoInit: Boolean = true,
    private val safetyTimeoutMs: Long = 45_000L
) {

    private val appContext: Context? = context?.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var ttsAdapter: TtsEngineAdapter? = null
    private val initStarted = AtomicBoolean(false)
    private var isHindiTtsReady = false

    private val _hindiTtsState = MutableStateFlow<HindiTtsState>(HindiTtsState.Initializing)
    val hindiTtsState: StateFlow<HindiTtsState> = _hindiTtsState.asStateFlow()

    // Single-Active-Session Controller State
    private val sessionCounter = AtomicLong(0L)
    @Volatile
    private var activeSession: ActiveSpeechSession? = null

    init {
        if (autoInit && appContext != null) {
            initTtsOnce()
            createNotificationChannel()
        }
    }

    internal fun getActiveSessionIdForTest(): Long? = activeSession?.sessionId

    internal fun getActiveSessionTypeForTest(): SpeechSessionType? = activeSession?.type

    private fun isCurrentSession(sessionId: Long): Boolean {
        return activeSession?.sessionId == sessionId
    }

    private fun isCurrentUtterance(sessionId: Long, utteranceId: String): Boolean {
        val current = activeSession ?: return false
        return current.sessionId == sessionId && current.currentUtteranceId == utteranceId
    }

    private fun initTtsOnce() {
        val ctx = appContext ?: return
        if (!initStarted.compareAndSet(false, true)) return
        mainScope.launch {
            try {
                var engineRef: TextToSpeech? = null
                engineRef = TextToSpeech(ctx) { status ->
                    mainScope.launch {
                        val instance = engineRef
                        if (instance != null) {
                            ttsAdapter = AndroidTtsEngineAdapter(instance)
                        }
                        configureHindiTts(status)
                    }
                }
            } catch (_: Exception) {
                isHindiTtsReady = false
                _hindiTtsState.value = HindiTtsState.Unavailable(
                    "Hindi Text-to-Speech could not be initialized. Please check Android Text-to-Speech settings."
                )
            }
        }
    }

    internal fun attachTtsAdapterForTest(adapter: TtsEngineAdapter, status: Int = TextToSpeech.SUCCESS) {
        ttsAdapter = adapter
        configureHindiTts(status)
    }

    internal fun configureHindiTts(status: Int) {
        val engine = ttsAdapter
        if (status != TextToSpeech.SUCCESS || engine == null) {
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "Text-to-Speech initialization failed. Please install or enable Hindi voice data in Android Text-to-Speech settings."
            )
            return
        }

        val hindiLocale = Locale.forLanguageTag("hi-IN")
        val availability = try {
            engine.isLanguageAvailable(hindiLocale)
        } catch (_: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }

        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "Hindi (hi-IN) voice data is not installed. Open Android Settings -> System -> Languages & input -> Text-to-speech output to install Hindi voice data."
            )
            return
        }

        // Do NOT silently switch to English when Hindi is unavailable.
        val setLangResult = try {
            engine.setLanguage(hindiLocale)
        } catch (_: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }

        if (setLangResult == TextToSpeech.LANG_MISSING_DATA || setLangResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "Unable to activate Hindi (hi-IN) voice. Please install Hindi voice data through Android's Text-to-Speech settings."
            )
            return
        }

        // Moderate, natural speech rate around 0.92f and neutral pitch around 1.0f
        try {
            engine.setSpeechRate(0.92f)
            engine.setPitch(1.0f)
        } catch (_: Exception) {
        }

        // Inspect available TTS voices using getVoices()
        val availableVoices: Set<TtsVoiceDescriptor> = try {
            engine.getVoices() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }

        // When getVoices() returns an empty set, never automatically claim that the voice is offline.
        if (availableVoices.isEmpty()) {
            val currentEngineVoice = try {
                engine.getVoice()
            } catch (_: Exception) {
                null
            }
            val currentIsHindi = currentEngineVoice?.locale?.language?.equals("hi", ignoreCase = true) == true
            val verifiedName = if (currentIsHindi) currentEngineVoice.name else null

            isHindiTtsReady = true
            _hindiTtsState.value = HindiTtsState.Ready(
                voiceName = verifiedName,
                networkStatus = VoiceNetworkStatus.UNKNOWN,
                infoMessage = "Hindi voice active — offline availability could not be verified by the device TTS engine."
            )
            return
        }

        val hindiVoices = availableVoices.filter { voice ->
            val loc = voice.locale
            loc != null &&
                loc.language.equals("hi", ignoreCase = true) &&
                !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }

        if (hindiVoices.isEmpty()) {
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "No usable Hindi voice found on this device. Open Android Settings -> Text-to-Speech output and install Hindi (India) voice data."
            )
            return
        }

        // Prefer:
        // 1. Hindi India (hi-IN)
        // 2. On-device voices (!voice.isNetworkConnectionRequired)
        // 3. Higher-quality available Hindi voices
        val candidateVoice = selectBestHindiVoice(hindiVoices)
        if (candidateVoice == null) {
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "No usable Hindi voice could be selected. Please install Hindi (India) voice data in Android's Text-to-Speech settings."
            )
            return
        }

        // Verify whether the selected voice was successfully applied using setVoice() and getVoice()
        val setVoiceResult = try {
            engine.setVoice(candidateVoice.name)
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }

        if (setVoiceResult != TextToSpeech.SUCCESS) {
            // Never mark a voice as successfully selected if setVoice() failed.
            val fallbackActiveVoice = try {
                engine.getVoice()
            } catch (_: Exception) {
                null
            }
            val fallbackIsHindi = fallbackActiveVoice != null &&
                fallbackActiveVoice.locale?.language?.equals("hi", ignoreCase = true) == true &&
                !fallbackActiveVoice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)

            if (!fallbackIsHindi) {
                isHindiTtsReady = false
                _hindiTtsState.value = HindiTtsState.Unavailable(
                    "Failed to apply Hindi voice (${candidateVoice.name}). Please check Android Text-to-Speech settings and reinstall Hindi voice data."
                )
                return
            }

            val fallbackStatus = if (fallbackActiveVoice.isNetworkConnectionRequired) {
                VoiceNetworkStatus.NETWORK_REQUIRED
            } else {
                VoiceNetworkStatus.OFFLINE_CONFIRMED
            }
            isHindiTtsReady = true
            _hindiTtsState.value = HindiTtsState.Ready(
                voiceName = fallbackActiveVoice.name,
                networkStatus = fallbackStatus,
                infoMessage = if (fallbackStatus == VoiceNetworkStatus.NETWORK_REQUIRED) {
                    "Offline Hindi voice unavailable — using network Hindi voice (internet access required)."
                } else {
                    "Preferred Hindi voice could not be applied; using active Hindi voice (${fallbackActiveVoice.name})."
                }
            )
            return
        }

        val activeVoiceAfterSet = try {
            engine.getVoice()
        } catch (_: Exception) {
            null
        }

        // If getVoice() returns a non-null voice, verify it is actually a Hindi voice
        if (activeVoiceAfterSet != null) {
            val activeIsHindi = activeVoiceAfterSet.locale?.language?.equals("hi", ignoreCase = true) == true
            if (!activeIsHindi) {
                isHindiTtsReady = false
                _hindiTtsState.value = HindiTtsState.Unavailable(
                    "Device TTS rejected Hindi voice selection and remained on '${activeVoiceAfterSet.name}'. Please check Android Text-to-Speech settings."
                )
                return
            }
        }

        val appliedVoice = if (activeVoiceAfterSet?.name == candidateVoice.name) {
            activeVoiceAfterSet
        } else {
            activeVoiceAfterSet ?: candidateVoice
        }

        val networkStatus = if (appliedVoice.isNetworkConnectionRequired) {
            VoiceNetworkStatus.NETWORK_REQUIRED
        } else {
            VoiceNetworkStatus.OFFLINE_CONFIRMED
        }

        val notice = if (networkStatus == VoiceNetworkStatus.NETWORK_REQUIRED) {
            "Offline Hindi voice unavailable — using network Hindi voice (internet access required)."
        } else {
            null
        }

        isHindiTtsReady = true
        _hindiTtsState.value = HindiTtsState.Ready(
            voiceName = appliedVoice.name,
            networkStatus = networkStatus,
            infoMessage = notice
        )
    }

    internal fun selectBestHindiVoice(hindiVoices: List<TtsVoiceDescriptor>): TtsVoiceDescriptor? {
        if (hindiVoices.isEmpty()) return null
        return hindiVoices.sortedWith(
            Comparator<TtsVoiceDescriptor> { a, b ->
                val aIsIn = a.locale?.country.equals("IN", ignoreCase = true)
                val bIsIn = b.locale?.country.equals("IN", ignoreCase = true)
                if (aIsIn != bIsIn) return@Comparator if (aIsIn) -1 else 1

                val aOffline = !a.isNetworkConnectionRequired
                val bOffline = !b.isNetworkConnectionRequired
                if (aOffline != bOffline) return@Comparator if (aOffline) -1 else 1

                if (a.quality != b.quality) return@Comparator b.quality.compareTo(a.quality)

                a.latency.compareTo(b.latency)
            }
        ).firstOrNull()
    }

    /**
     * Synthesizes a gentle, warm singing-bowl / sine-wave chime without any external audio URLs.
     */
    fun playSoftChime(frequencyHz: Double = 432.0, durationMs: Int = 900, enabled: Boolean = true) {
        if (!enabled) return
        audioScope.launch {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val generatedSnd = ShortArray(numSamples)

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val attack = if (t < 0.06) (t / 0.06) else 1.0
                    val decay = exp(-3.2 * t / (durationMs / 1000.0))
                    val fundamental = sin(2.0 * PI * frequencyHz * t)
                    val overtone = 0.25 * sin(2.0 * PI * (frequencyHz * 1.5) * t)
                    val sample = (fundamental + overtone) * 0.45 * attack * decay
                    generatedSnd[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(
                        Short.MIN_VALUE.toInt(),
                        Short.MAX_VALUE.toInt()
                    ).toShort()
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(generatedSnd.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(generatedSnd, 0, generatedSnd.size)
                audioTrack.play()
                delay(durationMs.toLong() + 150L)
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Exception) {
                // Ignore audio hardware exceptions in headless/test environments
            }
        }
    }

    /**
     * Trigger gentle haptic feedback pulse synced with breathing phases or protocol actions.
     */
    fun triggerGentleHaptic(durationMs: Long = 60L, enabled: Boolean = true) {
        if (!enabled) return
        val ctx = appContext ?: return
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            durationMs,
                            80
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Centralized session cleanup:
     * - Invalidates the active session reference first so its cancellation handler knows it is no longer active
     *   and never stops a newly created replacement session.
     * - Stops the TTS engine once for the invalidated session.
     * - Cancels the invalidated session's job and invokes its onCancelled callback if it hadn't finished yet.
     */
    private fun invalidateAndStopSession(targetSessionId: Long? = null) {
        val current = activeSession ?: return
        if (targetSessionId != null && current.sessionId != targetSessionId) {
            return
        }
        activeSession = null
        current.currentUtteranceId = null

        // Stop the previous TTS utterance safely before any replacement session starts speaking
        stopSpeechEngineOnly()

        current.job?.cancel()
        current.job = null

        if (current.terminalNotified.compareAndSet(false, true)) {
            current.onCancelled()
        }
    }

    private fun clearFinishedSession(sessionId: Long, stopEngine: Boolean) {
        val current = activeSession ?: return
        if (current.sessionId != sessionId) return
        activeSession = null
        current.currentUtteranceId = null
        current.job = null
        if (stopEngine) {
            stopSpeechEngineOnly()
        }
    }

    /**
     * Speaks a single Hindi utterance on the main thread for a specific sessionId and awaits completion via
     * suspendCancellableCoroutine + UtteranceCallbacks with a sensible safety timeout.
     * Verifies setUtteranceCallbacks() returns TextToSpeech.SUCCESS before calling speak().
     * Strictly ignores stale callbacks from previous sessions or non-matching utterances.
     */
    internal suspend fun speakUtteranceAndAwait(
        sessionId: Long,
        text: String,
        utteranceId: String,
        safetyTimeoutMs: Long = this.safetyTimeoutMs
    ): UtteranceOutcome = withContext(Dispatchers.Main.immediate) {
        if (!isCurrentSession(sessionId)) {
            return@withContext UtteranceOutcome.Failed("Session was superseded.")
        }

        val engine = ttsAdapter
        if (!isHindiTtsReady || engine == null) {
            return@withContext UtteranceOutcome.Failed(
                getUnavailableReason()
            )
        }

        activeSession?.takeIf { it.sessionId == sessionId }?.currentUtteranceId = utteranceId

        val outcome = withTimeoutOrNull(safetyTimeoutMs) {
            suspendCancellableCoroutine<UtteranceOutcome> { continuation ->
                val completed = AtomicBoolean(false)

                val callbacks = object : UtteranceCallbacks {
                    override fun onStart(utteranceId: String) {
                        if (!isCurrentUtterance(sessionId, utteranceId)) return
                    }

                    override fun onDone(utteranceId: String) {
                        if (!isCurrentUtterance(sessionId, utteranceId)) return
                        if (completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(UtteranceOutcome.Completed)
                            }
                        }
                    }

                    override fun onError(utteranceId: String, errorCode: Int?) {
                        if (!isCurrentUtterance(sessionId, utteranceId)) return
                        if (completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    UtteranceOutcome.Failed(
                                        buildSpeechErrorDescription(errorCode)
                                    )
                                )
                            }
                        }
                    }

                    override fun onStop(utteranceId: String, interrupted: Boolean) {
                        if (!isCurrentUtterance(sessionId, utteranceId)) return
                        if (completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    UtteranceOutcome.Failed("Hindi voice playback stopped.")
                                )
                            }
                        }
                    }
                }

                // Verify TTS callback registration BEFORE calling speak()
                val callbackRegResult = try {
                    engine.setUtteranceCallbacks(callbacks)
                } catch (_: Exception) {
                    TextToSpeech.ERROR
                }

                if (callbackRegResult != TextToSpeech.SUCCESS) {
                    if (completed.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resume(
                            UtteranceOutcome.Failed(
                                "Failed to register Hindi voice progress callbacks. Please check Android Text-to-Speech settings."
                            )
                        )
                    }
                    return@suspendCancellableCoroutine
                }

                continuation.invokeOnCancellation {
                    // Only stop the TTS engine if THIS session & utterance are still the active one.
                    // If a newer session already replaced activeSession, do NOT call engine.stop()!
                    if (isCurrentUtterance(sessionId, utteranceId)) {
                        stopSpeechEngineOnly()
                    }
                }

                val speakResult = try {
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, utteranceId)
                } catch (_: Exception) {
                    TextToSpeech.ERROR
                }

                if (speakResult == TextToSpeech.ERROR && completed.compareAndSet(false, true)) {
                    if (continuation.isActive) {
                        continuation.resume(
                            UtteranceOutcome.Failed(buildSpeechErrorDescription())
                        )
                    }
                }
            }
        }

        if (outcome == null) {
            // Safety timeout expired: clean up only if this session is still active
            if (isCurrentSession(sessionId)) {
                stopSpeechEngineOnly()
            }
            UtteranceOutcome.Failed(
                "Hindi voice playback timed out. Please verify Hindi voice data in Android Text-to-Speech settings."
            )
        } else {
            outcome
        }
    }

    private fun getUnavailableReason(): String {
        return when (val state = _hindiTtsState.value) {
            is HindiTtsState.Unavailable -> state.errorMessage
            is HindiTtsState.Initializing -> "Hindi Text-to-Speech is still initializing. Please try again in a moment."
            is HindiTtsState.Ready -> "Hindi voice engine is not ready. Please check Android Text-to-Speech settings."
        }
    }

    private fun buildSpeechErrorDescription(errorCode: Int? = null): String {
        val state = _hindiTtsState.value
        val networkNote = when {
            state is HindiTtsState.Ready && state.networkStatus == VoiceNetworkStatus.NETWORK_REQUIRED ->
                " The active Hindi voice requires an internet connection."
            state is HindiTtsState.Ready && state.networkStatus == VoiceNetworkStatus.UNKNOWN ->
                " Offline voice status could not be verified."
            else -> ""
        }
        return if (errorCode == TextToSpeech.ERROR_NETWORK || errorCode == TextToSpeech.ERROR_NETWORK_TIMEOUT) {
            "Hindi voice playback failed because network access is required for the active Hindi voice. Install an offline Hindi voice in Android Text-to-Speech settings."
        } else if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) {
            "Hindi voice data is not installed yet. Please download Hindi voice data in Android Text-to-Speech settings."
        } else {
            "Hindi voice playback failed.$networkNote Please check Android Text-to-Speech settings."
        }
    }

    /**
     * Plays a single Hindi voice preview using the exact same configured Hindi voice as the main rehearsal.
     * Fully invalidates any previous session before starting and guards all callbacks with sessionId.
     */
    fun playHindiVoicePreview(
        previewText: String = HINDI_PREVIEW_TEXT,
        soundEnabled: Boolean = true,
        safetyTimeoutMs: Long = this.safetyTimeoutMs,
        onNotice: (String) -> Unit = {},
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {},
        onCancelled: () -> Unit = {}
    ) {
        // 1. Fully invalidate and stop any previous active session first
        invalidateAndStopSession()

        if (!soundEnabled) {
            onError("Sound is disabled in Settings. Enable sound to test Hindi voice guidance.")
            return
        }

        if (!isHindiTtsReady) {
            onError(getUnavailableReason())
            return
        }

        val sessionId = sessionCounter.incrementAndGet()
        val session = ActiveSpeechSession(
            sessionId = sessionId,
            type = SpeechSessionType.PREVIEW,
            onCancelled = onCancelled
        )
        activeSession = session

        session.job = mainScope.launch {
            try {
                if (!isCurrentSession(sessionId)) return@launch

                val currentState = _hindiTtsState.value as? HindiTtsState.Ready
                val startNotice = currentState?.infoMessage ?: "Testing Hindi voice guidance..."
                onNotice(startNotice)

                val utteranceId = "session_${sessionId}_preview_${UUID.randomUUID()}"
                val result = speakUtteranceAndAwait(
                    sessionId = sessionId,
                    text = previewText,
                    utteranceId = utteranceId,
                    safetyTimeoutMs = safetyTimeoutMs
                )

                if (!isCurrentSession(sessionId)) return@launch

                when (result) {
                    is UtteranceOutcome.Completed -> {
                        if (session.terminalNotified.compareAndSet(false, true)) {
                            clearFinishedSession(sessionId, stopEngine = false)
                            val msg = when (currentState?.networkStatus) {
                                VoiceNetworkStatus.NETWORK_REQUIRED ->
                                    "Hindi voice preview completed (Network voice active — internet required)."
                                VoiceNetworkStatus.UNKNOWN ->
                                    "Hindi voice preview completed (Offline status not verified)."
                                else ->
                                    "Hindi voice preview completed clearly."
                            }
                            onSuccess(msg)
                        }
                    }

                    is UtteranceOutcome.Failed -> {
                        if (session.terminalNotified.compareAndSet(false, true)) {
                            clearFinishedSession(sessionId, stopEngine = true)
                            onError(result.reason)
                        }
                    }
                }
            } catch (e: CancellationException) {
                if (isCurrentSession(sessionId)) {
                    clearFinishedSession(sessionId, stopEngine = true)
                    if (session.terminalNotified.compareAndSet(false, true)) {
                        onCancelled()
                    }
                }
                throw e
            }
        }
    }

    /**
     * Plays the 3-Minute Guided Mental Rehearsal Script paragraph by paragraph with natural pauses,
     * opening and closing with a soft 432Hz/528Hz chime.
     * Uses unique session and utterance IDs so stale callbacks or cancellations from a previous session
     * can never interrupt or mutate a newer session.
     */
    fun startGuidedRehearsal(
        paragraphs: List<String>,
        soundEnabled: Boolean,
        chimeDelayMs: Long = 1200L,
        paragraphPauseMs: Long = 1800L,
        safetyTimeoutMs: Long = this.safetyTimeoutMs,
        onParagraphChange: (Int) -> Unit,
        onProgressUpdate: (Float) -> Unit,
        onNotice: (String) -> Unit = {},
        onError: (String) -> Unit = {},
        onCancelled: () -> Unit = {},
        onComplete: () -> Unit
    ) {
        // 1. Fully invalidate and stop any previous active session first
        invalidateAndStopSession()

        if (!soundEnabled) {
            onError("Sound is disabled in Settings. Enable sound to play Hindi Voice Guidance.")
            return
        }

        if (!isHindiTtsReady) {
            onError(getUnavailableReason())
            return
        }

        val sessionId = sessionCounter.incrementAndGet()
        val session = ActiveSpeechSession(
            sessionId = sessionId,
            type = SpeechSessionType.REHEARSAL,
            onCancelled = onCancelled
        )
        activeSession = session

        session.job = mainScope.launch {
            try {
                if (!isCurrentSession(sessionId)) return@launch

                val readyState = _hindiTtsState.value as? HindiTtsState.Ready
                readyState?.infoMessage?.let { notice ->
                    if (isCurrentSession(sessionId)) {
                        // Informational notice ONLY — does NOT stop rehearsal playback
                        onNotice(notice)
                    }
                }

                playSoftChime(frequencyHz = 432.0, durationMs = 1100, enabled = true)
                if (chimeDelayMs > 0) delay(chimeDelayMs)

                val totalParagraphs = paragraphs.size.coerceAtLeast(1)
                for (index in paragraphs.indices) {
                    if (!isCurrentSession(sessionId)) return@launch

                    onParagraphChange(index)
                    onProgressUpdate(index.toFloat() / totalParagraphs.toFloat())
                    val text = paragraphs[index]
                    val utteranceId = "session_${sessionId}_rehearsal_utt_${index}_${UUID.randomUUID()}"

                    val outcome = speakUtteranceAndAwait(
                        sessionId = sessionId,
                        text = text,
                        utteranceId = utteranceId,
                        safetyTimeoutMs = safetyTimeoutMs
                    )

                    if (!isCurrentSession(sessionId)) return@launch

                    when (outcome) {
                        is UtteranceOutcome.Completed -> {
                            onProgressUpdate((index + 0.75f) / totalParagraphs.toFloat())
                            if (index < paragraphs.lastIndex && paragraphPauseMs > 0) {
                                delay(paragraphPauseMs)
                            }
                        }

                        is UtteranceOutcome.Failed -> {
                            if (session.terminalNotified.compareAndSet(false, true)) {
                                clearFinishedSession(sessionId, stopEngine = true)
                                onError(outcome.reason)
                            }
                            return@launch
                        }
                    }
                }

                if (!isCurrentSession(sessionId)) return@launch

                onProgressUpdate(1f)
                playSoftChime(frequencyHz = 528.0, durationMs = 1300, enabled = true)
                if (chimeDelayMs > 0) delay(chimeDelayMs)

                if (isCurrentSession(sessionId) && session.terminalNotified.compareAndSet(false, true)) {
                    clearFinishedSession(sessionId, stopEngine = false)
                    onComplete()
                }
            } catch (e: CancellationException) {
                if (isCurrentSession(sessionId)) {
                    clearFinishedSession(sessionId, stopEngine = true)
                    if (session.terminalNotified.compareAndSet(false, true)) {
                        onCancelled()
                    }
                }
                throw e
            }
        }
    }

    private fun stopSpeechEngineOnly() {
        try {
            ttsAdapter?.stop()
        } catch (_: Exception) {
        }
    }

    fun stopGuidedRehearsal() {
        invalidateAndStopSession()
    }

    private fun createNotificationChannel() {
        val ctx = appContext ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Night Protocol Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Gentle T-45m screen cutoff & bedtime reminders"
            }
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun sendNightProtocolNotification(title: String, message: String, soundEnabled: Boolean) {
        playSoftChime(frequencyHz = 432.0, durationMs = 950, enabled = soundEnabled)
        val ctx = appContext ?: return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            nm?.notify(1021, notification)
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        invalidateAndStopSession()
        try {
            ttsAdapter?.shutdown()
        } catch (_: Exception) {
        }
        ttsAdapter = null
        isHindiTtsReady = false
        mainScope.cancel()
        audioScope.cancel()
    }

    companion object {
        private const val CHANNEL_ID = "neuroreset_night_protocol"
        const val HINDI_PREVIEW_TEXT =
            "नमस्कार। यह NeuroRest की हिंदी आवाज़ का परीक्षण है। कृपया आवाज़ की स्पष्टता और उच्चारण पर ध्यान दें।"
    }
}
