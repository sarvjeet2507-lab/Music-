package com.example

import com.example.data.remote.SearchQueryCorrector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun spellingCorrection_fixesHindiPunjabiBhojpuriAndArtistTypos() {
        val result1 = SearchQueryCorrector.analyze("arijt singh panjabi tranding sng")
        assertTrue(result1.hasCorrection)
        assertTrue(result1.hasSpellingFix)
        assertEquals("Arijit singh Punjabi trending songs", result1.corrected)

        val result2 = SearchQueryCorrector.analyze("khesri lal bhojpri romntic")
        assertTrue(result2.hasCorrection)
        assertEquals("Khesari lal Bhojpuri romantic", result2.corrected)
    }

    @Test
    fun grammarCorrection_fixesAllSongAndListenPhrasing() {
        val result = SearchQueryCorrector.analyze("i want listen all song arijit")
        assertTrue(result.hasCorrection)
        assertTrue(result.hasGrammarFix)
        assertTrue(result.corrected.contains("I want to listen to"))
        assertTrue(result.corrected.contains("all songs"))
    }

    @Test
    fun cleanQuery_reportsNoCorrection() {
        val result = SearchQueryCorrector.analyze("Arijit Singh")
        assertFalse(result.hasCorrection)
    }
}
