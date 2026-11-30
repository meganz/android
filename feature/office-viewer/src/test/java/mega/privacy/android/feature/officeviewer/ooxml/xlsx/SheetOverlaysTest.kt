package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.ACCENT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.ACCENT2
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.DK1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.LT1
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.SHEET_NS
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout

internal class SheetOverlaysTest {

    @Test
    fun `test that readSheet gives no overlays to a sheet without tables and rules`() {
        sheet(column(1, 2, 3)) { sheet, _ ->
            assertThat(sheet.overlays).isNull()
        }
    }

    @Test
    fun `test that at gives the cell the fill and font of the format of a rule that matches`() {
        val dxf = """<dxf><font><b/><i/><color rgb="FF9C0006"/></font><fill><patternFill><bgColor rgb="FFFFC7CE"/></patternFill></fill></dxf>"""

        sheet(column(1, 2, 3, 4), rules("A1:A4", """<cfRule type="cellIs" dxfId="0" priority="1" operator="greaterThan"><formula>2</formula></cfRule>"""), dxf) { sheet, _ ->
            assertThat(matches(sheet, 4)).isEqualTo(listOf(false, false, true, true))
            val overlay = checkNotNull(checkNotNull(sheet.overlays).at(2, 0))
            assertThat(overlay.fill).isEqualTo(0xFFFFC7CE.toInt())
            assertThat(overlay.textColor).isEqualTo(0xFF9C0006.toInt())
            assertThat(overlay.bold && overlay.italic).isTrue()
        }
    }

    @Test
    fun `test that at compares the value of the cell with each operator of cellIs`() {
        val expected = mapOf(
            "equal" to listOf(false, true, false, false), "notEqual" to listOf(true, false, true, true),
            "greaterThan" to listOf(false, false, true, true), "greaterThanOrEqual" to listOf(false, true, true, true),
            "lessThan" to listOf(true, false, false, false), "lessThanOrEqual" to listOf(true, true, false, false),
        )

        for ((operator, want) in expected) {
            sheet(column(1, 2, 3, 4), rules("A1:A4", """<cfRule type="cellIs" dxfId="0" priority="1" operator="$operator"><formula>2</formula></cfRule>"""), FILL) { sheet, _ ->
                assertWithMessage(operator).that(matches(sheet, 4)).isEqualTo(want)
            }
        }
    }

    @Test
    fun `test that at applies an expression rule that bands rows to every other row`() {
        fun rule(formula: String) = rules("A1:A4", """<cfRule type="expression" dxfId="0" priority="1"><formula>$formula</formula></cfRule>""")

        sheet(column(1, 2, 3, 4), rule("MOD(ROW(),2)=0"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(false, true, false, true)) }
        sheet(column(1, 2, 3, 4), rule("MOD(ROW( ) - 1, 2) &lt;&gt; 0"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(false, true, false, true)) }
        sheet(column(1, 2, 3, 4), rule("ISODD(ROW())"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(true, false, true, false)) }
        sheet(column(1, 2, 3, 4), rule("MOD(COLUMN(),2)"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(true, true, true, true)) }
    }

