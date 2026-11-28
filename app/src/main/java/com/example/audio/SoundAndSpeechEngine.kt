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
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

sealed class HindiTtsState {
    object Initializing : HindiTtsState()
    data class Ready(
        val voiceName: String,
        val requiresNetwork: Boolean,
        val infoMessage: String? = null
    ) : HindiTtsState()

    data class Unavailable(val errorMessage: String) : HindiTtsState()
}

sealed class UtteranceOutcome {
    object Completed : UtteranceOutcome()
    data class Failed(val reason: String) : UtteranceOutcome()
}

class SoundAndSpeechEngine(context: Context) {

    private val appContext: Context = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var tts: TextToSpeech? = null
    private val initStarted = AtomicBoolean(false)
    private var isHindiTtsReady = false

    private val _hindiTtsState = MutableStateFlow<HindiTtsState>(HindiTtsState.Initializing)
    val hindiTtsState: StateFlow<HindiTtsState> = _hindiTtsState.asStateFlow()

    private var activeSpeechJob: Job? = null

    init {
        initTtsOnce()
        createNotificationChannel()
    }

    private fun initTtsOnce() {
        if (!initStarted.compareAndSet(false, true)) return
        mainScope.launch {
            try {
                tts = TextToSpeech(appContext) { status ->
                    mainScope.launch {
                        configureHindiTts(status)
                    }
                }
            } catch (e: Exception) {
                isHindiTtsReady = false
                _hindiTtsState.value = HindiTtsState.Unavailable(
                    "Hindi Text-to-Speech could not be initialized. Please check Android Text-to-Speech settings."
                )
            }
        }
    }

    internal fun configureHindiTts(status: Int) {
        val engine = tts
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
                "Hindi (hi-IN) voice data is not installed. Please install Hindi voice data in Android Settings -> Text-to-Speech output."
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

        // Start with moderate, natural speech rate around 0.92f and neutral pitch around 1.0f
        try {
            engine.setSpeechRate(0.92f)
            engine.setPitch(1.0f)
        } catch (_: Exception) {
        }

        // Inspect available TTS voices using getVoices()
        val availableVoices: Set<Voice> = try {
            engine.voices ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }

        val hindiVoices = availableVoices.filter { voice ->
            val loc = voice.locale
            loc != null &&
                loc.language.equals("hi", ignoreCase = true) &&
                !(voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) ?: false)
        }

        if (availableVoices.isNotEmpty() && hindiVoices.isEmpty()) {
            // If engine enumerates voices and zero usable Hindi voices exist
            isHindiTtsReady = false
            _hindiTtsState.value = HindiTtsState.Unavailable(
                "No usable Hindi voice found on this device. Please install Hindi (India) voice data in Android's Text-to-Speech settings."
            )
            return
        }

        // Prefer:
        // 1. Hindi India (hi-IN)
        // 2. On-device voices (!voice.isNetworkConnectionRequired)
        // 3. Higher-quality available Hindi voices (voice.quality descending, latency ascending)
        val selectedVoice = selectBestHindiVoice(hindiVoices)

