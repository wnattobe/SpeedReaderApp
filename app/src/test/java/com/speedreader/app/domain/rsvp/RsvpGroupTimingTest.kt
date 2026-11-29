package com.speedreader.app.domain.rsvp

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure remaining-duration model tests; no coroutines and no real time. */
class RsvpGroupTimingTest {

    private var now = 0L
    private val timing = RsvpGroupTiming(RsvpClock { now })

    private val settingsA = RsvpTimingSettings(300, "Normal", true, "Normal")
    private val settingsB = RsvpTimingSettings(600, "Normal", true, "Normal")

    private val groupA = RsvpGroupContentKey(1, 0, 1, "Tek Kelime")
    private val groupB = RsvpGroupContentKey(1, 1, 2, "Tek Kelime")

    @Test
    fun freshGroupStartsWithItsFullDuration() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
        assertEquals(200L, timing.remainingMs())
    }

    @Test
    fun frozenRemainderIsNotConsumedWhilePaused() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
        now = 120L
        assertEquals(80L, timing.freezeSegment())

        // Idle time while paused must not shorten the group.
        now = 60_000L
        assertEquals(80L, timing.remainingMs())
        assertEquals(80L, timing.startSegment(groupA, settingsA, 200L))
    }

    @Test
    fun repeatedInterruptionsNeverExtendTheDisplayedDuration() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))

        now = 50L
        assertEquals(150L, timing.freezeSegment())
        assertEquals(150L, timing.startSegment(groupA, settingsA, 200L))

        now = 90L
        assertEquals(110L, timing.freezeSegment())
        assertEquals(110L, timing.startSegment(groupA, settingsA, 200L))

        now = 199L
        assertEquals(1L, timing.freezeSegment())

        // 1 ms left: resuming keeps it and a further millisecond completes the group.
        now = 200L
        assertEquals(1L, timing.startSegment(groupA, settingsA, 200L))
        now = 201L
        assertEquals(0L, timing.freezeSegment())
    }

    @Test
    fun timingChangeRescalesTheLeftoverTimeInsteadOfRestarting() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
        now = 150L

        // 50 ms (25%) left at 300 WPM; the same position at 600 WPM is 25 ms.
        assertEquals(25L, timing.startSegment(groupA, settingsB, 100L))
        assertEquals(25L, timing.remainingMs())
    }

    @Test
    fun differentGroupAlwaysStartsFromItsOwnFullDuration() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
        now = 150L
        assertEquals(200L, timing.startSegment(groupB, settingsA, 200L))
    }

    @Test
    fun freezeClampsOverrunAndIsIdempotent() {
        assertEquals(120L, timing.startSegment(groupA, settingsA, 120L))
        now = 5_000L
        assertEquals(0L, timing.freezeSegment())
        assertEquals(0L, timing.freezeSegment())
        assertEquals(0L, timing.remainingMs())
    }

    @Test
    fun resetForgetsTheActiveGroup() {
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
        now = 100L
        timing.reset()
        assertEquals(200L, timing.startSegment(groupA, settingsA, 200L))
    }
}
