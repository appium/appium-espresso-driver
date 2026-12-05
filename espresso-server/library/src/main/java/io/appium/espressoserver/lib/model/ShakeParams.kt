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

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.google.gson.annotations.SerializedName
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.ShakeWaveform

data class ShakeParams(
    // Kept raw, because Gson would silently coerce a quoted number to an integer
    @SerializedName("durationMs")
    private val _durationMs: JsonElement? = null
) : AppiumParams() {
    val durationMs: Int
        get() {
            if (_durationMs == null || _durationMs.isJsonNull) {
                return ShakeWaveform.DEFAULT_DURATION_MS
            }
            val millis = (_durationMs as? JsonPrimitive)?.takeIf { it.isNumber }
                ?.let { runCatching { it.asBigDecimal.intValueExact() }.getOrNull() }
            if (millis == null || millis !in ShakeWaveform.MIN_DURATION_MS..ShakeWaveform.MAX_DURATION_MS) {
                throw InvalidArgumentException(
                    "'durationMs' must be an integer between ${ShakeWaveform.MIN_DURATION_MS} and " +
                        "${ShakeWaveform.MAX_DURATION_MS}, got $_durationMs"
                )
            }
            return millis
        }
}
