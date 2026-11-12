package mega.privacy.android.feature.texteditor.components.rtf

import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Compares the parser with LibreOffice, which reads RTF with the rules of Word.
 *
 * Each fixture has the HTML that LibreOffice made from it under `rtf/oracle`. To add or
 * refresh one, run on a machine with LibreOffice:
 * `soffice --headless --convert-to "html:HTML (StarWriter)" --outdir oracle <fixture>.rtf`
 *
 * The comparison covers, for every character that is not whitespace: bold, italic, underline,
 * strikethrough, superscript and subscript, size, colour and link; and for every paragraph:
 * alignment and whether it is a list item. HTML does not keep the whitespace and the list
 * marker text, so the tests in [RtfParserTest] cover those.
 */
class RtfOracleTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["textedit", "libreoffice", "word"])
    fun `test that finish reads the formatting that LibreOffice reads`(fixture: String) {
        val expected = OracleHtml.parse(RtfFixtures.load("oracle/$fixture.html"))
        val actual = OracleHtml.describe(RtfFixtures.parse(RtfFixtures.load("$fixture.rtf")).document)

        assertWithMessage("paragraph count of $fixture").that(actual.size).isEqualTo(expected.size)
        expected.forEachIndexed { index, paragraph ->
            assertWithMessage("paragraph $index of $fixture").that(actual[index]).isEqualTo(paragraph)
        }
    }
}

/** The formatting of a document, in a form that both the parser model and the oracle HTML give. */
internal object OracleHtml {

    data class Style(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strikethrough: Boolean = false,
        val baseline: RtfBaseline = RtfBaseline.Normal,
        val sizeHalfPoints: Int = RtfCharProps.DEFAULT_SIZE_HALF_POINTS,
        val rgb: Int = 0,
        val link: String? = null,
    )

    data class Paragraph(
        val text: String,
        val styles: List<Style>,
        val alignment: RtfAlignment,
        val isListItem: Boolean,
    )

    fun describe(document: RtfDocument): List<Paragraph> =
        document.blocks.flatMap { it.paragraphs() }.map { paragraph ->
            val text = StringBuilder()
            val styles = ArrayList<Style>()
            for (run in paragraph.runs) {
                val style = with(run.style) {
                    Style(
                        bold, italic, underline, strikethrough, baseline, sizeHalfPoints,
                        rgb = (color ?: 0) and 0xFFFFFF, link = link,
                    )
                }
                run.text.filterNot(::isSpace).forEach {
                    text.append(it)
                    styles += style
                }
            }
            Paragraph(text.toString(), styles, paragraph.props.alignment, paragraph.listMarker != null)
        }

    /** The paragraphs of a block in the order of the HTML: a table gives those of its cells. */
    private fun RtfBlock.paragraphs(): List<RtfBlock.Paragraph> = when (this) {
        is RtfBlock.Paragraph -> listOf(this)
        is RtfBlock.Table -> rows.flatMap { row -> row.cells.flatMap { cell -> cell.blocks.flatMap { it.paragraphs() } } }
        else -> emptyList()
    }

    fun parse(html: String): List<Paragraph> {
        val paragraphs = ArrayList<Paragraph>()
        val stack = arrayListOf(Style())
        var listDepth = 0
        var alignment = RtfAlignment.Left
        var text: StringBuilder? = null
        val styles = ArrayList<Style>()
        var position = html.indexOf("<body")
        for (tag in TAG.findAll(html, position)) {
            val between = html.substring(position, tag.range.first)
            position = tag.range.last + 1
            text?.let { paragraphText ->
                unescape(between).filterNot(::isSpace).forEach {
                    paragraphText.append(it)
                    styles += stack.last()
                }
            }
            val isClosing = tag.groupValues[1].isNotEmpty()
            val name = tag.groupValues[2].lowercase()
            val attributes = ATTRIBUTE.findAll(tag.groupValues[3]).associate { it.groupValues[1] to it.groupValues[2] }
            when {
                name == "ul" || name == "ol" -> listDepth += if (isClosing) -1 else 1
                name == "p" && !isClosing -> {
                    alignment = alignmentOf(attributes["align"])
                    text = StringBuilder()
                    styles.clear()
                }

                name == "p" -> {
                    paragraphs += Paragraph(text.toString(), styles.toList(), alignment, listDepth > 0)
                    text = null
                }

                name in INLINE_TAGS && isClosing -> stack.removeAt(stack.lastIndex)
                name in INLINE_TAGS -> stack += styleOf(stack.last(), name, attributes)
            }
        }
        return paragraphs
    }

    private fun styleOf(parent: Style, name: String, attributes: Map<String, String>): Style {
        var style = when (name) {
            "b" -> parent.copy(bold = true)
            "i" -> parent.copy(italic = true)
            "u" -> parent.copy(underline = true)
            "strike" -> parent.copy(strikethrough = true)
            "sup" -> parent.copy(baseline = RtfBaseline.Super)
            "sub" -> parent.copy(baseline = RtfBaseline.Sub)
            "a" -> parent.copy(link = attributes["href"])
            else -> parent
        }
        attributes["color"]?.let { style = style.copy(rgb = it.removePrefix("#").toInt(16)) }
        for (declaration in attributes["style"].orEmpty().split(';')) {
            val value = declaration.substringAfter(':', "").trim()
            when (declaration.substringBefore(':').trim()) {
                "font-weight" -> style = style.copy(bold = value == "bold")
                "font-style" -> style = style.copy(italic = value == "italic")
                "text-decoration" -> style = style.copy(
                    underline = "underline" in value,
                    strikethrough = "line-through" in value,
                )

                "font-size" -> style = style.copy(
                    sizeHalfPoints = Math.round(value.removeSuffix("pt").toFloat() * 2),
                )
            }
        }
        return style
    }

    private fun alignmentOf(value: String?) = when (value) {
        "center" -> RtfAlignment.Center
        "right" -> RtfAlignment.Right
        "justify" -> RtfAlignment.Justify
        else -> RtfAlignment.Left
    }

    private fun isSpace(char: Char) = char.isWhitespace() || char.code == 0xA0

    private fun unescape(text: String) = text
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")

    private val TAG = Regex("<(/?)([a-zA-Z0-9]+)([^>]*)>")
    private val ATTRIBUTE = Regex("([a-zA-Z-]+)=\"([^\"]*)\"")
    private val INLINE_TAGS = setOf("b", "i", "u", "strike", "sup", "sub", "a", "font", "span")
}
