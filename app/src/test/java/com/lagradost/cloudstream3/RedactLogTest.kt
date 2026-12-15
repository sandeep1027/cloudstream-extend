package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.torrin.redactLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactLogTest {

    @Test
    fun removesMagnetLinks() {
        val out = redactLog("failed to resolve magnet:?xt=urn:btih:ABCDEF0123456789ABCDEF0123456789ABCDEF01&dn=Some+Movie&tr=udp://t.example:80")
        assertEquals("failed to resolve magnet:<removed>", out)
    }

    @Test
    fun keepsTheHostButDropsPathAndSignedQuery() {
        val out = redactLog("requestdl failed: https://api.torbox.app/v1/api/torrents/requestdl?token=SECRET123&torrent_id=9")
        assertEquals("requestdl failed: https://api.torbox.app/<removed>", out)
    }

    @Test
    fun removesBearerStyleKeysAndEmailsAndAddresses() {
        val out = redactLog("key QWERTYUIOPASDFGHJKL1234567890 for me@example.com from 192.168.1.20")
        assertFalse(out.contains("QWERTYUIOP"))
        assertFalse(out.contains("me@example.com"))
        assertFalse(out.contains("192.168.1.20"))
    }

    @Test
    fun leavesOrdinaryMessagesAlone() {
        val msg = "torrent 12 completed but has no files (attempt 2 of 3)"
        assertEquals(msg, redactLog(msg))
        assertTrue(redactLog("com.lagradost.cloudstream3.torrin.TorBox failed").contains("TorBox"))
    }
}
