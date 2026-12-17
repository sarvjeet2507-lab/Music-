package com.example.data.remote

import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

data class SearchCorrectionResult(
    val original: String,
    val corrected: String,
    val hasCorrection: Boolean,
    val hasSpellingFix: Boolean,
    val hasGrammarFix: Boolean,
    val summaryHint: String
)

/**
 * Fast, offline-ready Spelling & Grammar engine tailored for AuraPlay search queries
 * (English grammar + Hinglish/Indian & Global music terms, languages, genres, and singer names).
 */
object SearchQueryCorrector {

    private val DIRECT_SPELLING_MAP = mapOf(
        // Languages & Categories
        "hndi" to "Hindi",
        "hindhi" to "Hindi",
        "hind" to "Hindi",
        "panjabi" to "Punjabi",
        "punjbi" to "Punjabi",
        "panjbi" to "Punjabi",
        "panjaabi" to "Punjabi",
        "bhojpri" to "Bhojpuri",
        "bhjpuri" to "Bhojpuri",
        "bhojburi" to "Bhojpuri",
        "bhojpury" to "Bhojpuri",
        "bhojpoori" to "Bhojpuri",
        "harynvi" to "Haryanvi",
        "hariyanvi" to "Haryanvi",
        "haraynvi" to "Haryanvi",
        "haryanavi" to "Haryanvi",
        "bolywood" to "Bollywood",
        "bollywod" to "Bollywood",
        "bolywoood" to "Bollywood",
        "bollywd" to "Bollywood",
        "englsh" to "English",
        "inglish" to "English",
        "taml" to "Tamil",
        "telgu" to "Telugu",
        "marati" to "Marathi",
        "gujrati" to "Gujarati",
        "rajastani" to "Rajasthani",
        "bangali" to "Bengali",
        // Music descriptors & common words
        "tranding" to "trending",
        "trendng" to "trending",
        "tending" to "trending",
        "trandng" to "trending",
        "recmended" to "recommended",
        "recomended" to "recommended",
        "reccomended" to "recommended",
        "recommanded" to "recommended",
        "romntic" to "romantic",
        "romantc" to "romantic",
        "romanic" to "romantic",
        "sng" to "song",
        "songe" to "song",
        "sonng" to "song",
        "sngs" to "songs",
        "songes" to "songs",
        "sonngs" to "songs",
        "lowfi" to "Lo-Fi",
        "lofy" to "Lo-Fi",
        "loofi" to "Lo-Fi",
        "lofi" to "Lo-Fi",
        "slowd" to "slowed",
        "slwed" to "slowed",
        "revrb" to "reverb",
        "revreb" to "reverb",
        "ghazl" to "ghazal",
        "gazal" to "ghazal",
        "gajal" to "ghazal",
        "fonk" to "phonk",
        "hiphop" to "Hip-Hop",
        "musc" to "music",
        "musiq" to "music",
        "letest" to "latest",
        "latst" to "latest",
        "poplar" to "popular",
        "populer" to "popular",
        "favorit" to "favorite",
        "favrite" to "favorite",
        "favourit" to "favourite",
        "heartbrek" to "heartbreak",
        "hearrtbreak" to "heartbreak",
        "sadness" to "sad",
        "motivaton" to "motivation",
        "workot" to "workout",
        "wrkot" to "workout",
        "plylist" to "playlist",
        "playlst" to "playlist",
        "albm" to "album",
        "singr" to "singer",
        "artst" to "artist",
        "remx" to "remix",
        "mushup" to "mashup",
        "mashp" to "mashup",
        "unpluged" to "unplugged",
        "acostic" to "acoustic",
        "evrgreen" to "evergreen",
        "clssic" to "classic",
        "clasic" to "classic",
        "offical" to "official",
        "ofical" to "official",
        "lyrcal" to "lyrical",
        "lyrcs" to "lyrics",
        "midnght" to "midnight",
        "listn" to "listen",
        "lisen" to "listen",
        "plese" to "please",
        "plz" to "please",
        "becuz" to "because",
        "becouse" to "because",
        "relly" to "really",
        "realy" to "really",
        "definately" to "definitely",
        "seperate" to "separate",
        "recieve" to "receive",
        "beleive" to "believe",
        "untill" to "until",
        "wich" to "which",
        "thier" to "their",
        "freind" to "friend",
        "beautifull" to "beautiful",
        "beutiful" to "beautiful",
        "peacefull" to "peaceful",
        "wonderfull" to "wonderful",
        "happines" to "happiness",
        "memorie" to "memories",
        // Popular Singers & Artists
        "arijt" to "Arijit",
        "arjit" to "Arijit",
        "arijeet" to "Arijit",
        "shrya" to "Shreya",
        "shriya" to "Shreya",
        "ghosal" to "Ghoshal",
        "ghoshl" to "Ghoshal",
        "khesri" to "Khesari",
        "khesari" to "Khesari",
        "pwan" to "Pawan",
        "pawon" to "Pawan",
        "pavan" to "Pawan",
        "diljet" to "Diljit",
        "diljeet" to "Diljit",
        "dosanj" to "Dosanjh",
        "dosanjha" to "Dosanjh",
        "masom" to "Masoom",
        "masum" to "Masoom",
        "kishor" to "Kishore",
        "kisor" to "Kishore",
        "latta" to "Lata",
        "mangeskar" to "Mangeshkar",
        "mangeshkr" to "Mangeshkar",
        "anirud" to "Anirudh",
        "badsha" to "Badshah",
        "baadshah" to "Badshah",
        "sidu" to "Sidhu",
        "sidhu" to "Sidhu",
        "moosewala" to "Moose Wala",
        "ojla" to "Aujla",
        "aujila" to "Aujla",
        "nautial" to "Nautiyal",
        "jubn" to "Jubin",
        "sonu" to "Sonu",
        "nigm" to "Nigam",
        "neelkamal" to "Neelkamal",
        "nilkamal" to "Neelkamal",
        "shilpi" to "Shilpi",
        "arman" to "Armaan",
        "malik" to "Malik",
        "atif" to "Atif",
        "aslm" to "Aslam",
        "pritm" to "Pritam",
        "rehman" to "Rahman",
        "rahman" to "Rahman",
        "kakar" to "Kakkar",
        "kakkad" to "Kakkar",
        "jagjt" to "Jagjit",
        "pankj" to "Pankaj",
        "udas" to "Udhas",
        "sanu" to "Sanu",
        "udit" to "Udit",
        "narayn" to "Narayan",
        "alka" to "Alka",
        "yagnk" to "Yagnik",
        "shreya" to "Shreya",
        "arijit" to "Arijit",
        "pawan" to "Pawan",
        "diljit" to "Diljit",
        "masoom" to "Masoom",
        "kishore" to "Kishore",
        "anirudh" to "Anirudh"
    )

