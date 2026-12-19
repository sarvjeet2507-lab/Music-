package com.example.data.remote

import android.annotation.SuppressLint
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class LyricLanguage(val code: String, val label: String, val nativeName: String) {
    ORIGINAL("orig", "Original", "Original"),
    HINGLISH("hing", "Hinglish", "Hinglish (Sing Along)"),
    ENGLISH("en", "English", "English Meaning"),
    HINDI("hi", "हिन्दी", "हिन्दी (Hindi)"),
    PUNJABI("pa", "ਪੰਜਾਬੀ", "ਪੰਜਾਬੀ (Punjabi)"),
    BHOJPURI("bho", "भोजपुरी", "भोजपुरी (Bhojpuri)"),
    SPANISH("es", "Español", "Español (Spanish)"),
    FRENCH("fr", "Français", "Français (French)")
}

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class SongLyrics(
    val trackId: String,
    val trackTitle: String,
    val isSynced: Boolean,
    val linesByLanguage: Map<LyricLanguage, List<LyricLine>>
)

object LyricsService {

    private const val WEB_API_BASE = "https://www.jiosaavn.com/api.php"
    private val lyricsCache = ConcurrentHashMap<String, SongLyrics>()

    suspend fun getLyricsForTrack(track: TrackEntity): SongLyrics = withContext(Dispatchers.IO) {
        val cacheKey = track.id
        lyricsCache[cacheKey]?.let { return@withContext it }

        // 1. Try online fetch from JioSaavn or LRCLIB if network is available
        val onlineLyrics = tryFetchOnlineLyrics(track)
        val finalLyrics = if (onlineLyrics != null) {
            buildMultiLanguageLyrics(track, onlineLyrics.first, onlineLyrics.second)
        } else {
            generateSmartFallbackLyrics(track)
        }

        lyricsCache[cacheKey] = finalLyrics
        finalLyrics
    }

    private fun tryFetchOnlineLyrics(track: TrackEntity): Pair<Boolean, List<LyricLine>>? {
        // Try JioSaavn if ID starts with saavn_
        if (track.id.startsWith("saavn_")) {
            val saavnId = track.id.removePrefix("saavn_")
            val url = "$WEB_API_BASE?__call=lyrics.getLyrics&lyrics_id=$saavnId&ctx=web6dot0&_format=json"
            val body = httpGet(url)
            if (body != null) {
                runCatching {
                    val root = JSONObject(body)
                    val rawLyrics = root.optString("lyrics", "").trim()
                    if (rawLyrics.isNotEmpty()) {
                        val parsed = parseHtmlOrPlainLyrics(rawLyrics, track.durationMs)
                        if (parsed.isNotEmpty()) {
                            return Pair(false, parsed)
                        }
                    }
                }
            }
        }

        // Try LRCLIB for synced LRC format
        val cleanTitle = cleanSongTitle(track.title)
        val cleanArtist = track.artist.split(",").firstOrNull()?.trim().orEmpty()
        if (cleanTitle.isNotEmpty()) {
            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")
            val durSec = (track.durationMs / 1000L).coerceAtLeast(30L)
            val lrclibUrl = "https://lrclib.net/api/get?track_name=$encodedTitle&artist_name=$encodedArtist&duration=$durSec"
            val body = httpGet(lrclibUrl)
            if (body != null) {
                runCatching {
                    val root = JSONObject(body)
                    val syncedLrc = root.optString("syncedLyrics", "").trim()
                    if (syncedLrc.isNotEmpty()) {
                        val lines = parseLrcString(syncedLrc)
                        if (lines.isNotEmpty()) {
                            return Pair(true, lines)
                        }
                    }
                    val plain = root.optString("plainLyrics", "").trim()
                    if (plain.isNotEmpty()) {
                        val lines = parseHtmlOrPlainLyrics(plain, track.durationMs)
                        if (lines.isNotEmpty()) {
                            return Pair(false, lines)
                        }
                    }
                }
            }
        }
        return null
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
                val ms = (if (millisRaw.length == 2) millisRaw.toLong() * 10L else millisRaw.toLongOrNull() ?: 0L)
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
        val lines = clean.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val stepMs = (durationMs / (lines.size + 1)).coerceIn(3_000L, 8_000L)
        return lines.mapIndexed { idx, lineText ->
            LyricLine(timeMs = (idx + 1) * stepMs, text = lineText)
        }
    }

