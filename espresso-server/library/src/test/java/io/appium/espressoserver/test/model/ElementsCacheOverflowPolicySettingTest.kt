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

import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.model.settings.ElementsCacheOverflowPolicySetting
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class `Elements Cache Overflow Policy Setting Tests` {
    private val setting = ElementsCacheOverflowPolicySetting

    @After
    fun resetPolicy() = setting.reset()

    @Test
    fun `should truncate by default`() {
        assertEquals("elementsCacheOverflowPolicy", setting.name)
        assertEquals("truncate", setting.value())
        assertFalse(setting.isThrow)
    }

    @Test
    fun `should be able to throw regardless of the case`() {
        setting.apply("THROW")
        assertEquals("throw", setting.value())
        assertTrue(setting.isThrow)
    }

    @Test
    fun `should reset to the default`() {
        setting.apply("throw")
        setting.reset()
        assertFalse(setting.isThrow)
    }

    @Test
    fun `should reject unknown and non-string values`() {
        assertFailsWith<InvalidArgumentException> { setting.apply("grow") }
        assertFailsWith<InvalidArgumentException> { setting.apply(true) }
        assertFailsWith<InvalidArgumentException> { setting.apply(null) }
        assertFalse(setting.isThrow)
    }
}
