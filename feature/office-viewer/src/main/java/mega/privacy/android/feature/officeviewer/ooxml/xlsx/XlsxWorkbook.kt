package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.OoxmlException
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlPackage
import mega.privacy.android.feature.officeviewer.ooxml.PackageLimits
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.ColorResolver
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.Theme
import mega.privacy.android.feature.officeviewer.ooxml.readingOoxml
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteFloatOrNull
import java.io.Closeable
import java.io.File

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
 */
internal class XlsxWorkbook private constructor(private val pkg: OoxmlPackage) : Closeable {

    private val workbookPart = pkg.mainPart
    private val workbook = pkg.readXml(workbookPart)
    val theme = pkg.targetByType(workbookPart, "theme").let { part -> Theme(pkg.readOptionalXml(part), part) }
    val date1904 = isTrue(workbook.child("workbookPr")?.attr("date1904"))
    val sheets: List<SheetInfo>

    /** The index in [sheets] of the sheet that Excel shows first. An `activeTab` past the last sheet selects the last sheet, and a hidden active sheet selects the first visible sheet. */
    val activeSheet: Int
    val styles: List<XStyle>
    private val indexedColors: List<Int>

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
    }

    override fun close() = pkg.close()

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

    companion object {
        /** Excel keeps at most this many characters in a cell. Longer text in a file is cut here. */
        const val MAX_CELL_CHARS = 32_767

        /**
         * The memory that the content of one sheet may take: a share of the heap of the app, so that
         * a sheet with long texts is cut before it fills the heap. A heap of 192 MB gives 77 MB.
         */
        fun sheetBytesBudget(): Long = (Runtime.getRuntime().maxMemory() * SHEET_HEAP_SHARE).toLong()

        /** Opens [file]. The package is closed again when its content cannot be read. */
        fun open(file: File, limits: PackageLimits = PackageLimits()): XlsxWorkbook {
            val pkg = OoxmlPackage.open(file, limits)
            try {
                return readingOoxml { XlsxWorkbook(pkg) }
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