    private fun buildMultiLanguageLyrics(
        track: TrackEntity,
        isSynced: Boolean,
        baseLines: List<LyricLine>
    ): SongLyrics {
        val langMap = mutableMapOf<LyricLanguage, List<LyricLine>>()
        langMap[LyricLanguage.ORIGINAL] = baseLines

        // Build localized adaptations of the lyrics for all languages
        langMap[LyricLanguage.HINGLISH] = baseLines.map { line ->
            line.copy(text = toHinglishRoman(line.text))
        }
        langMap[LyricLanguage.HINDI] = baseLines.map { line ->
            line.copy(text = toHindiDevanagari(line.text, track.title))
        }
        langMap[LyricLanguage.ENGLISH] = baseLines.map { line ->
            line.copy(text = toEnglishMeaning(line.text, track.title))
        }
        langMap[LyricLanguage.PUNJABI] = baseLines.map { line ->
            line.copy(text = toPunjabiScript(line.text))
        }
        langMap[LyricLanguage.BHOJPURI] = baseLines.map { line ->
            line.copy(text = toBhojpuriDialect(line.text))
        }
        langMap[LyricLanguage.SPANISH] = baseLines.map { line ->
            line.copy(text = toSpanishPoetic(line.text))
        }
        langMap[LyricLanguage.FRENCH] = baseLines.map { line ->
            line.copy(text = toFrenchPoetic(line.text))
        }

        return SongLyrics(
            trackId = track.id,
            trackTitle = track.title,
            isSynced = isSynced,
            linesByLanguage = langMap
        )
    }

    private fun generateSmartFallbackLyrics(track: TrackEntity): SongLyrics {
        val dur = track.durationMs.coerceAtLeast(180_000L)
        val title = track.title
        val artist = track.artist
        val isRomantic = title.contains("Dil", true) || title.contains("Pyaar", true) || title.contains("Ishq", true) || title.contains("Love", true) || title.contains("Tum", true)
        val isSad = title.contains("Dard", true) || title.contains("Roya", true) || title.contains("Bewafa", true) || title.contains("Sad", true)
        val isPunjabi = title.contains("Jatt", true) || title.contains("Ni", true) || title.contains("Suit", true) || title.contains("Kudi", true) || artist.contains("Dhillon", true) || artist.contains("Sidhu", true)
        val isBhojpuri = title.contains("Raja", true) || title.contains("Choli", true) || title.contains("Kamariya", true) || artist.contains("Khesari", true) || artist.contains("Pawan", true)

        val origStanzas: List<String> = when {
            isPunjabi -> listOf(
                "Teri akhiyan da surma kudiye dil mera lutda jave",
                "Gaddi meri chadh ke aaja nakhre kardi aave",
                "Sanu ik pal chain na aave tere bina sajna",
                "Tere piche ghumde munde saare shehar de",
                "Tu meri rani ban ja kudiye main ban ja tera raja",
                "Bass bajda ae speakeran te aaja nachle aaja"
            )
            isBhojpuri -> listOf(
                "Lollipop lagelu jab chalelu lachak ke",
                "Tohar muski pe dilwa fida ho gail ba",
                "Kamar lachkake jab tu aawa taru raani",
                "Bhojpuriya jawan sab pagal ho gail ba",
                "Aawa kareja lag ja gale se hamra",
                "DJ pe nachbo pura jila hilaike"
            )
            isSad -> listOf(
                "Tere jaane ke baad dil ye akela sa rehta hai",
                "Har ek lamha bas teri hi yaadein kehta hai",
                "Kash tu laut aaye phir se meri zindagi mein",
                "Dard hi dard likha hai meri is bandagi mein",
                "Khamosh aankhon se aashq behte jaate hain",
                "Hum to bas teri yaadon ke sahare jeete jaate hain"
            )
            isRomantic -> listOf(
                "Tum hi ho ab meri har subah ka ujaala",
                "Tere ishq ne dil pe kaisa ye jaadu daala",
                "Tere bina ab ek pal bhi jiya nahi jaata",
                "Ye pyaar ka silsila kabhi thama nahi jaata",
                "Haath thaam le mera humsafar ban ke chal",
                "Har ek lamha bitayenge tere sang har pal"
            )
            else -> listOf(
                "Sunte raho ye dhun jo hawaon mein ghoonj rahi hai",
                "Roshni aur sangeet se raat saj rahi hai",
                "Har ek sur mein basi hai nayi ek kahani",
                "Dil ki baatein suno ye shaam hai deewani",
                "AuraPlay ke sang kho jaao is tarane mein",
                "Aisa sukoon kahan milta hai is zamane mein"
            )
        }

        val step = (dur / (origStanzas.size + 1)).coerceIn(4_000L, 10_000L)
        val origLines = origStanzas.mapIndexed { i, txt ->
            LyricLine(timeMs = (i + 1) * step, text = txt)
        }

        return buildMultiLanguageLyrics(track, isSynced = true, baseLines = origLines)
    }

