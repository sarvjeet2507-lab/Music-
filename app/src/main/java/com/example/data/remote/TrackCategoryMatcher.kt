package com.example.data.remote

import com.example.data.local.TrackEntity

/**
 * Classifies any track into its matching music category/language so auto-play and Up Next
 * always continue playing songs from the same category (Hindi -> Hindi, Bhojpuri -> Bhojpuri,
 * Punjabi -> Punjabi, Haryanvi -> Haryanvi, South -> South, etc.), and filters out Bhakti content.
 */
object TrackCategoryMatcher {

    private val BHAKTI_TERMS = listOf(
        "bhakti", "bhajan", "aarti", "arti ", "chalisa", "mantra", "devotional",
        "kirtan", "stuti", "stotra", "shiv tandav", "har har shambhu", "mahadev",
        "bholenath", "hanuman", "radhe krishna", "radha krishna", "ram siya ram",
        "jai shri ram", "jai shree ram", "mata rani", "navratri bhajan", "shyam baba",
        "khatu shyam", "ganesh vandana", "gayatri mantra", "durga chalisa",
        "hansraj raghuwanshi", "anup jalota", "hari om sharan", "gulshan kumar",
        "jaya kishori", "lakhbir singh lakkha", "narendra chanchal", "kanhiya mittal"
    )

    private val BHOJPURI_ARTISTS = listOf(
        "pawan singh", "khesari", "neelkamal", "shilpi raj", "ritesh pandey",
        "manoj tiwari", "sharda sinha", "nirahua", "dinesh lal", "kalpana patowary",
        "arvind akela", "kallu", "samar singh", "pramod premi", "gunjan singh",
        "akshara singh", "ankush raja", "antra singh", "awadhesh premi",
        "tuntun yadav", "golu gold", "rakesh mishra", "kajal raghwani",
        "amrapali", "bhojpuri"
    )

    private val HARYANVI_ARTISTS = listOf(
        "masoom sharma", "dhanda nyoliwala", "khasa aala chahar", "renuka panwar",
        "sapna choudhary", "gulzaar chhaniwala", "sumit goswami", "raju punjabi",
        "ajay hooda", "gajender phogat", "pranjal dahiya", "kd desi rock",
        "amit saini", "kp kundu", "billa sonipat", "vicky kajla",
        "ruchika jangid", "aman jaji", "haryanvi", "ragni"
    )

    private val PUNJABI_ARTISTS = listOf(
        "sidhu moose", "diljit dosanjh", "karan aujla", "ap dhillon", "shubh",
        "arjan dhillon", "gurdas maan", "babbu maan", "chamkila", "jazzy b",
        "amrinder gill", "guru randhawa", "garry sandhu", "harrdy sandhu",
        "mankirt aulakh", "parmish verma", "nimrat khaira", "ammy virk",
        "sharry mann", "jass manak", "prem dhillon", "hustinder", "cheema y",
        "talwiinder", "navaan sandhu", "jordan sandhu", "satinder sartaaj",
        "gippy grewal", "kulwinder billa", "bohemia", "punjabi", "bhangra"
    )

    private val SOUTH_ARTISTS = listOf(
        "anirudh", "sid sriram", "devi sri prasad", "thaman", "yuvan shankar",
        "keeravaani", "santhosh narayanan", "harris jayaraj", "ilaiyaraaja",
        "balasubrahmanyam", "vijay prakash", "hesham abdul", "g.v. prakash",
        "gv prakash", "dhanush", "karthik", "chinmayi", "shweta mohan",
        "tamil", "telugu", "malayalam", "kannada", "kollywood", "tollywood", "south"
    )

    private val BGM_TERMS = listOf(
        "bgm", "theme music", "background score", "mass theme", "ost",
        "ravi basrur", "kgf theme", "salaar theme", "vikram bgm", "leo bgm",
        "jailer bgm", "pushpa bgm", "animal bgm"
    )

