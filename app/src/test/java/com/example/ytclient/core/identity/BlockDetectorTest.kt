package com.example.ytclient.core.identity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockDetectorTest {

    private var clock = 1_000L
    private val detector = BlockDetector { clock }

    private fun forbidden() = detector.onSignal(BlockSignal.MEDIA_FORBIDDEN)
    private fun botCheck() = detector.onSignal(BlockSignal.BOT_CHECK)

    @Test
    fun `a single 403 is an expired url, not a block`() {
        assertNull(forbidden())
    }

    @Test
    fun `a second 403 soon after suggests a reset`() {
        forbidden()
        clock += 60_000
        assertEquals(BlockAdvice.RESET_IDENTITY, forbidden())
    }

    @Test
    fun `403s far apart never add up`() {
        repeat(5) {
            assertNull(forbidden())
            clock += BlockDetector.FORBIDDEN_WINDOW_MS + 1
        }
    }

    @Test
    fun `a bot check suggests a reset at once`() {
        assertEquals(BlockAdvice.RESET_IDENTITY, botCheck())
    }

    @Test
    fun `stays quiet after a suggestion, then may suggest again`() {
        botCheck()
        clock += BlockDetector.QUIET_MS - 1
        assertNull(botCheck())
        clock += 1
        assertEquals(BlockAdvice.RESET_IDENTITY, botCheck())
    }

    @Test
    fun `still blocked after a reset points at the network, once`() {
        botCheck()
        detector.onIdentityReset()
        clock += 5_000
        assertEquals(BlockAdvice.CHANGE_NETWORK, botCheck())
        clock += 5_000
        assertNull(botCheck())
    }

    @Test
    fun `403s from before a reset do not count after it`() {
        forbidden()
        detector.onIdentityReset()
        assertNull(forbidden())
        assertEquals(BlockAdvice.CHANGE_NETWORK, forbidden())
    }

    @Test
    fun `an old reset no longer changes the advice`() {
        detector.onIdentityReset()
        clock += BlockDetector.RECENT_RESET_MS
        assertEquals(BlockAdvice.RESET_IDENTITY, botCheck())
    }

    @Test
    fun `recognises the bot check in several languages`() {
        assertTrue(BlockDetector.isBotCheck("LOGIN_REQUIRED", "Sign in to confirm you’re not a bot"))
        assertTrue(BlockDetector.isBotCheck("LOGIN_REQUIRED", "Log in om te bevestigen dat je geen bot bent"))
        assertTrue(BlockDetector.isBotCheck("LOGIN_REQUIRED", "Connectez-vous pour confirmer que vous n'êtes pas un robot"))
    }

    @Test
    fun `other unavailable videos are not bot checks`() {
        assertFalse(BlockDetector.isBotCheck("LOGIN_REQUIRED", "Sign in to confirm your age"))
        assertFalse(BlockDetector.isBotCheck("LOGIN_REQUIRED", "This is a private video"))
        assertFalse(BlockDetector.isBotCheck("UNPLAYABLE", "The uploader has blocked bots in your country"))
        assertFalse(BlockDetector.isBotCheck("OK", null))
        assertFalse(BlockDetector.isBotCheck(null, null))
    }
}
