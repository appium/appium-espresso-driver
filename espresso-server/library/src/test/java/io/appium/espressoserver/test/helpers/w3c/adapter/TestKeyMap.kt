package io.appium.espressoserver.test.helpers.w3c.adapter

import android.view.KeyCharacterMap
import android.view.KeyEvent
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Resetter
import org.robolectric.shadows.ShadowKeyCharacterMap

@Implements(KeyCharacterMap::class)
class TestKeyMap : ShadowKeyCharacterMap() {
    @Implementation
    fun getEvents(chars: CharArray): Array<KeyEvent>? = when (chars.singleOrNull()) {
        'a' -> arrayOf(KeyEvent(KeyEvent.ACTION_DOWN, letter), KeyEvent(KeyEvent.ACTION_UP, letter))
        'A' -> arrayOf(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT),
                KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A))
        else -> null
    }

    companion object {
        var letter = KeyEvent.KEYCODE_A

        @JvmStatic
        @Resetter
        fun reset() {
            letter = KeyEvent.KEYCODE_A
        }
    }
}
