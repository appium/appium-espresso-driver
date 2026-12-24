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

data class ViewState(
    val view: View,
    val initialContentDescription: CharSequence? = view.contentDescription,
    val rootMatcher: Matcher<Root>? = null
)

/**
 * The cache holds views weakly: a detached view must not keep its destroyed Activity alive.
 * [get] hands out a [ViewState] that holds the view strongly, so the view cannot be collected
 * while a request is using it.
 */
object EspressoViewsCache {
    private class Entry(viewState: ViewState) {
        private val viewRef = WeakReference(viewState.view)
        // A plain String: spans of a CharSequence may capture the Activity
        private val initialContentDescription = viewState.initialContentDescription?.toString()
        private val rootMatcher = viewState.rootMatcher

        fun toViewState(): ViewState? =
            viewRef.get()?.let { ViewState(it, initialContentDescription, rootMatcher) }

        fun clear() = viewRef.clear()
    }

    private val cache = LruCache<String, Entry>(MAX_CACHE_SIZE)

    fun put(id: String, viewState: ViewState) {
        cache.put(id, Entry(viewState))
    }

    /** Returns the cached entries, which are the first ones if there are too many. */
    fun putAll(viewStates: Map<String, ViewState>): Map<String, ViewState> {
        val kept = cache.putBatch(viewStates.mapValues { Entry(it.value) })
        return kept.mapValues { viewStates.getValue(it.key) }
    }

    /** @return the cached state, or null if there is no such entry or its view has been collected */
    fun get(id: String): ViewState? = cache.get(id)?.toViewState()

    /** @return true if there is an entry, even if its view has been collected already */
    fun has(id: String): Boolean = cache.get(id) != null

    /** Drops the cached view as if it had been collected. For tests. */
    internal fun clearView(id: String) {
        cache.get(id)?.clear()
    }

    fun reset() {
        cache.evictAll()
    }
}
