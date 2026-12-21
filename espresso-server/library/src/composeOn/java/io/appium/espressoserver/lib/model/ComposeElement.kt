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

import androidx.compose.ui.test.SemanticsNodeInteraction
import com.google.gson.annotations.SerializedName
import io.appium.espressoserver.lib.helpers.ComposeViewCache
import java.util.UUID

class ComposeElement private constructor(
    @field:SerializedName(W3C_ELEMENT_KEY, alternate = [JSONWP_ELEMENT_KEY])
    override val element: String,
) : BaseElement {
    constructor(node: SemanticsNodeInteraction) : this(UUID.randomUUID().toString()) {
        ComposeViewCache.put(element, node)
    }

    companion object {
        /** Caches all nodes at once, so none of them evicts another one. */
        fun listOf(nodes: List<SemanticsNodeInteraction>): List<ComposeElement> {
            val cached = nodes.associateBy { UUID.randomUUID().toString() }
            ComposeViewCache.putAll(cached)
            return cached.keys.map { ComposeElement(it) }
        }
    }
}
