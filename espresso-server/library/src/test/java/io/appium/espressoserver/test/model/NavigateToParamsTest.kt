package io.appium.espressoserver.test.model

import com.google.gson.Gson
import io.appium.espressoserver.lib.model.NavigateToParams
import org.junit.Test
import kotlin.test.assertEquals

class NavigateToParamsTest {
    private val gson = Gson()

    @Test
    fun `should parse the menu item id`() {
        val params = gson.fromJson("""{"menuItemId": 3}""", NavigateToParams::class.java)
        assertEquals(3, params.menuItemId)
    }

    @Test
    fun `should parse a menu item id given as a numeric string`() {
        // The driver checks that the id is a number, but forwards it as it was given
        val params = gson.fromJson("""{"menuItemId": "3"}""", NavigateToParams::class.java)
        assertEquals(3, params.menuItemId)
    }
}
