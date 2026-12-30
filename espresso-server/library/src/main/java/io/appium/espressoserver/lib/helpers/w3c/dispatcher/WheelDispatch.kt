package io.appium.espressoserver.lib.helpers.w3c.dispatcher

import io.appium.espressoserver.lib.helpers.w3c.adapter.W3CActionAdapter
import io.appium.espressoserver.lib.helpers.w3c.models.ActionObject
import io.appium.espressoserver.lib.helpers.w3c.state.KeyInputState
import java.util.concurrent.Callable
import kotlin.math.roundToInt

internal object WheelDispatch {
    fun scroll(adapter: W3CActionAdapter, action: ActionObject, tickDuration: Float,
               start: Long, keys: KeyInputState): Callable<BaseDispatchResult> {
        val (x, y) = requireNotNull(action.moveTarget)
        val duration = action.duration ?: tickDuration
        var sentX = 0
        var sentY = 0
        // Round cumulative positions so fractional steps cannot lose pixels.
        fun step(): Callable<BaseDispatchResult> = Callable {
            val elapsed = adapter.tickTime() - start
            val ratio = if (duration > 0) (elapsed / duration.toDouble()).coerceIn(0.0, 1.0) else 1.0
            val targetX = (ratio * action.deltaX).roundToInt()
            val targetY = (ratio * action.deltaY).roundToInt()
            object : BaseDispatchResult() {
                override fun perform() {
                    if (sentX != targetX || sentY != targetY) {
                        adapter.scroll(x, y, targetX - sentX, targetY - sentY, keys)
                        sentX = targetX
                        sentY = targetY
                    }
                    if (ratio < 1.0) next = step()
                }
            }
        }
        return step()
    }
}
