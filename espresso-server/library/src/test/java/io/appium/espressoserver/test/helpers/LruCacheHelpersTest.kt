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

package io.appium.espressoserver.test.helpers

import android.util.LruCache
import io.appium.espressoserver.lib.helpers.putBatch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

// Robolectric provides the android.util.LruCache implementation
@RunWith(RobolectricTestRunner::class)
class `LruCache Helpers Tests` {

    private val cache = LruCache<String, String>(3)

    private fun batch(vararg ids: String) = ids.associateWith { it }

    private fun cached(vararg ids: String) = ids.filter { cache.get(it) != null }

    @Test
    fun `should only keep and return the first entries of a batch exceeding the limit`() {
        cache.put("a", "a")
        val kept = cache.putBatch(batch("b", "c", "d", "e", "f"))
        assertEquals(listOf("b", "c", "d"), kept.keys.toList())
        assertEquals(listOf("b", "c", "d"), cached("a", "b", "c", "d", "e", "f"))
    }

    @Test
    fun `should return the whole batch within the limit`() {
        assertEquals(listOf("a", "b"), cache.putBatch(batch("a", "b")).keys.toList())
    }

    @Test
    fun `should evict the last entries of a batch first`() {
        cache.putBatch(batch("a", "b", "c"))
        cache.put("d", "d")
        assertEquals(listOf("a", "b", "d"), cached("a", "b", "c", "d"))
    }
}