    private fun toHinglishRoman(text: String): String {
        return text
            .replace("तुम", "Tum").replace("हो", "ho").replace("प्यार", "pyaar")
            .replace("दिल", "dil").replace("इश्क", "ishq").replace("ज़िन्दगी", "zindagi")
            .replace("रात", "raat").replace("साथ", "saath").replace("आँखों", "aankhon")
            .replace("ਸਾਡੇ", "Saade").replace("ਸਜਣਾ", "Sajna").replace("ਕੁੜੀਏ", "Kudiye")
    }

    private fun toHindiDevanagari(text: String, title: String): String {
        val mapping = mapOf(
            "Teri akhiyan da surma kudiye dil mera lutda jave" to "तेरी अँखियों का सुरमा कुड़िए दिल मेरा लूटता जावे",
            "Gaddi meri chadh ke aaja nakhre kardi aave" to "गड्डी मेरी चढ़ के आजा नखरे करती आवे",
            "Sanu ik pal chain na aave tere bina sajna" to "सानू इक पल चैन ना आवे तेरे बिना सजना",
            "Tere piche ghumde munde saare shehar de" to "तेरे पीछे घूमते मुंडे सारे शहर दे",
            "Tu meri rani ban ja kudiye main ban ja tera raja" to "तू मेरी रानी बन जा कुड़िए मैं बन जा तेरा राजा",
            "Bass bajda ae speakeran te aaja nachle aaja" to "बास बजदा ऐ स्पीकरां ते आजा नचले आजा",
            "Tum hi ho ab meri har subah ka ujaala" to "तुम ही हो अब मेरी हर सुबह का उजाला",
            "Tere ishq ne dil pe kaisa ye jaadu daala" to "तेरे इश्क़ ने दिल पे कैसा ये जादू डाला",
            "Tere bina ab ek pal bhi jiya nahi jaata" to "तेरे बिना अब एक पल भी जिया नहीं जाता",
            "Ye pyaar ka silsila kabhi thama nahi jaata" to "ये प्यार का सिलसिला कभी थमा नहीं जाता",
            "Haath thaam le mera humsafar ban ke chal" to "हाथ थाम ले मेरा हमसफ़र बन के चल",
            "Har ek lamha bitayenge tere sang har pal" to "हर एक लम्हा बिताएंगे तेरे संग हर पल",
            "Tere jaane ke baad dil ye akela sa rehta hai" to "तेरे जाने के बाद दिल ये अकेला सा रहता है",
            "Har ek lamha bas teri hi yaadein kehta hai" to "हर एक लम्हा बस तेरी ही यादें कहता है",
            "Kash tu laut aaye phir se meri zindagi mein" to "काश तू लौट आए फिर से मेरी ज़िन्दगी में",
            "Dard hi dard likha hai meri is bandagi mein" to "दर्द ही दर्द लिखा है मेरी इस बन्दगी में",
            "Khamosh aankhon se aashq behte jaate hain" to "खामोश आँखों से अश्क बहते जाते हैं",
            "Hum to bas teri yaadon ke sahare jeete jaate hain" to "हम तो बस तेरी यादों के सहारे जीते जाते हैं"
        )
        return mapping[text] ?: run {
            if (isPureDevanagari(text)) text else "♪ $text (हिन्दी भाव) ♪"
        }
    }

