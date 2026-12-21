package com.example.data.remote

import android.content.Context
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class LyricLanguage(
    val code: String,
    val label: String,
    val nativeName: String,
    val translateCode: String
) {
    ORIGINAL("orig", "Original", "Original", "auto"),
    HINGLISH("hing", "Hinglish", "Hinglish", "hi-Latn"),
    ENGLISH("en", "English", "English", "en"),
    HINDI("hi", "हिन्दी", "हिन्दी (Hindi)", "hi"),
    PUNJABI("pa", "ਪੰਜਾਬੀ", "ਪੰਜਾਬੀ (Punjabi)", "pa"),
    BHOJPURI("bho", "भोजपुरी", "भोजपुरी (Bhojpuri)", "bho"),
    SPANISH("es", "Español", "Español (Spanish)", "es"),
    FRENCH("fr", "Français", "Français (French)", "fr")
}

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class SongLyrics(
    val trackId: String,
    val trackTitle: String,
    val isSynced: Boolean,
    val linesByLanguage: Map<LyricLanguage, List<LyricLine>>,
    val hasRealLyrics: Boolean = true,
    val detectedSourceLang: String? = null
)

object LyricsService {

    private const val WEB_API_BASE = "https://www.jiosaavn.com/api.php"
    private const val LRCLIB_GET = "https://lrclib.net/api/get"
    private const val LRCLIB_SEARCH = "https://lrclib.net/api/search"
    private const val LYRICS_OVH = "https://api.lyrics.ovh/v1"
    private const val TRANSLATE_API = "https://translate.googleapis.com/translate_a/single"

