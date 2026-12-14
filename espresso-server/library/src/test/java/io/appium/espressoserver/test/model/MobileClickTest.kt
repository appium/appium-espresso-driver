package io.appium.espressoserver.test.model

import androidx.test.espresso.action.GeneralLocation.TOP_RIGHT
import androidx.test.espresso.action.GeneralLocation.VISIBLE_CENTER
import androidx.test.espresso.action.Press.FINGER
import androidx.test.espresso.action.Press.PINPOINT
import androidx.test.espresso.action.Tap.DOUBLE
import androidx.test.espresso.action.Tap.LONG
import androidx.test.espresso.action.Tap.SINGLE
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonPrimitive
import io.appium.espressoserver.lib.model.MobileClickActionParams
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class `mobile clickAction test` {

    @Test
    fun `should parse 'MobileClickParams' and set defaults if some params not provided` () {
        val jsonElement = JsonObject()
        val clickActionParams = MobileClickActionParams.MobileClickActionParamsDeserializer()
                .deserialize(jsonElement, null, null)
        assertEquals(clickActionParams.inputDevice, 0)
        assertEquals(clickActionParams.buttonState, 0)
        assertEquals(clickActionParams.tapper, SINGLE)
        assertEquals(clickActionParams.coordinatesProvider, VISIBLE_CENTER)
        assertEquals(clickActionParams.precisionDescriber, FINGER)
    }

    @Test
    fun `should parse 'MobileClickParams' and set values if all params provided` () {
        val jsonElement = JsonObject()
        jsonElement.add("inputDevice", JsonPrimitive(2))
        jsonElement.add("buttonState", JsonPrimitive("3"))
        jsonElement.add("tapper", JsonPrimitive("DOUBLE"))
        jsonElement.add("coordinatesProvider", JsonPrimitive("TOP_RIGHT"))
        jsonElement.add("precisionDescriber", JsonPrimitive("PINPOINT"))
        val clickActionParams = MobileClickActionParams.MobileClickActionParamsDeserializer()
                .deserialize(jsonElement, null, null)
        assertEquals(clickActionParams.inputDevice, 2)
        assertEquals(clickActionParams.buttonState, 3)
        assertEquals(clickActionParams.tapper, DOUBLE)
        assertEquals(clickActionParams.coordinatesProvider, TOP_RIGHT)
        assertEquals(clickActionParams.precisionDescriber, PINPOINT)

    }

    @Test
    fun `should parse the enum values without respect to the case` () {
        val clickActionParams = Gson().fromJson(
                """{"tapper": "long", "coordinatesProvider": "top_right", "precisionDescriber": "pinpoint"}""",
                MobileClickActionParams::class.java)
        assertEquals(LONG, clickActionParams.tapper)
        assertEquals(TOP_RIGHT, clickActionParams.coordinatesProvider)
        assertEquals(PINPOINT, clickActionParams.precisionDescriber)
    }

    @Test
    fun `should reject an unknown enum value` () {
        for (property in listOf("tapper", "coordinatesProvider", "precisionDescriber")) {
            // Through Gson, as the router parses the parameters, so the @JsonAdapter wiring is covered too
            val e = assertFailsWith<JsonParseException> {
                Gson().fromJson("""{"$property": "triple"}""", MobileClickActionParams::class.java)
            }
            assertTrue(e.message!!.contains("'TRIPLE' is not a valid '$property' type"), e.message)
        }
    }

    @Test
    fun `should reject a non-numeric inputDevice or buttonState` () {
        for (property in listOf("inputDevice", "buttonState")) {
            val jsonElement = JsonObject()
            jsonElement.add(property, JsonPrimitive("wrong"))
            assertFailsWith<NumberFormatException>(property) {
                MobileClickActionParams.MobileClickActionParamsDeserializer().deserialize(jsonElement, null, null)
            }
        }
    }
}
