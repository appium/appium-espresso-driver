package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.DispatchSample
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.PointerDispatch
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState

class Tick : Iterable<ActionObject> {
    private val tickActions: MutableList<ActionObject> = ArrayList()
    fun addAction(action: ActionObject) {
        tickActions.add(action)
    }

    override fun iterator(): Iterator<ActionObject> = tickActions.iterator()

    /** Pauses, pointer moves and wheel scrolls contribute to the duration of a tick. */
    fun calculateTickDuration(): Float = maxOfOrNull { action ->
        when (action.subType) {
            InputSource.ActionType.PAUSE, InputSource.ActionType.SCROLL -> action.duration
            InputSource.ActionType.POINTER_MOVE -> action.duration.takeIf { action.type == InputSourceType.POINTER }
            else -> null
        } ?: 0f
    } ?: 0f

    // Resolve at the start of this tick, before any of its sources can change
    // the pressed state or queue a DOWN. Earlier ticks may have moved the view.
    internal fun preparePointerTargets(adapter: W3CActionAdapter, states: InputStateTable) {
        for (action in this) {
            val state = when (action.subType) {
                InputSource.ActionType.POINTER_DOWN -> {
                    // A previous move may now be in another pane. Validate before this
                    // tick sends any events, without interrupting a held contact.
                    val pointer = states.getOrCreateInputState(action.id!!, action) as PointerInputState
                    if (!pointer.hasPressedButtons()) {
                        PointerDispatch.requireInViewport(adapter, pointer.x, pointer.y)
                    }
                    continue
                }
                InputSource.ActionType.POINTER_MOVE -> states.getOrCreateInputState(action.id!!, action) as PointerInputState
                InputSource.ActionType.SCROLL -> null
                else -> continue
            }
            action.moveTarget = PointerDispatch.resolveTarget(adapter, action, state)
        }
    }

    internal fun dispatchAll(
        adapter: W3CActionAdapter,
        states: InputStateTable,
        duration: Float,
        start: Long = adapter.tickTime()
    ) {
        // Run the first sample in source order. A later DOWN must see the
        // coordinates and contact properties of an earlier instant MOVE.
        val firstSample = adapter.tickTime()
        var pending = mapNotNull { action ->
            if (action.subType != InputSource.ActionType.POINTER_MOVE && action.subType != InputSource.ActionType.PAUSE) {
                adapter.flushPointerMoves()
            }
            action.dispatch(adapter, states, duration, start)?.performSample(firstSample)
        }
        adapter.flushPointerMoves()
        while (pending.isNotEmpty()) {
            val remaining = duration - (adapter.tickTime() - start)
            val wait = minOf(adapter.pointerMoveIntervalDuration().toFloat(), remaining)
            if (wait >= 1) adapter.sleep(wait)
            val now = adapter.tickTime()
            pending = pending.mapNotNull { it.performSample(now) }
            adapter.flushPointerMoves()
        }
    }

    private fun DispatchSample.performSample(now: Long): DispatchSample? {
        val sample = sampleAt(now)
        sample.perform()
        return sample.next
    }
}
