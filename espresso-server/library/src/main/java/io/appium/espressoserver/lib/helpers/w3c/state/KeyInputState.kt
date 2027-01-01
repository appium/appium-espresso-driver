package io.appium.espressoserver.lib.helpers.w3c.state

import android.view.KeyEvent
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys

fun getGlobalKeyState(keyInputStates: List<KeyInputState>): KeyInputState =
        KeyInputState().apply {
            for (source in keyInputStates) {
                pressed.addAll(source.pressed)
            }
        }

// Left and right modifiers have the same normalized value, but separate DOWN/UP pairs.
internal data class KeyIdentity(val value: String, val right: Boolean = false)

// Modifiers required by the character map are independent of held WebDriver modifiers.
internal class PhysicalKey(val code: Int, val modifiers: Int, val downTime: Long) {
    var repeatCount = 0
}

/** https://www.w3.org/TR/webdriver/#input-source-state */
class KeyInputState : InputState {
    // A new adapter handles each request. Keep the physical downs with their logical source.
    internal val androidDowns = mutableMapOf<KeyIdentity, MutableList<PhysicalKey>>()
    internal val pressed = mutableSetOf<KeyIdentity>()

    val isAlt get() = isPressed(NormalizedKeys.ALT)
    val isShift get() = isPressed(NormalizedKeys.SHIFT)
    val isCtrl get() = isPressed(NormalizedKeys.CONTROL)
    val isMeta get() = isPressed(NormalizedKeys.META)

    fun isPressed(key: String): Boolean = pressed.any { it.value == key }

    fun addPressed(key: String) {
        pressed.add(KeyIdentity(key))
    }

    fun removePressed(key: String) {
        pressed.remove(KeyIdentity(key))
    }

    fun logMessage(): String {
        return "alt=[$isAlt] shift=[$isShift] ctrl=[$isCtrl] meta=[$isMeta] pressedCount=[${pressed.size}]"
    }

    fun toMetaState(): Int {
        var metaState = 0
        for ((key, right) in pressed) {
            metaState = metaState or when (key) {
                NormalizedKeys.ALT -> KeyEvent.META_ALT_ON or
                        (if (right) KeyEvent.META_ALT_RIGHT_ON else KeyEvent.META_ALT_LEFT_ON)
                NormalizedKeys.CONTROL -> KeyEvent.META_CTRL_ON or
                        (if (right) KeyEvent.META_CTRL_RIGHT_ON else KeyEvent.META_CTRL_LEFT_ON)
                NormalizedKeys.SHIFT -> KeyEvent.META_SHIFT_ON or
                        (if (right) KeyEvent.META_SHIFT_RIGHT_ON else KeyEvent.META_SHIFT_LEFT_ON)
                NormalizedKeys.META -> KeyEvent.META_META_ON or
                        (if (right) KeyEvent.META_META_RIGHT_ON else KeyEvent.META_META_LEFT_ON)
                else -> 0
            }
        }
        return metaState
    }
}
