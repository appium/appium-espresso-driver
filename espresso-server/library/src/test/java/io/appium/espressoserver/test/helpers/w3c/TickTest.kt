package io.appium.espressoserver.test.helpers.w3c

import org.junit.Assert.assertNull
import io.appium.espressoserver.lib.helpers.w3c.state.KeyIdentity
import org.junit.Test

import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.models.ActionObject
import io.appium.espressoserver.lib.helpers.w3c.models.Origin
import io.appium.espressoserver.lib.helpers.w3c.models.Tick
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.KEY_DOWN
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.KEY_UP
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.PAUSE
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.POINTER_DOWN
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.POINTER_MOVE
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType.KEY
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType.NONE
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType.POINTER
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType.TOUCH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

class TickTest {

    @Test
    fun `should calculate max duration as zero if no durations`() {
        val tick = Tick()
        tick.addAction(ActionObject())
        assertFloatEquals(tick.calculateTickDuration(), 0f)
    }

    @Test
    fun `should calculate the max duration`() {

        val valueOne = arrayOf(10F, 30F, 0F)
        val valueTwo = arrayOf(20F, 10F, 1F)
        val expectedMax = arrayOf(20F, 30F, 1F)

        for (i in valueOne.indices) {
            val tick = Tick()
            val actionObjectOne = ActionObject()
            actionObjectOne.type = NONE
            actionObjectOne.subType = PAUSE
            actionObjectOne.duration = valueOne[i]

            val actionObjectTwo = ActionObject()
            actionObjectTwo.type = POINTER
            actionObjectTwo.subType = POINTER_MOVE
            actionObjectTwo.duration = valueTwo[i]

            val actionObjectThree = ActionObject()
            actionObjectTwo.type = POINTER
            actionObjectTwo.subType = POINTER_MOVE

            tick.addAction(actionObjectOne)
            tick.addAction(actionObjectTwo)
            tick.addAction(actionObjectThree)

            assertFloatEquals(tick.calculateTickDuration(), expectedMax[i])
        }
    }

    @Test
    @Throws(AppiumException::class)
    fun `should add key to key input state when running key actions`() {
        val inputStateTable = InputStateTable()
        val tick = Tick()
        val sourceId = "something1"
        val actionObject = ActionObject(sourceId, KEY, null, 0)
        actionObject.subType = KEY_DOWN
        actionObject.value = "F"
        tick.addAction(actionObject)
        assertNull(inputStateTable.getInputState(sourceId))
        tick.dispatchAll(DummyW3CActionAdapter(), inputStateTable, tick.calculateTickDuration(), 0L)
        assertTrue(inputStateTable.getInputState(sourceId) is KeyInputState)
    }

    @Test
    @Throws(AppiumException::class)
    fun `should add pointer input state when running pointer actions`() {
        val inputStateTable = InputStateTable()
        val tick = Tick()
        val sourceId = "something2"
        val actionObject = ActionObject(sourceId, POINTER, null, 0)
        actionObject.subType = POINTER_DOWN
        actionObject.button = 0
        tick.addAction(actionObject)
        assertNull(inputStateTable.getInputState(sourceId))
        tick.dispatchAll(DummyW3CActionAdapter(), inputStateTable, tick.calculateTickDuration(), 0L)
        assertTrue(inputStateTable.getInputState(sourceId) is PointerInputState)
    }

    @Test
    @Throws(AppiumException::class)
    fun `should not affect input state when NONE event is dispatched`() {
        val inputStateTable = InputStateTable()
        val tick = Tick()
        val sourceId = "something3"
        val actionObject = ActionObject(sourceId, NONE, null, 0)
        tick.addAction(actionObject)
        assertNull(inputStateTable.getInputState(sourceId))
        tick.dispatchAll(DummyW3CActionAdapter(), inputStateTable, tick.calculateTickDuration(), 0L)
        assertNull(inputStateTable.getInputState(sourceId))
    }

