package io.appium.espressoserver.lib.helpers.w3c.models

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.NotYetImplementedException
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.processor.ActionsProcessor.processSourceActionSequence
import io.appium.espressoserver.lib.helpers.w3c.state.ActiveInputSources
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable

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
    private val window: TapWindow?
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
            window = tapWindow(sources)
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
        val taps = window?.takeIf { inputStateTable.cancelList.isEmpty() }
        val timeline = taps?.let { TapClock(it.singleTapWithHolds) }
        val tapIndices = taps?.indices ?: IntRange.EMPTY
        for ((index, tick) in ticks.withIndex()) {
            val clock = if (index in tapIndices) timeline else null
            val start = adapter.tickTime()
            val duration = tick.calculateTickDuration()
            if (clock == null) adapter.logger.info("Dispatching tick #${index + 1} of ${ticks.size}")
            try {
                tick.preparePointerTargets(adapter, inputStateTable)
            } catch (e: Exception) {
                failedBeforeInjection = adapter.injectionCount == initialCount
                throw e
            }

            val tapIndex = index - tapIndices.first
            if (clock != null && clock.isContactTick(tapIndex)) {
                // A tap group shares one synchronous injection boundary across all fingers.
                adapter.dispatchTogether {
                    tick.dispatchAll(adapter, inputStateTable, duration, start)
                }
                clock.recordDispatch(tapIndex, start, adapter.tickTime())
            } else {
                tick.dispatchWithSamples(adapter, inputStateTable, duration, start)
                // In a repeated tap sequence only unpressed viewport moves have zero duration here.
                if (clock != null && duration == 0f) continue

                val now = adapter.tickTime()
                val remaining = clock?.remainingForTick(ticks, index, duration, now)
                        ?: (duration - (now - start))
                if (remaining > 0) {
                    if (clock == null) adapter.logger.info("Wait for tick to finish for $remaining ms")
                    adapter.sleep(remaining)
                }
            }
            adapter.waitForUiThread()
        }
    }
}
