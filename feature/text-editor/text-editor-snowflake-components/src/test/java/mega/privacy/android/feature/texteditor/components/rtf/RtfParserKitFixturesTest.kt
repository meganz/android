package mega.privacy.android.feature.texteditor.components.rtf

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.texteditor.components.rtf.RtfFixtures.texts
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads the test files of RTF Parser Kit (see `rtf/rtfparserkit/NOTICE.txt`) and compares the
 * text of each paragraph with the event dump that RTF Parser Kit ships for the file. The files
 * cover the code pages, multi-byte hex escapes, Unicode escapes and `\upr` groups.
 */
class RtfParserKitFixturesTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "test10001Encoding", "test10007Encoding", "test437Encoding", "test874Encoding",
            "test950Encoding", "testDefaultEncodingParse", "testEncodingParse", "testGitHubIssue6",
            "testGreekEncoding", "testHex", "testJapaneseJisEncoding", "testJapaneseJisEncodingTwoFonts",
            "testJapaneseUtf8Encoding", "testKoreanEncoding", "testMultiByteHex", "testNecCharacters",
            "testNegativeUnicode", "testSpecialChars", "testStyles", "testTurkishEncoding",
            "testUnicode", "testUpr",
        ],
    )
    fun `test that finish reads the text that RTF Parser Kit reads`(fixture: String) {
        val result = RtfFixtures.parse(RtfFixtures.load("rtfparserkit/$fixture.rtf"))

        assertThat(result.isRtf).isTrue()
        assertThat(result.document.texts()).containsExactlyElementsIn(expectedTexts(fixture)).inOrder()
    }

    /** The paragraphs of the document text in the event dump of [fixture]. */
    private fun expectedTexts(fixture: String): List<String> {
        // One dump holds control characters, which XML does not allow. The filter can remove
        // them because they are in a list table, which is not part of the expected text.
        val xml = RtfFixtures.load("rtfparserkit/$fixture.xml").filter { it >= ' ' || it == '\n' || it == '\t' }
        val dump = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val paragraphs = ArrayList<String>()
        val text = StringBuilder()
        collect(dump.documentElement, text, paragraphs)
        if (text.isNotEmpty()) paragraphs += text.toString()
        return paragraphs
    }

    private fun collect(group: Element, text: StringBuilder, paragraphs: MutableList<String>) {
        val children = group.childNodes
        val elements = (0 until children.length).mapNotNull { children.item(it) as? Element }
        val first = elements.firstOrNull { it.tagName == "command" }
        if (first != null && (first.getAttribute("optional") == "true" || first.getAttribute("name") in HEADER_GROUPS)) {
            return
        }
        for (element in elements) {
            when (element.tagName) {
                "group" -> collect(element, text, paragraphs)
                "chars" -> text.append(element.textContent)
                "command" -> when (element.getAttribute("name")) {
                    "tab" -> text.append('\t')
                    "line" -> text.append('\n')
                    "par" -> {
                        paragraphs += text.toString()
                        text.setLength(0)
                    }
                }
            }
        }
    }

    private companion object {
        /** Groups that are not document text. The dump marks `\*` groups itself. */
        val HEADER_GROUPS = setOf("fonttbl", "colortbl", "stylesheet", "info", "header", "footer")
    }
}