    @Test
    fun `test that at does not apply an expression rule with another formula`() {
        sheet(column(1, 2), rules("A1:A2", """<cfRule type="expression" dxfId="0" priority="1"><formula>SUM(A1:A2)&gt;1</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).isEqualTo(listOf(false, false))
        }
    }

    @Test
    fun `test that at includes the limits for between and notBetween`() {
        fun rule(operator: String) = rules("A1:A4", """<cfRule type="cellIs" dxfId="0" priority="1" operator="$operator"><formula>2</formula><formula>3</formula></cfRule>""")

        sheet(column(1, 2, 3, 4), rule("between"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(false, true, true, false)) }
        sheet(column(1, 2, 3, 4), rule("notBetween"), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(true, false, false, true)) }
    }

    @Test
    fun `test that at compares text without case and with the value of another cell for cellIs`() {
        val rows = """<row r="1"><c r="A1" t="inlineStr"><is><t>Yes</t></is></c><c r="B1"><v>5</v></c></row>""" +
            """<row r="2"><c r="A2" t="inlineStr"><is><t>no</t></is></c><c r="B2"><v>7</v></c></row>"""
        val conditional = rules("A1:A2", """<cfRule type="cellIs" dxfId="0" priority="1" operator="equal"><formula>"YES"</formula></cfRule>""") +
            rules("B1:B2", """<cfRule type="cellIs" dxfId="0" priority="2" operator="greaterThan"><formula>${'$'}B${'$'}1</formula></cfRule>""")

        sheet(rows, conditional, FILL) { sheet, _ ->
            assertThat(matches(sheet, 2, col = 0)).isEqualTo(listOf(true, false))
            assertThat(matches(sheet, 2, col = 1)).isEqualTo(listOf(false, true))
        }
    }

    @Test
    fun `test that at applies the text rules to parts of the text`() {
        val rows = listOf("Apple pie", "pineapple", "Grape").withIndex().joinToString("") { (i, text) -> """<row r="${i + 1}"><c r="A${i + 1}" t="inlineStr"><is><t>$text</t></is></c></row>""" }
        val expected = mapOf(
            "containsText" to listOf(true, true, false), "notContainsText" to listOf(false, false, true),
            "beginsWith" to listOf(true, false, false), "endsWith" to listOf(false, true, false),
        )

        for ((type, want) in expected) {
            sheet(rows, rules("A1:A3", """<cfRule type="$type" dxfId="0" priority="1" text="apple"/>"""), FILL) { sheet, _ ->
                assertWithMessage(type).that(matches(sheet, 3)).isEqualTo(want)
            }
        }
    }

    @Test
    fun `test that at applies the blank rules to cells without text`() {
        val rows = """<row r="1"><c r="A1"><v>1</v></c></row><row r="3"><c r="A3" t="inlineStr"><is><t> </t></is></c></row>"""

        sheet(rows, rules("A1:A3", """<cfRule type="containsBlanks" dxfId="0" priority="1"/>"""), FILL) { sheet, _ -> assertThat(matches(sheet, 3)).isEqualTo(listOf(false, true, true)) }
        sheet(rows, rules("A1:A3", """<cfRule type="notContainsBlanks" dxfId="0" priority="1"/>"""), FILL) { sheet, _ -> assertThat(matches(sheet, 3)).isEqualTo(listOf(true, false, false)) }
    }

    @Test
    fun `test that at marks the highest or lowest values by count or by percent for top10`() {
        fun rule(attrs: String) = rules("A1:A5", """<cfRule type="top10" dxfId="0" priority="1" $attrs/>""")

        sheet(column(3, 1, 5, 2, 4), rule("""rank="2""""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(false, false, true, false, true)) }
        sheet(column(3, 1, 5, 2, 4), rule("""rank="2" bottom="1""""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(false, true, false, true, false)) }
        sheet(column(3, 1, 5, 2, 4), rule("""rank="20" percent="1""""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(false, false, true, false, false)) }
    }

    @Test
    fun `test that at compares with the mean of the range for aboveAverage`() {
        fun rule(attrs: String) = rules("A1:A5", """<cfRule type="aboveAverage" dxfId="0" priority="1" $attrs/>""")

        sheet(column(1, 2, 3, 4, 10), rule(""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(false, false, false, false, true)) }
        sheet(column(1, 2, 3, 4, 10), rule("""equalAverage="1""""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(false, false, false, true, true)) }
        sheet(column(1, 2, 3, 4, 10), rule("""aboveAverage="0""""), FILL) { sheet, _ -> assertThat(matches(sheet, 5)).isEqualTo(listOf(true, true, true, false, false)) }
    }

    @Test
    fun `test that at finds duplicate and unique values without case`() {
        val rows = listOf("a", "b", "A", "c").withIndex().joinToString("") { (i, text) -> """<row r="${i + 1}"><c r="A${i + 1}" t="inlineStr"><is><t>$text</t></is></c></row>""" }

        sheet(rows, rules("A1:A4", """<cfRule type="duplicateValues" dxfId="0" priority="1"/>"""), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(true, false, true, false)) }
        sheet(rows, rules("A1:A4", """<cfRule type="uniqueValues" dxfId="0" priority="1"/>"""), FILL) { sheet, _ -> assertThat(matches(sheet, 4)).isEqualTo(listOf(false, true, false, true)) }
    }

    @Test
    fun `test that at mixes the colours of a colour scale by the place of the value`() {
        val two = """<cfRule type="colorScale" priority="1"><colorScale><cfvo type="min"/><cfvo type="max"/><color rgb="FFFF0000"/><color rgb="FF0000FF"/></colorScale></cfRule>"""
        val three = """<cfRule type="colorScale" priority="1"><colorScale><cfvo type="min"/><cfvo type="percentile" val="50"/><cfvo type="max"/>""" +
            """<color rgb="FFFF0000"/><color rgb="FFFFFF00"/><color rgb="FF00FF00"/></colorScale></cfRule>"""

        sheet(column(0, 5, 10), rules("A1:A3", two)) { sheet, _ ->
            assertThat((0..2).map { "%08X".format(checkNotNull(checkNotNull(sheet.overlays).at(it, 0)).fill) }).isEqualTo(listOf("FFFF0000", "FF800080", "FF0000FF"))
        }
        sheet(column(0, 5, 10), rules("A1:A3", three)) { sheet, _ ->
            assertThat((0..2).map { "%08X".format(checkNotNull(checkNotNull(sheet.overlays).at(it, 0)).fill) }).isEqualTo(listOf("FFFF0000", "FFFFFF00", "FF00FF00"))
        }
    }

    @Test
    fun `test that at gives a data bar a length between its shortest and longest by the value`() {
        val rule = """<cfRule type="dataBar" priority="1"><dataBar><cfvo type="min"/><cfvo type="max"/><color rgb="FF638EC6"/></dataBar></cfRule>"""

        sheet(column(0, 5, 10), rules("A1:A3", rule)) { sheet, _ ->
            val bars = (0..2).map { checkNotNull(checkNotNull(sheet.overlays).at(it, 0)) }
            assertThat(bars[0].bar).isWithin(1e-5f).of(0.1f)
            assertThat(bars[1].bar).isWithin(1e-5f).of(0.5f)
            assertThat(bars[2].bar).isWithin(1e-5f).of(0.9f)
            assertThat(bars[0].barColor).isEqualTo(0xFF638EC6.toInt())
        }
    }

    @Test
    fun `test that at gives the icon of the level of the value for an icon set`() {
        fun rule(attrs: String) = """<cfRule type="iconSet" priority="1"><iconSet iconSet="3Arrows" $attrs><cfvo type="percent" val="0"/><cfvo type="percent" val="33"/><cfvo type="percent" val="67"/></iconSet></cfRule>"""

        sheet(column(0, 5, 10), rules("A1:A3", rule(""))) { sheet, _ ->
            assertThat((0..2).map { checkNotNull(checkNotNull(sheet.overlays).at(it, 0)).let { o -> o.icon to o.iconCount } }).isEqualTo(listOf(0 to 3, 1 to 3, 2 to 3))
        }
        sheet(column(0, 5, 10), rules("A1:A3", rule("""reverse="1""""))) { sheet, _ ->
            assertThat((0..2).map { checkNotNull(checkNotNull(sheet.overlays).at(it, 0)).icon }).isEqualTo(listOf(2, 1, 0))
        }
    }

    @Test
    fun `test that at applies the rules in priority order and stops at stopIfTrue`() {
        val dxfs = """<dxf><font><b/></font></dxf><dxf><fill><patternFill><bgColor rgb="FF0000FF"/></patternFill></fill></dxf>"""
        val conditional = rules("A1:A3", """<cfRule type="cellIs" dxfId="1" priority="2" operator="greaterThan"><formula>0</formula></cfRule>""") +
            rules("A1:A3", """<cfRule type="cellIs" dxfId="0" priority="1" stopIfTrue="1" operator="greaterThan"><formula>2</formula></cfRule>""")

        sheet(column(1, 3), conditional, dxfs) { sheet, _ ->
            val low = checkNotNull(checkNotNull(sheet.overlays).at(0, 0))
            val high = checkNotNull(checkNotNull(sheet.overlays).at(1, 0))
            assertThat(low.fill).isEqualTo(0xFF0000FF.toInt())
            assertThat(low.bold).isFalse()
            assertThat(high.fill).isNull()
            assertThat(high.bold).isTrue()
        }
    }

    @Test
    fun `test that at applies a rule to every range of its reference and to no other cell`() {
        val rows = """<row r="1"><c r="A1"><v>9</v></c><c r="B1"><v>9</v></c><c r="C1"><v>9</v></c><c r="D1"><v>9</v></c></row>"""

        sheet(rows, rules("A1 C1:D1", """<cfRule type="cellIs" dxfId="0" priority="1" operator="greaterThan"><formula>2</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat((0..3).map { checkNotNull(sheet.overlays).at(0, it) != null }).isEqualTo(listOf(true, false, true, true))
        }
    }

    @Test
    fun `test that skipped names a rule with a formula that at does not apply`() {
        sheet(column(1, 2), rules("A1:A2", """<cfRule type="expression" dxfId="0" priority="1"><formula>A1&gt;AVERAGE(A1:A2)</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).isEqualTo(listOf(false, false))
            assertThat(checkNotNull(sheet.overlays).skipped).containsExactly("expression")
        }
    }

    @Test
    fun `test that at formats the header and the stripes of a built-in table style`() {
        sheet(column(1, 2, 3, 4), setup = { table("A1:B4", "TableStyleMedium2", "showRowStripes=\"1\"") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            val header = checkNotNull(overlays.at(0, 0))
            assertThat(header.tableFill).isEqualTo(ACCENT1)
            assertThat(header.tableText).isEqualTo(LT1)
            assertThat(header.bold).isTrue()
            val stripe = checkNotNull(overlays.at(1, 1))
            assertThat(stripe.tableFill).isNotNull()
            assertThat(stripe.bold).isFalse()
            assertThat(header.tableFill).isNotEqualTo(stripe.tableFill)
            assertThat(stripe.tableText).isEqualTo(DK1)
            assertThat(overlays.at(2, 0)?.tableFill).isNull()
            assertThat(overlays.at(3, 0)?.tableFill).isEqualTo(stripe.tableFill)
            assertThat(overlays.at(4, 0)).isNull()
            assertThat(overlays.at(0, 2)).isNull()
        }
    }

    @Test
    fun `test that at finds every built-in table style`() {
        val names = (1..21).map { "TableStyleLight$it" } + (1..28).map { "TableStyleMedium$it" } + (1..11).map { "TableStyleDark$it" }

        val missing = names.filter { name ->
            var found = false
            sheet(column(1, 2), setup = { table("A1:B2", name, "showRowStripes=\"1\"") }) { sheet, _ -> found = sheet.overlays?.at(0, 0) != null }
            !found
        }

        assertThat(missing).isEmpty()
    }

    @Test
    fun `test that at gives the borders of the outside and the inside of a table`() {
        sheet(column(1, 2, 3), setup = { table("A1:B3", "TableStyleLight16", "") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            val first = checkNotNull(overlays.at(0, 0))
            assertThat(first.top?.style).isEqualTo("thin")
            assertThat(first.left?.style).isEqualTo("thin")
            assertThat(first.bottom).isNull()
            assertThat(first.right).isNull()
            assertThat(checkNotNull(overlays.at(2, 1)).left?.style).isEqualTo("thin")
            assertThat(checkNotNull(overlays.at(2, 1)).bottom?.style).isEqualTo("thin")
            assertThat(checkNotNull(overlays.at(2, 1)).right?.style).isEqualTo("thin")
        }
    }

    @Test
    fun `test that at uses the line under the header row in place of the line inside the table`() {
        sheet(column(1, 2, 3), setup = { table("A1:B3", "TableStyleLight16", "") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)

            assertThat(checkNotNull(overlays.at(1, 0)).top?.style).isEqualTo("medium")
            assertThat(checkNotNull(overlays.at(2, 0)).top?.style).isEqualTo("thin")
        }
    }

    @Test
    fun `test that at formats the total row and the first and last column when they are switched on`() {
        sheet(column(1, 2, 3, 4), setup = { table("A1:C4", "TableStyleMedium2", "showFirstColumn=\"1\" showLastColumn=\"1\"", "totalsRowCount=\"1\"") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)

            assertThat(checkNotNull(overlays.at(3, 1)).top?.style).isEqualTo("double")
            assertThat(checkNotNull(overlays.at(3, 1)).bold).isTrue()
            assertThat(checkNotNull(overlays.at(1, 0)).bold).isTrue()
            assertThat(checkNotNull(overlays.at(1, 2)).bold).isTrue()
            assertThat(checkNotNull(overlays.at(1, 1)).bold).isFalse()
        }
    }

    @Test
    fun `test that at formats column stripes in the data rows only`() {
        sheet(column(1, 2, 3), setup = { table("A1:B3", "TableStyleDark9", "showColumnStripes=\"1\"") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)

            assertThat(checkNotNull(overlays.at(1, 0)).tableFill).isNotEqualTo(checkNotNull(overlays.at(1, 1)).tableFill)
            assertThat(checkNotNull(overlays.at(0, 0)).tableFill).isEqualTo(ACCENT2)
            assertThat(checkNotNull(overlays.at(0, 1)).tableFill).isEqualTo(ACCENT2)
        }
    }

    @Test
    fun `test that at uses a table style of the workbook with its stripe size`() {
        val dxfs = """<dxf><fill><patternFill><bgColor rgb="FF112233"/></patternFill></fill></dxf><dxf><font><b/></font><border><bottom style="thick"><color rgb="FF445566"/></bottom></border></dxf>"""
        val styles = """<tableStyles count="1"><tableStyle name="My Style" pivot="0" count="2"><tableStyleElement type="firstRowStripe" size="2" dxfId="0"/><tableStyleElement type="headerRow" dxfId="1"/></tableStyle></tableStyles>"""

        sheet(column(1, 2, 3, 4, 5, 6), dxfs = dxfs, tableStyles = styles, setup = { table("A1:B6", "My Style", "showRowStripes=\"1\"") }) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)

            assertThat(checkNotNull(overlays.at(0, 0)).bold).isTrue()
            assertThat(checkNotNull(overlays.at(1, 0)).top).isEqualTo(XBorder("thick", 0xFF445566.toInt()))
            // The second stripe has no size of its own, so it is one row.
            assertThat((1..5).map { overlays.at(it, 0)?.tableFill }).isEqualTo(listOf(0xFF112233.toInt(), 0xFF112233.toInt(), null, 0xFF112233.toInt(), 0xFF112233.toInt()))
            assertThat(overlays.skipped).isEmpty()
        }
    }

    @Test
    fun `test that readSheet gives no overlays to a table with a style that is not defined`() {
        sheet(column(1, 2, 3, 4), setup = { table("A1:B4", "No Such Style", "showRowStripes=\"1\"") }) { sheet, _ ->
            assertThat(sheet.overlays).isNull()
        }
    }

    @Test
    fun `test that at gives the borders of a conditional format to the cell`() {
        val dxf = """<dxf><border><top style="thin"><color rgb="FF010203"/></top></border></dxf>"""

        sheet(column(1, 5), rules("A1:A2", """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>3</formula></cfRule>"""), dxf) { sheet, _ ->
            assertThat(checkNotNull(sheet.overlays).at(0, 0)).isNull()
            assertThat(checkNotNull(checkNotNull(sheet.overlays).at(1, 0)).top).isEqualTo(XBorder("thin", 0xFF010203.toInt()))
        }
    }

    @Test
    fun `test that at leaves out a range of a rule that is not a valid range of the sheet`() {
        val rule = """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>0</formula></cfRule>"""

        sheet(column(1, 2), rules("A1 ZZZZ1:A9999999 A2", rule), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, true).inOrder()
        }
        sheet(column(1, 2), rules("ZZZZ1", rule), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(false, false).inOrder()
        }
    }

    @Test
    fun `test that readSheet reads a sheet with more conditional formatting than the reader keeps`() {
        val many = (1..60_000).joinToString("") { """<cfRule type="cellIs" operator="equal" dxfId="0" priority="$it"><formula>$it</formula></cfRule>""" }

        sheet(column(1, 2), rules("A1:A2", many), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, true).inOrder()
        }
    }

    @Test
    fun `test that at does not take a value from a cell reference outside the sheet`() {
        sheet(column(1, 2), rules("A1:A2", """<cfRule type="cellIs" operator="equal" dxfId="0" priority="1"><formula>ZZZZ1</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(false, false).inOrder()
        }
    }

    @Test
    fun `test that at does not fail for a top10 rule with a rank of 0 or less`() {
        for (rank in listOf("0", "-5")) for (bottom in listOf("0", "1")) {
            val rule = """<cfRule type="top10" dxfId="0" priority="1" rank="$rank" bottom="$bottom"/>"""

            sheet(column(1, 2, 3), rules("A1:A3", rule), FILL) { sheet, _ ->
                assertThat(matches(sheet, 3)).isEqualTo(if (bottom == "1") listOf(true, false, false) else listOf(false, false, true))
            }
        }
    }

    @Test
    fun `test that at reads a relative cell reference of a rule from the cell of the same row`() {
        val rows = """<row r="1"><c r="A1"><v>5</v></c><c r="B1"><v>1</v></c></row><row r="2"><c r="A2"><v>5</v></c><c r="B2"><v>9</v></c></row>"""

        sheet(rows, rules("A1:A2", """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>B1</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, false).inOrder()
        }
        sheet(rows, rules("A1:A2", """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>${'$'}B${'$'}1</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, true).inOrder()
        }
    }

    @Test
    fun `test that at keeps the border of the rule with the first priority`() {
        val dxfs = """<dxf><border><top style="thick"><color rgb="FFFF0000"/></top></border></dxf><dxf><border><top style="thin"><color rgb="FF000000"/></top></border></dxf>"""
        val rule = """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>0</formula></cfRule>""" +
            """<cfRule type="cellIs" operator="greaterThan" dxfId="1" priority="2"><formula>0</formula></cfRule>"""

        sheet(column(1), rules("A1", rule), dxfs) { sheet, _ ->
            assertThat(checkNotNull(checkNotNull(sheet.overlays).at(0, 0)).top).isEqualTo(XBorder("thick", 0xFFFF0000.toInt()))
        }
    }

    @Test
    fun `test that at compares with the average plus the standard deviations for aboveAverage with stdDev`() {
        // The values 1 to 9 have the mean 5 and the population standard deviation of about 2.58.
        sheet(column(1, 2, 3, 4, 5, 6, 7, 8, 9), rules("A1:A9", """<cfRule type="aboveAverage" dxfId="0" priority="1" stdDev="1"/>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 9)).containsExactly(false, false, false, false, false, false, false, true, true).inOrder()
        }
    }

    @Test
    fun `test that at compares an empty cell as 0 for cellIs`() {
        sheet(column(7) + """<row r="3"><c r="A3"><v>9</v></c></row>""", rules("A1:A3", """<cfRule type="cellIs" operator="lessThan" dxfId="0" priority="1"><formula>5</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 3)).containsExactly(false, true, false).inOrder()
        }
    }

    @Test
    fun `test that at counts a cell once where the ranges of a rule overlap`() {
        sheet(column(1, 2, 3), rules("A1:A2 A2:A3", """<cfRule type="duplicateValues" dxfId="0" priority="1"/>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 3)).containsExactly(false, false, false).inOrder()
        }
    }

    @Test
    fun `test that at gives the next icon only above a threshold with gte 0 and keeps the name and showValue of the set`() {
        val rule = """<cfRule type="iconSet" priority="1"><iconSet iconSet="3Arrows" showValue="0"><cfvo type="num" val="0"/><cfvo type="num" val="2" gte="0"/><cfvo type="num" val="3"/></iconSet></cfRule>"""

        sheet(column(2, 3), rules("A1:A2", rule)) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            assertThat(checkNotNull(overlays.at(0, 0)).icon).isEqualTo(0)
            assertThat(checkNotNull(overlays.at(1, 0)).icon).isEqualTo(2)
            assertThat(checkNotNull(overlays.at(0, 0)).iconSet).isEqualTo("3Arrows")
            assertThat(checkNotNull(overlays.at(0, 0)).showValue).isFalse()
        }
    }

    @Test
    fun `test that at keeps the lengths of a data bar between 0 and 1`() {
        val rule = """<cfRule type="dataBar" priority="1"><dataBar minLength="-500" maxLength="100000"><cfvo type="min"/><cfvo type="max"/><color rgb="FF638EC6"/></dataBar></cfRule>"""

        sheet(column(0, 10), rules("A1:A2", rule)) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            assertThat(checkNotNull(overlays.at(0, 0)).bar).isEqualTo(0f)
            assertThat(checkNotNull(overlays.at(1, 0)).bar).isEqualTo(1f)
        }
    }

    @Test
    fun `test that skipped names the rules of Excel 2010 and the unsupported rules before any cell is drawn`() {
        val x14 = """<conditionalFormatting><cfRule type="iconSet" priority="2"><iconSet iconSet="3Stars"/></cfRule><cfRule type="dataBar" priority="3"/><sqref>A1:A2</sqref></conditionalFormatting>"""
        val far = rules("Z1000", """<cfRule type="timePeriod" dxfId="0" priority="1" timePeriod="today"/>""")

        sheet(column(1, 2), "<extLst><ext>$x14</ext></extLst>$far", FILL) { sheet, _ ->
            assertThat(checkNotNull(sheet.overlays).skipped).containsExactly("x14:iconSet", "timePeriod")
        }
    }

    @Test
    fun `test that at reads the values of the ranges once for all the rules of an element`() {
        val values = (1..1_000).map { it.toDouble() }
        val reads = CountingRows(values.mapIndexed { r, v -> XRow(arrayOf(XCell.number(0, 0, v))) })
        val rules = (1..20).joinToString("") { """<cfRule type="aboveAverage" dxfId="0" priority="$it"/><cfRule type="top10" dxfId="0" priority="${it + 100}" rank="$it"/>""" } +
            """<cfRule type="colorScale" priority="500"><colorScale><cfvo type="min"/><cfvo type="max"/><color rgb="FFFF0000"/><color rgb="FF0000FF"/></colorScale></cfRule>"""
        val overlays = SheetOverlays(reads, emptyList(), listOf(node(rules("A1:A1000", rules))), listOf(FILL_DXF)) { null }

        for (r in 0 until 100) overlays.at(r, 0)

        // 1,000 rows read once for the values, and at most one read for each rule and drawn cell.
        assertThat(reads.count).isAtMost(1_000 + 100 * 41)
    }

    @Test
    @Timeout(10)
    fun `test that at stops reading the values of many full-column ranges at the budget of the sheet`() {
        val padded = object : AbstractList<XRow?>() {
            override val size = 1_048_576
            override fun get(index: Int): XRow? = if (index == 0) XRow(arrayOf(XCell.number(0, 0, 1.0))) else null
        }
        // Separate full columns, which no range holds, so that each one is read.
        val ranges = (0 until 512).joinToString(" ") { XlsxWorkbook.colName(it).let { col -> "${col}1:${col}1048576" } }
        val scale = """<cfRule type="colorScale" priority="1"><colorScale><cfvo type="min"/><cfvo type="max"/><color rgb="FFFF0000"/><color rgb="FF0000FF"/></colorScale></cfRule>"""
        val elements = (1..39).map { node(rules(ranges, scale)) }
        val overlays = SheetOverlays(padded, emptyList(), elements, emptyList()) { 0xFF000000.toInt() }

        assertThat(overlays.at(0, 0)).isNull()
    }

    @Test
    fun `test that at does not match a rule that compares with the others when the budget is used up`() {
        val rows = listOf(1.0, 2.0, 3.0).map { XRow(arrayOf(XCell.number(0, 0, it))) }
        val element = node(rules("A1:A3", """<cfRule type="top10" dxfId="0" priority="1" rank="1"/>"""))

        assertThat(SheetOverlays(rows, emptyList(), listOf(element), listOf(FILL_DXF), statsBudget = 2) { null }.at(2, 0)).isNull()
        assertThat(SheetOverlays(rows, emptyList(), listOf(element), listOf(FILL_DXF)) { null }.at(2, 0)?.fill).isNotNull()
    }

    @Test
    fun `test that at does not fail for values near the limit of a double`() {
        val scale = """<cfRule type="colorScale" priority="1"><colorScale><cfvo type="min"/><cfvo type="max"/><color rgb="FFFF0000"/><color rgb="FF0000FF"/></colorScale></cfRule>"""
        val bar = """<cfRule type="dataBar" priority="2"><dataBar><cfvo type="min"/><cfvo type="max"/><color rgb="FF638EC6"/></dataBar></cfRule>"""
        val icons = """<cfRule type="iconSet" priority="3"><iconSet><cfvo type="percent" val="0"/><cfvo type="percent" val="33"/><cfvo type="percent" val="67"/></iconSet></cfRule>"""

        sheet(column(-9e307, 9e307), rules("A1:A2", scale + bar + icons)) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            val low = checkNotNull(overlays.at(0, 0))
            val high = checkNotNull(overlays.at(1, 0))
            assertThat(low.fill).isEqualTo(0xFFFF0000.toInt())
            assertThat(high.fill).isEqualTo(0xFF0000FF.toInt())
            assertThat(low.bar).isWithin(1e-5f).of(0.1f)
            assertThat(high.bar).isWithin(1e-5f).of(0.9f)
            assertThat(low.icon to high.icon).isEqualTo(0 to 2)
        }
    }

    @Test
    fun `test that at uses the colours of the ends of a scale with three stops outside its thresholds`() {
        val scale = """<cfRule type="colorScale" priority="1"><colorScale><cfvo type="num" val="2"/><cfvo type="num" val="5"/><cfvo type="num" val="8"/>""" +
            """<color rgb="FFFF0000"/><color rgb="FFFFFF00"/><color rgb="FF00FF00"/></colorScale></cfRule>"""

        sheet(column(0, 10), rules("A1:A2", scale)) { sheet, _ ->
            assertThat((0..1).map { checkNotNull(sheet.overlays).at(it, 0)?.fill }).containsExactly(0xFFFF0000.toInt(), 0xFF00FF00.toInt()).inOrder()
        }
    }

    @Test
    fun `test that at gives every data bar the longest length when all the values are the same`() {
        sheet(column(5, 5), rules("A1:A2", """<cfRule type="dataBar" priority="1"><dataBar><cfvo type="min"/><cfvo type="max"/><color rgb="FF638EC6"/></dataBar></cfRule>""")) { sheet, _ ->
            assertThat(checkNotNull(checkNotNull(sheet.overlays).at(0, 0)).bar).isWithin(1e-5f).of(0.9f)
        }
    }

    @Test
    fun `test that at does not stop at a colour scale with stopIfTrue`() {
        val rule = """<cfRule type="colorScale" priority="1" stopIfTrue="1"><colorScale><cfvo type="min"/><cfvo type="max"/><color rgb="FFFF0000"/><color rgb="FF0000FF"/></colorScale></cfRule>""" +
            """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="2"><formula>0</formula></cfRule>"""

        sheet(column(1, 2), rules("A1:A2", rule), BOLD) { sheet, _ ->
            assertThat(checkNotNull(checkNotNull(sheet.overlays).at(0, 0)).bold).isTrue()
        }
    }

    @Test
    fun `test that at reads a relative reference from the first cell of the first range`() {
        val rows = """<row r="1"><c r="A1"><v>5</v></c><c r="B1"><v>1</v></c><c r="C1"><v>5</v></c><c r="D1"><v>1</v></c></row>"""
        val rule = """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>D1</formula></cfRule>"""

        sheet(rows, rules("C1 A1", rule), FILL) { sheet, _ ->
            // D1 is one column after C1, so the cell A1 compares with B1.
            assertThat(matches(sheet, 1, col = 2) + matches(sheet, 1, col = 0)).containsExactly(true, true).inOrder()
        }
    }

    @Test
    fun `test that at draws an Excel 2010 data bar with the lengths and automatic limits of its x14 rule`() {
        val id = "{00000000-0000-0000-0000-000000000001}"
        val base = """<cfRule type="dataBar" priority="1"><dataBar><cfvo type="min"/><cfvo type="max"/><color rgb="FF638EC6"/></dataBar>""" +
            """<extLst><ext uri="{B025F937-C7B1-47D3-B67F-A62EFF666E3E}"><x14:id xmlns:x14="http://schemas.microsoft.com/office/spreadsheetml/2009/9/main">$id</x14:id></ext></extLst></cfRule>"""
        val x14 = """<extLst><ext><x14:conditionalFormatting xmlns:x14="http://schemas.microsoft.com/office/spreadsheetml/2009/9/main" xmlns:xm="http://schemas.microsoft.com/office/excel/2006/main"><x14:cfRule type="dataBar" id="$id"><x14:dataBar minLength="0" maxLength="100">""" +
            """<x14:cfvo type="autoMin"/><x14:cfvo type="autoMax"/></x14:dataBar></x14:cfRule><xm:sqref>A1:A3</xm:sqref></x14:conditionalFormatting></ext></extLst>"""

        sheet(column(50, 60, 70), rules("A1:A3", base) + x14) { sheet, _ ->
            val bars = (0..2).map { checkNotNull(checkNotNull(sheet.overlays).at(it, 0)).bar }
            assertThat(bars[0]).isWithin(1e-3f).of(50 / 70f)
            assertThat(bars[1]).isWithin(1e-3f).of(60 / 70f)
            assertThat(bars[2]).isWithin(1e-3f).of(1f)
        }
    }

    @Test
    fun `test that at compares a text as greater than any number for cellIs`() {
        val rows = """<row r="1"><c r="A1" t="inlineStr"><is><t>N/A</t></is></c></row><row r="2"><c r="A2"><v>50</v></c></row>"""

        sheet(rows, rules("A1:A2", """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>100</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, false).inOrder()
        }
    }

    @Test
    fun `test that at compares with 0 for a reference to an empty cell`() {
        sheet(column(-1, 1), rules("A1:A2", """<cfRule type="cellIs" operator="lessThan" dxfId="0" priority="1"><formula>${'$'}C${'$'}1</formula></cfRule>"""), FILL) { sheet, _ ->
            assertThat(matches(sheet, 2)).containsExactly(true, false).inOrder()
        }
    }

    @Test
    fun `test that skipped names an icon set whose thresholds do not match the icons of the set`() {
        val rule = """<cfRule type="iconSet" priority="1"><iconSet iconSet="3Arrows"><cfvo type="num" val="0"/><cfvo type="num" val="1"/></iconSet></cfRule>"""

        sheet(column(0, 5), rules("A1:A2", rule)) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            assertThat(overlays.at(1, 0)).isNull()
            assertThat(overlays.skipped).containsExactly("iconSet")
        }
    }

