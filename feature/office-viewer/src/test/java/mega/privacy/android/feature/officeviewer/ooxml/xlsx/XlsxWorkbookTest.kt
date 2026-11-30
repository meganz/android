package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlException
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.ACCENT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.DK1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.LT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.SHEET_NS
import mega.privacy.android.feature.officeviewer.ooxml.model.LinkTarget
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.assertThrows
import java.util.Locale
import kotlin.math.abs

internal class XlsxWorkbookTest {

    @Test
    fun `test that sheets lists the sheets in order without the hidden ones`() {
        val sheets = listOf(Sheet("First"), Sheet("Secret", state = "hidden"), Sheet("Second"), Sheet("Deep", state = "veryHidden"))

        workbook(sheets).use { wb ->
            assertThat(wb.sheets.map { it.name }).containsExactly("First", "Second").inOrder()
            assertThat(wb.sheets.map { it.part }).containsExactly("/xl/worksheets/sheet1.xml", "/xl/worksheets/sheet3.xml").inOrder()
        }
    }

    @Test
    fun `test that sheets marks a chart sheet and gives no part for a sheet outside the file`() {
        val setup: OoxmlFixture.() -> Unit = {
            linked(WORKBOOK, "chartsheet", "/xl/chartsheets/sheet1.xml", "<chartsheet $SHEET_NS/>", id = "rChart")
            rel(WORKBOOK, "worksheet", "https://example.com/sheet.xml", external = true, id = "rOutside")
        }
        val extra = """<sheet name="Chart" sheetId="8" r:id="rChart"/><sheet name="Outside" sheetId="9" r:id="rOutside"/><sheet name="Lost" sheetId="10"/>"""

        workbook(listOf(Sheet("A")), sheetsExtra = extra, setup = setup).use { wb ->
            assertThat(wb.sheets.drop(1)).containsExactly(
                SheetInfo("Chart", "/xl/chartsheets/sheet1.xml", isChart = true),
                SheetInfo("Outside", null, isChart = false),
                SheetInfo("Lost", null, isChart = false),
            ).inOrder()
        }
    }

    @Test
    fun `test that activeSheet is the active tab`() {
        workbook(listOf(Sheet("A"), Sheet("B"), Sheet("C")), workbookExtra = """<bookViews><workbookView activeTab="2"/></bookViews>""").use { wb ->
            assertThat(wb.sheets[wb.activeSheet].name).isEqualTo("C")
        }
    }

    @Test
    fun `test that activeSheet counts the hidden sheets in the active tab`() {
        val sheets = listOf(Sheet("Secret", state = "hidden"), Sheet("B"), Sheet("C"))

        workbook(sheets, workbookExtra = """<bookViews><workbookView activeTab="1"/></bookViews>""").use { wb ->
            assertThat(wb.sheets[wb.activeSheet].name).isEqualTo("B")
        }
    }

    @Test
    fun `test that activeSheet is the first visible sheet when the active tab is hidden`() {
        workbook(listOf(Sheet("A"), Sheet("Secret", state = "hidden")), workbookExtra = """<bookViews><workbookView activeTab="1"/></bookViews>""").use { wb ->
            assertThat(wb.sheets[wb.activeSheet].name).isEqualTo("A")
        }
    }

    @Test
    fun `test that activeSheet is the nearest sheet when the active tab is out of range`() {
        workbook(listOf(Sheet("A"), Sheet("B")), workbookExtra = """<bookViews><workbookView activeTab="99"/></bookViews>""").use { wb ->
            assertThat(wb.sheets[wb.activeSheet].name).isEqualTo("B")
        }
        workbook(listOf(Sheet("A"), Sheet("B")), workbookExtra = """<bookViews><workbookView activeTab="-5"/></bookViews>""").use { wb ->
            assertThat(wb.sheets[wb.activeSheet].name).isEqualTo("A")
        }
    }

    @Test
    fun `test that sharedStrings reads the shared strings part of the workbook`() {
        val strings = listOf("<si><t>one</t></si>", """<si><r><t xml:space="preserve">two </t></r><r><t>runs</t></r></si>""")

        workbook(listOf(Sheet("A")), sharedStrings = strings).use { wb ->
            assertThat(wb.sharedStrings).containsExactly("one", "two runs").inOrder()
            assertThat(wb.sharedStringsComplete).isTrue()
            assertThat(wb.sharedStringsBytes).isGreaterThan(0L)
        }
    }

    @Test
    fun `test that sharedStrings is empty for a workbook without shared strings`() {
        workbook(listOf(Sheet("A"))).use { wb ->
            assertThat(wb.sharedStrings).isEmpty()
            assertThat(wb.sharedStringsComplete).isTrue()
        }
    }

    @Test
    fun `test that date1904 is true only when the workbook says so`() {
        workbook(listOf(Sheet("A")), workbookExtra = """<workbookPr date1904="true"/>""").use { wb -> assertThat(wb.date1904).isTrue() }
        workbook(listOf(Sheet("A")), workbookExtra = """<workbookPr date1904="0"/>""").use { wb -> assertThat(wb.date1904).isFalse() }
        workbook(listOf(Sheet("A"))).use { wb -> assertThat(wb.date1904).isFalse() }
    }

