package com.example

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.example.audio.HindiTtsState
import com.example.audio.SoundAndSpeechEngine
import com.example.audio.TtsEngineAdapter
import com.example.audio.TtsVoiceDescriptor
import com.example.audio.UtteranceCallbacks
import com.example.audio.VoiceNetworkStatus
import com.example.data.NeuroscienceConstants
import com.example.viewmodel.AppTab
import com.example.viewmodel.NeuroResetViewModel
import com.example.viewmodel.getPhaseInfoForDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

private class FakeTtsEngineAdapter(
    var languageAvailability: Int = TextToSpeech.LANG_COUNTRY_AVAILABLE,
    var setLanguageResult: Int = TextToSpeech.LANG_COUNTRY_AVAILABLE,
    var availableVoices: Set<TtsVoiceDescriptor>? = emptySet(),
    var setVoiceResult: Int = TextToSpeech.SUCCESS,
    var currentVoice: TtsVoiceDescriptor? = null,
    var autoCompleteSpeak: Boolean = true
) : TtsEngineAdapter {

    var callbacks: UtteranceCallbacks? = null
    val spokenUtterances = mutableListOf<Pair<String, String>>()
    var stopCallCount = 0
    var lastSpokenUtteranceId: String? = null

    override fun isLanguageAvailable(locale: Locale): Int = languageAvailability

    override fun setLanguage(locale: Locale): Int = setLanguageResult

    override fun setSpeechRate(rate: Float): Int = TextToSpeech.SUCCESS

    override fun setPitch(pitch: Float): Int = TextToSpeech.SUCCESS

    override fun getVoices(): Set<TtsVoiceDescriptor>? = availableVoices

    override fun setVoice(voiceName: String): Int {
        if (setVoiceResult == TextToSpeech.SUCCESS) {
            currentVoice = availableVoices?.firstOrNull { it.name == voiceName }
        }
        return setVoiceResult
    }

    override fun getVoice(): TtsVoiceDescriptor? = currentVoice

    override fun setUtteranceCallbacks(callbacks: UtteranceCallbacks): Int {
        this.callbacks = callbacks
        return TextToSpeech.SUCCESS
    }

    override fun speak(text: String, queueMode: Int, utteranceId: String): Int {
        spokenUtterances.add(utteranceId to text)
        lastSpokenUtteranceId = utteranceId
        callbacks?.onStart(utteranceId)
        if (autoCompleteSpeak) {
            callbacks?.onDone(utteranceId)
        }
        return TextToSpeech.SUCCESS
    }

    override fun stop(): Int {
        stopCallCount++
        return TextToSpeech.SUCCESS
    }

    override fun shutdown() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExampleUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun unknownNetworkStatus_whenGetVoicesReturnsEmpty_isNeverLabelledOffline() {
        val engine = SoundAndSpeechEngine(context = null, autoInit = false)
        val fakeAdapter = FakeTtsEngineAdapter(
            availableVoices = emptySet(),
            currentVoice = null
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)

        val state = engine.hindiTtsState.value
        assertTrue("Expected HindiTtsState.Ready but was $state", state is HindiTtsState.Ready)
        val readyState = state as HindiTtsState.Ready
        assertEquals(VoiceNetworkStatus.UNKNOWN, readyState.networkStatus)
        assertNotNull(readyState.infoMessage)
        assertTrue(
            readyState.infoMessage!!.contains("could not be verified", ignoreCase = true)
        )
        engine.shutdown()
    }

    @Test
    fun voiceSelectionFailure_whenSetVoiceFailsAndNoHindiFallback_marksUnavailable() {
        val engine = SoundAndSpeechEngine(context = null, autoInit = false)
        val hiLocale = Locale.forLanguageTag("hi-IN")
        val candidateVoice = TtsVoiceDescriptor(
            name = "hi-in-x-hin-local",
            locale = hiLocale,
            quality = Voice.QUALITY_HIGH,
            latency = Voice.LATENCY_LOW,
            isNetworkConnectionRequired = false
        )
        val englishFallbackVoice = TtsVoiceDescriptor(
            name = "en-us-x-sfg-local",
            locale = Locale.US,
            quality = Voice.QUALITY_HIGH,
            latency = Voice.LATENCY_LOW,
            isNetworkConnectionRequired = false
        )

        val fakeAdapter = FakeTtsEngineAdapter(
            availableVoices = setOf(candidateVoice),
            setVoiceResult = TextToSpeech.ERROR,
            currentVoice = englishFallbackVoice
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)

        val state = engine.hindiTtsState.value
        assertTrue(
            "Expected Unavailable when setVoice fails and active voice is non-Hindi, got $state",
            state is HindiTtsState.Unavailable
        )
        engine.shutdown()
    }

    @Test
    fun voiceSelection_whenOfflineHindiVoiceAppliesSuccessfully_confirmsOfflineStatus() {
        val engine = SoundAndSpeechEngine(context = null, autoInit = false)
        val hiLocale = Locale.forLanguageTag("hi-IN")
        val offlineVoice = TtsVoiceDescriptor(
            name = "hi-in-x-hin-local",
            locale = hiLocale,
            quality = Voice.QUALITY_HIGH,
            latency = Voice.LATENCY_LOW,
            isNetworkConnectionRequired = false
        )
        val networkVoice = TtsVoiceDescriptor(
            name = "hi-in-x-hin-network",
            locale = hiLocale,
            quality = Voice.QUALITY_VERY_HIGH,
            latency = Voice.LATENCY_NORMAL,
            isNetworkConnectionRequired = true
        )

        val fakeAdapter = FakeTtsEngineAdapter(
            availableVoices = setOf(networkVoice, offlineVoice),
            setVoiceResult = TextToSpeech.SUCCESS
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)

        val state = engine.hindiTtsState.value
        assertTrue(state is HindiTtsState.Ready)
        val ready = state as HindiTtsState.Ready
        assertEquals("hi-in-x-hin-local", ready.voiceName)
        assertEquals(VoiceNetworkStatus.OFFLINE_CONFIRMED, ready.networkStatus)
        assertNull(ready.infoMessage)
        engine.shutdown()
    }

    @Test
    fun informationalNotice_duringNetworkVoiceRehearsal_doesNotStopActivePlayback() = runTest {
        val engine = SoundAndSpeechEngine(context = null, autoInit = false)
        val hiLocale = Locale.forLanguageTag("hi-IN")
        val networkOnlyVoice = TtsVoiceDescriptor(
            name = "hi-in-x-hin-network",
            locale = hiLocale,
            quality = Voice.QUALITY_HIGH,
            latency = Voice.LATENCY_NORMAL,
            isNetworkConnectionRequired = true // Network required -> triggers informational notice
        )
        val fakeAdapter = FakeTtsEngineAdapter(
            availableVoices = setOf(networkOnlyVoice),
            setVoiceResult = TextToSpeech.SUCCESS,
            autoCompleteSpeak = false // Hold on first paragraph so we can inspect active playback state
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)

        var isRehearsalPlaying = true
        val notices = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val activeParagraphs = mutableListOf<Int>()

        engine.startGuidedRehearsal(
            paragraphs = listOf("पहला वाक्य।", "दूसरा वाक्य।"),
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = { index -> activeParagraphs.add(index) },
            onProgressUpdate = {},
            onNotice = { notice ->
                // Informational notice callback must NOT stop playback
                notices.add(notice)
            },
            onError = { err ->
                isRehearsalPlaying = false
                errors.add(err)
            },
            onCancelled = {
                isRehearsalPlaying = false
            },
            onComplete = {
                isRehearsalPlaying = false
            }
        )

        // Verify notice was emitted, error was NOT emitted, and playback is STILL active on paragraph 0
        assertEquals(1, notices.size)
        assertTrue(notices.first().contains("internet access required", ignoreCase = true))
        assertTrue(errors.isEmpty())
        assertTrue("Playback must remain active after informational notice", isRehearsalPlaying)
        assertEquals(listOf(0), activeParagraphs)

        // Now complete paragraph 0 and paragraph 1
        val firstUttId = fakeAdapter.lastSpokenUtteranceId
        assertNotNull(firstUttId)
        fakeAdapter.callbacks?.onDone(firstUttId!!)

        assertEquals(listOf(0, 1), activeParagraphs)
        assertTrue("Playback must still be active on second paragraph", isRehearsalPlaying)

        val secondUttId = fakeAdapter.lastSpokenUtteranceId
        fakeAdapter.callbacks?.onDone(secondUttId!!)

        assertFalse("Playback should finish cleanly after all paragraphs complete", isRehearsalPlaying)
        assertTrue(errors.isEmpty())
        engine.shutdown()
    }

    @Test
    fun previewAndRehearsalCancellation_stopsPreviousSessionSafely() = runTest {
        val engine = SoundAndSpeechEngine(context = null, autoInit = false)
        val hiLocale = Locale.forLanguageTag("hi-IN")
        val offlineVoice = TtsVoiceDescriptor(
            name = "hi-in-x-hin-local",
            locale = hiLocale,
            quality = Voice.QUALITY_HIGH,
            latency = Voice.LATENCY_LOW,
            isNetworkConnectionRequired = false
        )
        val fakeAdapter = FakeTtsEngineAdapter(
            availableVoices = setOf(offlineVoice),
            setVoiceResult = TextToSpeech.SUCCESS,
            autoCompleteSpeak = false
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)

        var rehearsalCancelled = false
        var previewCompleted = false

        // Start rehearsal (stays in-progress on paragraph 0)
        engine.startGuidedRehearsal(
            paragraphs = NeuroscienceConstants.REHEARSAL_PARAGRAPHS,
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onCancelled = { rehearsalCancelled = true },
            onComplete = {}
        )
        assertEquals(1, fakeAdapter.spokenUtterances.size)

        // Starting preview while rehearsal is running must cancel rehearsal and stop TTS engine
        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { previewCompleted = true }
        )

        assertTrue("Rehearsal should be cancelled when preview starts", rehearsalCancelled)
        assertTrue("TTS stop() should be called on cancellation", fakeAdapter.stopCallCount >= 1)
        assertEquals(2, fakeAdapter.spokenUtterances.size)
        assertEquals(
            SoundAndSpeechEngine.HINDI_PREVIEW_TEXT,
            fakeAdapter.spokenUtterances.last().second
        )

        // Complete the preview utterance
        fakeAdapter.callbacks?.onDone(fakeAdapter.lastSpokenUtteranceId!!)
        assertTrue("Preview should complete after onDone", previewCompleted)

        // Explicit stopGuidedRehearsal stops active playback
        val stopsBefore = fakeAdapter.stopCallCount
        engine.stopGuidedRehearsal()
        assertTrue(fakeAdapter.stopCallCount > stopsBefore)
        engine.shutdown()
    }

    @Test
    fun devanagariHindiRehearsalScript_matchesExact8Paragraphs() {
        val paragraphs = NeuroscienceConstants.REHEARSAL_PARAGRAPHS
        assertEquals(8, paragraphs.size)
        assertEquals(
            "मैं अब आराम और शांति से सोने की तैयारी कर रहा हूँ।",
            paragraphs[0]
        )
        assertEquals(
            "अगर रात में मेरी नींद खुलती है, तो मैं पहले धीरे से समझूँगा कि मैं कहाँ हूँ और कैसा महसूस कर रहा हूँ।",
            paragraphs[1]
        )
        assertEquals(
            "मुझे जल्दबाज़ी करने या खुद को दोष देने की ज़रूरत नहीं है।",
            paragraphs[2]
        )
        assertEquals(
            "मैं अपने आसपास के वातावरण को पहचान सकता हूँ और सहज साँस ले सकता हूँ।",
            paragraphs[3]
        )
        assertEquals(
            "अगर मैं पूरी तरह जागा हुआ महसूस करूँ, तो आराम से बैठ सकता हूँ और ज़रूरत हो तो थोड़ा पानी पी सकता हूँ।",
            paragraphs[4]
        )
        assertEquals(
            "अगर मुझे उलझन या परेशानी महसूस होती है, तो मैं सुरक्षित तरीके से मदद ले सकता हूँ।",
            paragraphs[5]
        )
        assertEquals(
            "जब मैं सहज महसूस करूँ, तब आराम से वापस लेट सकता हूँ।",
            paragraphs[6]
        )
        assertEquals(
            "हर रात अलग हो सकती है। मैं धैर्य के साथ अपनी नींद और सेहत का ध्यान रखूँगा।",
            paragraphs[7]
        )
    }

    @Test
    fun hindiPreviewText_matchesExactSpecification() {
        assertEquals(
            "नमस्कार। यह NeuroRest की हिंदी आवाज़ का परीक्षण है। कृपया आवाज़ की स्पष्टता और उच्चारण पर ध्यान दें।",
            SoundAndSpeechEngine.HINDI_PREVIEW_TEXT
        )
    }

    @Test
    fun nightProtocolScheduleOffsets_calculateT45AndT15Correctly() {
        val (t45Hour, t45Minute) = NeuroResetViewModel.calculateOffsetTime(22, 30, -45)
        assertEquals(21, t45Hour)
        assertEquals(45, t45Minute)
        assertEquals("09:45 PM", NeuroResetViewModel.formatTime(t45Hour, t45Minute))

        val (t15Hour, t15Minute) = NeuroResetViewModel.calculateOffsetTime(22, 30, -15)
        assertEquals(22, t15Hour)
        assertEquals(15, t15Minute)
        assertEquals("10:15 PM", NeuroResetViewModel.formatTime(t15Hour, t15Minute))
    }

    @Test
    fun phaseInfo_mapsAll21DaysToThreePhases() {
        assertEquals(1, getPhaseInfoForDay(1).phaseNumber)
        assertEquals(1, getPhaseInfoForDay(7).phaseNumber)
        assertEquals(2, getPhaseInfoForDay(8).phaseNumber)
        assertNotNull(getPhaseInfoForDay(10).extinctionBadge)
        assertEquals(3, getPhaseInfoForDay(15).phaseNumber)
        assertEquals(3, getPhaseInfoForDay(21).phaseNumber)
        assertEquals(4, AppTab.entries.size)
    }
}
