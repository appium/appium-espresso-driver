package io.appium.espressoserver.test.helpers.w3c

import io.appium.espressoserver.lib.helpers.w3c.state.KeyIdentity
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.KeyNormalizer
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.dispatchKeyDown
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.dispatchKeyUp
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.getKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.models.ActionObject
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyDispatchTest {
    @Test
    @Throws(AppiumException::class)
    fun shouldToggleAltIfAltPassedToBlankKeyState() {
        val adapter = DummyW3CActionAdapter()
        val inputStateTable = InputStateTable()
        val id = "keyboard"
        val alt = "\uE00A"
        val actionObject = ActionObject(id, InputSourceType.KEY, InputSource.ActionType.KEY_DOWN, 0)
        actionObject.value = alt
        val keyInputState = KeyInputState()
        assertFalse(keyInputState.isAlt)
        assertFalse(keyInputState.isCtrl)
        val cancelList = inputStateTable.cancelList
        assertTrue(cancelList.isEmpty())
        dispatchKeyDown(adapter, actionObject, keyInputState, inputStateTable)
        assertEquals(cancelList.size, 1)
        val cancelObject = cancelList[0]
        assertEquals(cancelObject.subType, InputSource.ActionType.KEY_UP)
        assertEquals(cancelObject.value, alt)
        assertTrue(keyInputState.isAlt)
        assertFalse(keyInputState.isCtrl)
    }

    @Test
    @Throws(AppiumException::class)
    fun shouldAddKeysToKeyPressedState() {
        val adapter = DummyW3CActionAdapter()
        val inputStateTable = InputStateTable()
        val id = "keyboard"
        val value = "F"
        val actionObject = ActionObject(id, InputSourceType.KEY, InputSource.ActionType.KEY_DOWN, 0)
        actionObject.value = value
        val keyInputState = KeyInputState()
        assertFalse(keyInputState.isPressed(value))
        dispatchKeyDown(adapter, actionObject, keyInputState, inputStateTable)
        assertTrue(keyInputState.isPressed(value))
    }

    @Test
    @Throws(AppiumException::class)
    fun sendsTheMappedKeyToTheAdapter() {
        val events = mutableListOf<W3CKeyEvent>()
        val adapter = object : DummyW3CActionAdapter() {
            override fun keyDown(keyDownEvent: W3CKeyEvent) {
                events.add(keyDownEvent)
            }
        }
        val state = KeyInputState()
        val table = InputStateTable()
        val action = ActionObject("keyboard", InputSourceType.KEY, InputSource.ActionType.KEY_DOWN, 0)
        action.value = "F"
        dispatchKeyDown(adapter, action, state, table)
        val event = events.single()
        assertEquals("F", event.key)
        assertEquals(adapter.getKeyCode("F", 0), event.keyCode)
        assertTrue(event.source === state)
    }

    @Test
    fun unknownKeyHasStandardLocation() {
        val adapter = DummyW3CActionAdapter()
        val event = getKeyEvent(adapter, "\uFFFF", KeyInputState())
        assertEquals(0, event.location)
    }

    @Test
    @Throws(AppiumException::class)
    fun shouldReleaseAltOnAltKeyUp() {
        val adapter = DummyW3CActionAdapter()
        val inputStateTable = InputStateTable()
        val id = "keyboard"
        val alt = "\uE00A"
        val actionObject = ActionObject(id, InputSourceType.KEY, InputSource.ActionType.KEY_DOWN, 0)
        actionObject.value = alt
        val keyInputState = KeyInputState()
        keyInputState.pressed.add(KeyIdentity(NormalizedKeys.ALT))
        keyInputState.pressed.add(KeyIdentity(NormalizedKeys.CONTROL))
        assertTrue(keyInputState.isAlt)
        assertTrue(keyInputState.isCtrl)
        dispatchKeyUp(adapter, actionObject, keyInputState, inputStateTable)
        assertFalse(keyInputState.isAlt)
        assertTrue(keyInputState.isCtrl)
    }

    @Test
    @Throws(AppiumException::class)
    fun shouldAddAndRemoveKeysFromKeyPressedState() {
        val adapter = DummyW3CActionAdapter()
        val inputStateTable = InputStateTable()
        val id = "keyboard"
        val value = "~"
        val actionObject = ActionObject(id, InputSourceType.KEY, InputSource.ActionType.KEY_DOWN, 0)
        actionObject.value = value
        val keyInputState = KeyInputState()
        assertFalse(keyInputState.isPressed(value))

        // Press down a key and check that it's pressed
        dispatchKeyDown(adapter, actionObject, keyInputState, inputStateTable)
        assertTrue(keyInputState.isPressed(value))

        // Release a key and check that it's not pressed
        dispatchKeyUp(adapter, actionObject, keyInputState, inputStateTable)
        assertFalse(keyInputState.isPressed(value))
    }

    @Test
    @Throws(AppiumException::class)
    fun shouldNormalizeKeys() {
        val normalizedKey = KeyNormalizer.toNormalizedKey("\uE008")
        assertEquals(normalizedKey, NormalizedKeys.SHIFT)
    }
}