package io.appium.espressoserver.test.handlers

import android.text.InputFilter
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.widget.EditText
import io.appium.espressoserver.lib.handlers.commitToEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TypeTextTest {
    private open class Editor : EditText(RuntimeEnvironment.getApplication()) {
        override fun isFocused() = true
        override fun hasWindowFocus() = true
        override fun isShown() = true
    }

    @Test
    fun preservesTheWordAnImeMarkedAsComposing() {
        val editor = Editor()
        editor.setText("Left is best")
        editor.setSelection(editor.length())
        val ime = editor.onCreateInputConnection(EditorInfo())!!
        ime.setComposingRegion(8, 12)
        assertEquals(8, BaseInputConnection.getComposingSpanStart(editor.text))
        assertTrue(commitToEditor(editor, "hello"))
        assertEquals("Left is besthello", editor.text.toString())
        assertEquals(-1, BaseInputConnection.getComposingSpanStart(editor.text))
        ime.closeConnection()
    }

    @Test
    fun replacesTheSelectionAndRespectsInputFilters() {
        val editor = Editor()
        editor.setText("abcdef")
        editor.setSelection(1, 4)
        editor.filters = arrayOf(InputFilter.LengthFilter(5))
        assertTrue(commitToEditor(editor, "XYZ"))
        assertEquals("aXYef", editor.text.toString())
        assertEquals(3, editor.selectionStart)
        assertEquals(3, editor.selectionEnd)
    }

    @Test
    fun rejectsReadOnlyEditorsAndMissingConnections() {
        assertFalse(commitToEditor(Editor().apply { keyListener = null }, "x"))
        val editor = object : Editor() {
            override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? = null
        }
        assertFalse(commitToEditor(editor, "x"))
    }

    @Test
    fun doesNotCommitIfFinishingCompositionMakesTheEditorReadOnly() {
        val editor = object : Editor() {
            override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection =
                object : InputConnectionWrapper(super.onCreateInputConnection(outAttrs), false) {
                    override fun finishComposingText(): Boolean {
                        val result = super.finishComposingText()
                        keyListener = null
                        return result
                    }
                }
        }
        editor.setText("keep")
        editor.setSelection(0, 4)
        assertFalse(commitToEditor(editor, "replace"))
        assertEquals("keep", editor.text.toString())
    }

    @Test
    fun closesTheConnectionWithoutRetryingIfTheEditorDeclines() {
        var closed = false
        var calls = 0
        val editor = object : Editor() {
            override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection =
                object : InputConnectionWrapper(super.onCreateInputConnection(outAttrs), false) {
                    override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                        calls++
                        return false
                    }

                    override fun closeConnection() {
                        closed = true
                        super.closeConnection()
                    }
                }
        }
        assertFalse(commitToEditor(editor, "x"))
        assertEquals(1, calls)
        assertTrue(closed)
    }
}
