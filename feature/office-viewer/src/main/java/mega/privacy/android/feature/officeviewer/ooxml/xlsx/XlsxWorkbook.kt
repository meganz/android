package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.OoxmlException
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlPackage
import mega.privacy.android.feature.officeviewer.ooxml.PackageLimits
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.checkCancelled
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.ColorResolver
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.Theme
import mega.privacy.android.feature.officeviewer.ooxml.model.LinkTarget
import mega.privacy.android.feature.officeviewer.ooxml.readingOoxml
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteFloatOrNull
import java.io.Closeable
import java.io.File
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** A visible sheet: its tab name and the part that holds it. [part] is null when the workbook does not say where the sheet is. */
internal data class SheetInfo(val name: String, val part: String?, val isChart: Boolean)

/** The font of a cell style. [sizePt] is in points and [color] is ARGB. */
internal data class XFont(
    val name: String,
    val sizePt: Float,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strike: Boolean,
    val color: Int,
)

/** A border side: the Excel style name ("thin", "medium", "dashed", "double", ...) and the ARGB colour. */
internal data class XBorder(val style: String, val color: Int)

/** A cell style (`xf`) with its font, fill, borders, alignment and number format resolved. [fill] is ARGB. */
internal data class XStyle(
    val font: XFont,
    val fill: Int?,
    val left: XBorder?,
    val right: XBorder?,
    val top: XBorder?,
    val bottom: XBorder?,
    val hAlign: String?,
    val vAlign: String?,
    val wrap: Boolean,
    val indent: Int,
    val numFmtId: Int,
    val numFmtCode: String?,
    /** Degrees counterclockwise, from -90 to 90, or [STACKED] for letters one under the other. */
    val rotation: Int = 0,
) {
    companion object {
        /** Excel's textRotation for text whose letters stand one under the other. */
        const val STACKED = 255

        /** Maps Excel's `textRotation` to [rotation]: 0 to 90 is that many degrees counterclockwise, 91 to 180 is (value - 90) degrees clockwise, 255 is [STACKED] and other values are 0. */
        fun rotationOf(textRotation: Int?): Int = when (textRotation) {
            null -> 0
            in 0..90 -> textRotation
            in 91..180 -> -(textRotation - 90)
            STACKED -> STACKED
            else -> 0
        }
    }
}

/**
 * An XLSX workbook: its sheet list, theme, cell styles and shared strings. These are read once,
 * when the workbook opens, except the shared strings, which are read when they are first used.
 * Each sheet is read when it is asked for ([readSheet]).
 *
 * @param maxDigitWidthPx the width of the widest digit of the default font, in pixels of 96 dpi.
 *   Excel uses it to turn column widths in characters into pixels (7 for Calibri 11).
 * @param measureWrapped the height in points of a text wrapped in a column of the width in points,
 *   with a style. Null leaves the rows at their height in the file.
 */
