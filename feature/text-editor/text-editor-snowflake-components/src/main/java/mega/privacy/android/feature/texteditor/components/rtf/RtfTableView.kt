package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.privacy.android.feature.texteditor.components.MarkdownColors
import java.util.IdentityHashMap

/**
 * A table of an [RtfDocument]. Each column takes its width from the file, within
 * [MinCellWidth] and [MaxCellWidth], and a table wider than the screen scrolls sideways as a
 * whole. Merged cells and the border styles of the file are not shown.
 *
 * A long table arrives as several parts (see [RtfTablePart]). The parts show as one table:
 * the outline is open where two parts join, and the parts scroll sideways together because
 * they share one [RtfTableLayout].
 *
 * @param layout the scroll position and the width that [table] shares with the other parts of
 *   the same table; null for a table that sets its own width
 */
@Composable
internal fun RtfTableView(
    table: RtfBlock.Table,
    colors: MarkdownColors,
    imagePlaceholder: String,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    layout: RtfTableLayout? = null,
) {
    val part = table.part
    val startsTable = part == RtfTablePart.Whole || part == RtfTablePart.First
    val endsTable = part == RtfTablePart.Whole || part == RtfTablePart.Last
    Column(
        modifier = modifier
            .padding(
                top = if (startsTable) TableSpacing else 0.dp,
                bottom = if (endsTable) TableSpacing else 0.dp,
            )
            .testTag(RTF_TABLE_TAG)
            .horizontalScroll(layout?.scrollState ?: rememberScrollState())
            // `horizontalScroll` leaves the width unbounded, so `IntrinsicSize.Max` sets the
            // width to the widest row and the dividers then fill that width.
            .then(if (layout != null) Modifier.width(layout.width) else Modifier.width(IntrinsicSize.Max))
            .tableOutline(part, colors.divider),
    ) {
        table.rows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0 || !startsTable) HorizontalDivider(color = colors.divider)
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                row.cells.forEachIndexed { cellIndex, cell ->
                    if (cellIndex > 0) VerticalDivider(color = colors.divider)
                    Column(
                        modifier = Modifier
                            .width(cell.width())
                            .padding(CellPadding),
                    ) {
                        cell.blocks.forEach { block ->
                            RtfBlockView(
                                block = block,
                                colors = colors,
                                imagePlaceholder = imagePlaceholder,
                                onLinkClick = onLinkClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Draws the outline of a table. A part of a split table draws the outline of a taller
 * rectangle that ends above or below the part on each edge (top or bottom) that joins
 * another part, so that the part shows no line and no rounded corner on that edge.
 */
private fun Modifier.tableOutline(part: RtfTablePart, color: Color): Modifier {
    if (part == RtfTablePart.Whole) return border(OutlineWidth, color, RoundedCornerShape(OutlineRadius))
    return drawWithContent {
        drawContent()
        val stroke = OutlineWidth.toPx()
        val radius = OutlineRadius.toPx()
        val top = if (part == RtfTablePart.First) 0f else -2 * radius
        val bottom = size.height + if (part == RtfTablePart.Last) 0f else 2 * radius
        clipRect {
            drawRoundRect(
                color = color,
                topLeft = Offset(stroke / 2, top + stroke / 2),
                size = Size(size.width - stroke, bottom - top - stroke),
                cornerRadius = CornerRadius(radius - stroke / 2),
                style = Stroke(stroke),
            )
        }
    }
}

/**
 * The sideways scroll position and the width of one table. The parts of a split table must
 * have the same width, because each part sets the scroll range of the shared [scrollState]
 * from its own width.
 */
internal class RtfTableLayout(val scrollState: ScrollState, val width: Dp)

/**
 * Returns one [RtfTableLayout] for each split table of the list, with the width of the widest
 * row of all its parts. A table in one block has no entry. The map compares the blocks by
 * identity, because two different tables with equal rows must not share one entry.
 *
 * @param scrollPositions the sideways scroll position in pixels of each split table, in the
 *   order of the list; a table without a value starts at 0
 */
internal fun List<RtfBlock>.tableLayouts(scrollPositions: List<Int> = emptyList()): Map<RtfBlock, RtfTableLayout> {
    val layouts = IdentityHashMap<RtfBlock, RtfTableLayout>()
    val parts = ArrayList<RtfBlock.Table>()
    var tableCount = 0
    for (block in this) {
        if (block !is RtfBlock.Table || block.part == RtfTablePart.Whole) continue
        if (block.part == RtfTablePart.First) parts.clear()
        parts += block
        if (block.part == RtfTablePart.Last) {
            val layout = RtfTableLayout(
                scrollState = ScrollState(scrollPositions.getOrElse(tableCount++) { 0 }),
                width = parts.maxOf { part -> part.rows.maxOf { it.width() } },
            )
            parts.forEach { layouts[it] = layout }
            parts.clear()
        }
    }
    return layouts
}

private fun RtfTableRow.width(): Dp =
    cells.fold(0.dp) { sum, cell -> sum + cell.width() } + DividerDefaults.Thickness * maxOf(0, cells.size - 1)

private fun RtfTableCell.width(): Dp =
    if (widthTwips > 0) twipsToDp(widthTwips).coerceIn(MinCellWidth, MaxCellWidth) else DefaultCellWidth

internal const val RTF_TABLE_TAG = "rtf_preview:table"

private val MinCellWidth = 72.dp
private val MaxCellWidth = 240.dp
private val DefaultCellWidth = 140.dp
private val CellPadding = 8.dp
private val TableSpacing = 8.dp
private val OutlineWidth = 1.dp
private val OutlineRadius = 4.dp
