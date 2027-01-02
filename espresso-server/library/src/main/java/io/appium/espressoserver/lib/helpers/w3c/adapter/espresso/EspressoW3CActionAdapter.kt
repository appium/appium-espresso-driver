package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Looper

import androidx.test.espresso.UiController
import androidx.test.espresso.action.GeneralLocation
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import io.appium.espressoserver.lib.helpers.windowOriginOnScreen
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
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
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Compose resolvers re-read geometry on the UI thread at the start of each move tick. */
class EspressoW3CActionAdapter internal constructor(
    controller: UiController,
    private val centerResolvers: Map<String, () -> Point>,
) : BaseW3CActionAdapter() {

    constructor(controller: UiController) : this(controller, emptyMap())

    override var injectionCount = 0L
        private set

    private var group: ContactGroup? = null

    override fun dispatchTogether(dispatch: () -> Unit) {
        val contacts = ContactGroup(uiController)
        group = contacts
        try {
            dispatch()
            contacts.send()
        } catch (e: Exception) {
            contacts.cancel()
            throw e
        } finally {
            group = null
        }
    }

    private val uiController = object : UiController by controller {
        override fun injectMotionEvent(event: android.view.MotionEvent): Boolean {
            injectionCount++
            return controller.injectMotionEvent(event)
        }

        override fun injectMotionEventSequence(events: Iterable<android.view.MotionEvent>): Boolean {
            injectionCount += events.count()
            return controller.injectMotionEventSequence(events)
        }

        override fun injectKeyEvent(event: android.view.KeyEvent): Boolean {
            injectionCount++
            return controller.injectKeyEvent(event)
        }
    }

    private val androidKeyEvent: AndroidKeyEvent = AndroidKeyEvent(uiController)
    private val displayMetrics = getApplicationContext<Context>().resources.displayMetrics

    // Element centers and MotionEvents use screen coordinates. Display metrics may
    // describe either the whole display or just the pane, and omit its offset.
    private fun currentPane(): Rect? {
        if (Looper.myLooper() != Looper.getMainLooper()) return null
        val activities = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
        val activity = activities.singleOrNull() ?: activities.singleOrNull { it.hasWindowFocus() }
        if (activity?.isInMultiWindowMode != true) return null
        val view = activity.window.decorView
        val origin = view.windowOriginOnScreen()
        return Rect(origin.x, origin.y, origin.x + view.width, origin.y + view.height)
    }

    private var pane = currentPane()
    override val viewportLeft get() = pane?.left ?: 0
    override val viewportTop get() = pane?.top ?: 0

    private fun coordinates(x: Float, y: Float) =
            toCoordinates(x, y, viewportLeft + viewportWidth, viewportTop + viewportHeight)

    private val touchProperties = mutableMapOf<String, TouchProperties>()

    override fun setTouchProperties(sourceId: String, properties: TouchProperties) {
        touchProperties[sourceId] = properties
    }

    override fun hasTouchPropertyChange(sourceId: String): Boolean {
        val properties = touchProperties[sourceId] ?: return false
        return multiTouchState.hasChangedProperties(sourceId, properties)
    }

    override val viewportHeight: Long
        get() = (pane?.height() ?: displayMetrics.heightPixels).toLong()

    override val viewportWidth: Long
        get() = (pane?.width() ?: displayMetrics.widthPixels).toLong()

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
            group ?: uiController, action, sourceId, point.x.toLong(), point.y.toLong(), keys,
            touchProperties[sourceId] ?: TouchProperties()
        )
    }

    @Throws(AppiumException::class)
    override fun pointerDown(button: Int, sourceId: String, pointerType: PointerType?,
                    x: Float, y: Float, depressedButtons: Set<Int>,
                    globalKeyInputState: KeyInputState?) {
        val roundedCoords = coordinates(x, y)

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
        val roundedCoords = coordinates(x, y)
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
        val roundedCoords = coordinates(x, y)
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
        val viewState = EspressoElement.getCachedViewStateById(elementId)
        val coords = GeneralLocation.CENTER.calculateCoordinates(viewState.view)
        val point = Point()
        point.x = coords[0].roundToInt()
        point.y = coords[1].roundToInt()
        return point
    }

    override fun waitForUiThread() {
        uiController.loopMainThreadUntilIdle()
        cancelDetachedPointers()
        // A resize during a pause can move the pane between ticks in one request.
        pane = currentPane()
    }

    override fun sleep(duration: Float) {
        val roundedDuration = duration.roundToLong()
        uiController.loopMainThreadForAtLeast(roundedDuration)
        cancelDetachedPointers()
    }

    private var states = InputStateTable()
    private var pointers = AndroidPointers()
    private val multiTouchState get() = pointers.touches

    override fun bindState(states: InputStateTable) {
        this.states = states
        val state = states.adapterState as? AndroidInputState
                ?: AndroidInputState().also { states.adapterState = it }
        pointers = state.pointers
        androidKeyEvent.bind(state)
        cancelDetachedPointers()
    }

    // Rotation can replace a window between commands or while Espresso runs the UI queue.
    // Only send CANCEL through UiAutomation. Espresso cannot inject into a removed window.
    private fun cancelDetachedPointers() {
        if (multiTouchState.lostWindow) {
            multiTouchState.cancelAll(UiAutomationController())
            states.clearPressedPointers(touchOnly = true)
        }
        pointers.native.entries.removeAll { (id, pointer) ->
            if (!pointer.lostWindow) return@removeAll false
            try {
                pointer.cancel(UiAutomationController())
            } catch (e: Exception) {
                logger.info("Could not cancel detached pointer: ${e.message}")
            }
            states.clearPressedPointer(id)
            true
        }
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
