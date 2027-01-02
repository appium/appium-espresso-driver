package io.appium.espressoserver.lib.helpers.w3c.state

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.KeyNormalizer
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.getLocation
import io.appium.espressoserver.lib.helpers.w3c.models.ActionObject
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType
import io.appium.espressoserver.lib.helpers.w3c.models.isTouch
import java.util.*

/**
 * Keep the state of all active input sources
 *
 * (defined in 17.1 of spec)
 */
class InputStateTable {
    /** Session storage owned by the adapter. Never retain a request controller here. */
    internal var adapterState: Any? = null
    private val stateTable: MutableMap<String, InputState> = HashMap()
    val cancelList: MutableList<ActionObject> = ArrayList()

    internal fun removeInputState(id: String) {
        stateTable.remove(id)
        cancelList.removeAll { it.id == id }
    }

    fun addInputState(id: String, inputState: InputState) {
        stateTable[id] = inputState
    }

    fun getInputState(id: String): InputState? {
        return stateTable[id]
    }

    fun getOrCreateInputState(sourceId: String, actionObject: ActionObject): InputState? {
        getInputState(sourceId)?.let { return it }
        val state = when (actionObject.type) {
            InputSourceType.KEY -> KeyInputState()
            InputSourceType.POINTER -> PointerInputState(actionObject.pointer)
            else -> return null
        }
        addInputState(sourceId, state)
        return state
    }

    internal fun forgetKeyRelease(sourceId: String, key: KeyIdentity) {
        cancelList.removeAll { action ->
            if (action.id != sourceId || action.type != InputSourceType.KEY) return@removeAll false
            val raw = requireNotNull(action.value)
            KeyNormalizer.toNormalizedKey(raw) == key.value && (getLocation(raw) == 2) == key.right
        }
    }

    internal fun forgetRelease(action: ActionObject) {
        cancelList.removeAll { it.id == action.id && it.button == action.button && it.value == action.value }
    }

    fun addActionToCancel(actionObject: ActionObject) {
        forgetRelease(actionObject)
        // All logical buttons on a finger share the contact established by its first DOWN.
        if (isTouch(actionObject.pointer)) {
            cancelList.firstOrNull { it.id == actionObject.id }?.let {
                actionObject.touchProperties = it.touchProperties
            }
        }
        cancelList.add(actionObject)
    }

    internal fun clearPressedPointer(id: String) {
        (stateTable[id] as? PointerInputState)?.clearPressed()
        cancelList.removeAll { it.id == id }
    }

    /** Android cancels the gesture of all fingers together. A mouse is sent as a finger. */
    internal fun clearPressedPointers(touchOnly: Boolean = false) {
        cancelList.removeAll { action ->
            val state = stateTable[action.id]
            state is PointerInputState && (!touchOnly || isTouch(state.type))
        }
        stateTable.values.filterIsInstance<PointerInputState>()
                .filter { !touchOnly || isTouch(it.type) }
                .forEach { it.clearPressed() }
    }

    val globalKeyInputState: KeyInputState
        get() {
            val keyInputStates: MutableList<KeyInputState> = ArrayList()
            for ((_, inputState) in stateTable) {
                if (inputState is KeyInputState) {
                    keyInputStates.add(inputState)
                }
            }
            return getGlobalKeyState(keyInputStates)
        }

    /**
     * Do the release actions to undo everything
     * @param adapter W3C Action adapter
     * @param timeAtBeginningOfTick When did the tick begin
     * @throws AppiumException
     */
    @Throws(AppiumException::class)
    fun undoAll(adapter: W3CActionAdapter, timeAtBeginningOfTick: Long) {
        // 2-3: Dispatch tick actions with arguments undo actions and duration 0 in reverse order
        adapter.bindState(this)
        // A rejected UP must not strand the remaining keys or fingers.
        var failure: Exception? = null
        fun attempt(release: () -> Unit) {
            try {
                release()
            } catch (e: Exception) {
                val first = failure
                if (first == null) failure = e else first.addSuppressed(e)
            }
        }
        for (action in cancelList.reversed()) {
            attempt { action.dispatch(adapter, this, 0f, timeAtBeginningOfTick) }
        }
        // Successful releases remove themselves. Only failed key releases need a retry.
        failure?.let {
            clearPressedPointers()
            attempt { adapter.cancelPressedTouches() }
            throw it
        }
    }

    companion object {
        private val inputStateTables: MutableMap<String, InputStateTable> = HashMap()

        /**
         * Get the global input states for a given session
         * @param sessionId ID of the session
         * @return
         */
        @Synchronized
        fun getInputStateTableOfSession(sessionId: String): InputStateTable {
            var globalInputStateTable = inputStateTables[sessionId]
            if (globalInputStateTable == null) {
                inputStateTables[sessionId] = InputStateTable()
                globalInputStateTable = inputStateTables[sessionId]
            }
            return globalInputStateTable!!
        }

        /** End the Android stream without tapping, even when no activity is in the foreground. */
        internal fun endSession(sessionId: String, createAdapter: () -> W3CActionAdapter) {
            ActiveInputSources.reset(sessionId)
            val state = synchronized(this) { inputStateTables.remove(sessionId) } ?: return
            val adapter = createAdapter()
            adapter.bindState(state)
            adapter.cancelPressedTouches()
            state.clearPressedPointers()
            state.undoAll(adapter, System.currentTimeMillis())
        }

        /** Drops all input states of the session, for Release Actions. */
        @Synchronized
        internal fun reset(sessionId: String) {
            inputStateTables.remove(sessionId)
        }
    }
}