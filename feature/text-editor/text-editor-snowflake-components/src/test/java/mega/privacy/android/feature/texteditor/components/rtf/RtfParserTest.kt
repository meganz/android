package mega.privacy.android.feature.texteditor.components.rtf

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.texteditor.components.rtf.RtfFixtures.paragraphs
import mega.privacy.android.feature.texteditor.components.rtf.RtfFixtures.text
import mega.privacy.android.feature.texteditor.components.rtf.RtfFixtures.texts
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RtfParserTest {

    private fun document(body: String) = RtfFixtures.document("{\\rtf1\\ansi $body}")

    private fun runs(body: String) = document(body).paragraphs().single().runs

    @Test
    fun `test that finish returns one paragraph for a minimal file`() {
        val result = RtfFixtures.parse("{\\rtf1\\ansi Hello\\par}")

        assertThat(result.isRtf).isTrue()
        assertThat(result.document.texts()).containsExactly("Hello")
        assertThat(result.document.diagnostics).isEmpty()
    }

    @Test
    fun `test that finish emits the text left open at the end as a last paragraph`() {
        assertThat(document("One\\par Two").texts()).containsExactly("One", "Two").inOrder()
    }

    @Test
    fun `test that finish keeps an empty paragraph`() {
        assertThat(document("One\\par\\par Two\\par").texts()).containsExactly("One", "", "Two").inOrder()
    }

    @Test
    fun `test that feed ignores line breaks in the text`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi One\ntwo\r\nthree\\par}")

        assertThat(document.texts()).containsExactly("Onetwothree")
    }

    @Test
    fun `test that feed reads a backslash at the end of a line as a paragraph end`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi\\cocoartf2761\n\\f0\\fs24 One\\\nTwo\\\n\\\nThree}")

        assertThat(document.texts()).containsExactly("One", "Two", "", "Three").inOrder()
    }

    @Test
    fun `test that feed records the line where each block starts`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi\n\nOne\\par\n\\page\nTwo\nmore\\par}")

        assertThat(document.blocks.map { it.sourceLine }).containsExactly(2, 3, 4).inOrder()
        assertThat(document.blocks[1]).isInstanceOf(RtfBlock.PageBreak::class.java)
    }

    @Test
    fun `test that feed gives the same document for every chunk size`() {
        val text = RtfFixtures.load("textedit.rtf")
        val expected = RtfFixtures.parse(text)

        for (chunkSize in 1..12) {
            assertThat(RtfFixtures.parse(text, chunkSize)).isEqualTo(expected)
        }
    }

    @Test
    fun `test that finish reads a file written by TextEdit`() {
        val document = RtfFixtures.document(RtfFixtures.load("textedit.rtf"))
        val paragraphs = document.paragraphs()

        assertThat(document.texts()).containsExactly(
            "Plain bold italic under",
            "Centred caf\u00E9 \u201Cquoted\u201D",
            "First",
            "Second",
            "MEGA \u041F\u0440\u0438\u0432\u0435\u0442 \uD83D\uDE00",
        ).inOrder()
        assertThat(paragraphs.map { it.listMarker }).containsExactly(null, null, "\u2022", "\u2022", null).inOrder()
        assertThat(paragraphs[1].props.alignment).isEqualTo(RtfAlignment.Center)
        assertThat(paragraphs[4].runs.first().style.link).isEqualTo("https://mega.io/")
        assertThat(paragraphs[0].runs.first().style.family).isEqualTo(RtfFontFamily.Serif)
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that finish reads a file written by LibreOffice`() {
        val document = RtfFixtures.document(RtfFixtures.load("libreoffice.rtf"))
        val paragraphs = document.paragraphs()

        assertThat(document.texts()).containsExactly(
            "Plain bold italic under",
            "Centred caf\u00E9 \u201Cquoted\u201D",
            "First",
            "Second",
            "MEGA \u041F\u0440\u0438\u0432\u0435\u0442 \uD83D\uDE00",
        ).inOrder()
        assertThat(paragraphs.map { it.listMarker }).containsExactly(null, null, "\u2022", "\u2022", null).inOrder()
        assertThat(paragraphs[2].props.leftIndentTwips).isEqualTo(707)
        assertThat(paragraphs[4].runs.first().style.link).isEqualTo("https://mega.io/")
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that finish reads the list markers of a file in the shape that Word writes`() {
        val paragraphs = RtfFixtures.document(RtfFixtures.load("word.rtf")).paragraphs()

        assertThat(paragraphs.mapNotNull { it.listMarker }).containsExactly("\u2022", "\u2022", "1.", "2.").inOrder()
        assertThat(paragraphs[3].text()).endsWith("caf\u00E9 and \u20AC.")
    }

    @Test
    fun `test that feed throws after finish`() {
        val parser = RtfParser()
        parser.finish()

        assertThrows<IllegalStateException> { parser.feed(listOf("a")) }
    }

    @Test
    fun `test that feed reads every character property`() {
        val runs = runs(
            "{\\b bold}{\\i italic}{\\ul under}{\\strike struck}{\\super up}{\\sub down}{\\fs48 big}plain\\par",
        )

        assertThat(runs).containsExactly(
            RtfRun("bold", RtfCharProps(bold = true)),
            RtfRun("italic", RtfCharProps(italic = true)),
            RtfRun("under", RtfCharProps(underline = true)),
            RtfRun("struck", RtfCharProps(strikethrough = true)),
            RtfRun("up", RtfCharProps(baseline = RtfBaseline.Super)),
            RtfRun("down", RtfCharProps(baseline = RtfBaseline.Sub)),
            RtfRun("big", RtfCharProps(sizeHalfPoints = 48)),
            RtfRun("plain", RtfCharProps()),
        ).inOrder()
    }

    @Test
    fun `test that feed switches a property off with parameter 0`() {
        val runs = runs("\\b\\i\\ul\\strike all\\b0 a\\i0 b\\ulnone c\\strike0 d\\par")

        assertThat(runs.map { it.text }).containsExactly("all", "a", "b", "c", "d").inOrder()
        assertThat(runs[1].style).isEqualTo(RtfCharProps(italic = true, underline = true, strikethrough = true))
        assertThat(runs.last().style).isEqualTo(RtfCharProps())
    }

    @Test
    fun `test that feed reads the underline styles as underline and not the underline colour`() {
        val runs = runs("{\\uldb double}{\\ulc2 none}\\par")

        assertThat(runs[0].style.underline).isTrue()
        assertThat(runs[1].style.underline).isFalse()
    }

    @Test
    fun `test that feed restores the formatting when a group ends`() {
        val runs = runs("a{\\b b{\\i c}d}e\\par")

        assertThat(runs.map { it.style.bold }).containsExactly(false, true, true, true, false).inOrder()
        assertThat(runs.map { it.style.italic }).containsExactly(false, false, true, false, false).inOrder()
    }

    @Test
    fun `test that feed merges adjacent text with the same formatting into one run`() {
        assertThat(runs("a{b}{\\b0 c}\\par")).containsExactly(RtfRun("abc", RtfCharProps()))
    }

    @Test
    fun `test that feed resets the character properties at plain`() {
        val runs = runs("\\b\\fs40 a\\plain b\\par")

        assertThat(runs[1]).isEqualTo(RtfRun("b", RtfCharProps()))
    }

    @Test
    fun `test that feed does not emit hidden and deleted text`() {
        assertThat(document("a{\\v hidden}b{\\deleted gone}c\\v d\\v0 e\\par").texts()).containsExactly("abce")
    }

    @Test
    fun `test that feed writes caps text in upper case`() {
        assertThat(document("{\\caps shout} quiet\\par").texts()).containsExactly("SHOUT quiet")
    }

    @Test
    fun `test that feed reads line breaks, tabs and special characters`() {
        val text = document("a\\line b\\tab c\\~d\\_e\\-f\\emdash\\endash\\lquote\\rquote\\ldblquote\\rdblquote\\bullet\\{\\}\\\\\\par")
            .texts().single()

        assertThat(text).isEqualTo("a\nb\tc\u00A0d\u2011ef\u2014\u2013\u2018\u2019\u201C\u201D\u2022{}\\")
    }

    @Test
    fun `test that feed resolves colours from the colour table`() {
        val runs = runs(
            "{\\colortbl;\\red255\\green0\\blue0;\\red0\\green0\\blue255;}" +
                    "{\\cf1 red}{\\cf2\\highlight1 blue}{\\cf0 auto}{\\cf9 past}\\par",
        )

        assertThat(runs[0].style.color).isEqualTo(0xFFFF0000.toInt())
        assertThat(runs[1].style.color).isEqualTo(0xFF0000FF.toInt())
        assertThat(runs[1].style.highlight).isEqualTo(0xFFFF0000.toInt())
        assertThat(runs[2].style.color).isNull()
        assertThat(runs[2].text).isEqualTo("autopast")
    }

    @Test
    fun `test that feed reads the font family from the font table`() {
        val runs = runs(
            "\\deff0{\\fonttbl{\\f0\\fswiss\\fcharset0 Helvetica;}{\\f1\\froman Times New Roman{\\*\\falt Times};}" +
                    "{\\f2\\fmodern Courier New;}{\\f3\\fnil Menlo-Regular;}{\\f4\\fnil Georgia;}}" +
                    "a{\\f1 b}{\\f2 c}{\\f3 d}{\\f4 e}{\\f9 f}\\par",
        )

        assertThat(runs.map { it.text to it.style.family }).containsExactly(
            "a" to RtfFontFamily.Sans,
            "b" to RtfFontFamily.Serif,
            "cd" to RtfFontFamily.Mono,
            "e" to RtfFontFamily.Serif,
            "f" to RtfFontFamily.Sans,
        ).inOrder()
    }

    @Test
    fun `test that feed uses the default font for text without a font`() {
        val runs = runs("\\deff1{\\fonttbl{\\f0\\fswiss Arial;}{\\f1\\froman Times;}}a{\\f0 b}\\plain c\\par")

        assertThat(runs.map { it.style.family })
            .containsExactly(RtfFontFamily.Serif, RtfFontFamily.Sans, RtfFontFamily.Serif).inOrder()
    }

    @Test
    fun `test that feed reads a font table without names and without groups`() {
        val runs = runs("{\\fonttbl\\f0\\froman;\\f1\\fmodern;}{\\f0 a}{\\f1 b}\\par")

        assertThat(runs.map { it.style.family }).containsExactly(RtfFontFamily.Serif, RtfFontFamily.Mono).inOrder()
    }

    @Test
    fun `test that feed reads the paragraph properties`() {
        val paragraphs = document(
            "\\pard\\qc\\li720\\ri360\\fi-360\\sb120\\sa240 a\\par\\pard\\qr\\rtlpar b\\par\\pard\\qj c\\par\\pard d\\par",
        ).paragraphs()

        assertThat(paragraphs.map { it.props }).containsExactly(
            RtfParagraphProps(
                alignment = RtfAlignment.Center,
                leftIndentTwips = 720,
                rightIndentTwips = 360,
                firstLineTwips = -360,
                spaceBeforeTwips = 120,
                spaceAfterTwips = 240,
            ),
            RtfParagraphProps(alignment = RtfAlignment.Right, rightToLeft = true),
            RtfParagraphProps(alignment = RtfAlignment.Justify),
            RtfParagraphProps(),
        ).inOrder()
    }

    @Test
    fun `test that feed gives a paragraph the properties in force at its end`() {
        val paragraphs = document("{\\qc a}\\par\\qr b\\par").paragraphs()

        assertThat(paragraphs.map { it.props.alignment })
            .containsExactly(RtfAlignment.Left, RtfAlignment.Right).inOrder()
    }

    @Test
    fun `test that feed emits a page break between paragraphs`() {
        val blocks = document("One\\par\\page Two\\par").blocks

        assertThat(blocks.map { it::class }).containsExactly(
            RtfBlock.Paragraph::class, RtfBlock.PageBreak::class, RtfBlock.Paragraph::class,
        ).inOrder()
    }

    @Test
    fun `test that feed shows the text of table cells as paragraphs`() {
        val document = document("\\trowd\\cellx1000\\cellx2000\\intbl a\\cell b\\cell\\row\\pard c\\par")

        assertThat(document.texts()).containsExactly("a", "b", "c").inOrder()
    }

    @Test
    fun `test that feed reads the marker of a Word list item`() {
        val paragraph = document(
            "{\\fonttbl{\\f0\\fswiss Arial;}{\\f3\\fnil\\fcharset2 Symbol;}}" +
                    "{\\listtext\\pard\\plain\\f3 \\'b7\\tab}\\pard\\fi-360\\li720\\ls1\\ilvl1 Item\\par After\\par",
        ).paragraphs()

        assertThat(paragraph[0].listMarker).isEqualTo("\u2022")
        assertThat(paragraph[0].text()).isEqualTo("Item")
        assertThat(paragraph[0].props.listLevel).isEqualTo(1)
        assertThat(paragraph[0].props.leftIndentTwips).isEqualTo(720)
        assertThat(paragraph[1].listMarker).isNull()
    }

    @Test
    fun `test that feed maps a Wingdings marker and the private use form of a symbol`() {
        val paragraphs = document(
            "{\\fonttbl{\\f0\\fswiss Arial;}{\\f2\\fnil\\fcharset2 Wingdings;}{\\f3\\froman\\fcharset2 Symbol;}}" +
                    "{\\listtext\\f2\\'a7\\tab}One\\par{\\listtext\\f3\\u-3913\\'b7\\tab}Two\\par",
        ).paragraphs()

        assertThat(paragraphs.map { it.listMarker }).containsExactly("\u25AA", "\u2022").inOrder()
    }

    @Test
    fun `test that feed takes the first marker when a paragraph has two`() {
        val paragraph = document("{\\listtext 1.\\tab}{\\pntext 9.\\tab}Item\\par").paragraphs().single()

        assertThat(paragraph.listMarker).isEqualTo("1.")
    }

    @Test
    fun `test that feed reads a hyperlink field`() {
        val runs = runs(
            "See {\\field{\\*\\fldinst{HYPERLINK \"https://mega.io/\"}}{\\fldrslt{\\ul\\cf1 the site}}} now\\par",
        )

        assertThat(runs.map { it.text }).containsExactly("See ", "the site", " now").inOrder()
        assertThat(runs.map { it.style.link }).containsExactly(null, "https://mega.io/", null).inOrder()
    }

    @Test
    fun `test that feed keeps the link when the field result resets the formatting`() {
        val runs = runs("{\\field{\\*\\fldinst HYPERLINK mailto:a@b.c}{\\fldrslt\\plain mail}}\\par")

        assertThat(runs.single()).isEqualTo(RtfRun("mail", RtfCharProps(link = "mailto:a@b.c")))
    }

    @Test
    fun `test that feed shows the result of a field that is not a hyperlink without a link`() {
        val runs = runs(
            "{\\field{\\*\\fldinst PAGE}{\\fldrslt 3}}{\\field{\\*\\fldinst HYPERLINK \\\\l \"top\"}{\\fldrslt Top}}\\par",
        )

        assertThat(runs.single()).isEqualTo(RtfRun("3Top", RtfCharProps()))
    }

    @Test
    fun `test that feed skips destinations that are not document text`() {
        val document = document(
            "{\\stylesheet{\\s0 Normal;}}{\\info{\\title T}{\\author A}}{\\header H\\par}{\\footer F\\par}" +
                    "{\\*\\generator G;}{\\*\\unknown{nested} x}{\\*\\bkmkstart b}Body{\\*\\bkmkend b}{\\footnote note}\\par",
        )

        assertThat(document.texts()).containsExactly("Body")
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed ignores an unknown control word that is not marked ignorable`() {
        assertThat(document("{\\unknownword12 kept}\\par").texts()).containsExactly("kept")
    }

    @Test
    fun `test that feed records one diagnostic for the picture pair that Word writes`() {
        val document = document(
            "a{\\*\\shppict{\\pict{\\*\\picprop{\\sp{\\sn x}{\\sv 1}}}\\picw10\\pich10\\pngblip 89504e47}}" +
                    "{\\nonshppict{\\pict\\wmetafile8 0100}}b\\par",
        )

        assertThat(document.texts()).containsExactly("ab")
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.UnsupportedImage("png"))
    }

    @Test
    fun `test that feed records skipped objects and shapes once`() {
        val document = document("{\\object\\objemb{\\*\\objdata 0105}{\\result x}}{\\shp{\\*\\shpinst y}}a\\par")

        assertThat(document.texts()).containsExactly("a")
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.SkippedObject)
    }

    @Test
    fun `test that feed records binary data and keeps the text after it`() {
        val document = document("a{\\pict\\bin4 \u0001\u0002\u0003\u0004}b\\par")

        assertThat(document.texts()).containsExactly("ab")
        assertThat(document.diagnostics)
            .containsExactly(RtfDiagnostic.BinaryData, RtfDiagnostic.UnsupportedImage("unknown"))
    }

    @Test
    fun `test that feed decodes hex escapes with the document code page`() {
        assertThat(RtfFixtures.document("{\\rtf1\\ansi\\ansicpg1252 caf\\'e9\\par}").texts()).containsExactly("caf\u00E9")
        assertThat(RtfFixtures.document("{\\rtf1\\ansi\\ansicpg1251 \\'cf\\'f0\\'e8\\par}").texts())
            .containsExactly("\u041F\u0440\u0438")
        assertThat(RtfFixtures.document("{\\rtf1\\mac caf\\'8e\\par}").texts()).containsExactly("caf\u00E9")
    }

    @Test
    fun `test that feed keeps the code page when the declared one is unknown`() {
        assertThat(RtfFixtures.document("{\\rtf1\\ansi\\ansicpg99999 caf\\'e9\\par}").texts()).containsExactly("caf\u00E9")
    }

    @Test
    fun `test that feed decodes hex escapes with the charset of the font`() {
        val document = document(
            "\\ansicpg1252\\deff0{\\fonttbl{\\f0\\fswiss\\fcharset0 Arial;}{\\f1\\fnil\\fcharset204 Arial;}" +
                    "{\\f2\\fnil\\fcharset128 MS Mincho;}}\\'e9{\\f1\\'cf}\\f2\\'82\\'a0\\f0\\'e9\\par",
        )

        assertThat(document.texts()).containsExactly("\u00E9\u041F\u3042\u00E9")
    }

    @Test
    fun `test that feed decodes a two byte character whose trail byte is a plain character`() {
        val document = document("{\\fonttbl{\\f0\\fnil\\fcharset128 MS Gothic;}}\\f0\\'83A\\'83\\'7dB\\par")

        assertThat(document.texts()).containsExactly("\u30A2\u30DEB")
    }

    @Test
    fun `test that feed replaces a lone lead byte and does not fail`() {
        val document = document("{\\fonttbl{\\f0\\fnil\\fcharset128 MS Gothic;}}\\f0\\'83{\\b x}\\par")

        assertThat(document.texts()).containsExactly("\uFFFDx")
    }

    @Test
    fun `test that feed reads a Unicode escape and drops its fallback`() {
        assertThat(document("\\u1055?\\u1088\\'f0{\\uc0\\u8217 s}\\par").texts()).containsExactly("\u041F\u0440\u2019s")
    }

    @Test
    fun `test that feed reads a negative Unicode escape and a surrogate pair`() {
        assertThat(document("\\u-10179?\\u-8704?\\par").texts()).containsExactly("\uD83D\uDE00")
    }

    @Test
    fun `test that feed drops as many fallback characters as the group declares`() {
        assertThat(document("\\uc2\\u1055??a{\\uc0\\u1088 b}\\u1080??c\\par").texts())
            .containsExactly("\u041Fa\u0440b\u0438c")
    }

    @Test
    fun `test that feed does not drop text of the next group as a fallback`() {
        assertThat(document("{\\uc3\\u1055}abc{def}\\par").texts()).containsExactly("\u041Fabcdef")
    }

    @Test
    fun `test that feed takes the Unicode branch of a two way group`() {
        assertThat(document("a{\\upr{ansi}{\\*\\ud{unicode}}}b\\par").texts()).containsExactly("aunicodeb")
    }

    @Test
    fun `test that finish reports text without a header as not RTF`() {
        val result = RtfFixtures.parse("Hello {world}\nmore")

        assertThat(result.isRtf).isFalse()
        assertThat(result.document.blocks).isEmpty()
        assertThat(result.document.diagnostics).containsExactly(RtfDiagnostic.NotRtf)
    }

    @Test
    fun `test that finish reports an empty file and a group without the header word as not RTF`() {
        assertThat(RtfFixtures.parse("").isRtf).isFalse()
        assertThat(RtfFixtures.parse("{\\ansi Hello}").isRtf).isFalse()
        assertThat(RtfFixtures.parse("{{\\rtf1 Hello}}").isRtf).isFalse()
    }

    @Test
    fun `test that isNotRtf is known after the first chunk`() {
        val parser = RtfParser()
        parser.feed(listOf("", "plain text"))

        assertThat(parser.isNotRtf).isTrue()
    }

    @Test
    fun `test that feed accepts a byte order mark and blank lines before the header`() {
        assertThat(RtfFixtures.document("\uFEFF\n  {\\rtf1 Hello\\par}").texts()).containsExactly("Hello")
    }

    @Test
    fun `test that finish reports a file that ends inside a group as truncated`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi One\\par{\\b Tw")

        assertThat(document.texts()).containsExactly("One", "Tw").inOrder()
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.Truncated)
    }

    @Test
    fun `test that feed ignores everything after the group of the document`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi One\\par}}} trailing {\\b text}\u0000")

        assertThat(document.texts()).containsExactly("One")
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed reads malformed control words without failing`() {
        val word = "x".repeat(40)
        val document = document("a\\$word b\\li123456789012345 c\\'zd\\cf99999 e\\f-5 f\\par")

        assertThat(document.texts()).containsExactly("abczdef")
    }

    @Test
    fun `test that feed reads groups nested deeper than the kept depth`() {
        val depth = 5000
        val document = document("{".repeat(depth) + "deep" + "}".repeat(depth) + " after\\par")

        assertThat(document.texts()).containsExactly("deep after")
    }
}
