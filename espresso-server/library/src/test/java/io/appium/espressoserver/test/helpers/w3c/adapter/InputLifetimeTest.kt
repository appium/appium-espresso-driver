package io.appium.espressoserver.test.helpers.w3c.adapter

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.test.espresso.UiController
import com.google.gson.Gson
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.EspressoW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.models.Actions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class InputLifetimeTest {
    private val keys = mutableListOf<KeyEvent>()
    private val keyActions get() = keys.map { it.action }
    private val contacts = mutableListOf<Pair<Float, Float>>()
    private val events = mutableListOf<String>()
    private val sessionId = UUID.randomUUID().toString()

    private fun newAdapter() = EspressoW3CActionAdapter(object : UiController {
        override fun injectMotionEvent(event: MotionEvent): Boolean {
            val pointers = (0 until event.pointerCount).joinToString(" ") {
                "${event.getPointerId(it)}@${event.getX(it).toInt()},${event.getY(it).toInt()}"
            }
            contacts.add(event.pressure to event.size)
            events.add("${MotionEvent.actionToString(event.action)} $pointers")
            return true
        }

        override fun injectMotionEventSequence(events: Iterable<MotionEvent>) = false
        override fun injectKeyEvent(event: KeyEvent): Boolean {
            keys.add(KeyEvent(event))
            return true
        }
        override fun injectString(str: String) = false
        override fun loopMainThreadUntilIdle() {}
        override fun loopMainThreadForAtLeast(millisDelay: Long) {}
    })

    private fun request(vararg fingers: Pair<String, String>) {
        val sources = fingers.joinToString { (finger, actions) ->
            """{"type": "pointer", "id": "$finger", "parameters": {"pointerType": "touch"}, "actions": [$actions]}"""
        }
        perform(sources)
    }

    private fun perform(sources: String) {
        val actions = Gson().fromJson("""{"actions": [$sources]}""", Actions::class.java)
        actions.adapter = newAdapter()
        actions.perform(sessionId)
    }

    private fun release() = Actions.ActionsBuilder().withAdapter(newAdapter()).build().release(sessionId)

    @Test
    fun unknownOriginRejectsTheRequestBeforeTheFirstTap() {
        assertThrows(NoSuchElementException::class.java) {
            request("a" to "${moveTo(10, 20)}, $DOWN, $UP, $MOVE_TO_UNKNOWN_ELEMENT")
        }
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun secondButtonMustNotLiftFirst() {
        val down = """{"type":"pointerDown","button":0,"pressure":0.5,"size":0.25}"""
        val move = """{"type":"pointerMove","x":20,"y":40,"duration":0,"pressure":0.75,"size":0.5}"""
        request("a" to "${moveTo(10, 20)}, $down, $SECOND_DOWN, $SECOND_UP, $move, $UP")
        assertEquals(listOf(0.5f to 0.25f, 0.75f to 0.5f, 1f to 1f), contacts)
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_MOVE 0@20,40", "ACTION_UP 0@20,40"), events)
    }

    @Test
    fun invalidPressureRejectsTheEntireRequest() {
        for (pressure in listOf("-0.01", "1.01", "1.000000001", "true", "\"0.5\"")) {
            val invalid = """{"type":"pointerDown","button":0,"pressure":$pressure}"""
            assertThrows(InvalidArgumentException::class.java) {
                request("a" to "${moveTo(10, 20)}, $DOWN, $UP, $invalid")
            }
        }
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun keyReleaseAcrossRequests() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        release()
        assertEquals(listOf(0, 1), keyActions)
    }

    @Test
    fun keyUpAcrossRequests() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        perform("""{"type":"key","id":"k","actions":[{"type":"keyUp","value":"z"}]}""")
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        assertEquals(keys.first().keyCode, keys.last().keyCode)
        assertEquals(keys.first().downTime, keys.last().downTime)
    }

    @Test
    fun releasingOneKeyboardDoesNotReleaseAnotherHoldingTheSameKey() {
        perform("""{"type":"key","id":"a","actions":[{"type":"keyDown","value":"z"}]}""")
        perform("""{"type":"key","id":"b","actions":[{"type":"keyDown","value":"z"}]}""")
        perform("""{"type":"key","id":"a","actions":[{"type":"keyUp","value":"z"}]}""")
        assertEquals(listOf(0, 0, 1), keyActions)
        release()
        release()
        assertEquals(listOf(0, 0, 1, 1), keyActions)
    }

    @Test
    fun rejectedSourceDoesNotReserveId() {
        assertThrows(InvalidArgumentException::class.java) {
            request("first" to PAUSE, "bad" to """{"type":"pointerDown","button":-1}""")
        }
        perform("""{"type":"key","id":"first","actions":[$PAUSE]}""")
        perform("""{"type":"key","id":"bad","actions":[$PAUSE]}""")
    }

    @Test
    fun legacyKeysDoNotReleaseAnExistingKeyboard() {
        perform("""{"type":"key","id":"keyboard","actions":[{"type":"keyDown","value":"x"}]}""")
        val actions = Gson().fromJson("""
            {"actions":[{"type":"key","id":"keyboard","actions":[
                {"type":"keyDown","value":"z"},{"type":"keyUp","value":"z"}
            ]}]}
        """, Actions::class.java)
        actions.adapter = newAdapter()
        actions.performIsolatedKeys()
        assertEquals(listOf(0, 0, 1), keyActions)
        release()
        assertEquals(listOf(0, 0, 1, 1), keyActions)
    }

    private fun moveTo(x: Int, y: Int) = """{"type": "pointerMove", "duration": 0, "x": $x, "y": $y}"""

    companion object {
        private const val DOWN = """{"type": "pointerDown", "button": 0}"""
        private const val SECOND_DOWN = """{"type": "pointerDown", "button": 1}"""
        private const val SECOND_UP = """{"type": "pointerUp", "button": 1}"""
        private const val UP = """{"type": "pointerUp", "button": 0}"""
        private const val PAUSE = """{"type": "pause", "duration": 0}"""
        private const val MOVE_TO_UNKNOWN_ELEMENT =
            """{"type": "pointerMove", "duration": 0, "x": 0, "y": 0, "origin": {"element-6066-11e4-a52e-4f735466cecf": "unknown"}}"""
    }
}
