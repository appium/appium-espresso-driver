package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.test.espresso.InjectEventSecurityException
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.W3CKeyEvent
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import io.appium.espressoserver.lib.helpers.w3c.state.PhysicalKey
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ALT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ARROW_DOWN
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ARROW_LEFT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ARROW_RIGHT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ARROW_UP
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ASTERISK
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.BACKSPACE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.CANCEL
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.CLEAR
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.COMMA
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.CONTROL
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.DELETE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.EIGHT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.END
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ENTER
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.EQUALS
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ESCAPE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F1
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F10
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F11
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F12
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F2
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F3
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F4
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F5
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F6
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F7
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F8
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.F9
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.FIVE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.FORWARD_SLASH
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.FOUR
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.HELP
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.HOME
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.HYPHEN
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.INSERT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.META
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.NINE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ONE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.PAGEDOWN
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.PAGEUP
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.PAUSE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.PERIOD
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.PLUS
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.RETURN
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.SEMICOLON
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.SEVEN
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.SHIFT
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.SIX
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.TAB
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.THREE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.TWO
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.UNIDENTIFIED
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.WHITESPACE
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ZENKAKU_HANKAKU
import io.appium.espressoserver.lib.helpers.w3c.dispatcher.constants.NormalizedKeys.ZERO
import java.util.*


/**
 * Translate a W3C Key into an Android Key Event (if possible
 * @param keyValue The W3C normalized key value (https://www.w3.org/TR/webdriver1/#keyboard-actions)
 * @param location The W3C "key location"
 * @return
 */
fun keyCodeToEvent(keyValue: String?, location: Int): Int {
    return when (keyValue) {
        UNIDENTIFIED -> KeyEvent.KEYCODE_UNKNOWN
        // A key without a key code is typed as text, so these two used to type their own names
        CANCEL -> KeyEvent.KEYCODE_BREAK
        HELP -> KeyEvent.KEYCODE_HELP
        BACKSPACE -> KeyEvent.KEYCODE_DEL
        TAB -> KeyEvent.KEYCODE_TAB
        CLEAR -> KeyEvent.KEYCODE_CLEAR
        RETURN -> KeyEvent.KEYCODE_ENTER
        ENTER -> KeyEvent.KEYCODE_ENTER
        PAUSE -> KeyEvent.KEYCODE_BREAK
        ESCAPE -> KeyEvent.KEYCODE_ESCAPE
        WHITESPACE -> KeyEvent.KEYCODE_SPACE
        SEMICOLON -> KeyEvent.KEYCODE_SEMICOLON
        EQUALS -> KeyEvent.KEYCODE_EQUALS
        ZERO -> KeyEvent.KEYCODE_0
        ONE -> KeyEvent.KEYCODE_1
        TWO -> KeyEvent.KEYCODE_2
        THREE -> KeyEvent.KEYCODE_3
        FOUR -> KeyEvent.KEYCODE_4
        FIVE -> KeyEvent.KEYCODE_5
        SIX -> KeyEvent.KEYCODE_6
        SEVEN -> KeyEvent.KEYCODE_7
        EIGHT -> KeyEvent.KEYCODE_8
        NINE -> KeyEvent.KEYCODE_9
        ASTERISK -> KeyEvent.KEYCODE_STAR
        PLUS -> KeyEvent.KEYCODE_NUMPAD_ADD
        COMMA -> KeyEvent.KEYCODE_COMMA
        HYPHEN -> KeyEvent.KEYCODE_MINUS
        PERIOD -> KeyEvent.KEYCODE_PERIOD
        FORWARD_SLASH -> KeyEvent.KEYCODE_SLASH
        F1 -> KeyEvent.KEYCODE_F1
        F2 -> KeyEvent.KEYCODE_F2
        F3 -> KeyEvent.KEYCODE_F3
        F4 -> KeyEvent.KEYCODE_F4
        F5 -> KeyEvent.KEYCODE_F5
        F6 -> KeyEvent.KEYCODE_F6
        F7 -> KeyEvent.KEYCODE_F7
        F8 -> KeyEvent.KEYCODE_F8
        F9 -> KeyEvent.KEYCODE_F9
        F10 -> KeyEvent.KEYCODE_F10
        F11 -> KeyEvent.KEYCODE_F11
        F12 -> KeyEvent.KEYCODE_F12
        ZENKAKU_HANKAKU -> KeyEvent.KEYCODE_ZENKAKU_HANKAKU
        SHIFT -> if (location == 2) KeyEvent.KEYCODE_SHIFT_RIGHT else KeyEvent.KEYCODE_SHIFT_LEFT
        CONTROL -> if (location == 2) KeyEvent.KEYCODE_CTRL_RIGHT else KeyEvent.KEYCODE_CTRL_LEFT
        ALT -> if (location == 2) KeyEvent.KEYCODE_ALT_RIGHT else KeyEvent.KEYCODE_ALT_LEFT
        META -> if (location == 2) KeyEvent.KEYCODE_META_RIGHT else KeyEvent.KEYCODE_META_LEFT
        PAGEUP -> KeyEvent.KEYCODE_PAGE_UP
        PAGEDOWN -> KeyEvent.KEYCODE_PAGE_DOWN
        END -> KeyEvent.KEYCODE_MOVE_END
        HOME -> KeyEvent.KEYCODE_HOME
        ARROW_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        ARROW_UP -> KeyEvent.KEYCODE_DPAD_UP
        ARROW_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
        ARROW_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        INSERT -> KeyEvent.KEYCODE_INSERT
        DELETE -> KeyEvent.KEYCODE_FORWARD_DEL
        else -> -1
    }
}

