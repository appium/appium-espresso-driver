package io.appium.espressoserver.test.helpers.w3c

import io.appium.espressoserver.lib.helpers.w3c.state.KeyIdentity
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.getGlobalKeyState
import org.junit.Assert
import org.junit.Before
import org.junit.Test

class KeyInputStateTest {
    private var keyInputStateOne: KeyInputState? = null
    private var keyInputStateTwo: KeyInputState? = null

    @Before
    fun before() {
        keyInputStateOne = KeyInputState()
        keyInputStateTwo = KeyInputState()
    }

    @Test
    fun shouldSetAltToTrueIfJustOneIsTrue() {
        keyInputStateOne!!.pressed.add(KeyIdentity(NormalizedKeys.ALT))
        val keyInputStates = arrayOf(keyInputStateOne, keyInputStateTwo)
        val aggregateKeyInputState = getGlobalKeyState(listOfNotNull(*keyInputStates))
        Assert.assertTrue(aggregateKeyInputState.isAlt)
    }

    @Test
    fun shouldSetAltToFalseIfAllAreFalse() {
        val keyInputStates = arrayOf(keyInputStateOne, keyInputStateTwo)
        val aggregateKeyInputState = getGlobalKeyState(listOfNotNull(*keyInputStates))
        Assert.assertFalse(aggregateKeyInputState.isAlt)
    }

    @Test
    fun shouldTestSeveralKeyStates() {
        keyInputStateOne!!.pressed.add(KeyIdentity(NormalizedKeys.ALT))
        keyInputStateOne!!.pressed.add(KeyIdentity(NormalizedKeys.CONTROL))
        keyInputStateTwo!!.pressed.add(KeyIdentity(NormalizedKeys.CONTROL))
        keyInputStateTwo!!.pressed.add(KeyIdentity(NormalizedKeys.META))
        val keyInputStates = arrayOf(keyInputStateOne, keyInputStateTwo)
        val aggregateKeyInputState = getGlobalKeyState(listOfNotNull(*keyInputStates))
        Assert.assertTrue(aggregateKeyInputState.isAlt)
        Assert.assertTrue(aggregateKeyInputState.isCtrl)
        Assert.assertFalse(aggregateKeyInputState.isShift)
        Assert.assertTrue(aggregateKeyInputState.isMeta)
    }

    @Test
    fun shouldCombinePressed() {
        keyInputStateOne!!.pressed.add(KeyIdentity("a"))
        keyInputStateOne!!.pressed.add(KeyIdentity("b"))
        keyInputStateOne!!.pressed.add(KeyIdentity("c"))
        keyInputStateOne!!.pressed.add(KeyIdentity("d"))
        keyInputStateTwo!!.pressed.add(KeyIdentity("d"))
        keyInputStateTwo!!.pressed.add(KeyIdentity("e"))
        keyInputStateTwo!!.pressed.add(KeyIdentity("f"))
        val keyInputStates = arrayOf(keyInputStateOne, keyInputStateTwo)
        val aggregateKeyInputState = getGlobalKeyState(listOfNotNull(*keyInputStates))
        Assert.assertTrue(aggregateKeyInputState.isPressed("a"))
        Assert.assertTrue(aggregateKeyInputState.isPressed("b"))
        Assert.assertTrue(aggregateKeyInputState.isPressed("c"))
        Assert.assertTrue(aggregateKeyInputState.isPressed("d"))
        Assert.assertTrue(aggregateKeyInputState.isPressed("e"))
        Assert.assertTrue(aggregateKeyInputState.isPressed("f"))
        Assert.assertFalse(aggregateKeyInputState.isPressed("g"))
    }
}