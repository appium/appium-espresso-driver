package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.graphics.Point
import android.view.MotionEvent
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import kotlin.math.roundToInt

/**
 * Return Android tool type based on W3C pointer type
 * @param pointerType W3C pointer types (TOUCH, PEN, MOUSE)
 * @return Android Motion Event type (FINGER, STYLUS, MOUSE)
 */
@Throws(AppiumException::class)
fun getToolType(pointerType: InputSource.PointerType?): Int {
    @Suppress("REDUNDANT_ELSE_IN_WHEN")
    return if (pointerType == null) {
        MotionEvent.TOOL_TYPE_FINGER
    } else when (pointerType) {
        InputSource.PointerType.TOUCH -> MotionEvent.TOOL_TYPE_FINGER
        InputSource.PointerType.PEN -> MotionEvent.TOOL_TYPE_STYLUS
        InputSource.PointerType.MOUSE -> MotionEvent.TOOL_TYPE_MOUSE
        else -> throw AppiumException(String.format("Invalid tool type: %s", pointerType))
    }
}

/** Keep a validated subpixel target inside the last pixel when rounding for Android. */
internal fun toCoordinates(x: Float, y: Float, width: Long, height: Long): Point =
    Point(x.roundToInt().coerceAtMost(width.toInt() - 1), y.roundToInt().coerceAtMost(height.toInt() - 1))
