package io.appium.espressoserver.test.helpers.w3c.adapter

import android.app.Activity
import android.app.Dialog
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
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
import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.EspressoW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.models.Actions
import io.appium.espressoserver.lib.helpers.w3c.models.Origin
import io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.windowRoots
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class InputLifetimeTest {
    private val keysSeenByMotion = mutableListOf<Int>()
    private val keys = mutableListOf<KeyEvent>()
    private val keyActions get() = keys.map { it.action }
    private val motion = mutableListOf<MotionEvent>()
    private val contacts get() = motion.map { it.pressure to it.size }
    private val events = mutableListOf<String>()
    private var rejectUp = false
    private val sessionId = UUID.randomUUID().toString()

    private var rejectMouseUp = false
    private var rejectPenUp = false

    @Test
    @Config(sdk = [28, 34])
    fun windowLookupTracksDialogsAlongsideTheActivity() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            val root = activity.window.decorView
            val dialog = Dialog(activity)
            dialog.show()
            val popup = requireNotNull(dialog.window).decorView
            try {
                val visible = requireNotNull(windowRoots())
                assertTrue(root in visible)
                assertTrue(popup in visible)
            } finally {
                dialog.dismiss()
            }
            val remaining = requireNotNull(windowRoots())
            assertTrue(root in remaining)
            assertFalse(popup in remaining)
        }
    }

    private fun newAdapter() = EspressoW3CActionAdapter(object : UiController {
        override fun injectMotionEvent(event: MotionEvent): Boolean {
            val pointers = (0 until event.pointerCount).joinToString(" ") {
                "${event.getPointerId(it)}@${event.getX(it).toInt()},${event.getY(it).toInt()}"
            }
            keysSeenByMotion.add(keys.size)
            motion.add(MotionEvent.obtain(event))
            events.add("${MotionEvent.actionToString(event.action)} $pointers")
            if (rejectPenUp && event.actionMasked == MotionEvent.ACTION_UP &&
                    event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) return false
            return !(rejectMouseUp && event.actionMasked == MotionEvent.ACTION_UP &&
                    event.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE)
        }

        override fun injectMotionEventSequence(events: Iterable<MotionEvent>) = false
        override fun injectKeyEvent(event: KeyEvent): Boolean {
            keys.add(KeyEvent(event))
            return !rejectUp || event.action != KeyEvent.ACTION_UP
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

    private fun sendKey(type: String, value: String, id: String = "k") =
        perform("""{"type":"key","id":"$id","actions":[{"type":"$type","value":"$value"}]}""")

    @Test
    fun oppositeModifierReleasesTheOnlyHeldSide() {
        for ((left, right) in listOf("\uE008" to "\uE050", "\uE009" to "\uE051",
                "\uE00A" to "\uE052", "\uE03D" to "\uE053")) {
            for ((down, up) in listOf(left to right, right to left)) {
                keys.clear()
                sendKey("keyDown", down)
                sendKey("keyUp", up)
                release()
                assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
                assertEquals(keys.first().keyCode, keys.last().keyCode)
                assertEquals(0, keys.last().metaState)
            }
        }
    }

    @Test
    fun exactSideAndKeyboardTakePrecedenceOverModifierFallback() {
        sendKey("keyDown", "\uE008")
        sendKey("keyDown", "\uE050")
        sendKey("keyDown", "\uE008", "other")
        sendKey("keyUp", "\uE050")
        assertEquals(KeyEvent.KEYCODE_SHIFT_RIGHT, keys.last().keyCode)
        assertTrue(keys.last().isShiftPressed)
        sendKey("keyUp", "\uE050")
        assertEquals(0, keys.last().metaState)
        release()
        assertEquals(listOf(KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_SHIFT_LEFT,
                KeyEvent.KEYCODE_SHIFT_LEFT), keys.drop(3).map { it.keyCode })
    }

    @Test
    fun failedCleanupAndReleaseRetainOnlyRejectedUpsAcrossRequests() {
        sendKey("keyDown", "\uE008")
        rejectUp = true
        assertThrows(AppiumException::class.java) { sendKey("keyUp", "\uE050") }
        assertThrows(AppiumException::class.java) { release() }
        rejectUp = false
        release()
        release()
        // Explicit UP, error cleanup, first DELETE and successful retry each try once.
        assertEquals(listOf(0, 1, 1, 1, 1), keyActions)
        assertTrue(keys.all { it.downTime == keys.first().downTime && it.keyCode == KeyEvent.KEYCODE_SHIFT_LEFT })
        perform("""{"type":"none","id":"k","actions":[$PAUSE]}""")
    }

    private fun pen(actions: String) =
        perform("""{"type":"pointer","id":"pen","parameters":{"pointerType":"pen"},"actions":[$actions]}""")

    @Test
    fun eraserKeepsItsToolThroughDragAndUpThenReturnsToStylus() {
        pen("${moveTo(10, 20)}, $ERASER_DOWN")
        pen("${moveTo(30, 40)}, $ERASER_UP, ${moveTo(50, 60)}")
        val hover = MotionEvent.ACTION_HOVER_MOVE
        assertEquals(listOf(hover, MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, hover),
            motion.map { it.action })
        val tip = MotionEvent.TOOL_TYPE_STYLUS
        val eraser = MotionEvent.TOOL_TYPE_ERASER
        assertEquals(listOf(tip, eraser, eraser, eraser, tip), motion.map { it.getToolType(0) })
        assertEquals(setOf(InputDevice.SOURCE_STYLUS), motion.map { it.source }.toSet())
        assertEquals(setOf(0), motion.map { it.buttonState }.toSet())
        assertEquals(1, motion.subList(1, 4).map { it.downTime }.distinct().size)
    }

    @Test
    fun cancellingAnEraserAllowsTipContactOnTheSamePen() {
        pen("""$ERASER_DOWN, {"type":"pointerCancel"}""")
        pen(DOWN)
        release()
        val eraser = MotionEvent.TOOL_TYPE_ERASER
        val tip = MotionEvent.TOOL_TYPE_STYLUS
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_UP), motion.map { it.action })
        assertEquals(listOf(eraser, eraser, tip, tip), motion.map { it.getToolType(0) })
    }

    @Test
    fun overlappingTipAndEraserKeepTheInitialToolUntilBothLift() {
        pen("$DOWN, $ERASER_DOWN, $UP, $ERASER_UP")
        pen("$ERASER_DOWN, $DOWN, $ERASER_UP, $UP")
        val stroke = listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
        assertEquals(stroke + stroke, motion.map { it.action })
        assertEquals(List(4) { MotionEvent.TOOL_TYPE_STYLUS } + List(4) { MotionEvent.TOOL_TYPE_ERASER },
            motion.map { it.getToolType(0) })
    }

    @Test
    fun eraserWithBarrelHeldReleasesAsOneStroke() {
        pen("$ERASER_DOWN, $BARREL_DOWN")
        release()
        release()
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_UP), motion.map { it.action })
        assertEquals(listOf(0, MotionEvent.BUTTON_STYLUS_PRIMARY, 0, 0), motion.map { it.buttonState })
        assertEquals(setOf(MotionEvent.TOOL_TYPE_ERASER), motion.map { it.getToolType(0) }.toSet())
    }

    @Test
    fun liftingTheTipEndsContactEvenWithTheBarrelHeld() {
        pen("${moveTo(10, 20)}, $DOWN, $BARREL_DOWN")
        pen("$UP, ${moveTo(30, 40)}")
        release()
        release()
        val hover = MotionEvent.ACTION_HOVER_MOVE
        assertEquals(listOf(hover, MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP,
            hover, hover), motion.map { it.action })
        val barrel = MotionEvent.BUTTON_STYLUS_PRIMARY
        assertEquals(listOf(0, 0, barrel, barrel, barrel, 0), motion.map { it.buttonState })
        assertEquals(10f, motion[3].x, 0f)
        assertEquals(0f, motion[4].pressure, 0f)
    }

    @Test
    fun barrelAloneCannotStartAStroke() {
        pen("${moveTo(10, 20)}, $BARREL_DOWN, ${moveTo(30, 40)}")
        val hover = MotionEvent.ACTION_HOVER_MOVE
        assertEquals(listOf(hover, hover, hover), motion.map { it.action })
        pen("$DOWN, $BARREL_UP")
        release()
        val contact = motion.drop(3)
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP),
            contact.map { it.action })
        assertEquals(listOf(MotionEvent.BUTTON_STYLUS_PRIMARY, 0, 0), contact.map { it.buttonState })
        assertEquals(30f, contact.first().x, 0f)
    }

    @Test
    fun unknownOriginRejectsTheRequestBeforeTheFirstTap() {
        assertThrows(NoSuchElementException::class.java) {
            request("a" to "${moveTo(10, 20)}, $DOWN, $UP, $MOVE_TO_UNKNOWN_ELEMENT")
        }
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun releaseUsesDownPropertiesAtTheCurrentPosition() {
        val down = """{"type":"pointerDown","button":0,"pressure":0.5,"size":0.25}"""
        request("a" to "${moveTo(10, 20)}, $down, ${moveTo(30, 40)}")
        release()
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_MOVE 0@30,40", "ACTION_UP 0@30,40"), events)
        assertEquals(listOf(0.5f to 0.25f, 1f to 1f, 0.5f to 0.25f), contacts)
    }

    @Test
    fun twoFingersKeepSeparateContactPropertiesAndReleaseInReverseOrder() {
        val first = """{"type":"pointerDown","button":0,"pressure":0.25,"size":0.5,"width":6,"height":12}"""
        val second = """{"type":"pointerDown","button":0,"pressure":0.75,"size":0.25,"width":8,"height":4}"""
        request("a" to "${moveTo(10, 20)}, $first", "b" to "${moveTo(30, 40)}, $second")
        release()

        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN,
                MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP), motion.map { it.actionMasked })
        for (event in motion.subList(1, 3)) {
            assertEquals(1, event.actionIndex)
            assertEquals(0, event.buttonState)
            assertEquals(0.25f, event.getPressure(0), 0f)
            assertEquals(0.75f, event.getPressure(1), 0f)
            assertEquals(0.5f, event.getSize(0), 0f)
            assertEquals(0.25f, event.getSize(1), 0f)
            assertEquals(12f, event.getTouchMajor(0), 0f)
            assertEquals(6f, event.getTouchMinor(0), 0f)
            assertEquals(0f, event.getOrientation(0), 0f)
            assertEquals(8f, event.getTouchMajor(1), 0f)
            assertEquals(4f, event.getTouchMinor(1), 0f)
            assertEquals((Math.PI / 2).toFloat(), event.getOrientation(1), 0.0001f)
        }
    }

    @Test
    fun newFingerSeesTheHeldContactBeforeItLiftsInTheSameTick() {
        val held = """{"type":"pointerDown","button":0,"pressure":0.75,"width":8,"height":4}"""
        val lift = """{"type":"pointerUp","button":0,"pressure":0,"width":2,"height":1}"""
        request("a" to held)
        request("b" to DOWN, "a" to lift)
        release()

        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN,
                MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP), motion.map { it.actionMasked })
        assertEquals(0.75f, motion[1].getPressure(0), 0f)
        assertEquals(8f, motion[1].getTouchMajor(0), 0f)
        assertEquals(0f, motion[2].getPressure(0), 0f)
        assertEquals(2f, motion[2].getTouchMajor(0), 0f)
    }

    @Test
    fun twoUpsInOneTickApplyReleasePropertiesOneAtATime() {
        val held = """{"type":"pointerDown","button":0,"pressure":0.75,"size":0.5}"""
        val lift = """{"type":"pointerUp","button":0,"pressure":0,"size":0.25}"""
        request("a" to DOWN, "b" to held)
        request("a" to lift, "b" to lift)

        val firstUp = motion[2]
        assertEquals(MotionEvent.ACTION_POINTER_UP, firstUp.actionMasked)
        assertEquals(0, firstUp.actionIndex)
        assertEquals(0f, firstUp.getPressure(0), 0f)
        assertEquals(0.75f, firstUp.getPressure(1), 0f)
        assertEquals(0.5f, firstUp.getSize(1), 0f)
        assertEquals(MotionEvent.ACTION_UP, motion.last().actionMasked)
        assertEquals(0f, motion.last().pressure, 0f)
        assertEquals(0.25f, motion.last().size, 0f)
    }

    @Test
    fun stationaryMovesOnlySendChangedContactProperties() {
        val down = """{"type":"pointerDown","button":0,"pressure":0.2}"""
        val pressure = """{"type":"pointerMove","origin":"pointer","x":0,"y":0,"pressure":0.9}"""
        val axes = """{"type":"pointerMove","x":10,"y":20,"duration":40,"pressure":0.9,"width":8,"height":4}"""
        request("a" to "${moveTo(10, 20)}, $down")
        val tiltOnly = pressure.replace("}", ""","tiltX":45,"azimuthAngle":1}""")
        request("a" to "$pressure, $pressure, $tiltOnly, $axes")
        request("b" to DOWN)
        release()

        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE,
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP),
                motion.map { it.actionMasked })
        assertEquals(0.2f, motion.first().pressure, 0f)
        for (event in motion.subList(1, 5)) {
            assertEquals(0.9f, event.getPressure(0), 0f)
            assertEquals(10f, event.getX(0), 0f)
            assertEquals(20f, event.getY(0), 0f)
        }
        assertEquals(0f, motion[1].touchMajor, 0f)
        assertEquals(8f, motion[2].touchMajor, 0f)
        assertEquals(4f, motion[3].getTouchMinor(0), 0f)
    }

    @Test
    fun releasingTheLastLogicalButtonUsesTheOriginalContact() {
        val down = """{"type":"pointerDown","button":0,"pressure":0.5,"size":0.25,"width":6,"height":3}"""
        request("a" to "${moveTo(10, 20)}, $down")
        request("a" to "$SECOND_DOWN, $UP")
        release()
        release()

        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), motion.map { it.actionMasked })
        assertEquals(0.5f, motion.last().pressure, 0f)
        assertEquals(0.25f, motion.last().size, 0f)
        assertEquals(6f, motion.last().touchMajor, 0f)
        assertEquals(3f, motion.last().touchMinor, 0f)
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
    fun touchButtonsAreNotAndroidMouseButtonMasks() {
        request("a" to "${moveTo(10, 20)}, $SECOND_DOWN, $DOWN, $UP, $SECOND_UP")
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), motion.map { it.action })
        assertEquals(listOf(0, 0), motion.map { it.buttonState })
    }

    @Test
    fun rejectedUpWithoutProofOfWindowLossStillFails() {
        pen("${moveTo(10, 20)}, $DOWN")
        rejectPenUp = true
        assertThrows(AppiumException::class.java) { pen(UP) }
        assertEquals(MotionEvent.ACTION_CANCEL, motion.last().action)
    }

    @Test
    fun clearingOneInterruptedPenKeepsOtherReleasesAndItsPosition() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        request("finger" to "${moveTo(10, 20)}, $DOWN")
        pen("${moveTo(30, 40)}, $DOWN")
        val states = InputStateTable.getInputStateTableOfSession(sessionId)
        states.clearPressedPointer("pen")
        assertEquals(listOf("k", "finger"), states.cancelList.map { it.id })
        val count = motion.size
        pen(UP)
        assertEquals(count, motion.size)
        pen("$DOWN, $UP")
        assertEquals(30f, motion.last().x, 0f)
        assertEquals(40f, motion.last().y, 0f)
        release()
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        assertEquals(MotionEvent.TOOL_TYPE_FINGER, motion.last().getToolType(0))
        assertEquals(MotionEvent.ACTION_UP, motion.last().action)
    }

    @Test
    fun failedMouseReleaseStillReleasesOtherSourcesAndResetsIds() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        request("finger" to "${moveTo(10, 20)}, $DOWN")
        perform("""{"type":"pointer","id":"mouse","parameters":{"pointerType":"mouse"},"actions":[$DOWN]}""")
        rejectMouseUp = true
        assertThrows(AppiumException::class.java) { release() }
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP),
                motion.filter { it.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER }.map { it.action })
        assertEquals(MotionEvent.ACTION_CANCEL, motion.last().action)
        release()
        perform("""{"type":"key","id":"mouse","actions":[$PAUSE]}""")
        assertEquals(5, motion.size)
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
    @Config(sdk = [28], shadows = [TestKeyMap::class])
    fun discardedTextSourceDoesNotBlockReleaseOfEarlierInputState() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val editor = EditText(activity)
        activity.setContentView(editor)
        editor.requestFocus()
        sendKey("keyDown", "a", "held")
        request("existing" to moveTo(10, 20))

        val invalidMove = moveTo(-1, 20)
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            perform("""{"type":"key","id":"text","actions":[{"type":"keyDown","value":"\u0436"}]},
                {"type":"pointer","id":"bad","actions":[$PAUSE, $invalidMove]}""")
        }
        assertEquals("\u0436", editor.text.toString())

        release()
        release()
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        // Release Actions must free the previous pointer ID for another source type.
        sendKey("keyDown", "a", "existing")
        sendKey("keyUp", "a", "existing")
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

    @Test
    fun badMoveBeforeInjectionPreservesHeldInputs() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            request("c" to "$PAUSE, $DOWN", "b" to "${moveTo(30, 40)}, ${moveTo(-10, 20)}")
        }
        EspressoViewsCache.put("stale", ViewState(View(ApplicationProvider.getApplicationContext())))
        EspressoViewsCache.clearView("stale")
        assertThrows(StaleElementException::class.java) {
            request("b" to MOVE_TO_UNKNOWN_ELEMENT.replace("unknown", "stale"))
        }
        perform("""{"type":"key","id":"b","actions":[$PAUSE]}""")
        assertEquals(listOf(KeyEvent.ACTION_DOWN), keyActions)
        request("a" to UP)
        release()
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_UP 0@10,20"), events)
    }

    @Test
    fun invalidMovePreventsAnEarlierPressAndKeyInTheSameTick() {
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            perform("""{"type":"pointer","id":"a","actions":[${moveTo(10, 20)}, $DOWN]},
                {"type":"key","id":"k","actions":[$PAUSE, $SHIFT_DOWN]},
                {"type":"pointer","id":"b","actions":[$PAUSE, ${moveTo(-1, 20)}]}""")
        }
        assertEquals(emptyList<String>(), events)
        assertEquals(emptyList<Int>(), keyActions)
    }

    @Test
    fun invalidMoveCancelsAnEarlierTickWithoutDispatchingUpOrShift() {
        assertThrows(MoveTargetOutOfBoundsException::class.java) {
            perform("""{"type":"pointer","id":"a","actions":[${moveTo(10, 20)}, $DOWN, $UP]},
                {"type":"key","id":"k","actions":[$PAUSE, $PAUSE, $SHIFT_DOWN]},
                {"type":"pointer","id":"b","actions":[$PAUSE, $PAUSE, ${moveTo(-1, 20)}]}""")
        }
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_CANCEL 0@10,20"), events)
        assertEquals(emptyList<Int>(), keyActions)
    }

    @Test
    fun relativeMovesDefaultOnlyMissingOffsetsAndButtonsToZero() {
        request("a" to """${moveTo(10, 20)},
            {"type":"pointerMove","origin":"pointer","x":3},
            {"type":"pointerMove","origin":"pointer","y":-2},
            {"type":"pointerMove","origin":"pointer"},
            {"type":"pointerDown"}, {"type":"pointerUp"}""")
        assertEquals(listOf("ACTION_DOWN 0@13,18", "ACTION_UP 0@13,18"), events)
    }

    @Test
    fun rejectMalformedActionsBeforeAnyTap() {
        val invalid = listOf(
            """{"type":"POINTER_DOWN","button":0}""", """{"type":"pointerMove","x":0,"y":0,"origin":{}}""",
            """{"type":"pointerMove","x":1}""", """{"type":"pointerMove","x":"1","y":0}""",
            """{"type":"pause","duration":null}""", """{"type":"pause","duration":-1}""", """{"type":"pause","duration":1.5}""",
            """{"type":"pause","duration":9007199254740992}""", """{"type":"pointerUp","button":null}""",
            """{"type":"pointerMove","origin":"viewport","y":1}""",
            """{"type":"pointerMove","origin":"pointer","x":null}""",
            """{"type":"pointerMove","origin":"pointer","y":"0"}""",
            """{"type":"pointerMove","origin":{"${Origin.ELEMENT}":"unknown"},"x":"0"}""",
            """{"type":"pointerMove","origin":null,"x":0,"y":0}""",
            """{"type":"pointerDown","button":0.5}""", """{"type":"pointerDown","button":"0"}"""
        )
        val invalidProperties = listOf(
            "width" to "-1", "height" to "null", "tiltX" to "-91", "tiltY" to "0.1",
            "twist" to "360", "tangentialPressure" to "1.1", "altitudeAngle" to "1.6", "azimuthAngle" to "-1"
        )
        for (action in invalid + invalidProperties.map { (name, value) ->
            """{"type":"pointerDown","button":0,"$name":$value}"""
        }) {
            assertThrows(action, InvalidArgumentException::class.java) {
                request("a" to "$DOWN, $UP, $action")
            }
        }
        assertThrows(InvalidArgumentException::class.java) { request("a" to DOWN, "a" to UP) }
        assertThrows(InvalidArgumentException::class.java) {
            perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":1}]}""")
        }
        assertEquals(emptyList<String>(), events)
        assertEquals(emptyList<Int>(), keyActions)
    }

    @Test
    fun validatesSourceTypesAndIdsBeforeDispatch() {
        for (bad in listOf(
            """{"type":"pointer","id":1,"actions":[]}""",
            """{"type":"pointer","id":"b","parameters":null,"actions":[]}""",
            """{"type":"POINTER","id":"b","actions":[]}""",
            """{"type":"pointer","id":"b","parameters":{"pointerType":"finger"},"actions":[]}""",
            """{"type":"none","id":"b","actions":[$DOWN]}"""
        )) {
            assertThrows(bad, InvalidArgumentException::class.java) {
                perform("""{"type":"pointer","id":"a","actions":[$DOWN, $UP]}, $bad""")
            }
        }
        perform("""{"type":"key","id":"a","actions":[$PAUSE]}""")
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun acceptsPauseOnlySourcesAndPointerBoundaries() {
        perform("""{"type":"none","id":"clock","actions":[{"type":"pause"}, $PAUSE]}""")
        request("a" to """{"type":"pointerMove","x":10.25,"y":20.5,"width":0,"height":0,
            "tiltX":-90,"tiltY":90,"twist":359,"tangentialPressure":-1,
            "altitudeAngle":0,"azimuthAngle":0}, $DOWN, $UP""")
        assertEquals(listOf("ACTION_DOWN 0@10,21", "ACTION_UP 0@10,21"), events)
    }

    @Test
    fun omittedPointerTypeContinuesAsTouchAcrossCommands() {
        perform("""{"type":"pointer","id":"p","actions":[${moveTo(10, 20)},$DOWN]}""")
        perform("""{"type":"pointer","id":"p","parameters":{},"actions":[${moveTo(30, 40)}]}""")
        request("p" to UP)
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_MOVE 0@30,40", "ACTION_UP 0@30,40"), events)
        for (event in motion) {
            assertEquals(MotionEvent.TOOL_TYPE_FINGER, event.getToolType(0))
            assertEquals(0, event.buttonState)
            assertEquals(motion.first().downTime, event.downTime)
        }
    }

    @Test
    fun nativeMouseTracksButtonsAcrossCommands() {
        fun mouse(actions: String) = perform("""{"type":"pointer","id":"m","parameters":{"pointerType":"mouse"},"actions":[$actions]}""")
        mouse("${moveTo(10,20)}, $DOWN, $SECOND_DOWN")
        mouse("$UP, ${moveTo(30,40)}")
        release()
        assertEquals(listOf(7, 0, 2, 2, 2, 1), motion.map { it.action })
        assertEquals(listOf(0, 1, 5, 4, 4, 0), motion.map { it.buttonState })
        assertEquals(1, motion.drop(1).map { it.downTime }.distinct().size)
        for (event in motion) {
            assertEquals(android.view.InputDevice.SOURCE_MOUSE, event.source)
            assertEquals(MotionEvent.TOOL_TYPE_MOUSE, event.getToolType(0))
        }
    }

    @Test
    fun onlyThePenBarrelButtonSetsAStylusBit() {
        for (button in listOf(1, 2, 3, 4)) {
            perform("""{"type":"pointer","id":"pen","parameters":{"pointerType":"pen"},"actions":[
                ${moveTo(20, 30)}, {"type":"pointerDown","button":$button},
                ${moveTo(30, 40)}, {"type":"pointerUp","button":$button}]}""")
            assertEquals(List(4) { MotionEvent.ACTION_HOVER_MOVE }, motion.takeLast(4).map { it.action })
            val expected = if (button == 2) MotionEvent.BUTTON_STYLUS_PRIMARY else 0
            assertEquals(listOf(0, expected, expected, 0), motion.takeLast(4).map { it.buttonState })
        }
    }

    @Test
    fun releasePreservesPenAxesAndClearsBarrelButton() {
        perform("""{"type":"pointer","id":"pen","parameters":{"pointerType":"pen"},"actions":[
            ${moveTo(20, 30)}, {"type":"pointerDown","button":0,"pressure":0.25,"tiltX":45}, $BARREL_DOWN]}""")
        release()
        val up = motion.last()
        assertEquals(MotionEvent.ACTION_UP, up.action)
        assertEquals(MotionEvent.TOOL_TYPE_STYLUS, up.getToolType(0))
        assertEquals(0, up.buttonState)
        assertEquals(0.25f, up.pressure, 0.001f)
        assertEquals(0.785f, up.getAxisValue(MotionEvent.AXIS_TILT), 0.001f)
    }

    @Test
    fun penKeepsTiltAndPressureUntilCancelled() {
        perform("""{"type":"pointer","id":"pen","parameters":{"pointerType":"pen"},"actions":[
            ${moveTo(20, 30)}, {"type":"pointerDown","button":0,"pressure":0.25,"tiltX":45},
            {"type":"pointerMove","x":30,"y":40,"altitudeAngle":0.5,"azimuthAngle":0},
            {"type":"pointerCancel"}]}""")
        assertEquals(listOf(7, 0, 2, 3), motion.map { it.action })
        assertEquals(listOf(0, 0, 0, 0), motion.map { it.buttonState })
        val down = motion[1]
        assertEquals(android.view.InputDevice.SOURCE_STYLUS, down.source)
        assertEquals(MotionEvent.TOOL_TYPE_STYLUS, down.getToolType(0))
        assertEquals(0.25f, down.pressure, 0.001f)
        assertEquals(0.785f, down.getAxisValue(MotionEvent.AXIS_TILT), 0.001f)
        assertEquals(1.571f, down.orientation, 0.001f)
        assertEquals(1.071f, motion[2].getAxisValue(MotionEvent.AXIS_TILT), 0.001f)
        assertEquals(30f, motion.last().x, 0f)
    }

    @Test
    @org.robolectric.annotation.Config(sdk = [28])
    fun wheelConservesBothDeltasAndUsesMouseSource() {
        perform("""{"type":"wheel","id":"w","actions":[
            {"type":"scroll","x":10,"y":20,"deltaX":31,"deltaY":-93,"duration":60}, $PAUSE]}""")
        val config = android.view.ViewConfiguration.get(ApplicationProvider.getApplicationContext())
        for (event in motion) {
            assertEquals(MotionEvent.ACTION_SCROLL, event.action)
            assertEquals(android.view.InputDevice.SOURCE_MOUSE, event.source)
            assertEquals(10f, event.x, 0f)
            assertEquals(20f, event.y, 0f)
        }
        fun pixels(axis: Int, factor: Float) = motion.sumOf { (it.getAxisValue(axis) * factor).toInt() }
        assertEquals(31, pixels(MotionEvent.AXIS_HSCROLL, config.scaledHorizontalScrollFactor))
        assertEquals(93, pixels(MotionEvent.AXIS_VSCROLL, config.scaledVerticalScrollFactor))
    }

    @Test
    @Config(sdk = [28])
    fun wheelRejectsFractionalCoordinatesBeforeDispatch() {
        for ((x, y) in listOf(1.5 to 2, 1 to 2.5)) {
            assertThrows(InvalidArgumentException::class.java) {
                perform("""{"type":"wheel","id":"w","actions":[
                    {"type":"scroll","x":10,"y":20,"deltaX":0,"deltaY":1},
                    {"type":"scroll","x":$x,"y":$y,"deltaX":0,"deltaY":1}]}""")
            }
        }
        assertEquals(0, motion.size)
    }

    @Test
    fun wheelRejectsInvalidOriginsAndDeltasBeforeDispatch() {
        for (bad in listOf(""""deltaY":0.5""", """"deltaY":1,"origin":"pointer"""", """"deltaY":null""")) {
            assertThrows(InvalidArgumentException::class.java) {
                perform("""{"type":"wheel","id":"w","actions":[
                    {"type":"scroll","x":0,"y":0,"deltaX":1,"deltaY":1},
                    {"type":"scroll","x":0,"y":0,"deltaX":0,$bad}]}""")
            }
        }
        assertThrows(InvalidArgumentException::class.java) {
            perform("""{"type":"wheel","id":"w","actions":[
                {"type":"scroll","origin":{"${Origin.ELEMENT}":"unknown"},"y":0,"deltaX":0,"deltaY":1}]}""")
        }
        assertEquals(0, motion.size)
    }

    @Test
    fun splitDragEndsAtTheRequestedPixelAndForgetsReleasedButtons() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        request("a" to """{"type":"pointerMove","duration":50,"x":120,"y":20}""")
        request("a" to UP)
        assertEquals("ACTION_UP 0@120,20", events.last())
        val table = io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable.getInputStateTableOfSession(sessionId)
        assertEquals(0, table.cancelList.size)
    }

    @Test
    fun sessionContactsDoNotLeakBetweenAdapters() {
        request("a" to "${moveTo(10,20)}, $DOWN")
        val other = Gson().fromJson("""{"actions":[{"type":"pointer","parameters":{"pointerType":"touch"},
            "id":"a","actions":[${moveTo(30,40)},$DOWN,$UP]}]}""", Actions::class.java)
        other.adapter = newAdapter()
        other.perform(UUID.randomUUID().toString())
        request("a" to UP)
        assertEquals(listOf("ACTION_DOWN 0@10,20", "ACTION_DOWN 0@30,40",
            "ACTION_UP 0@30,40", "ACTION_UP 0@10,20"), events)
    }

    @Test
    fun slowInjectionStillYieldsBetweenSamplesWithoutWaitingPastTheDeadline() {
        val waits = mutableListOf<Long>()
        val samples = mutableListOf<Pair<Long, Int>>()
        val adapter = object : io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter() {
            var now = 0L
            override fun tickTime() = now
            override fun pointerMoveIntervalDuration() = 5
            override fun sleep(duration: Float) {
                waits.add(duration.toLong())
                now += duration.toLong()
            }
            override fun scroll(x: Float, y: Float, deltaX: Int, deltaY: Int,
                                keys: io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState) {
                samples.add(now to deltaY)
                now += 6
            }
        }
        val command = Gson().fromJson("""{"actions":[{"type":"wheel","id":"w","actions":[
            {"type":"scroll","x":10,"y":20,"deltaX":0,"deltaY":23,"duration":23}
        ]}]}""", Actions::class.java)
        command.adapter = adapter
        command.perform(sessionId)
        assertEquals(listOf(5L, 5L, 1L), waits)
        assertEquals(listOf(5L to 5, 16L to 11, 23L to 7), samples)
    }

    @Test
    fun wheelAndPointerShareThePauseClockButKeepTheirOwnEndpoints() {
        val scrolls = mutableListOf<Pair<Long, Int>>()
        val adapter = object : io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter() {
            var now = 0L
            override fun tickTime() = now
            var reachedTargetAt: Long? = null
            override fun sleep(duration: Float) {
                if (reachedTargetAt == null && getPointerMoveEvents().lastOrNull()?.x == 30f) {
                    reachedTargetAt = now
                }
                now += duration.toLong()
            }
            override fun scroll(x: Float, y: Float, deltaX: Int, deltaY: Int,
                                keys: io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState) {
                scrolls.add(now to deltaY)
            }
        }
        val command = Gson().fromJson("""{"actions":[
            {"type":"wheel","id":"wheel","actions":[{"type":"scroll","x":10,"y":20,"deltaX":0,"deltaY":51}]},
            {"type":"pointer","id":"mouse","parameters":{"pointerType":"mouse"},"actions":[{"type":"pointerMove","x":30,"y":40,"duration":20}]},
            {"type":"none","id":"clock","actions":[{"type":"pause","duration":80}]}
        ]}""", Actions::class.java)
        command.adapter = adapter
        command.perform(sessionId)
        assertEquals(20L, adapter.reachedTargetAt)
        assertEquals(80L, adapter.now)
        assertEquals(51, scrolls.sumOf { it.second })
        assertEquals(80L, scrolls.last().first)
        assertEquals(30f, adapter.getPointerMoveEvents().last().x, 0f)
    }

    @Test
    fun sessionTeardownCancelsContactsAndReleasesKeysUsingAFreshController() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"z"}]}""")
        perform("""{"type":"pointer","id":"m","parameters":{"pointerType":"mouse"},"actions":[${moveTo(30,40)}, $DOWN]}""")
        val table = io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
        table.endSession(sessionId) { newAdapter() }
        table.endSession(sessionId) { error("Session should already be gone") }
        assertEquals(listOf("ACTION_CANCEL 0@10,20", "ACTION_CANCEL 0@30,40"), events.takeLast(2))
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        perform("""{"type":"key","id":"a","actions":[$PAUSE]}""")
    }

    @Test
    fun shiftBetweenContactsOnlyAffectsTheSecondDown() {
        perform("""{"type":"pointer","id":"a","parameters":{"pointerType":"touch"},"actions":[$DOWN]},
            {"type":"key","id":"k","actions":[{"type":"keyDown","value":"\uE008"}]},
            {"type":"pointer","id":"b","parameters":{"pointerType":"touch"},"actions":[$DOWN]}""")
        assertEquals(listOf(0, 1), keysSeenByMotion)
        assertEquals(listOf(false, true), motion.map { it.metaState and KeyEvent.META_SHIFT_ON != 0 })
        release()
    }

    @Test
    fun releaseLiftsTheFingerBeforeTheEarlierShiftKey() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"\uE008"}]}""")
        request("a" to DOWN)
        release()
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), motion.map { it.action })
        assertEquals(listOf(1, 1), keysSeenByMotion)
    }

    @Test
    fun repeatsKeepTheirCountAndFirstDownTimeWithTouchAndAcrossRequests() {
        val down = """{"type":"keyDown","value":"a"}"""
        val up = """{"type":"keyUp","value":"a"}"""
        val tap = """{"type":"pointer","id":"p","parameters":{"pointerType":"touch"},
            "actions":[${moveTo(10, 20)}, $DOWN, $UP]}"""
        fun keyboard(actions: String) = """{"type":"key","id":"k","actions":[$actions]}"""

        perform("${keyboard("$down,$down,$up")},$tap")
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), motion.map { it.action })
        perform("$tap,${keyboard("$down,$down")}")
        perform(keyboard(down))
        release()
        release()

        assertEquals(listOf(0, 1, 0, 0, 1, 2, 0), keys.map { it.repeatCount })
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 1), keyActions)
        assertEquals(1, keys.take(3).map { it.downTime }.distinct().size)
        assertEquals(1, keys.drop(3).map { it.downTime }.distinct().size)
    }

    @Test
    fun mappedKeyUpUsesTheCurrentModifiersAcrossRequests() {
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyDown","value":"\uE008"},{"type":"keyDown","value":"a"}]}""")
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyUp","value":"\uE008"},{"type":"keyUp","value":"a"},
            {"type":"keyDown","value":"a"},{"type":"keyDown","value":"\uE008"},
            {"type":"keyUp","value":"a"},{"type":"keyUp","value":"\uE008"}]}""")
        val letters = keys.filter { it.keyCode == KeyEvent.KEYCODE_A }
        assertEquals(listOf(true, false, false, true), letters.map { it.isShiftPressed })
    }

    @Test
    fun rightMetaIsAppliedToArrowKeysAndReleasedOnTheRight() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"\uE053"},
            {"type":"keyDown","value":"\uE012"},{"type":"keyUp","value":"\uE012"}]}""")
        release()
        assertEquals(listOf(KeyEvent.KEYCODE_META_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_META_RIGHT), keys.map { it.keyCode })
        assertEquals(listOf(true, true, true, false), keys.map { it.isMetaPressed })
        assertTrue(keys[1].hasModifiers(KeyEvent.META_META_RIGHT_ON))
        assertTrue(keys[2].hasModifiers(KeyEvent.META_META_RIGHT_ON))
    }

    @Test
    fun leftShiftDoesNotRepeatOrReleaseRightShift() {
        perform("""{"type":"key","id":"k","actions":[{"type":"keyDown","value":"\uE050"}]}""")
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyDown","value":"\uE008"},{"type":"keyDown","value":"\uE008"},
            {"type":"keyUp","value":"\uE008"},{"type":"keyDown","value":"\uE012"}]}""")
        release()
        val left = KeyEvent.KEYCODE_SHIFT_LEFT
        val right = KeyEvent.KEYCODE_SHIFT_RIGHT
        val arrow = KeyEvent.KEYCODE_DPAD_LEFT
        assertEquals(listOf(right, left, left, left, arrow, arrow, right), keys.map { it.keyCode })
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0), keys.map { it.repeatCount })
        val rightOnly = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
        val both = rightOnly or KeyEvent.META_SHIFT_LEFT_ON
        assertEquals(listOf(rightOnly, both, both, rightOnly, rightOnly, rightOnly, 0), keys.map { it.metaState })
    }

    @Test
    fun oppositeSideUpClearsTheModifierBeforeTheNextKey() {
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyDown","value":"\uE009"},{"type":"keyUp","value":"\uE051"},
            {"type":"keyDown","value":"\uE012"}]}""")
        release()
        assertEquals(listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_LEFT,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT), keys.map { it.keyCode })
        assertEquals(0, keys[2].metaState)
    }

    @Test
    fun numpadAndDigitStillReleaseTheSameNormalizedKey() {
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyDown","value":"\uE01B"},{"type":"keyUp","value":"1"}]}""")
        assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), keyActions)
        release()
        assertEquals(2, keys.size)
    }

    @Test
    fun releaseLiftsBothSidesInReverseOrder() {
        perform("""{"type":"key","id":"k","actions":[
            {"type":"keyDown","value":"\uE009"},{"type":"keyDown","value":"\uE051"}]}""")
        release()
        release()
        val left = KeyEvent.KEYCODE_CTRL_LEFT
        val right = KeyEvent.KEYCODE_CTRL_RIGHT
        assertEquals(listOf(left, right, right, left), keys.map { it.keyCode })
        assertEquals(listOf(0, 0, 1, 1), keyActions)
        assertTrue(keys[2].hasModifiers(KeyEvent.META_CTRL_LEFT_ON))
        assertEquals(0, keys.last().metaState)
    }

    @Test
    fun motionCombinesOnlyTheHeldSidesAcrossKeyboards() {
        perform("""{"type":"key","id":"a","actions":[{"type":"keyDown","value":"\uE00A"}]},
            {"type":"key","id":"b","actions":[{"type":"keyDown","value":"\uE052"}]}""")
        request("finger" to DOWN)
        perform("""{"type":"key","id":"b","actions":[{"type":"keyUp","value":"\uE052"}]}""")
        request("finger" to UP)
        release()
        val left = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        assertEquals(listOf(left or KeyEvent.META_ALT_RIGHT_ON, left), motion.map { it.metaState })
    }

    @Test
    fun stalePositionCannotStartAPressInAnotherPaneOrDispatchEarlierKeys() {
        val adapter = object : DummyW3CActionAdapter() {
            override var viewportTop = 0
            var keyDowns = 0
            override fun keyDown(keyDownEvent: W3CKeyEvent) { keyDowns++ }
        }
        fun performInPane(kind: String, actions: String, keyboard: String = "") {
            val command = Gson().fromJson("""{"actions":[$keyboard{"type":"pointer","id":"$kind",
                "parameters":{"pointerType":"$kind"},"actions":[$actions]}]}""", Actions::class.java)
            command.adapter = adapter
            command.perform(sessionId)
        }

        val key = """{"type":"key","id":"k","actions":[{"type":"keyDown","value":"a"}]},"""
        for (kind in listOf("touch", "pen")) {
            adapter.viewportTop = 0
            performInPane(kind, moveTo(20, 30))
            adapter.viewportTop = 500
            assertThrows(MoveTargetOutOfBoundsException::class.java) { performInPane(kind, DOWN, key) }
            assertEquals(0, adapter.keyDowns)
            assertEquals(0, InputStateTable.getInputStateTableOfSession(sessionId).cancelList.size)
            performInPane(kind, "${moveTo(20, 530)}, $DOWN, $UP")
        }
    }

    @Test
    fun splitScreenMovesUseAbsoluteCoordinatesAndRejectTheOtherPane() {
        val adapter = object : DummyW3CActionAdapter() {
            override val viewportLeft = 210
            override val viewportTop = 900
            override val viewportWidth = 200L
            override val viewportHeight = 400L
        }
        fun move(x: Int, y: Int) {
            val command = Gson().fromJson("""{"actions":[{"type":"pointer","id":"finger",
                "parameters":{"pointerType":"touch"},"actions":[${moveTo(x, y)}]}]}""", Actions::class.java)
            command.adapter = adapter
            command.perform(sessionId)
        }

        move(210, 900)
        move(409, 1299)
        assertThrows(MoveTargetOutOfBoundsException::class.java) { move(209, 900) }
        assertThrows(MoveTargetOutOfBoundsException::class.java) { move(210, 899) }
        assertThrows(MoveTargetOutOfBoundsException::class.java) { move(410, 900) }
        assertThrows(MoveTargetOutOfBoundsException::class.java) { move(210, 1300) }
    }

    @Test
    fun fractionalTouchAtTheLastPixelStaysInBounds() {
        val adapter = newAdapter()
        val x = adapter.viewportWidth - 0.25
        val y = adapter.viewportHeight - 0.25
        request("a" to """{"type":"pointerMove","duration":0,"x":$x,"y":$y},$DOWN,$UP""")
        assertEquals(2, motion.size)
        for (event in motion) {
            assertEquals(adapter.viewportWidth - 1f, event.x, 0f)
            assertEquals(adapter.viewportHeight - 1f, event.y, 0f)
        }
    }

    private fun dragWithClock(vararg moves: Pair<String, String>) {
        val sources = moves.joinToString { (id, move) ->
            """{"type":"pointer","id":"$id","parameters":{"pointerType":"touch"},"actions":[$move]}"""
        }
        val actions = Gson().fromJson("""{"actions":[$sources]}""", Actions::class.java)
        actions.adapter = object : W3CActionAdapter by newAdapter() {
            private var slept = 0L
            // Each synchronous injection consumes part of the tick.
            override fun tickTime() = slept + motion.size * 8L
            override fun sleep(duration: Float) { slept += duration.toLong() }
        }
        actions.perform(sessionId)
    }

    @Test
    fun parallelSwipesKeepTheirSpanDuringSlowInjection() {
        request("a" to "${moveTo(10, 20)}, $DOWN", "b" to "${moveTo(50, 20)}, $DOWN")
        dragWithClock(
            "a" to """{"type":"pointerMove","duration":100,"x":110,"y":20}""",
            "b" to """{"type":"pointerMove","duration":100,"x":150,"y":20}"""
        )
        val moves = motion.filter { it.actionMasked == MotionEvent.ACTION_MOVE }
        assertTrue(moves.size > 1)
        for (event in moves) {
            assertEquals(40f, event.getX(1) - event.getX(0), 0f)
        }
        assertEquals(110f, moves.last().getX(0), 0f)
        release()
    }

    @Test
    fun subpixelStepsOnlyInjectNewPixelsOrChangedContactProperties() {
        request("a" to "${moveTo(10, 20)}, $DOWN")
        dragWithClock("a" to """{"type":"pointerMove","duration":5000,"x":20,"y":20}""")
        assertEquals((10..20).toList(), motion.map { it.x.toInt() })
        request("a" to """{"type":"pointerMove","duration":0,"x":20.25,"y":20,"pressure":0.5}""")
        assertEquals(12, motion.size)
        assertEquals(0.5f, motion.last().pressure, 0f)
        release()
    }

    @Test
    fun aPenMoveDoesNotOvertakeAnEarlierTouchMove() {
        request("finger" to "${moveTo(10, 20)}, $DOWN")
        pen("${moveTo(50, 60)}, $DOWN")
        motion.clear()
        perform("""
            {"type":"pointer","id":"finger","parameters":{"pointerType":"touch"},"actions":[${moveTo(20, 20)}]},
            {"type":"pointer","id":"pen","parameters":{"pointerType":"pen"},"actions":[${moveTo(60, 60)}]}
        """)
        assertEquals(listOf(20f, 60f), motion.map { it.x })
        release()
    }

    @Test
    fun instantMovePrecedesTheNextFingerDownInTheSameTick() {
        request("a" to "${moveTo(10, 20)}, $DOWN", "b" to moveTo(50, 60))
        request("a" to """{"type":"pointerMove","x":30,"y":20,"duration":0,"pressure":0.75}""",
                "b" to DOWN)

        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN),
                motion.map { it.actionMasked })
        assertEquals(30f, motion.last().getX(0), 0f)
        assertEquals(0.75f, motion.last().getPressure(0), 0f)
        release()
    }

    @Test
    fun fractionalMoveNeverOvershootsEitherEndpoint() {
        val adapter = object : io.appium.espressoserver.lib.helpers.w3c.adapter.DummyW3CActionAdapter() {
            var now = 0L
            override fun tickTime() = now
            override fun pointerMoveIntervalDuration() = 25
            override fun sleep(duration: Float) { now += duration.toLong() }
        }
        val command = Gson().fromJson("""{"actions":[{"type":"pointer","id":"m","parameters":{"pointerType":"mouse"},"actions":[
            {"type":"pointerMove","x":0.75,"y":0,"duration":0},$DOWN,
            {"type":"pointerMove","x":0,"y":0.75,"duration":100}
        ]}]}""", Actions::class.java)
        command.adapter = adapter
        command.perform(sessionId)
        val moves = adapter.getPointerMoveEvents()
        assertEquals(0f, moves.last().x, 0f)
        assertEquals(0.75f, moves.last().y, 0f)
        assertEquals(true, moves.any { it.x in 0.01f..0.74f })
        assertEquals(true, moves.zipWithNext().all { (a, b) -> b.x <= a.x && b.y >= a.y })
    }

    private fun moveTo(x: Int, y: Int) = """{"type": "pointerMove", "duration": 0, "x": $x, "y": $y}"""

    companion object {
        private const val SHIFT_DOWN = """{"type":"keyDown","value":"\uE008"}"""
        private const val DOWN = """{"type": "pointerDown", "button": 0}"""
        private const val SECOND_DOWN = """{"type": "pointerDown", "button": 1}"""
        private const val SECOND_UP = """{"type": "pointerUp", "button": 1}"""
        private const val UP = """{"type": "pointerUp", "button": 0}"""
        private const val ERASER_DOWN = """{"type":"pointerDown","button":5}"""
        private const val ERASER_UP = """{"type":"pointerUp","button":5}"""
        private const val BARREL_DOWN = """{"type":"pointerDown","button":2}"""
        private const val BARREL_UP = """{"type":"pointerUp","button":2}"""
        private const val PAUSE = """{"type": "pause", "duration": 0}"""
        private const val MOVE_TO_UNKNOWN_ELEMENT =
            """{"type": "pointerMove", "duration": 0, "x": 0, "y": 0, "origin": {"element-6066-11e4-a52e-4f735466cecf": "unknown"}}"""
    }
}
