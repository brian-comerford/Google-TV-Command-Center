package com.sportscc.core

/**
 * How a prop, leg or bet should read on screen: passing (green), losing (orange), still chasing (light grey)
 * or neutral (grey: not started, push, void). The TV maps each to a palette color.
 */
enum class Tone { WIN, LOSE, CHASE, NEUTRAL }

/**
 * Everything a prop row draws, worked out here so the odd cases (before kickoff, pushes, far past the line)
 * are tested in one place.
 */
data class PropLook(
    val tone: Tone,
    /** 0..1 of the ring to fill. Stops at 1 however far past the line the stat goes. */
    val ring: Double,
    /** A check in the ring instead of the number (the bet is won). */
    val check: Boolean,
    /** The number inside the ring when there's no check ("–" before the game). */
    val center: String,
    /** A decided status ("HIT at 262", "PUSH"); null while it's still live and undecided. */
    val status: String?,
    /** What to say when [status] is null and there's no pace yet ("Chasing · 31"). */
    val fallback: String,
    /** The game hasn't started: show the start time instead of any status. */
    val notStarted: Boolean,
)

fun PropProgress.look(state: GameState?): PropLook {
    val over = prop.side == Prop.Side.OVER
    val n = StatFormat.number(current)
    if (state == GameState.PRE) {
        return PropLook(Tone.NEUTRAL, 0.0, check = false, center = "–", status = null, fallback = "Not started", notStarted = true)
    }
    val fallback = if (over) "Chasing · $n" else "Holding · $n so far"
    if (state == GameState.POST) {
        return when {
            current == prop.line -> PropLook(Tone.NEUTRAL, 1.0, false, n, "PUSH", fallback, false)
            winning -> PropLook(Tone.WIN, 1.0, true, n, "WON at $n", fallback, false)
            else -> PropLook(Tone.LOSE, fraction, false, n, "LOST at $n", fallback, false)
        }
    }
    return when {
        over && winning -> PropLook(Tone.WIN, 1.0, true, n, "HIT at $n", fallback, false)
        over -> PropLook(Tone.CHASE, fraction, false, n, null, fallback, false)
        winning -> PropLook(Tone.WIN, fraction, false, n, null, fallback, false) // an under still holding
        else -> PropLook(Tone.LOSE, 1.0, false, n, "BUSTED at $n", fallback, false)
    }
}

/** A parlay or bet leg's tone, matching the TV's colors. */
fun LegStatus.tone(): Tone = when (this) {
    LegStatus.WON -> Tone.WIN
    LegStatus.LIVE_WINNING -> Tone.CHASE
    LegStatus.LOST, LegStatus.LIVE_LOSING -> Tone.LOSE
    LegStatus.PUSH, LegStatus.PENDING -> Tone.NEUTRAL
}

object Clock {
    /** Past this many legs the parlay's step slider turns into slivers, so the tile shows only "6 of 10 hit". */
    const val MAX_LEG_DOTS = 8

    /**
     * ESPN's short status, tidied for the clock pill: "8:42 - 3rd" → "3rd 8:42", "Final/OT" → "Final OT".
     * Anything else ("Halftime", "Delayed", "Top 5th") passes through.
     */
    fun short(detail: String): String {
        val d = detail.trim()
        Regex("""^(\d{1,2}:\d{2}|\d{1,2}\.\d)\s*-\s*(.+)$""").matchEntire(d)?.let { m ->
            return "${m.groupValues[2]} ${m.groupValues[1]}"
        }
        return d.replace("/", " ")
    }
}
