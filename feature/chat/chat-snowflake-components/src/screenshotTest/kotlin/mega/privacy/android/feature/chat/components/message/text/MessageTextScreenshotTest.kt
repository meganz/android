package mega.privacy.android.feature.chat.components.message.text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * Screenshot tests for [MessageText]: one test for each chat format, and the text colours of an
 * own message and of a message from another participant.
 *
 * The background is drawn here because the message bubble is a separate component.
 */
class MessageTextScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextPlain() = OtherMessage(message = "Text without format")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextBold() = OtherMessage(message = "Text with *bold* format")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextItalic() = OtherMessage(message = "Text with _italic_ format")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextStrikethrough() = OtherMessage(message = "Text with ~strikethrough~ format")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextQuote() = OtherMessage(message = "Text with `quote` format")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextMultiQuote() =
        OtherMessage(message = "```Text with multi-line\nquote *not bold*```")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextNested() =
        OtherMessage(message = "*Bold with _italic_ and ~`_all formats_`~ inside*")

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextLinks() = OtherMessage(
        message = "Visit www.mega.io, mail help@mega.io or call +64 9 000 0000",
        links = listOf("www.mega.io", "help@mega.io", "+64 9 000 0000"),
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextLinkBeforeFormat() = OtherMessage(
        message = "Visit www.mega.io for *bold* news",
        links = listOf("www.mega.io"),
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextFormatWrapsLink() = OtherMessage(
        message = "*www.mega.io* _italic_ ~strikethrough~ www.mega.nz",
        links = listOf("www.mega.io", "www.mega.nz"),
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextLinkInsideFormat() = OtherMessage(
        message = "*Go to www.mega.io now* _italic_",
        links = listOf("www.mega.io"),
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextEdited() = OtherMessage(
        message = "Text with *bold* format",
        editedIndicator = "(edited)",
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextOwnMessage() {
        AndroidThemeForPreviews {
            MessageTextOnBackground(
                message = ALL_FORMATS,
                links = listOf("www.mega.io"),
                editedIndicator = "(edited)",
                color = TextColor.Inverse,
                background = DSTokens.colors.button.primary,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessageTextOtherMessage() = OtherMessage(
        message = ALL_FORMATS,
        links = listOf("www.mega.io"),
        editedIndicator = "(edited)",
    )

    @Composable
    private fun OtherMessage(
        message: String,
        links: List<String> = emptyList(),
        editedIndicator: String? = null,
    ) {
        AndroidThemeForPreviews {
            MessageTextOnBackground(
                message = message,
                links = links,
                editedIndicator = editedIndicator,
                color = TextColor.Primary,
                background = DSTokens.colors.background.surface2,
            )
        }
    }

    @Composable
    private fun MessageTextOnBackground(
        message: String,
        links: List<String>,
        editedIndicator: String?,
        color: TextColor,
        background: Color,
    ) {
        Box(modifier = Modifier.background(background)) {
            MessageText(
                message = message,
                editedIndicator = editedIndicator,
                links = links,
                interactionEnabled = true,
                onLinkClicked = { it },
                onLongClick = {},
                color = color,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    private companion object {
        const val ALL_FORMATS = "```Multi-line\nquote```\n*Bold* _italic_ ~strikethrough~ `quote` www.mega.io"
    }
}
