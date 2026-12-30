package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties

import android.content.Context
import android.graphics.Point

import androidx.test.espresso.UiController
import androidx.test.espresso.action.GeneralLocation
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.Logger
import io.appium.espressoserver.lib.helpers.w3c.adapter.BaseW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.models.isTouch
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.model.EspressoElement

import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.MotionEvent.ACTION_MOVE
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import android.view.MotionEvent.ACTION_POINTER_DOWN
import android.view.MotionEvent.ACTION_POINTER_UP
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * @param elementCenters pre-resolved origin element centers for elements that cannot
 * be looked up on the main thread (Compose)
 */
class EspressoW3CActionAdapter @JvmOverloads constructor(
    controller: UiController,
    private val elementCenters: Map<String, Point> = emptyMap(),
) : BaseW3CActionAdapter() {

    override var injectionCount = 0L
        private set

    private val uiController = object : UiController by controller {
        override fun injectMotionEvent(event: android.view.MotionEvent): Boolean {
            injectionCount++
            return controller.injectMotionEvent(event)
        }

        override fun injectKeyEvent(event: android.view.KeyEvent): Boolean {
            injectionCount++
            return controller.injectKeyEvent(event)
        }
    }

    private val androidKeyEvent: AndroidKeyEvent = AndroidKeyEvent(uiController)
    private val displayMetrics = getApplicationContext<Context>().resources.displayMetrics

    private val touchProperties = mutableMapOf<String, TouchProperties>()

    override fun setTouchProperties(sourceId: String, properties: TouchProperties) {
        touchProperties[sourceId] = properties
    }

    override val viewportHeight: Long
        get() = displayMetrics.heightPixels.toLong()

    override val viewportWidth: Long
        get() = displayMetrics.widthPixels.toLong()

    override val logger: Logger
        get() = AndroidLogger

    @Throws(AppiumException::class)
    override fun keyDown(keyDownEvent: W3CKeyEvent) {
        // Submit earlier contacts with the modifiers active at their dispatch.
        multiTouchState.perform(uiController)
        androidKeyEvent.keyDown(keyDownEvent)
    }

    @Throws(AppiumException::class)
    override fun keyUp(keyUpEvent: W3CKeyEvent) {
        multiTouchState.perform(uiController)
        androidKeyEvent.keyUp(keyUpEvent)
    }

    override fun cancelPressedTouches() = multiTouchState.cancelAll(uiController)

    override fun releasePressedKeys() = androidKeyEvent.releasePressedKeys()

    @Throws(AppiumException::class)
    override fun pointerDown(button: Int, sourceId: String, pointerType: PointerType?,
                    x: Float, y: Float, depressedButtons: Set<Int>,
                    globalKeyInputState: KeyInputState?) {
        this.logger.info("Running pointer down at coordinates: ${x}, ${y}, $pointerType")
        val roundedCoords = toCoordinates(x, y)

        if (isTouch(pointerType)) {
            // W3C button numbers are logical here. A finger has no Android button mask.
            // Android has one contact per touch source, even with multiple W3C buttons.
            if (depressedButtons.size > 1) return
            multiTouchState.updateTouchState(ACTION_DOWN, sourceId, roundedCoords.x.toLong(), roundedCoords.y.toLong(), globalKeyInputState,
                    touchProperties[sourceId] ?: TouchProperties())
        } else {
            val androidMotionEvent = AndroidMotionEvent.getMotionEvent(sourceId, uiController)
            val xList = listOf(roundedCoords.x.toLong())
            val yList = listOf(roundedCoords.y.toLong())
            androidMotionEvent.pointerEvent(
                    xList, yList,
                    ACTION_DOWN, button, pointerType, globalKeyInputState, null, 0)

            androidMotionEvent.pointerEvent(
                    xList, yList,
                    ACTION_POINTER_DOWN, button, pointerType, globalKeyInputState, null, 0)
        }
    }

    @Throws(AppiumException::class)
    override fun pointerUp(button: Int, sourceId: String, pointerType: PointerType?,
                  x: Float, y: Float, depressedButtons: Set<Int>,
                  globalKeyInputState: KeyInputState?) {
        this.logger.info("Running pointer up at coordinates: $x $y $pointerType")
        val roundedCoords = toCoordinates(x, y)
        if (isTouch(pointerType)) {
            // touch up actions need to be grouped together
            if (depressedButtons.isNotEmpty()) return
            multiTouchState.updateTouchState(ACTION_UP, sourceId, roundedCoords.x.toLong(), roundedCoords.y.toLong(), globalKeyInputState,
                    touchProperties[sourceId] ?: TouchProperties())
        } else {
            val xList = listOf(roundedCoords.x.toLong())
            val yList = listOf(roundedCoords.y.toLong())
            val androidMotionEvent = AndroidMotionEvent.getMotionEvent(sourceId, uiController)
            androidMotionEvent.pointerEvent(xList, yList,
                    ACTION_POINTER_UP, button, pointerType, globalKeyInputState, null, 0)
            androidMotionEvent.pointerEvent(xList, yList,
                    ACTION_UP, button, pointerType, globalKeyInputState, null, 0)
        }
    }

    @Throws(AppiumException::class)
    override fun pointerMove(sourceId: String, pointerType: PointerType?,
                             currentX: Float, currentY: Float, x: Float, y: Float,
                             buttons: Set<Int>?, globalKeyInputState: KeyInputState?) {
        this.logger.info("Running pointer move at coordinates: $x $y $pointerType")
        val roundedCoords = toCoordinates(x, y)
        if (isTouch(pointerType)) {
            multiTouchState.updateTouchState(ACTION_MOVE, sourceId, roundedCoords.x.toLong(), roundedCoords.y.toLong(), globalKeyInputState,
                    touchProperties[sourceId] ?: TouchProperties())
            multiTouchState.pointerMove(uiController, sourceId)
        } else {
            AndroidMotionEvent.getMotionEvent(sourceId, uiController)
                    .pointerMove(listOf(roundedCoords.x.toLong()), listOf(roundedCoords.y.toLong()), pointerType, globalKeyInputState, null)
        }
    }

    @Throws(AppiumException::class)
    override fun pointerCancel(sourceId: String, pointerType: PointerType) {
        if (isTouch(pointerType)) {
            multiTouchState.pointerCancel(sourceId)
        } else {
            AndroidMotionEvent.getMotionEvent(sourceId, uiController).pointerCancel()
        }
    }

    @Throws(AppiumException::class)
    override fun sychronousTickActionsComplete() {
        multiTouchState.perform(uiController)
        AndroidLogger.info("Pointer event: Tick complete")
    }

    override fun getKeyCode(keyValue: String?, location: Int): Int {
        return keyCodeToEvent(keyValue, location)
    }

    override fun requireElementExists(elementId: String?) {
        if (elementId in elementCenters) {
            return
        }
        try {
            EspressoElement.requireCachedId(elementId)
        } catch (e: NoSuchElementException) {
            throw io.appium.espressoserver.lib.handlers.exceptions.NoSuchElementException(e.message ?: "Unknown element", e)
        }
    }

    override fun getElementCenterPoint(elementId: String?): Point {
        elementCenters[elementId]?.let { return it }
        val viewState = EspressoElement.getCachedViewStateById(elementId)
        val coords = GeneralLocation.CENTER.calculateCoordinates(viewState.view)
        val point = Point()
        point.x = coords[0].roundToInt()
        point.y = coords[1].roundToInt()
        return point
    }

    override fun waitForUiThread() {
        uiController.loopMainThreadUntilIdle()
    }

    override fun sleep(duration: Float) {
        val roundedDuration = duration.roundToLong()
        uiController.loopMainThreadForAtLeast(roundedDuration)
    }

    private var multiTouchState = MultiTouchState()

    override fun bindState(states: InputStateTable) {
        multiTouchState = states.touches
    }
}
