package io.appium.espressoserver.lib.helpers.w3c.adapter.espresso

import android.os.Looper
import android.view.View
import android.view.WindowId
import android.view.WindowManager.LayoutParams
import androidx.test.platform.view.inspector.WindowInspectorCompat
import java.lang.ref.WeakReference

/** A press belongs to the window at DOWN, even if another pane later takes focus. */
internal class PointerWindow private constructor(view: View, private val id: WindowId) {
    private val root = WeakReference(view)

    fun disappeared(): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) return false
        // Avoid enumerating windows on every move sample while the original root is attached.
        if (root.get()?.windowId == id) return false
        val current = roots()
        return current.isNotEmpty() && current.all { it.windowId != null && it.windowId != id }
    }

    companion object {
        fun at(x: Float, y: Float): PointerWindow? {
            // Root bounds are local to a window. W3C pointer coordinates are on screen.
            val origin = IntArray(2)
            val target = roots().singleOrNull { view ->
                val flags = (view.layoutParams as? LayoutParams)?.flags ?: 0
                if (!view.isShown || flags and LayoutParams.FLAG_NOT_TOUCHABLE != 0) return@singleOrNull false
                view.getLocationOnScreen(origin)
                x >= origin[0] && x < origin[0] + view.width &&
                        y >= origin[1] && y < origin[1] + view.height
            }
            // An overlap or missing window is insufficient evidence to suppress an injection.
            return target?.windowId?.let { PointerWindow(target, it) }
        }

        private fun roots(): List<View> {
            if (Looper.myLooper() != Looper.getMainLooper()) return emptyList()
            return try {
                WindowInspectorCompat.getGlobalWindowViews().filter { it.isAttachedToWindow }
            } catch (_: WindowInspectorCompat.ViewRetrievalException) {
                emptyList()
            }
        }
    }
}
