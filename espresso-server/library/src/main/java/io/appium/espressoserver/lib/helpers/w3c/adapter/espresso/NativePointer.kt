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
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

internal object NativePointer {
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
        inject(controller, MotionEvent.ACTION_SCROLL, now, now, coords, 0, keys)
    }

    private fun inject(controller: UiController, action: Int, downTime: Long, time: Long,
                       coords: MotionEvent.PointerCoords, mask: Int, keys: KeyInputState?) {
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
        val source = InputDevice.SOURCE_MOUSE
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
