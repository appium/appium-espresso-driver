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

package io.appium.espressoserver.lib.model

import android.view.View
import android.view.ViewParent
import android.widget.AdapterView
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.EspressoException
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import com.google.gson.annotations.SerializedName
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.StaleElementException
import io.appium.espressoserver.lib.helpers.StringHelpers.charSequenceToNullableString
import io.appium.espressoserver.lib.helpers.ViewState
import io.appium.espressoserver.lib.helpers.EspressoViewsCache
import io.appium.espressoserver.lib.viewaction.ViewGetter
import io.appium.espressoserver.lib.viewmatcher.withView
import org.hamcrest.Matchers
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.hasEntry
import java.util.*

const val W3C_ELEMENT_KEY = "element-6066-11e4-a52e-4f735466cecf"
const val JSONWP_ELEMENT_KEY = "ELEMENT"

interface BaseElement {
    val element: String
}

class EspressoElement private constructor(
    @field:SerializedName(W3C_ELEMENT_KEY, alternate = [JSONWP_ELEMENT_KEY])
    override val element: String
) : BaseElement {
    constructor(viewState: ViewState) : this(UUID.randomUUID().toString()) {
        EspressoViewsCache.put(element, viewState)
    }

    companion object {
        /** Caches the views as one batch and returns only the ones that fit the cache. */
        fun listOf(viewStates: List<ViewState>): List<EspressoElement> =
            EspressoViewsCache.putAll(viewStates.associateBy { UUID.randomUUID().toString() })
                .keys.map { EspressoElement(it) }

        /**
         * Retrieve cached view and return the ViewInteraction
         */
        fun getViewInteractionById(elementId: String?): ViewInteraction {
            val cachedView = getCachedViewStateById(elementId)
            return if (cachedView.rootMatcher == null)
                onView(withView(cachedView.view))
            else
                onView(withView(cachedView.view)).inRoot(cachedView.rootMatcher)
        }

        /**
         * This is a special case:
         *
         * If the contentDescription of a cached view changed, it almost certainly means the rendering of an
         * AdapterView (ListView, GridView, Scroll, etc...) changed and the View contents were shuffled around.
         *
         * If we encounter this, try to scroll the element with the expected contentDescription into
         * view and return that element
         * Look up the view hierarchy to find the closest ancestor AdapterView
         */
        private fun lookupOffscreenView(
            initialView: View,
            initialContentDescription: String
        ): View {
            // Try scrolling the view with the expected content description into the viewport
            val dataInteraction = onData(
                hasEntry(
                    Matchers.equalTo("contentDescription"),
                    `is`(initialContentDescription)
                )
            )

            // Look up the ancestry tree until we find an AdapterView
            var ancestorAdapter: ViewParent? = initialView.parent
            while (ancestorAdapter != null) {
                ancestorAdapter = ancestorAdapter.parent
                if (ancestorAdapter is AdapterView<*>) {
                    dataInteraction.inAdapterView(withView(ancestorAdapter))
                    break
                }
            }

            dataInteraction.check(matches(isDisplayed()))
            // If successful, use that view instead of the cached view
            return ViewGetter().getView(onView(withContentDescription(initialContentDescription)))
        }

        /**
         * A stale element is not displayed. A detached view can still report visible, since
         * it may keep its layout bounds, so it is checked explicitly (the outcome must not
         * depend on whether the view has been garbage-collected yet).
         */
        fun isCachedViewVisible(elementId: String?): Boolean = try {
            val view = getCachedViewStateById(elementId, false).view
            view.isShown && ViewElement(view).isVisible
        } catch (e: StaleElementException) {
            false
        }

        /** Fails unless [elementId] is in the cache, without checking staleness or resolving bounds. */
        @Throws(InvalidArgumentException::class, NoSuchElementException::class)
        internal fun requireCachedId(elementId: String?): String {
            val id = elementId ?: throw InvalidArgumentException("Cannot find 'null' element")
            if (!EspressoViewsCache.has(id)) {
                throw NoSuchElementException(
                    "The element identified by '$id' does not exist in the cache " +
                            "or has expired. Try to find it again"
                )
            }
            return id
        }

        /**
         * @param checkStaleness if false, a detached view is returned as is. A view that has been
         * collected is always reported as stale, since there is nothing to return.
         */
        @Throws(NoSuchElementException::class, StaleElementException::class)
        fun getCachedViewStateById(elementId: String?, checkStaleness: Boolean = true): ViewState {
            val id = requireCachedId(elementId)

            // The cache holds views weakly, so a collected view is stale by definition
            val resultState = EspressoViewsCache.get(id)
                ?: throw StaleElementException(id)

            // If the cached view is gone, throw stale element exception
            if (!resultState.view.isShown) {
                if (checkStaleness) {
                    throw StaleElementException(id)
                } else {
                    return resultState
                }
            }

            val initialContentDescription =
                charSequenceToNullableString(resultState.initialContentDescription)
                    ?: return resultState
            val currentContentDescription =
                charSequenceToNullableString(resultState.view.contentDescription)
            if (currentContentDescription == initialContentDescription) {
                return resultState
            }

            try {
                EspressoViewsCache.put(
                    id,
                    ViewState(
                        lookupOffscreenView(resultState.view, initialContentDescription),
                        rootMatcher = resultState.rootMatcher
                    )
                )
            } catch (e: Exception) {
                if (e is EspressoException) {
                    if (!checkStaleness) {
                        return resultState
                    }
                    throw StaleElementException(id)
                }
                throw e
            }

            return resultState
        }
    }
}