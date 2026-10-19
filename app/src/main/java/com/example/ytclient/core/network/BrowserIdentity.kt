package com.example.ytclient.core.network

/**
 * The ONE desktop-browser identity this app presents to YouTube wherever it claims to be a web
 * browser: the BotGuard WebView (attestation), the Innertube requests, and the SABR media POSTs.
 *
 * Why one: they used to be three different browsers — the WebView attested as Chrome 131, the JS
 * runtime's /player called as Chrome 125, and SABR media requests went out with OkHttp's default
 * `okhttp/4.12.0` (the WEB SABR profile had no user agent) while still sending a youtube.com
 * Origin/Referer. A client whose requests disagree about what it is is exactly what YouTube's
 * attestation is there to notice. VacuumTube#189 (2026, same status 2 → 3 SABR cutoff) moved past it
 * by making its client identity consistent; GrayJay sends a browser UA on its UMP POSTs
 * (YoutubeScript.js, fetchCombinedInitialHeaders → doPost).
 *
 * Why Chrome 125 specifically: youtubei.js 18.0.0 hardcodes `browser_version: '125.0.0.0'` in the
 * context of a locally generated session (dist/src/core/Session.js), which is how the JS runtime
 * builds its sessions — so any other version would disagree with the /player request's own body.
 *
 * Keep js-runtime/src/index.js's DESKTOP_UA identical to this string.
 */
object BrowserIdentity {
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
}
