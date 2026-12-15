package com.lagradost.cloudstream3.ui.player

/** Why a local torrent that should be loading is not visibly getting anywhere. */
enum class TorrentStall {
    NONE,

    /** Not a single peer is connected, so nothing can arrive. */
    NO_PEERS,

    /** Peers are connected but the torrent's file list has not arrived yet. */
    GETTING_INFO,

    /** Peers are connected and the file list is known, but no data comes in. */
    NO_DATA,
}

/**
 * Watches one torrent over time, to tell a short pause from being stuck.
 * The idea is adapted from TorPlayer (https://github.com/sandeep1027/TorApp),
 * MIT License, Copyright (c) 2026 Torlink Android contributors.
 *
 * Nothing is reported until [quietMillis] have passed without progress, so a
 * slow start does not raise a false alarm.
 */
class TorrentStallWatch(private val quietMillis: Long = QUIET_MILLIS) {
    private var progress = -1L
    private var since = 0L
    private var started = false

    /**
     * @param stat the engine's state: 0 added, 1 getting info, 2 preload,
     * 3 working, 4 closed, 5 in db.
     * @param progress any byte counter that grows while data arrives.
     */
    fun observe(
        now: Long,
        stat: Int,
        activePeers: Int,
        downloadSpeed: Double,
        progress: Long,
    ): TorrentStall {
        if (!started || progress != this.progress || downloadSpeed > 0.0) {
            started = true
            this.progress = progress
            since = now
        }
        if (now - since < quietMillis) return TorrentStall.NONE
        return when {
            stat !in ADDED_STATE..WORKING_STATE -> TorrentStall.NONE
            activePeers <= 0 -> TorrentStall.NO_PEERS
            stat <= GETTING_INFO_STATE -> TorrentStall.GETTING_INFO
            else -> TorrentStall.NO_DATA
        }
    }

    companion object {
        const val QUIET_MILLIS = 12_000L
        private const val ADDED_STATE = 0
        private const val GETTING_INFO_STATE = 1
        private const val WORKING_STATE = 3
    }
}
