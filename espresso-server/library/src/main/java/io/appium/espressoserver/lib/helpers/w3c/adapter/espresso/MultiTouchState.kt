package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

class MultiTouchState {
    private val touchStates: MutableMap<String, TouchState> = LinkedHashMap()
    private val pressedTouches: MutableList<TouchState> = mutableListOf()
    private var globalKeyInputState: KeyInputState? = null
    private var downEvent: MotionEvent? = null
    private var movePending = false

    // A single Android CANCEL ends all fingers. Never cancel a surviving pane's stream.
    internal val lostWindow get() = pressedTouches.isNotEmpty() &&
            pressedTouches.all { it.window?.disappeared() == true }

    fun dispatch(uiController: UiController, actionType: Int,
                 sourceId: String,
                 x: Long, y: Long,
                 globalKeyInputState: KeyInputState?,
                 properties: TouchProperties = TouchProperties()) {
        val touchState = touchStates.getOrPut(sourceId) { TouchState() }
        if (actionType == MotionEvent.ACTION_MOVE) {
            if (touchState !in pressedTouches) return
            if (touchState.x == x && touchState.y == y && !hasChangedProperties(sourceId, properties)) return
            movePending = true
        }
        touchState.properties = properties
        touchState.x = x
        touchState.y = y

        this.globalKeyInputState = globalKeyInputState

        when (actionType) {
            MotionEvent.ACTION_DOWN -> pointerDown(uiController, touchState)
            MotionEvent.ACTION_UP -> pointerUp(uiController, touchState)
        }
    }

    fun hasChangedProperties(sourceId: String, properties: TouchProperties): Boolean {
        val touch = touchStates[sourceId] ?: return false
        if (touch !in pressedTouches) return false
        val last = touch.properties
        return last.pressure != properties.pressure || last.size != properties.size ||
                last.width != properties.width || last.height != properties.height
    }

    // One Android MOVE contains every pressed finger at the same sample time.
    internal fun flushMoves(uiController: UiController) {
        if (!movePending) return
        movePending = false
        AndroidMotionEvent(uiController).pointerMove(
                pressedTouches.map { it.x }, pressedTouches.map { it.y },
                InputSource.PointerType.TOUCH, globalKeyInputState, downEvent, pressedTouches.map { it.pointerId }, pressedTouches)
    }

    /** Ends the gesture of all pressed fingers without a click. */
    fun cancelAll(uiController: UiController) {
        cancelTouches(uiController, pressedTouches.toList())
    }

    @Throws(AppiumException::class)
    private fun pointerDown(uiController: UiController, touchState: TouchState) {
        if (touchState in pressedTouches) {
            return
        }
        touchState.window = PointerWindow.at(touchState.x.toFloat(), touchState.y.toFloat())
        val usedIds = pressedTouches.map { it.pointerId }
        touchState.pointerId = generateSequence(0) { it + 1 }.first { it !in usedIds }
        if (pressedTouches.isEmpty()) {
            downEvent = null
            downEvent = pointerEvent(uiController, MotionEvent.ACTION_DOWN, listOf(touchState))
        } else {
            pointerEvent(uiController, MotionEvent.ACTION_POINTER_DOWN, pressedTouches + touchState, pressedTouches.size)
        }
        pressedTouches.add(touchState)
    }

    @Throws(AppiumException::class)
    private fun pointerUp(uiController: UiController, touchState: TouchState) {
        if (touchState !in pressedTouches) {
            return
        }
        val touches = pressedTouches.toList()
        pressedTouches.remove(touchState)
        if (pressedTouches.isEmpty()) {
            pointerEvent(uiController, MotionEvent.ACTION_UP, touches)
        } else {
            pointerEvent(uiController, MotionEvent.ACTION_POINTER_UP, touches, touches.indexOf(touchState))
        }
    }

    @Throws(AppiumException::class)
    fun pointerCancel(uiController: UiController) {
        if (pressedTouches.isNotEmpty()) {
            pointerEvent(uiController, MotionEvent.ACTION_CANCEL, pressedTouches)
            movePending = false
        pressedTouches.clear()
        }
    }

    @Throws(AppiumException::class)
    private fun pointerEvent(uiController: UiController, action: Int, touches: List<TouchState>,
                             actionIndex: Int = 0): MotionEvent =
        try {
            injectEvent(uiController, action, touches, actionIndex)
        } catch (e: Exception) {
            cancelTouches(uiController, touches, touches - touches[actionIndex])
            throw e
        }

    /**
     * Android refuses a cancel if its fingers are not the ones that Android knows. After a failed event it is
     * not clear if Android knows the changed finger, so the cancel is tried with and without it.
     */
    private fun cancelTouches(uiController: UiController, vararg possibleTouches: List<TouchState>) {
        for (touches in possibleTouches.filter { it.isNotEmpty() }) {
            try {
                injectEvent(uiController, MotionEvent.ACTION_CANCEL, touches)
                break
            } catch (e: Exception) {
                AndroidLogger.info("Could not cancel ${touches.size} fingers: ${e.message}")
            }
        }
        pressedTouches.clear()
    }

    @Throws(AppiumException::class)
    private fun injectEvent(uiController: UiController, action: Int, touches: List<TouchState>,
                            actionIndex: Int = 0): MotionEvent =
        AndroidMotionEvent(uiController).pointerEvent(
                touches.map { it.x }, touches.map { it.y },
                action, InputSource.PointerType.TOUCH, globalKeyInputState, downEvent, SystemClock.uptimeMillis(),
                touches.map { it.pointerId }, actionIndex, touches)
}
