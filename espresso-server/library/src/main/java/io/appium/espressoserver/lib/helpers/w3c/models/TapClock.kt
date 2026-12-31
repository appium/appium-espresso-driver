package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType

private const val MAX_CATCH_UP_MS = 20L
private val pauseRangeMs = 40f..250f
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

/** Charge synchronous input and UI processing to the current hold or gap. */
internal class TapClock {
    private var deadline = 0L
    private var phaseStart = 0L

    fun beginTick(index: Int, now: Long) {
        val type = tapCycle[index % tapCycle.size]
        if (type == ActionType.POINTER_DOWN || type == ActionType.POINTER_UP) {
            phaseStart = now
            if (index == 1) deadline = now
        }
    }

    fun remaining(duration: Float, now: Long): Float {
        if (duration == 0f) return 0f
        val phaseMs = duration.toLong()
        // Re-anchor if a whole phase was missed. Recover smaller delays gradually
        // so a late UI callback cannot eliminate the next hold or gap.
        if (phaseStart - deadline >= phaseMs) deadline = phaseStart
        deadline += phaseMs
        val earliest = phaseStart + phaseMs - MAX_CATCH_UP_MS
        return (maxOf(deadline, earliest) - now).toFloat()
    }
}
