/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.appium.espressoserver.test.model

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import io.appium.espressoserver.lib.handlers.exceptions.StaleElementException
import io.appium.espressoserver.lib.helpers.EspressoViewsCache
import io.appium.espressoserver.lib.helpers.ViewState
import io.appium.espressoserver.lib.model.EspressoElement
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
class `Espresso Views Cache Tests` {
    @After
    fun tearDown() = EspressoViewsCache.reset()

    private fun collect(state: ViewState) {
        repeat(10) {
            if (state.viewOrNull == null) return
            System.gc()
            Thread.sleep(50)
        }
    }

    @Test
    fun `cache does not keep a view that is not referenced anywhere else`() {
        // The view is created in a separate function, so no local holds it
        fun cacheDetachedView(): Pair<String, ViewState> {
            val state = ViewState(View(RuntimeEnvironment.getApplication()))
            return EspressoElement(state).element to state
        }
        val (id, state) = cacheDetachedView()
        collect(state)

        assertNull(state.viewOrNull)
        assertFailsWith<StaleElementException> { EspressoElement.getCachedViewStateById(id) }
        assertFailsWith<StaleElementException> { EspressoElement.getCachedViewStateById(id, false) }
    }

    @Test
    fun `cache keeps a view that is attached to a hierarchy`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = View(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(view) })
        val id = EspressoElement(ViewState(view)).element

        System.gc()

        assertSame(view, EspressoElement.getCachedViewStateById(id).view)
        assertNotNull(EspressoViewsCache.get(id)?.viewOrNull)
    }
}