private const val IME_SETTLE_MS = 150L

// Shared across instances: the legacy /keys handler creates a new AndroidKeyEvent per request
private object ImeSettle {
    private var lastWasInsertion = false
    private var lastInputAt = 0L

    /** Waits until the IME had time to process the previous input if it was of the other kind. */
    fun await(uiController: UiController, isInsertion: Boolean) {
        val remaining = IME_SETTLE_MS - (SystemClock.uptimeMillis() - lastInputAt)
        if (lastInputAt > 0 && lastWasInsertion != isInsertion && remaining > 0) {
            uiController.loopMainThreadForAtLeast(remaining)
        }
    }

    fun mark(isInsertion: Boolean) {
        lastWasInsertion = isInsertion
        lastInputAt = SystemClock.uptimeMillis()
    }
}

class AndroidKeyEvent @JvmOverloads constructor(
        private val uiController: UiController,
        // Overridable for tests; returns null for chars without key events
        private val charsToEvents: (CharArray) -> Array<KeyEvent>? =
                KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)::getEvents
) {
    private val localSource = KeyInputState()
    private val pending = mutableSetOf<Pair<KeyInputState, String?>>()
    private val textInserter by lazy { NonAsciiTextInserter(uiController) }

    @Throws(AppiumException::class)
    fun keyDown(w3cKeyEvent: W3CKeyEvent) {
        val source = w3cKeyEvent.source ?: localSource
        val key = w3cKeyEvent.key
        val held = source.androidDowns[key]
        val now = SystemClock.uptimeMillis()
        // A repeat must use the original mapping even if the keyboard layout changed.
        val physicalKeys = held ?: if (w3cKeyEvent.keyCode >= 0) {
            listOf(PhysicalKey(w3cKeyEvent.keyCode, 0, now))
        } else {
            val mapped = charsToEvents(requireNotNull(key).toCharArray()) ?: return insertText(w3cKeyEvent)
            mapped.filter { it.action == KeyEvent.ACTION_DOWN }
                    .map { PhysicalKey(it.keyCode, it.metaState, now) }
        }

        ImeSettle.await(uiController, false)
        for (physical in physicalKeys) {
            inject(physical.event(KeyEvent.ACTION_DOWN, w3cKeyEvent))
            if (held == null) {
                // Cleanup must never release the unattempted part of a failed chord.
                source.androidDowns.getOrPut(key) { mutableListOf() }.add(physical)
                pending.add(source to key)
            }
        }
        ImeSettle.mark(false)
    }

    @Throws(AppiumException::class)
    fun keyUp(w3cKeyEvent: W3CKeyEvent) {
        val source = w3cKeyEvent.source ?: localSource
        val key = w3cKeyEvent.key
        // Direct insertion has no physical key to release.
        val held = source.androidDowns[key] ?: return
        ImeSettle.await(uiController, false)
        while (held.isNotEmpty()) {
            inject(held.last().event(KeyEvent.ACTION_UP, w3cKeyEvent))
            held.removeAt(held.lastIndex)
        }
        ImeSettle.mark(false)
        source.androidDowns.remove(key)
        pending.remove(source to key)
    }

    private fun PhysicalKey.event(action: Int, input: W3CKeyEvent? = null): KeyEvent {
        val repeat = if (action == KeyEvent.ACTION_DOWN && input?.isRepeat == true) 1 else 0
        val meta = modifiers or (input?.let { getMetaState(it) } ?: 0)
        return KeyEvent(downTime, SystemClock.uptimeMillis(), action, code, repeat, meta,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0)
    }

    @Throws(AppiumException::class)
    private fun insertText(w3cKeyEvent: W3CKeyEvent) {
        if (w3cKeyEvent.isAltKey || w3cKeyEvent.isCtrlKey || w3cKeyEvent.isShiftKey || w3cKeyEvent.isMetaKey) {
            throw InvalidArgumentException(
                    "Cannot type a character that has no key code while modifier keys are pressed")
        }
        // The IME handles key events and direct edits asynchronously, so switching needs a pause
        ImeSettle.await(uiController, true)
        textInserter.insert(w3cKeyEvent.key ?: "")
        ImeSettle.mark(true)
    }

    /**
     * Release only keys first pressed by this request if injection fails.
     */
    fun releasePressedKeys() {
        val pressed = pending.mapNotNull { (source, key) -> source.androidDowns.remove(key) }
        pending.clear()
        for (keyEvents in pressed.asReversed()) {
            for (down in keyEvents.asReversed()) {
                try {
                    uiController.injectKeyEvent(down.event(KeyEvent.ACTION_UP))
                } catch (e: InjectEventSecurityException) {
                    AndroidLogger.info("Could not release the key ${down.code}: ${e.message}")
                }
            }
        }
    }

    /**
     * Get the Android key meta state from a W3C key event
     * @param keyEvent W3C key event
     * @return
     */
    private fun getMetaState(keyEvent: W3CKeyEvent): Int {
        var metaState = 0
        if (keyEvent.isAltKey) {
            metaState = metaState or KeyEvent.META_ALT_MASK
        }
        if (keyEvent.isCtrlKey) {
            metaState = metaState or KeyEvent.META_CTRL_MASK
        }
        if (keyEvent.isShiftKey) {
            metaState = metaState or KeyEvent.META_SHIFT_MASK
        }
        if (keyEvent.isMetaKey) {
            metaState = metaState or KeyEvent.META_META_MASK
        }
        return metaState
    }

    private fun inject(event: KeyEvent) {
        val keyName = if (event.isPrintingKey) "printing key" else KeyEvent.keyCodeToString(event.keyCode)
        AndroidLogger.info("Calling key event: action=${event.action} key=[$keyName]")
        try {
            if (!uiController.injectKeyEvent(event)) {
                throw AppiumException("Could not inject key event: key=[$keyName]")
            }
        } catch (e: InjectEventSecurityException) {
            throw AppiumException(e.cause.toString())
        }
    }
}
