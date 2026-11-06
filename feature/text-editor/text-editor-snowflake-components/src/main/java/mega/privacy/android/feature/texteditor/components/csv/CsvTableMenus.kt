package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/** Test tag of a column menu row; the tag ends with the [CsvColumnAction] name. */
const val CSV_COLUMN_MENU_ITEM_TAG = "csv_column_menu:item:"

/** Test tag of a row menu row; the tag ends with the [CsvRowAction] name. */
const val CSV_ROW_MENU_ITEM_TAG = "csv_row_menu:item:"

/** What a row of the column menu does to its column. */
enum class CsvColumnAction { Rename, Copy, InsertLeft, InsertRight, Delete }

/** What a row of the row menu does to its row. */
enum class CsvRowAction { Copy, InsertAbove, InsertBelow, Delete }

/** Test tag of the corner menu's "First row is header" row. */
const val CSV_CORNER_MENU_HEADER_TOGGLE_TAG = "csv_corner_menu:header_toggle"

/**
 * The rows of the menu that a tap on a column header opens, for [CsvGrid]'s `columnMenu` slot.
 * In View mode the menu only copies.
 *
 * @param canRename true when the column has a header cell to rename
 * @param canDelete false for the last column, because the table always keeps one column
 */
@Composable
fun CsvColumnMenuContent(
    editable: Boolean,
    canRename: Boolean,
    canDelete: Boolean,
    onAction: (CsvColumnAction) -> Unit,
) {
    val item: @Composable (CsvColumnAction, String, Boolean) -> Unit = { action, text, enabled ->
        TableMenuItem(
            text = text,
            onClick = { onAction(action) },
            tag = CSV_COLUMN_MENU_ITEM_TAG + action.name,
            enabled = enabled,
            destructive = action == CsvColumnAction.Delete,
        )
    }
    if (editable && canRename) item(CsvColumnAction.Rename, RenameColumnLabel, true)
    item(CsvColumnAction.Copy, CopyColumnLabel, true)
    if (editable) {
        SubtleDivider(modifier = Modifier.padding(vertical = DividerPadding))
        item(CsvColumnAction.InsertLeft, InsertColumnLeftLabel, true)
        item(CsvColumnAction.InsertRight, InsertColumnRightLabel, true)
        item(CsvColumnAction.Delete, DeleteColumnLabel, canDelete)
    }
}

/**
 * The rows of the menu that a tap on a row number opens, for [CsvGrid]'s `rowMenu` slot. In View
 * mode the menu only copies.
 *
 * @param canDelete false for the last row, because the table always keeps one row
 */
@Composable
fun CsvRowMenuContent(
    editable: Boolean,
    canDelete: Boolean,
    onAction: (CsvRowAction) -> Unit,
) {
    val item: @Composable (CsvRowAction, String, Boolean) -> Unit = { action, text, enabled ->
        TableMenuItem(
            text = text,
            onClick = { onAction(action) },
            tag = CSV_ROW_MENU_ITEM_TAG + action.name,
            enabled = enabled,
            destructive = action == CsvRowAction.Delete,
        )
    }
    item(CsvRowAction.Copy, CopyRowLabel, true)
    if (editable) {
        SubtleDivider(modifier = Modifier.padding(vertical = DividerPadding))
        item(CsvRowAction.InsertAbove, InsertRowAboveLabel, true)
        item(CsvRowAction.InsertBelow, InsertRowBelowLabel, true)
        item(CsvRowAction.Delete, DeleteRowLabel, canDelete)
    }
}

/**
 * The menu of the top-left corner, for [CsvGrid]'s `cornerMenu` slot. It holds the header setting
 * only; the header row has no row menu, so that it cannot be deleted or replaced by a row action.
 *
 * @param firstRowIsHeader true when row 0 is shown as the header
 * @param enabled false when the table has one row, which cannot be shown as a header
 */
@Composable
fun CsvCornerMenuContent(
    firstRowIsHeader: Boolean,
    enabled: Boolean,
    onToggleHeaderRow: () -> Unit,
) {
    TableMenuItem(
        text = FirstRowIsHeaderLabel,
        onClick = onToggleHeaderRow,
        tag = CSV_CORNER_MENU_HEADER_TOGGLE_TAG,
        enabled = enabled,
        checked = firstRowIsHeader,
    )
}

@Composable
private fun TableMenuItem(
    text: String,
    onClick: () -> Unit,
    tag: String,
    enabled: Boolean,
    checked: Boolean = false,
    destructive: Boolean = false,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                // Same red as the node options' destructive rows, such as Move to Rubbish bin.
                color = when {
                    !enabled -> DSTokens.colors.text.disabled
                    destructive -> DSTokens.colors.text.brand
                    else -> DSTokens.colors.text.primary
                },
            )
        },
        trailingIcon = {
            if (checked) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.Check,
                    tint = IconColor.Primary,
                    contentDescription = stringResource(sharedR.string.text_editor_menu_option_selected),
                )
            }
        },
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = MenuItemPadding),
        modifier = Modifier
            .widthIn(min = MenuMinWidth)
            .testTag(tag),
    )
}

private val MenuMinWidth = 220.dp
private val MenuItemPadding = 16.dp
private val DividerPadding = 4.dp

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val RenameColumnLabel = "Rename"
private const val CopyColumnLabel = "Copy column"
private const val InsertColumnLeftLabel = "Insert column left"
private const val InsertColumnRightLabel = "Insert column right"
private const val DeleteColumnLabel = "Delete column"
private const val CopyRowLabel = "Copy row"
private const val InsertRowAboveLabel = "Insert row above"
private const val InsertRowBelowLabel = "Insert row below"
private const val DeleteRowLabel = "Delete row"
private const val FirstRowIsHeaderLabel = "First row is header"
