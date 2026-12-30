package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties

import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

class MultiTouchState {
    private val touchStates: MutableMap<String, TouchState> = LinkedHashMap()
    private val pressedTouches: MutableList<TouchState> = mutableListOf()
    private val pendingTouches: MutableList<Pair<TouchPhase, TouchState>> = mutableListOf()
    private var globalKeyInputState: KeyInputState? = null
    private var button = 0
    private var downEvent: MotionEvent? = null

    fun updateTouchState(actionType: Int,
                         sourceId: String,
                         x: Long, y: Long,
                         globalKeyInputState: KeyInputState?,
                         button: Int?,
                         properties: TouchProperties = TouchProperties()) {
        val touchState = touchStates.getOrPut(sourceId) { TouchState() }
        touchState.properties = properties
        touchState.x = x
        touchState.y = y

        this.globalKeyInputState = globalKeyInputState
        if (button != null) {
            this.button = button
        }

        if (actionType == MotionEvent.ACTION_DOWN) {
            pendingTouches.add(TouchPhase.DOWN to touchState)
        } else if (actionType == MotionEvent.ACTION_UP) {
            pendingTouches.add(TouchPhase.UP to touchState)
        }
    }

    /** Only queues the cancel for [perform]. It ends the gesture of all pressed fingers, not only of this source. */
    fun pointerCancel(sourceId: String) {
        touchStates[sourceId]?.let { pendingTouches.add(TouchPhase.CANCEL to it) }
    }

    @Throws(AppiumException::class)
    fun pointerMove(uiController: UiController, sourceId: String) {
        if (touchStates[sourceId] !in pressedTouches) {
            return
        }
        AndroidMotionEvent(uiController).pointerMove(
                pressedTouches.map { it.x }, pressedTouches.map { it.y },
                InputSource.PointerType.TOUCH, globalKeyInputState, downEvent, pressedTouches.map { it.pointerId }, pressedTouches)
    }

    @Throws(AppiumException::class)
    fun perform(uiController: UiController) {
        val touches = pendingTouches.toList()
        pendingTouches.clear()
        for ((phase, touchState) in touches) {
            when (phase) {
                TouchPhase.DOWN -> pointerDown(uiController, touchState)
                TouchPhase.UP -> pointerUp(uiController, touchState)
                TouchPhase.CANCEL -> pointerCancel(uiController)
            }
        }
    }

    /** Ends the gesture of all pressed fingers without a click. */
    fun cancelAll(uiController: UiController) {
        pendingTouches.clear()
        cancelTouches(uiController, pressedTouches.toList())
    }

    @Throws(AppiumException::class)
    private fun pointerDown(uiController: UiController, touchState: TouchState) {
        if (touchState in pressedTouches) {
            return
        }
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
    private fun pointerCancel(uiController: UiController) {
        if (pressedTouches.isNotEmpty()) {
            pointerEvent(uiController, MotionEvent.ACTION_CANCEL, pressedTouches)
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
                action, button, InputSource.PointerType.TOUCH, globalKeyInputState, downEvent, SystemClock.uptimeMillis(),
                touches.map { it.pointerId }, actionIndex, touches)

    private enum class TouchPhase {
        DOWN, UP, CANCEL
    }
}
