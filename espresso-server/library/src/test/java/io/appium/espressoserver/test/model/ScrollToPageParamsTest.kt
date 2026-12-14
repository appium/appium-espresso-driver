package io.appium.espressoserver.test.model

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import io.appium.espressoserver.lib.model.ScrollToPageParams
import io.appium.espressoserver.lib.model.ScrollToPageParams.ScrollTo
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ScrollToPageParamsTest {
    private val gson = Gson()

    @Test
    fun `should parse each 'scrollTo' value the driver accepts`() {
        val expected = mapOf(
            "first" to ScrollTo.FIRST,
            "last" to ScrollTo.LAST,
            "left" to ScrollTo.LEFT,
            "right" to ScrollTo.RIGHT,
        )
        for ((name, scrollTo) in expected) {
            val params = gson.fromJson("""{"scrollTo": "$name"}""", ScrollToPageParams::class.java)
            assertEquals(scrollTo, params.scrollTo)
            assertNull(params.scrollToPage)
        }
    }

    @Test
    fun `should leave an unknown 'scrollTo' value unset`() {
        // Gson maps a name that no constant has to null, so the request only fails later, in
        // ScrollToPage, which asks for either 'scrollTo' or 'scrollToPage'
        val params = gson.fromJson("""{"scrollTo": "up"}""", ScrollToPageParams::class.java)
        assertNull(params.scrollTo)
        assertNull(params.scrollToPage)
    }

    @Test
    fun `should parse a page index and smooth scrolling`() {
        val params = gson.fromJson("""{"scrollToPage": 2, "smoothScroll": true}""", ScrollToPageParams::class.java)
        assertNull(params.scrollTo)
        assertEquals(2, params.scrollToPage)
        assertEquals(true, params.smoothScroll)
    }

    @Test
    fun `should reject a page index that is not a number`() {
        assertFailsWith<JsonSyntaxException> {
            gson.fromJson("""{"scrollToPage": "NOT A NUMBER"}""", ScrollToPageParams::class.java)
        }
    }
}
