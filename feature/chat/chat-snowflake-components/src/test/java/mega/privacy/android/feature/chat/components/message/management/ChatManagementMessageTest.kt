package mega.privacy.android.feature.chat.components.message.management

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ChatManagementMessageTest {

    private val argumentStyle = SpanStyle(fontWeight = FontWeight.Bold)

    @Test
    fun `test that buildManagementMessageText places the arguments by their explicit position`() {
        val text = buildManagementMessageText(
            template = "%2\$s added %1\$s to this group chat",
            arguments = listOf("Bob", "Ann"),
            argumentStyle = argumentStyle,
        )

        assertThat(text.text).isEqualTo("Ann added Bob to this group chat")
    }

    @Test
    fun `test that buildManagementMessageText applies the argument style to each argument only`() {
        val text = buildManagementMessageText(
            template = "%2\$s added %1\$s to this group chat",
            arguments = listOf("Bob", "Ann"),
            argumentStyle = argumentStyle,
        )

        val styled = text.spanStyles.map {
            assertThat(it.item).isEqualTo(argumentStyle)
            text.text.substring(it.start, it.end)
        }
        assertThat(styled).containsExactly("Ann", "Bob").inOrder()
    }

    @Test
    fun `test that buildManagementMessageText places the arguments in order when the placeholders have no position`() {
        val text = buildManagementMessageText(
            template = "%s and %s",
            arguments = listOf("Ann", "Bob"),
            argumentStyle = argumentStyle,
        )

        assertThat(text.text).isEqualTo("Ann and Bob")
    }

    @Test
    fun `test that buildManagementMessageText keeps format characters in the arguments as text`() {
        val text = buildManagementMessageText(
            template = "%1\$s changed the group chat name to “%2\$s”",
            arguments = listOf("Ann", "100%1\$s [A]"),
            argumentStyle = argumentStyle,
        )

        assertThat(text.text).isEqualTo("Ann changed the group chat name to “100%1\$s [A]”")
    }

    @Test
    fun `test that buildManagementMessageText replaces a double percent with a percent sign`() {
        val text = buildManagementMessageText(
            template = "%1\$s is 100%% sure",
            arguments = listOf("Ann"),
            argumentStyle = argumentStyle,
        )

        assertThat(text.text).isEqualTo("Ann is 100% sure")
    }

    @Test
    fun `test that buildManagementMessageText keeps a placeholder when it has no argument`() {
        val text = buildManagementMessageText(
            template = "%1\$s removed %2\$s",
            arguments = listOf("Ann"),
            argumentStyle = argumentStyle,
        )

        assertThat(text.text).isEqualTo("Ann removed %2\$s")
    }
}
