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

package io.appium.espressoserver.lib.handlers

import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.ShakeSimulator
import io.appium.espressoserver.lib.helpers.ShakeWaveform
import io.appium.espressoserver.lib.model.ShakeParams

class MobileShake : RequestHandler<ShakeParams, Void?> {
    override fun handleInternal(params: ShakeParams): Void? {
        val durationMs = params.durationMs
        if (durationMs !in ShakeWaveform.MIN_DURATION_MS..ShakeWaveform.MAX_DURATION_MS) {
            throw InvalidArgumentException(
                "'durationMs' must be between ${ShakeWaveform.MIN_DURATION_MS} and " +
                    "${ShakeWaveform.MAX_DURATION_MS}, got $durationMs"
            )
        }
        ShakeSimulator.shake(durationMs)
        return null
    }
}
