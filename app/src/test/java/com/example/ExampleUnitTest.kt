package com.example

import com.example.audio.SoundAndSpeechEngine
import com.example.data.NeuroscienceConstants
import com.example.viewmodel.AppTab
import com.example.viewmodel.NeuroResetViewModel
import com.example.viewmodel.getPhaseInfoForDay
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests verifying Phase 1 Natural Hindi Voice Guide script, voice preference logic,
 * and NeuroReset 21 core protocol state calculations.
 */
class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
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