    @Test
    fun `test that display formats a number with the number format of its style`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="4"/><xf numFmtId="164"/>""", numFmts = """<numFmt numFmtId="164" formatCode="0.0%;[Red]-0.0%"/>""")
        val rows = row(1, c("A1", 1234.5, style = 1) + c("B1", -0.256, style = 2) + """<c r="C1" t="inlineStr" s="1"><is><t>text</t></is></c>""")

        workbook(listOf(Sheet("A", rows = rows)), styles = styles).use { wb ->
            val cells = checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells
            val formatter = wb.newFormatter(Locale.US)
            assertThat(cells.map { wb.display(it, formatter).text }).containsExactly("1,234.50", "-25.6%", "text").inOrder()
            assertThat(wb.display(cells[1], formatter).color).isEqualTo(0xFFFF0000.toInt())
        }
    }

    @Test
    fun `test that display uses the first style for a style index that is not in the file`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1.5, style = 99))))).use { wb ->
            val cell = checkNotNull(wb.readSheet(0)?.rows?.get(0)?.cell(0))
            assertThat(wb.display(cell, wb.newFormatter(Locale.US)).text).isEqualTo("1.5")
        }
    }

    @Test
    fun `test that display counts dates from 1904 when the workbook says so`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="164"/>""", numFmts = """<numFmt numFmtId="164" formatCode="yyyy-mm-dd"/>""")

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)))), styles = styles, workbookExtra = """<workbookPr date1904="1"/>""").use { wb ->
            val cell = checkNotNull(wb.readSheet(0)?.rows?.get(0)?.cell(0))
            assertThat(wb.display(cell, wb.newFormatter(Locale.US)).text).isEqualTo("1904-01-02")
        }
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)))), styles = styles).use { wb ->
            val cell = checkNotNull(wb.readSheet(0)?.rows?.get(0)?.cell(0))
            assertThat(wb.display(cell, wb.newFormatter(Locale.US)).text).isEqualTo("1900-01-01")
        }
    }

    @Test
    fun `test that theme is read with the name of its part`() {
        workbook(listOf(Sheet("A"))).use { wb ->
            assertThat(wb.theme.part).isEqualTo("/xl/theme/theme1.xml")
            assertThat(wb.theme.minorFont).isEqualTo("Minor Face")
        }
    }

    @Test
    fun `test that open fails with a typed error for a file whose main part is not a workbook`() {
        val fixture = OoxmlFixture("/word/document.xml").part("/word/document.xml", "<w:document ${OoxmlFixture.NS}/>")

        assertThrows<OoxmlException.NotAPackage> { XlsxWorkbook.open(fixture.file()) }
    }

    @Test
    fun `test that open fails with a typed error for a workbook without a visible sheet`() {
        assertThrows<OoxmlException.Malformed> { workbook(listOf(Sheet("Secret", state = "hidden"))) }
    }

    @Test
    fun `test that open reads the workbook in the default style when the styles part is damaged`() {
        workbook(listOf(Sheet("A")), styles = "<styleSheet").use { wb ->
            assertThat(wb.styles).hasSize(1)
            assertThat(wb.styles[0].font.name).isEqualTo("Minor Face")
        }
    }

    @Test
    fun `test that sharedStrings keeps the strings before damage and is not complete for a damaged part`() {
        workbook(listOf(Sheet("A")), sharedStrings = listOf("<si><t>one</t></si>", "<si><t>bro")).use { wb ->
            assertThat(wb.sharedStrings).containsExactly("one")
            assertThat(wb.sharedStringsComplete).isFalse()
        }
    }

    @Test
    fun `test that open fails with a typed error for a workbook part that is not XML`() {
        val fixture = OoxmlFixture(WORKBOOK).part(WORKBOOK, "<workbook")

        assertThrows<OoxmlException.Malformed> { XlsxWorkbook.open(fixture.file()) }
    }

    @Test
    fun `test that styles reads the font, fill, borders and alignment of a style`() {
        val styles = stylesXml(
            fonts = """<font><sz val="11"/><name val="Calibri"/></font><font><b/><i/><u/><strike/><sz val="14"/><color rgb="FFFF0000"/><name val="Arial"/></font>""",
            fills = """<fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""" +
                """<fill><patternFill patternType="solid"><fgColor rgb="FFFFFF00"/><bgColor indexed="64"/></patternFill></fill>""",
            borders = """<border><left/><right/><top/><bottom/></border><border><left style="thin"><color rgb="FF00FF00"/></left>""" +
                """<right style="medium"><color auto="1"/></right><top style="none"/><bottom style="double"><color indexed="10"/></bottom></border>""",
            cellXfs = """<xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>""" +
                """<xf numFmtId="164" fontId="1" fillId="2" borderId="1"><alignment horizontal="center" vertical="top" wrapText="1" indent="2" textRotation="135"/></xf>""",
            numFmts = """<numFmt numFmtId="164" formatCode="0.0%"/>""",
        )

        workbook(listOf(Sheet("A")), styles = styles).use { wb ->
            assertThat(wb.styles[1]).isEqualTo(
                XStyle(
                    font = XFont("Arial", 14f, bold = true, italic = true, underline = true, strike = true, color = 0xFFFF0000.toInt()),
                    fill = 0xFFFFFF00.toInt(),
                    left = XBorder("thin", 0xFF00FF00.toInt()),
                    right = XBorder("medium", BLACK),
                    top = null,
                    bottom = XBorder("double", 0xFFFF0000.toInt()),
                    hAlign = "center",
                    vAlign = "top",
                    wrap = true,
                    indent = 2,
                    numFmtId = 164,
                    numFmtCode = "0.0%",
                    rotation = -45,
                ),
            )
            assertThat(wb.styles[0]).isEqualTo(
                XStyle(XFont("Calibri", 11f, false, false, false, false, BLACK), null, null, null, null, null, null, null, false, 0, 0, null),
            )
        }
    }

    @Test
    fun `test that styles has one default style in the body font of the theme for a workbook without styles`() {
        workbook(listOf(Sheet("A")), styles = null).use { wb ->
            assertThat(wb.styles).hasSize(1)
            assertThat(wb.styles[0].font).isEqualTo(XFont("Minor Face", 11f, false, false, false, false, BLACK))
        }
    }

    @Test
    fun `test that styles keeps the font size and the indent inside the limits of Excel`() {
        val fonts = """<font><sz val="1e9"/></font><font><sz val="-4"/></font><font><sz val="NaN"/></font>"""
        val xfs = """<xf fontId="0"><alignment indent="2147483647"/></xf><xf fontId="1"><alignment indent="-3"/></xf><xf fontId="2"/>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = xfs)).use { wb ->
            assertThat(wb.styles.map { it.font.sizePt }).containsExactly(409f, 1f, 11f).inOrder()
            assertThat(wb.styles.map { it.indent }).containsExactly(250, 0, 0).inOrder()
        }
    }

    @Test
    fun `test that color swaps the first two pairs of theme colour indexes`() {
        val fonts = (0..4).joinToString("") { """<font><color theme="$it"/></font>""" }

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = (0..4).joinToString("") { """<xf fontId="$it"/>""" })).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(LT1, DK1, 0xFFDDDDDD.toInt(), 0xFF222222.toInt(), ACCENT1).inOrder()
        }
    }

    @Test
    fun `test that color lightens or darkens a colour by its tint as Excel does`() {
        fun fill(color: String) = """<fill><patternFill patternType="solid"><fgColor $color/></patternFill></fill>"""
        // Excel shows BFBFBF for "white, darker 25%", 808080 for "white, darker 50%" and D9E2F3 for "4472C4, lighter 80%".
        val fills = fill("""rgb="FFFFFFFF" tint="-0.249977111117893"""") + fill("""rgb="FFFFFFFF" tint="-0.499984740745262"""") +
            fill("""rgb="FF4472C4" tint="0.79998168889431442"""")
        val expected = listOf(0xBFBFBF, 0x808080, 0xD9E2F3)

        workbook(listOf(Sheet("A")), styles = stylesXml(fills = fills, cellXfs = """<xf fillId="0"/><xf fillId="1"/><xf fillId="2"/>""")).use { wb ->
            for ((i, want) in expected.withIndex()) {
                val got = checkNotNull(wb.styles[i].fill)
                assertThat(got ushr 24).isEqualTo(0xFF)
                // Excel works on whole HLS numbers, so a channel can differ by one level.
                for (shift in listOf(16, 8, 0)) {
                    assertWithMessage("%06X for %06X".format(got and 0xFFFFFF, want))
                        .that(abs(((got shr shift) and 0xFF) - ((want shr shift) and 0xFF))).isAtMost(1)
                }
            }
        }
    }

    @Test
    fun `test that color keeps a tint that is out of range at full white or full black`() {
        val fonts = """<font><color rgb="FF000000" tint="5"/></font><font><color rgb="FFFFFFFF" tint="-5"/></font>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = """<xf fontId="0"/><xf fontId="1"/>""")).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(0xFFFFFFFF.toInt(), BLACK).inOrder()
        }
    }

    @Test
    fun `test that color gives the default colour for an rgb value that is not hex digits`() {
        val fonts = """<font><color rgb="-1234567"/></font><font><color rgb="GG0000"/></font>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = """<xf fontId="0"/><xf fontId="1"/>""")).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(BLACK, BLACK).inOrder()
        }
    }

    @Test
    fun `test that color ignores the alpha of an rgb value as Excel does`() {
        val fonts = """<font><color rgb="00336699"/></font><font><color rgb="80336699"/></font>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = """<xf fontId="0"/><xf fontId="1"/>""")).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(0xFF336699.toInt(), 0xFF336699.toInt()).inOrder()
        }
    }

    @Test
    fun `test that color keeps the indexes of the palette after a damaged entry`() {
        val palette = """<colors><indexedColors><rgbColor rgb="zz"/><rgbColor rgb="00222222"/><rgbColor rgb="00333333"/></indexedColors></colors>"""
        val fonts = """<font><color indexed="0"/></font><font><color indexed="2"/></font>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = """<xf fontId="0"/><xf fontId="1"/>""", extra = palette)).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(BLACK, 0xFF333333.toInt()).inOrder()
        }
    }

    @Test
    fun `test that color uses the palette of the file for an indexed colour when the file has one`() {
        val fonts = """<font><color indexed="2"/></font><font><color indexed="64"/></font><font><color indexed="200"/></font>"""
        val xfs = """<xf fontId="0"/><xf fontId="1"/><xf fontId="2"/>"""

        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = xfs)).use { wb ->
            assertThat(wb.styles.map { it.font.color }).containsExactly(0xFFFF0000.toInt(), BLACK, BLACK).inOrder()
        }
        val palette = """<colors><indexedColors><rgbColor rgb="00111111"/><rgbColor rgb="00222222"/><rgbColor rgb="00333333"/></indexedColors></colors>"""
        workbook(listOf(Sheet("A")), styles = stylesXml(fonts = fonts, cellXfs = xfs, extra = palette)).use { wb ->
            assertThat(wb.styles[0].font.color).isEqualTo(0xFF333333.toInt())
        }
    }

    @Test
    fun `test that rotationOf turns the textRotation of Excel into degrees counterclockwise`() {
        assertThat(listOf(null, 45, 90, 91, 180, 255, 300).map { XStyle.rotationOf(it) })
            .containsExactly(0, 45, 90, -1, -90, XStyle.STACKED, 0).inOrder()
    }

    @Test
    fun `test that readSheet is null for an index that is not a sheet and for a chart sheet`() {
        val setup: OoxmlFixture.() -> Unit = { linked(WORKBOOK, "chartsheet", "/xl/chartsheets/sheet1.xml", "<chartsheet $SHEET_NS/>", id = "rChart") }

        workbook(listOf(Sheet("A")), sheetsExtra = """<sheet name="Chart" sheetId="8" r:id="rChart"/>""", setup = setup).use { wb ->
            assertThat(wb.readSheet(5)).isNull()
            assertThat(wb.readSheet(-1)).isNull()
            assertThat(wb.readSheet(1)).isNull()
        }
    }

    @Test
    fun `test that readSheet fails with a typed error for a missing part and the next sheet still reads`() {
        val setup: OoxmlFixture.() -> Unit = { rel(WORKBOOK, "worksheet", "/xl/worksheets/gone.xml", id = "rGone") }

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)))), sheetsExtra = """<sheet name="Gone" sheetId="9" r:id="rGone"/>""", setup = setup).use { wb ->
            assertThrows<OoxmlException.MissingPart> { wb.readSheet(1) }
            assertThat(wb.readSheet(0)?.rows?.get(0)?.cell(0)?.num).isEqualTo(1.0)
        }
    }

    @Test
    fun `test that readSheet fails with a typed error for a sheet that is not XML`() {
        val setup: OoxmlFixture.() -> Unit = { linked(WORKBOOK, "worksheet", "/xl/worksheets/bad.xml", "<worksheet", id = "rBad") }

        workbook(listOf(Sheet("A")), sheetsExtra = """<sheet name="Bad" sheetId="9" r:id="rBad"/>""", setup = setup).use { wb ->
            assertThrows<OoxmlException.Malformed> { wb.readSheet(1) }
        }
    }

    @Test
    fun `test that readSheet reads the value of a cell by its type`() {
        val rows = row(
            1,
            c("A1", 12.5) + """<c r="B1" t="s"><v>1</v></c><c r="C1" t="inlineStr"><is><t>inline</t></is></c><c r="D1" t="b"><v>1</v></c>""" +
                """<c r="E1" t="b"><v>0</v></c><c r="F1" t="e"><v>#DIV/0!</v></c><c r="G1" t="str"><f>A1&amp;"x"</f><v>12.5x</v></c><c r="H1"><f>A1*2</f><v>25</v></c>""",
        )

        workbook(listOf(Sheet("A", rows = rows)), sharedStrings = listOf("<si><t>zero</t></si>", "<si><t>one</t></si>")).use { wb ->
            val cells = checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells
            assertThat(cells.map { it.col }).containsExactly(0, 1, 2, 3, 4, 5, 6, 7).inOrder()
            assertThat(cells.map { it.str }).containsExactly(null, "one", "inline", "TRUE", "FALSE", "#DIV/0!", "12.5x", null).inOrder()
            assertThat(cells.filter { it.isNumber }.map { it.num }).containsExactly(12.5, 25.0).inOrder()
        }
    }

    @Test
    fun `test that readSheet joins the runs of an inline string and leaves the phonetic text out`() {
        val cell = """<c r="A1" t="inlineStr"><is><r><t xml:space="preserve">Bold </t></r><r><t>plain</t></r><rPh sb="0" eb="1"><t>phonetic</t></rPh></is></c>"""

        workbook(listOf(Sheet("A", rows = row(1, cell)))).use { wb ->
            assertThat(wb.readSheet(0)?.rows?.get(0)?.cell(0)?.str).isEqualTo("Bold plain")
        }
    }

    @Test
    fun `test that readSheet gives an empty cell for a shared string index that is not in the table`() {
        workbook(listOf(Sheet("A", rows = row(1, """<c r="A1" t="s"><v>7</v></c><c r="B1" t="s"><v>x</v></c>""")))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells.map { it.str }).containsExactly("", "").inOrder()
        }
    }

    @Test
    fun `test that readSheet places cells and rows without a reference after the one before`() {
        val rows = "<row><c><v>1</v></c><c><v>2</v></c></row><row><c><v>3</v></c></row>" + """<row r="5"><c r="C5"><v>4</v></c><c><v>5</v></c></row><row><c><v>6</v></c></row>"""

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).cells().map { (r, cell) -> "$r:${cell.col}=${cell.num}" })
                .containsExactly("0:0=1.0", "0:1=2.0", "1:0=3.0", "4:2=4.0", "4:3=5.0", "5:0=6.0").inOrder()
        }
    }

    @Test
    fun `test that readSheet keeps a number in a text format as it was typed`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="49"/><xf numFmtId="164"/>""", numFmts = """<numFmt numFmtId="164" formatCode="@"/>""")
        val rows = row(1, """<c r="A1" s="1"><v>007</v></c><c r="B1" s="2"><v>1E3</v></c><c r="C1"><v>007</v></c>""")

        workbook(listOf(Sheet("A", rows = rows)), styles = styles).use { wb ->
            val cells = checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells
            assertThat(cells.map { it.str }).containsExactly("007", "1E3", null).inOrder()
            assertThat(cells[2].num).isEqualTo(7.0)
        }
    }

    @Test
    fun `test that readSheet keeps a value that is not a finite number as text`() {
        workbook(listOf(Sheet("A", rows = row(1, """<c r="A1"><v>NaN</v></c><c r="B1"><v>abc</v></c><c r="C1"><v>1e999</v></c>""")))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells.map { it.str }).containsExactly("NaN", "abc", "1e999").inOrder()
        }
    }

    @Test
    fun `test that readSheet keeps an empty cell only when it has a style`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="0" fillId="1"/>""")

        workbook(listOf(Sheet("A", rows = row(1, """<c r="A1"/><c r="B1" s="1"/><c r="C1"><v>1</v></c>"""))), styles = styles).use { wb ->
            val cells = checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells
            assertThat(cells.map { it.col }).containsExactly(1, 2).inOrder()
            assertThat(cells[0].isBlank).isTrue()
        }
    }

    @Test
    fun `test that readSheet cuts a value that is longer than a cell can hold`() {
        val long = "x".repeat(XlsxWorkbook.MAX_CELL_CHARS + 100)
        val rows = row(1, """<c r="A1" t="str"><v>$long</v></c><c r="B1" t="inlineStr"><is><r><t>$long</t></r><r><t>$long</t></r></is></c>""")

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)?.rows?.get(0)).cells.map { it.str?.length })
                .containsExactly(XlsxWorkbook.MAX_CELL_CHARS, XlsxWorkbook.MAX_CELL_CHARS).inOrder()
        }
    }

    @Test
    fun `test that readSheet does not read a cell past the last column or row of Excel`() {
        val rows = row(1, """<c r="A1"><v>1</v></c><c r="XFE1"><v>2</v></c><c r="AAAAAAAA1"><v>3</v></c>""") + """<row r="1048577"><c r="A1048577"><v>3</v></c></row>"""

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.cells().map { it.second.col }).containsExactly(0)
            assertThat(sheet.truncated).isTrue()
            assertThat(sheet.rowCount).isLessThan(10)
        }
    }

    @Test
    fun `test that readSheet stops at the cell limit and marks the sheet as truncated`() {
        val rows = (1..5).joinToString("") { row(it, c("A$it", it) + c("B$it", it)) }

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            val limited = checkNotNull(wb.readSheet(0, maxCells = 4))
            assertThat(limited.truncated).isTrue()
            assertThat(limited.cells()).hasSize(4)
            val whole = checkNotNull(wb.readSheet(0))
            assertThat(whole.truncated).isFalse()
            assertThat(whole.cells()).hasSize(10)
        }
    }

    @Test
    fun `test that readSheet stops at the memory budget and marks the sheet as truncated`() {
        val rows = (1..100).joinToString("") { row(it, c("A$it", it)) }

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0, maxBytes = 10L * (ObjectSizes.CELL_BYTES + ObjectSizes.ROW_BYTES)))
            assertThat(sheet.truncated).isTrue()
            assertThat(sheet.cells().size).isLessThan(100)
        }
    }

    @Test
    fun `test that readSheet delivers a large sheet in parts while it loads`() {
        val rows = (1..700).joinToString("") { row(it, c("A$it", it)) }
        val partial = ArrayList<Int>()
        val partialMerges = ArrayList<Int>()

        workbook(listOf(Sheet("A", rows = rows, after = """<mergeCells><mergeCell ref="A1:B2"/></mergeCells>"""))).use { wb ->
            val sheet = checkNotNull(
                wb.readSheet(0, onPartial = {
                    partial.add(it.cells().size)
                    partialMerges.add(it.merges.size)
                }),
            )
            assertThat(partial).containsExactly(300)
            assertThat(partialMerges).containsExactly(0)
            assertThat(sheet.cells()).hasSize(700)
            assertThat(sheet.merges).hasSize(1)
        }
    }

    @Test
    fun `test that readSheet turns column widths in characters into points`() {
        val before = """<cols><col min="2" max="3" width="9.140625" customWidth="1"/><col min="5" max="5" width="20" hidden="1"/></cols>"""

        workbook(listOf(Sheet("A", rows = row(1, c("F1", 1)), before = before))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            fun width(col: Int) = sheet.colX(col + 1) - sheet.colX(col)
            // 9.140625 characters of a 7 pixel digit are 64 pixels, which are 48 points.
            assertThat(width(1)).isEqualTo(48f)
            assertThat(width(2)).isEqualTo(48f)
            assertThat(width(4)).isEqualTo(0f)
            assertThat(width(3)).isEqualTo(width(0))
            // Excel's default column is 8.43 characters: 8 digits and 5 pixels of padding, rounded up to 64 pixels, which are 48 points.
            assertThat(width(0)).isEqualTo(48f)
        }
    }

    @Test
    fun `test that readSheet keeps the merges and links of the rows it read when a limit stops the cells`() {
        val rows = (1..5).joinToString("") { row(it, c("A$it", it)) }
        val after = """<mergeCells><mergeCell ref="A1:B1"/></mergeCells><hyperlinks><hyperlink ref="A1" location="B7"/></hyperlinks>"""

        workbook(listOf(Sheet("A", rows = rows, after = after))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0, maxCells = 2))
            assertThat(sheet.truncated).isTrue()
            assertThat(sheet.cells()).hasSize(2)
            assertThat(sheet.merges).containsExactly(CellRange(0, 0, 0, 1))
            assertThat(sheet.links[XlsxSheet.key(0, 0)]).isEqualTo(LinkTarget.Cell(null, "B7"))
        }
    }

    @Test
    fun `test that readSheet checks the cell limit inside a row`() {
        val rows = row(1, c("A1", 1)) + row(2, (0 until 10).joinToString("") { c(XlsxWorkbook.colName(it) + "2", it) })

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0, maxCells = 5))
            assertThat(sheet.truncated).isTrue()
            assertThat(sheet.cells().map { it.first }).containsExactly(0)
        }
    }

    @Test
    fun `test that readSheet keeps one cell for a column that a row repeats`() {
        val rows = row(1, c("B1", 1) + c("B1", 2) + c("A1", 3) + c("C1", 4))

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).cells().map { it.second.num }).containsExactly(1.0, 4.0).inOrder()
        }
    }

    @Test
    fun `test that readSheet uses the width of Excel for the default column of a base width`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), before = """<sheetFormatPr baseColWidth="10" defaultRowHeight="15"/>"""))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            // 10 digits of 7 pixels and 5 pixels of padding are 75 pixels, rounded up to 80 pixels, which are 60 points.
            assertThat(sheet.colX(1) - sheet.colX(0)).isEqualTo(60f)
        }
    }

    @Test
    fun `test that readSheet uses the default column width and row height of the sheet`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), before = """<sheetFormatPr defaultColWidth="20.7109375" defaultRowHeight="18"/>"""))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            // 20.7109375 characters are 145 pixels.
            assertThat(sheet.colX(1) - sheet.colX(0)).isEqualTo(108.75f)
            assertThat(sheet.rowY(1) - sheet.rowY(0)).isEqualTo(18f)
        }
    }

    @Test
    fun `test that readSheet keeps column widths and row heights inside the limits of Excel`() {
        val before = """<sheetFormatPr defaultColWidth="1e30" defaultRowHeight="-5"/><cols><col min="1" max="2147483647" width="-9"/></cols>"""
        val rows = """<row r="1" ht="1e9"><c r="A1"><v>1</v></c></row>""" + row(2, c("B2", 2))

        workbook(listOf(Sheet("A", rows = rows, before = before))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.colX(1) - sheet.colX(0)).isEqualTo(0f)
            assertThat(sheet.rowY(1) - sheet.rowY(0)).isEqualTo(409f)
            assertThat(sheet.rowY(2) - sheet.rowY(1)).isEqualTo(0f)
            assertThat(sheet.widthPt.isFinite()).isTrue()
        }
    }

    @Test
    fun `test that readSheet reads row heights in points and gives a hidden row no height`() {
        val rows = row(1, c("A1", 1)) + """<row r="2" ht="30" customHeight="1"><c r="A2"><v>2</v></c></row><row r="3" hidden="1"><c r="A3"><v>3</v></c></row>""" + row(4, c("A4", 4))

        workbook(listOf(Sheet("A", rows = rows))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat((0..3).map { sheet.rowY(it + 1) - sheet.rowY(it) }).containsExactly(15f, 30f, 0f, 15f).inOrder()
            assertThat(sheet.rowY(4)).isEqualTo(60f)
        }
    }

    @Test
    fun `test that readSheet makes a row high enough for its wrapped text unless its height is set`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="0"><alignment wrapText="1"/></xf>""")
        val rows = """<row r="1"><c r="A1" t="inlineStr" s="1"><is><t>long text</t></is></c></row>""" +
            """<row r="2" ht="20" customHeight="1"><c r="A2" t="inlineStr" s="1"><is><t>long text</t></is></c></row>""" +
            """<row r="3"><c r="A3" t="inlineStr"><is><t>long text</t></is></c></row>"""
        val measured = ArrayList<String>()

        workbook(listOf(Sheet("A", rows = rows)), styles = styles, measureWrapped = { text, _, widthPt -> measured.add("$text@$widthPt"); 40f }).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat((0..2).map { sheet.rowY(it + 1) - sheet.rowY(it) }).containsExactly(40f, 20f, 15f).inOrder()
            assertThat(measured).hasSize(1)
        }
    }

    @Test
    fun `test that readSheet keeps a fitted row height inside the limits of Excel`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="0"><alignment wrapText="1"/></xf>""")
        val rows = """<row r="1"><c r="A1" t="inlineStr" s="1"><is><t>tall</t></is></c></row><row r="2"><c r="A2" t="inlineStr" s="1"><is><t>nan</t></is></c></row>"""

        workbook(listOf(Sheet("A", rows = rows)), styles = styles, measureWrapped = { text, _, _ -> if (text == "tall") 1e6f else Float.NaN }).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat((0..1).map { sheet.rowY(it + 1) - sheet.rowY(it) }).containsExactly(409f, 15f).inOrder()
        }
    }

    @Test
    fun `test that readSheet fits each row once when the sheet is delivered in parts`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="0"><alignment wrapText="1"/></xf>""")
        val rows = (1..700).joinToString("") { """<row r="$it"><c r="A$it" t="inlineStr" s="1"><is><t>text</t></is></c></row>""" }
        var measured = 0

        workbook(listOf(Sheet("A", rows = rows)), styles = styles, measureWrapped = { _, _, _ -> measured++; 20f }).use { wb ->
            wb.readSheet(0, onPartial = {})
            assertThat(measured).isEqualTo(700)
        }
    }

    @Test
    @Timeout(10)
    fun `test that readSheet fits the rows of a sheet with many merges over whole columns in a short time`() {
        val styles = stylesXml(cellXfs = """<xf numFmtId="0"/><xf numFmtId="0"><alignment wrapText="1"/></xf>""")
        val merges = "<mergeCells>" + """<mergeCell ref="A1:A1048576"/>""".repeat(5_000) + "</mergeCells>"
        val rows = row(1, c("A1", 1)) + """<row r="1048576"><c r="B1048576" t="inlineStr" s="1"><is><t>x</t></is></c></row>"""

        workbook(listOf(Sheet("A", rows = rows, after = merges)), styles = styles, measureWrapped = { _, _, _ -> 20f }).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).merges).hasSize(2_000)
        }
    }

    @Test
    fun `test that readSheet reads the merges and covers their cells`() {
        val sheet = Sheet("A", rows = row(2, c("C2", 1)), after = """<mergeCells><mergeCell ref="B4:E6"/><mergeCell ref="G9:F8"/><mergeCell ref="A:A"/></mergeCells>""")

        workbook(listOf(sheet)).use { wb ->
            val read = checkNotNull(wb.readSheet(0))
            assertThat(read.merges).containsExactly(CellRange(3, 1, 5, 4), CellRange(7, 5, 8, 6)).inOrder()
            assertThat(read.columnCount).isAtLeast(7)
            assertThat(read.rowCount).isAtLeast(9)
            assertThat(read.mergeStartingAt(3, 1)).isEqualTo(CellRange(3, 1, 5, 4))
            assertThat(read.mergeStartingAt(4, 2)).isNull()
            assertThat(read.isCovered(4, 2)).isTrue()
            assertThat(read.isCovered(3, 1)).isFalse()
            assertThat(read.isCovered(6, 2)).isFalse()
        }
    }

    @Test
    fun `test that colAt and rowAt find the cell at a position`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)) + row(5, c("E5", 1))))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.colAt(0f)).isEqualTo(0)
            assertThat(sheet.colAt(sheet.colX(2))).isEqualTo(2)
            assertThat(sheet.colAt(sheet.colX(3) - 0.1f)).isEqualTo(2)
            assertThat(sheet.rowAt(sheet.rowY(3) + 1f)).isEqualTo(3)
            assertThat(sheet.rowAt(1e9f)).isEqualTo(sheet.rowCount - 1)
            assertThat(sheet.colAt(-5f)).isEqualTo(0)
        }
    }

    @Test
    fun `test that readSheet reads frozen panes and hidden gridlines`() {
        val view = """<sheetViews><sheetView showGridLines="0" workbookViewId="0"><pane xSplit="1" ySplit="2" topLeftCell="B3" activePane="bottomRight" state="frozen"/></sheetView></sheetViews>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), before = view))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.frozenRows).isEqualTo(2)
            assertThat(sheet.frozenCols).isEqualTo(1)
            assertThat(sheet.showGridLines).isFalse()
        }
    }

    @Test
    fun `test that readSheet keeps frozen panes inside the sheet`() {
        val view = """<sheetViews><sheetView workbookViewId="0"><pane xSplit="-4" ySplit="1e9" state="frozen"/></sheetView></sheetViews>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), before = view))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.frozenCols).isEqualTo(0)
            assertThat(sheet.frozenRows).isEqualTo(sheet.rowCount)
        }
    }

    @Test
    fun `test that readSheet does not freeze a split that is not frozen`() {
        val view = """<sheetViews><sheetView workbookViewId="0"><pane xSplit="2400" ySplit="1800" state="split"/></sheetView></sheetViews>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), before = view))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.frozenRows).isEqualTo(0)
            assertThat(sheet.frozenCols).isEqualTo(0)
            assertThat(sheet.showGridLines).isTrue()
        }
    }

    @Test
    fun `test that a sheet from right to left shows its first column at the right edge`() {
        val view = """<sheetViews><sheetView rightToLeft="1" workbookViewId="0"><pane xSplit="1" ySplit="2" topLeftCell="B3" activePane="bottomRight" state="frozen"/></sheetView></sheetViews>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1) + c("C1", 3)), before = view))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))

            assertThat(sheet.rightToLeft).isTrue()
            assertThat(sheet.shownRight(0)).isEqualTo(sheet.widthPt)
            assertThat(sheet.shownLeft(0)).isEqualTo(sheet.widthPt - sheet.colX(1))
            assertThat(sheet.shownRight(1)).isEqualTo(sheet.shownLeft(0))
            assertThat(sheet.shownLeft(0, 2)).isEqualTo(sheet.widthPt - sheet.colX(3))
            assertThat(sheet.shownColAt(sheet.widthPt - 1f)).isEqualTo(0)
            assertThat(sheet.shownColAt(sheet.shownLeft(2) + 1f)).isEqualTo(2)
            assertThat(sheet.frozenCols).isEqualTo(0)
            assertThat(sheet.frozenRows).isEqualTo(2)
        }
    }

    @Test
    fun `test that a sheet from left to right shows its columns where they are counted`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1) + c("C1", 3))))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))

            assertThat(sheet.rightToLeft).isFalse()
            assertThat(sheet.shownLeft(0)).isEqualTo(0f)
            assertThat(sheet.shownRight(0, 2)).isEqualTo(sheet.colX(3))
            assertThat(sheet.shownColAt(sheet.colX(1) + 1f)).isEqualTo(1)
        }
    }

    @Test
    fun `test that isHiddenRow and isHiddenColumn are true for a hidden row and a hidden column`() {
        val columns = """<cols><col min="2" max="2" hidden="1" width="9"/></cols>"""
        val rows = row(1, c("A1", 1) + c("B1", 2)) + """<row r="2" hidden="1"><c r="A2"><v>3</v></c></row>""" + row(3, c("A3", 4))

        workbook(listOf(Sheet("A", rows = rows, before = columns))).use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))

            assertThat((0..2).map { sheet.isHiddenRow(it) }).containsExactly(false, true, false).inOrder()
            assertThat((0..2).map { sheet.isHiddenColumn(it) }).containsExactly(false, true, false).inOrder()
        }
    }

    @Test
    fun `test that readSheet reads the links of cells to an address or to a cell of the workbook`() {
        val links = """<hyperlinks><hyperlink ref="A1" r:id="rWeb"/><hyperlink ref="B2:C3" location="'Other Sheet'!${'$'}D${'$'}9" display="x"/>""" +
            """<hyperlink ref="A5" location="b7"/><hyperlink ref="A6" location="SomeName"/><hyperlink ref="A7" r:id="rInside"/></hyperlinks>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), after = links))) {
            rel(SHEET1, "hyperlink", "https://mega.io/", external = true, id = "rWeb")
            rel(SHEET1, "hyperlink", "/xl/workbook.xml", id = "rInside")
        }.use { wb ->
            val found = checkNotNull(wb.readSheet(0)).links
            assertThat(found[XlsxSheet.key(0, 0)]).isEqualTo(LinkTarget.Url("https://mega.io/"))
            assertThat(listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2).map { (r, col) -> found[XlsxSheet.key(r, col)] })
                .containsExactlyElementsIn(List(4) { LinkTarget.Cell("Other Sheet", "D9") })
            assertThat(found[XlsxSheet.key(4, 0)]).isEqualTo(LinkTarget.Cell(null, "B7"))
            assertThat(found).hasSize(6)
        }
    }

    @Test
    @Timeout(10)
    fun `test that readSheet stops the links at the cell limit when their ranges cover the same cells`() {
        val links = "<hyperlinks>" + """<hyperlink ref="A1:XFD3" location="B7"/>""".repeat(20_000) + "</hyperlinks>"

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), after = links))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).links).hasSize(16_384 * 3)
        }
    }

    @Test
    fun `test that readSheet keeps the link of a whole sheet for its first cells only`() {
        val links = """<hyperlinks><hyperlink ref="A1:XFD1048576" location="B7"/></hyperlinks>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1)), after = links))).use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).links).hasSize(50_000)
        }
    }

    @Test
    fun `test that readSheet reads a threaded comment with its replies and the names of the people in place of the plain comment`() {
        val plain = """<comments $SHEET_NS><authors><author>tc={1}</author></authors><commentList><comment ref="B2" authorId="0"><text><t>[Threaded comment] Your version of Excel allows you to read this threaded comment</t></text></comment></commentList></comments>"""
        val threads = """<ThreadedComments xmlns="http://schemas.microsoft.com/office/spreadsheetml/2018/threadedcomments"><threadedComment ref="B2" personId="{P1}" id="{1}"><text>Is this right?</text></threadedComment>""" +
            """<threadedComment ref="B2" personId="{P2}" id="{2}" parentId="{1}"><text>Yes.</text></threadedComment></ThreadedComments>"""
        val persons = """<personList xmlns="http://schemas.microsoft.com/office/spreadsheetml/2018/threadedcomments"><person displayName="Ana" id="{P1}"/><person displayName="Ben" id="{P2}"/></personList>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1))))) {
            linked(SHEET1, "comments", "/xl/comments1.xml", plain)
            linked(SHEET1, "threadedComment", "/xl/threadedComments/threadedComment1.xml", threads)
            linked(WORKBOOK, "person", "/xl/persons/person.xml", persons)
        }.use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).comments).containsExactly(XlsxSheet.key(1, 1), "Ana: Is this right?\nBen: Yes.")
        }
    }

    @Test
    fun `test that readSheet reads the comments by cell and leaves out a blank comment and a comment outside the sheet`() {
        val comments = """<comments $SHEET_NS><authors><author>A</author></authors><commentList><comment ref="B2" authorId="0"><text><r><t xml:space="preserve">Hello </t></r><r><t>there</t></r></text></comment>""" +
            """<comment ref="C3" authorId="0"><text><t>  </t></text></comment><comment ref="XFE1" authorId="0"><text><t>outside</t></text></comment></commentList></comments>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1))))) { linked(SHEET1, "comments", "/xl/comments1.xml", comments) }.use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).comments).containsExactly(XlsxSheet.key(1, 1), "Hello there")
        }
    }

    @Test
    fun `test that readSheet cuts a comment that is longer than a cell can hold`() {
        val long = "x".repeat(XlsxWorkbook.MAX_CELL_CHARS + 10)
        val comments = """<comments $SHEET_NS><commentList><comment ref="A1"><text><r><t>$long</t></r><r><t>$long</t></r></text></comment></commentList></comments>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1))))) { linked(SHEET1, "comments", "/xl/comments1.xml", comments) }.use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).comments.values.single()).hasLength(XlsxWorkbook.MAX_CELL_CHARS)
        }
    }

    @Test
    fun `test that readSheet cuts a threaded comment at the limit of a cell with the names of its writers`() {
        val long = "x".repeat(20_000)
        val threads = """<ThreadedComments xmlns="http://schemas.microsoft.com/office/spreadsheetml/2018/threadedcomments">""" +
            (1..3).joinToString("") { """<threadedComment ref="A1" personId="{P}" id="{$it}"><text>$long</text></threadedComment>""" } + "</ThreadedComments>"
        val persons = """<personList xmlns="http://schemas.microsoft.com/office/spreadsheetml/2018/threadedcomments"><person displayName="${"N".repeat(300)}" id="{P}"/></personList>"""

        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1))))) {
            linked(SHEET1, "threadedComment", "/xl/threadedComments/threadedComment1.xml", threads)
            linked(WORKBOOK, "person", "/xl/persons/person.xml", persons)
        }.use { wb ->
            assertThat(checkNotNull(wb.readSheet(0)).comments.values.single()).hasLength(XlsxWorkbook.MAX_CELL_CHARS)
        }
    }

    @Test
    fun `test that readSheet reads the sheet when its comments and its table are damaged`() {
        workbook(listOf(Sheet("A", rows = row(1, c("A1", 1))))) {
            linked(SHEET1, "comments", "/xl/comments1.xml", "<comments")
            linked(SHEET1, "table", "/xl/tables/table1.xml", "<table")
        }.use { wb ->
            val sheet = checkNotNull(wb.readSheet(0))
            assertThat(sheet.comments).isEmpty()
            assertThat(sheet.overlays).isNull()
            assertThat(sheet.rows[0]?.cell(0)?.num).isEqualTo(1.0)
        }
    }

    @Test
    fun `test that colOf and rowOf turn a cell reference into a column and a row`() {
        assertThat(listOf("A1", "Z9", "AA1", "ZZ1", "AAA1", "XFD1", "c7", "\$C\$5").map { XlsxWorkbook.colOf(it) })
            .containsExactly(0, 25, 26, 701, 702, 16383, 2, 2).inOrder()
        assertThat(listOf("A1", "Z9", "XFD1048576", "\$C\$5").map { XlsxWorkbook.rowOf(it) }).containsExactly(0, 8, 1048575, 4).inOrder()
    }

    @Test
    fun `test that colOf and rowOf are -1 for a reference that is not valid`() {
        assertThat(listOf("AAAA1", "AAAAAAAAAAAAAAA1", "1", "").map { XlsxWorkbook.colOf(it) }).containsExactly(-1, -1, -1, -1).inOrder()
        assertThat(listOf("A", "A0", "A99999999", "A1x", "A-1").map { XlsxWorkbook.rowOf(it) }).containsExactly(-1, -1, -1, -1, -1).inOrder()
    }

    @Test
    fun `test that colName turns a column into its letters`() {
        assertThat(listOf(0, 25, 26, 701, 702, 16383).map { XlsxWorkbook.colName(it) }).containsExactly("A", "Z", "AA", "ZZ", "AAA", "XFD").inOrder()
    }

    @Test
    fun `test that rangeOf orders the corners and is null for a range outside the sheet`() {
        assertThat(XlsxWorkbook.rangeOf("D5:B2")).isEqualTo(CellRange(1, 1, 4, 3))
        assertThat(XlsxWorkbook.rangeOf("C3")).isEqualTo(CellRange(2, 2, 2, 2))
        assertThat(XlsxWorkbook.rangeOf("A1:XFE1")).isNull()
        assertThat(XlsxWorkbook.rangeOf("A1:A1048577")).isNull()
        assertThat(XlsxWorkbook.rangeOf("A:A")).isNull()
    }

    private class Sheet(val name: String, val state: String? = null, val rows: String = "", val before: String = "", val after: String = "")

    private fun workbook(
        sheets: List<Sheet>,
        styles: String? = stylesXml(),
        sharedStrings: List<String>? = null,
        workbookExtra: String = "",
        sheetsExtra: String = "",
        measureWrapped: ((String, XStyle, Float) -> Float)? = null,
        setup: OoxmlFixture.() -> Unit = {},
    ): XlsxWorkbook {
        val fixture = OoxmlFixture(WORKBOOK)
        val list = sheets.withIndex().joinToString("") { (i, s) ->
            """<sheet name="${s.name}" sheetId="${i + 1}" ${s.state?.let { "state=\"$it\"" } ?: ""} r:id="rSheet$i"/>"""
        }
        fixture.part(WORKBOOK, """<workbook $SHEET_NS>$workbookExtra<sheets>$list$sheetsExtra</sheets></workbook>""")
        for ((i, s) in sheets.withIndex()) {
            fixture.linked(
                WORKBOOK,
                "worksheet",
                "/xl/worksheets/sheet${i + 1}.xml",
                """<worksheet $SHEET_NS>${s.before}<sheetData>${s.rows}</sheetData>${s.after}</worksheet>""",
                id = "rSheet$i",
            )
        }
        styles?.let { fixture.linked(WORKBOOK, "styles", "/xl/styles.xml", it) }
        sharedStrings?.let { fixture.linked(WORKBOOK, "sharedStrings", "/xl/sharedStrings.xml", """<sst $SHEET_NS>${it.joinToString("")}</sst>""") }
        fixture.linked(WORKBOOK, "theme", "/xl/theme/theme1.xml", OoxmlFixture.THEME)
        fixture.setup()
        return XlsxWorkbook.open(fixture.file(), measureWrapped = measureWrapped)
    }

    private fun stylesXml(
        fonts: String = """<font><sz val="11"/><name val="Calibri"/></font>""",
        fills: String = """<fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""",
        borders: String = "<border><left/><right/><top/><bottom/></border>",
        cellXfs: String = """<xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>""",
        numFmts: String = "",
        extra: String = "",
    ) = """<styleSheet $SHEET_NS><numFmts>$numFmts</numFmts><fonts>$fonts</fonts><fills>$fills</fills><borders>$borders</borders><cellXfs>$cellXfs</cellXfs>$extra</styleSheet>"""

    private fun row(number: Int, cells: String) = """<row r="$number">$cells</row>"""

    private fun c(ref: String, value: Number, style: Int = 0) = """<c r="$ref" s="$style"><v>$value</v></c>"""

    /** Every cell with its row index, in reading order. */
    private fun XlsxSheet.cells(): List<Pair<Int, XCell>> =
        rows.withIndex().flatMap { (r, row) -> row?.cells.orEmpty().map { r to it } }

    private companion object {
        const val WORKBOOK = "/xl/workbook.xml"
        const val SHEET1 = "/xl/worksheets/sheet1.xml"
        const val BLACK = 0xFF000000.toInt()
    }
}
