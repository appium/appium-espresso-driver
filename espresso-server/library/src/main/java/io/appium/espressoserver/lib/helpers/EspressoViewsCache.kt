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
import android.view.View
import androidx.test.espresso.Root
import org.hamcrest.Matcher
import java.lang.ref.WeakReference

const val MAX_CACHE_SIZE = 1024

/** Holds the view weakly: a detached view must not keep its destroyed Activity alive. */
class ViewState(
    view: View,
    val initialContentDescription: CharSequence? = view.contentDescription,
    val rootMatcher: Matcher<Root>? = null
) {
    private val viewRef = WeakReference(view)

    /** The cached view, or null if it has been garbage-collected (the element is stale) */
    val viewOrNull: View? get() = viewRef.get()

    val view: View get() = viewRef.get() ?: throw IllegalStateException("The cached view has been collected")
}

object EspressoViewsCache {
    private val cache = LruCache<String, ViewState>(MAX_CACHE_SIZE)

    fun put(id: String, viewState: ViewState) {
        cache.put(id, viewState)
    }

    /** Returns the cached entries, which are the first ones if there are too many. */
    fun putAll(viewStates: Map<String, ViewState>): Map<String, ViewState> =
        cache.putBatch(viewStates)

    fun get(id: String): ViewState? = cache.get(id)

    fun has(id: String): Boolean = cache.get(id) != null

    fun reset() {
        cache.evictAll()
    }
}
