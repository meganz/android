package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.PackageLimits
import mega.privacy.android.feature.officeviewer.ooxml.XmlAttributes
import mega.privacy.android.feature.officeviewer.ooxml.XmlEventHandler
import mega.privacy.android.feature.officeviewer.ooxml.XmlEvents
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.checkCancelled
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteDoubleOrNull
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteFloatOrNull
import java.io.InputStream
import java.util.BitSet
import kotlin.math.min

/**
 * A number for each row, read as null where none was set. It takes 4 bytes for each row, where a
 * map of boxed numbers takes about 60 bytes, which is 60 MB for the million rows of a full sheet.
 */
internal class RowFloats {
    private var values = FloatArray(0)

    operator fun get(row: Int): Float? = values.getOrNull(row)?.takeUnless { it.isNaN() }

    operator fun set(row: Int, value: Float) {
        if (row < 0) return
        if (row >= values.size) {
            val grown = FloatArray(maxOf(row + 1, values.size * 2, MIN_SIZE)) { Float.NaN }
            values.copyInto(grown)
            values = grown
        }
        values[row] = value
    }

    fun remove(row: Int) {
        if (row in values.indices) values[row] = Float.NaN
    }

    fun containsKey(row: Int): Boolean = get(row) != null

    private companion object {
        const val MIN_SIZE = 64
    }
}

/** The width of the zero-based columns [min] to [max]. [width] is in characters of the default font, or null for the default width. [hidden] gives the columns no width. */
internal class ColSpec(val min: Int, val max: Int, val width: Float?, val hidden: Boolean)

/** A `hyperlink` element of a sheet: the cell range [ref], the [relationshipId] of an external URL, and the [location] inside the workbook. */
internal class LinkSpec(val ref: String, val relationshipId: String?, val location: String?)

/**
 * Streams a worksheet part straight into [XRow]s. Numbers stay raw doubles, because they are
 * formatted only when they are drawn. Shared strings are referenced and repeated short inline
 * strings are interned, so that a large sheet costs little time and memory to read.
 *
 * @param maxCells the most cells that are read. The rows after them are not read and the sheet is truncated.
 * @param maxBytes the estimated memory, in bytes, that the cells of the sheet may take. The rows after this limit is reached are not read and the sheet is truncated.
 * @param lastRow the zero-based index of the last row to read. The rows after it are not read and the sheet is not truncated.
 * @param sharedStringsComplete false when the shared strings were cut at their memory budget. A
 *   cell that refers to a string after the cut ends the sheet, which is then truncated.
 * @param isTextStyle true for the style indexes whose number format is "@", which shows numbers as they were typed
 * @param onRows called with the rows read so far, at [firstBatch] rows and then every [batch] rows
 */
