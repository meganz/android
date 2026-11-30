package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteDoubleOrNull
import timber.log.Timber
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Formatting that a cell gets from outside its own style: from the table it is in ("Format as
 * Table") and from conditional formatting. A table style lies under the cell's style, and
 * conditional formatting lies over it.
 *
 * @property tableFill the fill of the table style, used when the cell has no fill of its own
 * @property tableText the text colour of the table style, used when the cell's font has the default colour
 * @property fill the fill of conditional formatting (a matching rule or a colour scale), which replaces the cell's fill
 * @property bar the length of a data bar from 0 to 1 of the cell width, or -1 for none
 * @property icon the icon of an icon set: position [icon] of [iconCount], from the lowest values to the highest, or -1 for none
 * @property iconSet the name of the icon set, such as "3TrafficLights1"
 * @property showValue false when a data bar or an icon set hides the value of the cell
 */
internal class Overlay(
    val tableFill: Int?,
    val tableText: Int?,
    val fill: Int?,
    val textColor: Int?,
    val bold: Boolean,
    val italic: Boolean,
    val top: XBorder?,
    val bottom: XBorder?,
    val left: XBorder?,
    val right: XBorder?,
    val bar: Float,
    val barColor: Int,
    val icon: Int,
    val iconCount: Int,
    val iconSet: String?,
    val showValue: Boolean,
)

/** A differential format (`dxf`) of the stylesheet: only what a conditional format or a table style changes. */
internal class Dxf(val fill: Int?, val fontColor: Int?, val bold: Boolean, val italic: Boolean, val borders: DxfBorders? = null)

/**
 * The borders of a differential format. For a range of cells, [left], [right], [top] and
 * [bottom] are the outside edges of the range, and [vertical] and [horizontal] the lines inside it.
 */
internal class DxfBorders(val left: XBorder?, val right: XBorder?, val top: XBorder?, val bottom: XBorder?, val vertical: XBorder?, val horizontal: XBorder?)

/** A table of the sheet with the parts of its style switched on. */
internal class TableFormat(
    val range: CellRange,
    val headerRows: Int,
    val totalRows: Int,
    val style: TableStyle,
    val firstColumn: Boolean,
    val lastColumn: Boolean,
    val rowStripes: Boolean,
    val columnStripes: Boolean,
)

/**
 * A table style: a differential format for each part of a table ([PARTS]). The 60 built-in
 * styles come from the definitions of the standard, bundled as a resource, and a workbook can
 * define its own in its stylesheet.
 */
internal class TableStyle(private val parts: Map<String, Part>) {

    /** The format of one part. A stripe is [size] rows or columns wide. */
    class Part(val dxf: Dxf, val size: Int)

    fun part(type: String): Part? = parts[type]

    companion object {
        /**
         * The parts of a table in the order they are applied: a later part lies over an earlier
         * one, so the header row wins over a column stripe.
         */
        val PARTS = listOf(
            "wholeTable", "firstColumnStripe", "secondColumnStripe", "firstRowStripe", "secondRowStripe", "lastColumn", "firstColumn",
            "headerRow", "totalRow", "firstHeaderCell", "lastHeaderCell", "firstTotalCell", "lastTotalCell",
        )

        /** The built-in styles, read once from the resource. The first use reads and parses 89 KB, so it must run off the main thread. */
        private val builtin: Map<String, XmlNode> by lazy {
            val stream = TableStyle::class.java.getResourceAsStream(TABLE_STYLES_RESOURCE)
            if (stream == null) {
                Timber.e("Preset table styles are missing from the APK")
                return@lazy emptyMap()
            }
            try {
                stream.use { XmlTree.parse(it) }.children.associateBy { it.name }
            } catch (e: Exception) {
                Timber.e(e, "Preset table styles cannot be read")
                emptyMap()
            }
        }

        /** The built-in style [name] ("TableStyleMedium2") with the colours of a workbook, which [readDxf] resolves. */
        fun builtin(name: String, readDxf: (XmlNode) -> Dxf): TableStyle? {
            val node = builtin[name] ?: return null
            val dxfs = node.child("dxfs")?.children("dxf").orEmpty().map(readDxf)
            // The definitions of the standard count a dxfId from 1.
            return node.path("tableStyles", "tableStyle")?.let { read(it, dxfs, firstDxfId = 1) }
        }

        /** Reads a `tableStyle` element whose parts refer to [dxfs], the first of which has the id [firstDxfId]. */
        fun read(node: XmlNode, dxfs: List<Dxf>, firstDxfId: Int = 0): TableStyle {
            val parts = HashMap<String, Part>()
            for (element in node.children("tableStyleElement")) {
                val dxf = element.intAttr("dxfId")?.let { dxfs.getOrNull(it - firstDxfId) } ?: continue
                parts[element.attr("type") ?: continue] = Part(dxf, (element.intAttr("size") ?: 1).coerceIn(1, 9))
            }
            return TableStyle(parts)
        }
    }
}

/**
 * The tables and conditional formatting rules of one sheet. [at] gives the overlay of a cell, and
 * [areas] are the ranges where an overlay can exist, so that a renderer also visits empty cells.
 *
 * The rules of one `conditionalFormatting` element share its ranges, so a cell checks the ranges of
 * each element once, not once for each rule. The operands, thresholds and colours of a rule are
 * read once, and the values that a rule compares with (thresholds, the limit of top 10 and of the
 * average) are found once from the values of its ranges, which are then not kept. So the cost of a
 * cell is a few comparisons for each rule that covers it.
 *
 * [at] is called by the renderer threads, so it is synchronized, and the overlays it returns are immutable.
 *
 * @param statsBudget the work that finding the values of the ranges may take for the whole sheet:
 *   one unit for each row and each cell visited, and one for each overlap that a cell is checked against
 */
internal class SheetOverlays(
    private val rows: List<XRow?>,
    private val tables: List<TableFormat>,
    conditional: List<XmlNode>,
    private val dxfs: List<Dxf>,
    statsBudget: Int = MAX_STATS_WORK,
    private val colorOf: (XmlNode?) -> Int?,
) {
    private val groups: List<Group>
    private val rules: List<Rule>

    /** Rule types that this viewer does not evaluate: formulas other than row and column bands, and the rules of Excel 2010 (x14). */
    val skipped: Set<String>

    val areas: List<CellRange>

    private var statsWorkLeft = statsBudget

    /** The texts of duplicate and unique rules that may still be counted, for the whole sheet. */
    private var distinctTextsLeft = MAX_DISTINCT_TEXTS

    init {
        val groupList = ArrayList<Group>()
        val ruleList = ArrayList<Rule>()
        val skippedTypes = LinkedHashSet<String>()
        // Excel 2010 writes a data bar twice: the rule that Excel 2007 reads, and an x14 rule with
        // the same id that has the settings Excel draws with (the lengths and the automatic limits).
        val x14DataBars = HashMap<String, XmlNode>()
        for (cf in conditional) {
            if (cf.attr("sqref") != null || cf.child("sqref") == null) continue
            for (node in cf.children("cfRule")) {
                val id = node.attr("id")
                val bar = node.child("dataBar")
                if (node.attr("type") == "dataBar" && id != null && bar != null) x14DataBars[id] = bar
            }
        }
        var rangeChecks = 0
        for (cf in conditional) {
            // An Excel 2010 element keeps its ranges in an `sqref` child and its formulas in `f` children.
            val isX14 = cf.attr("sqref") == null && cf.child("sqref") != null
            val sqref = cf.attr("sqref") ?: cf.child("sqref")?.text.orEmpty()
            // A range that is not a valid range of an Excel sheet is left out.
            val ranges = sqref.split(' ').asSequence().filter { it.isNotBlank() }.mapNotNull(XlsxWorkbook::rangeOf).take(MAX_RANGES_PER_RULE).toList()
            val nodes = cf.children("cfRule")
            if (ranges.isEmpty() || nodes.isEmpty()) continue
            if (isX14) {
                nodes.mapNotNullTo(skippedTypes) { node -> node.attr("type")?.takeIf { it != "dataBar" }?.let { "x14:$it" } }
                continue
            }
            // Every cell checks the ranges of each element, so the total number of ranges limits the cost of a cell.
            if (rangeChecks + ranges.size > MAX_RANGE_CHECKS) break
            rangeChecks += ranges.size
            val group = Group(groupList.size, ranges)
            groupList.add(group)
            for (node in nodes) {
                val x14Bar = node.path("extLst", "ext", "id")?.text?.trim()?.let { x14DataBars[it] }
                ruleList.add(Rule(node, group, x14Bar).also { group.rules.add(it) })
            }
        }
        groups = groupList
        rules = ruleList.sortedBy { it.priority }.take(MAX_RULES)
        rules.filter { it.unsupported }.mapTo(skippedTypes) { it.type }
        skipped = skippedTypes
        areas = (tables.map { it.range } + groups.flatMap { it.ranges }).distinct()
    }

    /** The overlays of the cells seen last, so that a cell that is drawn again costs one lookup. */
    private val cache = object : LinkedHashMap<Long, Overlay?>(CACHE_CAPACITY, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Overlay?>?) = size > MAX_CACHED_CELLS
    }

    @Synchronized
    fun at(r: Int, c: Int): Overlay? {
        val key = XlsxSheet.key(r, c)
        if (cache.containsKey(key)) return cache[key]
        val o = OverlayBuilder()
        for (t in tables) if (r in t.range.r1..t.range.r2 && c in t.range.c1..t.range.c2) table(o, t, r, c)
        if (rules.isNotEmpty()) {
            val covered = BooleanArray(groups.size)
            var any = false
            for (group in groups) if (group.covers(r, c)) {
                covered[group.index] = true
                any = true
            }
            if (any) {
                for (rule in rules) {
                    if (!covered[rule.group.index]) continue
                    // Excel does not stop at a colour scale, a data bar or an icon set, which have no "Stop If True".
                    if (rule.apply(o, r, c) && rule.stopIfTrue && rule.type !in VISUAL_TYPES) break
                }
            }
        }
        return o.build().also { cache[key] = it }
    }

    private fun table(o: OverlayBuilder, t: TableFormat, r: Int, c: Int) {
        val g = t.range
        val own = partsAt(t, r, c)
        for ((_, part, _) in own) {
            val dxf = part.dxf
            dxf.fill?.let { o.tableFill = it }
            dxf.fontColor?.let { o.tableText = it }
            if (dxf.bold) o.bold = true
            if (dxf.italic) o.italic = true
        }
        // The line between two cells belongs to the top or the left of the second one. Both
        // cells can ask for it, and the part that is applied later sets it.
        val above = if (r > g.r1) partsAt(t, r - 1, c) else emptyList()
        val before = if (c > g.c1) partsAt(t, r, c - 1) else emptyList()
        o.top = later(edge(own, r, c, TOP), edge(above, r - 1, c, BOTTOM))
        o.left = later(edge(own, r, c, LEFT), edge(before, r, c - 1, RIGHT))
        o.bottom = if (r == g.r2) edge(own, r, c, BOTTOM)?.second else null
        o.right = if (c == g.c2) edge(own, r, c, RIGHT)?.second else null
    }

    private fun later(a: Pair<Int, XBorder>?, b: Pair<Int, XBorder>?): XBorder? = when {
        a == null -> b?.second
        b == null -> a.second
        else -> (if (b.first > a.first) b else a).second
    }

    /** The border that the parts of a cell give to one of its sides, with the order of the part that gives it. */
    private fun edge(parts: List<Triple<Int, TableStyle.Part, CellRange>>, r: Int, c: Int, side: Int): Pair<Int, XBorder>? {
        var found: Pair<Int, XBorder>? = null
        for ((order, part, area) in parts) {
            val b = part.dxf.borders ?: continue
            val border = when (side) {
                TOP -> if (r == area.r1) b.top else b.horizontal
                BOTTOM -> if (r == area.r2) b.bottom else b.horizontal
                LEFT -> if (c == area.c1) b.left else b.vertical
                else -> if (c == area.c2) b.right else b.vertical
            } ?: continue
            found = order to border
        }
        return found
    }

    /**
     * The parts of the style of table [t] that cover the cell, in the order they are applied,
     * each with its place in that order and the range of cells it formats as one block.
     */
    private fun partsAt(t: TableFormat, r: Int, c: Int): List<Triple<Int, TableStyle.Part, CellRange>> {
        val g = t.range
        val dataTop = g.r1 + t.headerRows
        val dataBottom = g.r2 - t.totalRows
        val header = r < dataTop
        val total = r > dataBottom
        val out = ArrayList<Triple<Int, TableStyle.Part, CellRange>>(4)
        fun add(type: String, area: CellRange) {
            val part = t.style.part(type) ?: return
            out.add(Triple(TableStyle.PARTS.indexOf(type), part, area))
        }
        add("wholeTable", g)
        if (!header && !total) {
            if (t.columnStripes) {
                val first = t.style.part("firstColumnStripe")?.size ?: 1
                val second = t.style.part("secondColumnStripe")?.size ?: 1
                val at = (c - g.c1) % (first + second)
                if (at < first) {
                    add("firstColumnStripe", CellRange(dataTop, c - at, dataBottom, min(g.c2, c - at + first - 1)))
                } else {
                    add("secondColumnStripe", CellRange(dataTop, c - (at - first), dataBottom, min(g.c2, c - (at - first) + second - 1)))
                }
            }
            if (t.rowStripes) {
                val first = t.style.part("firstRowStripe")?.size ?: 1
                val second = t.style.part("secondRowStripe")?.size ?: 1
                val at = (r - dataTop) % (first + second)
                if (at < first) {
                    add("firstRowStripe", CellRange(r - at, g.c1, min(dataBottom, r - at + first - 1), g.c2))
                } else {
                    add("secondRowStripe", CellRange(r - (at - first), g.c1, min(dataBottom, r - (at - first) + second - 1), g.c2))
                }
            }
        }
        if (t.lastColumn && c == g.c2) add("lastColumn", CellRange(g.r1, c, g.r2, c))
        if (t.firstColumn && c == g.c1) add("firstColumn", CellRange(g.r1, c, g.r2, c))
        if (header) add("headerRow", CellRange(g.r1, g.c1, dataTop - 1, g.c2))
        if (total) add("totalRow", CellRange(dataBottom + 1, g.c1, g.r2, g.c2))
        val one = CellRange(r, c, r, c)
        if (header && t.firstColumn && c == g.c1) add("firstHeaderCell", one)
        if (header && t.lastColumn && c == g.c2) add("lastHeaderCell", one)
        if (total && t.firstColumn && c == g.c1) add("firstTotalCell", one)
        if (total && t.lastColumn && c == g.c2) add("lastTotalCell", one)
        return out
    }

    private fun cell(r: Int, c: Int): XCell? = rows.getOrNull(r)?.cell(c)
    private fun number(r: Int, c: Int): Double? = cell(r, c)?.takeIf { it.isNumber }?.num
    private fun text(r: Int, c: Int): String = cell(r, c)?.let { it.str ?: trimNumber(it.num) }.orEmpty()
    private fun trimNumber(v: Double) = if (v == Math.rint(v) && abs(v) < 1e15) v.toLong().toString() else v.toString()

    /**
     * The ranges of one `conditionalFormatting` element, which its rules share. When the first rule
     * needs the values of the ranges, they are read once, each rule finds what it compares with,
     * and the values are not kept.
     */
    private inner class Group(val index: Int, rangesIn: List<CellRange>) {
        /** The ranges without the ones that another range already holds, which add no cell. */
        val ranges: List<CellRange> = rangesIn.distinct().let { distinct ->
            distinct.filterIndexed { i, range ->
                distinct.withIndex().none { (j, other) -> j != i && other.holds(range) && (other != range) }
            }
        }

        /** The cell from which the relative references of the formulas of the rules count: the first cell of the first range of `sqref`. */
        val anchor: CellRange = rangesIn.first()
        val rules = ArrayList<Rule>()
        private val bounds = CellRange(ranges.minOf { it.r1 }, ranges.minOf { it.c1 }, ranges.maxOf { it.r2 }, ranges.maxOf { it.c2 })

        /** For each range, the earlier ranges that overlap it, so that a cell in both is read once. */
        private val earlierOverlaps: List<List<CellRange>> = ranges.mapIndexed { i, range -> ranges.subList(0, i).filter { it.overlaps(range) } }

        fun covers(r: Int, c: Int): Boolean {
            if (r !in bounds.r1..bounds.r2 || c !in bounds.c1..bounds.c2) return false
            return ranges.any { r in it.r1..it.r2 && c in it.c1..it.c2 }
        }

        private var prepared = false

        /** Reads the values of the ranges once and lets each rule find what it compares with. */
        fun prepare() {
            if (prepared) return
            prepared = true
            val needsNumbers = rules.any { it.needsNumbers }
            val needsTexts = rules.any { it.needsTexts }
            var numbers = DoubleArray(if (needsNumbers) INITIAL_NUMBERS else 0)
            var size = 0
            val counts = if (needsTexts) HashMap<String, Int>() else null
            var complete = true
            read@ for ((i, range) in ranges.withIndex()) {
                val earlier = earlierOverlaps[i]
                for (r in range.r1..min(range.r2, rows.size - 1)) {
                    if (--statsWorkLeft < 0) {
                        complete = false
                        break@read
                    }
                    val cells = rows[r]?.cells ?: continue
                    var k = firstAtOrAfter(cells, range.c1)
                    while (k < cells.size && cells[k].col <= range.c2) {
                        val cell = cells[k++]
                        statsWorkLeft -= 1 + earlier.size
                        if (statsWorkLeft < 0) {
                            complete = false
                            break@read
                        }
                        if (cell.isBlank || earlier.any { r in it.r1..it.r2 && cell.col in it.c1..it.c2 }) continue
                        if (needsNumbers && cell.isNumber) {
                            if (size == numbers.size) {
                                if (size >= MAX_STATS_NUMBERS) {
                                    complete = false
                                    break@read
                                }
                                numbers = numbers.copyOf(min(size * 2, MAX_STATS_NUMBERS))
                            }
                            numbers[size++] = cell.num
                        }
                        if (counts != null) {
                            val key = (cell.str ?: trimNumber(cell.num)).lowercase()
                            val count = counts[key]
                            if (count == null && --distinctTextsLeft < 0) {
                                complete = false
                                break@read
                            }
                            counts[key] = (count ?: 0) + 1
                        }
                    }
                }
            }
            // When the read stops at a limit, the rules that compare a cell with the others do not match, because no match is better than a wrong match.
            val sorted = if (complete) numbers.copyOf(size).also { it.sort() } else DoubleArray(0)
            for (rule in rules) rule.prepare(sorted, if (complete) counts else null)
        }

        private fun firstAtOrAfter(cells: Array<XCell>, col: Int): Int {
            var lo = 0
            var hi = cells.size
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (cells[mid].col < col) lo = mid + 1 else hi = mid
            }
            return lo
        }
    }

    /** A `cfvo` threshold of a colour scale, a data bar or an icon set. [greater] is false for `gte="0"`, which means greater than and not equal. */
    private class Threshold(val type: String?, val value: Double?, val greater: Boolean)

    /** A formula operand of `cellIs`, read once when the rule is read. */
    private sealed interface Operand {
        class Number(val value: Double) : Operand
        class Text(val value: String) : Operand

        /** A single cell. A row or column without `$` is relative to the anchor of the ranges. */
        class Ref(val row: Int, val col: Int, val rowAbsolute: Boolean, val colAbsolute: Boolean) : Operand
    }

    private inner class Rule(node: XmlNode, val group: Group, x14Bar: XmlNode?) {
        val type = node.attr("type").orEmpty()
        val priority = node.intAttr("priority") ?: Int.MAX_VALUE
        val stopIfTrue = isTrue(node.attr("stopIfTrue"))
        private val dxf = node.intAttr("dxfId")?.let { dxfs.getOrNull(it) }
        private val operator = node.attr("operator")
        private val text = node.attr("text")
        private val rank = (node.intAttr("rank") ?: DEFAULT_RANK).coerceIn(1, MAX_RANK)
        private val percent = isTrue(node.attr("percent"))
        private val bottom = isTrue(node.attr("bottom"))
        private val aboveAverage = node.attr("aboveAverage") != "0" && node.attr("aboveAverage") != "false"
        private val equalAverage = isTrue(node.attr("equalAverage"))
        private val stdDev = (node.intAttr("stdDev") ?: 0).coerceIn(0, MAX_STD_DEV)

        private val formulas = node.children("formula").map { it.text.trim() }
        private val operandCount = if (operator == "between" || operator == "notBetween") 2 else 1
        private val operands: List<Operand?> = formulas.take(operandCount).map(::parseOperand)
        private val band: ((Int, Int) -> Boolean)? = if (type == "expression") formulas.firstOrNull()?.let(::bandFormula) else null

        private val scale = node.child("colorScale")
        private val scaleThresholds = scale?.children("cfvo").orEmpty().map(::threshold)
        private val scaleColors = scale?.children("color").orEmpty().map { colorOf(it) }

        private val bar = node.child("dataBar")

        /** The thresholds of a data bar: from the x14 rule when there is one, because Excel 2010 and later draw with it. */
        private val barThresholds = (x14Bar ?: bar)?.children("cfvo").orEmpty().map(::threshold)
        private val barColor = colorOf(bar?.child("color")) ?: DEFAULT_BAR_COLOR
        private val barLengths: Pair<Float, Float> = run {
            val settings = x14Bar ?: bar
            // Excel takes lengths from 0 to 100 percent, with the shortest not longer than the longest.
            val shortest = (settings?.intAttr("minLength") ?: DEFAULT_MIN_LENGTH).coerceIn(0, 100) / 100f
            val longest = (settings?.intAttr("maxLength") ?: DEFAULT_MAX_LENGTH).coerceIn(0, 100) / 100f
            if (shortest <= longest) shortest to longest else DEFAULT_MIN_LENGTH / 100f to DEFAULT_MAX_LENGTH / 100f
        }

        private val icons = node.child("iconSet")
        private val iconThresholds = icons?.children("cfvo").orEmpty().map(::threshold)
        private val iconSetName = icons?.attr("iconSet") ?: DEFAULT_ICON_SET

        /** The number of icons of the set, from its name ("3Arrows", "5Quarters"). */
        private val iconCount = iconSetName.firstOrNull()?.digitToIntOrNull() ?: 0
        private val iconsReversed = isTrue(icons?.attr("reverse"))
        private val showValue = icons?.attr("showValue") != "0" && bar?.attr("showValue") != "0"

        /** True for a rule that this viewer does not evaluate. The value is set when the rule is read, so it does not depend on the cells drawn. */
        val unsupported: Boolean = when (type) {
            "colorScale", "dataBar", "containsText", "notContainsText", "beginsWith", "endsWith", "containsBlanks",
            "notContainsBlanks", "top10", "aboveAverage", "duplicateValues", "uniqueValues",
            -> false

            // An icon set must have one threshold for each of its icons, so that an icon is always one of the set.
            "iconSet" -> iconCount !in MIN_ICONS..MAX_ICONS || iconThresholds.size != iconCount
            "cellIs" -> operands.size < operandCount || operands.any { it == null }
            "expression" -> band == null
            else -> true
        }

        val needsNumbers: Boolean = type in NUMBER_TYPES
        val needsTexts: Boolean = type == "duplicateValues" || type == "uniqueValues"

        // The values that the rule compares with, found by prepare() from the values of the ranges.
        private var scaleStops: List<Double?> = emptyList()
        private var barStops: List<Double?> = emptyList()
        private var iconStops: List<Double?> = emptyList()
        private var topLimit: Double? = null
        private var averageLimit: Double? = null
        private var counts: Map<String, Int>? = null

        fun prepare(sorted: DoubleArray, counts: Map<String, Int>?) {
            scaleStops = scaleThresholds.map { valueOf(it, sorted) }
            barStops = barThresholds.map { valueOf(it, sorted) }
            iconStops = iconThresholds.map { valueOf(it, sorted) }
            this.counts = counts
            if (sorted.isEmpty()) return
            if (type == "top10") {
                val n = if (percent) max(1, (sorted.size.toLong() * rank / 100).toInt()) else rank
                val k = n.coerceIn(1, sorted.size)
                topLimit = if (bottom) sorted[k - 1] else sorted[sorted.size - k]
            }
            if (type == "aboveAverage") {
                val average = mean(sorted)
                // A rule with stdDev compares with the average plus or minus that many population standard deviations.
                val spread = if (stdDev == 0) 0.0 else stdDev * sqrt(sorted.sumOf { (it / 2 - average / 2).let { d -> d * d } } / sorted.size) * 2
                averageLimit = if (aboveAverage) average + spread else average - spread
            }
        }

        private fun threshold(cfvo: XmlNode): Threshold {
            // An x14 threshold keeps its value in an `f` child.
            val value = (cfvo.attr("val") ?: cfvo.child("f")?.text?.trim())?.toFiniteDoubleOrNull()
            return Threshold(cfvo.attr("type"), value, cfvo.attr("gte") != "0")
        }

        private fun parseOperand(f: String): Operand? {
            f.toFiniteDoubleOrNull()?.let { return Operand.Number(it) }
            if (f.length >= 2 && f.startsWith('"') && f.endsWith('"')) return Operand.Text(f.substring(1, f.length - 1))
            val m = CELL.matchEntire(f) ?: return null
            val (colAbsolute, letters, rowAbsolute, digits) = m.destructured
            val row = XlsxWorkbook.rowOf("A$digits")
            val col = XlsxWorkbook.colOf(letters)
            if (row < 0 || col < 0) return null
            return Operand.Ref(row, col, rowAbsolute.isNotEmpty(), colAbsolute.isNotEmpty())
        }

        /**
         * The value of an operand for the cell at [r] and [c]. A reference without `$` is relative
         * to the anchor of the ranges, as Excel stores it, so `B1` in a rule on A1:A10 is B2 for
         * the cell A2. A reference to an empty cell is 0, as in Excel.
         */
        private fun valueOf(operand: Operand?, r: Int, c: Int): Any? = when (operand) {
            null -> null
            is Operand.Number -> operand.value
            is Operand.Text -> operand.value
            is Operand.Ref -> {
                val row = operand.row + if (operand.rowAbsolute) 0 else r - group.anchor.r1
                val col = operand.col + if (operand.colAbsolute) 0 else c - group.anchor.c1
                if (row < 0 || col < 0) null else number(row, col) ?: text(row, col).takeIf { it.isNotEmpty() } ?: 0.0
            }
        }

        /** The value of a threshold from the sorted values of the ranges. */
        private fun valueOf(t: Threshold, sorted: DoubleArray): Double? {
            if (t.type == "num") return t.value
            val lo = sorted.firstOrNull() ?: return null
            val hi = sorted.last()
            return when (t.type) {
                "min" -> lo
                "max" -> hi
                // The automatic limits of an Excel 2010 data bar start the bars at 0.
                "autoMin" -> min(0.0, lo)
                "autoMax" -> max(0.0, hi)
                "percent" -> t.value?.let { val p = it / 100; lo * (1 - p) + hi * p }
                "percentile" -> t.value?.let { percentile(sorted, it / 100) }
                else -> null
            }
        }

        private fun percentile(sorted: DoubleArray, p: Double): Double {
            val pos = p.coerceIn(0.0, 1.0) * (sorted.size - 1)
            val lo = pos.toInt()
            val hi = min(sorted.size - 1, lo + 1)
            val f = pos - lo
            return sorted[lo] * (1 - f) + sorted[hi] * f
        }

        fun apply(o: OverlayBuilder, r: Int, c: Int): Boolean {
            if (unsupported) return false
            if (needsNumbers || needsTexts) group.prepare()
            val num = number(r, c)
            when (type) {
                "colorScale" -> {
                    val v = num ?: return false
                    // If a threshold or a colour cannot be read, the colour scale gives no fill because its colours cannot be placed.
                    val stops = scaleStops.map { it ?: return false }
                    val colors = scaleColors.map { it ?: return false }
                    if (stops.size < 2 || colors.size < stops.size) return false
                    var i = 0
                    while (i < stops.size - 2 && v > stops[i + 1]) i++
                    if (o.fill == null) o.fill = mix(colors[i], colors[i + 1], fraction(v, stops[i], stops[i + 1]))
                    return true
                }

                "dataBar" -> {
                    val v = num ?: return false
                    val lo = barStops.getOrNull(0) ?: return false
                    val hi = barStops.getOrNull(1) ?: return false
                    // When the shortest and the longest value are the same, every bar has the longest length.
                    val f = if (hi > lo) fraction(v, lo, hi) else 1f
                    if (o.bar < 0f) {
                        o.bar = barLengths.first + (barLengths.second - barLengths.first) * f
                        o.barColor = barColor
                        if (!showValue) o.showValue = false
                    }
                    return true
                }

                "iconSet" -> {
                    val v = num ?: return false
                    var level = 0
                    for (i in 1 until iconStops.size) {
                        val limit = iconStops[i] ?: continue
                        if (if (iconThresholds[i].greater) v >= limit else v > limit) level = i
                    }
                    if (iconsReversed) level = iconCount - 1 - level
                    if (o.icon < 0) {
                        o.icon = level
                        o.iconCount = iconCount
                        o.iconSet = iconSetName
                        if (!showValue) o.showValue = false
                    }
                    return true
                }
            }
            val matches = when (type) {
                "cellIs" -> {
                    val a = valueOf(operands.getOrNull(0), r, c)
                    val b = valueOf(operands.getOrNull(1), r, c)
                    // Excel compares an empty cell as 0.
                    val v: Any = num ?: text(r, c).takeIf { it.isNotEmpty() } ?: 0.0
                    if (a == null) false else when (operator) {
                        "equal" -> compare(v, a) == 0
                        "notEqual" -> compare(v, a) != 0
                        "greaterThan" -> compare(v, a) > 0
                        "greaterThanOrEqual" -> compare(v, a) >= 0
                        "lessThan" -> compare(v, a) < 0
                        "lessThanOrEqual" -> compare(v, a) <= 0
                        "between" -> b != null && compare(v, a) >= 0 && compare(v, b) <= 0
                        "notBetween" -> b != null && !(compare(v, a) >= 0 && compare(v, b) <= 0)
                        else -> false
                    }
                }

                "containsText" -> text?.let { text(r, c).contains(it, ignoreCase = true) } == true
                "notContainsText" -> text?.let { !text(r, c).contains(it, ignoreCase = true) } == true
                "beginsWith" -> text?.let { text(r, c).startsWith(it, ignoreCase = true) } == true
                "endsWith" -> text?.let { text(r, c).endsWith(it, ignoreCase = true) } == true
                "containsBlanks" -> text(r, c).isBlank()
                "notContainsBlanks" -> text(r, c).isNotBlank()
                "top10" -> {
                    val v = num
                    val limit = topLimit
                    if (v == null || limit == null) false else if (bottom) v <= limit else v >= limit
                }

                "aboveAverage" -> {
                    val v = num
                    val limit = averageLimit
                    when {
                        v == null || limit == null -> false
                        equalAverage && v == limit -> true
                        aboveAverage -> v > limit
                        else -> v < limit
                    }
                }

                "duplicateValues" -> text(r, c).let { it.isNotEmpty() && (counts?.get(it.lowercase()) ?: 0) > 1 }
                "uniqueValues" -> text(r, c).let { it.isNotEmpty() && counts?.get(it.lowercase()) == 1 }
                "expression" -> band?.invoke(r, c) == true
                else -> false
            }
            if (!matches) return false
            dxf?.let { d ->
                if (o.fill == null) o.fill = d.fill
                if (o.textColor == null) o.textColor = d.fontColor
                if (d.bold) o.bold = true
                if (d.italic) o.italic = true
                // The rule with the first priority sets a side, as it sets the fill, and a later rule does not change it.
                d.borders?.let { b ->
                    b.top?.let { o.conditionalBorder(TOP, it) }
                    b.bottom?.let { o.conditionalBorder(BOTTOM, it) }
                    b.left?.let { o.conditionalBorder(LEFT, it) }
                    b.right?.let { o.conditionalBorder(RIGHT, it) }
                }
            }
            return true
        }

        /** Compares as Excel does: numbers before texts, and texts without case. */
        private fun compare(v: Any, other: Any): Int = when {
            v is Double && other is Double -> v.compareTo(other)
            v is String && other is String -> v.compareTo(other, ignoreCase = true)
            v is String -> 1
            else -> -1
        }

        private fun mix(a: Int, b: Int, f: Float): Int {
            fun ch(shift: Int) = (((a shr shift) and 0xFF) + (((b shr shift) and 0xFF) - ((a shr shift) and 0xFF)) * f).roundToInt()
            return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }

    /** The mutable form of an [Overlay], which [at] fills and then builds. */
    private class OverlayBuilder {
        var tableFill: Int? = null
        var tableText: Int? = null
        var fill: Int? = null
        var textColor: Int? = null
        var bold = false
        var italic = false
        var top: XBorder? = null
        var bottom: XBorder? = null
        var left: XBorder? = null
        var right: XBorder? = null
        var bar = -1f
        var barColor = 0
        var icon = -1
        var iconCount = 0
        var iconSet: String? = null
        var showValue = true

        /** The sides that conditional formatting has set, so that a rule with a later priority does not change them. */
        private val conditionalSides = BooleanArray(4)

        fun conditionalBorder(side: Int, border: XBorder) {
            if (conditionalSides[side]) return
            conditionalSides[side] = true
            when (side) {
                TOP -> top = border
                BOTTOM -> bottom = border
                LEFT -> left = border
                else -> right = border
            }
        }

        fun build(): Overlay? {
            val empty = tableFill == null && tableText == null && fill == null && textColor == null && !bold && !italic &&
                top == null && bottom == null && left == null && right == null && bar < 0f && icon < 0
            if (empty) return null
            return Overlay(tableFill, tableText, fill, textColor, bold, italic, top, bottom, left, right, bar, barColor, icon, iconCount, iconSet, showValue)
        }
    }

    private companion object {
        /** A single cell reference, with the `$` signs that make its column or row absolute. */
        val CELL = Regex("(\\$?)([A-Za-z]{1,3})(\\$?)(\\d{1,7})")

        /** MOD(ROW(),2)=0, MOD(ROW()-1,3)<>1, MOD(COLUMN(),2) and similar formulas, without spaces and $. */
        val MOD_FORMULA = Regex("MOD\\((ROW|COLUMN)\\(\\)([+-]\\d{1,7})?,(\\d{1,7})\\)(?:(=|<>)(\\d{1,7}))?")

        /** ISEVEN(ROW()), ISODD(COLUMN()+1) and similar formulas. */
        val PARITY_FORMULA = Regex("IS(EVEN|ODD)\\((ROW|COLUMN)\\(\\)([+-]\\d{1,7})?\\)")

        /**
         * The test of a formula that bands rows or columns, such as MOD(ROW(),2)=0 or
         * ISODD(ROW()), for a cell at a row and a column, or null for any other formula.
         * Templates band rows this way, and it needs no formula engine.
         */
        fun bandFormula(formula: String): ((Int, Int) -> Boolean)? {
            val f = formula.replace(" ", "").replace("$", "").removePrefix("=").uppercase()
            fun position(kind: String, offset: String, r: Int, c: Int) = (if (kind == "ROW") r + 1 else c + 1) + (offset.toIntOrNull() ?: 0)
            MOD_FORMULA.matchEntire(f)?.let { m ->
                val (kind, offset, divisor, op, expected) = m.destructured
                val n = divisor.toIntOrNull()?.takeIf { it > 0 } ?: return null
                return { r, c ->
                    val rest = Math.floorMod(position(kind, offset, r, c), n)
                    when (op) {
                        "" -> rest != 0
                        "=" -> rest == expected.toIntOrNull()
                        else -> rest != expected.toIntOrNull()
                    }
                }
            }
            PARITY_FORMULA.matchEntire(f)?.let { m ->
                val (which, kind, offset) = m.destructured
                return { r, c ->
                    val even = position(kind, offset, r, c) % 2 == 0
                    if (which == "EVEN") even else !even
                }
            }
            return null
        }

        fun isTrue(value: String?) = value == "1" || value == "true"

        /**
         * The place of [v] between [a] and [b], from 0 to 1. The values are halved first, so that
         * the difference of two values near the limit of a double does not overflow to infinity.
         */
        fun fraction(v: Double, a: Double, b: Double): Float {
            if (!(b > a)) return 0f
            val f = (v / 2 - a / 2) / (b / 2 - a / 2)
            return if (f.isNaN()) 0f else f.coerceIn(0.0, 1.0).toFloat()
        }

        /** The mean of [values], added as fractions, so that a sum of values near the limit of a double does not overflow. */
        fun mean(values: DoubleArray): Double = values.sumOf { it / values.size }

        /** The rule types that draw a scale, a bar or an icon. Excel has no "Stop If True" for them. */
        val VISUAL_TYPES = setOf("colorScale", "dataBar", "iconSet")

        /** The rule types that compare a cell with the numbers of their ranges. */
        val NUMBER_TYPES = setOf("colorScale", "dataBar", "iconSet", "top10", "aboveAverage")
        const val MIN_ICONS = 3
        const val MAX_ICONS = 5

        /** The rules of one sheet that are applied, the ones with the first priorities. */
        const val MAX_RULES = 2_000
        const val MAX_RANGES_PER_RULE = 512

        /** The ranges that one cell checks. Each element with other ranges adds its ranges. */
        const val MAX_RANGE_CHECKS = 20_000

        /** The work of reading the values of the ranges for the whole sheet, in rows and cells visited. */
        const val MAX_STATS_WORK = 10_000_000

        /** The numbers that one element reads at most. They are kept while its rules find their limits, 8 bytes each. */
        const val MAX_STATS_NUMBERS = 2_000_000
        const val INITIAL_NUMBERS = 64

        /** The different texts that duplicate and unique rules count for the whole sheet. Each entry takes about 100 bytes. */
        const val MAX_DISTINCT_TEXTS = 200_000

        /** Each entry takes about 150 bytes (a map node, a boxed key and an overlay), so the cache stays under about 8 MB. */
        const val MAX_CACHED_CELLS = 50_000
        const val CACHE_CAPACITY = 1_024
        const val LOAD_FACTOR = 0.75f

        const val DEFAULT_RANK = 10
        const val MAX_RANK = 1_000
        const val MAX_STD_DEV = 3
        const val DEFAULT_MIN_LENGTH = 10
        const val DEFAULT_MAX_LENGTH = 90
        const val DEFAULT_BAR_COLOR = 0xFF638EC6.toInt()
        const val DEFAULT_ICON_SET = "3TrafficLights1"
        const val TOP = 0
        const val BOTTOM = 1
        const val LEFT = 2
        const val RIGHT = 3
    }
}

/** True when this range holds every cell of [other]. */
private fun CellRange.holds(other: CellRange) = r1 <= other.r1 && other.r2 <= r2 && c1 <= other.c1 && other.c2 <= c2

/** True when this range and [other] have a cell in common. */
private fun CellRange.overlaps(other: CellRange) = r1 <= other.r2 && other.r1 <= r2 && c1 <= other.c2 && other.c1 <= c2

private const val TABLE_STYLES_RESOURCE = "/mega/privacy/android/feature/officeviewer/ooxml/presetTableStyles.xml"
