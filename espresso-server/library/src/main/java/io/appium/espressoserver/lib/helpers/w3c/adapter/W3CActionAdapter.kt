package io.appium.espressoserver.lib.helpers.w3c.adapter

import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties

import android.graphics.Point

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.Logger
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState

interface W3CActionAdapter {

    /** Group simultaneous presses or lifts in source order. */
    fun dispatchTogether(dispatch: () -> Unit) {
        dispatch()
    }

    /** Counts requests to inject Android input, including injections Android refuses. */
    val injectionCount: Long get() = 0

    /**
     * Monotonic tick time in milliseconds from nanoTime. Do not compare it with
     * wall-clock timestamps from currentTimeMillis, such as those passed to undo.
     */
    fun tickTime(): Long = System.nanoTime() / 1_000_000L

    /** Absolute coordinates, in the same space as Android element centers. */
    val viewportLeft: Int get() = 0
    val viewportTop: Int get() = 0

    val viewportWidth: Long

    val viewportHeight: Long

    val logger: Logger

    @Throws(AppiumException::class)
    fun keyDown(keyDownEvent: W3CKeyEvent)

    @Throws(AppiumException::class)
    fun keyUp(keyUpEvent: W3CKeyEvent)

    @Throws(AppiumException::class)
    fun pointerDown(button: Int, sourceId: String, pointerType: PointerType?,
                    x: Float, y: Float, depressedButtons: Set<Int>,
                    globalKeyInputState: KeyInputState?)

    @Throws(AppiumException::class)
    fun pointerUp(button: Int, sourceId: String, pointerType: PointerType?,
                  x: Float, y: Float, depressedButtons: Set<Int>,
                  globalKeyInputState: KeyInputState?)

    @Throws(AppiumException::class)
    fun pointerMove(sourceId: String, pointerType: PointerType?,
                    currentX: Float, currentY: Float, x: Float, y: Float,
                    buttons: Set<Int>?, globalKeyInputState: KeyInputState?)

    @Throws(AppiumException::class)
    fun pointerCancel(sourceId: String, pointerType: PointerType)

    fun lockAdapter()

    fun unlockAdapter()

    @Throws(AppiumException::class)
    fun getKeyCode(keyValue: String?, location: Int): Int

    fun getPointerMoveDurationMargin(pointerInputState: PointerInputState): Double

    fun pointerMoveIntervalDuration(): Int

    @Throws(AppiumException::class)
    fun sleep(duration: Float)

    fun waitForUiThread()

    /** Attach this request to the session's adapter state before dispatch, release or teardown. */
    fun bindState(states: InputStateTable) {}

    fun scroll(x: Float, y: Float, deltaX: Int, deltaY: Int, keys: KeyInputState) {
        throw UnsupportedOperationException("Wheel input is unavailable")
    }

    /**
     * Call before dispatching pointerDown, pointerUp or pointerMove for the same source.
     * Properties apply to all samples of that action. The current pen path ignores them.
     */
    fun setTouchProperties(sourceId: String, properties: TouchProperties) {}

    /** Whether a held finger needs a MOVE at unchanged coordinates. */
    fun hasTouchPropertyChange(sourceId: String): Boolean = false

    /** Finish the current group of moves before another input changes the contacts. */
    fun flushPointerMoves() {}

    /** Fails before dispatch if [elementId] is not known, without resolving its coordinates. */
    @Throws(AppiumException::class)
    fun requireElementExists(elementId: String?)

    @Throws(AppiumException::class)
    fun getElementCenterPoint(elementId: String?): Point

    /** Cancel all held contacts, including pens, without triggering a click. */
    fun cancelPressedTouches()
}
