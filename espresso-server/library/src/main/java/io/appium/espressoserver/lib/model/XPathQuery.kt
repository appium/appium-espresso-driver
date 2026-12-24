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

package io.appium.espressoserver.lib.model

import io.appium.espressoserver.lib.handlers.exceptions.XPathLookupException
import io.appium.xpath2.DocumentLoader
import io.appium.xpath2.EvaluationLimits
import org.eclipse.wst.xml.xpath2.api.Item
import org.eclipse.wst.xml.xpath2.api.XPath2Expression
import org.eclipse.wst.xml.xpath2.processor.Engine
import org.eclipse.wst.xml.xpath2.processor.StaticError
import org.eclipse.wst.xml.xpath2.processor.util.DynamicContextBuilder
import org.eclipse.wst.xml.xpath2.processor.util.StaticContextBuilder
import org.w3c.dom.Element
import java.io.InputStream

/** A compiled XPath 2.0 expression, which is evaluated against the XML page source. */
internal class XPathQuery(
    private val selector: String,
    private val expression: XPath2Expression,
    private val staticContext: StaticContextBuilder
) {
    /** Returns the integer values of [attributeName] of the matched element nodes. */
    fun evaluateNodeIds(xml: InputStream, attributeName: String, limit: Int? = null): List<Int> =
        evaluate(xml, attributeName, limit) { it }

    /**
     * Returns what [resolve] makes of the integer values of [attributeName] of the matched element
     * nodes, without the ones it gives null for. Stops reading the result after [limit] items.
     */
    fun <T : Any> evaluate(
        xml: InputStream,
        attributeName: String,
        limit: Int? = null,
        resolve: (Int) -> T?
    ): List<T> {
        val document = DocumentLoader.parse(xml)
        // The result is lazy, so it is read within the limits as well
        XPATH_LIMITS.enter().use {
            val items = lookup { expression.evaluate(DynamicContextBuilder(staticContext), arrayOf<Any>(document)) }
                .iterator()
            val matches = object : Iterator<Item> {
                override fun hasNext() = lookup { items.hasNext() }
                override fun next() = lookup { items.next() }
            }.asSequence()
                .map { it.nativeValue }
                .filterIsInstance<Element>()
                .filter { it.hasAttribute(attributeName) }
                .map { it.getAttribute(attributeName).toInt() }
                .mapNotNull(resolve)
            return (if (limit != null) matches.take(limit) else matches).toList()
        }
    }

    // Reports what fails in the engine as an invalid selector
    private inline fun <R> lookup(block: () -> R): R = try {
        block()
    } catch (e: Exception) {
        throw XPathLookupException.evaluationFailure(selector, e.message ?: e.javaClass.simpleName)
    }
}

// 10 seconds and 64 MB of estimated memory per query
private val XPATH_LIMITS = EvaluationLimits.defaults()

private const val XS_NAMESPACE = "http://www.w3.org/2001/XMLSchema"
private const val FN_NAMESPACE = "http://www.w3.org/2005/xpath-functions"

internal fun compileXpathQuery(selector: String): XPathQuery {
    val staticContext = StaticContextBuilder()
        .withNamespace("xs", XS_NAMESPACE)
        .withNamespace("fn", FN_NAMESPACE)
    return try {
        XPathQuery(selector, Engine().parseExpression(selector, staticContext), staticContext)
    } catch (e: StaticError) {
        throw XPathLookupException(selector, e.message ?: e.javaClass.simpleName)
    }
}
