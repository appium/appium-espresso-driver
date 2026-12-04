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

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates accelerometer samples (including gravity) that look like a real hand shake
 * to the common shake detectors: strong, sign-alternating peaks on the dominant axis
 * at ~5 Hz, preceded by a short rest period so that gravity filters can settle.
 */
object ShakeWaveform {
    const val GRAVITY = 9.80665f
    const val SAMPLE_INTERVAL_MS = 20L
    const val DEFAULT_DURATION_MS = 1000
    const val MIN_DURATION_MS = 100
    const val MAX_DURATION_MS = 60_000

    private const val FREQUENCY_HZ = 5.0
    private const val PEAK_X = 30.0
    private const val PEAK_Y = 15.0
    private const val Y_PHASE = PI / 3
    // Makes the wave closer to a square one, so most samples stay above detection thresholds
    private const val SQUARENESS = 2.5
    private const val REST_SAMPLES_BEFORE = 10
    private const val REST_SAMPLES_AFTER = 5

    data class Sample(val x: Float, val y: Float, val z: Float)

    fun generate(durationMs: Int, maxRange: Float = Float.POSITIVE_INFINITY): List<Sample> {
        val shakeSamples = (durationMs / SAMPLE_INTERVAL_MS).toInt().coerceAtLeast(1)
        val rest = Sample(0f, 0f, GRAVITY)
        val result = ArrayList<Sample>(REST_SAMPLES_BEFORE + shakeSamples + REST_SAMPLES_AFTER)
        repeat(REST_SAMPLES_BEFORE) { result.add(rest) }
        for (i in 0 until shakeSamples) {
            val phase = 2 * PI * FREQUENCY_HZ * (i * SAMPLE_INTERVAL_MS / 1000.0)
            result.add(
                Sample(
                    x = squareish(phase, PEAK_X).toFloat().coerceIn(-maxRange, maxRange),
                    y = squareish(phase + Y_PHASE, PEAK_Y).toFloat().coerceIn(-maxRange, maxRange),
                    z = GRAVITY
                )
            )
        }
        repeat(REST_SAMPLES_AFTER) { result.add(rest) }
        return result
    }

    private fun squareish(phase: Double, peak: Double): Double =
        peak * tanh(SQUARENESS * sin(phase)) / tanh(SQUARENESS)
}