    private val CONTRACTION_MAP = mapOf(
        "dont" to "don't",
        "doesnt" to "doesn't",
        "didnt" to "didn't",
        "cant" to "can't",
        "wont" to "won't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "havent" to "haven't",
        "hasnt" to "hasn't",
        "wouldnt" to "wouldn't",
        "couldnt" to "couldn't",
        "shouldnt" to "shouldn't",
        "im" to "I'm",
        "ive" to "I've",
        "id" to "I'd",
        "ill" to "I'll",
        "youre" to "you're",
        "youve" to "you've",
        "theyre" to "they're",
        "thats" to "that's",
        "whats" to "what's",
        "heres" to "here's",
        "theres" to "there's"
    )

    private val CANONICAL_CAPITALS = mapOf(
        "hindi" to "Hindi",
        "punjabi" to "Punjabi",
        "bhojpuri" to "Bhojpuri",
        "haryanvi" to "Haryanvi",
        "bollywood" to "Bollywood",
        "english" to "English",
        "tamil" to "Tamil",
        "telugu" to "Telugu",
        "malayalam" to "Malayalam",
        "kannada" to "Kannada",
        "marathi" to "Marathi",
        "gujarati" to "Gujarati",
        "rajasthani" to "Rajasthani",
        "bengali" to "Bengali",
        "lo-fi" to "Lo-Fi",
        "hip-hop" to "Hip-Hop",
        "dj" to "DJ",
        "bgm" to "BGM",
        "i" to "I"
    )

