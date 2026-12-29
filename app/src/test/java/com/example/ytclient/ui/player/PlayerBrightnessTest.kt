package com.example.ytclient.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerBrightnessTest {

    @Test
    fun `curve endpoints and round trip`() {
        assertEquals(0f, PlayerBrightness.gammaToLinear(0f), 1e-4f)
        assertEquals(1f, PlayerBrightness.gammaToLinear(1f), 1e-3f)
        for (i in 0..20) {
            val g = i / 20f
            assertEquals(g, PlayerBrightness.linearToGamma(PlayerBrightness.gammaToLinear(g)), 1e-3f)
        }
    }

    @Test
    fun `curve is monotonic and spends the slider's lower half on the dark end`() {
        var prev = -1f
        for (i in 0..100) {
            val v = PlayerBrightness.gammaToLinear(i / 100f)
            assertTrue(v >= prev)
            prev = v
        }
        // Half the slider is well under half the light — the whole point of the perceptual curve.
        assertTrue(PlayerBrightness.gammaToLinear(0.5f) < 0.15f)
    }

    @Test
    fun `dim zone hands off from overlay to backlight`() {
        val z = PlayerBrightness.DIM_ZONE
        assertEquals(PlayerBrightness.MAX_DIM, PlayerBrightness.dimAlphaFor(0f), 1e-6f)
        assertEquals(0f, PlayerBrightness.dimAlphaFor(z), 1e-6f)
        assertEquals(0f, PlayerBrightness.backlightFor(z), 1e-6f)
        assertEquals(0f, PlayerBrightness.dimAlphaFor(1f), 1e-6f)
        assertEquals(1f, PlayerBrightness.backlightFor(1f), 1e-3f)
    }
}
