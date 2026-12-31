package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

/** Session data only. A UiController is valid for a single Espresso action. */
internal class AndroidPointers {
    val touches = MultiTouchState()
    val native = mutableMapOf<String, NativePointer>()
}
