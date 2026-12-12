package io.appium.espressoserver.test.model

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import io.appium.espressoserver.lib.model.NavigateToParams
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NavigateToParamsTest {
    private val gson = Gson()

    @Test
    fun `should parse the menu item id`() {
        val params = gson.fromJson("""{"menuItemId": 3}""", NavigateToParams::class.java)
        assertEquals(3, params.menuItemId)
    }

    @Test
    fun `should parse a menu item id given as a numeric string`() {
        // The driver only checks that parseInt reads a number from the id, then forwards it as it was given
        val params = gson.fromJson("""{"menuItemId": "3"}""", NavigateToParams::class.java)
        assertEquals(3, params.menuItemId)
    }

    @Test
    fun `should reject a menu item id that is not a whole number`() {
        // parseInt in the driver reads "3abc" and "3.7" as 3 and lets them through, but they are no Int
        for (menuItemId in listOf("\"3abc\"", "\"3.7\"", "3.7")) {
            assertFailsWith<JsonSyntaxException>(menuItemId) {
                gson.fromJson("""{"menuItemId": $menuItemId}""", NavigateToParams::class.java)
            }
        }
    }
}
