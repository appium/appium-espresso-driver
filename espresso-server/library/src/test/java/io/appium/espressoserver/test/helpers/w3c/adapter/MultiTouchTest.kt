package io.appium.espressoserver.test.helpers.w3c.adapter

import org.junit.Assert.assertNull
import android.graphics.Point
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.UiController
import com.google.gson.Gson
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.MoveTargetOutOfBoundsException
import io.appium.espressoserver.lib.handlers.exceptions.NoSuchElementException
import io.appium.espressoserver.lib.handlers.exceptions.StaleElementException
import io.appium.espressoserver.lib.helpers.EspressoViewsCache
import io.appium.espressoserver.lib.helpers.ViewState
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.EspressoW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.models.Actions
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType.TOUCH
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MultiTouchTest {
    private val groups = mutableListOf<List<Int>>()
    private val events = mutableListOf<String>()
    private val downTimes = mutableSetOf<Long>()
    private val sessionId = UUID.randomUUID().toString()
    private var isRefused: (MotionEvent) -> Boolean = { false }
    private var adapter = newAdapter()

    private fun newAdapter(centerResolvers: Map<String, () -> Point> = emptyMap()) = EspressoW3CActionAdapter(object : UiController {
        override fun injectMotionEvent(event: MotionEvent): Boolean {
            val pointers = (0 until event.pointerCount).joinToString(" ") {
                "${event.getPointerId(it)}@${event.getX(it).toInt()},${event.getY(it).toInt()}"
            }
            events.add("${MotionEvent.actionToString(event.action)} $pointers")
            downTimes.add(event.downTime)
            return !isRefused(event)
        }

        override fun injectMotionEventSequence(events: Iterable<MotionEvent>): Boolean {
            groups.add(events.map { it.actionMasked })
            return events.all { injectMotionEvent(it) }
        }
        override fun injectKeyEvent(event: KeyEvent) = false
        override fun injectString(str: String) = false
        override fun loopMainThreadUntilIdle() {}
        override fun loopMainThreadForAtLeast(millisDelay: Long) {}
    }, centerResolvers)

    private fun down(finger: String, x: Int, y: Int) =
        adapter.pointerDown(0, finger, TOUCH, x.toFloat(), y.toFloat(), emptySet(), null)

    private fun up(finger: String, x: Int, y: Int) =
        adapter.pointerUp(0, finger, TOUCH, x.toFloat(), y.toFloat(), emptySet(), null)

    private fun move(finger: String, x: Int, y: Int) =
        adapter.pointerMove(finger, TOUCH, 0f, 0f, x.toFloat(), y.toFloat(), emptySet(), null)

    private fun tick(vararg actions: () -> Unit) {
        // Direct adapter calls bypass the session binding in ActionSequence.dispatch.
        adapter.bindState(InputStateTable.getInputStateTableOfSession(sessionId))
        actions.forEach { it() }
        adapter.flushPointerMoves()
    }

    private fun request(vararg fingers: Pair<String, String>) {
        val sources = fingers.joinToString { (finger, actions) ->
            """{"type": "pointer", "id": "$finger", "parameters": {"pointerType": "touch"}, "actions": [$actions]}"""
        }
        perform(sources)
    }

    private fun perform(sources: String, centerResolvers: Map<String, () -> Point> = emptyMap()) {
        val actions = Gson().fromJson("""{"actions": [$sources]}""", Actions::class.java)
        adapter = newAdapter(centerResolvers)
        actions.adapter = adapter
        actions.perform(sessionId)
    }

    private fun release() = Actions.ActionsBuilder().withAdapter(newAdapter()).build().release(sessionId)

    @After
    fun releaseTouches() {
        adapter.cancelPressedTouches()
        EspressoViewsCache.reset()
    }

    private fun twoChords() {
        fun tap(x: Int) = """
            {"type":"pointerMove","origin":"viewport","x":$x,"y":20,"duration":0},
            {"type":"pointerDown","button":0},{"type":"pause","duration":70},
            {"type":"pointerUp","button":0}
        """
        fun twice(x: Int) = """${tap(x)},{"type":"pause","duration":55},${tap(x)}"""
        request("a" to twice(10), "b" to twice(20), "c" to twice(30))
    }

    @Test
    fun groupsOnlyContactsInTheSameTick() {
        twoChords()
        val press = listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_DOWN)
        val lift = listOf(MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP)
        assertEquals(listOf(press, lift, press, lift), groups)
        assertEquals(12, events.size)
        assertEquals(12L, adapter.injectionCount)
    }

    @Test
    fun cancelsAPartiallyRejectedLiftAndAllowsANewGesture() {
        isRefused = { it.actionMasked == MotionEvent.ACTION_POINTER_UP && it.pointerCount == 2 }
        assertThrows(AppiumException::class.java) { twoChords() }
        assertEquals("ACTION_CANCEL", events.last().substringBefore(" "))
        isRefused = { false }
        groups.clear()
        twoChords()
        assertEquals(4, groups.size)
    }

    @Test
    fun `should tap with one finger after the other`() {
        tick({ down("a", 10, 20) })
        tick({ up("a", 10, 20) })
        tick({ move("b", 30, 40) })
        tick({ down("b", 30, 40) })
        tick({ up("b", 30, 40) })

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should keep a finger down if another one is lifted`() {
        tick({ down("a", 10, 20) }, { down("b", 30, 40) })
        tick({ up("a", 10, 20) })
        tick({ move("b", 50, 60) })
        tick({ up("b", 50, 60) })

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_POINTER_UP(0) 0@10,20 1@30,40",
            "ACTION_MOVE 1@50,60",
            "ACTION_UP 1@50,60",
        ), events)
        assertEquals(1, downTimes.size)
    }

    @Test
    fun `should press and lift each of three fingers`() {
        tick({ down("a", 1, 1) }, { down("b", 2, 2) }, { down("c", 3, 3) })
        tick({ up("a", 1, 1) }, { up("b", 2, 2) }, { up("c", 3, 3) })

        assertEquals(listOf(
            "ACTION_DOWN 0@1,1",
            "ACTION_POINTER_DOWN(1) 0@1,1 1@2,2",
            "ACTION_POINTER_DOWN(2) 0@1,1 1@2,2 2@3,3",
            "ACTION_POINTER_UP(0) 0@1,1 1@2,2 2@3,3",
            "ACTION_POINTER_UP(0) 1@2,2 2@3,3",
            "ACTION_UP 2@3,3",
        ), events)
    }

    @Test
    fun `should lift the fingers of an earlier request`() {
        tick({ down("a", 10, 20) }, { down("b", 30, 40) })
        adapter = newAdapter()
        tick({ up("a", 10, 20) }, { up("b", 30, 40) })

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_POINTER_UP(0) 0@10,20 1@30,40",
            "ACTION_UP 1@30,40",
        ), events)
    }

    @Test
    fun `should cancel the fingers with the one that could not be pressed`() {
        isRefused = { it.actionMasked == MotionEvent.ACTION_POINTER_DOWN }
        assertThrows(AppiumException::class.java) {
            tick({ down("a", 10, 20) }, { down("b", 30, 40) })
        }
        adapter.cancelPressedTouches()

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20 1@30,40",
        ), events)
    }

    @Test
    fun `should cancel the other fingers if Android does not know the one that could not be pressed`() {
        isRefused = { it.pointerCount == 2 }
        assertThrows(AppiumException::class.java) {
            tick({ down("a", 10, 20) }, { down("b", 30, 40) })
        }
        adapter.cancelPressedTouches()

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20",
        ), events)
    }

    @Test
    fun `should cancel a finger that could not be lifted`() {
        isRefused = { it.actionMasked == MotionEvent.ACTION_UP }
        assertThrows(AppiumException::class.java) {
            tick({ down("a", 10, 20) }, { up("a", 10, 20) })
        }

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
            "ACTION_CANCEL 0@10,20",
        ), events)
    }

    @Test
    fun `should not press a finger in the tick that fails`() {
        assertThrows(AppiumException::class.java) {
            request("a" to "${moveTo(10, 20)}, $DOWN, $UP", "b" to "$PAUSE, ${moveTo(5000, 20)}")
        }

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `should not inject events if a later move targets an unknown element`() {
        assertThrows(NoSuchElementException::class.java) {
            request("a" to "${moveTo(10, 20)}, $DOWN, $UP, $MOVE_TO_UNKNOWN_ELEMENT")
        }

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `should keep a held finger down if another source targets an unknown element`() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        assertThrows(NoSuchElementException::class.java) {
            request("b" to MOVE_TO_UNKNOWN_ELEMENT)
        }
        request("a" to "${moveTo(30, 40)}, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_MOVE 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should resolve the same Compose origin again at its move tick`() {
        val move = moveToElement("compose-node")
        perform(
            """{"type":"pointer","id":"a","parameters":{"pointerType":"touch"},
                "actions":[$move, $DOWN, $UP, $move, $DOWN, $UP]}""",
            mapOf("compose-node" to { if (events.isEmpty()) Point(15, 25) else Point(25, 25) })
        )
        assertEquals(listOf("ACTION_DOWN 0@15,25", "ACTION_UP 0@15,25",
            "ACTION_DOWN 0@25,25", "ACTION_UP 0@25,25"), events)
    }

    @Test
    fun `should cancel a held finger if its Compose origin disappears before the next move`() {
        val move = moveToElement("compose-node")
        assertThrows(StaleElementException::class.java) {
            perform(
                """{"type":"pointer","id":"a","parameters":{"pointerType":"touch"},
                    "actions":[$move, $DOWN, $move, $UP]}""",
                mapOf("compose-node" to {
                    if (events.isNotEmpty()) throw StaleElementException("compose-node")
                    Point(15, 25)
                }),
            )
        }
        assertEquals(listOf("ACTION_DOWN 0@15,25", "ACTION_CANCEL 0@15,25"), events)
    }

    @Test
    fun `should cancel the finger if a move targets a stale element`() {
        EspressoViewsCache.put("stale", ViewState(View(ApplicationProvider.getApplicationContext())))
        EspressoViewsCache.clearView("stale")
        assertThrows(StaleElementException::class.java) {
            request("a" to "${moveTo(10, 20)}, $DOWN, ${moveToElement("stale")}, $UP")
        }
        request("a" to "${moveTo(30, 40)}, $DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_CANCEL 0@10,20",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should cancel a finger without a pointer type if a move fails during dispatch`() {
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            perform("""{"type": "pointer", "id": "a", "parameters": {},
                "actions": [${moveTo(10, 20)}, $DOWN, ${moveTo(5000, 20)}]}""")
        }

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_CANCEL 0@10,20",
        ), events)
    }

    @Test
    fun `should tap with a finger that was cancelled because of a key that cannot be pressed`() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        assertThrows(AppiumException::class.java) {
            perform("""{"type": "key", "id": "keys", "actions": [{"type": "keyDown", "value": "z"}]}""")
        }
        request("a" to "$DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_CANCEL 0@10,20",
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
        ), events)
    }

    @Test
    fun `should keep the finger of an earlier request down if a request is rejected`() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        assertThrows(InvalidArgumentException::class.java) {
            request("a" to """{"type": "pointerDown", "button": -1}""")
        }
        request("a" to "${moveTo(30, 40)}, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_MOVE 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `a rejected release cancels the contact and frees its source id`() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        isRefused = { it.actionMasked == MotionEvent.ACTION_UP }
        assertThrows(AppiumException::class.java) { release() }
        release()
        perform("""{"type":"none","id":"a","actions":[$PAUSE]}""")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
            "ACTION_CANCEL 0@10,20",
        ), events)
    }

    @Test
    fun `ending a session cancels all held fingers once without lifting them`() {
        request("a" to "${moveTo(10, 20)}, $DOWN", "b" to "${moveTo(30, 40)}, $DOWN")
        InputStateTable.endSession(sessionId) { newAdapter() }
        InputStateTable.endSession(sessionId) { error("Session state was recreated") }

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20 1@30,40",
        ), events)
    }

    @Test
    fun `should lift the fingers of an earlier request if the actions are released`() {
        request("a" to "${moveTo(10, 20)}, $DOWN", "b" to "${moveTo(30, 40)}, $DOWN")
        release()

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_POINTER_UP(1) 0@10,20 1@30,40",
            "ACTION_UP 0@10,20",
        ), events)
    }

    @Test
    fun `should press a finger once if two of its buttons are pressed`() {
        request("a" to "${moveTo(10, 20)}, $DOWN, $SECOND_DOWN, $UP, ${UP.replace("0", "1")}", "b" to "${moveTo(30, 40)}, $DOWN, $PAUSE, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_POINTER_UP(1) 0@10,20 1@30,40",
            "ACTION_UP 0@10,20",
        ), events)
    }

    @Test
    fun `should tap with a finger that was cancelled`() {
        request("a" to "${moveTo(10, 20)}, $DOWN, $CANCEL")
        request("a" to "${moveTo(30, 40)}, $DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_CANCEL 0@10,20",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should tap with a finger whose gesture another finger cancelled`() {
        request("a" to "${moveTo(10, 20)}, $DOWN, $CANCEL", "b" to "${moveTo(30, 40)}, $DOWN")
        request("b" to "$DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20 1@30,40",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should cancel a finger that is pressed in the same tick`() {
        request("b" to "${moveTo(30, 40)}, $PAUSE, $DOWN", "a" to "${moveTo(10, 20)}, $DOWN, $CANCEL")
        request("b" to "$DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_POINTER_DOWN(1) 0@10,20 1@30,40",
            "ACTION_CANCEL 0@10,20 1@30,40",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    @Test
    fun `should press a finger after another one is cancelled in the same tick`() {
        request("a" to "${moveTo(10, 20)}, $DOWN, $CANCEL", "b" to "${moveTo(30, 40)}, $PAUSE, $DOWN")
        request("b" to UP)

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_CANCEL 0@10,20",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    private fun pen(actions: String) =
        perform("""{"type": "pointer", "id": "pen", "parameters": {"pointerType": "pen"}, "actions": [$actions]}""")

    private fun pressPen() {
        pen(moveTo(10, 20))
        // A pen now hovers before contact. Only compare the contact stream.
        assertEquals(listOf("ACTION_HOVER_MOVE 0@10,20"), events)
        events.clear()
        downTimes.clear()
        pen(DOWN)
    }

    @Test
    fun `a pen can start a new stroke after pointerCancel on the same source`() {
        pressPen()
        pen(CANCEL)
        pen(DOWN)
        release()
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_CANCEL 0@10,20",
            "ACTION_DOWN 0@10,20", "ACTION_UP 0@10,20"), events)
    }

    @Test
    fun `a failed tick cancels a pen through the controller that injected the press`() {
        pen("${moveTo(10, 20)}, $DOWN, $UP")
        events.clear()
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            pen("$DOWN, ${moveTo(50000, 50000)}")
        }
        assertEquals(2L, adapter.injectionCount)
        release()
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_CANCEL 0@10,20"), events)
    }

    @Test
    fun `an invalid first tick preserves a held pen for release`() {
        pressPen()
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            pen(moveTo(50000, 50000))
        }
        release()
        release()
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_UP 0@10,20"), events)
    }

    @Test
    fun `session teardown cancels a held pen once at its last position using the teardown controller`() {
        pressPen()
        pen(moveTo(30, 40))
        isRefused = { event ->
            assertEquals(InputDevice.SOURCE_STYLUS, event.source)
            assertEquals(MotionEvent.TOOL_TYPE_STYLUS, event.getToolType(0))
            assertEquals(0, event.buttonState)
            false
        }
        val teardown = newAdapter()
        InputStateTable.endSession(sessionId) { teardown }
        InputStateTable.endSession(sessionId) { error("Session state was recreated") }
        assertEquals(1L, teardown.injectionCount)
        assertEquals(1, downTimes.size)
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_MOVE 0@30,40", "ACTION_CANCEL 0@30,40"), events)
    }

    @Test
    fun `a rejected eraser up falls back to cancel with the same tool`() {
        pen("""${moveTo(10, 20)}, {"type":"pointerDown","button":5}""")
        events.clear()
        isRefused = {
            assertEquals(MotionEvent.TOOL_TYPE_ERASER, it.getToolType(0))
            it.actionMasked == MotionEvent.ACTION_UP
        }
        assertThrows(AppiumException::class.java) { release() }
        release()
        assertEquals(listOf("ACTION_UP 0@10,20", "ACTION_CANCEL 0@10,20"), events)
    }

    @Test
    fun `a rejected pen up falls back to cancel without a second release`() {
        pressPen()
        isRefused = { it.actionMasked == MotionEvent.ACTION_UP }
        assertThrows(AppiumException::class.java) { release() }
        release()
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_UP 0@10,20", "ACTION_CANCEL 0@10,20"), events)
    }

    @Test
    fun `should lift a pen after a finger was cancelled`() {
        pen("${moveTo(10, 20)}, $DOWN")
        request("a" to "${moveTo(30, 40)}, $DOWN, $CANCEL")
        events.clear()
        pen(UP)

        assertEquals(listOf("ACTION_UP 0@10,20"), events)
    }

    @Test
    fun `should ignore the cancel of a finger that is not pressed`() {
        request("a" to "${moveTo(10, 20)}, $DOWN, $PAUSE, $UP", "b" to "${moveTo(30, 40)}, $PAUSE, $CANCEL")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
        ), events)
    }

    @Test
    fun `should forget the input sources if the actions are released`() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        release()
        assertNull(InputStateTable.getInputStateTableOfSession(sessionId).getInputState("a"))
        perform("""{"type": "key", "id": "a", "actions": [$PAUSE]}""")
        release()
        request("a" to "$MOVE_FROM_POINTER, $DOWN, $UP")

        assertEquals(listOf(
            "ACTION_DOWN 0@10,20",
            "ACTION_UP 0@10,20",
            "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40",
        ), events)
    }

    private fun moveTo(x: Int, y: Int) = """{"type": "pointerMove", "duration": 0, "x": $x, "y": $y}"""

    private fun moveToElement(id: String) =
        """{"type": "pointerMove", "duration": 0, "x": 0, "y": 0, "origin": {"element-6066-11e4-a52e-4f735466cecf": "$id"}}"""

    companion object {
        private const val DOWN = """{"type": "pointerDown", "button": 0}"""
        private const val SECOND_DOWN = """{"type": "pointerDown", "button": 1}"""
        private const val UP = """{"type": "pointerUp", "button": 0}"""
        private const val CANCEL = """{"type": "pointerCancel"}"""
        private const val PAUSE = """{"type": "pause", "duration": 0}"""
        private const val MOVE_FROM_POINTER =
            """{"type": "pointerMove", "duration": 0, "x": 30, "y": 40, "origin": "pointer"}"""
        private const val MOVE_TO_UNKNOWN_ELEMENT =
            """{"type": "pointerMove", "duration": 0, "x": 0, "y": 0, "origin": {"element-6066-11e4-a52e-4f735466cecf": "unknown"}}"""
    }
}
