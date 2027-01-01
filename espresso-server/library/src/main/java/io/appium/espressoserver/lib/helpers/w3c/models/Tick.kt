package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.BaseDispatchResult
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.PointerDispatch
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState
import java.util.concurrent.Callable

class Tick : Iterable<ActionObject> {
    private val tickActions: MutableList<ActionObject> = ArrayList()
    fun addAction(action: ActionObject) {
        tickActions.add(action)
    }

    override fun iterator(): Iterator<ActionObject> = tickActions.iterator()

    fun calculateTickDuration(): Float = maxOfOrNull { action ->
        when (action.subType) {
            InputSource.ActionType.PAUSE -> action.duration
            InputSource.ActionType.POINTER_MOVE -> action.duration.takeIf { action.type == InputSourceType.POINTER }
            else -> null
        } ?: 0f
    } ?: 0f

    // Resolve at the start of this tick, before any of its sources can change
    // the pressed state or queue a DOWN. Earlier ticks may have moved the view.
    internal fun prepareMoves(adapter: W3CActionAdapter, states: InputStateTable) {
        for (action in this) {
            val state = when (action.subType) {
                InputSource.ActionType.POINTER_MOVE -> states.getOrCreateInputState(action.id!!, action) as PointerInputState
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
        var pending = mapNotNull { action ->
            action.dispatch(adapter, states, duration, start)?.performSample()
        }
        while (pending.isNotEmpty()) {
            val remaining = duration - (adapter.tickTime() - start)
            val wait = minOf(adapter.pointerMoveIntervalDuration().toFloat(), remaining)
            if (wait >= 1) adapter.sleep(wait)
            pending = pending.mapNotNull { it.performSample() }
        }
    }

    private fun Callable<BaseDispatchResult>.performSample(): Callable<BaseDispatchResult>? {
        val sample = call()
        sample.perform()
        return sample.next
    }
}
