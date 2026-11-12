package mega.privacy.android.feature.texteditor.components.rtf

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.privacy.android.feature.texteditor.components.MarkdownColors

/**
 * A table of an [RtfDocument]. Each column takes its width from the file, within
 * [MinCellWidth] and [MaxCellWidth], and a table wider than the screen scrolls sideways as a
 * whole. Merged cells and the border styles of the file are not shown.
 */
@Composable
internal fun RtfTableView(
    table: RtfBlock.Table,
    colors: MarkdownColors,
    imagePlaceholder: String,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(vertical = TableSpacing)
            .testTag(RTF_TABLE_TAG)
            .horizontalScroll(rememberScrollState())
            // `horizontalScroll` leaves the width unbounded, so `IntrinsicSize.Max` sets the
            // width to the widest row and the dividers then fill that width.
            .width(IntrinsicSize.Max)
            .border(1.dp, colors.divider, RoundedCornerShape(4.dp)),
    ) {
        table.rows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) HorizontalDivider(color = colors.divider)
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

private fun RtfTableCell.width(): Dp =
    if (widthTwips > 0) twipsToDp(widthTwips).coerceIn(MinCellWidth, MaxCellWidth) else DefaultCellWidth

internal const val RTF_TABLE_TAG = "rtf_preview:table"

private val MinCellWidth = 72.dp
private val MaxCellWidth = 240.dp
private val DefaultCellWidth = 140.dp
private val CellPadding = 8.dp
private val TableSpacing = 8.dp