    private val OLD_HINDI_ARTISTS = listOf(
        "kishore kumar", "lata mangeshkar", "mohammed rafi", "mukesh",
        "asha bhosle", "kumar sanu", "udit narayan", "alka yagnik",
        "hemant kumar", "manna dey", "r. d. burman", "r d burman",
        "rd burman", "s. d. burman", "abhijeet", "kavita krishnamurthy",
        "sadhana sargam", "talat mahmood", "50s", "60s", "70s", "80s", "90s", "old hindi"
    )

    private val GHAZAL_ARTISTS = listOf(
        "ghazal", "jagjit singh", "pankaj udhas", "mehdi hassan",
        "ghulam ali", "begum akhtar", "talat aziz", "chitra singh", "farida khanum"
    )

    private val HIP_HOP_ARTISTS = listOf(
        "hip-hop", "hip hop", "rap", "divine", "raftaar", "kr\$na", "krsna",
        "emiway", "seedhe maut", "mc stan", "badshah", "honey singh",
        "hanumankind", "ikka", "muhfaad", "eminem", "drake", "kendrick", "travis scott"
    )

    private val REGIONAL_TERMS = listOf(
        "marathi", "gujarati", "rajasthani", "bengali", "pahadi", "odia",
        "assamese", "garba", "lavani", "ajay-atul", "ajay atul",
        "aditya gadhvi", "falguni pathak", "mame khan"
    )

    private val ENGLISH_ARTISTS = listOf(
        "english", "the weeknd", "taylor swift", "michael jackson", "coldplay",
        "bruno mars", "dua lipa", "alan walker", "billie eilish", "ed sheeran",
        "justin bieber", "sabrina carpenter", "imagine dragons", "maroon 5",
        "avicii", "chainsmokers", "rihanna", "katy perry", "adele",
        "shawn mendes", "charlie puth", "post malone", "bts", "blackpink",
        "kordhell", "global"
    )

    private val HINDI_ARTISTS = listOf(
        "hindi", "bollywood", "arijit singh", "shreya ghoshal", "atif aslam",
        "sonu nigam", "jubin nautiyal", "darshan raval", "kk", "pritam",
        "a. r. rahman", "a r rahman", "armaan malik", "vishal mishra",
        "neha kakkar", "mohit chauhan", "sachet", "parampara", "tanishk bagchi",
        "sunidhi chauhan", "shaan", "sachin-jigar", "sachin jigar", "mithoon",
        "amit trivedi", "salim-sulaiman", "tulsi kumar", "stebin ben",
        "payal dev", "palak muchhal", "monali thakur", "rahat fateh",
        "nusrat fateh", "kailash kher", "anuv jain", "b praak"
    )

    fun isBhaktiTrack(track: TrackEntity): Boolean {
        val blob = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase()
        return BHAKTI_TERMS.any { blob.contains(it) }
    }

    fun filterNonBhakti(tracks: List<TrackEntity>): List<TrackEntity> {
        return tracks.filterNot { isBhaktiTrack(it) }
    }

