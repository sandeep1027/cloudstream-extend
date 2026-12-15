package com.lagradost.cloudstream3.torrin

import java.util.Locale

/**
 * Picks one episode out of a multi-file release by file name.
 *
 * A plugin asks for an episode by appending `cs_episode=<n>` (and optionally
 * `cs_season=<n>`) to a magnet. An explicit `cs_file=<index>` still wins; this
 * only runs when the plugin gave no index, instead of falling back to the
 * largest file, which in a season pack is rarely the episode the user chose.
 */
object EpisodeMatch {
    private val SEASON_HINT = Regex("""[&?]cs_season=(\d{1,4})""")
    private val EPISODE_HINT = Regex("""[&?]cs_episode=(\d{1,4})""")

    private val VIDEO = setOf("mkv", "mp4", "avi", "mov", "m4v", "webm", "ts", "m2ts", "wmv", "mpg", "mpeg")

    data class Target(val season: Int?, val episode: Int)

    /** The episode a link asks for, or null when it names none. */
    fun parseHint(link: String): Target? {
        val episode = EPISODE_HINT.find(link)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val season = SEASON_HINT.find(link)?.groupValues?.get(1)?.toIntOrNull()
        return Target(season, episode)
    }

    /**
     * The item whose name is the requested episode, or null if none is. Subtitles
     * and other non-video files are ignored. When several files match (for
     * example different qualities of one episode) the largest wins.
     *
     * Names without a season, such as anime "Title - 07", only count when no
     * name with the right season matched.
     */
    fun <T> pick(items: List<T>, target: Target, nameOf: (T) -> String, sizeOf: (T) -> Long): T? {
        val parsed = items
            .filter { nameOf(it).substringAfterLast('.').lowercase(Locale.ROOT) in VIDEO }
            .map { it to parseReleaseName(nameOf(it)) }
            .filter { (_, release) -> release.episode == target.episode }

        val exact = parsed.filter { (_, release) ->
            target.season == null || release.season == target.season
        }
        val chosen = exact.ifEmpty { parsed.filter { (_, release) -> release.season == null } }
        return chosen.maxByOrNull { (item, _) -> sizeOf(item) }?.first
    }
}
