package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.content.Context
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.test.espresso.InjectEventSecurityException
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.MoveTargetOutOfBoundsException
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import kotlin.math.*

internal class NativePointer(type: PointerType) {
    private val pen = type == PointerType.PEN
    private var tool = if (pen) MotionEvent.TOOL_TYPE_STYLUS else MotionEvent.TOOL_TYPE_MOUSE
    private var window: PointerWindow? = null
    private var downTime: Long? = null
    private var x = 0f
    private var y = 0f

    val lostWindow get() = window?.disappeared() == true

    fun update(controller: UiController, x: Float, y: Float, buttons: Set<Int>,
               keys: KeyInputState?, properties: TouchProperties) {
        // A pen can hover with its barrel button pressed. A mouse drags with any button.
        val pressed = if (pen) PEN_TIP in buttons || PEN_ERASER in buttons else buttons.isNotEmpty()
        // Keep the tool chosen at DOWN through UP or CANCEL, even after the button is gone.
        if (pen && downTime == null) {
            tool = if (PEN_ERASER in buttons) MotionEvent.TOOL_TYPE_ERASER else MotionEvent.TOOL_TYPE_STYLUS
        }
        val action = when {
            pressed && downTime == null -> MotionEvent.ACTION_DOWN
            pressed -> MotionEvent.ACTION_MOVE
            downTime != null -> MotionEvent.ACTION_UP
            else -> MotionEvent.ACTION_HOVER_MOVE
        }
        send(controller, action, x, y, buttons, keys, properties)
    }

    private fun send(controller: UiController, action: Int, x: Float, y: Float, buttons: Set<Int>,
                     keys: KeyInputState?, properties: TouchProperties) {
        val time = SystemClock.uptimeMillis()
        val hover = action == MotionEvent.ACTION_HOVER_MOVE
        val coords = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            size = properties.size
            pressure = if (hover) 0f else properties.pressure
            if (pen) setPenAxes(properties)
        }
        val mask = if (pen) {
            // Only the barrel sets an Android button bit. The tool identifies the eraser.
            if (PEN_BARREL_BUTTON in buttons) MotionEvent.BUTTON_STYLUS_PRIMARY else 0
        } else {
            buttons.fold(0) { bits, button -> bits or mouseButtonMask(button) }
        }
        this.x = x
        this.y = y
        if (action == MotionEvent.ACTION_DOWN) {
            window = PointerWindow.at(x, y)
            downTime = time
        }
        // If Android refuses a press, cleanup still needs the attempted position and time.
        inject(controller, action, downTime ?: time, time, coords, mask, keys, tool)
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            window = null
            downTime = null
        }
    }

    fun cancel(controller: UiController) {
        if (downTime != null) send(controller, MotionEvent.ACTION_CANCEL, x, y, emptySet(), null, TouchProperties(0f))
    }

    private fun mouseButtonMask(button: Int): Int = when (button) {
        0 -> MotionEvent.BUTTON_PRIMARY
        1 -> MotionEvent.BUTTON_TERTIARY
        2 -> MotionEvent.BUTTON_SECONDARY
        3 -> MotionEvent.BUTTON_BACK
        4 -> MotionEvent.BUTTON_FORWARD
        else -> 0
    }

    private fun MotionEvent.PointerCoords.setPenAxes(p: TouchProperties) {
        // WebDriver azimuth starts at +X. Android orientation starts at -Y.
        val tx = tan(Math.toRadians((p.tiltX ?: 0).toDouble()))
        val ty = tan(Math.toRadians((p.tiltY ?: 0).toDouble()))
        val tilt = p.altitudeAngle?.let { PI / 2 - it } ?: atan(hypot(tx, ty))
        val azimuth = p.azimuthAngle ?: atan2(ty, tx)
        orientation = if (tilt == 0.0) 0f else atan2(cos(azimuth), -sin(azimuth)).toFloat()
        setAxisValue(MotionEvent.AXIS_TILT, tilt.toFloat())
        touchMajor = max(p.width ?: 1f, p.height ?: 1f)
        touchMinor = min(p.width ?: 1f, p.height ?: 1f)
    }

    companion object {
        private const val PEN_TIP = 0
        private const val PEN_BARREL_BUTTON = 2
        private const val PEN_ERASER = 5

        fun scroll(controller: UiController, context: Context, x: Float, y: Float,
                   dx: Int, dy: Int, keys: KeyInputState) {
            val config = ViewConfiguration.get(context)
            // Android views multiply by the factor and truncate to pixels.
            fun axis(pixels: Int, factor: Float) =
                if (pixels == 0) 0f else (pixels + Math.copySign(0.01f, pixels.toFloat())) / factor
            val coords = MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                setAxisValue(MotionEvent.AXIS_HSCROLL, axis(dx, config.scaledHorizontalScrollFactor))
                setAxisValue(MotionEvent.AXIS_VSCROLL, -axis(dy, config.scaledVerticalScrollFactor))
            }
            val now = SystemClock.uptimeMillis()
            inject(controller, MotionEvent.ACTION_SCROLL, now, now, coords, 0, keys, MotionEvent.TOOL_TYPE_MOUSE)
        }

        private fun inject(controller: UiController, action: Int, downTime: Long, time: Long,
                           coords: MotionEvent.PointerCoords, mask: Int, keys: KeyInputState?, tool: Int) {
            val pointer = MotionEvent.PointerProperties().apply {
                id = 0
                toolType = tool
            }
            val source = if (tool == MotionEvent.TOOL_TYPE_MOUSE) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_STYLUS
            val event = MotionEvent.obtain(downTime, time, action, 1, arrayOf(pointer), arrayOf(coords),
                keys?.toMetaState() ?: 0, mask, 1f, 1f, 0, 0, source, 0)
            try {
                if (!controller.injectMotionEvent(event)) throw AppiumException("Android rejected pointer input")
            } catch (e: InjectEventSecurityException) {
                throw MoveTargetOutOfBoundsException("Pointer outside the application window: ${e.message}")
            } finally {
                event.recycle()
            }
        }
    }
}
