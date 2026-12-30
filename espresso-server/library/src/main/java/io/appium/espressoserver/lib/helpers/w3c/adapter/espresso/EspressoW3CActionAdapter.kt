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
import android.view.MotionEvent.ACTION_HOVER_MOVE
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Compose resolvers re-read geometry on the UI thread at the start of each move tick. */
class EspressoW3CActionAdapter @JvmOverloads constructor(
    controller: UiController,
    private val elementCenters: Map<String, () -> Point> = emptyMap(),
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
        androidKeyEvent.keyDown(keyDownEvent)
    }

    @Throws(AppiumException::class)
    override fun keyUp(keyUpEvent: W3CKeyEvent) {
        androidKeyEvent.keyUp(keyUpEvent)
    }

    override fun cancelPressedTouches() {
        multiTouchState.cancelAll(uiController)
        for (pointer in pointers.native.values) {
            try {
                pointer.cancel(uiController)
            } catch (e: AppiumException) {
                logger.info("Could not cancel native pointer: ${e.message}")
            }
        }
        pointers.native.clear()
    }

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
            native(sourceId, pointerType).send(uiController,
                if (depressedButtons.size == 1) ACTION_DOWN else ACTION_MOVE,
                x, y, depressedButtons, globalKeyInputState, touchProperties[sourceId] ?: TouchProperties())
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
            native(sourceId, pointerType).send(uiController,
                if (depressedButtons.isEmpty()) ACTION_UP else ACTION_MOVE,
                x, y, depressedButtons, globalKeyInputState, touchProperties[sourceId] ?: TouchProperties())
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
            native(sourceId, pointerType).send(uiController,
                if (buttons.isNullOrEmpty()) ACTION_HOVER_MOVE else ACTION_MOVE,
                x, y, buttons.orEmpty(), globalKeyInputState, touchProperties[sourceId] ?: TouchProperties())
        }
    }

    @Throws(AppiumException::class)
    override fun pointerCancel(sourceId: String, pointerType: PointerType) {
        if (isTouch(pointerType)) {
            multiTouchState.pointerCancel(sourceId)
        } else {
            pointers.native[sourceId]?.cancel(uiController)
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
        elementCenters[elementId]?.let { return it() }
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

    private var pointers = AndroidPointers()
    private val multiTouchState get() = pointers.touches

    override fun bindState(states: InputStateTable) {
        pointers = states.pointers
    }

    private fun native(id: String, type: PointerType?) =
        pointers.native.getOrPut(id) { NativePointer(requireNotNull(type)) }

    override fun scroll(x: Float, y: Float, deltaX: Int, deltaY: Int, keys: KeyInputState) {
        NativePointer.scroll(uiController, getApplicationContext(), x, y, deltaX, deltaY, keys)
    }
}
