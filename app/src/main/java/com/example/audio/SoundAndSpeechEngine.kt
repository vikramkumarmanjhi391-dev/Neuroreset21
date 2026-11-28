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
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundAndSpeechEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private val engineScope = CoroutineScope(Dispatchers.Default)
    private var rehearsalJob: Job? = null

    init {
        initTts()
        createNotificationChannel()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val hiLocale = Locale("hi", "IN")
                    val enInLocale = Locale("en", "IN")
                    val result = tts?.setLanguage(hiLocale)
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(enInLocale)
                    }
                    tts?.setSpeechRate(0.88f) // Calm, slow sleep-inducing tempo
                    tts?.setPitch(0.92f) // Warm lower pitch
                    isTtsReady = true
                }
            }
        } catch (_: Exception) {
            isTtsReady = false
        }
    }

    /**
     * Synthesizes a gentle, warm singing-bowl / sine-wave chime without any external audio URLs.
     */
    fun playSoftChime(frequencyHz: Double = 432.0, durationMs: Int = 900, enabled: Boolean = true) {
        if (!enabled) return
        engineScope.launch {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val generatedSnd = ShortArray(numSamples)

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    // Gentle exponential envelope decay + soft attack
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
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            durationMs,
                            80 // Soft gentle amplitude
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
     * Plays the 3-Minute Guided Mental Rehearsal Script paragraph by paragraph with natural pauses,
     * opening and closing with a soft 432Hz/528Hz chime.
     */
    fun startGuidedRehearsal(
        paragraphs: List<String>,
        soundEnabled: Boolean,
        onParagraphChange: (Int) -> Unit,
        onProgressUpdate: (Float) -> Unit,
        onComplete: () -> Unit
    ) {
        stopGuidedRehearsal()
        rehearsalJob = engineScope.launch {
            playSoftChime(frequencyHz = 432.0, durationMs = 1100, enabled = soundEnabled)
            delay(1300L)

            val totalParagraphs = paragraphs.size
            for (index in paragraphs.indices) {
                onParagraphChange(index)
                onProgressUpdate(index.toFloat() / totalParagraphs.toFloat())
                val text = paragraphs[index]

                if (soundEnabled && isTtsReady && tts != null) {
                    speakAndWait(text, "rehearsal_utt_$index")
                } else {
                    // Simulated calm reading pace when sound is muted or TTS unavailable
                    val readingDurationMs = (text.length * 68L).coerceAtLeast(3200L)
                    delay(readingDurationMs)
                }

                // Natural pause between paragraphs (2.4 seconds of calm silence)
                onProgressUpdate((index + 0.7f) / totalParagraphs.toFloat())
                delay(2400L)
            }

            onProgressUpdate(1f)
            playSoftChime(frequencyHz = 528.0, durationMs = 1300, enabled = soundEnabled)
            delay(1200L)
            onComplete()
        }
    }

    private suspend fun speakAndWait(text: String, utteranceId: String) {
        var finished = false
        try {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId) finished = true
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) finished = true
                }
            })
            val params = Bundle()
            val res = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (res == TextToSpeech.ERROR) {
                finished = true
            }
        } catch (_: Exception) {
            finished = true
        }

        val maxWaitMs = (text.length * 90L).coerceAtLeast(4500L)
        var waited = 0L
        while (!finished && waited < maxWaitMs) {
            delay(200L)
            waited += 200L
        }
    }

    fun stopGuidedRehearsal() {
        rehearsalJob?.cancel()
        rehearsalJob = null
        try {
            tts?.stop()
        } catch (_: Exception) {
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
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun sendNightProtocolNotification(title: String, message: String, soundEnabled: Boolean) {
        playSoftChime(frequencyHz = 432.0, durationMs = 950, enabled = soundEnabled)
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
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
        stopGuidedRehearsal()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "neuroreset_night_protocol"
    }
}
