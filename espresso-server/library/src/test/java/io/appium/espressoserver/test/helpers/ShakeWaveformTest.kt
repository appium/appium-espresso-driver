package io.appium.espressoserver.test.helpers

import io.appium.espressoserver.lib.helpers.ShakeWaveform
import io.appium.espressoserver.lib.helpers.ShakeWaveform.Sample
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val G = ShakeWaveform.GRAVITY
private val INTERVAL_NS = ShakeWaveform.SAMPLE_INTERVAL_MS * 1_000_000L

class `shake waveform test` {

    private fun magnitude(s: Sample) = sqrt(s.x * s.x + s.y * s.y + s.z * s.z)

    /** Port of com.squareup.seismic.ShakeDetector (medium sensitivity) */
    private fun seismicDetects(samples: List<Sample>, threshold: Int = 13): Boolean {
        val window = ArrayDeque<Pair<Long, Boolean>>()
        samples.forEachIndexed { i, s ->
            val ts = i * INTERVAL_NS
            window.addLast(ts to (magnitude(s) > threshold))
            while (window.size >= 4 && ts - window.first().first > 500_000_000L) {
                window.removeFirst()
            }
            val accelerating = window.count { it.second }
            if (window.size >= 4 &&
                window.last().first - window.first().first >= 250_000_000L &&
                accelerating >= (window.size shr 1) + (window.size shr 2)
            ) {
                return true
            }
        }
        return false
    }

    /** Port of com.facebook.react.common.ShakeDetector (dev menu) */
    private fun reactNativeDetects(samples: List<Sample>, minNumShakes: Int = 1): Boolean {
        val required = G * 1.33f
        var lastTs = -1L
        var lastShakeTs = 0L
        var numShakes = 0
        var ax0 = 0f
        var ay0 = 0f
        var az0 = 0f
        samples.forEachIndexed { i, s ->
            val ts = i * INTERVAL_NS
            if (ts - lastTs < 20_000_000L) return@forEachIndexed
            val ax = s.x
            val ay = s.y
            val az = s.z - G
            lastTs = ts
            when {
                abs(ax) > required && ax * ax0 <= 0 -> { lastShakeTs = ts; numShakes++; ax0 = ax }
                abs(ay) > required && ay * ay0 <= 0 -> { lastShakeTs = ts; numShakes++; ay0 = ay }
                abs(az) > required && az * az0 <= 0 -> { lastShakeTs = ts; numShakes++; az0 = az }
            }
            if (numShakes >= 8 * minNumShakes) return true
            if (ts - lastShakeTs > 3_000_000_000L) {
                numShakes = 0; ax0 = 0f; ay0 = 0f; az0 = 0f
            }
        }
        return false
    }

    /** The widespread "gForce > 2.7, N shakes with at least 500 ms gaps" detector */
    private fun gForceDetects(samples: List<Sample>, minShakes: Int = 2): Boolean {
        var lastShakeMs = 0L
        var count = 0
        samples.forEachIndexed { i, s ->
            val nowMs = i * ShakeWaveform.SAMPLE_INTERVAL_MS + 1000
            if (magnitude(s) / G > 2.7f) {
                if (lastShakeMs + 500 > nowMs) return@forEachIndexed
                if (lastShakeMs + 3000 < nowMs) count = 0
                lastShakeMs = nowMs
                if (++count >= minShakes) return true
            }
        }
        return false
    }

    /** Delta-based "speed" detector from many tutorials, evaluated at >= 100 ms intervals */
    private fun speedDetects(samples: List<Sample>, threshold: Float = 800f): Boolean {
        var lastIdx = 0
        var shakes = 0
        val stepSamples = (100 / ShakeWaveform.SAMPLE_INTERVAL_MS).toInt()
        for (i in stepSamples until samples.size step stepSamples) {
            val prev = samples[lastIdx]
            val cur = samples[i]
            val speed = abs(cur.x + cur.y + cur.z - prev.x - prev.y - prev.z) / 100f * 10000
            if (speed > threshold) shakes++
            lastIdx = i
        }
        return shakes >= 2
    }

    /** Gravity removed with a high-pass filter (alpha = 0.8), like in the Android docs */
    private fun highPassDetects(samples: List<Sample>, threshold: Float = 12f): Boolean {
        val gravity = floatArrayOf(0f, 0f, 0f)
        var hits = 0
        for (s in samples) {
            gravity[0] = 0.8f * gravity[0] + 0.2f * s.x
            gravity[1] = 0.8f * gravity[1] + 0.2f * s.y
            gravity[2] = 0.8f * gravity[2] + 0.2f * s.z
            val lx = s.x - gravity[0]
            val ly = s.y - gravity[1]
            val lz = s.z - gravity[2]
            if (sqrt(lx * lx + ly * ly + lz * lz) > threshold) hits++
        }
        return hits >= 4
    }

    private val default = ShakeWaveform.generate(ShakeWaveform.DEFAULT_DURATION_MS)

    @Test
    fun `should be detected by seismic`() = assertTrue(seismicDetects(default))

    @Test
    fun `should be detected by react native dev menu detector`() = assertTrue(reactNativeDetects(default))

    @Test
    fun `should be detected by react native detector requiring several shake sequences`() =
        assertTrue(reactNativeDetects(ShakeWaveform.generate(3000), minNumShakes = 2))

    @Test
    fun `should be detected by g-force detector`() = assertTrue(gForceDetects(default))

    @Test
    fun `should be detected by delta speed detector`() = assertTrue(speedDetects(default))

    @Test
    fun `should be detected by gravity-filtering detector`() = assertTrue(highPassDetects(default))

    @Test
    fun `should not be detected without the shake part`() {
        val rest = List(100) { Sample(0f, 0f, G) }
        assertTrue(!seismicDetects(rest) && !reactNativeDetects(rest) && !gForceDetects(rest))
    }

    @Test
    fun `should be detected by seismic with the minimum duration`() {
        val samples = ShakeWaveform.generate(ShakeWaveform.MIN_DURATION_MS)
        assertTrue(seismicDetects(samples))
        assertTrue(samples.any { it.x > 0 } && samples.any { it.x < 0 })
    }

    @Test
    fun `should respect sensor max range`() {
        val range = 20f
        val samples = default.map { it.clampedTo(range) }
        assertTrue(samples.all { abs(it.x) <= range && abs(it.y) <= range && abs(it.z) <= range })
        assertTrue(samples.any { abs(it.x) == range })
    }

    @Test
    fun `should start and end with rest samples under gravity`() {
        val rest = Sample(0f, 0f, G)
        assertEquals(rest, default.first())
        assertEquals(rest, default.last())
    }

    @Test
    fun `should scale with the duration`() {
        val short = ShakeWaveform.generate(500).size
        val long = ShakeWaveform.generate(1500).size
        assertEquals(1000 / ShakeWaveform.SAMPLE_INTERVAL_MS.toInt(), long - short)
    }
}
