package io.appium.espressoserver.lib.helpers.w3c.dispatcher

import android.view.KeyEvent
import io.appium.espressoserver.lib.helpers.w3c.state.KeyIdentity
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

class W3CKeyEvent {
    internal var source: KeyInputState? = null
    var key: String? = null
    var code: String? = null
    var location = 0
    var keyCode = 0
    var charCode = 0
    var which = 0
    // Only right modifiers (location 2) need a separate entry. Numpad aliases stay normalized.
    internal val identity get() = KeyIdentity(requireNotNull(key), right = location == 2)
    internal var metaState = 0
    val isAltKey get() = metaState and KeyEvent.META_ALT_ON != 0
    val isShiftKey get() = metaState and KeyEvent.META_SHIFT_ON != 0
    val isCtrlKey get() = metaState and KeyEvent.META_CTRL_ON != 0
    val isMetaKey get() = metaState and KeyEvent.META_META_ON != 0
    var isRepeat = false
    var isComposing = false

    // Typed characters may be sensitive, so neither key nor code are logged
    fun logMessage(): String {
        val keyKind = if (key?.firstOrNull() in '\uE000'..'\uF8FF') "special" else "character"
        return "key=[$keyKind] altKey=[$isAltKey] shiftKey=[$isShiftKey] ctrlKey=[$isCtrlKey] metaKey=[$isMetaKey]"
    }

}