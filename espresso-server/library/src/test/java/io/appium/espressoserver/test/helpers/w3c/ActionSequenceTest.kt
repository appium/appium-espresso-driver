package io.appium.espressoserver.test.helpers.w3c

import com.google.gson.Gson

import org.junit.Test

import java.io.IOException
import java.util.concurrent.ExecutionException

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.NotYetImplementedException
import io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.models.*
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.state.ActiveInputSources
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState

import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.KEY_DOWN
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.KEY_UP
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.PAUSE
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.POINTER_DOWN
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.ActionType.POINTER_MOVE
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType.KEY
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.InputSourceType.POINTER
import io.appium.espressoserver.test.assets.readAssetFile
import org.junit.Assert.*
import org.junit.Ignore

class ActionSequenceTest {

    private fun taps(id: String, count: Int, gap: Int = 55): InputSource {
        val items = mutableListOf<InputSource.Action>()
        repeat(count) { i ->
            if (i > 0) items += InputSource.Action().apply { type = PAUSE; duration = gap.toFloat() }
            items += InputSource.Action().apply {
                type = POINTER_MOVE
                duration = 0f
                x = 10f
                y = 20f
            }
            items += InputSource.Action().apply { type = POINTER_DOWN }
            items += InputSource.Action().apply { type = PAUSE; duration = 70f }
            items += InputSource.Action().apply { type = ActionType.POINTER_UP }
        }
        return InputSource(POINTER, id, null, items)
    }

    private open class TimedAdapter : DummyW3CActionAdapter() {
        var now = 0L
        override fun tickTime() = now
        override fun sleep(duration: Float) { now += duration.toLong() }
    }

    @Test
    fun timedTapsInsideAStationaryHold() {
        fun pause(ms: Float? = null) = InputSource.Action().apply { type = PAUSE; duration = ms }
        val anchor = taps("held", 1)
        val single = anchor.actions!!
        anchor.actions = single.take(2) + List(11) { pause() } + single.last()
        val tap = taps("tap", 2, 40)
        tap.actions = listOf(pause(), pause(), pause(200f)) + tap.actions!! + listOf(pause(40f), pause())
        val sources = listOf(anchor, tap)
        assertEquals(3..12, tapWindow(sources)?.indices)
        assertEquals(true, tapWindow(sources)?.singleTapWithHolds)
        assertEquals(false, tapWindow(sources + tap)?.singleTapWithHolds)
        assertNotNull(tapWindow(sources.reversed()))
        assertNull(tapWindow(listOf(tap)))

        val starts = mutableListOf<Long>()
        val adapter = object : TimedAdapter() {
            override fun dispatchTogether(dispatch: () -> Unit) {
                starts += now
                dispatch()
                now += 6
            }
        }
        val states = InputStateTable()
        val actions = Actions().apply { this.actions = sources }
        ActionSequence(actions, ActiveInputSources(), states).dispatch(adapter, states)
        assertEquals(4, starts.size)
        assertEquals(110L, starts[2] - starts[0])
        // The final pause precedes the stationary release, not another tap.
        assertEquals(70L, starts[3] - starts[2])
        assertTrue(states.cancelList.isEmpty())

        anchor.actions!![4].duration = 60f
        assertNull(tapWindow(sources))
        anchor.actions!![4].type = POINTER_MOVE
        assertNull(tapWindow(sources))
    }

    @Test
    fun aSingleFingerOverHeldContactsCountsPostInjectionIdleTime() {
        val clock = TapClock(singleTapWithHolds = true)
        clock.recordDispatch(1, 0, 24)
        // The 60/40 cycle can reserve at most half the difference for the lift.
        assertEquals(26f, clock.remaining(60f, 24, 40f), 0f)
        clock.recordDispatch(3, 50, 74)
        assertEquals(26f, clock.remaining(40f, 74, null), 0f)

        // A long stall still leaves recovery time and cannot skip a press.
        clock.recordDispatch(6, 100, 180)
        assertEquals(20f, clock.remaining(60f, 180, 40f), 0f)
    }

