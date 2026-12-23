/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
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

import io.appium.espressoserver.lib.handlers.UpdateSettings
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.model.GlobalSession
import io.appium.espressoserver.lib.model.SessionParams
import io.appium.espressoserver.lib.model.SettingsParams
import io.appium.espressoserver.lib.model.settings.ElementsCacheOverflowPolicySetting
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Robolectric provides the android.util.LruCache behind the element caches
@RunWith(RobolectricTestRunner::class)
class `Global Session Tests` {
    private val caps = SessionParams.W3CCapabilities(null, null)

    @After
    fun cleanUp() = GlobalSession.delete()

    @Test
    fun `should reset the overflow policy when a session is deleted`() {
        GlobalSession.create(caps)
        ElementsCacheOverflowPolicySetting.apply("throw")
        GlobalSession.delete()
        assertFalse(ElementsCacheOverflowPolicySetting.isThrow)
    }

    @Test
    fun `should reset the overflow policy when a session is replaced`() {
        GlobalSession.create(caps)
        ElementsCacheOverflowPolicySetting.apply("throw")
        assertTrue(ElementsCacheOverflowPolicySetting.isThrow)
        GlobalSession.create(caps)
        assertFalse(ElementsCacheOverflowPolicySetting.isThrow)
    }

    @Test
    fun `should list the registered setting names for an unknown setting`() {
        val error = assertFailsWith<InvalidArgumentException> {
            UpdateSettings().handleInternal(SettingsParams(mapOf("unknown" to "x")))
        }
        assertContains(error.message.orEmpty(), "elementsCacheOverflowPolicy")
    }
}
