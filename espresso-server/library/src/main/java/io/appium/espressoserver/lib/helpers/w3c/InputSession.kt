package io.appium.espressoserver.lib.helpers.w3c

import io.appium.espressoserver.lib.helpers.AndroidLogger
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.EspressoW3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.adapter.espresso.UiAutomationController
import io.appium.espressoserver.lib.helpers.w3c.state.InputStateTable

internal fun endInputSession(sessionId: String) {
    try {
        InputStateTable.endSession(sessionId) { EspressoW3CActionAdapter(UiAutomationController()) }
    } catch (e: Exception) {
        // Session deletion must still finish if Android already detached the window.
        AndroidLogger.warn("Could not release input during session teardown: ${e.message}")
    }
}