    @Test
    fun slowLiftCannotConsumeTheNextGap() {
        val clock = TapClock(singleTapWithHolds = false)
        clock.recordDispatch(1, 0, 20)
        assertEquals(50f, clock.remaining(70f, 20, null), 0f)
        clock.recordDispatch(3, 70, 120)
        assertEquals(40f, clock.remaining(55f, 120, null), 0f)
    }

    @Test
    fun repeatedTouchTapsCountInjectionTimeTowardTheNextDeadline() {
        val starts = mutableListOf<Long>()
        val adapter = object : TimedAdapter() {
            override fun pointerDown(button: Int, sourceId: String, pointerType: PointerType?,
                                     x: Float, y: Float, depressedButtons: Set<Int>,
                                     globalKeyInputState: KeyInputState?) {
                if (sourceId == "a") starts += now
                now += 4
            }
        }
        val actions = Actions().apply { actions = listOf(taps("a", 101), taps("b", 101), taps("c", 101)) }
        val states = InputStateTable()
        ActionSequence(actions, ActiveInputSources(), states).dispatch(adapter, states)
        assertEquals((0..100).map { it * 125L }, starts)
        assertTrue(states.cancelList.isEmpty())
    }

    @Test
    fun reserveDispatchTimeOnlyForNonfinalLifts() {
        val starts = mutableListOf<Long>()
        val adapter = object : TimedAdapter() {
            override fun dispatchTogether(dispatch: () -> Unit) {
                starts += now
                dispatch()
                now += 20
            }
        }
        val actions = Actions().apply { actions = listOf(taps("a", 2), taps("b", 2)) }
        val states = InputStateTable()
        ActionSequence(actions, ActiveInputSources(), states).dispatch(adapter, states)
        assertEquals(listOf(0L, 60L, 125L, 195L), starts)
    }

    @Test
    fun recoverSmallDelaysWithoutSkippingAGap() {
        val clock = TapClock(singleTapWithHolds = false)
        clock.recordDispatch(1, 0, 0)
        assertEquals(70f, clock.remaining(70f, 0, 55f), 0f)
        clock.recordDispatch(3, 70, 92)
        assertEquals(40f, clock.remaining(55f, 92, null), 0f)
        clock.recordDispatch(6, 132, 132)
        // Seven ms late. Recover two ms now and carry five to the next press.
        assertEquals(56f, clock.remaining(70f, 132, 55f), 0f)
        clock.recordDispatch(8, 188, 188)
        assertEquals(67f, clock.remaining(55f, 188, null), 0f)
    }

    @Test
    fun budgetDispatchOnlyWhenTheFollowingGapIsShort() {
        val clock = TapClock(singleTapWithHolds = false)
        clock.recordDispatch(1, 0, 20)
        assertEquals(40f, clock.remaining(70f, 20, 55f), 0f)
        clock.recordDispatch(3, 60, 80)
        assertEquals(45f, clock.remaining(55f, 80, null), 0f)
        clock.recordDispatch(6, 125, 145)
        assertEquals(50f, clock.remaining(70f, 145, 90f), 0f)
        clock.recordDispatch(8, 195, 215)
        assertEquals(70f, clock.remaining(90f, 215, null), 0f)
        clock.recordDispatch(11, 285, 305)
        assertEquals(50f, clock.remaining(70f, 305, null), 0f)
    }

    @Test
    fun delayedThirdFingerGetsTheFullHoldEvenWhenTheNextPressMustSlip() {
        val starts = mutableListOf<Long>()
        val idleChecks = mutableListOf<Long>()
        val costs = listOf(24L, 25L, 24L, 25L).iterator()
        val adapter = object : TimedAdapter() {
            override fun dispatchTogether(dispatch: () -> Unit) {
                starts += now
                dispatch()
                now += costs.next()
            }

            override fun waitForUiThread() { idleChecks += now }
        }
        val actions = Actions().apply { actions = listOf(taps("a", 2), taps("b", 2), taps("c", 2)) }
        val states = InputStateTable()
        ActionSequence(actions, ActiveInputSources(), states).dispatch(adapter, states)

        // The third down completes at 24 ms and the last lift at 89 ms.
        // Both floors take priority over the next scheduled press at 125 ms.
        assertEquals(listOf(0L, 64L, 129L, 197L), starts)
        // Synchronize after each group and pause. Unpressed moves need no extra wait.
        assertEquals(listOf(24L, 64L, 89L, 129L, 153L, 197L, 222L), idleChecks)
    }

