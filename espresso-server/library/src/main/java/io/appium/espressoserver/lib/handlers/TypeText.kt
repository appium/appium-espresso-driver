package io.appium.espressoserver.lib.handlers

import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import io.appium.espressoserver.lib.compose.ComposeHandlerBridge
import io.appium.espressoserver.lib.handlers.exceptions.InvalidArgumentException
import io.appium.espressoserver.lib.handlers.exceptions.InvalidElementStateException
import io.appium.espressoserver.lib.model.TextValueParams

class TypeText : RequestHandler<TextValueParams, Boolean> {
    override fun handleCompose(params: TextValueParams) = handleEspresso(params)

    override fun handleEspresso(params: TextValueParams): Boolean {
        val text = params.text ?: throw InvalidArgumentException("Missing 'text'")
        if (text.isEmpty()) return false

        // Resolve focus and insert in one UI action. Never tap the editor or close the keyboard.
        val action = InsertText(text)
        onView(isRoot()).perform(action)
        if (!action.accepted) {
            throw InvalidElementStateException("The focused element cannot accept text")
        }
        return true
    }

    private class InsertText(private val text: String) : ViewAction {
        var accepted = false
            private set

        override fun getDescription() = "insert text into the focused editor"
        override fun getConstraints() = isRoot()

        override fun perform(uiController: UiController, view: View) {
            val editor = view.findFocus() ?: return
            if (!editor.hasWindowFocus() || !editor.isShown || !editor.isEnabled) return
            accepted = if (editor is EditText) {
                commitToEditor(editor, text)
            } else {
                ComposeHandlerBridge.insertTextIntoFocusedNode(editor, text)
            }
        }
    }
}

internal fun commitToEditor(editor: EditText, text: String): Boolean {
    if (!editor.onCheckIsTextEditor() || editor.keyListener == null) return false
    val connection = editor.onCreateInputConnection(EditorInfo()) ?: return false
    try {
        // Some IMEs mark the preceding word as composing. Preserve it when appending.
        return connection.finishComposingText() && editor.isFocused && editor.hasWindowFocus()
                && connection.commitText(text, 1)
    } finally {
        connection.closeConnection()
    }
}
