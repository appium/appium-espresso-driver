package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.graphics.Point
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.inspector.WindowInspector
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

/** All app windows, including dialogs and popups. Null means lookup failed. */
internal fun windowRoots(): List<View>? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        return WindowInspector.getGlobalWindowViews()
    }

    // Before API 29 Android has no public API for enumerating window roots.
    return try {
        val type = Class.forName("android.view.WindowManagerGlobal")
        val manager = type.getMethod("getInstance").invoke(null)
        val views = type.getDeclaredField("mViews").apply { isAccessible = true }.get(manager)
        (views as? List<*>)?.filterIsInstance<View>()
    } catch (_: ReflectiveOperationException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
