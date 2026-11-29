package com.example

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.example.audio.HindiTtsState
import com.example.audio.SoundAndSpeechEngine
import com.example.audio.SpeechSessionType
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
    var setUtteranceCallbacksResult: Int = TextToSpeech.SUCCESS,
    var currentVoice: TtsVoiceDescriptor? = null,
    var autoCompleteSpeak: Boolean = true
) : TtsEngineAdapter {

    var callbacks: UtteranceCallbacks? = null
    val registeredCallbacksHistory = mutableListOf<UtteranceCallbacks>()
    val spokenUtterances = mutableListOf<Pair<String, String>>()
    var stopCallCount = 0
    var shutdownCallCount = 0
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
        if (setUtteranceCallbacksResult == TextToSpeech.SUCCESS) {
            this.callbacks = callbacks
            registeredCallbacksHistory.add(callbacks)
        }
        return setUtteranceCallbacksResult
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

    override fun shutdown() {
        shutdownCallCount++
    }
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

    private fun createOfflineReadyEngine(
        autoCompleteSpeak: Boolean = false,
        setUtteranceCallbacksResult: Int = TextToSpeech.SUCCESS,
        safetyTimeoutMs: Long = 28_000L
    ): Pair<SoundAndSpeechEngine, FakeTtsEngineAdapter> {
        val engine = SoundAndSpeechEngine(
            context = null,
            autoInit = false,
            safetyTimeoutMs = safetyTimeoutMs
        )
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
            setUtteranceCallbacksResult = setUtteranceCallbacksResult,
            autoCompleteSpeak = autoCompleteSpeak
        )
        engine.attachTtsAdapterForTest(fakeAdapter, TextToSpeech.SUCCESS)
        return engine to fakeAdapter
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

    // =========================================================================
    // PHASE 1.2 — AUDIO SESSION LIFECYCLE, CANCELLATION & CALLBACK TESTS
    // =========================================================================

    // 1. Callback registration failure returns an error and never calls speak().
    @Test
    fun callbackRegistrationFailure_returnsErrorAndNeverCallsSpeak() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(
            autoCompleteSpeak = false,
            setUtteranceCallbacksResult = TextToSpeech.ERROR
        )

        val previewErrors = mutableListOf<String>()
        var previewSucceeded = false

        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { previewSucceeded = true },
            onError = { previewErrors.add(it) }
        )

        assertFalse("Preview must not succeed when callback registration fails", previewSucceeded)
        assertEquals(1, previewErrors.size)
        assertTrue(previewErrors.first().contains("Failed to register Hindi voice", ignoreCase = true))
        assertTrue("speak() must never be called when setUtteranceCallbacks fails", fakeAdapter.spokenUtterances.isEmpty())
        assertNull("Active session should be cleaned up on failure", engine.getActiveSessionIdForTest())

        // Also verify Guided Rehearsal fails immediately without calling speak()
        val rehearsalErrors = mutableListOf<String>()
        var rehearsalCompleted = false
        engine.startGuidedRehearsal(
            paragraphs = listOf("पहला वाक्य।"),
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onError = { rehearsalErrors.add(it) },
            onComplete = { rehearsalCompleted = true }
        )

        assertFalse(rehearsalCompleted)
        assertEquals(1, rehearsalErrors.size)
        assertTrue(rehearsalErrors.first().contains("Failed to register Hindi voice", ignoreCase = true))
        assertTrue(fakeAdapter.spokenUtterances.isEmpty())
        assertNull(engine.getActiveSessionIdForTest())
        engine.shutdown()
    }

    // 2. Starting Preview during Rehearsal safely cancels the previous session.
    @Test
    fun startingPreviewDuringRehearsal_safelyCancelsPreviousSession() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        var rehearsalCancelCount = 0
        var rehearsalCompleteCount = 0
        var previewCompleteCount = 0

        engine.startGuidedRehearsal(
            paragraphs = NeuroscienceConstants.REHEARSAL_PARAGRAPHS,
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onCancelled = { rehearsalCancelCount++ },
            onComplete = { rehearsalCompleteCount++ }
        )

        val rehearsalSessionId = engine.getActiveSessionIdForTest()
        assertNotNull(rehearsalSessionId)
        assertEquals(SpeechSessionType.REHEARSAL, engine.getActiveSessionTypeForTest())

        // Start preview while rehearsal is active
        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { previewCompleteCount++ }
        )

        val previewSessionId = engine.getActiveSessionIdForTest()
        assertNotNull(previewSessionId)
        assertNotEquals(rehearsalSessionId, previewSessionId)
        assertEquals(SpeechSessionType.PREVIEW, engine.getActiveSessionTypeForTest())
        assertEquals("Rehearsal onCancelled must be called exactly once", 1, rehearsalCancelCount)
        assertEquals(0, rehearsalCompleteCount)

        // Complete the active preview session
        fakeAdapter.callbacks?.onDone(fakeAdapter.lastSpokenUtteranceId!!)
        assertEquals(1, previewCompleteCount)
        assertNull(engine.getActiveSessionIdForTest())
        engine.shutdown()
    }

    // 3. Starting Rehearsal during Preview safely cancels the previous session.
    @Test
    fun startingRehearsalDuringPreview_safelyCancelsPreviousSession() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        var previewCancelCount = 0
        var previewSuccessCount = 0
        var rehearsalCompleteCount = 0

        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { previewSuccessCount++ },
            onCancelled = { previewCancelCount++ }
        )

        val previewSessionId = engine.getActiveSessionIdForTest()
        assertNotNull(previewSessionId)
        assertEquals(SpeechSessionType.PREVIEW, engine.getActiveSessionTypeForTest())

        // Start Guided Rehearsal while Preview is active
        engine.startGuidedRehearsal(
            paragraphs = listOf("पहला वाक्य।"),
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onComplete = { rehearsalCompleteCount++ }
        )

        val rehearsalSessionId = engine.getActiveSessionIdForTest()
        assertNotNull(rehearsalSessionId)
        assertNotEquals(previewSessionId, rehearsalSessionId)
        assertEquals(SpeechSessionType.REHEARSAL, engine.getActiveSessionTypeForTest())
        assertEquals("Preview onCancelled must be invoked exactly once", 1, previewCancelCount)
        assertEquals(0, previewSuccessCount)

        // Complete the active rehearsal
        fakeAdapter.callbacks?.onDone(fakeAdapter.lastSpokenUtteranceId!!)
        assertEquals(1, rehearsalCompleteCount)
        assertNull(engine.getActiveSessionIdForTest())
        engine.shutdown()
    }

    // 4. A late callback from an old session cannot stop a new session.
    @Test
    fun lateCallbackFromOldSession_cannotStopNewSession() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        val session2Errors = mutableListOf<String>()
        var session2Cancelled = false
        var session2Completed = false

        // Start Session 1 (Preview)
        engine.playHindiVoicePreview(soundEnabled = true)
        val session1UtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        val session1Callbacks = fakeAdapter.registeredCallbacksHistory.last()

        // Start Session 2 (Rehearsal) which invalidates Session 1
        engine.startGuidedRehearsal(
            paragraphs = listOf("पहला वाक्य।", "दूसरा वाक्य।"),
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onError = { session2Errors.add(it) },
            onCancelled = { session2Cancelled = true },
            onComplete = { session2Completed = true }
        )

        val session2Id = engine.getActiveSessionIdForTest()
        val session2FirstUtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        val stopsAfterSession2Start = fakeAdapter.stopCallCount

        // Fire late onStop and onError callbacks from Session 1
        session1Callbacks.onStop(session1UtteranceId, true)
        session1Callbacks.onError(session1UtteranceId, TextToSpeech.ERROR_SYNTHESIS)
        fakeAdapter.callbacks?.onStop(session1UtteranceId, true)
        fakeAdapter.callbacks?.onError(session1UtteranceId, TextToSpeech.ERROR_SYNTHESIS)

        // Verify Session 2 is completely unaffected
        assertEquals(session2Id, engine.getActiveSessionIdForTest())
        assertTrue("Session 2 must not receive errors from Session 1", session2Errors.isEmpty())
        assertFalse("Session 2 must not be cancelled by Session 1 callbacks", session2Cancelled)
        assertFalse(session2Completed)
        assertEquals(
            "Late callbacks from Session 1 must not trigger stop() on Session 2",
            stopsAfterSession2Start,
            fakeAdapter.stopCallCount
        )

        // Now complete Session 2 normally
        fakeAdapter.callbacks?.onDone(session2FirstUtteranceId)
        val session2SecondUtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        fakeAdapter.callbacks?.onDone(session2SecondUtteranceId)

        assertTrue(session2Completed)
        assertTrue(session2Errors.isEmpty())
        engine.shutdown()
    }

    // 5. A late completion callback cannot mark a newer session as completed.
    @Test
    fun lateCompletionCallbackFromOldSession_cannotMarkNewerSessionCompleted() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        var firstPreviewSuccess = false
        var secondPreviewSuccess = false

        // Start Preview 1
        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { firstPreviewSuccess = true }
        )
        val preview1UtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        val preview1Callbacks = fakeAdapter.registeredCallbacksHistory.last()

        // Immediately start Preview 2
        engine.playHindiVoicePreview(
            soundEnabled = true,
            onSuccess = { secondPreviewSuccess = true }
        )
        val preview2UtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        assertNotEquals(preview1UtteranceId, preview2UtteranceId)

        // Fire late onDone for Preview 1 on both the old and current listener
        preview1Callbacks.onDone(preview1UtteranceId)
        fakeAdapter.callbacks?.onDone(preview1UtteranceId)

        assertFalse("Cancelled Preview 1 must never report onSuccess", firstPreviewSuccess)
        assertFalse("Preview 2 must NOT be marked complete by Preview 1's utteranceId", secondPreviewSuccess)
        assertNotNull("Preview 2 must still be active", engine.getActiveSessionIdForTest())

        // Now fire onDone for Preview 2's actual utteranceId
        fakeAdapter.callbacks?.onDone(preview2UtteranceId)
        assertTrue("Preview 2 should complete when its own utteranceId finishes", secondPreviewSuccess)
        assertNull(engine.getActiveSessionIdForTest())
        engine.shutdown()
    }

    // 6. Rapid Preview/Rehearsal switching does not create overlapping utterances.
    @Test
    fun rapidPreviewRehearsalSwitching_doesNotCreateOverlappingUtterances() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        var cancelledCount = 0
        var completedRehearsals = 0
        var completedPreviews = 0

        // Rapidly switch 6 times between Preview and Rehearsal
        repeat(3) {
            engine.playHindiVoicePreview(
                soundEnabled = true,
                onSuccess = { completedPreviews++ },
                onCancelled = { cancelledCount++ }
            )
            engine.startGuidedRehearsal(
                paragraphs = listOf("पहला वाक्य।"),
                soundEnabled = true,
                chimeDelayMs = 0L,
                paragraphPauseMs = 0L,
                onParagraphChange = {},
                onProgressUpdate = {},
                onCancelled = { cancelledCount++ },
                onComplete = { completedRehearsals++ }
            )
        }

        // 5 earlier sessions were superseded by the 6th session
        assertEquals("All 5 superseded sessions must be cancelled cleanly", 5, cancelledCount)
        assertEquals(0, completedPreviews)
        assertEquals(0, completedRehearsals)
        assertEquals(SpeechSessionType.REHEARSAL, engine.getActiveSessionTypeForTest())

        // Fire stale onDone for all 5 older utterances — none should complete the 6th session
        val allSpokenIds = fakeAdapter.spokenUtterances.map { it.first }
        assertEquals(6, allSpokenIds.size)
        assertEquals("All utterance IDs must be unique", 6, allSpokenIds.toSet().size)

        for (staleId in allSpokenIds.dropLast(1)) {
            fakeAdapter.callbacks?.onDone(staleId)
        }
        assertEquals(0, completedRehearsals)
        assertNotNull(engine.getActiveSessionIdForTest())

        // Complete the 6th (active) session's utterance
        fakeAdapter.callbacks?.onDone(allSpokenIds.last())
        assertEquals(1, completedRehearsals)
        assertNull(engine.getActiveSessionIdForTest())
        engine.shutdown()
    }

    // 7. Explicit Stop cancels the active session and updates state correctly.
    @Test
    fun explicitStop_cancelsActiveSessionAndUpdatesStateCorrectly() = runTest {
        val (engine, fakeAdapter) = createOfflineReadyEngine(autoCompleteSpeak = false)

        var isRehearsalPlaying = true
        var isPreviewPlaying = false
        var currentParagraph = -1
        var progress = 0f
        var cancelCalled = false
        var completeCalled = false

        engine.startGuidedRehearsal(
            paragraphs = NeuroscienceConstants.REHEARSAL_PARAGRAPHS,
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = { currentParagraph = it },
            onProgressUpdate = { progress = it },
            onCancelled = {
                cancelCalled = true
                isRehearsalPlaying = false
                currentParagraph = -1
                progress = 0f
            },
            onComplete = { completeCalled = true }
        )

        assertEquals(0, currentParagraph)
        val firstUtteranceId = fakeAdapter.lastSpokenUtteranceId!!
        // Complete first paragraph so rehearsal advances to paragraph 1 with progress > 0f
        fakeAdapter.callbacks?.onDone(firstUtteranceId)
        assertEquals(1, currentParagraph)
        assertTrue(progress > 0f)
        val activeUtteranceId = fakeAdapter.lastSpokenUtteranceId!!

        // Explicitly call stopGuidedRehearsal()
        val stopsBefore = fakeAdapter.stopCallCount
        engine.stopGuidedRehearsal()

        assertTrue("onCancelled should be triggered on explicit stop", cancelCalled)
        assertFalse(completeCalled)
        assertFalse(isRehearsalPlaying)
        assertFalse(isPreviewPlaying)
        assertEquals(-1, currentParagraph)
        assertEquals(0f, progress, 0.001f)
        assertNull(engine.getActiveSessionIdForTest())
        assertTrue(fakeAdapter.stopCallCount > stopsBefore)

        // Late onDone after stop must be ignored
        fakeAdapter.callbacks?.onDone(activeUtteranceId)
        assertFalse(completeCalled)
        engine.shutdown()
    }

    // 8. Timeout and shutdown clean up the active session safely.
    @Test
    fun timeoutAndShutdown_cleanUpActiveSessionSafely() = runTest(testDispatcher) {
        val (engine, fakeAdapter) = createOfflineReadyEngine(
            autoCompleteSpeak = false,
            safetyTimeoutMs = 100L
        )

        val timeoutErrors = mutableListOf<String>()
        engine.playHindiVoicePreview(
            soundEnabled = true,
            onError = { timeoutErrors.add(it) }
        )

        assertNotNull(engine.getActiveSessionIdForTest())

        // Advance virtual time past safetyTimeoutMs (100ms)
        advanceTimeBy(150L)

        assertEquals("Timeout should emit an error callback", 1, timeoutErrors.size)
        assertNull("Active session must be cleared after timeout", engine.getActiveSessionIdForTest())

        // Now start a rehearsal session and verify shutdown() cleans it up safely
        var shutdownCancelled = false
        engine.startGuidedRehearsal(
            paragraphs = listOf("पहला वाक्य।"),
            soundEnabled = true,
            chimeDelayMs = 0L,
            paragraphPauseMs = 0L,
            onParagraphChange = {},
            onProgressUpdate = {},
            onCancelled = { shutdownCancelled = true },
            onComplete = {}
        )
        assertNotNull(engine.getActiveSessionIdForTest())

        engine.shutdown()

        assertTrue("Active session should receive onCancelled during shutdown", shutdownCancelled)
        assertNull("Active session must be null after shutdown", engine.getActiveSessionIdForTest())
        assertEquals(1, fakeAdapter.shutdownCallCount)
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
