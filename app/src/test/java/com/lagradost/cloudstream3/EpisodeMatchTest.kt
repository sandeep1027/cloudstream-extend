package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.torrin.EpisodeMatch
import com.lagradost.cloudstream3.torrin.parseReleaseName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeMatchTest {

    private data class F(val name: String, val size: Long)

    private fun pick(files: List<F>, season: Int?, episode: Int) =
        EpisodeMatch.pick(files, EpisodeMatch.Target(season, episode), { it.name }, { it.size })

    @Test
    fun parsesSeasonEpisodeAndTags() {
        val r = parseReleaseName("Some.Show.S02E05.1080p.WEB-DL.x265.mkv")
        assertEquals("Some Show", r.title)
        assertEquals(2, r.season)
        assertEquals(5, r.episode)
        assertEquals("1080p", r.resolution)
        assertTrue(r.hevc)
        assertTrue(r.isSeries)
    }

    @Test
    fun parsesAnimeDashNumbering() {
        val r = parseReleaseName("[SubsPlease] Frieren - 07 (1080p) [ABCD1234].mkv")
        assertEquals("Frieren", r.title)
        assertNull(r.season)
        assertEquals(7, r.episode)
    }

    @Test
    fun parsesMovieYear() {
        val r = parseReleaseName("1917.2019.2160p.BluRay.x264.mkv")
        assertEquals("1917", r.title)
        assertEquals(2019, r.year)
        assertEquals("2160p", r.resolution)
        assertFalse(r.isSeries)
    }

    @Test
    fun hintNeedsAnEpisode() {
        assertNull(EpisodeMatch.parseHint("magnet:?xt=urn:btih:abc&cs_season=2"))
        assertNull(EpisodeMatch.parseHint("magnet:?xt=urn:btih:abc&cs_file=3"))
        assertEquals(
            EpisodeMatch.Target(2, 5),
            EpisodeMatch.parseHint("magnet:?xt=urn:btih:abc&cs_season=2&cs_episode=5"),
        )
        assertEquals(
            EpisodeMatch.Target(null, 7),
            EpisodeMatch.parseHint("magnet:?xt=urn:btih:abc&cs_episode=7"),
        )
    }

    @Test
    fun picksTheRequestedEpisodeNotTheLargestFile() {
        val files = listOf(
            F("Show.S01E01.mkv", 900),
            F("Show.S01E02.mkv", 500),
            F("Show.S01E03.mkv", 700),
        )
        assertEquals("Show.S01E02.mkv", pick(files, 1, 2)?.name)
    }

    @Test
    fun respectsSeasonInAPackWithRepeatedEpisodeNumbers() {
        val files = listOf(
            F("Show.S01E01.mkv", 100),
            F("Show.S02E01.mkv", 200),
        )
        assertEquals("Show.S02E01.mkv", pick(files, 2, 1)?.name)
    }

    @Test
    fun ignoresSubtitlesAndKeepsTheLargestQuality() {
        val files = listOf(
            F("Show.S01E01.srt", 9_999),
            F("Show.S01E01.720p.mkv", 300),
            F("Show.S01E01.1080p.mkv", 600),
        )
        assertEquals("Show.S01E01.1080p.mkv", pick(files, 1, 1)?.name)
    }

    @Test
    fun seasonlessAnimeNamesMatchWhenNothingElseDoes() {
        val files = listOf(
            F("/Anime/[Grp] Title - 06.mkv", 100),
            F("/Anime/[Grp] Title - 07.mkv", 100),
        )
        assertEquals("/Anime/[Grp] Title - 07.mkv", pick(files, 1, 7)?.name)
    }

    @Test
    fun returnsNullWhenTheEpisodeIsNotThere() {
        assertNull(pick(listOf(F("Show.S01E01.mkv", 1)), 1, 9))
    }
}
