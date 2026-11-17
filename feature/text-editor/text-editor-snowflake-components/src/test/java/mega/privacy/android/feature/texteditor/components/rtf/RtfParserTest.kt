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

    private fun RtfBlock.Table.cellTexts(): List<List<String>> = rows.map { row ->
        row.cells.map { cell ->
            cell.blocks.filterIsInstance<RtfBlock.Paragraph>().joinToString("|") { it.text() }
        }
    }

    @Test
    fun `test that feed reads consecutive rows as one table with the column widths`() {
        val blocks = document(
            "Before\\par\\trowd\\cellx1440\\cellx4320\\pard\\intbl a\\cell\\pard\\intbl b\\cell\\row" +
                    "\\trowd\\cellx1440\\cellx4320\\pard\\intbl c\\cell\\pard\\intbl d\\cell\\row\\pard After\\par",
        ).blocks

        assertThat(blocks.map { it::class }).containsExactly(
            RtfBlock.Paragraph::class, RtfBlock.Table::class, RtfBlock.Paragraph::class,
        ).inOrder()
        val table = blocks[1] as RtfBlock.Table
        assertThat(table.cellTexts()).containsExactly(listOf("a", "b"), listOf("c", "d")).inOrder()
        assertThat(table.rows[0].cells.map { it.widthTwips }).containsExactly(1440, 2880).inOrder()
    }

    @Test
    fun `test that feed keeps an empty cell and the paragraphs inside a cell`() {
        val table = document(
            "\\trowd\\cellx1000\\cellx2000\\cellx3000\\intbl one\\par two\\cell\\cell three\\cell\\row",
        ).blocks.single() as RtfBlock.Table

        assertThat(table.cellTexts()).containsExactly(listOf("one|two", "", "three"))
    }

    @Test
    fun `test that feed starts a new table after a paragraph outside the table`() {
        val blocks = document(
            "\\trowd\\cellx1000\\intbl a\\cell\\row\\pard Between\\par\\trowd\\cellx1000\\intbl b\\cell\\row",
        ).blocks

        assertThat(blocks.map { it::class }).containsExactly(
            RtfBlock.Table::class, RtfBlock.Paragraph::class, RtfBlock.Table::class,
        ).inOrder()
    }

    @Test
    fun `test that feed reads a row whose widths follow its cells`() {
        val table = document("\\intbl a\\cell b\\cell\\trowd\\cellx720\\cellx1440\\row")
            .blocks.single() as RtfBlock.Table

        assertThat(table.rows.single().cells.map { it.widthTwips }).containsExactly(720, 720).inOrder()
    }

    @Test
    fun `test that feed puts the text of a table inside a cell into the outer cell`() {
        val table = document(
            "\\trowd\\cellx3000\\intbl outer\\par\\itap2 inner\\nestcell{\\nonesttables\\par}" +
                    "{\\*\\nesttableprops\\trowd\\cellx1000\\nestrow}\\cell\\row",
        ).blocks.single() as RtfBlock.Table

        assertThat(table.cellTexts()).containsExactly(listOf("outer|inner"))
    }

    @Test
    fun `test that finish keeps the cells of a row that the file does not end`() {
        val document = RtfFixtures.document("{\\rtf1\\ansi\\trowd\\cellx1000\\intbl a\\cell b")

        val table = document.blocks.single() as RtfBlock.Table
        assertThat(table.cellTexts()).containsExactly(listOf("a", "b"))
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.Truncated)
    }

    @Test
    fun `test that feed reads a PNG picture with the size the file gives`() {
        val blocks = document(
            "a{\\*\\shppict{\\pict{\\*\\picprop{\\sp{\\sn x}{\\sv 1}}}{\\*\\blipuid abcdef}" +
                    "\\picw10\\pich10\\picwgoal1440\\pichgoal720\\picscalex50\\pngblip 89504e47\n0d0a1\na0a}}" +
                    "{\\nonshppict{\\pict\\wmetafile8 0100}}b\\par",
        ).blocks

        assertThat(blocks.map { it::class }).containsExactly(
            RtfBlock.Paragraph::class, RtfBlock.Image::class, RtfBlock.Paragraph::class,
        ).inOrder()
        val picture = blocks[1] as RtfBlock.Image
        assertThat(picture.data?.bytes?.toList())
            .containsExactly(0x89.toByte(), 0x50.toByte(), 0x4e.toByte(), 0x47.toByte(), 0x0d.toByte(),
                0x0a.toByte(), 0x1a.toByte(), 0x0a.toByte()).inOrder()
        assertThat(picture.widthTwips).isEqualTo(720)
        assertThat(picture.heightTwips).isEqualTo(720)
    }

    @Test
    fun `test that feed records no diagnostic for PNG and JPEG pictures`() {
        val document = document("{\\pict\\pngblip 8950}{\\pict\\jpegblip ffd8}\\par")

        assertThat(document.blocks.filterIsInstance<RtfBlock.Image>().map { it.data != null })
            .containsExactly(true, true)
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed gives a picture without data for a format that cannot be shown`() {
        val document = document("{\\pict\\wmetafile8\\picwgoal1440\\pichgoal1440 0100}\\par")

        val picture = document.blocks.single() as RtfBlock.Image
        assertThat(picture.data).isNull()
        assertThat(picture.widthTwips).isEqualTo(1440)
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.UnsupportedImage("wmf"))
    }

    @Test
    fun `test that feed gives a picture without data when it is larger than the limit`() {
        val document = document("{\\pict\\pngblip " + "00".repeat(5 * 1024 * 1024 + 1) + "}\\par")

        assertThat((document.blocks.single() as RtfBlock.Image).data).isNull()
        assertThat(document.diagnostics).containsExactly(RtfDiagnostic.UnsupportedImage("png"))
    }

    @Test
    fun `test that feed limits the size of a picture to the largest page`() {
        val picture = document("{\\pict\\pngblip\\picwgoal15000\\pichgoal200000\\picscalex10000 8950}\\par")
            .blocks.single() as RtfBlock.Image

        assertThat(picture.widthTwips).isEqualTo(31_680)
        assertThat(picture.heightTwips).isEqualTo(31_680)
    }

    @Test
    fun `test that feed gives a picture the line where it starts`() {
        val picture = RtfParser().apply {
            feed(listOf("{\\rtf1\\ansi a\\par", "{\\pict\\pngblip", "8950", "4e47}\\par}"))
        }.finish().document.blocks[1]

        assertThat(picture.sourceLine).isEqualTo(1)
    }

    @Test
    fun `test that feed does not add a blank paragraph for a paragraph that holds only a picture`() {
        val blocks = document("One\\par{\\pict\\pngblip 8950}\\par Two\\par\\par").blocks

        assertThat(blocks.map { it::class }).containsExactly(
            RtfBlock.Paragraph::class, RtfBlock.Image::class, RtfBlock.Paragraph::class,
            RtfBlock.Paragraph::class,
        ).inOrder()
    }

    @Test
    fun `test that feed puts a picture of a table cell into the cell`() {
        val table = document("\\trowd\\cellx2000\\intbl{\\pict\\pngblip 8950}\\cell\\row")
            .blocks.single() as RtfBlock.Table

        assertThat(table.rows.single().cells.single().blocks.single()).isInstanceOf(RtfBlock.Image::class.java)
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
    fun `test that feed maps the private use form of a symbol in a text font`() {
        val paragraph = document(
            "{\\fonttbl{\\f7\\froman DejaVu Sans;}}" +
                    "{\\listtext\\pard\\plain\\f7 \\u61623\\'3f\\tab}\\pard\\fi-360\\li720 Item\\par",
        ).paragraphs().single()

        assertThat(paragraph.listMarker).isEqualTo("\u2022")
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
    fun `test that feed shows the result of an embedded object`() {
        val document = document("{\\object\\objemb{\\*\\objdata 0105}{\\result x}}a\\par")

        assertThat(document.texts()).containsExactly("xa")
    }

    @Test
    fun `test that feed gives a picture without data for an embedded object without a result`() {
        val document = document("{\\object\\objemb{\\*\\objdata 0105}}a\\par")

        assertThat((document.blocks[0] as RtfBlock.Image).data).isNull()
        assertThat(document.texts()).containsExactly("a")
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed shows the picture of a shape once`() {
        val document = document(
            "{\\shp{\\*\\shpinst\\shpleft0{\\sp{\\sn pib}{\\sv {\\pict\\pngblip 8950}}}}" +
                    "{\\shprslt{\\pict\\pngblip 8950}}}a\\par",
        )

        val pictures = document.blocks.filterIsInstance<RtfBlock.Image>()
        assertThat(pictures.single().data?.bytes?.toList()).containsExactly(0x89.toByte(), 0x50.toByte()).inOrder()
        assertThat(document.texts()).containsExactly("a")
    }

    @Test
    fun `test that feed shows the text of a text box and leaves out a shape without content`() {
        val document = document(
            "{\\shp{\\*\\shpinst{\\sp{\\sn shapeType}{\\sv 1}}}}" +
                    "{\\shp{\\*\\shpinst{\\sp{\\sn shapeType}{\\sv 202}}{\\shptxt Box\\par}}}a\\par",
        )

        assertThat(document.texts()).containsExactly("Box", "a").inOrder()
        assertThat(document.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed records binary data and keeps the text after it`() {
        val document = document("a{\\pict\\bin4 \u0001\u0002\u0003\u0004}b\\par")

        assertThat(document.texts()).containsExactly("a", "b").inOrder()
        assertThat((document.blocks[1] as RtfBlock.Image).data).isNull()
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

    @Test
    fun `test that feed continues a paragraph longer than the limit in a new paragraph`() {
        val text = "word ".repeat(24_000)
        val paragraphs = document("\\qc\\b $text\\par After\\par").paragraphs()

        assertThat(paragraphs.map { it.text().length }).containsExactly(50_000, 50_000, 20_000, 5).inOrder()
        assertThat(paragraphs.take(3).joinToString("") { it.text() }).isEqualTo(text)
        assertThat(paragraphs[2].props.alignment).isEqualTo(RtfAlignment.Center)
        assertThat(paragraphs[2].runs.single().style.bold).isTrue()
    }

    @Test
    fun `test that feed splits a table with more rows than the limit into parts`() {
        val rows = (0 until 120).joinToString("\n") { "\\trowd\\cellx2000\\intbl Row $it\\cell\\row" }
        val tables = document("\n$rows\n\\pard After\\par").blocks.filterIsInstance<RtfBlock.Table>()

        assertThat(tables.map { it.part })
            .containsExactly(RtfTablePart.First, RtfTablePart.Middle, RtfTablePart.Last).inOrder()
        assertThat(tables.map { it.rows.size }).containsExactly(50, 50, 20).inOrder()
        assertThat(tables.map { it.sourceLine }).containsExactly(1, 51, 101).inOrder()
    }

    @Test
    fun `test that feed keeps a table with as many rows as the limit in one block`() {
        val rows = "\\trowd\\cellx2000\\intbl Row\\cell\\row".repeat(50)
        val table = document(rows).blocks.single() as RtfBlock.Table

        assertThat(table.part).isEqualTo(RtfTablePart.Whole)
        assertThat(table.rows).hasSize(50)
    }

    @Test
    fun `test that feed skips no more than the rest of the group for a large fallback length`() {
        val skip = "\\" + "uc2000000000 " + "\\" + "u8364 "
        val document = document("{$skip${"x".repeat(100_000)}}after\\par")

        assertThat(document.texts()).containsExactly("\u20ACafter")
    }

    @Test
    fun `test that feed keeps a paragraph with as many characters as the limit in one paragraph`() {
        val paragraphs = document("${"x".repeat(50_000)}\\par After\\par").paragraphs()

        assertThat(paragraphs.map { it.text().length }).containsExactly(50_000, 5).inOrder()
    }

    @Test
    fun `test that feed does not split a paragraph between the two halves of a surrogate pair`() {
        val pair = "\\" + "u-10179 ?" + "\\" + "u-8704 ?"
        val paragraphs = document("${"x".repeat(49_999)}${pair}tail\\par").paragraphs()

        assertThat(paragraphs.map { it.text().length }).containsExactly(50_001, 4).inOrder()
        assertThat(paragraphs[0].text().takeLast(2)).isEqualTo(String(Character.toChars(0x1F600)))
    }

    @Test
    fun `test that feed puts the row after the limit in a last part`() {
        val rows = "\\trowd\\cellx2000\\intbl Row\\cell\\row".repeat(51)
        val tables = document(rows).blocks.filterIsInstance<RtfBlock.Table>()

        assertThat(tables.map { it.part }).containsExactly(RtfTablePart.First, RtfTablePart.Last).inOrder()
        assertThat(tables.map { it.rows.size }).containsExactly(50, 1).inOrder()
    }

    @Test
    fun `test that tableLayouts gives the parts of one table the width of the widest row`() {
        val wideRows = "\\trowd\\cellx2000\\cellx4000\\cellx6000\\intbl A\\cell B\\cell C\\cell\\row".repeat(50)
        val narrowRow = "\\trowd\\cellx2000\\intbl Total\\cell\\row"
        val whole = "\\pard Text\\par \\trowd\\cellx2000\\intbl Row\\cell\\row"
        val blocks = document("$wideRows$narrowRow$whole").blocks
        val tables = blocks.filterIsInstance<RtfBlock.Table>()

        val layouts = blocks.tableLayouts()

        assertThat(tables.map { it.part })
            .containsExactly(RtfTablePart.First, RtfTablePart.Last, RtfTablePart.Whole).inOrder()
        assertThat(layouts[tables[0]]).isSameInstanceAs(layouts[tables[1]])
        val narrowWidth = document(narrowRow.repeat(51)).blocks.tableLayouts().values.first().width
        assertThat(layouts.getValue(tables[0]).width).isGreaterThan(narrowWidth * 2)
        assertThat(layouts[tables[2]]).isNull()
    }
}
