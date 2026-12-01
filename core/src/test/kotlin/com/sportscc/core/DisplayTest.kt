package com.sportscc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The worst-case data the prop rows and clock pills have to survive. */
class DisplayTest {
    private val def = StatDef("passYds", "Passing yards", "Pass Yds", emptyList())
    private fun over(line: Double, now: Double) = PropProgress(Prop("passYds", line), def, now)
    private fun under(line: Double, now: Double) = PropProgress(Prop("passYds", line, Prop.Side.UNDER), def, now)

    @Test
    fun liveProps() {
        // Allen, from the design: 31 of 39.5 rush yds is chasing, the ring 78% full with the number in it.
        over(39.5, 31.0).look(GameState.IN).let {
            assertEquals(Tone.CHASE, it.tone)
            assertEquals(31 / 39.5, it.ring, 1e-9)
            assertFalse(it.check)
            assertEquals("31", it.center)
            assertNull(it.status)
            assertEquals("Chasing · 31", it.fallback)
        }
        over(249.5, 262.0).look(GameState.IN).let {
            assertEquals(Tone.WIN, it.tone); assertTrue(it.check); assertEquals(1.0, it.ring, 0.0); assertEquals("HIT at 262", it.status)
        }
        under(0.5, 0.0).look(GameState.IN).let { assertEquals(Tone.WIN, it.tone); assertEquals("Holding · 0 so far", it.fallback) }
        under(0.5, 1.0).look(GameState.IN).let { assertEquals(Tone.LOSE, it.tone); assertEquals("BUSTED at 1", it.status) }
    }

    @Test
    fun farPastTheLineStopsTheRing() {
        over(249.5, 412.0).look(GameState.IN).let { assertEquals(1.0, it.ring, 0.0); assertEquals("HIT at 412", it.status) }
        over(249.5, 412.0).look(GameState.POST).let { assertEquals(1.0, it.ring, 0.0); assertEquals("WON at 412", it.status) }
    }

    @Test
    fun beforeKickoffIsNeutralNotLosing() {
        over(74.5, 0.0).look(GameState.PRE).let {
            assertTrue(it.notStarted); assertEquals(Tone.NEUTRAL, it.tone); assertEquals(0.0, it.ring, 0.0); assertEquals("–", it.center)
        }
    }

    @Test
    fun pushIsNeutral() {
        over(3.0, 3.0).look(GameState.POST).let { assertEquals(Tone.NEUTRAL, it.tone); assertEquals("PUSH", it.status); assertFalse(it.check) }
        over(3.5, 2.0).look(GameState.POST).let { assertEquals(Tone.LOSE, it.tone); assertEquals("LOST at 2", it.status) }
    }

    @Test
    fun negativeValuesKeepAnEmptyRing() {
        over(10.0, -1.2).look(GameState.IN).let { assertEquals(0.0, it.ring, 0.0); assertEquals("-1.2", it.center) }
    }

    @Test
    fun legTones() {
        assertEquals(Tone.WIN, LegStatus.WON.tone())
        assertEquals(Tone.CHASE, LegStatus.LIVE_WINNING.tone())
        assertEquals(Tone.LOSE, LegStatus.LIVE_LOSING.tone())
        assertEquals(Tone.NEUTRAL, LegStatus.PUSH.tone())
    }

    @Test
    fun clockPill() {
        assertEquals("3rd 8:42", Clock.short("8:42 - 3rd"))
        assertEquals("OT 3:12", Clock.short("3:12 - OT"))
        assertEquals("2nd 45.3", Clock.short("45.3 - 2nd"))
        assertEquals("Final OT", Clock.short("Final/OT"))
        assertEquals("Final", Clock.short("Final"))
        assertEquals("Delayed", Clock.short("Delayed"))
        assertEquals("Top 5th", Clock.short("Top 5th"))
        assertEquals("Halftime", Clock.short(" Halftime "))
    }
}
