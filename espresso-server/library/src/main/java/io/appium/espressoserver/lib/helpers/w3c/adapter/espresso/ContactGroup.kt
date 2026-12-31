package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.view.MotionEvent
import androidx.test.espresso.InjectEventSecurityException
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.handlers.exceptions.MoveTargetOutOfBoundsException

/** One W3C press or lift tick. Keep the original events, pointer IDs and timestamps. */
internal class ContactGroup(private val controller: UiController) : UiController by controller {
    private val events = mutableListOf<MotionEvent>()

    override fun injectMotionEvent(event: MotionEvent): Boolean {
        events.add(event)
        return true
    }

    fun send() {
        if (events.isEmpty()) return
        try {
            // Espresso synchronizes with the UI after the last event in a sequence.
            val accepted = if (events.size == 1) controller.injectMotionEvent(events.single())
                           else controller.injectMotionEventSequence(events)
            if (!accepted) throw AppiumException("Could not inject simultaneous touch actions")
        } catch (e: InjectEventSecurityException) {
            throw MoveTargetOutOfBoundsException("Cannot inject touch actions outside the app under test: ${e.cause}")
        }
    }

    // A failed sequence may have delivered only a prefix. On a lift the adapter
    // has already removed those fingers, so use the original pointer snapshots.
    fun cancel() {
        for (event in events.asReversed()) {
            val cancel = MotionEvent.obtain(event)
            try {
                cancel.action = MotionEvent.ACTION_CANCEL
                if (controller.injectMotionEvent(cancel)) return
            } catch (_: Exception) {
                // Preserve the original failure.
            } finally {
                cancel.recycle()
            }
        }
    }
}
