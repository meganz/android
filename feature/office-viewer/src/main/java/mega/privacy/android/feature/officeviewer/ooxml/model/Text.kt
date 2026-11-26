package mega.privacy.android.feature.officeviewer.ooxml.model

import mega.privacy.android.feature.officeviewer.ooxml.chart.Chart
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.Shape

/** The character properties of a [TextRun], shared by the PPTX and DOCX readers. Lengths are in points and colours are ARGB. */
internal data class RunStyle(
    val sizePt: Float = 18f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val color: Int = 0xFF000000.toInt(),
    val font: String = "Calibri",
    val highlight: Int? = null,
    /** +1 superscript, -1 subscript. */
    val baseline: Int = 0,
    val caps: Boolean = false,
    /** Lower-case letters are shown as smaller capitals (`w:smallCaps`). */
    val smallCaps: Boolean = false,
) {
    companion object {
        /** The size of the capitals that stand for lower-case letters in small caps, as a share of the font size. */
        const val SMALL_CAPS_SCALE = 0.8f
    }
}

/** Where a link in a file leads. */
internal sealed interface LinkTarget {
    /** An address outside the file. It is file content: the viewer must check it before it opens it. */
    data class Url(val url: String) : LinkTarget

    /** A bookmark of the same document, by name. */
    data class Bookmark(val name: String) : LinkTarget

    /** A slide of the same presentation, by its zero-based index in the slide list, which includes hidden slides. */
    data class Slide(val index: Int) : LinkTarget

    /** A cell of the same workbook: a reference such as "B7", on [sheet] or on the sheet of the link when null. */
    data class Cell(val sheet: String?, val reference: String) : LinkTarget
}

/**
 * A picture, a chart or a drawn shape that stands in a text line like one large character. Sizes
 * are in points. [part] is the picture file; it is empty for a chart of the Office 2016 kind and for a shape.
 */
internal data class InlinePicture(val part: String, val widthPt: Float, val heightPt: Float, val chart: Chart? = null, val shape: Shape? = null)

/** A run of text in which all characters have the same [style]. */
internal data class TextRun(
    val text: String,
    val style: RunStyle,
    /** A PAGE field in a header or footer: the renderer replaces the text with the page number. */
    val isPageNumber: Boolean = false,
    val link: LinkTarget? = null,
    /** An equation drawn in place of [text], which is then one object replacement character. */
    val math: MathNode? = null,
    /** A picture drawn in place of [text], which is then one object replacement character. */
    val picture: InlinePicture? = null,
)

/** The horizontal alignment of a paragraph. Left and right are the sides of the page, also for a paragraph that goes from right to left. */
internal enum class Align { Left, Center, Right, Justify }

/** The distance between the lines of a paragraph: a multiple of the line height, an exact height, or a least height. */
internal sealed interface LineSpacing {
    data class Multiple(val factor: Float) : LineSpacing
    data class Exact(val pt: Float) : LineSpacing
    data class AtLeast(val pt: Float) : LineSpacing
}

/** One line of a paragraph border: its width and colour, and the space between it and the text, in points. */
internal data class ParaBorder(val widthPt: Float, val color: Int, val spacePt: Float)

/**
 * The border lines of a paragraph (`w:pBdr`). Paragraphs that follow each other with the same
 * borders share one box: [top] above the first, [between] between them, [bottom] below the last.
 */
internal data class ParagraphBorders(val top: ParaBorder?, val bottom: ParaBorder?, val between: ParaBorder?)

/** The bullet or number in front of a paragraph, as text. */
internal data class Bullet(val text: String, val style: RunStyle)

/** The properties of a paragraph, with every inherited value resolved. */
internal data class ParagraphStyle(
    val align: Align = Align.Left,
    /**
     * The margin at the side where the lines start, for all lines but the first: the left side,
     * or the right side of a paragraph that goes from right to left ([rtl]).
     */
    val marginLeftPt: Float = 0f,
    /** First line offset from [marginLeftPt]; a negative value is a hanging indent. The bullet is drawn at the start of the first line. */
    val indentPt: Float = 0f,
    /** The margin at the side where the lines end. */
    val marginRightPt: Float = 0f,
    val spaceBeforePt: Float = 0f,
    val spaceAfterPt: Float = 0f,
    val lineSpacing: LineSpacing = LineSpacing.Multiple(1f),
    val bullet: Bullet? = null,
    val defaultTabPt: Float = 36f,
    val tabStopsPt: List<Float> = emptyList(),
    val shading: Int? = null,
    val borders: ParagraphBorders? = null,
    val pageBreakBefore: Boolean = false,
    val keepWithNext: Boolean = false,
    val rtl: Boolean = false,
)

/** One paragraph: its runs and its properties. */
internal data class Paragraph(
    val runs: List<TextRun>,
    val style: ParagraphStyle,
    /** Size of the paragraph mark, so that an empty paragraph still takes one line. */
    val endSizePt: Float,
    val endFont: String = "Calibri",
) {
    val isEmpty: Boolean get() = runs.all { it.text.isEmpty() }
}