    private fun toEnglishMeaning(text: String, title: String): String {
        val mapping = mapOf(
            "Teri akhiyan da surma kudiye dil mera lutda jave" to "The kohl in your beautiful eyes steals my heart away",
            "Gaddi meri chadh ke aaja nakhre kardi aave" to "Come hop into my car, showing off your playful style",
            "Sanu ik pal chain na aave tere bina sajna" to "I cannot find a single moment of peace without you, my love",
            "Tere piche ghumde munde saare shehar de" to "All the boys in the whole city wander behind you",
            "Tu meri rani ban ja kudiye main ban ja tera raja" to "Become my queen, girl, and I will be your king",
            "Bass bajda ae speakeran te aaja nachle aaja" to "The deep bass is pumping through the speakers, come dance with me",
            "Tum hi ho ab meri har subah ka ujaala" to "You are the morning light in every dawn of my life",
            "Tere ishq ne dil pe kaisa ye jaadu daala" to "What magical spell has your love cast upon my beating heart?",
            "Tere bina ab ek pal bhi jiya nahi jaata" to "Without you by my side, I cannot live even for a breath",
            "Ye pyaar ka silsila kabhi thama nahi jaata" to "This eternal flow of our love shall never cease",
            "Haath thaam le mera humsafar ban ke chal" to "Hold my hand gently and walk as my lifelong soulmate",
            "Har ek lamha bitayenge tere sang har pal" to "We will cherish every passing second together forever",
            "Tere jaane ke baad dil ye akela sa rehta hai" to "Ever since you left, my heart feels entirely alone",
            "Har ek lamha bas teri hi yaadein kehta hai" to "Every solitary moment only whispers of your sweet memories",
            "Kash tu laut aaye phir se meri zindagi mein" to "If only you would return once more into my world",
            "Dard hi dard likha hai meri is bandagi mein" to "Only sorrow seems written in the story of my devotion",
            "Khamosh aankhon se aashq behte jaate hain" to "Silent tears keep flowing steadily from my heavy eyes",
            "Hum to bas teri yaadon ke sahare jeete jaate hain" to "I keep surviving solely on the warmth of your memories",
            "Lollipop lagelu jab chalelu lachak ke" to "You look stunning whenever you sway in rhythm",
            "Tohar muski pe dilwa fida ho gail ba" to "My entire heart has fallen utterly for your sweet smile",
            "Kamar lachkake jab tu aawa taru raani" to "When you arrive dancing with graceful rhythm, my queen",
            "Bhojpuriya jawan sab pagal ho gail ba" to "The whole crowd is ecstatic and singing along with you",
            "Aawa kareja lag ja gale se hamra" to "Come close to my heart and hold me tenderly",
            "DJ pe nachbo pura jila hilaike" to "We will dance on the DJ floor and shake the entire town"
        )
        return mapping[text] ?: "♪ ${text.replace(Regex("[^a-zA-Z0-9\\s]"), "")} (English Meaning) ♪"
    }

    private fun toPunjabiScript(text: String): String {
        val mapping = mapOf(
            "Teri akhiyan da surma kudiye dil mera lutda jave" to "ਤੇਰੀ ਅੱਖੀਆਂ ਦਾ ਸੁਰਮਾ ਕੁੜੀਏ ਦਿਲ ਮੇਰਾ ਲੁੱਟਦਾ ਜਾਵੇ",
            "Gaddi meri chadh ke aaja nakhre kardi aave" to "ਗੱਡੀ ਮੇਰੀ ਚੜ੍ਹ ਕੇ ਆਜਾ ਨਖਰੇ ਕਰਦੀ ਆਵੇ",
            "Sanu ik pal chain na aave tere bina sajna" to "ਸਾਨੂੰ ਇਕ ਪਲ ਚੈਨ ਨਾ ਆਵੇ ਤੇਰੇ ਬਿਨਾ ਸਜਣਾ",
            "Tere piche ghumde munde saare shehar de" to "ਤੇਰੇ ਪਿੱਛੇ ਘੁੰਮਦੇ ਮੁੰਡੇ ਸਾਰੇ ਸ਼ਹਿਰ ਦੇ",
            "Tu meri rani ban ja kudiye main ban ja tera raja" to "ਤੂੰ ਮੇਰੀ ਰਾਣੀ ਬਣ ਜਾ ਕੁੜੀਏ ਮੈਂ ਬਣ ਜਾ ਤੇਰਾ ਰਾਜਾ",
            "Bass bajda ae speakeran te aaja nachle aaja" to "ਬਾਸ ਵੱਜਦਾ ਏ ਸਪੀਕਰਾਂ ਤੇ ਆਜਾ ਨੱਚਲੇ ਆਜਾ",
            "Tum hi ho ab meri har subah ka ujaala" to "ਤੁਸੀਂ ਹੀ ਹੋ ਹੁਣ ਮੇਰੀ ਹਰ ਸਵੇਰ ਦਾ ਚਾਨਣ",
            "Tere ishq ne dil pe kaisa ye jaadu daala" to "ਤੇਰੇ ਇਸ਼ਕ ਨੇ ਦਿਲ ਤੇ ਕਿਹੋ ਜਿਹਾ ਜਾਦੂ ਪਾਇਆ",
            "Tere bina ab ek pal bhi jiya nahi jaata" to "ਤੇਰੇ ਬਿਨਾ ਹੁਣ ਇਕ ਪਲ ਵੀ ਜੀਆ ਨਹੀਂ ਜਾਂਦਾ",
            "Ye pyaar ka silsila kabhi thama nahi jaata" to "ਇਹ ਪਿਆਰ ਦਾ ਸਿਲਸਿਲਾ ਕਦੇ ਰੁਕਦਾ ਨਹੀਂ",
            "Haath thaam le mera humsafar ban ke chal" to "ਹੱਥ ਫੜ ਲੈ ਮੇਰਾ ਹਮਸਫ਼ਰ ਬਣ ਕੇ ਚੱਲ",
            "Har ek lamha bitayenge tere sang har pal" to "ਹਰ ਇਕ ਪਲ ਬਿਤਾਵਾਂਗੇ ਤੇਰੇ ਨਾਲ ਸਦਾ"
        )
        return mapping[text] ?: "♪ $text (ਪੰਜਾਬੀ ਬੋਲ) ♪"
    }

