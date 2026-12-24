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

package io.appium.espressoserver.lib.model.settings

import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException

/**
 * What a find does if it has more matches than the elements cache holds:
 * `truncate` logs a warning and returns only the first matches that fit, `throw` fails the find.
 */
object ElementsCacheOverflowPolicySetting : AbstractSetting() {
    const val TRUNCATE = "truncate"
    const val THROW = "throw"

    override var name: String = "elementsCacheOverflowPolicy"

    @Volatile
    private var policy = TRUNCATE

    val isThrow: Boolean
        get() = policy == THROW

    override fun value(): String = policy

    override fun apply(value: Any?) {
        val requested = (value as? String)?.trim()?.lowercase()
        if (requested != TRUNCATE && requested != THROW) {
            throw InvalidArgumentException(
                "The '$name' setting must be either '$TRUNCATE' or '$THROW'. Got: '$value'"
            )
        }
        policy = requested
    }

    fun reset() {
        policy = TRUNCATE
    }
}