    @Test
    @Throws(AppiumException::class)
    fun `should dispatch a sequence of key events`() {
        val inputStateTable = InputStateTable()
        val tick = Tick()
        val sourceId = "something4"
        var keyInputState = KeyInputState()
        keyInputState.pressed.add(KeyIdentity("g"))
        inputStateTable.addInputState(sourceId, keyInputState)
        val actionObjectOne = ActionObject(sourceId, KEY, null, 0)
        actionObjectOne.subType = KEY_DOWN
        actionObjectOne.value = "e"

        val actionObjectTwo = ActionObject(sourceId, KEY, null, 0)
        actionObjectTwo.subType = KEY_DOWN
        actionObjectTwo.value = "f"

        val actionObjectThree = ActionObject(sourceId, KEY, null, 0)
        actionObjectThree.subType = KEY_UP
        actionObjectThree.value = "g"

        val actionObjectFour = ActionObject(sourceId, KEY, null, 0)
        actionObjectFour.subType = KEY_DOWN
        actionObjectFour.value = "\uE008"

        tick.addAction(actionObjectOne)
        tick.addAction(actionObjectTwo)
        tick.addAction(actionObjectThree)
        tick.addAction(actionObjectFour)

        keyInputState = inputStateTable.getInputState(sourceId) as KeyInputState
        assertFalse(keyInputState.isPressed("e"))
        assertFalse(keyInputState.isPressed("f"))
        assertTrue(keyInputState.isPressed("g"))
        assertFalse(keyInputState.isShift)

        tick.dispatchAll(DummyW3CActionAdapter(), inputStateTable, tick.calculateTickDuration(), 0L)
        assertTrue(keyInputState.isPressed("e"))
        assertTrue(keyInputState.isPressed("f"))
        assertFalse(keyInputState.isPressed("g"))
        assertTrue(keyInputState.isShift)
    }

    @Test
    fun `should dispatch moves in source order using independent pointer states`() {
        val states = InputStateTable()
        val tick = Tick()
        val adapter = DummyW3CActionAdapter()
        for ((index, id) in listOf("first", "second").withIndex()) {
            states.addInputState(id, PointerInputState(TOUCH).apply {
                x = index.toFloat()
                addPressed(0)
            })
            tick.addAction(ActionObject(id, POINTER, null, 0).apply {
                subType = POINTER_MOVE
                pointer = TOUCH
                x = 10f + index
                y = 20f
                origin = Origin(Origin.VIEWPORT)
            })
        }

        tick.dispatchAll(adapter, states, tick.calculateTickDuration(), 0L)

        val moves = adapter.getPointerMoveEvents()
        assertEquals(listOf("first", "second"), moves.map { it.sourceId })
        assertEquals(listOf(0f, 1f), moves.map { it.currentX })
        assertEquals(listOf(10f, 11f), moves.map { it.x })
    }

    @Test
    @Throws(AppiumException::class)
    fun `should throw invalid cast if using same source ID but different type`() {
        val inputStateTable = InputStateTable()
        val tick = Tick()
        val sourceId = "something4"
        val pointerInputState = PointerInputState(TOUCH)
        inputStateTable.addInputState(sourceId, pointerInputState)

        // Depress the shift key
        val actionObjectTwo = ActionObject(sourceId, KEY, null, 0)
        actionObjectTwo.subType = KEY_DOWN

        // Construct pointer move event
        val actionObjectOne = ActionObject(sourceId, POINTER, null, 0)
        actionObjectOne.subType = POINTER_DOWN

        tick.addAction(actionObjectOne)
        tick.addAction(actionObjectTwo)

        try {
            tick.dispatchAll(DummyW3CActionAdapter(), inputStateTable, tick.calculateTickDuration(), 0L)
        } catch (e: InvalidArgumentException) {
            assertTrue(e.message!!.contains("Attempted to apply action of type"))
            return
        }

        fail("Should have called 'InvalidArgumentException'")
    }
}
