package com.example.ytclient.core.identity

import android.os.SystemClock
import android.util.Log
import com.example.ytclient.core.webpo.WebPoTokenProvider
import com.example.ytclient.youtube.bridge.YoutubeBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns "become a different anonymous visitor". Process-wide, because both the player and Settings
 * can ask for it and the identity itself is shared by every screen.
 *
 * What YouTube can recognise us by, other than the IP address, is the visitorData in the hidden
 * WebView's cookies and everything derived from it: the PO tokens bound to it and the Innertube
 * sessions carrying it. [reset] replaces all of that. It does not touch the library
 * (subscriptions, history, playlists) or settings, and it cannot change the IP address.
 *
 * NewPipeExtractor goes further and asks for a new visitorData on every /player call
 * (YoutubeStreamHelper.java, getVisionOsPlayerResponse). We can't cheaply do that: our visitorData
 * has to match the page BotGuard attests in (see SabrSessionIdentity), and that takes seconds.
 */
class IdentityManager(
    private val scope: CoroutineScope,
    private val webPoProvider: WebPoTokenProvider,
    private val bridge: () -> YoutubeBridge,
) {
    val detector = BlockDetector(SystemClock::elapsedRealtime)

    private val mutex = Mutex()

    private val _resetting = MutableStateFlow(false)
    val resetting: StateFlow<Boolean> = _resetting

    /** Goes up by one per completed reset; anything prefetched under an older value is stale. */
    private val _generation = MutableStateFlow(0)
    val generation: StateFlow<Int> = _generation

    /**
     * Drop the current identity and start a new one. Returns false if the old identity is gone but
     * YouTube could not be reached to start the new one yet (offline); the next video tries again.
     * Throws if the old identity could not be cleared.
     *
     * Runs in the app's scope: leaving the screen must not abandon it halfway.
     */
    suspend fun reset(): Boolean = scope.async {
        mutex.withLock {
            _resetting.value = true
            try {
                // The WebView first: the JS sessions take their visitorData from its page, so
                // clearing them first could rebuild one from the old page.
                val pageReady = webPoProvider.resetIdentity()
                bridge().resetIdentity()
                detector.onIdentityReset()
                _generation.update { it + 1 }
                Log.i(TAG, "identity reset (new page ready=$pageReady)")
                pageReady
            } finally {
                _resetting.value = false
            }
        }
    }.await()

    /** [reset], with the outcome as a message for the viewer. */
    suspend fun resetForViewer(): String = try {
        if (reset()) "New identity ready" else "Identity reset, but YouTube can't be reached"
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Log.w(TAG, "identity reset failed", t)
        "Couldn't reset the identity"
    }

    private companion object {
        const val TAG = "IdentityManager"
    }
}