        if (selectedVoice != null) {
            try {
                engine.voice = selectedVoice
            } catch (_: Exception) {
            }
            val requiresNet = selectedVoice.isNetworkConnectionRequired
            val netNotice = if (requiresNet) {
                "Offline Hindi voice unavailable — using network Hindi voice (internet access required)."
            } else {
                null
            }
            isHindiTtsReady = true
            _hindiTtsState.value = HindiTtsState.Ready(
                voiceName = selectedVoice.name,
                requiresNetwork = requiresNet,
                infoMessage = netNotice
            )
        } else {
            // Engine supports hi-IN via setLanguage() even if getVoices() returned empty
            isHindiTtsReady = true
            _hindiTtsState.value = HindiTtsState.Ready(
                voiceName = "hi-IN-default",
                requiresNetwork = false,
                infoMessage = null
            )
        }
    }

    internal fun selectBestHindiVoice(hindiVoices: List<Voice>): Voice? {
        if (hindiVoices.isEmpty()) return null
        return hindiVoices.sortedWith(
            Comparator<Voice> { a, b ->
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
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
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
     * Speaks a single Hindi utterance on the main thread and awaits completion via
     * suspendCancellableCoroutine + UtteranceProgressListener with a sensible safety timeout.
     */
    private suspend fun speakUtteranceAndAwait(
        text: String,
        utteranceId: String,
        safetyTimeoutMs: Long = 45_000L
    ): UtteranceOutcome = withContext(Dispatchers.Main.immediate) {
        val engine = tts
        if (!isHindiTtsReady || engine == null) {
            return@withContext UtteranceOutcome.Failed(
                getUnavailableReason()
            )
        }

        val outcome = withTimeoutOrNull(safetyTimeoutMs) {
            suspendCancellableCoroutine<UtteranceOutcome> { continuation ->
                val completed = AtomicBoolean(false)

                val listener = object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        // Speech started for utterance
                    }

                    override fun onDone(id: String?) {
                        if (id == utteranceId && completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(UtteranceOutcome.Completed)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    UtteranceOutcome.Failed(
                                        buildSpeechErrorDescription()
                                    )
                                )
                            }
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    UtteranceOutcome.Failed(
                                        buildSpeechErrorDescription(errorCode)
                                    )
                                )
                            }
                        }
                    }

                    override fun onStop(id: String?, interrupted: Boolean) {
                        if (id == utteranceId && completed.compareAndSet(false, true)) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    UtteranceOutcome.Failed("Hindi voice playback stopped.")
                                )
                            }
                        }
                    }
                }

                engine.setOnUtteranceProgressListener(listener)

                continuation.invokeOnCancellation {
                    try {
                        engine.stop()
                    } catch (_: Exception) {
                    }
                }

                val params = Bundle()
                val speakResult = try {
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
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
            try {
                engine.stop()
            } catch (_: Exception) {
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
        val networkNote = if (state is HindiTtsState.Ready && state.requiresNetwork) {
            " The available Hindi voice requires an active internet connection."
        } else {
            ""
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
     * Prevents overlapping sessions and stops any previous speech safely.
     */
    fun playHindiVoicePreview(
        previewText: String = HINDI_PREVIEW_TEXT,
        soundEnabled: Boolean = true,
        onStarted: (String?) -> Unit = {},
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        stopGuidedRehearsal()

        if (!soundEnabled) {
            onError("Sound is disabled in Settings. Enable sound to test Hindi voice guidance.")
            return
        }

        activeSpeechJob = mainScope.launch {
            if (!isHindiTtsReady) {
                onError(getUnavailableReason())
                return@launch
            }

            val currentState = _hindiTtsState.value as? HindiTtsState.Ready
            onStarted(currentState?.infoMessage)

            val utteranceId = "hindi_preview_${UUID.randomUUID()}"
            when (val result = speakUtteranceAndAwait(previewText, utteranceId)) {
                is UtteranceOutcome.Completed -> {
                    val msg = if (currentState?.requiresNetwork == true) {
                        "Hindi voice preview completed (Network voice active — internet required)."
                    } else {
                        "Hindi voice preview completed clearly."
                    }
                    onSuccess(msg)
                }

                is UtteranceOutcome.Failed -> {
                    onError(result.reason)
                }
            }
        }
    }

    /**
     * Plays the 3-Minute Guided Mental Rehearsal Script paragraph by paragraph with natural pauses,
     * opening and closing with a soft 432Hz/528Hz chime.
     * Never pretends audio was played if Hindi speech fails or is unavailable.
     */
    fun startGuidedRehearsal(
        paragraphs: List<String>,
        soundEnabled: Boolean,
        onParagraphChange: (Int) -> Unit,
        onProgressUpdate: (Float) -> Unit,
        onInfoOrError: (String) -> Unit = {},
        onComplete: () -> Unit
    ) {
        stopGuidedRehearsal()

        if (!soundEnabled) {
            onInfoOrError("Sound is disabled in Settings. Enable sound to play Hindi Voice Guidance.")
            return
        }

        activeSpeechJob = mainScope.launch {
            if (!isHindiTtsReady) {
                onInfoOrError(getUnavailableReason())
                return@launch
            }

            val readyState = _hindiTtsState.value as? HindiTtsState.Ready
            readyState?.infoMessage?.let { notice ->
                onInfoOrError(notice)
            }

            try {
                playSoftChime(frequencyHz = 432.0, durationMs = 1100, enabled = true)
                delay(1200L)

                val totalParagraphs = paragraphs.size.coerceAtLeast(1)
                for (index in paragraphs.indices) {
                    onParagraphChange(index)
                    onProgressUpdate(index.toFloat() / totalParagraphs.toFloat())
                    val text = paragraphs[index]
                    val utteranceId = "rehearsal_utt_${index}_${UUID.randomUUID()}"

                    when (val outcome = speakUtteranceAndAwait(text, utteranceId)) {
                        is UtteranceOutcome.Completed -> {
                            onProgressUpdate((index + 0.75f) / totalParagraphs.toFloat())
                            // Natural paragraph pause before continuing to next paragraph
                            if (index < paragraphs.lastIndex) {
                                delay(1800L)
                            }
                        }

                        is UtteranceOutcome.Failed -> {
                            stopSpeechEngineOnly()
                            onInfoOrError(outcome.reason)
                            return@launch
                        }
                    }
                }

                onProgressUpdate(1f)
                playSoftChime(frequencyHz = 528.0, durationMs = 1300, enabled = true)
                delay(1100L)
                onComplete()
            } catch (e: CancellationException) {
                stopSpeechEngineOnly()
                throw e
            }
        }
    }

    private fun stopSpeechEngineOnly() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun stopGuidedRehearsal() {
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        mainScope.launch {
            stopSpeechEngineOnly()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Night Protocol Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Gentle T-45m screen cutoff & bedtime reminders"
            }
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun sendNightProtocolNotification(title: String, message: String, soundEnabled: Boolean) {
        playSoftChime(frequencyHz = 432.0, durationMs = 950, enabled = soundEnabled)
        try {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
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
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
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
