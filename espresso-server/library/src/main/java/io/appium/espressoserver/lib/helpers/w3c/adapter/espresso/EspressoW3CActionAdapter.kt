package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.content.Context
import android.graphics.Point
import android.graphics.Rect

import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.MoveTargetOutOfBoundsException
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.Logger
import io.appium.espressoserver.lib.helpers.w3c.adapter.BaseW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource.PointerType
import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties
import io.appium.espressoserver.lib.helpers.w3c.models.isTouch
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.model.EspressoElement

import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_UP
import android.view.MotionEvent.ACTION_MOVE
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import kotlin.math.roundToLong

/** Compose resolvers re-read geometry on the UI thread at the start of each move tick. */
class EspressoW3CActionAdapter internal constructor(
    controller: UiController,
    private val centerResolvers: Map<String, () -> Point>,
) : BaseW3CActionAdapter() {

    constructor(controller: UiController) : this(controller, emptyMap())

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

    override fun hasTouchPropertyChange(sourceId: String): Boolean {
        val properties = touchProperties[sourceId] ?: return false
        return multiTouchState.hasChangedProperties(sourceId, properties)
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

    private fun dispatchTouch(action: Int, sourceId: String, point: Point, keys: KeyInputState?) {
        multiTouchState.dispatch(
            uiController, action, sourceId, point.x.toLong(), point.y.toLong(), keys,
            touchProperties[sourceId] ?: TouchProperties()
        )
    }

    @Throws(AppiumException::class)
    override fun pointerDown(button: Int, sourceId: String, pointerType: PointerType?,
                    x: Float, y: Float, depressedButtons: Set<Int>,
                    globalKeyInputState: KeyInputState?) {
        this.logger.info("Running pointer down at coordinates: ${x}, ${y}, $pointerType")
        val roundedCoords = toCoordinates(x, y, viewportWidth, viewportHeight)

        if (isTouch(pointerType)) {
            // W3C button numbers are logical here. A finger has no Android button mask.
            // Android has one contact per touch source, even with multiple W3C buttons.
            if (depressedButtons.size > 1) return
            dispatchTouch(ACTION_DOWN, sourceId, roundedCoords, globalKeyInputState)
        } else {
            native(sourceId, pointerType).update(uiController, x, y, depressedButtons, globalKeyInputState,
                touchProperties[sourceId] ?: TouchProperties())
        }
    }

    @Throws(AppiumException::class)
    override fun pointerUp(button: Int, sourceId: String, pointerType: PointerType?,
                  x: Float, y: Float, depressedButtons: Set<Int>,
                  globalKeyInputState: KeyInputState?) {
        this.logger.info("Running pointer up at coordinates: $x $y $pointerType")
        val roundedCoords = toCoordinates(x, y, viewportWidth, viewportHeight)
        if (isTouch(pointerType)) {
            if (depressedButtons.isNotEmpty()) return
            dispatchTouch(ACTION_UP, sourceId, roundedCoords, globalKeyInputState)
        } else {
            native(sourceId, pointerType).update(uiController, x, y, depressedButtons, globalKeyInputState,
                touchProperties[sourceId] ?: TouchProperties())
        }
    }

    @Throws(AppiumException::class)
    override fun pointerMove(sourceId: String, pointerType: PointerType?,
                             currentX: Float, currentY: Float, x: Float, y: Float,
                             buttons: Set<Int>?, globalKeyInputState: KeyInputState?) {
        val roundedCoords = toCoordinates(x, y, viewportWidth, viewportHeight)
        if (isTouch(pointerType)) {
            dispatchTouch(ACTION_MOVE, sourceId, roundedCoords, globalKeyInputState)
        } else {
            flushPointerMoves()
            native(sourceId, pointerType).update(uiController, x, y, buttons.orEmpty(), globalKeyInputState,
                touchProperties[sourceId] ?: TouchProperties())
        }
    }

    override fun flushPointerMoves() = multiTouchState.flushMoves(uiController)

    @Throws(AppiumException::class)
    override fun pointerCancel(sourceId: String, pointerType: PointerType) {
        if (isTouch(pointerType)) {
            multiTouchState.pointerCancel(uiController)
        } else {
            pointers.native[sourceId]?.cancel(uiController)
        }
    }

    override fun getKeyCode(keyValue: String?, location: Int): Int {
        return keyCodeToEvent(keyValue, location)
    }

    override fun requireElementExists(elementId: String?) {
        if (elementId in centerResolvers) {
            return
        }
        try {
            EspressoElement.requireCachedId(elementId)
        } catch (e: NoSuchElementException) {
            throw io.appium.espressoserver.lib.handlers.exceptions.NoSuchElementException(e.message ?: "Unknown element", e)
        }
    }

    override fun getElementCenterPoint(elementId: String?): Point {
        centerResolvers[elementId]?.let { return it() }
        val view = EspressoElement.getCachedViewStateById(elementId).view
        val visible = Rect()
        if (!view.getGlobalVisibleRect(visible)) {
            throw MoveTargetOutOfBoundsException("Element '$elementId' has no visible area")
        }

        // Android clips to ancestors in root coordinates. Input events use screen coordinates.
        val root = IntArray(2)
        view.rootView.getLocationOnScreen(root)
        visible.offset(root[0], root[1])
        if (!visible.intersect(0, 0, viewportWidth.toInt(), viewportHeight.toInt())) {
            throw MoveTargetOutOfBoundsException("Element '$elementId' is outside the viewport")
        }
        return Point(visible.centerX(), visible.centerY())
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
        val state = states.adapterState as? AndroidInputState
                ?: AndroidInputState().also { states.adapterState = it }
        pointers = state.pointers
        androidKeyEvent.bind(state)
    }

    private fun native(id: String, type: PointerType?) =
        pointers.native.getOrPut(id) { NativePointer(requireNotNull(type)) }

    override fun scroll(x: Float, y: Float, deltaX: Int, deltaY: Int, keys: KeyInputState) {
        NativePointer.scroll(uiController, getApplicationContext(), x, y, deltaX, deltaY, keys)
    }
}

/** Session-scoped Android input data shared by request-local adapters. */
internal class AndroidInputState {
    val pointers = AndroidPointers()
    val keys = mutableMapOf<AndroidKey, MutableList<PhysicalKey>>()
}
