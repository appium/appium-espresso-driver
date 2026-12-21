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

package io.appium.espressoserver.lib.helpers

/** LRU cache of elements, which never evicts the entries being added, even above [maxSize]. */
class ElementCache<V : Any>(private val maxSize: Int) {
    // Access-ordered, so the eldest entries come first
    private val entries = LinkedHashMap<String, V>(16, 0.75f, true)

    @Synchronized
    fun putAll(batch: Map<String, V>) {
        entries.putAll(batch)
        val excess = entries.size - maxOf(maxSize, batch.size)
        val eldest = entries.keys.iterator()
        repeat(excess) {
            eldest.next()
            eldest.remove()
        }
    }

    fun put(id: String, value: V) = putAll(mapOf(id to value))

    @Synchronized
    fun get(id: String?): V? = entries[id]

    @Synchronized
    fun clear() = entries.clear()
}
