package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType

private const val MAX_RECOVERY_MS = 2L
private const val REBASE_THRESHOLD_MS = 20L
private const val MAX_LIFT_ADVANCE_MS = 20L
private const val PEAK_DECAY_MS = 1L
private const val MAX_DISPATCH_COST_MS = 40L
private const val MIN_HOLD_AFTER_DISPATCH_MS = 20L
private const val MIN_CONTACT_INTERVAL_MS = 40L
private const val MIN_REST_AFTER_DISPATCH_MS = 40L
private val pauseRangeMs = MIN_CONTACT_INTERVAL_MS.toFloat()..250f
private val tapCycle = listOf(ActionType.POINTER_MOVE, ActionType.POINTER_DOWN, ActionType.PAUSE,
        ActionType.POINTER_UP, ActionType.PAUSE)

// A series ends with a lift, without a trailing gap. Keep the ordinary per-tick
// waits for drags, live elements, staggered presses and mixed input.
internal fun isRepeatedTapSequence(sources: List<InputSource>): Boolean {
    val ticks = sources.firstOrNull()?.actions ?: return false
    if (ticks.size < 2 * tapCycle.size - 1 || (ticks.size + 1) % tapCycle.size != 0) return false
    return sources.all { source ->
        val actions = source.actions ?: return@all false
        if (source.type != InputSource.InputSourceType.POINTER || !isTouch(source.pointerType)
                || actions.size != ticks.size) return@all false

        actions.indices.all { i ->
            actions[i].matchesTick(tapCycle[i % tapCycle.size], ticks[i].duration)
        }
    }
}

private fun InputSource.Action.matchesTick(expected: ActionType, referenceMs: Float?): Boolean {
    if (type != expected) return false
    return when (expected) {
        ActionType.POINTER_MOVE -> isOriginViewport && duration == 0f
        ActionType.PAUSE -> referenceMs != null && referenceMs in pauseRangeMs && duration == referenceMs
        else -> button == 0
    }
}

/** One monotonic timeline per repeated tap sequence, in milliseconds. */
internal class TapClock {
    private var deadline = 0L
    private var started = false
    private var earliest = 0L
    private var remainingDelay = 0L
    private var peakCost = 0L
    private var pressed = false

    fun isContactTick(index: Int): Boolean {
        val type = tapCycle[index % tapCycle.size]
        return type == ActionType.POINTER_DOWN || type == ActionType.POINTER_UP
    }

    fun recordDispatch(index: Int, start: Long, ready: Long, end: Long) {
        pressed = tapCycle[index % tapCycle.size] == ActionType.POINTER_DOWN
        if (!started) {
            deadline = start
            started = true
        }
        val late = start - deadline
        if (late > REBASE_THRESHOLD_MS) {
            deadline = start
            remainingDelay = 0
        } else if (pressed) {
            // Recover small delays gradually instead of rushing the next press.
            remainingDelay = maxOf(0L, late - MAX_RECOVERY_MS)
        }

        // Retain the existing contact interval and also protect the entire
        // group after synchronous injection, even when it took longer than expected.
        val minimum = if (pressed) MIN_HOLD_AFTER_DISPATCH_MS else MIN_REST_AFTER_DISPATCH_MS
        earliest = maxOf(ready + MIN_CONTACT_INTERVAL_MS, end + minimum)

        // Decay the peak by one millisecond per tap so stalls age out.
        val previous = if (pressed) peakCost else peakCost - PEAK_DECAY_MS
        peakCost = maxOf(previous, end - start).coerceAtMost(MAX_DISPATCH_COST_MS)
    }

    fun remainingForTick(ticks: List<Tick>, index: Int, duration: Float, now: Long): Float {
        // A hold precedes a lift and, except on the final tap, a gap.
        val gap = if (pressed && duration > 0f) {
            ticks.getOrNull(index + 2)?.calculateTickDuration()
        } else null
        return remaining(duration, now, gap)
    }

    private fun liftAdvance(gap: Long): Long {
        // Allow 25% headroom for variation in the cost of a synchronous group.
        val budget = peakCost + peakCost / 4
        val shortfall = budget + MIN_REST_AFTER_DISPATCH_MS - gap
        return shortfall.coerceIn(0L, MAX_LIFT_ADVANCE_MS)
    }

    fun remaining(duration: Float, now: Long, followingGap: Float? = null): Float {
        if (duration == 0f) return 0f
        deadline += duration.toLong()
        val advance = if (pressed && followingGap != null) liftAdvance(followingGap.toLong()) else 0L
        val target = deadline + remainingDelay - advance
        return (maxOf(target, earliest) - now).coerceAtLeast(0L).toFloat()
    }
}