    @Test
    fun slowGroupsStillGetMinimumHoldAndRestAfterInjection() {
        val clock = TapClock(singleTapWithHolds = false)
        clock.recordDispatch(1, 100, 184)
        assertEquals(40f, clock.remaining(70f, 184, 55f), 0f)
        clock.recordDispatch(3, 224, 255)
        assertEquals(40f, clock.remaining(55f, 255, null), 0f)
        clock.recordDispatch(6, 305, 315)
        assertEquals(60f, clock.remaining(70f, 315, null), 0f)
    }

    @Test
    fun idleProcessingCountsTowardsThePause() {
        val clock = TapClock(singleTapWithHolds = false)
        clock.recordDispatch(1, 0, 70)
        assertEquals(10f, clock.remaining(70f, 100, 55f), 0f)
        clock.recordDispatch(3, 110, 110)
        assertEquals(35f, clock.remaining(55f, 130, null), 0f)
    }

    @Test
    fun distinguishPlainTapsFromHeldTapsWithTheSameTickCount() {
        val plain = taps("a", 3)
        assertEquals(0..13, tapWindow(listOf(plain))?.indices)
        val other = taps("b", 3)
        other.actions!!.first().type = PAUSE
        assertNull(tapWindow(listOf(plain, other)))
        assertNull(tapWindow(listOf(other, plain)))
    }

    @Test
    fun onlySynchronizedShortTapsUseSharedDeadlines() {
        assertNull(tapWindow(listOf(taps("a", 1))))
        assertNull(tapWindow(listOf(taps("a", 2), taps("b", 2, 60))))
        assertNull(tapWindow(listOf(taps("a", 2, 39))))
        assertNull(tapWindow(listOf(taps("a", 2, 251))))
        val drag = taps("a", 2)
        drag.actions!!.first().duration = 50f
        assertNull(tapWindow(listOf(drag)))
    }

