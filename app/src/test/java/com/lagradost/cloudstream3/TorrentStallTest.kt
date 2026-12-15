package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.ui.player.TorrentStall
import com.lagradost.cloudstream3.ui.player.TorrentStallWatch
import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentStallTest {

    private val quiet = 10_000L

    private fun watch() = TorrentStallWatch(quiet)

    @Test
    fun saysNothingBeforeTheQuietPeriodEnds() {
        val w = watch()
        assertEquals(TorrentStall.NONE, w.observe(0, 1, 0, 0.0, 0))
        assertEquals(TorrentStall.NONE, w.observe(quiet - 1, 1, 0, 0.0, 0))
    }

    @Test
    fun noPeersWhenNothingIsConnected() {
        val w = watch()
        w.observe(0, 1, 0, 0.0, 0)
        assertEquals(TorrentStall.NO_PEERS, w.observe(quiet, 1, 0, 0.0, 0))
        assertEquals(TorrentStall.NO_PEERS, watch().also { it.observe(0, 2, 0, 0.0, 0) }.observe(quiet, 2, 0, 0.0, 0))
    }

    @Test
    fun gettingInfoWhenConnectedButNoFileList() {
        val w = watch()
        w.observe(0, 1, 3, 0.0, 0)
        assertEquals(TorrentStall.GETTING_INFO, w.observe(quiet, 1, 3, 0.0, 0))
    }

    @Test
    fun noDataWhenConnectedWithAFileList() {
        val w = watch()
        w.observe(0, 2, 5, 0.0, 100)
        assertEquals(TorrentStall.NO_DATA, w.observe(quiet, 2, 5, 0.0, 100))
    }

    @Test
    fun progressRestartsTheQuietPeriod() {
        val w = watch()
        w.observe(0, 2, 5, 0.0, 100)
        assertEquals(TorrentStall.NONE, w.observe(quiet - 1, 2, 5, 0.0, 200))
        assertEquals(TorrentStall.NONE, w.observe(quiet + 1, 2, 5, 0.0, 200))
        assertEquals(TorrentStall.NO_DATA, w.observe(quiet - 1 + quiet, 2, 5, 0.0, 200))
    }

    @Test
    fun downloadSpeedCountsAsProgress() {
        val w = watch()
        w.observe(0, 2, 5, 0.0, 100)
        assertEquals(TorrentStall.NONE, w.observe(quiet, 2, 5, 50_000.0, 100))
    }

    @Test
    fun closedTorrentIsNotAStall() {
        val w = watch()
        w.observe(0, 4, 0, 0.0, 0)
        assertEquals(TorrentStall.NONE, w.observe(quiet * 3, 4, 0, 0.0, 0))
    }
}
