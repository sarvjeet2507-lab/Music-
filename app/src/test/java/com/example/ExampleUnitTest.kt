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

    @Test
    fun fullLengthFilter_rejects30SecondPreviewsAndAcceptsFullDurationTracks() {
        val deezerPreview = com.example.data.local.TrackEntity(
            id = "dz_12345",
            title = "Preview Song",
            artist = "Artist",
            album = "Album",
            genre = "Hindi",
            durationMs = 240_000L,
            streamUrl = "https://cdns-preview-d.dzcdn.net/stream/c-123.mp3"
        )
        val itunesPreview = deezerPreview.copy(
            id = "itunes_999",
            streamUrl = "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview/sample.m4a"
        )
        val shortSaavn = deezerPreview.copy(
            id = "saavn_111",
            durationMs = 30_000L,
            streamUrl = "https://aac.saavncdn.com/111/test_320.mp4"
        )
        val spotifyPreview = deezerPreview.copy(
            id = "spotify_abc",
            durationMs = 195_000L,
            streamUrl = "https://p.scdn.co/mp3-preview/abc123"
        )
        val fullDurationDeewana = com.example.data.local.TrackEntity(
            id = "saavn_deewana_full",
            title = "Deewana",
            artist = "Fawad Khan, Shae Gill & Rohail Hyatt",
            album = "Jo Bachay Hain Sang Samait Lo (Soundtrack from the Netflix Series)",
            genre = "Hindi",
            durationMs = 301_000L,
            streamUrl = "https://aac.saavncdn.com/deewana/full_320.mp4"
        )
        val offlineTrack = shortSaavn.copy(
            id = "local_1",
            localFilePath = "/data/user/0/com.example/files/offline_music/local_1.mp3"
        )

        assertFalse(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(deezerPreview))
        assertFalse(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(itunesPreview))
        assertFalse(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(shortSaavn))
        assertFalse(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(spotifyPreview))
        assertTrue(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(fullDurationDeewana))
        assertTrue(com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(offlineTrack))
    }
}
