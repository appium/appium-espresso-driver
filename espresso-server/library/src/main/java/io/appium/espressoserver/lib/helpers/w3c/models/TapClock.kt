package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType

private const val MAX_RECOVERY_MS = 2L
private const val REBASE_THRESHOLD_MS = 20L
private const val MAX_LIFT_ADVANCE_MS = 20L
private const val PEAK_DECAY_MS = 1L
private const val MAX_DISPATCH_COST_MS = 40L
private const val MIN_CONTACT_INTERVAL_MS = 40L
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

private const val FIRST_TAP = 3 // Initial move, press and lead-in pause

/** Only the inner taps use shared deadlines. Setup and release use ordinary ticks. */
internal class TapWindow(val indices: IntRange, val singleTapWithHolds: Boolean)

internal fun tapWindow(sources: List<InputSource>): TapWindow? {
    val actions = sources.firstOrNull()?.actions ?: return null
    if (isRepeatedTapSequence(sources)) return TapWindow(actions.indices, false)

    val count = actions.lastIndex - FIRST_TAP
    if (sources.size < 2 || count < 2 * tapCycle.size || count % tapCycle.size != 0) return null
    val taps = sources.firstOrNull { it.actions?.firstOrNull()?.type == ActionType.PAUSE }
            ?.actions ?: return null
    if (taps.size != actions.size) return null

    var tappingSources = 0
    for (source in sources) {
        val items = source.actions ?: return null
        if (source.type != InputSource.InputSourceType.POINTER || !isTouch(source.pointerType)
                || items.size != taps.size) return null
        if (items.first().type == ActionType.POINTER_MOVE) {
            if (!items.isStationaryContact(taps)) return null
        } else {
            if (!items.matchesInnerTaps(taps)) return null
            tappingSources++
        }
    }
    if (tappingSources == sources.size) return null
    return TapWindow(FIRST_TAP until taps.lastIndex, tappingSources == 1)
}

private fun List<InputSource.Action>.isStationaryContact(taps: List<InputSource.Action>) =
        first().matchesTick(ActionType.POINTER_MOVE, null) &&
                this[1].matchesTick(ActionType.POINTER_DOWN, null) &&
                last().matchesTick(ActionType.POINTER_UP, null) &&
                (2 until lastIndex).all { this[it].waitsFor(taps[it].duration) }

private fun List<InputSource.Action>.matchesInnerTaps(taps: List<InputSource.Action>) =
        this[0].waitsFor(null) && this[1].waitsFor(null) &&
                this[2].matchesTick(ActionType.PAUSE, taps[2].duration) && last().waitsFor(null) &&
                (FIRST_TAP until lastIndex).all { i ->
                    this[i].matchesTick(tapCycle[(i - FIRST_TAP) % tapCycle.size], taps[i].duration)
                }

private fun InputSource.Action.waitsFor(tickMs: Float?): Boolean =
        type == ActionType.PAUSE && (duration == null || duration == 0f || duration == tickMs)

private fun InputSource.Action.matchesTick(expected: ActionType, referenceMs: Float?): Boolean {
    if (type != expected) return false
    return when (expected) {
        ActionType.POINTER_MOVE -> isOriginViewport && duration == 0f
        ActionType.PAUSE -> referenceMs != null && referenceMs in pauseRangeMs && duration == referenceMs
        else -> button == 0
    }
}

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
