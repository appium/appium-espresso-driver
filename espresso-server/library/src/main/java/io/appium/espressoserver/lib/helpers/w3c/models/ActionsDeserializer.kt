package io.appium.espressoserver.lib.helpers.w3c.models

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import java.lang.reflect.Type
import kotlin.math.PI

/** Check the wire types before Gson can coerce strings to numbers or numbers to strings. */
internal class ActionsDeserializer : JsonDeserializer<Actions> {
    override fun deserialize(json: JsonElement, type: Type, context: JsonDeserializationContext): Actions {
        val sources = json.obj("request").array("actions").map { raw ->
            val source = raw.obj("input source")
            source.string("id")
            val sourceType = source.string("type")
            if (sourceType !in setOf("pointer", "key", "none", "wheel")) invalid("input source type")
            if (sourceType == "pointer" && source.has("parameters")) {
                val params = source["parameters"].obj("parameters")
                if (params.has("pointerType") && params.string("pointerType") !in setOf("touch", "mouse", "pen")) {
                    invalid("pointerType")
                }
            }
            for (item in source.array("actions")) {
                validate(item.obj("action"))
            }
            context.deserialize<InputSource>(source, InputSource::class.java)
        }
        return Actions().apply { actions = sources }
    }

    private fun validate(item: JsonObject) {
        val type = item.string("type")
        if (type == "pause" || type == "pointerMove" || type == "scroll") {
            item.number("duration", 0.0, 9_007_199_254_740_991.0, integer = true)
        }
        when (type) {
            "pointerDown", "pointerUp" -> item.number("button", 0.0, Int.MAX_VALUE.toDouble(), integer = true)
            "pointerMove" -> {
                val viewport = item.validateOrigin(allowPointer = true)
                // Relative offsets default to zero. Absolute coordinates must be supplied.
                item.number("x", required = viewport)
                item.number("y", required = viewport)
            }
            "scroll" -> {
                item.validateOrigin(allowPointer = false)
                item.number("x", integer = true, required = true)
                item.number("y", integer = true, required = true)
                for (axis in listOf("deltaX", "deltaY")) {
                    item.number(axis, Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble(), integer = true, required = true)
                }
                return
            }
            "keyDown", "keyUp" -> {
                item.string("value")
                return
            }
            "pause", "pointerCancel" -> return
            else -> invalid("action type")
        }

        item.number("pressure", 0.0, 1.0)
        item.number("size", 0.0, 1.0)
        item.number("width", 0.0)
        item.number("height", 0.0)
        item.number("tangentialPressure", -1.0, 1.0)
        item.number("tiltX", -90.0, 90.0, integer = true)
        item.number("tiltY", -90.0, 90.0, integer = true)
        item.number("twist", 0.0, 359.0, integer = true)
        item.number("altitudeAngle", 0.0, PI / 2)
        item.number("azimuthAngle", 0.0, 2 * PI)
    }

    /** Validate the origin and return whether it uses viewport coordinates. */
    private fun JsonObject.validateOrigin(allowPointer: Boolean): Boolean {
        val origin = get("origin") ?: return true
        if (origin.isJsonObject) {
            origin.asJsonObject.string(Origin.ELEMENT)
            return false
        }
        return when (string("origin")) {
            Origin.VIEWPORT -> true
            Origin.POINTER -> if (allowPointer) false else invalid("origin")
            else -> invalid("origin")
        }
    }

    private fun JsonElement.obj(name: String) = if (isJsonObject) asJsonObject else invalid(name)
    private fun JsonObject.array(name: String) =
            get(name)?.takeIf { it.isJsonArray }?.asJsonArray ?: invalid(name)

    private fun JsonObject.string(name: String) =
            get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString ?: invalid(name)

    private fun JsonObject.number(name: String, min: Double = -Double.MAX_VALUE, max: Double = Double.MAX_VALUE,
                                  integer: Boolean = false, required: Boolean = false) {
        val value = get(name) ?: if (required) invalid(name) else return
        if (!value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) invalid(name)
        val number = value.asDouble
        if (number !in min..max || (integer && number % 1.0 != 0.0)) invalid(name)
    }

    private fun invalid(name: String): Nothing = throw InvalidArgumentException("Invalid or missing '$name' in W3C actions")
}
