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

/**
 * Convert [x,y] coordinates from float to long.
 *
 * Gives warning if the long values are different from the float values
 *
 * @param x X coordinate
 * @param y Y coordinate
 * @return Rounded x and y coordinates
 */
fun toCoordinates(x: Float, y: Float): Point {
    return Point(x.roundToInt(), y.roundToInt())
}