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
import android.text.SpannableString
import android.view.View
import android.widget.FrameLayout
import io.appium.espressoserver.lib.handlers.GetAttribute
import io.appium.espressoserver.lib.handlers.GetDisplayed
import io.appium.espressoserver.lib.handlers.exceptions.StaleElementException
import io.appium.espressoserver.lib.helpers.EspressoViewsCache
import io.appium.espressoserver.lib.helpers.ViewState
import io.appium.espressoserver.lib.model.AppiumParams
import io.appium.espressoserver.lib.model.EspressoElement
import io.appium.espressoserver.lib.model.ViewElement
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class `Espresso Views Cache Tests` {
    @After
    fun tearDown() = EspressoViewsCache.reset()

    private fun gc(until: () -> Boolean = { false }) {
        repeat(10) {
            if (until()) return
            System.gc()
            Thread.sleep(50)
        }
    }

    // The views below are created in separate functions, so no local variable of a test holds them

    private fun cacheDetachedView(): String =
        EspressoElement(ViewState(View(RuntimeEnvironment.getApplication()))).element

    private fun cacheAttachedView(activity: Activity): String {
        val view = View(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(view) })
        return EspressoElement(ViewState(view)).element
    }

    private fun params(id: String, name: String? = null) = AppiumParams().apply {
        initUriMapping(listOfNotNull(
            "elementId" to id,
            name?.let { "name" to it }
        ).toMap())
    }

    // Simulates a collected view deterministically; System.gc() is only a hint
    private fun collectedElementId(): String {
        val id = cacheDetachedView()
        EspressoViewsCache.clearView(id)
        assertNull(EspressoViewsCache.get(id))
        return id
    }

    @Test
    fun `cache releases a view that is not referenced elsewhere`() {
        val id = cacheDetachedView()

        gc { EspressoViewsCache.get(id) == null }

        assertNull(EspressoViewsCache.get(id))
    }

    @Test
    fun `collected view is reported as stale regardless of the staleness check`() {
        val id = collectedElementId()

        assertFailsWith<StaleElementException> { EspressoElement.getCachedViewStateById(id) }
        assertFailsWith<StaleElementException> { EspressoElement.getCachedViewStateById(id, false) }
    }

    @Test
    fun `collected view is not displayed`() {
        val id = collectedElementId()

        assertFalse(EspressoElement.isCachedViewVisible(id))
        assertFalse(GetDisplayed().handleEspresso(params(id)))
    }

    @Test
    fun `collected view is not visible in the attribute`() {
        val id = collectedElementId()

        assertEquals("false", GetAttribute().handleInternal(params(id, "visible")))
    }

    @Test
    fun `detached view that is not collected yet is not displayed either`() {
        val view = View(RuntimeEnvironment.getApplication())
        val id = EspressoElement(ViewState(view)).element

        assertSame(view, EspressoElement.getCachedViewStateById(id, false).view)
        assertFailsWith<StaleElementException> { EspressoElement.getCachedViewStateById(id) }
        assertFalse(EspressoElement.isCachedViewVisible(id))
        assertFalse(GetDisplayed().handleEspresso(params(id)))
    }

    @Test
    fun `detached view that keeps its layout bounds is not displayed`() {
        val view = View(RuntimeEnvironment.getApplication()).apply { layout(0, 0, 100, 100) }
        val id = EspressoElement(ViewState(view)).element

        // Without the explicit check the detached view would be reported as visible
        assertTrue(ViewElement(view).isVisible)
        assertFalse(EspressoElement.isCachedViewVisible(id))
        assertFalse(GetDisplayed().handleEspresso(params(id)))
        assertEquals("false", GetAttribute().handleInternal(params(id, "visible")))
    }

    @Test
    fun `returned state keeps the view alive while it is in use`() {
        val id = cacheDetachedView()
        val state = EspressoViewsCache.get(id)
        assertNotNull(state)

        gc()

        assertSame(state.view, EspressoViewsCache.get(id)?.view)
    }

    @Test
    fun `cache keeps the content description as plain text without spans`() {
        val view = View(RuntimeEnvironment.getApplication())
        val id = EspressoElement(ViewState(view, SpannableString("desc"))).element

        val description = EspressoViewsCache.get(id)?.initialContentDescription

        assertEquals("desc", description)
        assertTrue(description is String)
    }

    @Test
    fun `cache keeps a view that is attached to a hierarchy`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val id = cacheAttachedView(activity)

        gc { EspressoViewsCache.get(id) == null }

        assertNotNull(EspressoViewsCache.get(id))
        assertNotNull(EspressoElement.getCachedViewStateById(id, false))
    }
}
