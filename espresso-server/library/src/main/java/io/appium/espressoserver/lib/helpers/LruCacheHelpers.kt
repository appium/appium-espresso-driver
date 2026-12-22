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

import android.util.LruCache

/**
 * Caches the matches of a single lookup, at most as many as the cache holds,
 * and returns the cached ones. The last matches are evicted first.
 */
fun <V : Any> LruCache<String, V>.putBatch(batch: Map<String, V>): Map<String, V> {
    if (batch.size > maxSize()) {
        AndroidLogger.warn(
            "Found ${batch.size} elements, but only the first ${maxSize()} are returned; " +
                "use a narrower locator"
        )
    }
    val kept = batch.entries.take(maxSize())
    // LruCache locks on itself, so this keeps other requests from interleaving with the batch
    synchronized(this) {
        kept.asReversed().forEach { put(it.key, it.value) }
    }
    return kept.associate { it.key to it.value }
}
