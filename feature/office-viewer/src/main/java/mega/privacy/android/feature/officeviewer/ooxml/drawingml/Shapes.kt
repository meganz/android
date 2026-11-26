package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import mega.privacy.android.feature.officeviewer.ooxml.chart.Chart as ChartModel
import mega.privacy.android.feature.officeviewer.ooxml.model.Paragraph

/** A rectangle in points: [x] and [y] are the top-left corner, [w] and [h] the size. Shared by PPTX slides and DOCX drawings. */
internal data class Box(val x: Float, val y: Float, val w: Float, val h: Float)

/** The place of a shape: its box before rotation, the rotation clockwise in degrees, and the flips. */
internal data class Xfrm(
    val box: Box,
    val rotDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
)

/** A colour of a gradient at position [pos], from 0 to 1. */
internal data class GradientStop(val pos: Float, val color: Int)

/** What fills a shape, a background or a table cell. */
internal sealed interface Fill {
    data object None : Fill
    data class Solid(val color: Int) : Fill
    data class Gradient(val stops: List<GradientStop>, val angleDeg: Float, val isRadial: Boolean) : Fill
    /** [crop] is left, top, right, bottom as fractions of the image. */
    data class Picture(val part: String, val crop: FloatArray?, val tile: Boolean, val alpha: Float = 1f) : Fill
}

/** An outline: width in points, ARGB colour, the preset dash name, and the arrow type at each end. */
internal data class Stroke(
    val widthPt: Float,
    val color: Int,
    val dash: String? = null,
    val headEnd: String? = null,
    val tailEnd: String? = null,
    /** True for a line made of two thin lines (`cmpd="dbl"`); [widthPt] is the total width of both lines and the gap between them. */
    val isDouble: Boolean = false,
)

/** One command of a shape path, in the coordinates of its [CustomPath]. */
internal sealed interface PathCmd {
    data class MoveTo(val x: Float, val y: Float) : PathCmd
    data class LineTo(val x: Float, val y: Float) : PathCmd
    data class CubicTo(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : PathCmd
    data class QuadTo(val x1: Float, val y1: Float, val x: Float, val y: Float) : PathCmd
    /** Radii in path units, angles in degrees. */
    data class ArcTo(val wR: Float, val hR: Float, val startDeg: Float, val sweepDeg: Float) : PathCmd
    data object Close : PathCmd
}

/** One path of a shape in a coordinate space of [w] by [h], which the renderer scales to the shape. */
internal data class CustomPath(
    val w: Float,
    val h: Float,
    val cmds: List<PathCmd>,
    val fill: Boolean,
    val stroke: Boolean,
    /** "norm", or "darken", "darkenLess", "lighten", "lightenLess" for a face shaded against the fill. */
    val shade: String = "norm",
)

/** A preset shape by name, or a custom shape with its own definition in [def]. */
internal data class Geometry(val preset: String, val adj: Map<String, Float> = emptyMap(), val def: ShapeDef? = null)

/** Where text sits in its frame vertically. */
internal enum class Anchor { Top, Middle, Bottom }

/** The text of a shape or a table cell, with the insets of the frame in points. */
internal data class TextFrame(
    val paragraphs: List<Paragraph>,
    val insetL: Float,
    val insetT: Float,
    val insetR: Float,
    val insetB: Float,
    val anchor: Anchor,
    val wrap: Boolean,
    /** 90 or 270 for vertical text, else 0. */
    val vertRot: Int = 0,
    val anchorCenter: Boolean = false,
    /** "Shrink text on overflow" without a saved scale: the renderer computes the scale. */
    val shrinkOnOverflow: Boolean = false,
    /** True for the text of a shape in a Word document, whose lines have the heights of Word and not of PowerPoint. */
    val wordLines: Boolean = false,
)

/** One cell of a table on a slide, with the four border lines that are drawn for it. */
internal data class TableCell(
    val text: TextFrame,
    val fill: Fill,
    val left: Stroke?,
    val top: Stroke?,
    val right: Stroke?,
    val bottom: Stroke?,
    val gridSpan: Int,
    val rowSpan: Int,
    val isMergedAway: Boolean,
)

/** One row of a table on a slide. */
internal data class TableRow(val heightPt: Float, val cells: List<TableCell>)

/** Anything that is drawn on a slide, in a sheet drawing or in a group. */
internal sealed interface Shape {
    val xfrm: Xfrm?

    data class Sp(
        override val xfrm: Xfrm?,
        val geometry: Geometry,
        val fill: Fill,
        val stroke: Stroke?,
        val text: TextFrame?,
        val name: String = "",
    ) : Shape

    data class Pic(
        override val xfrm: Xfrm?,
        val fill: Fill.Picture,
        val geometry: Geometry,
        val stroke: Stroke?,
    ) : Shape

    data class Group(
        override val xfrm: Xfrm?,
        val childBox: Box?,
        val children: List<Shape>,
    ) : Shape

    data class Table(
        override val xfrm: Xfrm?,
        val columnWidths: List<Float>,
        val rows: List<TableRow>,
    ) : Shape

    data class Chart(override val xfrm: Xfrm?, val chart: ChartModel) : Shape

    /** Content that is not drawn (ink, media, an embedded object). Shown as a labelled frame. */
    data class Unsupported(override val xfrm: Xfrm?, val label: String) : Shape
}

/** A length in EMU as points. A missing length is 0. */
internal fun emuToPt(emu: Long?): Float = (emu ?: 0L) / EMU_PER_PT

/** English Metric Units, the length unit of DrawingML, in one point. */
internal const val EMU_PER_PT = 12700f
