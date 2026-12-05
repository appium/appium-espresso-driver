package io.appium.espressoserver.test.model

import com.google.gson.Gson
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.helpers.ShakeWaveform
import io.appium.espressoserver.lib.model.ShakeParams
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class `shake params test` {
    private fun parse(json: String) = Gson().fromJson(json, ShakeParams::class.java)

    @Test
    fun `should use the default duration`() {
        assertEquals(ShakeWaveform.DEFAULT_DURATION_MS, parse("{}").durationMs)
        assertEquals(ShakeWaveform.DEFAULT_DURATION_MS, parse("{\"durationMs\":null}").durationMs)
    }

    @Test
    fun `should accept integers within the range`() {
        assertEquals(2000, parse("{\"durationMs\":2000}").durationMs)
        assertEquals(ShakeWaveform.MIN_DURATION_MS, parse("{\"durationMs\":${ShakeWaveform.MIN_DURATION_MS}}").durationMs)
        assertEquals(ShakeWaveform.MAX_DURATION_MS, parse("{\"durationMs\":${ShakeWaveform.MAX_DURATION_MS}}").durationMs)
    }

    @Test
    fun `should reject values out of the range`() {
        listOf(ShakeWaveform.MIN_DURATION_MS - 1, ShakeWaveform.MAX_DURATION_MS + 1, -1).forEach {
            assertFailsWith<InvalidArgumentException> { parse("{\"durationMs\":$it}").durationMs }
        }
    }

    @Test
    fun `should reject values of a wrong type`() {
        listOf("\"1000\"", "1.5", "true", "[1000]", "{}").forEach {
            assertFailsWith<InvalidArgumentException> { parse("{\"durationMs\":$it}").durationMs }
        }
    }
}
