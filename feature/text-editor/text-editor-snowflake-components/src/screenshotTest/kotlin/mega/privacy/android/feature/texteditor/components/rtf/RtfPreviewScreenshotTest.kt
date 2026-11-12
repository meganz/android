package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.texteditor.components.rememberMarkdownColors

/**
 * Screenshot test for the blocks of the RTF preview: character formatting, sizes, colours,
 * alignment, indents, bulleted and numbered list items, a link and a page break. Black text of
 * the file must take the text colour of the theme in both themes.
 */
class RtfPreviewScreenshotTest {

    private val content = """
        {\rtf1\ansi\ansicpg1252\deff0
        {\fonttbl{\f0\fswiss Calibri;}{\f1\froman Times New Roman;}{\f2\fmodern Courier New;}{\f3\fnil\fcharset2 Symbol;}}
        {\colortbl;\red0\green0\blue0;\red255\green0\blue0;\red0\green112\blue192;\red255\green255\blue0;}
        \pard\plain\qc\sa120\b\f0\fs36\cf1 Quarterly report\par
        \pard\plain\sa160\f0\fs24\cf1 Plain, {\b bold}, {\i italic}, {\ul underlined}, {\strike struck}, {\ul\strike both}, x{\super 2} and H{\sub 2}O.\par
        \pard\plain\qr\sa160\f1\fs24 {\cf2 Red serif text} and {\cf3\fs32 larger blue text}.\par
        \pard\plain\qj\sa160\f0\fs24 Justified text with {\f2 monospace}, a {\highlight4 highlight} and enough words to wrap onto a second line of the screen.\par
        \pard\plain\li720\ri720\sa160\f0\fs20 An indented paragraph in a smaller size, with margins on both sides.\par
        {\listtext\pard\plain\f3 \'b7\tab}\pard\plain\fi-360\li720\f0\fs24 First bullet\par
        {\listtext\pard\plain\f3 \'b7\tab}\pard\plain\fi-360\li720\sa160\f0\fs24 Second bullet, long enough to wrap so that the second line aligns with the first\par
        {\listtext\pard\plain\f0 1.\tab}\pard\plain\fi-360\li720\f0\fs24 First number\par
        {\listtext\pard\plain\f0 2.\tab}\pard\plain\fi-360\li720\sa160\f0\fs24 Second number\par
        \pard\plain\f0\fs24 Visit {\field{\*\fldinst{HYPERLINK "https://mega.io/"}}{\fldrslt{\ul our site}}} today.\par
        \page
        \pard\plain\f0\fs24 After the page break.\par
        }
    """.trimIndent()

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PreviewBlocks() {
        AndroidThemeForPreviews {
            val document = remember {
                RtfParser().apply { feed(content.split("\n")) }.finish().document
            }
            val colors = rememberMarkdownColors()
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                document.blocks.forEach { RtfBlockView(block = it, colors = colors, onLinkClick = {}) }
            }
        }
    }
}
