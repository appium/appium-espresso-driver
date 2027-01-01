package io.appium.espressoserver.lib.helpers.w3c.models


import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.NotYetImplementedException
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.state.ActiveInputSources
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable

import io.appium.espressoserver.lib.helpers.w3c.processor.ActionsProcessor.processSourceActionSequence

/**
 * The algorithm for extracting an action sequence from a request takes the JSON Object representing
 * an action sequence, validates the input, and returns a data structure that is the transpose of
 * the input JSON, such that the actions to be performed in a single tick are grouped together
 *
 * (Defined in 17.3 of spec 'extract an action sequence')
 */
class ActionSequence @Throws(InvalidArgumentException::class, NotYetImplementedException::class)
constructor(actions: Actions, activeInputSources: ActiveInputSources,
            inputStateTable: InputStateTable) : Iterator<Tick> {

    private val ticks = arrayListOf<Tick>()
    private var tickCounter = 0
    internal var failedBeforeInjection = false
        private set
    private val timedTaps: Boolean
    private val newIds: List<String>

    init {
        val sources = actions.actions.orEmpty()
        val ids = sources.mapNotNull { it.id }
        if (ids.distinct().size != ids.size) {
            throw InvalidArgumentException("Each input source must have a unique id within a request")
        }
        newIds = ids.filterNot { activeInputSources.hasInputSource(it) }
        try {
            for (source in sources) {
                val items = processSourceActionSequence(source, activeInputSources, inputStateTable)
                for ((index, action) in items.withIndex()) {
                    if (action.origin.type == Origin.ELEMENT) {
                        actions.adapter?.requireElementExists(action.origin.elementId)
                    }
                    if (ticks.size == index) ticks.add(Tick())
                    ticks[index].addAction(action)
                }
            }
            timedTaps = isRepeatedTapSequence(sources)
        } catch (e: Exception) {
            // Extraction registers sources before validating every action in the request.
            discardNewSources(activeInputSources, inputStateTable)
            throw e
        }
    }

    internal fun discardNewSources(sources: ActiveInputSources, states: InputStateTable) {
        for (id in newIds) {
            sources.removeInputSource(id)
            states.removeInputState(id)
        }
    }

    override fun hasNext(): Boolean {
        return tickCounter < ticks.size
    }

    override fun next(): Tick {
        return ticks[tickCounter++]
    }

    /**
     * Call the dispatchAll algorithm defined in 17.4
     * @param adapter W3C ActionsPerformer adapter
     * @param inputStateTable Input states for this session
     * @throws AppiumException
     * @throws InterruptedException
     */
    @Throws(AppiumException::class, InterruptedException::class)
    fun dispatch(adapter: W3CActionAdapter, inputStateTable: InputStateTable) {
        adapter.bindState(inputStateTable)
        val initialCount = adapter.injectionCount
        val clock = if (timedTaps && inputStateTable.cancelList.isEmpty()) TapClock() else null
        for ((tickIndex, tick) in ticks.withIndex()) {
            val timeAtBeginningOfTick = adapter.tickTime()
            val tickDuration = tick.calculateTickDuration()

            // 1. Dispatch all of the events
            adapter.logger.info("Dispatching tick #${tickIndex + 1} of ${ticks.size}")
            try {
                tick.preparePointerTargets(adapter, inputStateTable)
            } catch (e: Exception) {
                failedBeforeInjection = adapter.injectionCount == initialCount
                throw e
            }
            if (clock != null && clock.isContactTick(tickIndex)) {
                val ready = adapter.dispatchTogether {
                    tick.dispatchAll(adapter, inputStateTable, tickDuration, timeAtBeginningOfTick)
                }
                clock.recordDispatch(tickIndex, timeAtBeginningOfTick, ready, adapter.tickTime())
                adapter.waitForUiThread()
                continue
            }
            var pending = tick.dispatchAll(adapter, inputStateTable, tickDuration, timeAtBeginningOfTick)

            // Interleave all sources on the UI thread, sharing one monotonic tick clock.
            // UiController processes the main queue while waiting for the next sample.
            while (pending.isNotEmpty()) {
                pending = pending.mapNotNull { sample ->
                    val result = sample.call()
                    result.perform()
                    result.next
                }
                if (pending.isNotEmpty()) {
                    val elapsed = adapter.tickTime()
                    // Give the UI queue a turn between injections, bounded by the tick deadline.
                    val remaining = tickDuration - (elapsed - timeAtBeginningOfTick)
                    val wait = minOf(adapter.pointerMoveIntervalDuration().toFloat(), remaining)
                    if (wait >= 1) adapter.sleep(wait)
                }
            }

            val now = adapter.tickTime()
            val remaining = if (clock != null) {
                // A hold is followed by a lift and, except on the last tap, a gap.
                val gap = ticks.getOrNull(tickIndex + 2)?.calculateTickDuration()
                clock.remaining(tickDuration, now, gap)
            } else {
                tickDuration - (now - timeAtBeginningOfTick)
            }
            if (remaining > 0) {
                adapter.logger.info("Wait for tick to finish for $remaining ms")
                adapter.sleep(remaining)
            }

            // 2.3 The UI thread is complete
            adapter.waitForUiThread()

        }
    }
}
