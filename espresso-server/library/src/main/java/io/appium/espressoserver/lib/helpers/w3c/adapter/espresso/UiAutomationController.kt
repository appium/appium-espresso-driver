package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.os.SystemClock
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.helpers.InteractionHelper.getUiAutomation

/** Unlike the controller of Espresso, it needs no activity in the foreground and does not wait for the app. */
internal class UiAutomationController : UiController {
    private fun inject(event: InputEvent): Boolean = getUiAutomation().injectInputEvent(event, false)

    override fun injectMotionEvent(event: MotionEvent): Boolean = inject(event)

    override fun injectKeyEvent(event: KeyEvent): Boolean = inject(event)

    override fun injectString(str: String): Boolean = throw UnsupportedOperationException()

    override fun loopMainThreadUntilIdle() = throw UnsupportedOperationException()

    // Teardown runs outside Espresso. Allow a pending IME insertion to settle before key UP.
    override fun loopMainThreadForAtLeast(millisDelay: Long) = SystemClock.sleep(millisDelay)
}