    @Test
    fun `test that at gives the same overlay after more cells than the cache keeps`() {
        sheet(column(1, 2), rules("A1:A2", """<cfRule type="cellIs" operator="greaterThan" dxfId="0" priority="1"><formula>0</formula></cfRule>"""), FILL) { sheet, _ ->
            val overlays = checkNotNull(sheet.overlays)
            val first = overlays.at(0, 0)
            for (r in 0 until 300) for (c in 0 until 200) overlays.at(r, c)
            assertThat(overlays.at(0, 0)?.fill).isEqualTo(first?.fill)
        }
    }

    /** A list of rows that counts how often a row is read. */
    private class CountingRows(private val rows: List<XRow?>) : AbstractList<XRow?>() {
        var count = 0
        override val size get() = rows.size
        override fun get(index: Int): XRow? {
            count++
            return rows[index]
        }
    }

    private fun node(xml: String): XmlNode = XmlTree.parse(xml.replaceFirst(">", " $SHEET_NS>").byteInputStream())

    private fun OoxmlFixture.table(ref: String, style: String, shown: String, attributes: String = "") {
        linked(SHEET, "table", "/xl/tables/table1.xml", """<table $SHEET_NS id="1" name="T" ref="$ref" $attributes><tableStyleInfo name="$style" $shown/></table>""")
    }

