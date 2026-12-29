package com.example.ytclient.ui.player

import android.content.Context
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * The fullscreen brightness swipe's model: one slider [level] in [0, 1] that drives two things.
 *
 *  - Top part ([DIM_ZONE]..1): the window's backlight override
 *    (`WindowManager.LayoutParams.screenBrightness`), through the same perceptual curve the system's
 *    own quick-settings slider uses. That override is LINEAR in light output, and perceived brightness
 *    is roughly logarithmic, so driving it 1:1 from the swipe (what we used to do) put nearly all of
 *    the visible change into the last few percent at the dark end. [gammaToLinear] is AOSP's
 *    `BrightnessUtils.convertGammaToLinearFloat` (HLG curve, constants R/A/B/C) with min/max = 0/1,
 *    so equal swipe distances now look like equal steps, same as the system slider.
 *  - Bottom part (0..[DIM_ZONE]): backlight stays at its minimum and a black layer over the video
 *    fades in instead, up to [MAX_DIM]. A backlight override of 0 is only the panel's minimum, not
 *    dark — which is why GrayJay goes much darker: by default it never touches the backlight at all
 *    and dims with a black overlay of alpha `1 - factor` (FutoVideoPlayer.kt,
 *    `gestureControl.onBrightnessAdjusted` → `_overlay_brightness.setBackgroundColor(...)`, read
 *    2026-12-29 from gitlab.futo.org/videostreaming/grayjay master). We combine both so the top of the
 *    range keeps real backlight control and the bottom still goes past the panel's minimum.
 *
 * [level] is process-wide rather than per-player: a new video builds a new PlayerBox, and when the
 * value lived in that composable's `remember` it reset (re-read from the system setting) on every
 * video. It is deliberately NOT persisted to disk — a very dark level set in bed shouldn't greet you
 * the next afternoon — so it lasts until the app process ends. `null` = never adjusted this session,
 * so the system's own brightness is left alone.
 */
internal object PlayerBrightness {

    /** Slider fraction at the bottom that is handled by the overlay instead of the backlight. */
    const val DIM_ZONE = 0.25f

    /** Overlay alpha at level 0. Not 1.0: a fully black picture is indistinguishable from "broken". */
    const val MAX_DIM = 0.9f

    var level: Float? = null

    /** Backlight override (linear, 0..1) for [level]. */
    fun backlightFor(level: Float): Float {
        if (level <= DIM_ZONE) return 0f
        return gammaToLinear((level - DIM_ZONE) / (1f - DIM_ZONE))
    }

    /** Black-overlay alpha for [level]; 0 above [DIM_ZONE]. */
    fun dimAlphaFor(level: Float): Float {
        if (level >= DIM_ZONE) return 0f
        return MAX_DIM * (DIM_ZONE - level) / DIM_ZONE
    }

    /**
     * Starting slider position the first time the user swipes: the system's current brightness
     * mapped back through the curve, so the first swipe moves from where the screen actually is.
     * `screen_brightness_float` (API 30+) is the linear value the system slider writes; older devices
     * only have the 0..255 int. With auto-brightness on this is the last manual value, not the live
     * one — good enough as a starting point.
     */
    fun levelFromSystem(context: Context): Float {
        val linear = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                android.provider.Settings.System.getFloat(context.contentResolver, "screen_brightness_float")
            } else {
                android.provider.Settings.System.getInt(
                    context.contentResolver,
                    android.provider.Settings.System.SCREEN_BRIGHTNESS,
                ) / 255f
            }
        }.getOrDefault(0.5f).coerceIn(0f, 1f)
        return DIM_ZONE + linearToGamma(linear) * (1f - DIM_ZONE)
    }

    // AOSP BrightnessUtils HLG constants.
    private const val R = 0.5f
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    internal fun gammaToLinear(v: Float): Float {
        val x = v.coerceIn(0f, 1f)
        val ret = if (x <= R) (x / R) * (x / R) else exp((x - C) / A) + B
        return (ret.coerceIn(0f, 12f) / 12f)
    }

    internal fun linearToGamma(v: Float): Float {
        val n = v.coerceIn(0f, 1f) * 12f
        val ret = if (n <= 1f) sqrt(n) * R else A * ln(n - B) + C
        return ret.coerceIn(0f, 1f)
    }
}
