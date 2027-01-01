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
    val keyEvent = getKeyEvent(dispatcherAdapter, actionObject.value!!, inputState)
    val identity = keyEvent.identity
    if (down) {
        keyEvent.isRepeat = !inputState.pressed.add(identity)
    } else {
        inputState.pressed.remove(identity)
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
            dispatcherAdapter.keyUp(keyEvent)
            inputStateTable.forgetRelease(actionObject)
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

fun dispatchKeyDown(adapter: W3CActionAdapter, action: ActionObject,
                    state: KeyInputState, table: InputStateTable) =
        dispatchKeyEvent(adapter, action, state, table, down = true)

fun dispatchKeyUp(adapter: W3CActionAdapter, action: ActionObject,
                  state: KeyInputState, table: InputStateTable) =
        dispatchKeyEvent(adapter, action, state, table, down = false)

internal fun getKeyEvent(adapter: W3CActionAdapter, rawKey: String, state: KeyInputState) =
        W3CKeyEvent(state).apply {
            key = KeyNormalizer.toNormalizedKey(rawKey)
            location = getLocation(rawKey)
            keyCode = adapter.getKeyCode(key, location)
        }