    private val MUSIC_AND_ENGLISH_VOCAB: List<String> by lazy {
        val artistTokens = SingersCatalog.featuredSingers
            .flatMap { it.name.split(Regex("\\s+")) }
            .map { it.replace(Regex("[^A-Za-z0-9]"), "") }
            .filter { it.length >= 4 }

        val baseWords = listOf(
            "Hindi", "Punjabi", "Bhojpuri", "Haryanvi", "Bollywood", "English",
            "Tamil", "Telugu", "Marathi", "Gujarati", "Rajasthani", "Bengali",
            "Romantic", "Trending", "Recommended", "Latest", "Popular", "Classic",
            "Evergreen", "Heartbreak", "Acoustic", "Instrumental", "Unplugged",
            "Slowed", "Reverb", "Mashup", "Remix", "Lyrics", "Lyrical", "Official",
            "Album", "Playlist", "Singer", "Artist", "Music", "Audio", "Video",
            "Songs", "Song", "Hits", "Golden", "Midnight", "Workout", "Motivation",
            "Morning", "Travel", "Drive", "Night", "Chill", "Party", "Dance",
            "Wedding", "Ghazal", "Phonk", "Listen", "Please", "Favorite", "Favourite",
            "Download", "Offline", "Beautiful", "Peaceful", "Memories", "Because",
            "Really", "Everything", "Collection", "Best", "Top", "New", "Old", "All",
            "Want", "Show", "Find", "Play", "Feel", "Good", "Vibe", "Vibes", "Love",
            "Arijit", "Singh", "Shreya", "Ghoshal", "Khesari", "Pawan", "Diljit",
            "Dosanjh", "Karan", "Aujla", "Masoom", "Sharma", "Kishore", "Kumar",
            "Lata", "Mangeshkar", "Mohammed", "Rafi", "Mukesh", "Anirudh", "Badshah",
            "Sidhu", "Shubh", "Jubin", "Nautiyal", "Vishal", "Mishra", "Sonu", "Nigam",
            "Armaan", "Malik", "Atif", "Aslam", "Pritam", "Rahman", "Jagjit", "Sanu",
            "Udit", "Narayan", "Alka", "Yagnik", "Neelkamal", "Shilpi", "Sapna",
            "Renuka", "Panwar", "Dhanda", "Nyoliwala", "Seedhe", "Maut", "Divine"
        )
        (baseWords + artistTokens).distinctBy { it.lowercase(Locale.US) }
    }

    private val VOWEL_CONSONANT_SOUND_EXCEPTIONS = setOf(
        "user", "users", "unique", "universal", "university", "union", "unit", "ukulele", "one", "once"
    )