internal class SheetReader(
    private val maxCells: Int,
    private val maxBytes: Long = Long.MAX_VALUE,
    private val lastRow: Int = Int.MAX_VALUE,
    private val sharedStrings: () -> List<String>,
    private val sharedStringsComplete: () -> Boolean = { true },
    private val isTextStyle: (Int) -> Boolean,
    private val firstBatch: Int = 300,
    private val batch: Int = 20_000,
    private val onRows: ((List<XRow?>) -> Unit)? = null,
) : XmlEventHandler {

    val rows = ArrayList<XRow?>()
    val rowHeights = RowFloats()

    /** The characters of wrapped text that may still be laid out to fit rows, kept across partial sheets. */
    var fitCharsLeft = MAX_FIT_CHARS

    /** The rows whose height the user set. Excel does not fit them to their text. */
    val customHeightRows = BitSet()

    /** The heights of rows fitted to their text, kept across partial sheets because a row does not change once it is read. */
    val fitCache = RowFloats()
    val cols = ArrayList<ColSpec>()
    val mergeRefs = ArrayList<String>()
    val links = ArrayList<LinkSpec>()
    var defaultRowHeight: Float? = null
        private set
    var defaultColWidth: Float? = null
        private set
    var baseColWidth: Float? = null
        private set
    var sheetView: XmlNode? = null
        private set
    var pane: XmlNode? = null
        private set

    /** True when a limit stopped the cells. The merges and links after the cells are still read. */
    var truncated = false
        private set
    var maxCol = 0
        private set

    /** The `conditionalFormatting` elements of the sheet, each with its rules. */
    val conditional = ArrayList<XmlNode>()

    /** The elements of the conditional formatting that is read now, from the outermost. */
    private val capture = ArrayList<XmlNode>()
    private var capturedNodes = 0
    private var capturedChars = 0

    /** The memory, in bytes, that the rows read so far take, as estimated from the objects that hold them. */
    var estimatedBytes = 0L
        private set

    private var cellCount = 0
    private var rowIndex = -1
    private var colIndex = -1

    /** The column of the last cell kept in the row. Excel writes the cells of a row in ascending columns. */
    private var lastColInRow = -1
    private var inline: StringBuilder? = null
    private val rowCells = ArrayList<XCell>(32)
    private var cType: String? = null
    private var cStyle = 0
    private var cCol = 0
    private var text: StringBuilder? = null
    private var value: String? = null
    private var inInline = false

    /** Inside `rPh`: the phonetic reading of a string, which Excel does not show in the cell. */
    private var inPhonetic = false
    private var nextReport = firstBatch
    private val interned = HashMap<String, String>()

    /** Reads the worksheet from [input]. A sheet has many more elements than a part that is read into a tree, so `maxXmlNodes` is not applied and [maxCells] and [maxBytes] limit the cells instead. */
    fun read(input: InputStream, limits: PackageLimits = PackageLimits()) {
        try {
            XmlEvents.parse(input, limits.copy(maxXmlNodes = Int.MAX_VALUE), this)
        } catch (e: EndOfRows) {
            Unit
        }
    }

    /**
     * Stops keeping cells. The parse continues, because the merges and the links of the sheet come
     * after its cells, and the rows that were read must keep them. The part size limit bounds the rest of the parse.
     */
    private fun stopCells() {
        truncated = true
        rowCells.clear()
        text = null
        inline = null
    }

    private class EndOfRows : RuntimeException()

    private fun intern(s: String): String {
        if (s.length > MAX_INTERNED_LENGTH || interned.size > MAX_INTERNED) return s
        return interned.getOrPut(s) { s }
    }

    override fun startElement(name: String, attributes: XmlAttributes) {
        if (capture.isNotEmpty() || name == "conditionalFormatting") {
            val node = XmlNode(name, attributes.toMap())
            // The elements after the limit are read but not kept, so that a hostile sheet cannot fill the heap with rules.
            if (capturedNodes++ < MAX_CAPTURED_NODES) {
                if (capture.isEmpty()) conditional.add(node) else capture.last().children.add(node)
                estimatedBytes += CAPTURED_NODE_BYTES
            }
            capture.add(node)
            return
        }
        if (truncated && name in CELL_ELEMENTS) return
        when (name) {
            "row" -> {
                if (cellCount >= maxCells || estimatedBytes >= maxBytes) return stopCells()
                if (rows.size and 0xFF == 0) checkCancelled()
                rowIndex = attributes.value("r")?.toIntOrNull()?.minus(1) ?: (rowIndex + 1)
                if (rowIndex >= MAX_ROWS) return stopCells()
                if (rowIndex > lastRow) throw EndOfRows()
                colIndex = -1
                lastColInRow = -1
                // A damaged row number such as r="0" gives a row before the first, which has no place for a height.
                if (rowIndex >= 0) {
                    if (isTrue(attributes.value("hidden"))) {
                        rowHeights[rowIndex] = 0f
                    } else {
                        attributes.value("ht")?.toFiniteFloatOrNull()?.let { rowHeights[rowIndex] = it.coerceIn(0f, MAX_ROW_HEIGHT_PT) }
                    }
                    if (isTrue(attributes.value("customHeight"))) customHeightRows.set(rowIndex)
                }
                rowCells.clear()
            }

            "c" -> {
                cCol = attributes.value("r")?.let { XlsxWorkbook.colOf(it) } ?: (colIndex + 1)
                colIndex = cCol
                cType = attributes.value("t")
                cStyle = attributes.value("s")?.toIntOrNull() ?: 0
                value = null
            }

            "v" -> text = StringBuilder()
            "is" -> {
                inInline = true
                inline = StringBuilder()
            }

            "rPh" -> inPhonetic = true
            // The runs of an inline string are added to one builder, which stops at the limit of a cell.
            "t" -> if (inInline && !inPhonetic) text = inline
            "col" -> if (cols.size < MAX_COLUMNS) {
                cols.add(
                    ColSpec(
                        min = (attributes.value("min")?.toIntOrNull() ?: 1) - 1,
                        max = (attributes.value("max")?.toIntOrNull() ?: 1) - 1,
                        width = attributes.value("width")?.toFiniteFloatOrNull()?.coerceIn(0f, MAX_COLUMN_WIDTH),
                        hidden = isTrue(attributes.value("hidden")),
                    ),
                )
            }

            "sheetFormatPr" -> {
                defaultRowHeight = attributes.value("defaultRowHeight")?.toFiniteFloatOrNull()?.coerceIn(0f, MAX_ROW_HEIGHT_PT)
                defaultColWidth = attributes.value("defaultColWidth")?.toFiniteFloatOrNull()?.coerceIn(0f, MAX_COLUMN_WIDTH)
                baseColWidth = attributes.value("baseColWidth")?.toFiniteFloatOrNull()?.coerceIn(0f, MAX_COLUMN_WIDTH)
            }

            "sheetView" -> if (sheetView == null) sheetView = XmlNode("sheetView", attributes.toMap())
            "pane" -> if (pane == null) pane = XmlNode("pane", attributes.toMap())
            "mergeCell" -> attributes.value("ref")?.let { if (mergeRefs.size < MAX_MERGES) mergeRefs.add(it) }
            "hyperlink" -> attributes.value("ref")?.let { ref ->
                if (links.size < MAX_LINKS) links.add(LinkSpec(ref, attributes.value("r:id"), attributes.value("location")))
            }
        }
    }

    override fun characters(text: String) {
        if (capture.isNotEmpty()) {
            val node = capture.last()
            // Only formulas, ranges and ids are read from the text of conditional formatting. A formula
            // of Excel has at most MAX_FORMULA_CHARS characters, and all the text of a sheet at most MAX_CAPTURED_CHARS.
            if (capturedNodes <= MAX_CAPTURED_NODES && node.name in CAPTURED_TEXT) {
                val room = min(MAX_FORMULA_CHARS - node.textLength, MAX_CAPTURED_CHARS - capturedChars)
                if (room > 0) {
                    val kept = min(text.length, room)
                    node.appendText(text.substring(0, kept))
                    capturedChars += kept
                    estimatedBytes += 2L * kept
                }
            }
            return
        }
        val builder = this.text ?: return
        // A value longer than a cell can hold is cut, so that one hostile value does not fill the heap.
        if (builder.length < XlsxWorkbook.MAX_CELL_CHARS) builder.append(text, 0, minOf(text.length, XlsxWorkbook.MAX_CELL_CHARS - builder.length))
    }

    override fun endElement(name: String) {
        if (capture.isNotEmpty()) {
            capture.removeAt(capture.size - 1)
            return
        }
        if (truncated && name in CELL_ELEMENTS) return
        when (name) {
            "v" -> {
                value = text?.toString()
                text = null
            }

            "t" -> if (inInline && !inPhonetic) text = null
            "rPh" -> inPhonetic = false
            "is" -> {
                inInline = false
                value = inline?.toString()
                inline = null
            }
            "c" -> endCell()
            "row" -> endRow()
        }
    }

    private fun endCell() {
        val v = value
        val cell = when (cType) {
            "s" -> {
                val index = v?.toIntOrNull()
                val string = index?.let { sharedStrings().getOrNull(it) }
                if (string == null && index != null && index >= 0 && !sharedStringsComplete()) return stopCells()
                XCell.text(cCol, cStyle, string ?: "")
            }

            "inlineStr", "str", "e", "d" -> XCell.text(cCol, cStyle, intern(v ?: ""))
            "b" -> XCell.text(cCol, cStyle, if (v == "1") "TRUE" else "FALSE")
            else -> when {
                v == null -> if (cStyle != 0) XCell.text(cCol, cStyle, "") else null
                isTextStyle(cStyle) -> XCell.text(cCol, cStyle, intern(v))
                else -> v.toFiniteDoubleOrNull()?.let { XCell.number(cCol, cStyle, it) } ?: XCell.text(cCol, cStyle, intern(v))
            }
        }
        if (cell != null && cCol in 0 until MAX_COLUMNS && cCol > lastColInRow) {
            // The limits are also checked for each cell, because one row can hold all the cells of the part, and a check per row then does not stop it.
            if (cellCount >= maxCells || estimatedBytes >= maxBytes) return stopCells()
            lastColInRow = cCol
            rowCells.add(cell)
            cellCount++
            estimatedBytes += ObjectSizes.CELL_BYTES
            // A shared string is in memory once for the whole workbook. Any other text belongs to its cell.
            if (cType != "s") cell.str?.let { if (it.isNotEmpty()) estimatedBytes += ObjectSizes.textBytes(it) }
            if (cCol > maxCol) maxCol = cCol
        }
    }

    private fun endRow() {
        while (rows.size < rowIndex) {
            rows.add(null)
            estimatedBytes += ObjectSizes.REFERENCE_BYTES
        }
        if (rows.size == rowIndex) {
            rows.add(if (rowCells.isEmpty()) null else XRow(rowCells.toTypedArray()))
            estimatedBytes += ObjectSizes.REFERENCE_BYTES + if (rowCells.isEmpty()) 0 else ObjectSizes.ROW_BYTES + ObjectSizes.REFERENCE_BYTES * rowCells.size
        }
        if (onRows != null && rows.size >= nextReport) {
            nextReport = rows.size + batch
            onRows.invoke(rows)
        }
    }

    companion object {
        /** The size of an Excel sheet. A row or column past it is not valid and is not read. */
        const val MAX_ROWS = 1_048_576
        const val MAX_COLUMNS = 16_384

        /** The limits of Excel: a column is at most 255 characters wide and a row at most 409 points high. */
        const val MAX_COLUMN_WIDTH = 255f
        const val MAX_ROW_HEIGHT_PT = 409f

        /** The most characters of wrapped text that are laid out to fit the rows of a sheet. */
        const val MAX_FIT_CHARS = 3_000_000

        private const val MAX_LINKS = 20_000

        /** The elements of conditional formatting that are kept. 2,000 rules with their values take about 20,000 nodes. */
        private const val MAX_CAPTURED_NODES = 100_000

        /** Excel takes a formula of at most 8,192 characters. */
        private const val MAX_FORMULA_CHARS = 8_192
        private const val MAX_CAPTURED_CHARS = 1_000_000

        /** An [XmlNode] of conditional formatting with its map of attributes, in bytes, as estimated. */
        private const val CAPTURED_NODE_BYTES = 200
        // The `id` pairs a data bar with its x14 settings.
        private val CAPTURED_TEXT = setOf("formula", "f", "sqref", "id")
        private const val MAX_MERGES = 200_000

        /** Only short texts repeat often, so only texts of at most [MAX_INTERNED_LENGTH] characters are interned, and the `interned` map must stay small. */
        private const val MAX_INTERNED_LENGTH = 40
        private const val MAX_INTERNED = 100_000

        /** The elements of the cells, which are skipped after a limit stopped the cells. */
        private val CELL_ELEMENTS = setOf("row", "c", "v", "is", "t", "rPh", "f")

        /** True for the xsd:boolean values "1" and "true". */
        private fun isTrue(value: String?) = value == "1" || value == "true"
    }
}
