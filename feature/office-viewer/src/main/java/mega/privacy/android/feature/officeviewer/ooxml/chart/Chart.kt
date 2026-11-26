package mega.privacy.android.feature.officeviewer.ooxml.chart

import mega.privacy.android.feature.officeviewer.ooxml.drawingml.Fill
import mega.privacy.android.feature.officeviewer.ooxml.drawingml.Stroke

/** A DrawingML chart (`c:chartSpace`), with colours and defaults already resolved, ready to draw. */
internal data class Chart(
    val title: ChartTitle?,
    val plots: List<Plot>,
    val axes: List<Axis>,
    val legend: Legend?,
    val chartFill: Fill,
    val chartLine: Stroke?,
    val plotFill: Fill,
    val plotLine: Stroke?,
    /** Plot area position from a manual layout, as fractions of the chart (x, y, w, h). */
    val plotLayout: FloatArray?,
    /** True when [plotLayout] is the inner plot rectangle, without the axis labels. */
    val plotLayoutInner: Boolean,
    val text: ChartText,
    /** "gap", "zero" or "span": how a missing value is drawn. */
    val blanksAs: String,
)

/** The text style of a chart element (title, legend, axis or data label). [sizePt] is in points and [color] is ARGB. */
internal data class ChartText(
    val sizePt: Float,
    val color: Int,
    val bold: Boolean,
    val italic: Boolean,
    val font: String,
    val caps: Boolean = false,
)

/** The title of a chart. With [overlay] it lies over the plot area and takes no room of its own. */
internal data class ChartTitle(val text: String, val style: ChartText, val overlay: Boolean)

/** The legend of a chart. */
internal data class Legend(
    /** "r", "l", "t", "b" or "tr". */
    val position: String,
    val text: ChartText,
    val overlay: Boolean,
    /** Legend entries the author deleted, by entry index. */
    val deleted: Set<Int>,
)

/** The kind of marks a plot draws. */
internal enum class ChartType { Bar, Line, Area, Pie, Doughnut, Scatter, Bubble, Radar, Stock, Surface, Treemap, Sunburst, BoxWhisker }

/** How the series of a plot share a category: side by side, as drawn, stacked, or stacked to 100%. */
internal enum class Grouping { Clustered, Standard, Stacked, PercentStacked }

/** The labels at the data points of a series: what each label shows and how it looks. */
internal data class DataLabels(
    val showValue: Boolean,
    val showPercent: Boolean,
    val showCategory: Boolean,
    val showSeries: Boolean,
    /** `c:dLblPos`: "ctr", "inEnd", "inBase", "outEnd", "bestFit", "t", "b", "l", "r". */
    val position: String?,
    val formatCode: String?,
    val separator: String,
    val text: ChartText,
    /** Points whose label is deleted. */
    val deleted: Set<Int>,
    /** Text style of single labels that differ from [text], by point. */
    val pointText: Map<Int, ChartText> = emptyMap(),
    /** Colour of the shadow under each label box, or null for none. */
    val shadow: Int? = null,
    /** Box behind each label. */
    val fill: Fill = Fill.None,
    val line: Stroke? = null,
    /** Line from a label outside a pie to its slice. */
    val leaderLine: Stroke? = null,
) {
    val any: Boolean get() = showValue || showPercent || showCategory || showSeries
}

/** The mark at each point of a line, scatter or radar series. */
internal data class Marker(
    /** "circle", "square", "diamond", "triangle", "x", "star", "plus", "dash", "dot". */
    val symbol: String,
    val sizePt: Float,
    val fill: Fill,
    val line: Stroke?,
)

/** One series of a plot, with its values as the file caches them. */
internal data class Series(
    val index: Int,
    val name: String,
    val categories: List<String>,
    val values: List<Double?>,
    /** X values of scatter and bubble series; null when the series has only Y values. */
    val xValues: List<Double?>?,
    val bubbleSizes: List<Double?>?,
    val formatCode: String?,
    val fill: Fill,
    val line: Stroke?,
    val marker: Marker?,
    /** Fill per data point, from `c:dPt` or from "vary colours by point". */
    val pointFills: Map<Int, Fill>,
    /** Pie slice offset per point, as a fraction of the radius. */
    val explosion: Map<Int, Float>,
    val smooth: Boolean,
    val labels: DataLabels?,
    /**
     * Category levels of a treemap or sunburst, from the leaves ([categories]) outwards to the
     * top branch: `levels[0]` is the parent of each point, `levels[1]` the grandparent.
     */
    val levels: List<List<String>> = emptyList(),
)

/** One group of series that are drawn in the same way. A combination chart has several plots. */
internal data class Plot(
    val type: ChartType,
    val series: List<Series>,
    /** True when the bars of a bar chart are horizontal (`barDir="bar"`). */
    val horizontal: Boolean,
    val grouping: Grouping,
    /** Gap between bar groups, in percent of a bar width. */
    val gapWidth: Float,
    /** Bar overlap in percent (-100..100). */
    val overlap: Float,
    /** Doughnut hole, in percent of the diameter. */
    val holeSize: Float,
    /** Pie start angle, degrees clockwise from 12 o'clock. */
    val firstSliceAngle: Float,
    val radarFilled: Boolean,
    val axisIds: List<Long>,
    val hiLowLines: Stroke?,
    val upBars: Fill?,
    val downBars: Fill?,
    /** Bubble size scale in percent. */
    val bubbleScale: Float,
    /** A 3D pie is drawn as a tilted disc: elevation of the view in degrees, or null for a flat chart. */
    val tiltDeg: Float? = null,
    /** A 3D bar, line or area chart: its marks are drawn as solids with a side and a top face. */
    val depth: Boolean = false,
)

/** The title of an axis. */
internal data class AxisTitle(val text: String, val style: ChartText)

/** A category axis or a value axis. */
internal data class Axis(
    val id: Long,
    val isCategory: Boolean,
    /** "b", "l", "r" or "t". */
    val position: String,
    val deleted: Boolean,
    val reversed: Boolean,
    val min: Double?,
    val max: Double?,
    val majorUnit: Double?,
    val logBase: Double?,
    val formatCode: String?,
    val sourceLinked: Boolean,
    val gridlines: Stroke?,
    val line: Stroke?,
    val text: ChartText,
    val title: AxisTitle?,
    val labelsHidden: Boolean,
    val crossAxisId: Long,
    /** "autoZero", "min" or "max". */
    val crosses: String,
    val crossesAt: Double?,
    /** "between" puts categories between tick marks, "midCat" on them. */
    val crossBetween: String?,
    /** Label rotation in degrees, from `c:txPr/a:bodyPr/@rot`, or null for automatic. */
    val labelRotation: Float?,
)
