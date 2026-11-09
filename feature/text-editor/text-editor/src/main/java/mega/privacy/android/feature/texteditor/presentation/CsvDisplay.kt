package mega.privacy.android.feature.texteditor.presentation

import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_MAX_COLUMNS
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState

/**
 * How the screen shows a CSV file.
 *
 * @property showGrid true to show the table instead of the plain text
 * @property showModeSwitch true to offer the Plain text / Table choice in Edit mode
 * @property showTooManyColumnsBanner true to say why the file shows as plain text
 * @property showTooLargeToEditBanner true to say why Edit mode shows the plain text
 */
internal data class CsvDisplay(
    val showGrid: Boolean,
    val showModeSwitch: Boolean,
    val showTooManyColumnsBanner: Boolean,
    val showTooLargeToEditBanner: Boolean,
)

/**
 * A file with more columns than the table can lay out shows as plain text in every mode. A table
 * too large to edit shows as a table in View mode and as plain text in Edit mode. Otherwise Edit
 * mode shows the table unless the user chose plain text.
 */
internal fun csvDisplay(format: FormatState.Csv?, isEditable: Boolean): CsvDisplay {
    if (format == null) {
        return CsvDisplay(
            showGrid = false,
            showModeSwitch = false,
            showTooManyColumnsBanner = false,
            showTooLargeToEditBanner = false,
        )
    }
    val tooManyColumns = (format.document?.columnCount ?: 0) > CSV_GRID_MAX_COLUMNS
    val tooLargeToEdit = isEditable && format.isTooLargeToEdit && !tooManyColumns
    return CsvDisplay(
        showGrid = !tooManyColumns &&
                (!isEditable || (format.editMode == CsvEditMode.Table && !tooLargeToEdit)),
        showModeSwitch = !tooManyColumns && !tooLargeToEdit,
        showTooManyColumnsBanner = tooManyColumns,
        showTooLargeToEditBanner = tooLargeToEdit,
    )
}