internal class XlsxWorkbook private constructor(
    private val pkg: OoxmlPackage,
    private val maxDigitWidthPx: Float,
    private val measureWrapped: ((text: String, style: XStyle, widthPt: Float) -> Float)?,
) : Closeable {

    private val workbookPart = pkg.mainPart
    private val workbook = pkg.readXml(workbookPart)
    val theme = pkg.targetByType(workbookPart, "theme").let { part -> Theme(pkg.readOptionalXml(part), part) }
    val date1904 = isTrue(workbook.child("workbookPr")?.attr("date1904"))
    val sheets: List<SheetInfo>

    /** The index in [sheets] of the sheet that Excel shows first. An `activeTab` past the last sheet selects the last sheet, and a hidden active sheet selects the first visible sheet. */
    val activeSheet: Int
    val styles: List<XStyle>
    private val indexedColors: List<Int>

    /** The differential formats of the stylesheet, which conditional formats and table styles refer to by index. */
    private val dxfs: List<Dxf>
    private val tableStyleNodes: Map<String, XmlNode>
    private val tableStyles = HashMap<String, TableStyle?>()

    /** The names of the people who wrote threaded comments, by their id. */
    private val persons: Map<String, String> by lazy {
        pkg.readOptionalXml(pkg.targetByType(workbookPart, "person"))?.children("person").orEmpty().asSequence().take(MAX_COMMENTS)
            .mapNotNull { person -> person.attr("id")?.let { id -> person.attr("displayName")?.let { id to it.take(MAX_NAME_CHARS) } } }.toMap()
    }

    /** The shared strings, which may take half of the memory budget of a sheet, so that the cells of the sheet get the rest. */
    private val sharedStringTable: SharedStringsReader by lazy {
        val reader = SharedStringsReader(maxBytes = sheetBytesBudget() / 2, maxChars = MAX_CELL_CHARS)
        pkg.targetByType(workbookPart, "sharedStrings")?.let { part -> readingOoxml(part) { pkg.open(part).use { reader.read(it, pkg.limits) } } }
        reader
    }

    /** The texts of the text cells, by their index in the shared strings part. */
    val sharedStrings: List<String> get() = sharedStringTable.strings

    /** False when the shared strings did not fit in their memory budget and the last ones were not read. */
    val sharedStringsComplete: Boolean get() = !sharedStringTable.truncated

    /** The memory, as estimated, that the shared strings take. */
    val sharedStringsBytes: Long get() = sharedStringTable.estimatedBytes

    init {
        if (workbook.name != "workbook") throw OoxmlException.NotAPackage("the main part is not a workbook")
        val allSheets = workbook.child("sheets")?.children("sheet").orEmpty()
        val visible = allSheets.filter { it.attr("state") != "hidden" && it.attr("state") != "veryHidden" }
        // Excel cannot save a workbook without a visible sheet, so such a workbook is damaged and the viewer has no sheet to show.
        if (visible.isEmpty()) throw OoxmlException.Malformed(workbookPart)
        // If two relationships have the same id, use the first one, as `OoxmlPackage.relationship` does.
        // `associateBy` keeps the last entry, so the list is reversed first.
        val relationshipsById = pkg.relationships(workbookPart).asReversed().associateBy { it.id }
        sheets = visible.map { sheet ->
            val relationship = sheet.attr("r:id")?.let { relationshipsById[it] }?.takeUnless { it.isExternal }
            SheetInfo(
                name = sheet.attr("name").orEmpty(),
                part = relationship?.let { pkg.resolve(workbookPart, it.target) },
                isChart = relationship?.typeName == "chartsheet",
            )
        }
        // The active tab is an index into all sheets, the hidden ones included.
        val activeTab = (workbook.path("bookViews", "workbookView")?.intAttr("activeTab") ?: 0).coerceIn(0, (allSheets.size - 1).coerceAtLeast(0))
        activeSheet = visible.indexOf(allSheets.getOrNull(activeTab)).coerceAtLeast(0)
        // A damaged styles part leaves the cells readable in the default style, as Excel does when it repairs a file.
        val stylesXml = pkg.readOptionalXml(pkg.targetByType(workbookPart, "styles"))
        // A damaged entry keeps its place, so that the indexes of the entries after it do not change.
        indexedColors = stylesXml?.path("colors", "indexedColors")?.children("rgbColor")
            ?.mapIndexed { i, entry -> argb(entry.attr("rgb")) ?: DEFAULT_INDEXED.getOrElse(i) { BLACK } }
            ?.takeIf { it.isNotEmpty() } ?: DEFAULT_INDEXED
        styles = readStyles(stylesXml)
        dxfs = stylesXml?.child("dxfs")?.children("dxf").orEmpty().map(::readDxf)
        // A pivot table style formats pivot tables, which the viewer shows as plain cells.
        tableStyleNodes = stylesXml?.child("tableStyles")?.children("tableStyle").orEmpty().filter { it.attr("pivot") != "1" }
            .associateBy { it.attr("name").orEmpty() }
    }

    override fun close() = pkg.close()

    private fun readDxf(dxf: XmlNode): Dxf {
        val font = dxf.child("font")
        val pattern = dxf.path("fill", "patternFill")
        val border = dxf.child("border")
        fun side(name: String): XBorder? {
            val side = border?.child(name) ?: return null
            val style = side.attr("style")?.takeIf { it != "none" } ?: return null
            return XBorder(style, color(side.child("color"), BLACK) ?: BLACK)
        }
        return Dxf(
            // In a differential format the background colour is the fill colour.
            fill = color(pattern?.child("bgColor"), null) ?: color(pattern?.child("fgColor"), null),
            fontColor = color(font?.child("color"), null),
            bold = font?.child("b")?.boolVal() == true,
            italic = font?.child("i")?.boolVal() == true,
            borders = border?.let {
                DxfBorders(side("left") ?: side("start"), side("right") ?: side("end"), side("top"), side("bottom"), side("vertical"), side("horizontal"))
            },
        )
    }

    /** The table style [name]: one that the workbook defines, or a built-in one in the theme colours of the workbook. */
    private fun tableStyle(name: String): TableStyle? = synchronized(tableStyles) {
        tableStyles.getOrPut(name) { tableStyleNodes[name]?.let { TableStyle.read(it, dxfs) } ?: TableStyle.builtin(name, ::readDxf) }
    }

    /**
     * A SpreadsheetML colour element (`color`, `fgColor`, `bgColor`): an ARGB value, a theme colour
     * or an indexed colour, changed by its tint. Returns [default] for an automatic colour and for
     * an element that does not give a colour.
     */
    fun color(node: XmlNode?, default: Int?): Int? {
        node ?: return default
        if (isTrue(node.attr("auto"))) return default
        var color = argb(node.attr("rgb"))
            ?: node.intAttr("theme")?.let { index -> THEME_COLORS.getOrNull(index)?.let { theme.colors[it] } }
            ?: node.intAttr("indexed")?.let { index -> if (index == SYSTEM_FOREGROUND) default else indexedColors.getOrNull(index) ?: default }
            ?: return default
        node.attr("tint")?.toFiniteFloatOrNull()?.coerceIn(-1f, 1f)?.takeIf { it != 0f }?.let { tint ->
            // Excel applies the tint to the HSL lightness (`hsl[2]`): a negative tint darkens the colour, and a positive tint lightens it towards white.
            val hsl = ColorResolver.argbToHsl(color)
            hsl[2] = if (tint < 0) hsl[2] * (1 + tint) else hsl[2] * (1 - tint) + tint
            color = (color and ALPHA_MASK) or (ColorResolver.hslToArgb(hsl[0], hsl[1], hsl[2]) and RGB_MASK)
        }
        return color
    }

    private fun readStyles(root: XmlNode?): List<XStyle> {
        val numFmts = root?.child("numFmts")?.children("numFmt").orEmpty().associate { (it.intAttr("numFmtId") ?: -1) to it.attr("formatCode") }
        val fonts = root?.child("fonts")?.children("font").orEmpty().map { font ->
            XFont(
                name = font.child("name")?.attr("val") ?: theme.minorFont,
                sizePt = font.child("sz")?.attr("val")?.toFiniteFloatOrNull()?.coerceIn(MIN_FONT_SIZE_PT, MAX_FONT_SIZE_PT) ?: DEFAULT_FONT_SIZE_PT,
                bold = font.child("b")?.boolVal() == true,
                italic = font.child("i")?.boolVal() == true,
                underline = font.child("u")?.let { it.attr("val") != "none" } == true,
                strike = font.child("strike")?.boolVal() == true,
                color = color(font.child("color"), BLACK) ?: BLACK,
            )
        }
        val defaultFont = fonts.firstOrNull() ?: XFont(theme.minorFont, DEFAULT_FONT_SIZE_PT, false, false, false, false, BLACK)
        val fills = root?.child("fills")?.children("fill").orEmpty().map { fill ->
            val pattern = fill.child("patternFill")
            val type = pattern?.attr("patternType")
            when {
                // Every pattern fill takes its pattern colour (`fgColor`), because a style keeps only one fill colour. A solid fill without `fgColor` takes `bgColor`.
                pattern != null && type != null && type != "none" -> color(pattern.child("fgColor"), null) ?: if (type == "solid") color(pattern.child("bgColor"), null) else null
                else -> fill.child("gradientFill")?.firstDescendant("color")?.let { color(it, null) }
            }
        }
        val borders = root?.child("borders")?.children("border").orEmpty().map { border ->
            fun side(name: String): XBorder? {
                val side = border.child(name) ?: return null
                val style = side.attr("style")?.takeIf { it != "none" } ?: return null
                return XBorder(style, color(side.child("color"), BLACK) ?: BLACK)
            }
            arrayOf(side("left") ?: side("start"), side("right") ?: side("end"), side("top"), side("bottom"))
        }
        return root?.child("cellXfs")?.children("xf").orEmpty().map { xf ->
            val border = borders.getOrNull(xf.intAttr("borderId") ?: 0)
            val alignment = xf.child("alignment")
            val formatId = xf.intAttr("numFmtId") ?: 0
            XStyle(
                font = fonts.getOrNull(xf.intAttr("fontId") ?: 0) ?: defaultFont,
                fill = fills.getOrNull(xf.intAttr("fillId") ?: 0),
                left = border?.get(0),
                right = border?.get(1),
                top = border?.get(2),
                bottom = border?.get(3),
                hAlign = alignment?.attr("horizontal"),
                vAlign = alignment?.attr("vertical"),
                wrap = isTrue(alignment?.attr("wrapText")),
                indent = (alignment?.intAttr("indent") ?: 0).coerceIn(0, MAX_INDENT),
                numFmtId = formatId,
                numFmtCode = numFmts[formatId],
                rotation = XStyle.rotationOf(alignment?.intAttr("textRotation")),
            )
        }.ifEmpty { listOf(XStyle(defaultFont, null, null, null, null, null, null, null, false, 0, 0, null)) }
    }

    /**
     * Returns a new [NumberFormatter] for one thread. It caches parsed codes in maps that are not
     * synchronized, so each renderer must create its own.
     *
     * @param locale the region of the device, because Excel uses the region of the computer. It must
     *   come from the system configuration (`Resources.getSystem().configuration.locales[0]`),
     *   because the app sets the default locale to its own language, which can be a language other
     *   than the region of the device.
     */
    fun newFormatter(locale: Locale) = NumberFormatter(date1904, locale)

    /** The text and colour that [cell] shows: its text, or its number in the number format of its style. */
    fun display(cell: XCell, formatter: NumberFormatter): Formatted {
        val text = cell.str
        if (text != null) return Formatted(text)
        val style = styles.getOrElse(cell.style) { styles[0] }
        return formatter.format(cell.num, style.numFmtId, style.numFmtCode)
    }

    /**
     * Reads sheet [index], or returns null for an index that is not a sheet and for a sheet that
     * this reader does not show (a chart sheet, or a sheet whose part the workbook does not name).
     *
     * With [onPartial], the sheet is also delivered while it loads: after the first rows, then in
     * batches, so that a viewer can show the top of a large sheet at once. A partial sheet has no
     * merges and no links. The rows after [maxCells] cells, or after [maxBytes] of memory for the
     * cells, are not read, and the sheet is then truncated. Without [maxBytes], the cells get what
     * the memory budget of a sheet leaves after the shared strings.
     *
     * @throws mega.privacy.android.feature.officeviewer.ooxml.OoxmlException when the sheet cannot be read
     */
    fun readSheet(index: Int, maxCells: Int = MAX_CELLS, maxBytes: Long? = null, onPartial: ((XlsxSheet) -> Unit)? = null): XlsxSheet? {
        val info = sheets.getOrNull(index) ?: return null
        val part = info.part?.takeUnless { info.isChart } ?: return null
        return readingOoxml(part) { readSheetContent(part, maxCells, maxBytes ?: sheetCellsBudget(), onPartial) }
    }

    /** The memory, in bytes, that the cells of one sheet may take after the shared strings, which stay in memory with every sheet. */
    private fun sheetCellsBudget(): Long = (sheetBytesBudget() - sharedStringsBytes).coerceAtLeast(0)

    private fun readSheetContent(part: String, maxCells: Int, maxBytes: Long, onPartial: ((XlsxSheet) -> Unit)?): XlsxSheet {
        val textStyles = BooleanArray(styles.size) { styles[it].numFmtId == TEXT_FORMAT_ID || styles[it].numFmtCode == "@" }
        lateinit var reader: SheetReader
        reader = SheetReader(
            maxCells = maxCells,
            maxBytes = maxBytes,
            sharedStrings = { sharedStrings },
            sharedStringsComplete = { sharedStringsComplete },
            isTextStyle = { it in textStyles.indices && textStyles[it] },
            // The partial sheet is built on this thread before the next row is read, and build copies the rows, so the list is not copied here.
            onRows = onPartial?.let { callback -> { rows -> callback(build(reader, rows, MergeIndex(emptyList()), emptyMap())) } },
        )
        pkg.open(part).use { reader.read(it, pkg.limits) }
        val merges = MergeIndex(reader.mergeRefs.mapNotNull(::rangeOf))
        val tables = tablesOf(part)
        val overlays = if (tables.isEmpty() && reader.conditional.isEmpty()) null else SheetOverlays(reader.rows, tables, reader.conditional, dxfs) { color(it, null) }
        return build(reader, reader.rows, merges, linksOf(part, reader.links), overlays, commentsOf(part))
    }

    /** The tables ("Format as Table") of a sheet with their styles. A damaged table part leaves the rest of the sheet readable. */
    private fun tablesOf(part: String): List<TableFormat> =
        pkg.relationships(part).asSequence().filter { it.typeName == "table" && !it.isExternal }.take(MAX_TABLES).mapNotNull { relationship ->
            val table = pkg.readOptionalXml(pkg.resolve(part, relationship.target)) ?: return@mapNotNull null
            val styleInfo = table.child("tableStyleInfo") ?: return@mapNotNull null
            val style = styleInfo.attr("name")?.let(::tableStyle) ?: return@mapNotNull null
            val range = table.attr("ref")?.let(::rangeOf) ?: return@mapNotNull null
            val rows = range.r2 - range.r1 + 1
            TableFormat(
                range = range,
                headerRows = (table.intAttr("headerRowCount") ?: 1).coerceIn(0, rows),
                totalRows = (table.intAttr("totalsRowCount") ?: 0).coerceIn(0, rows),
                style = style,
                firstColumn = isTrue(styleInfo.attr("showFirstColumn")),
                lastColumn = isTrue(styleInfo.attr("showLastColumn")),
                rowStripes = isTrue(styleInfo.attr("showRowStripes")),
                columnStripes = isTrue(styleInfo.attr("showColumnStripes")),
            )
        }.toList()

    /**
     * The comments of a sheet by cell key. A threaded comment also has a plain comment, which only
     * tells an older Excel to update, so the thread with its replies and the names of their writers
     * is shown in its place. A damaged comments part leaves the rest of the sheet readable.
     */
    private fun commentsOf(part: String): Map<Long, String> {
        val comments = HashMap<Long, String>()
        pkg.readOptionalXml(pkg.targetByType(part, "comments"))?.child("commentList")?.children("comment")?.forEach { comment ->
            if (comments.size >= MAX_COMMENTS) return@forEach
            val key = cellKey(comment.attr("ref")) ?: return@forEach
            val text = comment.child("text")?.let(::richText)?.trim().orEmpty()
            if (text.isNotEmpty()) comments[key] = text
        }
        val threads = LinkedHashMap<Long, StringBuilder>()
        pkg.readOptionalXml(pkg.targetByType(part, "threadedComment"))?.children("threadedComment")?.forEach { comment ->
            val key = cellKey(comment.attr("ref")) ?: return@forEach
            val text = comment.child("text")?.text?.trim().orEmpty()
            if (text.isEmpty()) return@forEach
            // A thread replaces the plain comment of its cell, so only a thread on a new cell counts against the limit.
            val thread = threads[key]
                ?: if (key in comments || comments.size + threads.size < MAX_COMMENTS) StringBuilder().also { threads[key] = it } else return@forEach
            val reply = StringBuilder()
            if (thread.isNotEmpty()) reply.append('\n')
            persons[comment.attr("personId")]?.let { reply.append(it).append(": ") }
            reply.append(text)
            val room = MAX_CELL_CHARS - thread.length
            if (room > 0) thread.append(reply, 0, min(reply.length, room))
        }
        for ((key, thread) in threads) comments[key] = thread.toString()
        return comments
    }

    /** The text of a rich text element (`text` of a comment): its `t`, or the `t` of its runs one after the other, cut at the limit of a cell. */
    private fun richText(node: XmlNode): String {
        node.child("t")?.let { return SharedStringsReader.decode(it.text.take(MAX_CELL_CHARS)) }
        val out = StringBuilder()
        for (run in node.children("r")) {
            if (out.length >= MAX_CELL_CHARS) break
            val text = run.child("t")?.text.orEmpty()
            out.append(text, 0, min(text.length, MAX_CELL_CHARS - out.length))
        }
        return SharedStringsReader.decode(out.toString())
    }

    private fun cellKey(ref: String?): Long? {
        ref ?: return null
        val r = rowOf(ref)
        val c = colOf(ref)
        if (r !in 0 until SheetReader.MAX_ROWS || c !in 0 until SheetReader.MAX_COLUMNS) return null
        return XlsxSheet.key(r, c)
    }

    /**
     * The targets of the links of a sheet, by cell. The cells after the first [MAX_LINK_CELLS] cells
     * of all links are left out, also when the ranges of the links cover the same cells.
     */
    private fun linksOf(part: String, specs: List<LinkSpec>): Map<Long, LinkTarget> {
        val links = HashMap<Long, LinkTarget>()
        if (specs.isEmpty()) return links
        val relationshipsById = pkg.relationships(part).asReversed().associateBy { it.id }
        var visited = 0
        for (spec in specs) {
            val target = spec.relationshipId?.let { relationshipsById[it] }?.takeIf { it.isExternal }?.let { LinkTarget.Url(it.target) }
                ?: spec.location?.let(::cellTarget)
                ?: continue
            val range = rangeOf(spec.ref) ?: continue
            for (r in range.r1..range.r2) {
                for (c in range.c1..range.c2) {
                    if (++visited > MAX_LINK_CELLS) return links
                    links.putIfAbsent(XlsxSheet.key(r, c), target)
                }
            }
        }
        return links
    }

    private fun build(
        reader: SheetReader,
        rowsIn: List<XRow?>,
        mergeIndex: MergeIndex,
        links: Map<Long, LinkTarget>,
        overlays: SheetOverlays? = null,
        comments: Map<Long, String> = emptyMap(),
    ): XlsxSheet {
        val merges = mergeIndex.merges
        val mdw = maxDigitWidthPx
        fun charsToPt(width: Float): Float {
            // Excel: pixels = trunc(((256 * width + trunc(128 / mdw)) / 256) * mdw), in pixels of 96 dpi, which are 0.75 points.
            val px = floor(((256 * width + floor(128 / mdw)) / 256) * mdw)
            return px * PT_PER_PX
        }
        val defaultRowHeight = reader.defaultRowHeight ?: DEFAULT_ROW_HEIGHT_PT
        // Without `defaultColWidth`, Excel sets the default column width to `baseColWidth` digits plus the padding, rounded up to a multiple of 8 pixels.
        val defaultColWidthPt = reader.defaultColWidth?.let { charsToPt(it) }
            ?: (ceil(((reader.baseColWidth ?: DEFAULT_BASE_COLUMN_WIDTH) * mdw + COLUMN_PADDING_PX) / DEFAULT_WIDTH_STEP_PX) * DEFAULT_WIDTH_STEP_PX * PT_PER_PX)
        var maxCol = reader.maxCol
        merges.forEach { maxCol = max(maxCol, it.c2) }
        val lastRow = max(rowsIn.size - 1, merges.maxOfOrNull { it.r2 } ?: 0)
        val rightToLeft = isTrue(reader.sheetView?.attr("rightToLeft"))
        // A sheet from right to left is shown from its right edge, so it is made wide enough to fill a screen to the left of its last column.
        val columnCount = max(maxCol + 2, if (rightToLeft) MIN_RIGHT_TO_LEFT_COLUMNS else 0).coerceAtMost(SheetReader.MAX_COLUMNS)
        val rowCount = (lastRow + 2).coerceAtMost(SheetReader.MAX_ROWS)
        val colWidths = FloatArray(columnCount) { defaultColWidthPt }
        // When two `col` elements set the same column, the later one sets its width, as in Excel.
        for (spec in reader.cols) {
            val from = spec.min.coerceAtLeast(0)
            val to = min(spec.max, columnCount - 1)
            if (from > to) continue
            colWidths.fill(if (spec.hidden) 0f else spec.width?.let { charsToPt(it) } ?: defaultColWidthPt, from, to + 1)
        }
        val colLeft = FloatArray(columnCount + 1)
        for (i in 0 until columnCount) colLeft[i + 1] = colLeft[i] + colWidths[i]
        fitRows(reader, rowsIn, mergeIndex, colWidths)
        val rowTop = FloatArray(rowCount + 1)
        for (i in 0 until rowCount) {
            val base = reader.rowHeights[i] ?: defaultRowHeight
            val fitted = reader.fitCache[i] ?: 0f
            rowTop[i + 1] = rowTop[i] + if (base > 0f && !reader.customHeightRows[i]) max(base, fitted) else base
        }
        val rows = arrayOfNulls<XRow>(rowCount)
        for (i in 0 until min(rowsIn.size, rowCount)) rows[i] = rowsIn[i]
        val pane = reader.pane?.takeIf { it.attr("state") == "frozen" || it.attr("state") == "frozenSplit" }
        return XlsxSheet(
            rows = rows,
            columnCount = columnCount,
            colLeft = colLeft,
            rowTop = rowTop,
            mergeIndex = mergeIndex,
            frozenRows = (pane?.attr("ySplit")?.toFiniteFloatOrNull()?.toInt() ?: 0).coerceIn(0, rowCount),
            // Frozen columns of a sheet that goes from right to left must stay at the right edge, and the viewer does not support that, so the columns scroll with the sheet.
            frozenCols = if (rightToLeft) 0 else (pane?.attr("xSplit")?.toFiniteFloatOrNull()?.toInt() ?: 0).coerceIn(0, columnCount),
            showGridLines = reader.sheetView?.attr("showGridLines").let { it != "0" && it != "false" },
            truncated = reader.truncated,
            links = links,
            overlays = overlays,
            comments = comments,
            rightToLeft = rightToLeft,
        )
    }

    /** Makes the rows without a custom height high enough for their wrapped text, as Excel lays them out when it opens a file. */
    private fun fitRows(reader: SheetReader, rowsIn: List<XRow?>, mergeIndex: MergeIndex, colWidths: FloatArray) {
        val measure = measureWrapped ?: return
        val merges = mergeIndex.merges
        // A merged cell does not make its row higher in Excel, so the heights of the rows of a merge are
        // removed from `fitCache`, and the rows are fitted again without the merged cell. Each row is removed
        // once, also when many merges cover the same rows.
        var nextRow = 0
        for (merge in merges.sortedBy { it.r1 }) {
            val to = min(merge.r2, rowsIn.size - 1)
            for (r in max(merge.r1, nextRow)..to) reader.fitCache.remove(r)
            nextRow = max(nextRow, to + 1)
        }
        // Each measured cell is a text layout. A sheet lays out at most `SheetReader.MAX_FIT_CHARS` characters,
        // and the rows after that limit keep their height. A short text costs at least MIN_FIT_CHARS, because each layout has a fixed cost.
        for ((r, row) in rowsIn.withIndex()) {
            if (r and 0xFF == 0) checkCancelled()
            if (row == null || reader.customHeightRows[r] || reader.fitCache.containsKey(r)) continue
            var height = 0f
            for (cell in row.cells) {
                val style = styles.getOrElse(cell.style) { styles[0] }
                // A number is not wrapped, because it shows #### when it does not fit, so it does not make its row higher.
                val text = cell.str?.take(MAX_FIT_CELL_CHARS)
                if (!style.wrap || text.isNullOrEmpty() || reader.fitCharsLeft <= 0) continue
                if (merges.isNotEmpty() && mergeIndex.mergeOf(r, cell.col) != null) continue
                reader.fitCharsLeft -= max(text.length, MIN_FIT_CHARS)
                val measured = measure(text, style, colWidths.getOrElse(cell.col) { colWidths.lastOrNull() ?: 0f })
                if (measured.isFinite()) height = max(height, measured.coerceIn(0f, SheetReader.MAX_ROW_HEIGHT_PT))
            }
            reader.fitCache[r] = height
        }
    }

    companion object {
        /** The most cells read from one sheet. The rows after them are left out and the sheet is marked truncated. */
        const val MAX_CELLS = 2_000_000

        /** The column from 0 of a cell reference such as "B7" or "$AB$12", or -1 when it has no valid column. */
        fun colOf(ref: String): Int {
            var n = 0
            var letters = 0
            for (ch in ref) {
                if (ch == '$' && letters == 0) continue
                if (ch !in 'A'..'Z' && ch !in 'a'..'z') break
                if (++letters > MAX_COLUMN_LETTERS) return -1
                n = n * 26 + (ch.uppercaseChar() - 'A' + 1)
            }
            return n - 1
        }

        /** The row from 0 of a cell reference such as "B7" or "$AB$12", or -1 when it has no valid row. */
        fun rowOf(ref: String): Int {
            val digits = ref.dropWhile { it.isLetter() || it == '$' }
            if (digits.isEmpty() || digits.length > MAX_ROW_DIGITS || !digits.all { it in '0'..'9' }) return -1
            return digits.toInt() - 1
        }

        /** The letters of a column from 0: "A" to "Z", then "AA". */
        fun colName(column: Int): String {
            val letters = StringBuilder()
            var n = column + 1
            while (n > 0) {
                letters.insert(0, 'A' + (n - 1) % 26)
                n = (n - 1) / 26
            }
            return letters.toString()
        }

        /** The cells of a reference such as "B2:D5" or "C3", or null when it is not a valid range of an Excel sheet. */
        fun rangeOf(ref: String): CellRange? {
            val first = ref.substringBefore(':')
            val last = ref.substringAfter(':', first)
            val r1 = rowOf(first)
            val c1 = colOf(first)
            val r2 = rowOf(last)
            val c2 = colOf(last)
            if (minOf(r1, c1, r2, c2) < 0 || max(r1, r2) >= SheetReader.MAX_ROWS || max(c1, c2) >= SheetReader.MAX_COLUMNS) return null
            return CellRange(min(r1, r2), min(c1, c2), max(r1, r2), max(c1, c2))
        }

        /** The cell that a link location such as `'Sheet 2'!B7` or `B7` names, or null for a defined name. */
        fun cellTarget(location: String): LinkTarget.Cell? {
            val bang = location.lastIndexOf('!')
            val sheet = if (bang < 0) null else location.substring(0, bang).trim().removeSurrounding("'").replace("''", "'")
            val reference = location.substring(bang + 1).trim()
            if (!CELL_REFERENCE.matches(reference)) return null
            return LinkTarget.Cell(sheet, reference.substringBefore(':').replace("$", "").uppercase())
        }

        /** Excel keeps at most this many characters in a cell. Longer text in a file is cut here. */
        const val MAX_CELL_CHARS = 32_767

        /**
         * The memory that the content of one sheet may take: a share of the heap of the app, so that
         * a sheet with long texts is cut before it fills the heap. A heap of 192 MB gives 77 MB.
         */
        fun sheetBytesBudget(): Long = (Runtime.getRuntime().maxMemory() * SHEET_HEAP_SHARE).toLong()

        /** Opens [file]. The package is closed again when its content cannot be read. */
        fun open(
            file: File,
            limits: PackageLimits = PackageLimits(),
            maxDigitWidthPx: Float = DEFAULT_MAX_DIGIT_WIDTH_PX,
            measureWrapped: ((text: String, style: XStyle, widthPt: Float) -> Float)? = null,
        ): XlsxWorkbook {
            require(maxDigitWidthPx > 0f && maxDigitWidthPx.isFinite()) { "maxDigitWidthPx must be a positive number" }
            val pkg = OoxmlPackage.open(file, limits)
            try {
                return readingOoxml { XlsxWorkbook(pkg, maxDigitWidthPx, measureWrapped) }
            } catch (e: Throwable) {
                runCatching { pkg.close() }
                throw e
            }
        }

        /** An `rgb` value, AARRGGBB or RRGGBB. The colour is always opaque, because Excel ignores the alpha. */
        private fun argb(hex: String?): Int? {
            if (hex == null || (hex.length != 8 && hex.length != 6) || !hex.all { it.isHexDigit() }) return null
            return hex.toLong(16).toInt() or ALPHA_MASK
        }

        private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

        /** True for the xsd:boolean values "1" and "true". */
        private fun isTrue(value: String?) = value == "1" || value == "true"

        private const val SHEET_HEAP_SHARE = 0.4
        private const val MAX_TABLES = 1_000
        private const val MAX_COMMENTS = 50_000
        private const val MAX_NAME_CHARS = 256
        private const val TEXT_FORMAT_ID = 49
        private const val MAX_LINK_CELLS = 50_000
        private const val MIN_RIGHT_TO_LEFT_COLUMNS = 26
        private const val MAX_COLUMN_LETTERS = 3
        private const val MAX_ROW_DIGITS = 7
        private const val PT_PER_PX = 0.75f

        /** Excel's defaults: rows of 15 pt, and columns of 8 characters with 5 pixels of padding. */
        private const val DEFAULT_ROW_HEIGHT_PT = 15f
        private const val DEFAULT_BASE_COLUMN_WIDTH = 8f
        private const val COLUMN_PADDING_PX = 5f

        /** The most characters of one cell that are laid out to fit its row, and the least that one layout costs. */
        private const val MAX_FIT_CELL_CHARS = 8_192
        private const val MIN_FIT_CHARS = 16
        private const val DEFAULT_WIDTH_STEP_PX = 8f
        private val CELL_REFERENCE = Regex("\\$?[A-Za-z]{1,3}\\$?\\d{1,7}(:\\$?[A-Za-z]{1,3}\\$?\\d{1,7})?")

        /** The widest digit of Calibri 11, the default font of Excel, in pixels of 96 dpi. */
        private const val DEFAULT_MAX_DIGIT_WIDTH_PX = 7f
        private const val BLACK = 0xFF000000.toInt()
        private const val ALPHA_MASK = 0xFF000000.toInt()
        private const val RGB_MASK = 0xFFFFFF

        /** The indexed colour that means the system foreground colour, for which [color] returns its `default`. */
        private const val SYSTEM_FOREGROUND = 64

        // The limits of Excel, except the default font size. A value outside them can only come from a damaged or hostile file.
        private const val MIN_FONT_SIZE_PT = 1f
        private const val MAX_FONT_SIZE_PT = 409f
        private const val DEFAULT_FONT_SIZE_PT = 11f
        private const val MAX_INDENT = 250

        /** SpreadsheetML theme colour indexes swap the dark and light colour in each of the first two pairs of the theme colours: 0 is lt1, 1 is dk1, 2 is lt2 and 3 is dk2. */
        private val THEME_COLORS = listOf("lt1", "dk1", "lt2", "dk2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink")

        /** The colour palette of Excel 97, which a file uses when it does not define its own. */
        private val DEFAULT_INDEXED: List<Int> = listOf(
            0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0xFF00FF, 0x00FFFF,
            0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0xFF00FF, 0x00FFFF,
            0x800000, 0x008000, 0x000080, 0x808000, 0x800080, 0x008080, 0xC0C0C0, 0x808080,
            0x9999FF, 0x993366, 0xFFFFCC, 0xCCFFFF, 0x660066, 0xFF8080, 0x0066CC, 0xCCCCFF,
            0x000080, 0xFF00FF, 0xFFFF00, 0x00FFFF, 0x800080, 0x800000, 0x008080, 0x0000FF,
            0x00CCFF, 0xCCFFFF, 0xCCFFCC, 0xFFFF99, 0x99CCFF, 0xFF99CC, 0xCC99FF, 0xFFCC99,
            0x3366FF, 0x33CCCC, 0x99CC00, 0xFFCC00, 0xFF9900, 0xFF6600, 0x666699, 0x969696,
            0x003366, 0x339966, 0x003300, 0x333300, 0x993300, 0x993366, 0x333399, 0x333333,
        ).map { it or ALPHA_MASK }
    }
}