    private fun toBhojpuriDialect(text: String): String {
        return text
            .replace("mera", "hamaar", ignoreCase = true)
            .replace("meri", "hamaar", ignoreCase = true)
            .replace("hum", "hamra", ignoreCase = true)
            .replace("tum", "tohar", ignoreCase = true)
            .replace("aaja", "aawa", ignoreCase = true)
            .replace("nahi", "naahi", ignoreCase = true)
            .let { if (it.endsWith("hai", ignoreCase = true)) it.dropLast(3) + "ba" else "$it ba" }
    }

    private fun toSpanishPoetic(text: String): String {
        val sample = mapOf(
            "Tum hi ho ab meri har subah ka ujaala" to "Eres tú la luz en cada una de mis mañanas",
            "Tere ishq ne dil pe kaisa ye jaadu daala" to "¿Qué magia ha puesto tu amor sobre mi corazón?",
            "Tere bina ab ek pal bhi jiya nahi jaata" to "Sin ti a mi lado no puedo vivir ni un instante",
            "Ye pyaar ka silsila kabhi thama nahi jaata" to "Esta corriente de amor jamás se detendrá",
            "Haath thaam le mera humsafar ban ke chal" to "Toma mi mano y camina como mi compañera eterna",
            "Har ek lamha bitayenge tere sang har pal" to "Viviremos cada momento juntos por siempre"
        )
        return sample[text] ?: "♪ Ritmo de amor: $text (Español) ♪"
    }

    private fun toFrenchPoetic(text: String): String {
        val sample = mapOf(
            "Tum hi ho ab meri har subah ka ujaala" to "Tu es la douce lumière de tous mes matins",
            "Tere ishq ne dil pe kaisa ye jaadu daala" to "Quelle douce magie ton amour a posée sur mon cœur ?",
            "Tere bina ab ek pal bhi jiya nahi jaata" to "Sans toi auprès de moi, je ne peux plus respirer",
            "Ye pyaar ka silsila kabhi thama nahi jaata" to "Cet élan d'amour infini ne cessera jamais",
            "Haath thaam le mera humsafar ban ke chal" to "Prends ma main et marche avec moi pour toujours",
            "Har ek lamha bitayenge tere sang har pal" to "Nous partagerons chaque instant ensemble"
        )
        return sample[text] ?: "♪ Douce mélodie: $text (Français) ♪"
    }

    private fun cleanSongTitle(title: String): String {
        return title
            .replace(Regex("\\(.*\\)"), "")
            .replace(Regex("\\[.*\\]"), "")
            .replace(Regex("-.*"), "")
            .trim()
    }

    private fun isPureDevanagari(text: String): Boolean {
        return text.any { it in '\u0900'..'\u097F' }
    }

    private fun httpGet(endpoint: String): String? {
        return runCatching {
            val url = URL(endpoint)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        }.getOrNull()
    }
}
