package com.example.ytclient.core.identity

/** Something YouTube did that suggests it is refusing this client, as opposed to this video. */
enum class BlockSignal {
    /** Playback failed on an HTTP 403 for the media itself. Once is normal (an expired URL). */
    MEDIA_FORBIDDEN,

    /** `/player` answered "Sign in to confirm you're not a bot". Never normal. */
    BOT_CHECK,
}

/** What to suggest to the viewer. */
enum class BlockAdvice {
    /** A new anonymous identity may help. */
    RESET_IDENTITY,

    /** We already have a new identity and are still refused, so the IP address is the likelier cause. */
    CHANGE_NETWORK,
}

/**
 * Decides when refusals add up to "YouTube is probably blocking us", and what to suggest.
 *
 * - One 403 is not a signal: media URLs expire, and the player's own retry fetches fresh ones. Two
 *   playback failures on a 403 within [FORBIDDEN_WINDOW_MS] are, because the second one hit URLs
 *   that were only just issued.
 * - A bot check is a signal on its own.
 * - After a reset the advice changes. NewPipeExtractor treats the bot check as a block on the IP
 *   address (YoutubeStreamExtractor.java, checkPlayabilityStatus: "YouTube probably temporarily
 *   blocked anonymous watch access with this IP"), and no new identity fixes that, so suggesting a
 *   second reset right after the first would just send the viewer round in circles.
 * - At most one suggestion per [QUIET_MS], whatever the viewer did with it.
 *
 * Process-wide (owned by [IdentityManager]) and thread-safe: signals arrive from the main thread,
 * IO coroutines and the SABR pump thread. [now] must be monotonic.
 */
class BlockDetector(private val now: () -> Long) {

    private val forbiddenAt = ArrayDeque<Long>()
    private var quietUntil = Long.MIN_VALUE
    private var lastResetAt: Long? = null

    /** Record [signal]; returns what to suggest right now, or null to stay quiet. */
    @Synchronized
    fun onSignal(signal: BlockSignal): BlockAdvice? {
        val t = now()
        if (signal == BlockSignal.MEDIA_FORBIDDEN) {
            forbiddenAt.addLast(t)
            while (t - forbiddenAt.first() > FORBIDDEN_WINDOW_MS) forbiddenAt.removeFirst()
            if (forbiddenAt.size < FORBIDDEN_THRESHOLD) return null
        }
        if (t < quietUntil) return null
        quietUntil = t + QUIET_MS
        forbiddenAt.clear()
        val resetAt = lastResetAt
        return if (resetAt != null && t - resetAt < RECENT_RESET_MS) {
            BlockAdvice.CHANGE_NETWORK
        } else {
            BlockAdvice.RESET_IDENTITY
        }
    }

    /** A reset completed: refusals seen so far belong to the old identity. */
    @Synchronized
    fun onIdentityReset() {
        lastResetAt = now()
        quietUntil = Long.MIN_VALUE
        forbiddenAt.clear()
    }

    companion object {
        const val FORBIDDEN_THRESHOLD = 2
        const val FORBIDDEN_WINDOW_MS = 5 * 60_000L
        const val QUIET_MS = 30 * 60_000L
        const val RECENT_RESET_MS = 60 * 60_000L

        // `reason` is localised (the runtime sends the device language). This matches the word in
        // English, Dutch, German, French, Spanish and other languages that borrow "bot"/"robot";
        // elsewhere a bot check goes unrecognised and only repeated 403s trigger the suggestion.
        private val BOT_WORD = Regex("""\bbots?\b|\brob[oô]""", RegexOption.IGNORE_CASE)

        /**
         * Is this `playabilityStatus` the bot check? LOGIN_REQUIRED alone is not enough: private
         * and age-restricted videos use it too, and a new identity does nothing for those.
         */
        fun isBotCheck(status: String?, reason: String?): Boolean =
            status.equals("LOGIN_REQUIRED", ignoreCase = true) &&
                reason != null && BOT_WORD.containsMatchIn(reason)
    }
}