    fun detectCategory(
        track: TrackEntity,
        fallbackContext: MusicCategory? = null
    ): MusicCategory {
        val genre = track.genre.lowercase().trim()
        val artist = track.artist.lowercase()
        val title = track.title.lowercase()
        val album = track.album.lowercase()
        val full = "$genre $artist $title $album"

        // 1. Explicit mood/format signals first (Lo-Fi, Phonk, BGM)
        if (genre.contains("lofi") || genre.contains("lo-fi") || title.contains("lofi") || title.contains("lo-fi") || title.contains("slowed")) {
            return MusicCategory.LOFI_ALL
        }
        if (genre.contains("phonk") || title.contains("phonk") || artist.contains("kordhell")) {
            return MusicCategory.PHONK
        }
        if (BGM_TERMS.any { full.contains(it) }) {
            return MusicCategory.SUPERHIT_BGM
        }

        // 2. Direct language tag in genre (e.g. from Saavn "language" field)
        when {
            genre.contains("bhojpuri") -> return MusicCategory.BHOJPURI
            genre.contains("haryanvi") -> return MusicCategory.HARYANVI
            genre.contains("punjabi") -> return MusicCategory.PUNJABI
            genre.contains("tamil") || genre.contains("telugu") || genre.contains("malayalam") ||
                genre.contains("kannada") || genre.contains("south") -> return MusicCategory.SOUTH_SONGS
            genre.contains("marathi") || genre.contains("gujarati") || genre.contains("rajasthani") ||
                genre.contains("bengali") || genre.contains("odia") || genre.contains("assamese") ||
                genre.contains("regional") -> return MusicCategory.REGIONAL_MIX
            genre.contains("ghazal") -> return MusicCategory.GHAZAL_RETRO
            genre.contains("50s") || genre.contains("90s") || genre.contains("old hindi") -> return MusicCategory.OLD_HINDI
            genre.contains("hip-hop") || genre.contains("hip hop") || genre.contains("rap") -> return MusicCategory.HIP_HOP
            genre.contains("english") || genre.contains("global") -> return MusicCategory.ENGLISH_GLOBAL
            genre.contains("romantic") -> return MusicCategory.ROMANTIC
            genre.contains("sad") -> return MusicCategory.SAD_HEARTBREAK
            genre.contains("party") || genre.contains("dj") -> return MusicCategory.PARTY_DJ
            genre.contains("gym") || genre.contains("workout") -> return MusicCategory.WORKOUT_GYM
        }

        // 3. Artist & metadata matching for mixed lists (All Songs, New & Trending, Search)
        if (BHOJPURI_ARTISTS.any { full.contains(it) }) return MusicCategory.BHOJPURI
        if (HARYANVI_ARTISTS.any { full.contains(it) }) return MusicCategory.HARYANVI
        if (PUNJABI_ARTISTS.any { full.contains(it) }) return MusicCategory.PUNJABI
        if (SOUTH_ARTISTS.any { full.contains(it) }) return MusicCategory.SOUTH_SONGS
        if (GHAZAL_ARTISTS.any { full.contains(it) }) return MusicCategory.GHAZAL_RETRO
        if (OLD_HINDI_ARTISTS.any { full.contains(it) }) return MusicCategory.OLD_HINDI
        if (REGIONAL_TERMS.any { full.contains(it) }) return MusicCategory.REGIONAL_MIX
        if (HIP_HOP_ARTISTS.any { full.contains(it) }) return MusicCategory.HIP_HOP
        if (ENGLISH_ARTISTS.any { full.contains(it) }) return MusicCategory.ENGLISH_GLOBAL
        if (HINDI_ARTISTS.any { full.contains(it) }) {
            // Respect specific Hindi sub-mood context if user is inside Romantic/Sad/Party/Bollywood
            if (fallbackContext != null && fallbackContext in setOf(
                    MusicCategory.BOLLYWOOD,
                    MusicCategory.ROMANTIC,
                    MusicCategory.SAD_HEARTBREAK,
                    MusicCategory.PARTY_DJ
                )
            ) {
                return fallbackContext
            }
            return MusicCategory.HINDI
        }

        // 4. Fallback to specific active category (excluding mixed feeds)
        if (fallbackContext != null &&
            fallbackContext != MusicCategory.ALL_SONGS &&
            fallbackContext != MusicCategory.LATEST_HITS &&
            fallbackContext != MusicCategory.FULL_MIXES
        ) {
            return fallbackContext
        }
        return MusicCategory.HINDI
    }

    /**
     * Builds an immediate same-category queue starting with [selectedTrack] followed by
     * all other tracks in [sourceList] that belong to [targetCategory].
     */
    fun buildSameCategoryQueue(
        selectedTrack: TrackEntity,
        sourceList: List<TrackEntity>,
        targetCategory: MusicCategory,
        fallbackContext: MusicCategory? = null
    ): List<TrackEntity> {
        val matchingOthers = sourceList.filter { candidate ->
            candidate.id != selectedTrack.id &&
                !isBhaktiTrack(candidate) &&
                detectCategory(candidate, fallbackContext) == targetCategory
        }
        return TrackDeduplicator.deduplicate(listOf(selectedTrack) + matchingOthers)
    }
}
