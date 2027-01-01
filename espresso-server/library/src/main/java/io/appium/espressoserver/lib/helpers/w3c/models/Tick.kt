package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.BaseDispatchResult
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.PointerDispatch
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState
import java.util.*
import java.util.concurrent.Callable

class Tick : Iterator<ActionObject> {
    private val tickActions: MutableList<ActionObject> = ArrayList()
    private var actionCounter = 0
    fun addAction(action: ActionObject) {
        tickActions.add(action)
    }

    override fun hasNext(): Boolean {
        return actionCounter < tickActions.size
    }

    override fun next(): ActionObject {
        return tickActions[actionCounter++]
    }

    /**
     * Get max tick duration for a tick
     * @return Max tick duration
     */
    fun calculateTickDuration(): Float {
        var maxDuration = 0f
        for (actionObject in tickActions) {
            var currDuration = 0.0f
            val type = actionObject.type
            val duration = actionObject.duration
            val subType = actionObject.subType
            if (duration != null && (subType === InputSource.ActionType.PAUSE || subType == InputSource.ActionType.SCROLL
                            || type === InputSourceType.POINTER && subType === InputSource.ActionType.POINTER_MOVE)) {
                currDuration = duration
            }
            if (currDuration > maxDuration) {
                maxDuration = currDuration
            }
        }
        return maxDuration
    }

    // Resolve at the start of this tick, before any of its sources can change
    // the pressed state or queue a DOWN. Earlier ticks may have moved the view.
    internal fun preparePointerTargets(adapter: W3CActionAdapter, states: InputStateTable) {
        for (action in tickActions) {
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

    /** Interleave moves and scrolls on the UI thread until all sources finish this tick. */
    internal fun dispatchWithSamples(adapter: W3CActionAdapter, states: InputStateTable,
                                     duration: Float, start: Long) {
        var pending = dispatchAll(adapter, states, duration, start)
        while (pending.isNotEmpty()) {
            pending = pending.mapNotNull { sample ->
                val result = sample.call()
                result.perform()
                result.next
            }
            if (pending.isEmpty()) return

            // Give the UI queue a turn between samples without extending the tick.
            val remaining = duration - (adapter.tickTime() - start)
            val wait = minOf(adapter.pointerMoveIntervalDuration().toFloat(), remaining)
            if (wait >= 1) adapter.sleep(wait)
        }
    }

    @Throws(AppiumException::class)
    fun dispatchAll(adapter: W3CActionAdapter, inputStateTable: InputStateTable, tickDuration: Float, timeAtBeginningOfTick: Long = adapter.tickTime()): List<Callable<BaseDispatchResult>> {
        val asyncOperations: MutableList<Callable<BaseDispatchResult>> = ArrayList()
        for (actionObject in tickActions) {
            // 2. Run algorithm with arguments source id, action object, device state and tick duration
            val dispatchResult = actionObject.dispatch(adapter,
                    inputStateTable, tickDuration, timeAtBeginningOfTick)

            // If it's an async operation, add it to the list
            dispatchResult?.let { asyncOperations.add(it) }
        }
        return asyncOperations
    }
}