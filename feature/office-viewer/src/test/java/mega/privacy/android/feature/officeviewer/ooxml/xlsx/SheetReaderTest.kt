package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture.Companion.SHEET_NS
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout

internal class SheetReaderTest {

    @Test
    fun `test that read ends the sheet at the first cell whose shared string was not read`() {
        val reader = SheetReader(maxCells = 100, sharedStrings = { listOf("s0", "s1") }, sharedStringsComplete = { false }, isTextStyle = { false })

        reader.read(sheet((1..4).joinToString("") { """<row r="$it"><c r="A$it" t="s"><v>${it - 1}</v></c></row>""" }))

        assertThat(reader.rows.map { it?.cells?.single()?.str }).containsExactly("s0", "s1").inOrder()
        assertThat(reader.truncated).isTrue()
    }

    @Test
    fun `test that read stops after the last row it is asked for without marking the sheet as truncated`() {
        val reader = SheetReader(maxCells = 100, lastRow = 1, sharedStrings = { emptyList() }, isTextStyle = { false })

        reader.read(sheet((1..4).joinToString("") { """<row r="$it"><c r="A$it"><v>$it</v></c></row>""" }))

        assertThat(reader.rows.map { it?.cells?.single()?.num }).containsExactly(1.0, 2.0).inOrder()
        assertThat(reader.truncated).isFalse()
    }

    @Test
    fun `test that read shares repeated short texts between cells`() {
        val reader = SheetReader(maxCells = 100, sharedStrings = { emptyList() }, isTextStyle = { false })

        reader.read(sheet("""<row r="1"><c r="A1" t="str"><v>same</v></c><c r="B1" t="str"><v>same</v></c></row>"""))

        val cells = checkNotNull(reader.rows.single()).cells
        assertThat(cells[0].str).isSameInstanceAs(cells[1].str)
    }

    @Test
    @Timeout(10)
    fun `test that read joins many runs of an inline string up to the limit of a cell in a short time`() {
        val reader = SheetReader(maxCells = 100, sharedStrings = { emptyList() }, isTextStyle = { false })
        val runs = "<r><t>${"x".repeat(XlsxWorkbook.MAX_CELL_CHARS)}</t></r>" + "<r><t>y</t></r>".repeat(200_000)

        reader.read(sheet("""<row r="1"><c r="A1" t="inlineStr"><is>$runs</is></c><c r="B1" t="inlineStr"><is><r><t>a</t></r><r><t>b</t></r></is></c></row>"""))

        val cells = checkNotNull(reader.rows.single()).cells
        assertThat(cells[0].str).isEqualTo("x".repeat(XlsxWorkbook.MAX_CELL_CHARS))
        assertThat(cells[1].str).isEqualTo("ab")
    }

    @Test
    fun `test that read keeps the formulas of conditional formatting up to the limit of a formula`() {
        val reader = SheetReader(maxCells = 100, sharedStrings = { emptyList() }, isTextStyle = { false })
        val long = "1+".repeat(10_000) + "1"

        reader.read("""<worksheet $SHEET_NS><sheetData/><conditionalFormatting sqref="A1"> <cfRule type="expression" priority="1"> <formula>$long</formula></cfRule></conditionalFormatting></worksheet>""".byteInputStream())

        val rule = reader.conditional.single().children.single()
        assertThat(rule.text).isEmpty()
        assertThat(rule.children.single().textLength).isEqualTo(8_192)
    }

    private fun sheet(rows: String) = """<worksheet $SHEET_NS><sheetData>$rows</sheetData></worksheet>""".byteInputStream()
}