    private fun sheet(
        rows: String,
        conditional: String = "",
        dxfs: String = "",
        tableStyles: String = "",
        setup: OoxmlFixture.() -> Unit = {},
        check: (XlsxSheet, XlsxWorkbook) -> Unit,
    ) {
        val fixture = OoxmlFixture(WORKBOOK)
        fixture.part(WORKBOOK, """<workbook $SHEET_NS><sheets><sheet name="A" sheetId="1" r:id="rSheet"/></sheets></workbook>""")
        fixture.linked(WORKBOOK, "worksheet", SHEET, """<worksheet $SHEET_NS><sheetData>$rows</sheetData>$conditional</worksheet>""", id = "rSheet")
        fixture.linked(WORKBOOK, "styles", "/xl/styles.xml", """<styleSheet $SHEET_NS><cellXfs><xf numFmtId="0"/></cellXfs><dxfs>$dxfs</dxfs>$tableStyles</styleSheet>""")
        fixture.linked(WORKBOOK, "theme", "/xl/theme/theme1.xml", OoxmlFixture.THEME)
        fixture.setup()
        XlsxWorkbook.open(fixture.file()).use { workbook -> check(checkNotNull(workbook.readSheet(0)), workbook) }
    }

    /** Numbers in column A from row 1 down. */
    private fun column(vararg values: Number) = values.withIndex().joinToString("") { (i, v) -> """<row r="${i + 1}"><c r="A${i + 1}"><v>$v</v></c></row>""" }

    private fun rules(sqref: String, rule: String) = """<conditionalFormatting sqref="$sqref">$rule</conditionalFormatting>"""

    /** For the first [count] rows of column [col]: true when a rule gave the cell a fill. */
    private fun matches(sheet: XlsxSheet, count: Int, col: Int = 0) = (0 until count).map { sheet.overlays?.at(it, col)?.fill != null }

    private companion object {
        const val WORKBOOK = "/xl/workbook.xml"
        const val SHEET = "/xl/worksheets/sheet1.xml"
        const val FILL = """<dxf><fill><patternFill><bgColor rgb="FFFFC7CE"/></patternFill></fill></dxf>"""
        const val BOLD = "<dxf><font><b/></font></dxf>"
        val FILL_DXF = Dxf(fill = 0xFFFFC7CE.toInt(), fontColor = null, bold = false, italic = false)
    }
}
