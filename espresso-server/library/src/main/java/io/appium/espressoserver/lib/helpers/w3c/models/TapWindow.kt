package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType

private const val FIRST_INNER_TAP = 3 // Move, press and lead-in pause
private val pauseRangeMs = MIN_CONTACT_INTERVAL_MS.toFloat()..250f
internal val tapCycle = listOf(ActionType.POINTER_MOVE, ActionType.POINTER_DOWN, ActionType.PAUSE,
        ActionType.POINTER_UP, ActionType.PAUSE)

/** Only taps inside this range share a clock. Setup and release use ordinary ticks. */
internal class TapWindow(val indices: IntRange, val singleTapWithHolds: Boolean)

internal fun tapWindow(sources: List<InputSource>): TapWindow? {
    val first = sources.firstOrNull()?.actions ?: return null
    // Plain taps end on UP. With a stationary finger, its final UP follows
    // the gap after the last tap. Both patterns can have the same length.
    if (first.size < 2 * tapCycle.size - 1 || (first.size + 1) % tapCycle.size != 0) return null
    val sequences = sources.map { source ->
        if (source.type != InputSource.InputSourceType.POINTER || !isTouch(source.pointerType)) return null
        val actions = source.actions ?: return null
        if (actions.size != first.size) return null
        actions
    }

    val reference = sequences.firstOrNull { it.first().type == ActionType.PAUSE }
    if (reference == null) {
        if (!sequences.all { it.matchesCycles(first, first.indices) }) return null
        return TapWindow(first.indices, singleTapWithHolds = false)
    }

    val inner = FIRST_INNER_TAP until first.lastIndex
    if (first.lastIndex - FIRST_INNER_TAP < 2 * tapCycle.size) return null
    val (anchors, taps) = sequences.partition { it.first().type == ActionType.POINTER_MOVE }
    if (anchors.isEmpty() || !anchors.all { it.isStationaryContact(reference) }) return null
    if (!taps.all { it.matchesInnerTaps(reference, inner) }) return null
    return TapWindow(inner, singleTapWithHolds = taps.size == 1)
}

private fun List<InputSource.Action>.matchesCycles(taps: List<InputSource.Action>, range: IntRange) =
        range.all { i ->
            this[i].matchesTick(tapCycle[(i - range.first) % tapCycle.size], taps[i].duration)
        }

private fun List<InputSource.Action>.isStationaryContact(taps: List<InputSource.Action>) =
        first().matchesTick(ActionType.POINTER_MOVE, null) &&
                this[1].matchesTick(ActionType.POINTER_DOWN, null) &&
                last().matchesTick(ActionType.POINTER_UP, null) &&
                (2 until lastIndex).all { this[it].waitsFor(taps[it].duration) }

private fun List<InputSource.Action>.matchesInnerTaps(taps: List<InputSource.Action>, inner: IntRange) =
        this[0].waitsFor(null) && this[1].waitsFor(null) &&
                this[2].matchesTick(ActionType.PAUSE, taps[2].duration) && last().waitsFor(null) &&
                matchesCycles(taps, inner)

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
