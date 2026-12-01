package com.sportscc.tv.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The app's motion, kept in one place. Rules (from emilkowalski/skills): only what changes state moves,
 * UI motion stays under 300 ms, exits are faster than entrances, never ease-in, and things you do all
 * the time (moving focus with the D-pad) barely move at all. Rare moments, like a prop hitting, may take longer.
 */
object Motion {
    /** Strong ease-out: for things entering, leaving, and responding to a press. */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    /** Strong ease-in-out: for things moving on screen (a ring or bar going to a new value). */
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    /** Rings and bars moving to a new value. */
    const val VALUE_MS = 220
    /** A prop hitting: the ring sweeping closed. */
    const val HIT_SWEEP_MS = 350
    /** A prop hitting: the green glow fading back. */
    const val HIT_GLOW_MS = 1200
    const val BANNER_IN_MS = 280
    const val BANNER_OUT_MS = 200
    const val TOOLBAR_IN_MS = 180
    const val TOOLBAR_OUT_MS = 140

    /** Android's "Remove animations" (animator duration scale 0). Then fades and color changes stay; movement goes. */
    fun reduced(context: Context): Boolean =
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)

    /** A value moving on screen, or an instant jump when motion is reduced. */
    fun <T> value(reduced: Boolean, ms: Int = VALUE_MS): AnimationSpec<T> = if (reduced) snap() else tween(ms, easing = EaseInOut)
}

/** True when the TV's "Remove animations" setting is on. Provided by [SccTheme]. */
val LocalReduceMotion = staticCompositionLocalOf { false }
