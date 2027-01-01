package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType

private const val MAX_RECOVERY_MS = 2L
private const val REBASE_THRESHOLD_MS = 20L
private const val MAX_LIFT_ADVANCE_MS = 20L
private const val PEAK_DECAY_MS = 1L
private const val MAX_DISPATCH_COST_MS = 40L
internal const val MIN_CONTACT_INTERVAL_MS = 40L

/** One monotonic timeline per repeated tap sequence, in milliseconds. */
internal class TapClock(private val singleTapWithHolds: Boolean = false) {
    private var deadline = 0L
    private var started = false
    private var earliestContact = 0L
    private var carriedDelay = 0L
    private var peakDispatchCost = 0L
    private var pressed = false

    fun isContactTick(index: Int): Boolean {
        val type = tapCycle[index % tapCycle.size]
        return type == ActionType.POINTER_DOWN || type == ActionType.POINTER_UP
    }

    fun recordDispatch(index: Int, start: Long, end: Long) {
        pressed = tapCycle[index % tapCycle.size] == ActionType.POINTER_DOWN
        if (!started) {
            deadline = start
            started = true
        }
        val late = start - deadline
        if (late > REBASE_THRESHOLD_MS) {
            deadline = start
            carriedDelay = 0
        } else if (pressed) {
            // Recover small delays gradually instead of rushing the next press.
            carriedDelay = maxOf(0L, late - MAX_RECOVERY_MS)
        }

        // A single additional pointer has no inter-finger skew. Its synchronous
        // return can include a whole frame of idling after the app got the event.
        // Give the input a full interval from dispatch plus half an interval
        // after return. Groups still need the full floor after the last finger.
        earliestContact = if (singleTapWithHolds) {
            maxOf(start + MIN_CONTACT_INTERVAL_MS, end + MIN_CONTACT_INTERVAL_MS / 2)
        } else end + MIN_CONTACT_INTERVAL_MS

        // Decay the peak by one millisecond per tap so stalls age out.
        val previous = if (pressed) peakDispatchCost else peakDispatchCost - PEAK_DECAY_MS
        peakDispatchCost = maxOf(previous, end - start).coerceAtMost(MAX_DISPATCH_COST_MS)
    }

    fun remainingForTick(ticks: List<Tick>, index: Int, duration: Float, now: Long): Float {
        // A hold precedes a lift and, except on the final tap, a gap.
        val gap = if (pressed && index + tapCycle.size < ticks.size) {
            ticks[index + 2].calculateTickDuration()
        } else null
        return remaining(duration, now, gap)
    }

    private fun liftAdvance(gap: Long): Long {
        // Allow 25% headroom for variation in the cost of a synchronous group.
        val budget = peakDispatchCost + peakDispatchCost / 4
        val shortfall = budget + MIN_CONTACT_INTERVAL_MS - gap
        return shortfall.coerceIn(0L, MAX_LIFT_ADVANCE_MS)
    }

    fun remaining(duration: Float, now: Long, followingGap: Float? = null): Float {
        if (duration == 0f) return 0f
        deadline += duration.toLong()
        val advance = if (pressed && followingGap != null) {
            val gap = followingGap.toLong()
            val limit = if (singleTapWithHolds) maxOf(0L, (duration.toLong() - gap) / 2) else MAX_LIFT_ADVANCE_MS
            minOf(liftAdvance(gap), limit)
        } else 0L
        val target = deadline + carriedDelay - advance
        return (maxOf(target, earliestContact) - now).coerceAtLeast(0L).toFloat()
    }
}
