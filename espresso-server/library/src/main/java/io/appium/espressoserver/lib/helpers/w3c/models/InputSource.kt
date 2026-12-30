package io.appium.espressoserver.lib.helpers.w3c.models

import com.google.gson.annotations.SerializedName
import io.appium.espressoserver.lib.helpers.w3c.state.InputState
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.PointerInputState

/**
 * InputSource
 *
 * (refer to https://www.w3.org/TR/webdriver/#terminology-0 of W3C spec)
 *
 * Represents a Virtual Device providing input events
 */
@Suppress("unused")
class InputSource {
    var type: InputSourceType? = null
    var id: String? = null
    var parameters: Parameters? = null
    var actions: List<Action>? = null
    private val state: InputState? = null

    constructor() {}
    constructor(type: InputSourceType?, id: String?, parameters: Parameters?, actions: List<Action>?) {
        this.type = type
        this.id = id
        this.parameters = parameters
        this.actions = actions
    }

    /**
     * Get the initial state of an Input Source
     * @return Get the initial input state (see 17.3 for info on Input State)
     */
    val defaultState: InputState?
        get() = when (type) {
            InputSourceType.POINTER -> PointerInputState(pointerType)
            InputSourceType.KEY -> KeyInputState()
            InputSourceType.WHEEL, InputSourceType.NONE -> NullInputState
            null -> null
        }

    // NOTE: The spec specifies that the default should be MOUSE. This is an exception
    // because the vast majority of use cases on a mobile device will use TOUCH.
    val pointerType: PointerType?
        get() = parameters?.pointerType ?: if (type == InputSourceType.POINTER) PointerType.TOUCH else null

    private object NullInputState : InputState

    enum class InputSourceType {
        @SerializedName("pointer")
        POINTER,
        @SerializedName("key")
        KEY,
        @SerializedName("wheel")
        WHEEL,
        @SerializedName("none")
        NONE
    }

    class Action {
        var deltaX = 0
        var deltaY = 0
        var tiltX: Int? = null
        var tiltY: Int? = null
        var altitudeAngle: Double? = null
        var azimuthAngle: Double? = null
        var width: Float? = null
        var height: Float? = null
        var pressure: Float? = null
        var size: Float? = null
        var type // type of action
                : ActionType? = null
        var duration // time in milliseconds
                : Float? = null
        var button // Button that is being pressed. Defaults to 0.
                : Int? = null
            get() { return field ?: 0 }
        var x // x coordinate of pointer
                : Float? = null
        var y // y coordinate of pointer
                : Float? = null
        var value // a string containing a single Unicode code point or a number
                : String? = null
        var origin = Origin() // origin; could be viewport, pointer or <{element-6066-11e4-a52e-4f735466cecf: <element-uuid>}>

        val isOriginViewport: Boolean
            get() = origin.type != null && origin.type.equals(Origin.VIEWPORT, ignoreCase = true)

        val isOriginPointer: Boolean
            get() = origin.type != null && origin.type.equals(Origin.POINTER, ignoreCase = true)

        val isOriginElement: Boolean
            get() = origin.type != null && origin.type.equals(Origin.ELEMENT, ignoreCase = true)
    }

    enum class ActionType {
        @SerializedName("scroll")
        SCROLL,
        @SerializedName("pause")
        PAUSE,
        @SerializedName("pointerDown")
        POINTER_DOWN,
        @SerializedName("pointerUp")
        POINTER_UP,
        @SerializedName("pointerMove")
        POINTER_MOVE,
        @SerializedName("pointerCancel")
        POINTER_CANCEL,
        @SerializedName("keyUp")
        KEY_UP,
        @SerializedName("keyDown")
        KEY_DOWN
    }

    class Parameters {
        var pointerType: PointerType? = null
    }

    enum class PointerType {
        @SerializedName("mouse")
        MOUSE,
        @SerializedName("pen")
        PEN,
        @SerializedName("touch")
        TOUCH
    }

    class InputSourceBuilder {
        private var type: InputSourceType? = null
        private var id: String? = null
        private var parameters: Parameters? = null
        private var actions: List<Action>? = null
        fun withType(type: InputSourceType?): InputSourceBuilder = apply { this.type = type }
        fun withId(id: String?): InputSourceBuilder = apply { this.id = id }
        fun withParameters(parameters: Parameters?): InputSourceBuilder = apply { this.parameters = parameters }
        fun withActions(actions: List<Action>?): InputSourceBuilder = apply { this.actions = actions }
        fun build(): InputSource {
            val inputSource = InputSource()
            inputSource.actions = actions
            inputSource.type = type
            inputSource.id = id
            inputSource.parameters = parameters
            return inputSource
        }
    }

    class ActionBuilder {
        private var type: ActionType? = null
        private var duration: Long? = null
        private var button: Int? = null
        private var x: Long? = null
        private var y: Long? = null
        private var value: String? = null
        private var origin = Origin()
        fun withType(type: ActionType?): ActionBuilder = apply { this.type = type }
        fun withDuration(duration: Long?): ActionBuilder = apply { this.duration = duration }
        fun withButton(button: Int?): ActionBuilder = apply { this.button = button }
        fun withX(x: Long?): ActionBuilder = apply { this.x = x }
        fun withY(y: Long?): ActionBuilder = apply { this.y = y }
        fun withValue(value: String?): ActionBuilder = apply { this.value = value }
        fun withOrigin(origin: Origin): ActionBuilder = apply { this.origin = origin }
        fun withOriginType(originType: String?): ActionBuilder = apply { this.origin.type = originType }
        fun withOriginElementId(elementId: String?): ActionBuilder = apply {
            this.origin.type = Origin.ELEMENT
            this.origin.elementId = elementId
        }

        fun build(): Action {
            val action = Action()
            duration?.let { action.duration = it.toFloat() }
            action.type = type
            button?.let { action.button = it }
            action.value = value
            x?.let { action.x = it.toFloat() }
            y?.let { action.y = it.toFloat() }
            action.origin = origin
            return action
        }
    }
}

// If a 'mouse' event was provided, convert it to 'touch'
// This is because some clients only send 'mouse' events and the assumption is that if they
// send 'mouse' events to a device that has a touch screen, it needs to be converted
fun isTouch(type: InputSource.PointerType?): Boolean {
    // return type == TOUCH || (type == MOUSE && isTouchScreen); // TODO Revisit this if we wish to support MOUSE on Android
    return type === InputSource.PointerType.TOUCH || type === InputSource.PointerType.MOUSE
}
