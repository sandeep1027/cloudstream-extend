package com.lagradost.cloudstream3.torrin

// Release-name parsing adapted from TorPlayer (https://github.com/sandeep1027/TorApp),
// MIT License, Copyright (c) 2026 Torlink Android contributors.

/** What a release or file name says about its contents. */
data class ReleaseName(
    /** The film or series title, without episode, year or quality tags. */
    val title: String,
    val season: Int? = null,
    val episode: Int? = null,
    val year: Int? = null,
    /** "2160p", "1080p" and so on, or null if the name does not say. */
    val resolution: String? = null,
    val hevc: Boolean = false,
) {
    val isSeries: Boolean get() = season != null || episode != null
}

private val EXTENSION = Regex(
    "\\.(mkv|mp4|avi|mov|m4v|webm|ts|m2ts|wmv|mpe?g|srt|ass|torrent)$",
    RegexOption.IGNORE_CASE,
)
// A leading "[Group]" tag, as used by anime releases.
private val GROUP_PREFIX = Regex("^\\s*\\[[^\\]]*]\\s*")
private val SEASON_EPISODE = Regex("\\bS(\\d{1,2})[ ._-]*E(\\d{1,3})", RegexOption.IGNORE_CASE)
private val CROSS_STYLE = Regex("\\b(\\d{1,2})x(\\d{2,3})\\b", RegexOption.IGNORE_CASE)
private val SEASON_ONLY = Regex("\\b(?:S|Season[ ._]*)(\\d{1,2})\\b", RegexOption.IGNORE_CASE)
// "Title - 07" with an optional version suffix, the usual anime numbering.
private val DASH_EPISODE = Regex("\\s-\\s(\\d{1,4})(?:v\\d)?(?=\\s|$|\\[|\\()")
private val YEAR = Regex("(?<![\\dA-Za-z])(19[3-9]\\d|20\\d\\d)(?![\\dA-Za-z])")
private val RESOLUTION = Regex("\\b(2160p|1440p|1080p|720p|576p|480p|4k|uhd)\\b", RegexOption.IGNORE_CASE)
private val HEVC = Regex("\\b(x265|h[ .]?265|hevc)\\b", RegexOption.IGNORE_CASE)
private val OTHER_TAG = Regex(
    "\\b(bluray|blu-ray|bdrip|brrip|web-?dl|web-?rip|hdtv|hdrip|dvdrip|remux|x264|h[ .]?264|" +
        "proper|repack|extended|complete)\\b",
    RegexOption.IGNORE_CASE,
)

fun parseReleaseName(raw: String): ReleaseName {
    val name = raw.substringAfterLast('/')
        .replace(EXTENSION, "")
        .replace(GROUP_PREFIX, "")
        .replace('_', ' ')
        .replace('.', ' ')

    val full = SEASON_EPISODE.find(name) ?: CROSS_STYLE.find(name)
    val seasonOnly = if (full == null) SEASON_ONLY.find(name) else null
    val dashed = if (full == null) DASH_EPISODE.find(name) else null
    // A year at the very start is part of the title, as in "1917".
    val year = YEAR.findAll(name).lastOrNull { it.range.first > 0 }
    val resolution = RESOLUTION.find(name)

    // The title ends where the first tag begins.
    val cut = listOfNotNull(
        full, seasonOnly, dashed, year, resolution, HEVC.find(name), OTHER_TAG.find(name),
    ).minOfOrNull { it.range.first } ?: name.length
    val title = name.substring(0, cut)
        .replace(Regex("[\\[({].*$"), "")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '-', ':')
        .ifBlank { name.trim() }

    return ReleaseName(
        title = title,
        season = full?.groupValues?.get(1)?.toInt()
            ?: seasonOnly?.groupValues?.get(1)?.toInt(),
        episode = full?.groupValues?.get(2)?.toInt()
            ?: dashed?.groupValues?.get(1)?.toInt(),
        year = year?.value?.toInt(),
        resolution = resolution?.value?.lowercase()?.let {
            if (it == "4k" || it == "uhd") "2160p" else it
        },
        hevc = HEVC.containsMatchIn(name),
    )
}
