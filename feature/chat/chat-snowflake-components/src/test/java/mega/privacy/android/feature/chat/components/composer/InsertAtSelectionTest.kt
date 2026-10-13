package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class InsertAtSelectionTest {

    @Test
    fun `test that insertAtSelection inserts the text at the cursor when the selection is collapsed`() {
        val underTest = TextFieldState("hello world", TextRange(5))

        underTest.insertAtSelection("!")

        assertThat(underTest.text.toString()).isEqualTo("hello! world")
        assertThat(underTest.selection).isEqualTo(TextRange(6))
    }

    @Test
    fun `test that insertAtSelection replaces the selection when the selection is forward`() {
        val underTest = TextFieldState("hello world", TextRange(6, 11))

        underTest.insertAtSelection("there")

        assertThat(underTest.text.toString()).isEqualTo("hello there")
        assertThat(underTest.selection).isEqualTo(TextRange(11))
    }

    @Test
    fun `test that insertAtSelection replaces the selection when the selection is reversed`() {
        val underTest = TextFieldState("hello world", TextRange(11, 6))

        underTest.insertAtSelection("there")

        assertThat(underTest.text.toString()).isEqualTo("hello there")
        assertThat(underTest.selection).isEqualTo(TextRange(11))
    }

    @Test
    fun `test that insertAtSelection appends the text when the cursor is at the end`() {
        val underTest = TextFieldState("hello", TextRange(5))

        underTest.insertAtSelection("!")

        assertThat(underTest.text.toString()).isEqualTo("hello!")
        assertThat(underTest.selection).isEqualTo(TextRange(6))
    }

    @Test
    fun `test that insertAtSelection inserts the text when the field is empty`() {
        val underTest = TextFieldState()

        underTest.insertAtSelection("hi")

        assertThat(underTest.text.toString()).isEqualTo("hi")
        assertThat(underTest.selection).isEqualTo(TextRange(2))
    }
}
