package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import mega.privacy.android.feature.texteditor.components.EditHistory

/** A cell of a grid, by row and column index. */
data class CellRef(val row: Int, val column: Int)

/** Where [GridCellEditor.moveFocus] goes from the focused cell. */
enum class CellMove { Next, Previous, Down, Up }

/**
 * What [CsvGrid] needs to edit cells. The grid shows the focused cell as one text field bound to
 * [activeField]; every other cell stays plain text, so a large table holds one text field only.
 */
@Stable
interface GridCellEditor : EditHistory {

    /** The cell the text field is in, or null when no cell is being edited. */
    val focusedCell: CellRef?

    /** The text of [focusedCell] while it is being edited. */
    val activeField: TextFieldState

    /** Writes the previous cell's text into the document, then edits [cell]. */
    fun focusCell(cell: CellRef)

    /** Writes the focused cell's text into the document, then edits the cell in [move]. */
    fun moveFocus(move: CellMove)

    /** Writes the focused cell's text into the document and stops editing. */
    fun clearFocus()
}
