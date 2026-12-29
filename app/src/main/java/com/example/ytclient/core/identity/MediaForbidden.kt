package com.example.ytclient.core.identity

import android.os.SystemClock

/**
 * Remembers the last HTTP 403 from the media servers, recorded where the requests are made.
 *
 * By the time a playback failure reaches PlayerViewModel the status code is often gone: the DASH
 * path retries a 403 for long enough that the 25 s stall watchdog can fire first (no exception at
 * all), and the SABR pump reports a generic failure. So the view model asks here instead.
 */
object MediaForbidden {

    @Volatile private var lastAtMs = NONE

    fun record() {
        lastAtMs = SystemClock.elapsedRealtime()
    }

    /** True if a 403 happened in the last [withinMs]; clears it, so one 403 is counted once. */
    @Synchronized
    fun consumeRecent(withinMs: Long): Boolean {
        val at = lastAtMs
        if (at == NONE) return false
        lastAtMs = NONE
        return SystemClock.elapsedRealtime() - at <= withinMs
    }

    private const val NONE = -1L
}
