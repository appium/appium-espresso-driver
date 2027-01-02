package io.appium.espressoserver.lib.helpers.w3c.dispatcher

import io.appium.espressoserver.lib.handlers.exceptions.AppiumException

/** All input sources in a sampling pass use the same monotonic timestamp. */
fun interface DispatchSample {
    fun sampleAt(now: Long): BaseDispatchResult
}

abstract class BaseDispatchResult {
    var next: DispatchSample? = null

    @Throws(AppiumException::class)
    abstract fun perform()
}