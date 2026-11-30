package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlException
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.ACCENT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.DK1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.LT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.SHEET_NS
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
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

    private class Sheet(val name: String, val state: String? = null)

    private fun workbook(
        sheets: List<Sheet>,
        styles: String? = stylesXml(),
        sharedStrings: List<String>? = null,
        workbookExtra: String = "",
        sheetsExtra: String = "",
        setup: OoxmlFixture.() -> Unit = {},
    ): XlsxWorkbook {
        val fixture = OoxmlFixture(WORKBOOK)
        val list = sheets.withIndex().joinToString("") { (i, s) ->
            """<sheet name="${s.name}" sheetId="${i + 1}" ${s.state?.let { "state=\"$it\"" } ?: ""} r:id="rSheet$i"/>"""
        }
        fixture.part(WORKBOOK, """<workbook $SHEET_NS>$workbookExtra<sheets>$list$sheetsExtra</sheets></workbook>""")
        for (i in sheets.indices) {
            fixture.linked(WORKBOOK, "worksheet", "/xl/worksheets/sheet${i + 1}.xml", """<worksheet $SHEET_NS><sheetData/></worksheet>""", id = "rSheet$i")
        }
        styles?.let { fixture.linked(WORKBOOK, "styles", "/xl/styles.xml", it) }
        sharedStrings?.let { fixture.linked(WORKBOOK, "sharedStrings", "/xl/sharedStrings.xml", """<sst $SHEET_NS>${it.joinToString("")}</sst>""") }
        fixture.linked(WORKBOOK, "theme", "/xl/theme/theme1.xml", OoxmlFixture.THEME)
        fixture.setup()
        return XlsxWorkbook.open(fixture.file())
    }

    private fun stylesXml(
        fonts: String = """<font><sz val="11"/><name val="Calibri"/></font>""",
        fills: String = """<fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""",
        borders: String = "<border><left/><right/><top/><bottom/></border>",
        cellXfs: String = """<xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>""",
        numFmts: String = "",
        extra: String = "",
    ) = """<styleSheet $SHEET_NS><numFmts>$numFmts</numFmts><fonts>$fonts</fonts><fills>$fills</fills><borders>$borders</borders><cellXfs>$cellXfs</cellXfs>$extra</styleSheet>"""

    private companion object {
        const val WORKBOOK = "/xl/workbook.xml"
        const val BLACK = 0xFF000000.toInt()
    }
}