    fun analyze(rawQuery: String): SearchCorrectionResult {
        val original = rawQuery
        val collapsedSpaces = rawQuery.trim().replace(Regex("\\s+"), " ")
        if (collapsedSpaces.length < 2) {
            return SearchCorrectionResult(
                original = original,
                corrected = collapsedSpaces,
                hasCorrection = false,
                hasSpellingFix = false,
                hasGrammarFix = false,
                summaryHint = ""
            )
        }

        var spellingFixed = false
        var grammarFixed = collapsedSpaces != rawQuery.trim()

        // 1. Token-level Spelling & Contraction Correction
        val rawTokens = collapsedSpaces.split(" ")
        val correctedTokens = ArrayList<String>(rawTokens.size)
        for (token in rawTokens) {
            val leadPunct = token.takeWhile { !it.isLetterOrDigit() }
            val trailPunct = token.takeLastWhile { !it.isLetterOrDigit() }
            val core = if (leadPunct.length + trailPunct.length < token.length) {
                token.substring(leadPunct.length, token.length - trailPunct.length)
            } else ""

            if (core.isEmpty() || core.all { it.isDigit() }) {
                correctedTokens.add(token)
                continue
            }

            val lower = core.lowercase(Locale.US)

            // Contraction fix (grammar)
            val contraction = CONTRACTION_MAP[lower]
            if (contraction != null) {
                grammarFixed = true
                correctedTokens.add("$leadPunct$contraction$trailPunct")
                continue
            }

            // Direct typo / canonical replacement
            val direct = DIRECT_SPELLING_MAP[lower]
            if (direct != null) {
                if (!lower.equals(direct.lowercase(Locale.US))) {
                    spellingFixed = true
                }
                correctedTokens.add("$leadPunct$direct$trailPunct")
                continue
            }

            // Canonical capitalization for known languages/terms
            val canonical = CANONICAL_CAPITALS[lower]
            if (canonical != null) {
                correctedTokens.add("$leadPunct$canonical$trailPunct")
                continue
            }

            // Fuzzy spelling distance against music & English dictionary (length >= 4)
            val fuzzy = findBestFuzzyMatch(core)
            if (fuzzy != null) {
                spellingFixed = true
                correctedTokens.add("$leadPunct$fuzzy$trailPunct")
                continue
            }

            correctedTokens.add(token)
        }

        var text = correctedTokens.joinToString(" ")

        // 2. Grammar & Agreement Rules
        val beforeGrammar = text

        // "all song" -> "all songs"
        text = text.replace(Regex("\\ball\\s+song\\b", RegexOption.IGNORE_CASE)) { m ->
            matchLeadCase(m.value.substringBefore(' '), "all") + " songs"
        }

        // "top 10 song" / "top 5 song" -> "top 10 songs"
        text = text.replace(Regex("\\b(top|best|latest|trending|popular|recommended|new|old)\\s+(\\d+\\s+)?song\\b", RegexOption.IGNORE_CASE)) { m ->
            val prefix = m.groupValues[1]
            val num = m.groupValues[2]
            "$prefix ${num}songs"
        }

        // "songs by/of <artist>" phrasing
        text = text.replace(Regex("\\b(i\\s+want\\s+listen|want\\s+listen)\\b", RegexOption.IGNORE_CASE)) { m ->
            if (m.value.startsWith("i", ignoreCase = true)) "I want to listen to" else "want to listen to"
        }
        text = text.replace(Regex("\\bwant\\s+to\\s+listen\\s+(?!to\\b)", RegexOption.IGNORE_CASE)) {
            "want to listen to "
        }
        text = text.replace(Regex("\\blisten\\s+(?!to\\b|song|songs|music)", RegexOption.IGNORE_CASE)) {
            "listen to "
        }

        // Comparative redundancy fixes
        text = text.replace(Regex("\\bmore\\s+better\\b", RegexOption.IGNORE_CASE), "better")
        text = text.replace(Regex("\\bmost\\s+best\\b|\\bbestest\\b", RegexOption.IGNORE_CASE), "best")
        text = text.replace(Regex("\\bmore\\s+faster\\b", RegexOption.IGNORE_CASE), "faster")

        // Singular 3rd-person subject-verb fix
        text = text.replace(Regex("\\b(he|she)\\s+sing\\b", RegexOption.IGNORE_CASE)) { m ->
            "${m.groupValues[1]} sings"
        }

        // Standalone lowercase "i" -> "I"
        text = text.replace(Regex("(?<=^|\\s)i(?=\\s|$)"), "I")

        // Indefinite article agreement ("a arijit" -> "an Arijit", "an song" -> "a song")
        text = fixIndefiniteArticles(text)

        // Normalize spaces again
        text = text.trim().replace(Regex("\\s+"), " ")

        if (!text.equals(beforeGrammar, ignoreCase = false)) {
            // Only mark grammarFixed if meaningful phrasing/grammar changed beyond pure initial spell edit
            if (!text.equals(beforeGrammar, ignoreCase = true) ||
                Regex("(?<=^|\\s)i(?=\\s|$)").containsMatchIn(beforeGrammar)
            ) {
                grammarFixed = true
            }
        }

        val meaningfulChange = !text.equals(collapsedSpaces, ignoreCase = true) ||
            (grammarFixed && text != collapsedSpaces)

        val summaryHint = when {
            spellingFixed && grammarFixed -> "Spelling & Grammar corrected"
            spellingFixed -> "Spelling corrected"
            grammarFixed -> "Grammar improved"
            else -> ""
        }

        return SearchCorrectionResult(
            original = rawQuery.trim(),
            corrected = text,
            hasCorrection = meaningfulChange && (spellingFixed || grammarFixed),
            hasSpellingFix = spellingFixed,
            hasGrammarFix = grammarFixed,
            summaryHint = summaryHint
        )
    }