    @Test
    @Throws(IOException::class, InvalidArgumentException::class, NotYetImplementedException::class)
    fun shouldPullOutPointerActionsInW3CActions() {
        val multiTouchJson = readAssetFile("multi-touch-actions.json")
        val actions = Actions::class.java.cast(Gson().fromJson(multiTouchJson, Actions::class.java))
        val actionSequence = ActionSequence(actions!!, ActiveInputSources(), InputStateTable()).iterator()

        // Tick #1 of 6
        var tick = actionSequence.next().iterator()
        var action = tick.next()
        assertEquals(action.id, "finger1")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_MOVE)
        assertEquals(action.duration, 0f)
        assertFloatEquals(action.x!!, 100f)
        assertFloatEquals(action.y!!, 100f)

        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_MOVE)
        assertEquals(action.duration, 10f)
        assertFloatEquals(action.x!!, 200f)
        assertFloatEquals(action.y!!, 400f)

        assertFalse(tick.hasNext())

        // Tick #2 of 6
        tick = actionSequence.next().iterator()
        action = tick.next()
        assertEquals(action.id, "finger1")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_DOWN)
        assertEquals(action.button.toLong(), 0)

        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_DOWN)
        assertEquals(action.button.toLong(), 0)

        // Tick #3 of 6
        tick = actionSequence.next().iterator()
        action = tick.next()
        assertEquals(action.id, "finger1")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, PAUSE)
        assertEquals(action.button.toLong(), 0)

        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, PAUSE)
        assertEquals(action.button.toLong(), 0)

        assertFalse(tick.hasNext())

        // Tick #4 of 6
        tick = actionSequence.next().iterator()
        action = tick.next()
        assertEquals(action.id, "finger1")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_MOVE)
        assertEquals(action.duration, 1000f)
        assertTrue(action.pointer == PointerType.TOUCH)
        assertFloatEquals(action.x!!, 20f)
        assertFloatEquals(action.y!!, 0f)

        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, POINTER_MOVE)
        assertEquals(action.duration, 1000f)
        assertEquals(action.origin.type, Origin.POINTER)
        assertFloatEquals(action.x!!, 50f)
        assertFloatEquals(action.y!!, 0f)

        assertFalse(tick.hasNext())

        // Tick #5 of 6
        tick = actionSequence.next().iterator()
        action = tick.next()
        assertEquals(action.id, "finger1")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, ActionType.POINTER_UP)
        assertEquals(action.button.toLong(), 0)

        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, ActionType.POINTER_UP)
        assertEquals(action.button.toLong(), 0)

        assertFalse(tick.hasNext())

        // Tick #6 of 6
        tick = actionSequence.next().iterator()
        action = tick.next()
        assertEquals(action.id, "finger2")
        assertEquals(action.type, POINTER)
        assertEquals(action.subType, PAUSE)
        assertEquals(action.duration, 0f)

        assertFalse(tick.hasNext())
        assertFalse(actionSequence.hasNext())
    }


    @Test
    @Throws(IOException::class, InvalidArgumentException::class, NotYetImplementedException::class)
    fun shouldPullOutKeyActionsInW3CActions() {
        val keyJson = readAssetFile("key-actions.json")
        val actions = Actions::class.java.cast(Gson().fromJson(keyJson, Actions::class.java))
        val actionSequence = ActionSequence(actions!!, ActiveInputSources(), InputStateTable()).iterator()

        var action: ActionObject
        var tick: Iterator<ActionObject>

        val unicodeChar = '\uE009'.toString()

        val expectedSubTypes = arrayOf(KEY_DOWN, PAUSE, KEY_DOWN, KEY_UP, KEY_UP)
        val expectedValue = arrayOf(unicodeChar, null, "s", unicodeChar, "s")


        for (i in expectedSubTypes.indices) {
            tick = actionSequence.next().iterator()
            action = tick.next()
            assertEquals(action.type, KEY)
            assertEquals(action.subType, expectedSubTypes[i])
            assertEquals(action.value, expectedValue[i])
            assertEquals(action.id, "keyboard")
            assertFalse(tick.hasNext())
        }

        assertFalse(actionSequence.hasNext())
    }

    @Test
    @Throws(IOException::class, AppiumException::class, InterruptedException::class, ExecutionException::class)
    fun shouldDispatchW3CPointerActions() {
        class AlteredDummyAdapter : DummyW3CActionAdapter() {
            override// Bump up viewport width so we don't get out of bounds issues
            val viewportWidth: Long
                get() = 251

            override val viewportHeight: Long
                get() = 401
        }

        val inputStateTable = InputStateTable()
        val multiTouchJson = readAssetFile("multi-touch-actions.json")
        val actions = Actions::class.java.cast(Gson().fromJson(multiTouchJson, Actions::class.java))
        val actionSequence = ActionSequence(actions!!, ActiveInputSources(), InputStateTable())

        val timeBefore = System.currentTimeMillis()
        actionSequence.dispatch(AlteredDummyAdapter(), inputStateTable)
        val elapsedTime = System.currentTimeMillis() - timeBefore

        // Must be greater than 2s because that's the total duration
        assertTrue(elapsedTime >= 2000)

        // Check that it's under 2.5s though to verify that it's not TOO long
        assertTrue(elapsedTime < 2500)

        val finger1State = inputStateTable.getInputState("finger1") as PointerInputState
        val finger2State = inputStateTable.getInputState("finger2") as PointerInputState

        assertFloatEquals(finger1State.x, 120f)
        assertFloatEquals(finger1State.y, 100f)
        assertFloatEquals(finger2State.x, 250f)
        assertFloatEquals(finger2State.y, 400f)
    }

    @Test
    @Ignore("The test is unstable in CI env")
    @Throws(IOException::class, AppiumException::class, InterruptedException::class, ExecutionException::class)
    fun shouldDispatchW3CKeyActions() {
        val inputStateTable = InputStateTable()
        val multiTouchJson = readAssetFile("key-actions.json")
        val actions = Actions::class.java.cast(Gson().fromJson(multiTouchJson, Actions::class.java))
        val actionSequence = ActionSequence(actions!!, ActiveInputSources(), InputStateTable())

        val timeBefore = System.currentTimeMillis()
        actionSequence.dispatch(DummyW3CActionAdapter(), inputStateTable)
        val elapsedTime = System.currentTimeMillis() - timeBefore
        assertTrue(elapsedTime >= 500)
        assertTrue(elapsedTime <= 600)
    }
}
