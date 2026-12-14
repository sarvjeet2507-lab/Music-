package com.example.data.remote

import com.example.data.local.TrackEntity

/**
 * Strict canonical song deduplicator that prevents the same song from appearing multiple times
 * even when returned by different sources (Saavn, Audius, Spotify, Deezer) or with movie/version
 * suffixes like `(From "Animal")`, `[Full Song]`, `(feat. ...)`, or different artist orderings.
 */
object TrackDeduplicator {

    private val BRACKET_NOISE_REGEX = Regex("\\s*[\\(\\[\\{][^\\)\\]\\}]*[\\)\\]\\}]")
    private val DASH_FROM_REGEX = Regex("\\s*[-–—|]\\s*(from|feat\\.?|ft\\.?|original|official|full\\s+song|lyrical|video|audio|hindi|bhojpuri|punjabi|haryanvi|tamil|telugu|movie|soundtrack).*$", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Canonical normalized title key that collapses "(From Movie)", "[Official Audio]",
     * punctuation, and extra spaces while preserving intentional mix variants like Lo-Fi/BGM/Remix.
     */
    fun canonicalTitleKey(rawTitle: String): String {
        val lower = rawTitle.lowercase().trim()
        if (lower.isEmpty()) return ""
        val variantTag = when {
            lower.contains("lofi") || lower.contains("lo-fi") || lower.contains("slowed") -> "|lofi"
            lower.contains("bgm") -> "|bgm"
            lower.contains("remix") || lower.contains("mashup") -> "|remix"
            lower.contains("unplugged") || lower.contains("acoustic") -> "|unplugged"
            lower.contains("reprise") -> "|reprise"
            lower.contains("female") -> "|female"
            else -> ""
        }
        val stripped = lower
            .replace(BRACKET_NOISE_REGEX, " ")
            .replace(DASH_FROM_REGEX, "")
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        val base = stripped.ifBlank {
            lower.replace(NON_ALNUM_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()
        }
        return "$base$variantTag"
    }

    /**
     * Returns a clean deduplicated list of tracks where no ID, stream URL, or canonical song title
     * repeats — and optionally excludes any tracks already present in [excludeIds] or [excludeTitleKeys].
     */
    fun deduplicate(
        tracks: List<TrackEntity>,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): List<TrackEntity> {
        if (tracks.isEmpty()) return emptyList()
        val seenIds = HashSet<String>(excludeIds)
        val seenTitles = HashSet<String>(excludeTitleKeys)
        val seenStreams = HashSet<String>()
        val result = ArrayList<TrackEntity>(tracks.size)

        for (track in tracks) {
            if (!seenIds.add(track.id)) continue
            val cleanStream = track.streamUrl.trim()
            if (cleanStream.isNotEmpty() && !seenStreams.add(cleanStream)) continue
            val titleKey = canonicalTitleKey(track.title)
            if (titleKey.isNotEmpty() && !seenTitles.add(titleKey)) continue
            result.add(track)
        }
        return result
    }

    fun titleKeysOf(tracks: List<TrackEntity>): Set<String> {
        val keys = HashSet<String>(tracks.size)
        for (t in tracks) {
            val key = canonicalTitleKey(t.title)
            if (key.isNotEmpty()) keys.add(key)
        }
        return keys
    }
}
