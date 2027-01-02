package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import io.appium.espressoserver.lib.helpers.w3c.models.TouchProperties

class TouchState {
    internal var window: PointerWindow? = null
    var properties = TouchProperties()
    var x: Long = 0
    var y: Long = 0
    var pointerId = 0
}