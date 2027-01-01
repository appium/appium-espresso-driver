package io.appium.espressoserver.lib.helpers.w3c.dispatcher

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.KeyNormalizer
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.getLocation
import io.appium.espressoserver.lib.helpers.w3c.models.ActionObject
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

/**
 * Implement key dispatch events (https://www.w3.org/TR/webdriver/#keyboard-actions)
 */
@Throws(AppiumException::class)
private fun dispatchKeyEvent(dispatcherAdapter: W3CActionAdapter,
                             actionObject: ActionObject,
                             inputState: KeyInputState,
                             inputStateTable: InputStateTable,
                             down: Boolean) {
    val sourceId = requireNotNull(actionObject.id)
    val rawKey = requireNotNull(actionObject.value)
    val keyEvent = getKeyEvent(dispatcherAdapter, rawKey, sourceId)
    if (down) {
        keyEvent.isRepeat = !inputState.pressed.add(keyEvent.identity)
    } else {
        // Prefer the requested side. A lone modifier also answers to its normalized alias.
        val requested = keyEvent.identity
        if (!inputState.pressed.remove(requested)) {
            val other = requested.copy(right = !requested.right)
            if (!inputState.pressed.remove(other)) return
            keyEvent.location = if (other.right) 2 else 1
            keyEvent.keyCode = dispatcherAdapter.getKeyCode(keyEvent.key, keyEvent.location)
        }
    }
    keyEvent.metaState = inputState.toMetaState()

    dispatcherAdapter.logger.info(String.format(
            "Dispatching '%s' event on input source with id %s with properties '%s'",
            if (down) "keyDown" else "keyUp", actionObject.id, keyEvent.logMessage()
    ))

    // Must lock the dispatcherAdapter in-case other threads are also using it
    dispatcherAdapter.lockAdapter()
    try {
        if (down) {

            // 12: Append action object with subtype property changed to 'keyUp' to cancel list
            val cancelActionObject = ActionObject(actionObject)
            cancelActionObject.subType = InputSource.ActionType.KEY_UP
            inputStateTable.addActionToCancel(cancelActionObject)

            // 13: Call implementation specific key-down event
            dispatcherAdapter.keyDown(keyEvent)
        } else {
            // 13: Call implementation specific key-up event
            try {
                dispatcherAdapter.keyUp(keyEvent)
            } catch (e: Exception) {
                // Keep the logical key and its queued release until Android accepts the UP.
                inputState.pressed.add(keyEvent.identity)
                throw e
            }
            inputStateTable.forgetKeyRelease(sourceId, keyEvent.identity)
        }
    } finally {
        dispatcherAdapter.unlockAdapter()
    }

    // Log the updated keyboard state
    dispatcherAdapter.logger.info(String.format(
            "Current state of key input source with id: %s",
            inputState.logMessage()
    ))
}

/** Presses or repeats a key and queues its matching release. */
fun dispatchKeyDown(adapter: W3CActionAdapter, action: ActionObject,
                    state: KeyInputState, table: InputStateTable) =
        dispatchKeyEvent(adapter, action, state, table, down = true)

/** Releases a held key on this keyboard, ignoring unmatched releases. */
fun dispatchKeyUp(adapter: W3CActionAdapter, action: ActionObject,
                  state: KeyInputState, table: InputStateTable) =
        dispatchKeyEvent(adapter, action, state, table, down = false)

internal fun getKeyEvent(adapter: W3CActionAdapter, rawKey: String, sourceId: String) =
        W3CKeyEvent(sourceId).apply {
            key = KeyNormalizer.toNormalizedKey(rawKey)
            location = getLocation(rawKey)
            keyCode = adapter.getKeyCode(key, location)
        }