    private const val MAX_MEMORY_LYRICS = 30
    private val lyricsCache: MutableMap<String, SongLyrics> =
        java.util.Collections.synchronizedMap(
            object : java.util.LinkedHashMap<String, SongLyrics>(32, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongLyrics>?): Boolean {
                    return size > MAX_MEMORY_LYRICS
                }
            }
        )
    @Volatile
    private var diskCacheDir: File? = null

    fun init(context: Context) {
        if (diskCacheDir == null) {
            diskCacheDir = File(context.applicationContext.filesDir, "lyrics_cache").apply {
                if (!exists()) mkdirs()
            }
        }
    }

    suspend fun getLyricsForTrack(track: TrackEntity): SongLyrics = withContext(Dispatchers.IO) {
        val cacheKey = track.id
        lyricsCache[cacheKey]?.takeIf { it.hasRealLyrics }?.let { return@withContext it }

        loadFromDisk(cacheKey)?.takeIf { it.hasRealLyrics }?.let { cached ->
            lyricsCache[cacheKey] = cached
            return@withContext cached
        }

        val onlineLyrics = tryFetchOnlineLyrics(track)
        val finalLyrics = if (onlineLyrics != null && onlineLyrics.second.isNotEmpty()) {
            val baseLines = onlineLyrics.second
            val detectedLang = detectLanguageFromText(baseLines.take(6).joinToString(" ") { it.text })
            SongLyrics(
                trackId = track.id,
                trackTitle = track.title,
                isSynced = onlineLyrics.first,
                linesByLanguage = mapOf(LyricLanguage.ORIGINAL to baseLines),
                hasRealLyrics = true,
                detectedSourceLang = detectedLang
            )
        } else {
            generateUnavailableOrInstrumentalLyrics(track)
        }

        if (finalLyrics.hasRealLyrics) {
            lyricsCache[cacheKey] = finalLyrics
            saveToDisk(finalLyrics)
        }
        finalLyrics
    }

    /**
     * Automatically translates the song's original lyrics into [targetLanguage] on demand,
     * preserving exact karaoke timestamps and caching the translated lines in memory and on disk.
     * Avoids poisoning the cache if translation fails offline.
     */
    suspend fun translateLyricsIfNeeded(
        lyrics: SongLyrics,
        targetLanguage: LyricLanguage
    ): SongLyrics = withContext(Dispatchers.IO) {
        if (targetLanguage == LyricLanguage.ORIGINAL) return@withContext lyrics
        val existing = lyrics.linesByLanguage[targetLanguage]
        if (!existing.isNullOrEmpty()) return@withContext lyrics

        val originalLines = lyrics.linesByLanguage[LyricLanguage.ORIGINAL].orEmpty()
        if (originalLines.isEmpty()) return@withContext lyrics
        if (!lyrics.hasRealLyrics) return@withContext lyrics

        val translatedLines = translateLines(originalLines, targetLanguage)
        val anyChanged = translatedLines.indices.any { i ->
            translatedLines[i].text.trim() != originalLines[i].text.trim()
        }
        val sourceAlreadyMatches = lyrics.detectedSourceLang == targetLanguage.translateCode
        if (!anyChanged && !sourceAlreadyMatches) {
            // Transient network/translation failure — return original temporarily without caching
            return@withContext lyrics
        }

        val updatedMap = lyrics.linesByLanguage.toMutableMap().apply {
            put(targetLanguage, translatedLines)
        }
        val updated = lyrics.copy(linesByLanguage = updatedMap)
        lyricsCache[lyrics.trackId] = updated
        if (updated.hasRealLyrics) {
            saveToDisk(updated)
        }
        updated
    }

    private fun tryFetchOnlineLyrics(track: TrackEntity): Pair<Boolean, List<LyricLine>>? {
        // 1. Try JioSaavn official lyrics if track ID is from JioSaavn
        if (track.id.startsWith("saavn_")) {
            val saavnId = track.id.removePrefix("saavn_")
            fetchJioSaavnLyricsById(saavnId, track.durationMs)?.let { return it }
        }

        val cleanTitle = cleanSongTitle(track.title)
        val rawArtist = cleanArtistName(track.artist)
        val cleanArtist = if (rawArtist.equals("Unknown Artist", ignoreCase = true) ||
            rawArtist.equals("Local Device", ignoreCase = true) ||
            rawArtist.equals("Offline Import", ignoreCase = true)
        ) "" else rawArtist
        if (cleanTitle.isBlank()) return null

        val isOttTrack = track.album.contains("Netflix", ignoreCase = true) ||
            track.album.contains("Prime", ignoreCase = true) ||
            track.album.contains("Disney", ignoreCase = true) ||
            track.album.contains("HBO", ignoreCase = true) ||
            track.album.contains("Apple TV", ignoreCase = true) ||
            track.album.contains("SonyLIV", ignoreCase = true) ||
            track.album.contains("Zee5", ignoreCase = true) ||
            track.album.contains("Soundtrack", ignoreCase = true) ||
            track.genre.contains("Soundtrack", ignoreCase = true) ||
            track.title.contains("Theme", ignoreCase = true) ||
            track.title.contains("Soundtrack", ignoreCase = true)

        // 2. Try LRCLIB exact match (synced LRC preferred)
        if (cleanArtist.isNotEmpty()) {
            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")
            val durSec = (track.durationMs / 1000L).coerceAtLeast(30L)
            val lrclibGetUrl = "$LRCLIB_GET?track_name=$encodedTitle&artist_name=$encodedArtist&duration=$durSec"
            val getBody = httpGet(lrclibGetUrl)
            if (getBody != null) {
                parseLrclibObject(getBody, track.durationMs)?.let { return it }
            }
        }

        // 3. Try LRCLIB search (track_name + artist_name)
        if (cleanArtist.isNotEmpty()) {
            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")
            val searchUrl = "$LRCLIB_SEARCH?track_name=$encodedTitle&artist_name=$encodedArtist"
            parseLrclibSearchArray(httpGet(searchUrl), cleanTitle, cleanArtist, track.durationMs)?.let {
                return it
            }
        }

        // 4. Try OTT-specific and broad query searches on LRCLIB
        val ottKeywords = listOf("Netflix", "Prime Video", "Soundtrack", "Theme", "Original Series", "Web Series")
        for (keyword in ottKeywords) {
            val queryWithOtt = "$cleanTitle $keyword"
            val encodedOttQ = URLEncoder.encode(queryWithOtt, "UTF-8")
            parseLrclibSearchArray(httpGet("$LRCLIB_SEARCH?q=$encodedOttQ"), cleanTitle, cleanArtist, track.durationMs)?.let {
                return it
            }
        }

        val combinedQuery = listOf(cleanTitle, cleanArtist).filter { it.isNotEmpty() }.joinToString(" ")
        if (combinedQuery.isNotEmpty()) {
            val encodedQ = URLEncoder.encode(combinedQuery, "UTF-8")
            parseLrclibSearchArray(httpGet("$LRCLIB_SEARCH?q=$encodedQ"), cleanTitle, cleanArtist, track.durationMs)?.let {
                return it
            }
        }

        // 5. Try LRCLIB title-only fallback (handles movie credits & missing/local artist metadata)
        val encodedTitleOnly = URLEncoder.encode(cleanTitle, "UTF-8")
        parseLrclibSearchArray(httpGet("$LRCLIB_SEARCH?q=$encodedTitleOnly"), cleanTitle, cleanArtist, track.durationMs)?.let {
            return it
        }

        // 6. Try searching JioSaavn for non-saavn tracks (local MP3, OTT tracks, iTunes, Deezer, playlists)
        if (!track.id.startsWith("saavn_")) {
            searchJioSaavnLyrics(cleanTitle, cleanArtist, track.durationMs)?.let { return it }
            if (isOttTrack) {
                searchJioSaavnLyrics("$cleanTitle soundtrack", cleanArtist, track.durationMs)?.let { return it }
            }
        }

        // 7. Try lyrics.ovh fallback
        if (cleanArtist.isNotEmpty()) {
            val ovhArtist = URLEncoder.encode(cleanArtist, "UTF-8").replace("+", "%20")
            val ovhTitle = URLEncoder.encode(cleanTitle, "UTF-8").replace("+", "%20")
            val ovhBody = httpGet("$LYRICS_OVH/$ovhArtist/$ovhTitle")
            if (ovhBody != null) {
                runCatching {
                    val raw = JSONObject(ovhBody).optString("lyrics", "").trim()
                    if (raw.isNotEmpty() && !raw.equals("null", ignoreCase = true)) {
                        val parsed = parseHtmlOrPlainLyrics(raw, track.durationMs)
                        if (parsed.isNotEmpty()) {
                            return Pair(false, parsed)
                        }
                    }
                }
            }
        }

        return null
    }

    private fun fetchJioSaavnLyricsById(saavnId: String, durationMs: Long): Pair<Boolean, List<LyricLine>>? {
        if (saavnId.isBlank()) return null
        val url = "$WEB_API_BASE?__call=lyrics.getLyrics&lyrics_id=$saavnId&ctx=web6dot0&_format=json"
        val body = httpGet(url) ?: return null
        return runCatching {
            val root = JSONObject(body)
            val rawLyrics = root.optString("lyrics", "").trim()
            if (rawLyrics.isNotEmpty() && !rawLyrics.equals("null", ignoreCase = true)) {
                val parsed = parseHtmlOrPlainLyrics(rawLyrics, durationMs)
                if (parsed.isNotEmpty()) return@runCatching Pair(false, parsed)
            }
            null
        }.getOrNull()
    }

    private fun searchJioSaavnLyrics(
        cleanTitle: String,
        cleanArtist: String,
        durationMs: Long
    ): Pair<Boolean, List<LyricLine>>? {
        val query = listOf(cleanTitle, cleanArtist).filter { it.isNotEmpty() }.joinToString(" ")
        if (query.isBlank()) return null
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoint = "$WEB_API_BASE?__call=search.getResults&p=1&q=$encoded&_format=json&_marker=0&ctx=web6dot0&n=6"
        val body = httpGet(endpoint) ?: return null
        return runCatching {
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: return@runCatching null
            for (i in 0 until minOf(results.length(), 5)) {
                val item = results.optJSONObject(i) ?: continue
                val id = item.optString("id", "")
                val hasLyrics = item.optString("has_lyrics", "false").equals("true", ignoreCase = true) ||
                    item.optJSONObject("more_info")?.optString("has_lyrics", "false").equals("true", ignoreCase = true)
                val itemTitle = item.optString("song", item.optString("title", ""))
                val titleMatches = itemTitle.contains(cleanTitle, ignoreCase = true) ||
                    cleanTitle.contains(itemTitle, ignoreCase = true)
                if (id.isNotBlank() && hasLyrics && (titleMatches || i == 0)) {
                    fetchJioSaavnLyricsById(id, durationMs)?.let { return@runCatching it }
                }
            }
            null
        }.getOrNull()
    }

    private fun parseLrclibObject(body: String, durationMs: Long): Pair<Boolean, List<LyricLine>>? {
        return runCatching {
            val root = JSONObject(body)
            if (root.optBoolean("instrumental", false)) return@runCatching null
            val syncedLrc = root.optString("syncedLyrics", "").trim()
            if (syncedLrc.isNotEmpty() && syncedLrc != "null") {
                val lines = parseLrcString(syncedLrc)
                if (lines.isNotEmpty()) return@runCatching Pair(true, lines)
            }
            val plain = root.optString("plainLyrics", "").trim()
            if (plain.isNotEmpty() && plain != "null") {
                val lines = parseHtmlOrPlainLyrics(plain, durationMs)
                if (lines.isNotEmpty()) return@runCatching Pair(false, lines)
            }
            null
        }.getOrNull()
    }

    private fun parseLrclibSearchArray(
        body: String?,
        cleanTitle: String,
        cleanArtist: String,
        durationMs: Long
    ): Pair<Boolean, List<LyricLine>>? {
        if (body.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(body)
            if (arr.length() == 0) return@runCatching null

            var bestMatch: Pair<Int, Pair<Boolean, List<LyricLine>>>? = null
            for (i in 0 until minOf(arr.length(), 15)) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optBoolean("instrumental", false)) continue

                val itemTitle = obj.optString("trackName", obj.optString("name", ""))
                val itemArtist = obj.optString("artistName", "")
                val syncedLrc = obj.optString("syncedLyrics", "").trim()
                val plainLyrics = obj.optString("plainLyrics", "").trim()

                val hasSynced = syncedLrc.isNotEmpty() && syncedLrc != "null"
                val hasPlain = plainLyrics.isNotEmpty() && plainLyrics != "null"
                if (!hasSynced && !hasPlain) continue

                var score = 0
                if (hasSynced) score += 50
                if (itemTitle.equals(cleanTitle, ignoreCase = true)) score += 35
                else if (itemTitle.contains(cleanTitle, ignoreCase = true) || cleanTitle.contains(itemTitle, ignoreCase = true)) score += 20
                if (cleanArtist.isNotEmpty() && itemArtist.contains(cleanArtist, ignoreCase = true)) score += 25

                val parsed = if (hasSynced) {
                    val lines = parseLrcString(syncedLrc)
                    if (lines.isNotEmpty()) Pair(true, lines) else null
                } else {
                    val lines = parseHtmlOrPlainLyrics(plainLyrics, durationMs)
                    if (lines.isNotEmpty()) Pair(false, lines) else null
                }

                if (parsed != null && (bestMatch == null || score > bestMatch.first)) {
                    bestMatch = Pair(score, parsed)
                }
            }
            bestMatch?.second
        }.getOrNull()
    }

    private fun parseLrcString(lrc: String): List<LyricLine> {
        val regex = Regex("\\[(\\d{2}):(\\d{2})(?:\\.(\\d{2,3}))?\\](.*)")
        val result = mutableListOf<LyricLine>()
        lrc.lines().forEach { line ->
            val match = regex.find(line.trim())
            if (match != null) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val millisRaw = match.groupValues[3].ifEmpty { "0" }
                val ms = if (millisRaw.length == 2) millisRaw.toLong() * 10L else millisRaw.toLongOrNull() ?: 0L
                val totalMs = min * 60_000L + sec * 1_000L + ms
                val text = match.groupValues[4].trim()
                if (text.isNotEmpty() && !text.startsWith("[") && !text.startsWith("ar:") && !text.startsWith("ti:")) {
                    result.add(LyricLine(totalMs, text))
                }
            }
        }
        return result
    }

    private fun parseHtmlOrPlainLyrics(raw: String, durationMs: Long): List<LyricLine> {
        val clean = raw.replace("<br>", "\n")
            .replace("<br/>", "\n")
            .replace("<br />", "\n")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
        val lines = clean.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val effectiveDur = durationMs.coerceAtLeast(lines.size * 4_500L)
        val stepMs = (effectiveDur / (lines.size + 1)).coerceIn(2_500L, 7_500L)
        return lines.mapIndexed { idx, lineText ->
            LyricLine(timeMs = (idx + 1) * stepMs, text = lineText)
        }
    }

    private fun translateLines(
        baseLines: List<LyricLine>,
        targetLanguage: LyricLanguage
    ): List<LyricLine> {
        if (baseLines.isEmpty()) return emptyList()

        val result = ArrayList<LyricLine>(baseLines.size)
        val batchSize = 30
        var offset = 0
        while (offset < baseLines.size) {
            val end = minOf(offset + batchSize, baseLines.size)
            val chunk = baseLines.subList(offset, end)
            val translatedTexts = translateBatch(chunk.map { it.text }, targetLanguage)
            for (i in chunk.indices) {
                val translated = translatedTexts.getOrNull(i)?.takeIf { it.isNotBlank() } ?: chunk[i].text
                result.add(chunk[i].copy(text = translated))
            }
            offset = end
        }
        return result
    }

    private fun translateBatch(
        texts: List<String>,
        targetLanguage: LyricLanguage
    ): List<String> {
        if (texts.isEmpty()) return emptyList()

        // Special handling for Hinglish (Romanized Hindi / Sing Along)
        if (targetLanguage == LyricLanguage.HINGLISH) {
            val hasNonLatin = texts.any { line -> line.any { ch -> ch.code > 0x024F } }
            return if (hasNonLatin) {
                // Romanize original script cleanly using Google Translate dt=rm
                val joined = texts.joinToString("\n")
                val romanized = requestRomanization(joined)
                if (romanized != null) {
                    val split = romanized.lines()
                    if (split.size == texts.size) split
                    else texts.map { requestRomanization(it) ?: it }
                } else {
                    texts
                }
            } else {
                // Check if source is English vs already Romanized Hindi/Punjabi
                val sample = texts.take(3).joinToString("\n")
                val probe = requestTranslateRaw(sample, sourceLang = "auto", targetLang = "en")
                val detected = probe?.second
                if (detected == "en") {
                    // Translate English lyrics into Hindi then romanize into Hinglish
                    val joined = texts.joinToString("\n")
                    val hindiRomanized = requestHindiRomanizedFromEnglish(joined)
                    if (hindiRomanized != null && hindiRomanized.lines().size == texts.size) {
                        hindiRomanized.lines()
                    } else {
                        texts.map { requestHindiRomanizedFromEnglish(it) ?: it }
                    }
                } else {
                    // Already Romanized Hindi/Punjabi/Bhojpuri in Latin script!
                    texts
                }
            }
        }

        val targetCode = targetLanguage.translateCode
        val joined = texts.joinToString("\n")
        val direct = requestTranslateRaw(joined, sourceLang = "auto", targetLang = targetCode)

        if (direct != null) {
            val translatedText = direct.first
            val detectedSource = direct.second

            // When target expects an Indic script (Hindi/Bhojpuri Devanagari or Punjabi Gurmukhi)
            // and input was Romanized Latin, Google Translate with sl=auto often echoes Latin unchanged.
            // Pivot through English -> target language so every song renders in real target script!
            if (needsIndicPivot(targetLanguage, translatedText, joined)) {
                val viaEn = requestTranslateRaw(joined, sourceLang = "auto", targetLang = "en")?.first
                if (!viaEn.isNullOrBlank()) {
                    val enToTarget = requestTranslateRaw(viaEn, sourceLang = "en", targetLang = targetCode)?.first
                    if (!enToTarget.isNullOrBlank()) {
                        val split = enToTarget.lines()
                        if (split.size == texts.size) return split
                    }
                }
                // Line-by-line pivot fallback if line counts differed
                return texts.map { line ->
                    val enLine = requestTranslateRaw(line, sourceLang = "auto", targetLang = "en")?.first ?: line
                    requestTranslateRaw(enLine, sourceLang = "en", targetLang = targetCode)?.first ?: line
                }
            }

            // If detected source == target and text already in target script, keep it cleanly
            if (detectedSource == targetCode && translatedText.lines().size == texts.size) {
                return translatedText.lines()
            }

            val split = translatedText.lines()
            if (split.size == texts.size) {
                return split
            }
        }

        // Line-by-line fallback if batch newline count didn't match 1-to-1
        return texts.map { line ->
            val single = requestTranslateRaw(line, sourceLang = "auto", targetLang = targetCode)?.first
            if (!single.isNullOrBlank()) {
                if (needsIndicPivot(targetLanguage, single, line)) {
                    val enLine = requestTranslateRaw(line, sourceLang = "auto", targetLang = "en")?.first ?: line
                    requestTranslateRaw(enLine, sourceLang = "en", targetLang = targetCode)?.first ?: single
                } else {
                    single
                }
            } else {
                line
            }
        }
    }

    private fun needsIndicPivot(
        targetLanguage: LyricLanguage,
        translatedText: String,
        originalText: String
    ): Boolean {
        if (!isMostlyLatin(originalText)) return false
        return when (targetLanguage) {
            LyricLanguage.HINDI, LyricLanguage.BHOJPURI -> !containsDevanagari(translatedText)
            LyricLanguage.PUNJABI -> !containsGurmukhi(translatedText)
            else -> false
        }
    }

    /**
     * Calls Google Translate GTX endpoint and returns Pair(translatedText, detectedSourceLang).
     */
    private fun requestTranslateRaw(
        text: String,
        sourceLang: String,
        targetLang: String
    ): Pair<String, String?>? {
        if (text.isBlank()) return Pair(text, null)
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val endpoint = "$TRANSLATE_API?client=gtx&sl=$sourceLang&tl=$targetLang&dt=t&q=$encoded"
            val body = httpGet(endpoint) ?: return@runCatching null
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0) ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                if (!seg.isNull(0)) {
                    sb.append(seg.optString(0, ""))
                }
            }
            val detected = if (!root.isNull(2)) root.optString(2, "").takeIf { it.isNotBlank() } else null
            val out = sb.toString().trimEnd('\n')
            if (out.isBlank()) null else Pair(out, detected)
        }.getOrNull()
    }

    private fun requestRomanization(text: String): String? {
        if (text.isBlank()) return text
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val endpoint = "$TRANSLATE_API?client=gtx&sl=auto&tl=en&dt=rm&q=$encoded"
            val body = httpGet(endpoint) ?: return@runCatching null
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0) ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                val rm = if (seg.length() > 3 && !seg.isNull(3)) seg.optString(3, "")
                else if (seg.length() > 2 && !seg.isNull(2)) seg.optString(2, "")
                else ""
                if (rm.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(rm.trim())
                }
            }
            sb.toString().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun requestHindiRomanizedFromEnglish(text: String): String? {
        if (text.isBlank()) return text
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val endpoint = "$TRANSLATE_API?client=gtx&sl=en&tl=hi&dt=t&dt=rm&q=$encoded"
            val body = httpGet(endpoint) ?: return@runCatching null
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0) ?: return@runCatching null
            val rmList = mutableListOf<String>()
            val hiList = mutableListOf<String>()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                if (!seg.isNull(0)) {
                    hiList.add(seg.optString(0, ""))
                } else {
                    val rm = if (seg.length() > 2 && !seg.isNull(2)) seg.optString(2, "") else ""
                    if (rm.isNotBlank()) rmList.add(rm.trim())
                }
            }
            if (rmList.isNotEmpty()) return@runCatching rmList.joinToString("\n")
            val hiText = hiList.joinToString("")
            if (hiText.isNotBlank()) requestRomanization(hiText) else null
        }.getOrNull()
    }

    private fun generateUnavailableOrInstrumentalLyrics(track: TrackEntity): SongLyrics {
        val dur = track.durationMs.coerceAtLeast(60_000L)
        val isInstrumentalMix = track.title.contains("Mix", ignoreCase = true) ||
            track.artist.contains("SoundHelix", ignoreCase = true)
        val lines = if (isInstrumentalMix) {
            listOf(
                LyricLine(0L, "♪ ${track.title} — Instrumental Mix ♪"),
                LyricLine(dur / 3, "♪ ${track.artist} • ${track.album} ♪"),
                LyricLine((dur * 2) / 3, "♪ Enjoy pure studio audio playback ♪")
            )
        } else {
            listOf(
                LyricLine(0L, "Lyrics unavailable offline for \"${track.title}\""),
                LyricLine(3_500L, "Artist: ${track.artist}"),
                LyricLine(7_000L, "Connect to internet to load original & translated lyrics")
            )
        }
        return SongLyrics(
            trackId = track.id,
            trackTitle = track.title,
            isSynced = false,
            linesByLanguage = mapOf(LyricLanguage.ORIGINAL to lines),
            hasRealLyrics = false
        )
    }

    private fun detectLanguageFromText(sample: String): String {
        return when {
            sample.any { it in '\u0900'..'\u097F' } -> "hi"
            sample.any { it in '\u0A00'..'\u0A7F' } -> "pa"
            sample.any { it in '\u0980'..'\u09FF' } -> "bn"
            sample.any { it in '\u0B80'..'\u0BFF' } -> "ta"
            sample.any { it in '\u0C00'..'\u0C7F' } -> "te"
            sample.any { it in '\u0C80'..'\u0CFF' } -> "kn"
            sample.any { it in '\u0D00'..'\u0D7F' } -> "ml"
            sample.any { it in '\u0A80'..'\u0AFF' } -> "gu"
            sample.any { it in '\u0600'..'\u06FF' } -> "ur"
            isMostlyLatin(sample) -> "en"
            else -> "auto"
        }
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { it in '\u0900'..'\u097F' }
    }

    private fun containsGurmukhi(text: String): Boolean {
        return text.any { it in '\u0A00'..'\u0A7F' }
    }

    private fun isMostlyLatin(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val latinCount = letters.count { it in 'a'..'z' || it in 'A'..'Z' }
        return latinCount >= letters.length * 0.7f
    }

    private fun cleanSongTitle(title: String): String {
        return title
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*\\]"), " ")
            .replace(Regex("\\|.*"), " ")
            .replace(Regex("(?i)\\b(feat\\.|ft\\.|official audio|official video|lyrical|slowed|reverb|lo-fi|lofi|full mix)\\b.*"), " ")
            .replace(Regex("\\s+-\\s+.*"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun cleanArtistName(artist: String): String {
        return artist
            .split(",", "&", "feat.", "ft.", "x", "|")
            .firstOrNull()
            ?.trim()
            .orEmpty()
    }

    private fun saveToDisk(songLyrics: SongLyrics) {
        val dir = diskCacheDir ?: return
        runCatching {
            val file = File(dir, "${songLyrics.trackId.hashCode()}.json")
            val root = JSONObject().apply {
                put("trackId", songLyrics.trackId)
                put("trackTitle", songLyrics.trackTitle)
                put("isSynced", songLyrics.isSynced)
                put("hasRealLyrics", songLyrics.hasRealLyrics)
                put("detectedSourceLang", songLyrics.detectedSourceLang ?: "")
                val langsObj = JSONObject()
                songLyrics.linesByLanguage.forEach { (lang, lines) ->
                    val arr = JSONArray()
                    lines.forEach { line ->
                        arr.put(JSONObject().apply {
                            put("t", line.timeMs)
                            put("s", line.text)
                        })
                    }
                    langsObj.put(lang.code, arr)
                }
                put("langs", langsObj)
            }
            file.writeText(root.toString())
        }
    }

    private fun loadFromDisk(trackId: String): SongLyrics? {
        val dir = diskCacheDir ?: return null
        return runCatching {
            val file = File(dir, "${trackId.hashCode()}.json")
            if (!file.exists()) return@runCatching null
            val root = JSONObject(file.readText())
            if (root.optString("trackId") != trackId) return@runCatching null
            val langsObj = root.optJSONObject("langs") ?: return@runCatching null
            val map = mutableMapOf<LyricLanguage, List<LyricLine>>()
            LyricLanguage.entries.forEach { lang ->
                val arr = langsObj.optJSONArray(lang.code)
                if (arr != null && arr.length() > 0) {
                    val list = ArrayList<LyricLine>(arr.length())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        list.add(LyricLine(o.optLong("t", 0L), o.optString("s", "")))
                    }
                    if (list.isNotEmpty()) map[lang] = list
                }
            }
            if (map.isEmpty()) return@runCatching null
            SongLyrics(
                trackId = trackId,
                trackTitle = root.optString("trackTitle", ""),
                isSynced = root.optBoolean("isSynced", false),
                linesByLanguage = map,
                hasRealLyrics = root.optBoolean("hasRealLyrics", true),
                detectedSourceLang = root.optString("detectedSourceLang", "").takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }

    private fun httpGet(endpoint: String): String? {
        var conn: HttpURLConnection? = null
        return runCatching {
            val url = URL(endpoint)
            val activeConn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
            }
            conn = activeConn
            if (activeConn.responseCode in 200..299) {
                activeConn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        }.getOrNull().also {
            runCatching { conn?.disconnect() }
        }
    }
}
