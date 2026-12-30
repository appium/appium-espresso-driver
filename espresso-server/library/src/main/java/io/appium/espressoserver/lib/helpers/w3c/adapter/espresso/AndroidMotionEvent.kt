package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.view.MotionEvent
import androidx.test.espresso.UiController
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.w3c.models.InputSource
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState

class AndroidMotionEvent internal constructor(private val uiController: UiController) {
    private var downTime: Long = 0

    @Throws(AppiumException::class)
    fun pointerEvent(x: List<Long>?, y: List<Long>?,
                     action: Int,
                     button: Int?,
                     pointerType: InputSource.PointerType?,
                     globalKeyInputState: KeyInputState?,
                     downEvent: MotionEvent?,
                     eventTime: Long,
                     pointerIds: List<Int>? = null,
                     actionIndex: Int = 0,
                     touches: List<TouchState>? = null): MotionEvent {
        val metaState = globalKeyInputState?.toMetaState() ?: 0
        downTime = downEvent?.downTime ?: eventTime
        return MotionEventBuilder()
                .withAction(action)
                .withButtonState(extractButton(button, pointerType))
                .withPointerType(pointerType)
                .withDownTime(downTime)
                .withEventTime(eventTime)
                .withX(x)
                .withY(y)
                .withTouches(touches)
                .withPointerIds(pointerIds)
                .withActionIndex(actionIndex)
                .withMetaState(metaState)
                .withSource(downEvent?.source ?: 0)
                .build()
                .run(uiController)!!
    }

    @Throws(AppiumException::class)
    fun pointerMove(x: List<Long>?, y: List<Long>?,
                    pointerType: InputSource.PointerType?,
                    globalKeyInputState: KeyInputState?,
                    downEvent: MotionEvent?,
                    pointerIds: List<Int>? = null,
                    touches: List<TouchState>? = null) {
        val metaState = globalKeyInputState?.toMetaState() ?: 0
        MotionEventBuilder()
                .withAction(MotionEvent.ACTION_MOVE)
                .withDownTime(downEvent?.downTime ?: downTime)
                .withPointerType(pointerType)
                .withX(x)
                .withY(y)
                .withTouches(touches)
                .withPointerIds(pointerIds)
                .withMetaState(metaState)
                .withSource(downEvent?.source ?: 0)
                .build()
                .run(uiController)
    }

}
