package com.speedreader.app.domain.rsvp

import kotlin.math.roundToLong

/**
 * Monotonic millisecond time source for RSVP playback.
 *
 * Production uses [System.nanoTime]-based monotonic time so that wall-clock changes never
 * lengthen or shorten a display group. Tests inject a virtual clock.
 */
fun interface RsvpClock {
    fun nowMs(): Long

    companion object {
        val Monotonic: RsvpClock = RsvpClock { System.nanoTime() / 1_000_000L }
    }
}

/** The playback-relevant timing settings. A change rescales the leftover time of the active group. */
internal data class RsvpTimingSettings(
    val wpm: Int,
    val smartPauseLevel: String,
    val longWordDelay: Boolean,
    val paragraphDelayLevel: String
)

/** Identity of the group that is currently displayed. A change means a genuinely new group. */
internal data class RsvpGroupContentKey(
    val documentGeneration: Int,
    val startIndex: Int,
    val endExclusiveIndex: Int,
    val chunkMode: String
)

/**
 * Remaining-duration model for the active RSVP group.
 *
 * The model deliberately has no coroutines so that it can be driven by a virtual clock. The
 * playback loop owns it and calls [startSegment] once before every display wait:
 *
 * - cache-only plan updates and other interruptions do not restart the group; the already
 *   elapsed time is subtracted instead, so the total display time never grows;
 * - pausing freezes the leftover time, so resuming much later continues with that budget;
 * - a WPM/timing change keeps the reader's position inside the group and rescales the leftover
 *   time to the new duration instead of restarting it or skipping the group;
 * - a different group always starts with its own full duration.
 */
internal class RsvpGroupTiming(private val clock: RsvpClock) {

    // stop/start are invoked from the UI thread (pause, seek, settings) while the playback loop
    // runs on Dispatchers.Default, so every mutation of the leftover-time state is serialised on
    // this instance. The locking scope never contains a suspension point.

    private var contentKey: Any? = null
    private var timingKey: Any? = null
    private var durationMs: Long = 0L
    private var remainingMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var segmentRunning: Boolean = false

    /** Returns the leftover display time that must still be waited for, and starts a new segment. */
    @Synchronized
    fun startSegment(contentKey: Any, timingKey: Any, fullDurationMs: Long): Long {
        val duration = fullDurationMs.coerceAtLeast(0L)
        if (this.contentKey != contentKey) {
            this.contentKey = contentKey
            this.timingKey = timingKey
            durationMs = duration
            remainingMs = duration
        } else {
            freezeSegment()
            if (this.timingKey != timingKey) {
                // Keep the position reached inside the group, but express it in the new timing.
                val fraction = if (durationMs <= 0L) 0.0 else remainingMs.toDouble() / durationMs
                remainingMs = (duration * fraction.coerceIn(0.0, 1.0)).roundToLong()
                this.timingKey = timingKey
            }
            durationMs = duration
            remainingMs = remainingMs.coerceIn(0L, duration)
        }
        segmentStartMs = clock.nowMs()
        segmentRunning = true
        return remainingMs
    }

    /** Freezes the running segment and returns the leftover display time. Repeated calls are safe. */
    @Synchronized
    fun freezeSegment(): Long {
        if (segmentRunning) {
            val now = clock.nowMs()
            val consumed = (now - segmentStartMs).coerceIn(0L, remainingMs)
            remainingMs -= consumed
            segmentStartMs = now
            segmentRunning = false
        }
        return remainingMs
    }

    /** Forgets the active group so the next one starts with its full duration (seek, document change). */
    @Synchronized
    fun reset() {
        contentKey = null
        timingKey = null
        durationMs = 0L
        remainingMs = 0L
        segmentStartMs = 0L
        segmentRunning = false
    }

    /** Leftover display time of the active group without consuming elapsed time. */
    @Synchronized
    fun remainingMs(): Long = if (segmentRunning) {
        (remainingMs - (clock.nowMs() - segmentStartMs)).coerceIn(0L, remainingMs)
    } else {
        remainingMs
    }
}
