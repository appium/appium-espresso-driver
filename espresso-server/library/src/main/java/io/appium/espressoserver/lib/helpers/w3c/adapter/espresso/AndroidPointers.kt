package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.graphics.Point
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

/** Only contacts survive a request. Every injection uses the calling adapter's controller. */
internal class AndroidPointers {
    val touches = MultiTouchState()
    private val pens = mutableMapOf<String, PenContact>()

    fun updatePen(controller: UiController, id: String, position: Point, buttons: Set<Int>, keys: KeyInputState?) {
        // Only the tip (button 0) makes contact. The barrel can stay pressed in the air.
        // Eraser input (button 5) is unsupported here and does not start a tip stroke.
        val tipDown = 0 in buttons
        val action = when {
            id !in pens -> if (tipDown) MotionEvent.ACTION_DOWN else return
            !tipDown -> MotionEvent.ACTION_UP
            else -> MotionEvent.ACTION_MOVE
        }
        // Keep the attempted position until Android accepts UP so failure cleanup can cancel it.
        val contact = pens.getOrPut(id) { PenContact(position) }
        contact.position = position
        contact.send(controller, action, buttons, keys)
        if (action == MotionEvent.ACTION_UP) pens.remove(id)
    }

    fun cancelPen(controller: UiController, id: String) {
        pens[id]?.send(controller, MotionEvent.ACTION_CANCEL, emptySet(), null)
        pens.remove(id)
    }

    fun cancelAll(controller: UiController) {
        touches.cancelAll(controller)
        for (id in pens.keys.toList()) {
            try {
                cancelPen(controller, id)
            } catch (e: Exception) {
                AndroidLogger.info("Could not cancel pen: ${e.message}")
            }
        }
        pens.clear()
    }

    private class PenContact(var position: Point) {
        private val downTime = SystemClock.uptimeMillis()

        fun send(controller: UiController, action: Int, buttons: Set<Int>, keys: KeyInputState?) {
            // Tip contact is carried by the action. WebDriver button 2 is the barrel button.
            MotionEventBuilder()
                .withAction(action)
                .withPointerType(PointerType.PEN)
                .withSource(InputDevice.SOURCE_STYLUS)
                .withDownTime(downTime)
                .withX(position.x.toLong())
                .withY(position.y.toLong())
                .withButtonState(if (2 in buttons) MotionEvent.BUTTON_STYLUS_PRIMARY else 0)
                .withMetaState(keys?.toMetaState() ?: 0)
                .build()
                .run(controller)
        }
    }
}