    private fun fixIndefiniteArticles(input: String): String {
        val tokens = input.split(" ").toMutableList()
        for (i in 0 until tokens.lastIndex) {
            val curr = tokens[i]
            val next = tokens[i + 1].trimStart('\'', '"', '(')
            if (next.isEmpty() || !next.first().isLetter()) continue
            val nextLower = next.lowercase(Locale.US)
            val startsWithVowel = nextLower.first() in charArrayOf('a', 'e', 'i', 'o', 'u') &&
                VOWEL_CONSONANT_SOUND_EXCEPTIONS.none { nextLower.startsWith(it) }
            if (curr.equals("a", ignoreCase = true) && startsWithVowel) {
                tokens[i] = if (curr == "A") "An" else "an"
            } else if (curr.equals("an", ignoreCase = true) && !startsWithVowel) {
                tokens[i] = if (curr == "An" || curr == "AN") "A" else "a"
            }
        }
        return tokens.joinToString(" ")
    }

    private fun findBestFuzzyMatch(word: String): String? {
        if (word.length < 4 || word.contains('-') || word.contains('\'')) return null
        val lower = word.lowercase(Locale.US)
        if (MUSIC_AND_ENGLISH_VOCAB.any { it.lowercase(Locale.US) == lower }) return null

        val maxDist = if (lower.length >= 6) 2 else 1
        var bestWord: String? = null
        var bestDist = Int.MAX_VALUE

        for (candidate in MUSIC_AND_ENGLISH_VOCAB) {
            val candLower = candidate.lowercase(Locale.US)
            if (abs(candLower.length - lower.length) > maxDist) continue
            if (lower.first() != candLower.first() && maxDist == 1) continue
            val dist = damerauLevenshtein(lower, candLower)
            if (dist in 1..maxDist) {
                val prefer = dist < bestDist ||
                    (dist == bestDist && lower.first() == candLower.first())
                if (prefer) {
                    bestDist = dist
                    bestWord = candidate
                }
            }
        }

        if (bestWord == null) return null
        // Preserve lowercase for regular English words unless original was capitalized or candidate is proper noun
        val isProper = bestWord.first().isUpperCase() &&
            (SingersCatalog.featuredSingers.any { it.name.contains(bestWord, ignoreCase = true) } ||
                CANONICAL_CAPITALS.containsKey(bestWord.lowercase(Locale.US)))
        return if (isProper || word.first().isUpperCase()) {
            bestWord
        } else {
            bestWord.lowercase(Locale.US)
        }
    }

    private fun damerauLevenshtein(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[n][m]
    }

    private fun matchLeadCase(sample: String, targetLower: String): String {
        return if (sample.firstOrNull()?.isUpperCase() == true) {
            targetLower.replaceFirstChar { it.titlecase(Locale.US) }
        } else {
            targetLower
        }
    }
}
