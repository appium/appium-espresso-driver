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

package io.appium.espressoserver.test.helpers

import android.content.Intent
import com.google.gson.Gson
import io.appium.espressoserver.lib.helpers.makeIntent
import io.appium.espressoserver.lib.model.StartActivityParams
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.lang.Exception
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class `Intent Creation Tests` {

    @Test(expected = Exception::class)
    fun `should throw if none of the required options have been provided`(){
        makeIntent(null, mapOf())
    }

    @Test(expected = Exception::class)
    fun `should throw if an invalid option name as been provided`(){
        makeIntent(null, mapOf(
                "foo" to "bar"
        ))
    }

    @Test
    fun `should create intent if options were set properly`(){
        assertEquals(makeIntent(null, mapOf(
                "action" to "io.appium.espresso"
        )).action, "io.appium.espresso")

        assertEquals(makeIntent(null, mapOf(
                "data" to "content://contacts/people/1"
        )).data!!.toString(), "content://contacts/people/1")

        assertEquals(makeIntent(null, mapOf(
                "type" to "image/png"
        )).type!!.toString(), "image/png")

        assertEquals(makeIntent(null, mapOf(
                "categories" to "android.intent.category.APP_CONTACTS, android.intent.category.DEFAULT"
        )).categories.size, 2)
    }

    @Test
    fun `should create intent with valid intFlags`(){
        assertEquals(makeIntent(null, mapOf(
                "action" to "io.appium.espresso",
                "intFlags" to "0x0F"
        )).flags, 0x0F)
    }

    @Test
    fun `should create intent with valid flags`(){
        assertEquals(makeIntent(null, mapOf(
                "action" to "io.appium.espresso",
                "flags" to "GRANT_READ_URI_PERMISSION, FLAG_EXCLUDE_STOPPED_PACKAGES"
        )).flags, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_EXCLUDE_STOPPED_PACKAGES)
    }

    @Test
    fun `should create intent with valid single extra args`(){
        val intent = makeIntent(null, mapOf(
                "action" to "io.appium.espresso",
                "e" to mapOf(
                        "bar" to "baz",
                        "bar5" to "baz5"
                ),
                "es" to mapOf("bar2" to "baz2"),
                "ei" to mapOf("int1" to 2L),
                "ez" to mapOf("bool1" to true),
                "el" to mapOf("long1" to 1L),
                "ef" to mapOf("float1" to 1.1)
        ))
        val extras = intent.extras!!
        assertEquals(extras.get("bar"), "baz")
        assertEquals(extras.get("bar5"), "baz5")
        assertEquals(extras.get("bar2"), "baz2")
        assertEquals(extras.getInt("int1"), 2)
        assertEquals(extras.getBoolean("bool1"), true)
        assertEquals(extras.getLong("long1"), 1L)
        assertTrue(extras.getFloat("float1") > 1.0)
    }

    @Test
    fun `should create intent with valid array extra args`(){
        val intent = makeIntent(null, mapOf<String, Any>(
                "action" to "io.appium.espresso",
                "eia" to mapOf("intarr" to "1,2, 3"),
                "ela" to mapOf("longarr" to "4, 5, 6"),
                "efa" to mapOf("floatarr" to "1.1, 2.2")
        ))
        val extras = intent.extras!!
        assertTrue(extras.getIntArray("intarr")!!.size == 3)
        assertTrue(extras.getLongArray("longarr")!!.size == 3)
        assertTrue(extras.getFloatArray("floatarr")!!.size == 2)
    }

    /** The options as the server receives them: Gson parses every number of a map of `Any` as a Double. */
    private fun optionsFromJson(json: String): Map<String, Any?> =
            Gson().fromJson(
                    """{"optionalIntentArguments": $json}""",
                    StartActivityParams::class.java
            ).optionalIntentArguments!!

    @Test
    fun `should create intent with numeric extras parsed from JSON`() {
        val intent = makeIntent(null, optionsFromJson("""{
            "action": "io.appium.espresso",
            "ei": {"int1": 2, "int2": -2147483648},
            "el": {"long1": 1, "long2": 1700000000000},
            "ef": {"float1": 1, "float2": 1.5}
        }"""))
        val extras = intent.extras!!
        assertEquals(2, extras.getInt("int1", -1))
        assertEquals(Int.MIN_VALUE, extras.getInt("int2", -1))
        assertEquals(1L, extras.getLong("long1", -1L))
        assertEquals(1700000000000L, extras.getLong("long2", -1L))
        assertEquals(1f, extras.getFloat("float1", -1f))
        assertEquals(1.5f, extras.getFloat("float2", -1f))
    }

    @Test
    fun `should reject integer extras that are not whole numbers or out of range`() {
        for (json in listOf(
                """{"action": "a", "ei": {"int1": 2.5}}""",
                """{"action": "a", "ei": {"int1": 2147483648}}""",
                """{"action": "a", "el": {"long1": 0.5}}""",
                """{"action": "a", "ei": {"int1": "2"}}"""
        )) {
            assertFailsWith<IllegalArgumentException>(json) { makeIntent(null, optionsFromJson(json)) }
        }
    }

    @Test
    fun `should print rejected numbers as they are written in JSON`() {
        val e = assertFailsWith<IllegalArgumentException> {
            makeIntent(null, optionsFromJson("""{"action": "a", "ei": {"int1": 2147483648}}"""))
        }
        assertTrue(e.message!!.contains("'2147483648' is given instead"), e.message)
        val e2 = assertFailsWith<IllegalArgumentException> {
            makeIntent(null, optionsFromJson("""{"action": "a", "el": {"long1": 9007199254740992}}"""))
        }
        assertTrue(e2.message!!.contains("'9007199254740992' is given instead"), e2.message)
    }

    @Test
    fun `should reject long extras that a JSON number cannot hold exactly`() {
        // Gson turns 9007199254740993 into 9007199254740992.0, which must not reach the app as another number
        for (json in listOf(
                """{"action": "a", "el": {"long1": 9007199254740993}}""",
                """{"action": "a", "el": {"long1": 9007199254740992}}""",
                """{"action": "a", "el": {"long1": -9007199254740993}}"""
        )) {
            val e = assertFailsWith<IllegalArgumentException>(json) { makeIntent(null, optionsFromJson(json)) }
            assertTrue(e.message!!.contains("between -9007199254740991 and 9007199254740991"), e.message)
        }
        val extras = makeIntent(null, optionsFromJson(
                """{"action": "a", "el": {"long1": 9007199254740991, "long2": -9007199254740991}}"""
        )).extras!!
        assertEquals(9007199254740991L, extras.getLong("long1", -1L))
        assertEquals(-9007199254740991L, extras.getLong("long2", -1L))
    }
}
